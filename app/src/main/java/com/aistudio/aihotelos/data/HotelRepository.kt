package com.aistudio.aihotelos.data

import androidx.room.withTransaction
import com.aistudio.aihotelos.util.addDaysIso
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.isValidIsoDate
import com.aistudio.aihotelos.util.loyaltyTierForPoints
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.todayIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

class HotelRepository(
    private val db: AppDatabase,
    val aiService: HotelAiService = HotelAiService()
) {
    val rooms: Flow<List<RoomEntity>> = db.roomDao().observeAll()
    val guests: Flow<List<GuestEntity>> = db.guestDao().observeAll()
    val reservations: Flow<List<ReservationEntity>> = db.reservationDao().observeAll()
    val invoices: Flow<List<InvoiceEntity>> = db.invoiceDao().observeAll()
    val housekeepingTasks: Flow<List<HousekeepingTaskEntity>> = db.housekeepingDao().observeAll()
    val housekeepingChecklistItems: Flow<List<HousekeepingChecklistItemEntity>> = db.housekeepingDao().observeAllChecklistItems()
    val maintenanceTickets: Flow<List<MaintenanceTicketEntity>> = db.maintenanceDao().observeAll()
    val menuItems: Flow<List<MenuItemEntity>> = db.diningDao().observeMenu()
    val diningOrders: Flow<List<DiningOrderEntity>> = db.diningDao().observeOrders()
    val cityEvents: Flow<List<CityEventEntity>> = db.marketDao().observeEvents()
    val revenueRecommendations: Flow<List<RevenueRecommendationEntity>> = db.marketDao().observeRecommendations()
    val aiInsights: Flow<List<AiInsightEntity>> = db.insightDao().observeAll()
    val propertyConfig: Flow<PropertyConfigEntity?> = db.propertyDao().observeConfig()
    val nearbyAttractions: Flow<List<NearbyAttractionEntity>> = db.propertyDao().observeAttractions()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditDao().observeRecent()
    val loyaltyVouchers: Flow<List<LoyaltyVoucherEntity>> = db.loyaltyDao().observeAll()
    val smartRoomControls: Flow<List<SmartRoomControlEntity>> = db.smartRoomDao().observeAll()

    fun observeChat(mode: String): Flow<List<ChatMessageEntity>> = db.chatDao().observeByMode(mode)

    suspend fun ensureSeeded() {
        HotelSeedData.seedIfEmpty(db)
        backfillHousekeepingSchedulesAndChecklists()
    }

    private suspend fun backfillHousekeepingSchedulesAndChecklists() = db.withTransaction {
        val today = todayIso()
        val tasks = db.housekeepingDao().getAll()
        tasks.forEach { task ->
            val existingCount = db.housekeepingDao().countChecklistItemsForTask(task.id)
            var updatedTask = task
            if (task.scheduledDate.isBlank()) {
                val shift = HousekeepingShift.defaultForTaskType(task.taskType)
                updatedTask = updatedTask.copy(
                    scheduledDate = today,
                    shift = task.shift.ifBlank { shift.id },
                    scheduledTime = task.scheduledTime.ifBlank { HousekeepingShift.defaultTimeFor(shift) },
                    estimatedMinutes = if (task.estimatedMinutes <= 0) HousekeepingShift.defaultDurationMinutes(task.taskType) else task.estimatedMinutes
                )
            }
            if (existingCount == 0) {
                val items = HousekeepingTracker.buildChecklistEntities(
                    taskId = task.id,
                    taskType = task.taskType,
                    completedCount = task.checklistCompleted,
                    markPassed = task.status == "Inspected"
                )
                db.housekeepingDao().upsertChecklistItems(items)
                updatedTask = updatedTask.copy(
                    checklistCompleted = items.count { it.isCompleted },
                    checklistTotal = items.size
                )
            }
            if (updatedTask != task) {
                db.housekeepingDao().upsert(updatedTask)
            }
        }
    }

    suspend fun getAllRoomsSnapshot(): List<RoomEntity> = db.roomDao().observeAll().first()

    suspend fun resetDemoData(actorRole: String) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.clearAllTables()
            HotelSeedData.seedIfEmpty(db)
            logAudit("system.reset", "Property", "Reset workspace data to Horizon Grand demo snapshot", actorRole)
        }
    }

    private suspend fun logAudit(action: String, entityType: String, summary: String, role: String) {
        db.auditDao().insert(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                action = action,
                entityType = entityType,
                summary = summary,
                actorRole = role
            )
        )
    }

    suspend fun recordAudit(action: String, entityType: String, summary: String, role: String) =
        logAudit(action, entityType, summary, role)

    private fun generateUniqueCode(prefix: String): String =
        "$prefix-${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"

    // --- Reservations ---
    suspend fun createReservation(
        guest: GuestEntity,
        room: RoomEntity,
        checkIn: String,
        checkOut: String,
        adults: Int,
        children: Int,
        source: String,
        notes: String,
        actorRole: String,
        checkInImmediately: Boolean = true
    ): ReservationEntity = db.withTransaction {
        require(isValidIsoDate(checkIn) && isValidIsoDate(checkOut)) { "Invalid check-in or check-out date format." }
        require(checkOut > checkIn) { "Check-out date must be after check-in date." }
        val liveRoom = db.roomDao().getById(room.id) ?: throw IllegalStateException("Room ${room.number} no longer exists.")
        check(liveRoom.status != "maintenance" && liveRoom.status != "out_of_service") {
            "Room ${liveRoom.number} is currently out of service (${liveRoom.status})."
        }
        if (guest.isBlacklisted && !notes.contains("[APPROVED]", ignoreCase = true)) {
            throw IllegalStateException("${guest.fullName} is marked Blocked. Add [APPROVED] override in notes with manager authorization.")
        }
        val overlapping = db.reservationDao().getOverlappingForRoom(liveRoom.id, checkIn, checkOut)
        check(overlapping.isEmpty()) {
            "Room ${liveRoom.number} already has an overlapping booking (${overlapping.first().reference}: ${overlapping.first().checkIn} to ${overlapping.first().checkOut})."
        }

        val nights = nightsBetween(checkIn, checkOut)
        val gst = calculateHospitalityGst(liveRoom.nightlyRate, nights)
        val ref = generateUniqueCode("HGH")
        val resId = UUID.randomUUID().toString()
        val status = if (checkInImmediately && checkIn <= todayIso() && liveRoom.status == "available") "checked_in" else "confirmed"

        val reservation = ReservationEntity(
            id = resId,
            reference = ref,
            guestId = guest.id,
            guestName = guest.fullName,
            roomId = liveRoom.id,
            roomNumber = liveRoom.number,
            roomType = liveRoom.roomType,
            checkIn = checkIn,
            checkOut = checkOut,
            adults = adults.coerceIn(1, liveRoom.capacity.coerceAtLeast(1)),
            children = children.coerceIn(0, 4),
            status = status,
            source = source,
            nightlyRate = liveRoom.nightlyRate,
            totalBase = gst.baseAmount,
            gstPercent = gst.taxRatePercent,
            gstAmount = gst.taxAmount,
            totalWithTax = gst.totalWithTax,
            notes = notes
        )
        db.reservationDao().upsert(reservation)

        db.invoiceDao().upsert(
            InvoiceEntity(
                id = UUID.randomUUID().toString(),
                invoiceNumber = generateUniqueCode("INV"),
                reservationId = resId,
                guestName = guest.fullName,
                description = "Room ${liveRoom.number} · $nights Night(s) ${liveRoom.roomType}",
                baseAmount = gst.baseAmount,
                gstPercent = gst.taxRatePercent,
                gstAmount = gst.taxAmount,
                totalAmount = gst.totalWithTax,
                status = "open",
                paymentMethod = "card",
                createdDate = todayIso()
            )
        )

        if (status == "checked_in") {
            db.roomDao().update(liveRoom.copy(status = "occupied", activeGuestName = guest.fullName))
        }
        logAudit("booking.desk", "Reservation", "Booked $ref · ${guest.fullName} in Room ${liveRoom.number} ($nights N, ${formatInr(gst.totalWithTax)})", actorRole)
        reservation
    }

    suspend fun updateReservationStatus(reservation: ReservationEntity, newStatus: String, actorRole: String) = db.withTransaction {
        val current = db.reservationDao().getById(reservation.id) ?: reservation
        val oldStatus = current.status
        if (oldStatus == newStatus) return@withTransaction

        val allowed = ReservationTracker.allowedNextStatuses(oldStatus)
        check(newStatus in allowed) {
            "Cannot transition ${current.reference} from ${oldStatus.replace('_', ' ')} to ${newStatus.replace('_', ' ')}."
        }

        val room = current.roomId?.let { db.roomDao().getById(it) }
        if (newStatus == "checked_in" && room != null) {
            check(room.status != "maintenance" && room.status != "out_of_service") {
                "Cannot check into Room ${room.number} while it is in ${room.status}."
            }
            check(room.status != "occupied" || room.activeGuestName == current.guestName) {
                "Room ${room.number} is already occupied by ${room.activeGuestName}."
            }
        }

        db.reservationDao().upsert(current.copy(status = newStatus))
        when (newStatus) {
            "checked_in" -> {
                if (room != null) {
                    db.roomDao().update(room.copy(status = "occupied", activeGuestName = current.guestName))
                }
            }
            "checked_out" -> {
                if (room != null) {
                    db.roomDao().update(room.copy(status = "cleaning", cleanliness = "dirty", activeGuestName = null))
                    val taskId = UUID.randomUUID().toString()
                    val checklist = HousekeepingTracker.buildChecklistEntities(taskId, "Turnover", completedCount = 0)
                    val shift = HousekeepingShift.defaultForTaskType("Turnover")
                    db.housekeepingDao().upsert(
                        HousekeepingTaskEntity(
                            id = taskId,
                            roomNumber = room.number,
                            taskType = "Turnover",
                            priority = "High",
                            status = "Pending",
                            assignee = "Unassigned",
                            notes = "Auto-dispatched after checkout of ${current.guestName}",
                            checklistCompleted = 0,
                            checklistTotal = checklist.size,
                            scheduledDate = todayIso(),
                            shift = shift.id,
                            scheduledTime = HousekeepingShift.defaultTimeFor(shift),
                            estimatedMinutes = HousekeepingShift.defaultDurationMinutes("Turnover")
                        )
                    )
                    db.housekeepingDao().upsertChecklistItems(checklist)
                }
                val guest = db.guestDao().getById(current.guestId)
                if (guest != null) {
                    val earnedPts = (current.totalBase / 100.0).toInt().coerceAtLeast(10)
                    val newPoints = guest.loyaltyPoints + earnedPts
                    val newTier = loyaltyTierForPoints(newPoints)
                    db.guestDao().upsert(
                        guest.copy(
                            staysCount = guest.staysCount + 1,
                            loyaltyPoints = newPoints,
                            loyaltyTier = newTier
                        )
                    )
                }
            }
            "cancelled", "no_show" -> {
                if (oldStatus == "checked_in" && room != null && room.status == "occupied") {
                    db.roomDao().update(room.copy(status = "cleaning", cleanliness = "dirty", activeGuestName = null))
                }
                // Void any still-open linked invoices even if the booking has no assigned room
                db.invoiceDao().getByReservationId(current.id)
                    .filter { it.status == "open" }
                    .forEach { openInv ->
                        db.invoiceDao().upsert(openInv.copy(status = "void"))
                    }
            }
        }
        logAudit("reservation.$newStatus", "Reservation", "${current.reference} (${current.guestName}) -> ${ReservationTracker.statusDisplayLabel(newStatus)}", actorRole)
    }

    suspend fun extendReservationStay(
        reservation: ReservationEntity,
        additionalNights: Int,
        actorRole: String
    ): ReservationEntity = db.withTransaction {
        require(additionalNights in 1..30) { "Extension must be between 1 and 30 nights." }
        val current = db.reservationDao().getById(reservation.id) ?: reservation
        check(current.status in ReservationTracker.activeStatuses) {
            "Only active reservations can be extended (${ReservationTracker.statusDisplayLabel(current.status)})."
        }
        val newCheckOut = addDaysIso(current.checkOut, additionalNights.toLong())
        val roomId = current.roomId
        if (roomId != null) {
            val overlaps = db.reservationDao().getOverlappingForRoom(roomId, current.checkIn, newCheckOut)
                .filter { it.id != current.id }
            check(overlaps.isEmpty()) {
                val conflict = overlaps.first()
                "Room ${current.roomNumber ?: ""} is already booked (${conflict.reference}: ${conflict.checkIn} to ${conflict.checkOut})."
            }
        }
        val newNights = nightsBetween(current.checkIn, newCheckOut)
        val gst = calculateHospitalityGst(current.nightlyRate, newNights)
        val updated = current.copy(
            checkOut = newCheckOut,
            totalBase = gst.baseAmount,
            gstPercent = gst.taxRatePercent,
            gstAmount = gst.taxAmount,
            totalWithTax = gst.totalWithTax
        )
        db.reservationDao().upsert(updated)
        db.invoiceDao().getByReservationId(current.id)
            .filter { it.status == "open" }
            .forEach { openInv ->
                db.invoiceDao().upsert(
                    openInv.copy(
                        description = "Room ${current.roomNumber ?: "TBA"} · $newNights Night(s) ${current.roomType}",
                        baseAmount = gst.baseAmount,
                        gstPercent = gst.taxRatePercent,
                        gstAmount = gst.taxAmount,
                        totalAmount = gst.totalWithTax
                    )
                )
            }
        logAudit(
            "reservation.extend",
            "Reservation",
            "${current.reference} extended +${additionalNights}N -> check-out $newCheckOut (${formatInr(gst.totalWithTax)})",
            actorRole
        )
        updated
    }

    suspend fun reassignReservationRoom(reservation: ReservationEntity, newRoom: RoomEntity, actorRole: String) = db.withTransaction {
        val current = db.reservationDao().getById(reservation.id) ?: reservation
        val targetRoom = db.roomDao().getById(newRoom.id) ?: throw IllegalStateException("Target room not found.")
        val oldRoom = current.roomId?.let { db.roomDao().getById(it) }
        check(targetRoom.status != "maintenance" && targetRoom.status != "out_of_service") {
            "Room ${targetRoom.number} is unavailable (${targetRoom.status})."
        }
        if (current.roomId != targetRoom.id) {
            check(targetRoom.status != "occupied") {
                "Room ${targetRoom.number} is already occupied by ${targetRoom.activeGuestName ?: "another guest"}."
            }
            val overlaps = db.reservationDao().getOverlappingForRoom(targetRoom.id, current.checkIn, current.checkOut)
                .filter { it.id != current.id }
            check(overlaps.isEmpty()) {
                "Room ${targetRoom.number} already has an overlapping booking (${overlaps.first().reference})."
            }
        }
        if (current.status == "checked_in" && oldRoom != null && oldRoom.id != targetRoom.id) {
            db.roomDao().update(oldRoom.copy(status = "cleaning", cleanliness = "dirty", activeGuestName = null))
            db.roomDao().update(targetRoom.copy(status = "occupied", activeGuestName = current.guestName))
        }
        val nights = nightsBetween(current.checkIn, current.checkOut)
        val gst = calculateHospitalityGst(targetRoom.nightlyRate, nights)
        db.reservationDao().upsert(
            current.copy(
                roomId = targetRoom.id,
                roomNumber = targetRoom.number,
                roomType = targetRoom.roomType,
                nightlyRate = targetRoom.nightlyRate,
                totalBase = gst.baseAmount,
                gstPercent = gst.taxRatePercent,
                gstAmount = gst.taxAmount,
                totalWithTax = gst.totalWithTax
            )
        )
        // Reconcile any still-open linked invoice with the new tariff and GST slab
        db.invoiceDao().getByReservationId(current.id)
            .filter { it.status == "open" }
            .forEach { openInv ->
                db.invoiceDao().upsert(
                    openInv.copy(
                        description = "Room ${targetRoom.number} · $nights Night(s) ${targetRoom.roomType}",
                        baseAmount = gst.baseAmount,
                        gstPercent = gst.taxRatePercent,
                        gstAmount = gst.taxAmount,
                        totalAmount = gst.totalWithTax
                    )
                )
            }
        logAudit("reservation.room_move", "Reservation", "${current.reference} moved to Room ${targetRoom.number} (${targetRoom.roomType})", actorRole)
    }

    // --- Guests ---
    suspend fun saveGuest(guest: GuestEntity, actorRole: String) {
        db.guestDao().upsert(guest)
        logAudit("guest.upsert", "Guest", "Saved guest profile for ${guest.fullName} (${guest.loyaltyTier})", actorRole)
    }

    suspend fun deleteGuest(guest: GuestEntity, actorRole: String) {
        db.guestDao().deleteById(guest.id)
        logAudit("guest.delete", "Guest", "Removed guest profile: ${guest.fullName}", actorRole)
    }

    // --- Rooms & Operations ---
    suspend fun updateRoomStatus(room: RoomEntity, status: String, cleanliness: String, actorRole: String) {
        val activeGuest = if (status == "occupied") room.activeGuestName else null
        db.roomDao().update(room.copy(status = status, cleanliness = cleanliness, activeGuestName = activeGuest))
        logAudit("room.status", "Room", "Room ${room.number} set to $status / $cleanliness", actorRole)
    }

    suspend fun updateRoomDetails(room: RoomEntity, nightlyRate: Double, notes: String, actorRole: String) {
        val safeRate = nightlyRate.coerceAtLeast(500.0)
        db.roomDao().update(room.copy(nightlyRate = safeRate, notes = notes.trim()))
        logAudit("room.tariff", "Room", "Room ${room.number} updated to ${formatInr(safeRate)}/N", actorRole)
    }

    suspend fun addHousekeepingTask(
        roomNumber: String,
        taskType: String,
        priority: String,
        assignee: String,
        notes: String,
        actorRole: String,
        scheduledDate: String = todayIso(),
        shift: String = HousekeepingShift.defaultForTaskType(taskType).id,
        scheduledTime: String = HousekeepingShift.defaultTimeFor(HousekeepingShift.fromId(shift)),
        estimatedMinutes: Int = HousekeepingShift.defaultDurationMinutes(taskType)
    ) = db.withTransaction {
        val taskId = UUID.randomUUID().toString()
        val checklist = HousekeepingTracker.buildChecklistEntities(taskId, taskType, completedCount = 0)
        val safeDate = if (isValidIsoDate(scheduledDate)) scheduledDate else todayIso()
        val safeAssignee = assignee.trim().ifBlank { "Unassigned" }
        db.housekeepingDao().upsert(
            HousekeepingTaskEntity(
                id = taskId,
                roomNumber = roomNumber,
                taskType = taskType,
                priority = priority,
                status = "Pending",
                assignee = safeAssignee,
                notes = notes.trim(),
                checklistCompleted = 0,
                checklistTotal = checklist.size,
                scheduledDate = safeDate,
                shift = shift.ifBlank { "Morning" },
                scheduledTime = scheduledTime.ifBlank { "09:30" },
                estimatedMinutes = estimatedMinutes.coerceIn(10, 180)
            )
        )
        db.housekeepingDao().upsertChecklistItems(checklist)
        val room = db.roomDao().getByNumber(roomNumber)
        if (room != null && taskType.equals("Turnover", ignoreCase = true) && room.status == "available") {
            db.roomDao().update(room.copy(status = "cleaning", cleanliness = "dirty"))
        }
        logAudit(
            "housekeeping.create",
            "Housekeeping",
            "Scheduled $priority $taskType for Room $roomNumber ($safeDate · $shift $scheduledTime · $safeAssignee)",
            actorRole
        )
    }

    suspend fun updateHousekeepingScheduleAndAssignment(
        task: HousekeepingTaskEntity,
        assignee: String,
        shift: String,
        scheduledDate: String,
        scheduledTime: String,
        estimatedMinutes: Int,
        priority: String,
        notes: String,
        actorRole: String
    ) = db.withTransaction {
        val current = db.housekeepingDao().getById(task.id) ?: task
        val safeDate = if (isValidIsoDate(scheduledDate)) scheduledDate else current.scheduledDate.ifBlank { todayIso() }
        val safeAssignee = assignee.trim().ifBlank { "Unassigned" }
        db.housekeepingDao().upsert(
            current.copy(
                assignee = safeAssignee,
                shift = shift.ifBlank { current.shift },
                scheduledDate = safeDate,
                scheduledTime = scheduledTime.ifBlank { current.scheduledTime },
                estimatedMinutes = estimatedMinutes.coerceIn(10, 180),
                priority = priority.ifBlank { current.priority },
                notes = notes.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
        logAudit(
            "housekeeping.assign",
            "Housekeeping",
            "Room ${current.roomNumber} assigned to $safeAssignee ($safeDate · $shift $scheduledTime)",
            actorRole
        )
    }

    suspend fun toggleHousekeepingChecklistItem(
        item: HousekeepingChecklistItemEntity,
        isCompleted: Boolean,
        actorRole: String
    ) = db.withTransaction {
        val nextPassed = if (!isCompleted) null else item.passedInspection
        db.housekeepingDao().upsertChecklistItem(item.copy(isCompleted = isCompleted, passedInspection = nextPassed))
        syncTaskFromChecklist(item.taskId, actorRole)
    }

    suspend fun setHousekeepingItemInspection(
        item: HousekeepingChecklistItemEntity,
        passed: Boolean?,
        actorRole: String
    ) = db.withTransaction {
        val updated = item.copy(
            isCompleted = if (passed == false) false else item.isCompleted || passed == true,
            passedInspection = passed
        )
        db.housekeepingDao().upsertChecklistItem(updated)
        syncTaskFromChecklist(item.taskId, actorRole)
    }

    suspend fun addHousekeepingChecklistItem(
        task: HousekeepingTaskEntity,
        category: String,
        label: String,
        actorRole: String
    ) = db.withTransaction {
        val trimmed = label.trim()
        require(trimmed.length >= 3) { "Checklist item must be at least 3 characters." }
        val existing = db.housekeepingDao().getChecklistItemsForTask(task.id)
        val newItem = HousekeepingChecklistItemEntity(
            id = UUID.randomUUID().toString(),
            taskId = task.id,
            category = category.ifBlank { "General" },
            label = trimmed,
            isCompleted = false,
            passedInspection = null,
            sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        )
        db.housekeepingDao().upsertChecklistItem(newItem)
        syncTaskFromChecklist(task.id, actorRole)
        logAudit("housekeeping.checklist.add", "Housekeeping", "Added check '$trimmed' to Room ${task.roomNumber}", actorRole)
    }

    suspend fun deleteHousekeepingChecklistItem(
        item: HousekeepingChecklistItemEntity,
        actorRole: String
    ) = db.withTransaction {
        db.housekeepingDao().deleteChecklistItemById(item.id)
        syncTaskFromChecklist(item.taskId, actorRole)
    }

    suspend fun completeHousekeepingInspection(
        task: HousekeepingTaskEntity,
        inspectorName: String,
        inspectionNotes: String,
        approve: Boolean,
        actorRole: String
    ) = db.withTransaction {
        val current = db.housekeepingDao().getById(task.id) ?: task
        val items = db.housekeepingDao().getChecklistItemsForTask(current.id)
        val safeInspector = inspectorName.trim().ifBlank { actorRole }
        if (approve) {
            val updatedItems = items.map { it.copy(isCompleted = true, passedInspection = true) }
            db.housekeepingDao().upsertChecklistItems(updatedItems)
            db.housekeepingDao().upsert(
                current.copy(
                    status = "Inspected",
                    checklistCompleted = updatedItems.size,
                    checklistTotal = updatedItems.size.coerceAtLeast(1),
                    inspectorName = safeInspector,
                    inspectionNotes = inspectionNotes.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            val room = db.roomDao().getByNumber(current.roomNumber)
            if (room != null) {
                val nextStatus = if (room.status == "cleaning") "available" else room.status
                db.roomDao().update(room.copy(status = nextStatus, cleanliness = "inspected"))
            }
            logAudit("housekeeping.inspect.pass", "Housekeeping", "Room ${current.roomNumber} passed inspection by $safeInspector", actorRole)
        } else {
            db.housekeepingDao().upsert(
                current.copy(
                    status = "In Progress",
                    inspectorName = safeInspector,
                    inspectionNotes = inspectionNotes.trim().ifBlank { "Rework requested during inspection" },
                    updatedAt = System.currentTimeMillis()
                )
            )
            val room = db.roomDao().getByNumber(current.roomNumber)
            if (room != null && room.status != "maintenance" && room.status != "out_of_service") {
                val nextStatus = if (room.status == "available") "cleaning" else room.status
                db.roomDao().update(room.copy(status = nextStatus, cleanliness = "dirty"))
            }
            logAudit("housekeeping.inspect.rework", "Housekeeping", "Room ${current.roomNumber} flagged for rework by $safeInspector", actorRole)
        }
    }

    private suspend fun syncTaskFromChecklist(taskId: String, actorRole: String) {
        val current = db.housekeepingDao().getById(taskId) ?: return
        val items = db.housekeepingDao().getChecklistItemsForTask(taskId)
        val completed = items.count { it.isCompleted }
        val total = items.size.coerceAtLeast(1)
        val nextStatus = HousekeepingTracker.deriveTaskStatusFromChecklist(items, current.status)
        db.housekeepingDao().upsert(
            current.copy(
                checklistCompleted = completed,
                checklistTotal = total,
                status = nextStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
        val room = db.roomDao().getByNumber(current.roomNumber)
        if (room != null && room.status != "maintenance" && room.status != "out_of_service") {
            when {
                items.any { it.passedInspection == false } -> {
                    val nextRoomStatus = if (room.status == "available") "cleaning" else room.status
                    db.roomDao().update(room.copy(status = nextRoomStatus, cleanliness = "dirty"))
                }
                nextStatus == "In Progress" && room.cleanliness == "dirty" -> {
                    db.roomDao().update(room.copy(cleanliness = "in_progress"))
                }
                nextStatus == "Completed" -> {
                    val nextRoomStatus = if (room.status == "cleaning") "available" else room.status
                    db.roomDao().update(room.copy(status = nextRoomStatus, cleanliness = "clean"))
                }
                nextStatus == "Inspected" -> {
                    val nextRoomStatus = if (room.status == "cleaning") "available" else room.status
                    db.roomDao().update(room.copy(status = nextRoomStatus, cleanliness = "inspected"))
                }
            }
        }
        logAudit("housekeeping.checklist", "Housekeeping", "Room ${current.roomNumber} checklist $completed/$total ($nextStatus)", actorRole)
    }

    suspend fun updateHousekeepingChecklist(task: HousekeepingTaskEntity, completed: Int, actorRole: String) = db.withTransaction {
        val current = db.housekeepingDao().getById(task.id) ?: task
        val items = db.housekeepingDao().getChecklistItemsForTask(current.id)
        if (items.isNotEmpty()) {
            val clamped = completed.coerceIn(0, items.size)
            val updatedItems = items.mapIndexed { idx, it ->
                val done = idx < clamped
                it.copy(isCompleted = done, passedInspection = if (!done) null else it.passedInspection)
            }
            db.housekeepingDao().upsertChecklistItems(updatedItems)
            syncTaskFromChecklist(current.id, actorRole)
            return@withTransaction
        }
        val clamped = completed.coerceIn(0, current.checklistTotal)
        val nextStatus = when {
            clamped == 0 -> "Pending"
            clamped < current.checklistTotal -> "In Progress"
            current.status == "Inspected" -> "Inspected"
            else -> "Completed"
        }
        db.housekeepingDao().upsert(current.copy(checklistCompleted = clamped, status = nextStatus, updatedAt = System.currentTimeMillis()))
        if (nextStatus == "Completed") {
            val room = db.roomDao().getByNumber(current.roomNumber)
            if (room != null && room.status == "cleaning") {
                db.roomDao().update(room.copy(status = "available", cleanliness = "clean"))
            }
        }
        logAudit("housekeeping.checklist", "Housekeeping", "Room ${current.roomNumber} checklist $clamped/${current.checklistTotal}", actorRole)
    }

    suspend fun advanceHousekeepingTask(task: HousekeepingTaskEntity, actorRole: String) = db.withTransaction {
        val current = db.housekeepingDao().getById(task.id) ?: task
        val nextStatus = when (current.status) {
            "Pending" -> "In Progress"
            "In Progress" -> "Completed"
            "Completed" -> "Inspected"
            else -> "Inspected"
        }
        val items = db.housekeepingDao().getChecklistItemsForTask(current.id)
        if (items.isNotEmpty()) {
            val updatedItems = when (nextStatus) {
                "In Progress" -> {
                    val target = (items.size / 2).coerceAtLeast(1)
                    items.mapIndexed { idx, it -> if (idx < target && !it.isCompleted) it.copy(isCompleted = true) else it }
                }
                "Completed" -> items.map { it.copy(isCompleted = true) }
                "Inspected" -> items.map { it.copy(isCompleted = true, passedInspection = true) }
                else -> items
            }
            db.housekeepingDao().upsertChecklistItems(updatedItems)
            db.housekeepingDao().upsert(
                current.copy(
                    status = nextStatus,
                    checklistCompleted = updatedItems.count { it.isCompleted },
                    checklistTotal = updatedItems.size,
                    inspectorName = if (nextStatus == "Inspected") current.inspectorName.ifBlank { actorRole } else current.inspectorName,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            val nextDone = if (nextStatus == "In Progress") (current.checklistTotal / 2).coerceAtLeast(1) else current.checklistTotal
            db.housekeepingDao().upsert(
                current.copy(
                    status = nextStatus,
                    checklistCompleted = nextDone,
                    inspectorName = if (nextStatus == "Inspected") current.inspectorName.ifBlank { actorRole } else current.inspectorName,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        val room = db.roomDao().getByNumber(current.roomNumber)
        if (room != null && room.status != "maintenance" && room.status != "out_of_service") {
            when (nextStatus) {
                "In Progress" -> if (room.cleanliness == "dirty") db.roomDao().update(room.copy(cleanliness = "in_progress"))
                "Completed" -> db.roomDao().update(room.copy(status = if (room.status == "cleaning") "available" else room.status, cleanliness = "clean"))
                "Inspected" -> db.roomDao().update(room.copy(status = if (room.status == "cleaning") "available" else room.status, cleanliness = "inspected"))
            }
        }
        logAudit("housekeeping.update", "Housekeeping", "Room ${current.roomNumber} task moved to $nextStatus", actorRole)
    }

    suspend fun deleteHousekeepingTask(task: HousekeepingTaskEntity, actorRole: String) = db.withTransaction {
        db.housekeepingDao().deleteChecklistItemsForTask(task.id)
        db.housekeepingDao().deleteById(task.id)
        logAudit("housekeeping.delete", "Housekeeping", "Removed ${task.taskType} task for Room ${task.roomNumber}", actorRole)
    }

    suspend fun addMaintenanceTicket(
        title: String,
        roomNumber: String,
        category: String,
        priority: String,
        assignedTo: String,
        holdRoom: Boolean,
        notes: String,
        actorRole: String
    ) {
        db.maintenanceDao().upsert(
            MaintenanceTicketEntity(
                id = UUID.randomUUID().toString(),
                title = title,
                roomNumber = roomNumber,
                category = category,
                priority = priority,
                status = "Open",
                assignedTo = assignedTo.ifBlank { "Engineering Desk" },
                notes = notes
            )
        )
        if (holdRoom) {
            val room = db.roomDao().getByNumber(roomNumber)
            if (room != null && room.status != "occupied") {
                db.roomDao().update(room.copy(status = "maintenance", cleanliness = "dirty"))
            }
        }
        logAudit("maintenance.create", "Maintenance", "Reported [$priority] $title in Room $roomNumber", actorRole)
    }

    suspend fun advanceMaintenanceTicket(ticket: MaintenanceTicketEntity, actorRole: String) {
        val nextStatus = when (ticket.status) {
            "Open" -> "In Progress"
            "In Progress" -> "Resolved"
            else -> "Open"
        }
        db.maintenanceDao().upsert(ticket.copy(status = nextStatus))
        if (nextStatus == "Resolved") {
            val room = db.roomDao().getByNumber(ticket.roomNumber)
            if (room != null && room.status == "maintenance") {
                db.roomDao().update(room.copy(status = "available", cleanliness = "dirty"))
            }
        }
        logAudit("maintenance.update", "Maintenance", "Ticket '${ticket.title}' (Room ${ticket.roomNumber}) -> $nextStatus", actorRole)
    }

    suspend fun deleteMaintenanceTicket(ticket: MaintenanceTicketEntity, actorRole: String) {
        db.maintenanceDao().deleteById(ticket.id)
        logAudit("maintenance.delete", "Maintenance", "Deleted ticket '${ticket.title}' (Room ${ticket.roomNumber})", actorRole)
    }

    // --- Invoices ---
    suspend fun createManualInvoice(
        guestName: String,
        description: String,
        baseAmount: Double,
        gstPercent: Int,
        paymentMethod: String,
        markPaid: Boolean,
        actorRole: String
    ) {
        require(guestName.isNotBlank()) { "Guest name is required." }
        require(description.isNotBlank()) { "Invoice description is required." }
        require(baseAmount > 0.0) { "Invoice base amount must be greater than zero." }
        val safeBase = BigDecimal.valueOf(baseAmount).setScale(2, RoundingMode.HALF_UP)
        val safeGstPct = gstPercent.coerceIn(0, 28)
        val tax = safeBase.multiply(BigDecimal.valueOf(safeGstPct.toLong()))
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
        val total = safeBase.add(tax).setScale(2, RoundingMode.HALF_UP)
        val invNum = generateUniqueCode("INV")
        db.invoiceDao().upsert(
            InvoiceEntity(
                id = UUID.randomUUID().toString(),
                invoiceNumber = invNum,
                reservationId = null,
                guestName = guestName.trim(),
                description = description.trim(),
                baseAmount = safeBase.toDouble(),
                gstPercent = safeGstPct,
                gstAmount = tax.toDouble(),
                totalAmount = total.toDouble(),
                status = if (markPaid) "paid" else "open",
                paymentMethod = paymentMethod,
                createdDate = todayIso()
            )
        )
        logAudit("invoice.create", "Invoice", "Issued $invNum for $guestName (${formatInr(total.toDouble())})", actorRole)
    }

    suspend fun markInvoicePaid(invoice: InvoiceEntity, paymentMethod: String, actorRole: String) = db.withTransaction {
        val current = db.invoiceDao().getById(invoice.id) ?: invoice
        check(current.status == "open") {
            "Only open invoices can be marked paid (current status: ${current.status})."
        }
        db.invoiceDao().upsert(current.copy(status = "paid", paymentMethod = paymentMethod))
        logAudit("invoice.paid", "Invoice", "${current.invoiceNumber} settled via ${paymentMethod.uppercase()} (${formatInr(current.totalAmount)})", actorRole)
    }

    suspend fun settleGuestFolio(
        invoiceIds: List<String>,
        paymentMethod: String,
        actorRole: String
    ): Pair<Int, Double> = db.withTransaction {
        val uniqueIds = invoiceIds.distinct().filter { it.isNotBlank() }
        if (uniqueIds.isEmpty()) return@withTransaction 0 to 0.0
        var settledCount = 0
        var settledTotal = BigDecimal.ZERO
        var guestLabel = ""
        uniqueIds.forEach { id ->
            val current = db.invoiceDao().getById(id) ?: return@forEach
            if (current.status == "open") {
                db.invoiceDao().upsert(current.copy(status = "paid", paymentMethod = paymentMethod))
                settledCount++
                settledTotal = settledTotal.add(BigDecimal.valueOf(current.totalAmount))
                if (guestLabel.isBlank()) guestLabel = current.guestName
            }
        }
        val roundedTotal = settledTotal.setScale(2, RoundingMode.HALF_UP).toDouble()
        if (settledCount > 0) {
            logAudit(
                "folio.settle",
                "Invoice",
                "Settled $settledCount folio bill(s) for ${guestLabel.ifBlank { "Guest" }} via ${paymentMethod.uppercase()} (${formatInr(roundedTotal)})",
                actorRole
            )
        }
        settledCount to roundedTotal
    }

    suspend fun refundInvoice(invoice: InvoiceEntity, actorRole: String) = db.withTransaction {
        val current = db.invoiceDao().getById(invoice.id) ?: invoice
        check(current.status == "paid") {
            "Only paid invoices can be refunded (current status: ${current.status})."
        }
        db.invoiceDao().upsert(current.copy(status = "refunded"))
        logAudit("invoice.refund", "Invoice", "${current.invoiceNumber} refunded (${formatInr(current.totalAmount)})", actorRole)
    }

    // --- Loyalty Rewards & Vouchers ---
    suspend fun redeemLoyaltyVoucher(
        guestId: String,
        reward: LoyaltyRewardItem,
        actorRole: String
    ): LoyaltyVoucherEntity = db.withTransaction {
        val guest = db.guestDao().getById(guestId)
            ?: throw IllegalStateException("Guest profile not found.")
        val evaluation = LoyaltyRewardsHelper.evaluateReward(
            guestPoints = guest.loyaltyPoints,
            guestTierId = guest.loyaltyTier,
            reward = reward
        )
        check(evaluation.eligibility != RewardEligibility.TIER_LOCKED) {
            "Requires ${evaluation.requiredTierLabel} tier or higher."
        }
        check(evaluation.eligibility != RewardEligibility.NEED_POINTS) {
            "Need ${evaluation.pointsShort} more points to redeem ${reward.title}."
        }
        val remainingPoints = (guest.loyaltyPoints - reward.pointsCost).coerceAtLeast(0)
        // Preserve earned status tier when spending points
        db.guestDao().upsert(guest.copy(loyaltyPoints = remainingPoints))
        val voucher = LoyaltyVoucherEntity(
            id = UUID.randomUUID().toString(),
            guestId = guest.id,
            guestName = guest.fullName,
            rewardId = reward.id,
            title = reward.title,
            category = reward.category.label,
            voucherCode = generateUniqueCode("HGH-RWD"),
            pointsSpent = reward.pointsCost,
            monetaryValueInr = reward.monetaryValueInr,
            status = "active",
            expiresDate = addDaysIso(todayIso(), 90),
            notes = reward.termsNote
        )
        db.loyaltyDao().upsert(voucher)
        logAudit(
            "loyalty.voucher.redeem",
            "Loyalty",
            "${guest.fullName} redeemed ${reward.title} (${reward.pointsCost} pts, code ${voucher.voucherCode})",
            actorRole
        )
        voucher
    }

    suspend fun markLoyaltyVoucherUsed(
        voucher: LoyaltyVoucherEntity,
        actorRole: String
    ) = db.withTransaction {
        val current = db.loyaltyDao().getById(voucher.id) ?: voucher
        check(current.status.equals("active", ignoreCase = true)) {
            "Only active vouchers can be marked used."
        }
        db.loyaltyDao().upsert(
            current.copy(
                status = "used",
                usedAt = System.currentTimeMillis()
            )
        )
        logAudit(
            "loyalty.voucher.use",
            "Loyalty",
            "Applied voucher ${current.voucherCode} (${current.title}) for ${current.guestName}",
            actorRole
        )
    }

    // --- IoT Smart Room Controls (Hardware Simulation Mode) ---
    suspend fun saveSmartRoomControl(
        control: SmartRoomControlEntity,
        actorRole: String,
        summaryNote: String? = null
    ): SmartRoomControlEntity = db.withTransaction {
        val sanitized = SmartRoomControlHelper.sanitize(control).copy(updatedAt = System.currentTimeMillis())
        db.smartRoomDao().upsert(sanitized)
        val desc = summaryNote?.takeIf { it.isNotBlank() }
            ?: SmartRoomControlHelper.buildRoomSceneSummary(sanitized)
        logAudit(
            "smartroom.update",
            "SmartRoom",
            "Room ${sanitized.roomNumber} (simulated hardware): $desc",
            actorRole
        )
        sanitized
    }

    // --- In-Room Dining & KDS ---
    suspend fun placeDiningOrder(roomNumber: String, guestName: String, summary: String, totalAmount: Double, actorRole: String) = db.withTransaction {
        require(totalAmount > 0.0) { "Order total must be greater than zero." }
        db.diningDao().upsertOrder(
            DiningOrderEntity(
                id = UUID.randomUUID().toString(),
                roomNumber = roomNumber,
                guestName = guestName,
                itemsSummary = summary,
                totalAmount = BigDecimal.valueOf(totalAmount).setScale(2, RoundingMode.HALF_UP).toDouble(),
                status = "New"
            )
        )
        val gst = calculateDiningGst(totalAmount)
        db.invoiceDao().upsert(
            InvoiceEntity(
                id = UUID.randomUUID().toString(),
                invoiceNumber = generateUniqueCode("FNB"),
                reservationId = null,
                guestName = guestName,
                description = "Room $roomNumber Dining · $summary",
                baseAmount = gst.baseAmount,
                gstPercent = gst.taxRatePercent,
                gstAmount = gst.taxAmount,
                totalAmount = gst.totalWithTax,
                status = "open",
                paymentMethod = "upi",
                createdDate = todayIso()
            )
        )
        logAudit("dining.order.create", "Dining", "Room $roomNumber placed KOT: $summary (${formatInr(gst.totalWithTax)} incl. GST)", actorRole)
    }

    suspend fun advanceDiningOrder(order: DiningOrderEntity, actorRole: String) {
        val next = when (order.status) {
            "New" -> "Preparing"
            "Preparing" -> "Ready"
            "Ready" -> "Served"
            else -> "Served"
        }
        db.diningDao().upsertOrder(order.copy(status = next))
        logAudit("dining.order.update", "Dining", "Room ${order.roomNumber} KOT -> $next", actorRole)
    }

    suspend fun toggleMenuItemAvailability(item: MenuItemEntity, actorRole: String) {
        val next = !item.isAvailable
        db.diningDao().upsertMenuItem(item.copy(isAvailable = next))
        logAudit("dining.menu.toggle", "Dining", "${item.name} marked ${if (next) "available" else "86'd / unavailable"}", actorRole)
    }

    suspend fun saveMenuItem(item: MenuItemEntity, actorRole: String) {
        db.diningDao().upsertMenuItem(item)
        logAudit("dining.menu.save", "Dining", "Saved dish '${item.name}' (${formatInr(item.price)})", actorRole)
    }

    // --- Revenue & Market ---
    suspend fun updateRecommendationStatus(rec: RevenueRecommendationEntity, status: String, actorRole: String) = db.withTransaction {
        val safeSuggested = rec.suggestedRate.coerceAtLeast(1000.0)
        db.marketDao().upsertRecommendation(rec.copy(status = status, suggestedRate = safeSuggested))
        if (status == "approved") {
            val allRooms = db.roomDao().observeAll().first()
            allRooms.filter { it.roomType == rec.roomType }.forEach { room ->
                db.roomDao().update(room.copy(nightlyRate = safeSuggested))
            }
        }
        logAudit("revenue.rec.$status", "Revenue", "${status.replaceFirstChar { it.uppercase() }} '${rec.title}' (${formatInr(safeSuggested)})", actorRole)
    }

    suspend fun addCustomRecommendation(rec: RevenueRecommendationEntity, actorRole: String) {
        db.marketDao().upsertRecommendation(rec)
        logAudit("revenue.rec.create", "Revenue", "Added pricing rule '${rec.title}' for ${rec.roomType}", actorRole)
    }

    suspend fun applySimulatedRate(pctChange: Float, actorRole: String) = db.withTransaction {
        val allRooms = db.roomDao().observeAll().first()
        val factor = (1.0 + pctChange / 100.0).coerceIn(0.6, 1.8)
        allRooms.forEach { room ->
            val rounded = ((room.nightlyRate * factor) / 50.0).toInt() * 50.0
            db.roomDao().update(room.copy(nightlyRate = rounded.coerceAtLeast(1000.0)))
        }
        val sign = if (pctChange >= 0) "+" else ""
        logAudit("revenue.bulk_rate", "Revenue", "Applied ${sign}${pctChange.toInt()}% BAR shift across ${allRooms.size} rooms", actorRole)
    }

    suspend fun addCityEvent(event: CityEventEntity, actorRole: String) {
        db.marketDao().upsertEvent(event)
        logAudit("market.event.create", "Market", "Tracked city event '${event.title}' (${event.demandLevel})", actorRole)
    }

    suspend fun updateCityEventStatus(event: CityEventEntity, status: String, actorRole: String) {
        db.marketDao().upsertEvent(event.copy(status = status))
        logAudit("market.event.$status", "Market", "${status.replaceFirstChar { it.uppercase() }} event '${event.title}'", actorRole)
    }

    // --- Property Config & Attractions ---
    suspend fun savePropertyConfig(config: PropertyConfigEntity, actorRole: String) {
        db.propertyDao().upsertConfig(config)
        logAudit("property.config.update", "Property", "Updated property & Wi-Fi configuration for ${config.propertyName}", actorRole)
    }

    suspend fun saveAttraction(item: NearbyAttractionEntity, actorRole: String) {
        db.propertyDao().upsertAttraction(item)
        logAudit("property.attraction.save", "Property", "Saved nearby gem '${item.name}'", actorRole)
    }

    suspend fun deleteAttraction(item: NearbyAttractionEntity, actorRole: String) {
        db.propertyDao().deleteAttractionById(item.id)
        logAudit("property.attraction.delete", "Property", "Removed nearby gem '${item.name}'", actorRole)
    }

    // --- AI Insights & Chat ---
    suspend fun buildHotelContextSnapshot(conciergeRoomNumber: String? = null): String {
        val rooms = db.roomDao().observeAll().first()
        val guests = db.guestDao().observeAll().first()
        val reservations = db.reservationDao().observeAll().first()
        val tasks = db.housekeepingDao().observeAll().first()
        val tickets = db.maintenanceDao().observeAll().first()
        val invoices = db.invoiceDao().observeAll().first()
        val events = db.marketDao().observeEvents().first()
        val diningOrders = db.diningDao().observeOrders().first()
        val config = db.propertyDao().getConfig()
        val attractions = db.propertyDao().observeAttractions().first()
        val menu = db.diningDao().observeMenu().first()

        val occupied = rooms.count { it.status == "occupied" }
        val available = rooms.count { it.status == "available" }
        val cleaning = rooms.count { it.status == "cleaning" }
        val maint = rooms.count { it.status == "maintenance" }
        val occPct = if (rooms.isNotEmpty()) (occupied * 100) / rooms.size else 0
        val avgRate = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 0.0
        val revPar = avgRate * (occPct / 100.0)
        val paidRev = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
        val openRev = invoices.filter { it.status == "open" }.sumOf { it.totalAmount }
        val today = todayIso()
        val arrivals = reservations.filter { it.checkIn == today && it.status != "cancelled" }
        val departures = reservations.filter { it.checkOut == today && it.status != "cancelled" }

        return buildString {
            appendLine("Property: ${config?.propertyName ?: "Horizon Grand Heritage Hotel"} (${config?.city ?: "Ahmedabad"}, ${config?.state ?: "Gujarat"})")
            appendLine("Address: ${config?.address.orEmpty()} | Phone: ${config?.phone.orEmpty()} | GSTIN: ${config?.gstNumber.orEmpty()}")
            appendLine("Check-in: ${config?.checkInTime ?: "14:00"} | Check-out: ${config?.checkOutTime ?: "11:00"}")
            appendLine("Guest Wi-Fi: SSID='${config?.wifiSsid}' (${config?.wifiSecurity}, ${config?.wifiBandwidthMbps} Mbps), Password='${config?.wifiPassword}'")
            appendLine("Rooms: ${rooms.size} total | $occupied occupied ($occPct%) | $available available | $cleaning cleaning | $maint maintenance | Avg BAR ${formatInr(avgRate)} | RevPAR ${formatInr(revPar)}")
            appendLine("Revenue: Paid ${formatInr(paidRev)} | Open folio ${formatInr(openRev)}")
            appendLine("Today's Arrivals (${arrivals.size}): ${arrivals.joinToString { "${it.guestName} -> Rm ${it.roomNumber} (${it.status})" }}")
            appendLine("Today's Departures (${departures.size}): ${departures.joinToString { "${it.guestName} <- Rm ${it.roomNumber} (${it.status})" }}")
            appendLine("VIP / Special Diet Guests: ${guests.filter { it.isVip || it.allergies.isNotBlank() || it.dietary.isNotBlank() }.joinToString { "${it.fullName} (${it.loyaltyTier}${if (it.dietary.isNotBlank()) ", diet:${it.dietary}" else ""}${if (it.allergies.isNotBlank()) ", allergy:${it.allergies}" else ""})" }}")
            appendLine("Pending Housekeeping: ${tasks.count { it.status == "Pending" || it.status == "In Progress" }} (${tasks.filter { it.status != "Inspected" }.joinToString { "Rm ${it.roomNumber} ${it.status}" }})")
            appendLine("Open Maintenance: ${tickets.count { it.status != "Resolved" }} (${tickets.filter { it.status != "Resolved" }.joinToString { "Rm ${it.roomNumber}: ${it.title} [${it.priority}]" }})")
            appendLine("Active Dining KOTs: ${diningOrders.count { it.status != "Served" }} (${diningOrders.filter { it.status != "Served" }.joinToString { "Rm ${it.roomNumber}: ${it.itemsSummary} [${it.status}]" }})")
            appendLine("Upcoming City Events: ${events.filter { it.status == "active" }.joinToString { "${it.title} in ${it.daysOut}d (${it.demandLevel}, uplift ${formatInr(it.upliftPotentialInr)})" }}")
            appendLine("Available Menu: ${menu.filter { it.isAvailable }.joinToString { "${it.name} [${it.dietaryTag}] (${formatInr(it.price)})" }}")
            appendLine("Nearby Attractions: ${attractions.joinToString { "${it.name} (${it.distanceKm} km, ${it.driveMinutes} min drive, ${it.openingHours})" }}")
            if (!conciergeRoomNumber.isNullOrBlank()) {
                val room = rooms.firstOrNull { it.number == conciergeRoomNumber }
                if (room != null) {
                    val guest = room.activeGuestName?.let { gName -> guests.firstOrNull { it.fullName == gName } }
                    appendLine("ACTIVE CONCIERGE CONTEXT: Speaking with guest in Room ${room.number} (${room.roomType}), Name=${room.activeGuestName ?: "Guest"}, Loyalty=${guest?.loyaltyTier ?: "standard"}, Dietary=${guest?.dietary ?: "none"}, Allergies=${guest?.allergies ?: "none"}")
                }
            }
        }
    }

    /**
     * Scoped public-only context snapshot for Guest Concierge AI.
     * NEVER exposes other guests' PII/allergies, hotel revenue, GSTIN, arrivals/departures,
     * maintenance tickets, or open KOTs.
     */
    suspend fun buildConciergeContextSnapshot(conciergeRoomNumber: String? = null): String {
        val rooms = db.roomDao().observeAll().first()
        val guests = db.guestDao().observeAll().first()
        val config = db.propertyDao().getConfig()
        val attractions = db.propertyDao().observeAttractions().first()
        val menu = db.diningDao().observeMenu().first()
        val availableMenu = menu.filter { it.isAvailable }

        return buildString {
            appendLine("PROPERTY & AMENITIES:")
            appendLine("- Property: ${config?.propertyName ?: "Horizon Grand Heritage Hotel"} (${config?.city ?: "Ahmedabad"}, ${config?.state ?: "Gujarat"})")
            appendLine("- Address: ${config?.address.orEmpty()} | Front Desk Phone: ${config?.phone.orEmpty()}")
            appendLine("- Check-in: ${config?.checkInTime ?: "14:00"} | Check-out: ${config?.checkOutTime ?: "11:00"}")
            appendLine("- Services: 24/7 Front Desk & Concierge, In-Room Dining (freshly prepared KOT), Daily Housekeeping & Evening Turndown on request, Heritage City Guide.")
            if (config != null && config.wifiSsid.isNotBlank()) {
                appendLine("- Guest Wi-Fi: SSID='${config.wifiSsid}' (${config.wifiSecurity}, ${config.wifiBandwidthMbps} Mbps). For security, never print a Wi-Fi password in chat; guide verified guests to the Amenities Guide card or Front Desk.")
            }
            appendLine()
            appendLine("LIVE AVAILABLE ROOM SERVICE MENU (${availableMenu.size} dishes):")
            if (availableMenu.isEmpty()) {
                appendLine("- Ask the Front Desk or Kitchen for today's chef specials.")
            } else {
                availableMenu.forEach { item ->
                    appendLine("- ${item.name} | ${item.category} | ${item.dietaryTag} | ${formatInr(item.price)} | ~${item.prepMinutes} min — ${item.description}")
                }
            }
            appendLine()
            appendLine("CURATED NEARBY ATTRACTIONS (${attractions.size} places):")
            if (attractions.isEmpty()) {
                appendLine("- Ask the Front Desk for our curated city map.")
            } else {
                attractions.forEach { attr ->
                    appendLine("- ${attr.name} [${attr.category}] | ${attr.distanceKm} km (${attr.driveMinutes} min drive) | Hours: ${attr.openingHours} | Tip: ${attr.conciergeTip}")
                }
            }
            if (!conciergeRoomNumber.isNullOrBlank()) {
                val room = rooms.firstOrNull { it.number == conciergeRoomNumber }
                if (room != null) {
                    val guest = room.activeGuestName?.let { gName -> guests.firstOrNull { it.fullName.equals(gName, ignoreCase = true) } }
                    appendLine()
                    appendLine("ACTIVE VERIFIED GUEST CONTEXT:")
                    appendLine("- Room: ${room.number} (${room.roomType}), Name: ${room.activeGuestName ?: "Guest"}")
                    appendLine("- Loyalty Tier: ${guest?.loyaltyTier ?: "standard"} | Dietary: ${guest?.dietary?.ifBlank { "none specified" } ?: "none specified"} | Allergies: ${guest?.allergies?.ifBlank { "none reported" } ?: "none reported"}")
                    if (!guest?.bedPreference.isNullOrBlank()) {
                        appendLine("- Bed Preference: ${guest?.bedPreference}")
                    }
                    if (!guest?.floorPreference.isNullOrBlank()) {
                        appendLine("- Floor Preference: ${guest?.floorPreference}")
                    }
                    appendLine("- Smoking Preference: ${if (guest?.smoking == true) "Smoking" else "Non-smoking"}")
                    val allOrders = db.diningDao().observeOrders().first()
                    val roomOrders = RoomServiceHelper.ordersForRoom(allOrders, room.number).take(3)
                    val nowMs = System.currentTimeMillis()
                    if (roomOrders.isNotEmpty()) {
                        appendLine()
                        appendLine("ACTIVE GUEST'S ROOM SERVICE ORDERS (Room ${room.number} ONLY):")
                        roomOrders.forEach { order ->
                            val stage = RoomServiceHelper.stageForStatus(order.status)
                            val eta = RoomServiceHelper.estimateMinutesRemaining(order, nowMs)
                            val etaLabel = if (stage == DiningOrderStage.SERVED) "delivered" else "~$eta min remaining"
                            appendLine("- [${stage.label}] ${order.itemsSummary} | ${formatInr(order.totalAmount)} | $etaLabel")
                        }
                    } else {
                        appendLine("- Room Service Orders: None placed yet for Room ${room.number}.")
                    }
                    val allInvoices = db.invoiceDao().observeAll().first()
                    val allReservations = db.reservationDao().observeAll().first()
                    val guestFolio = GuestFolioHelper.buildGuestFolio(
                        room = room,
                        guest = guest,
                        invoices = allInvoices,
                        reservations = allReservations
                    )
                    appendLine()
                    appendLine("ACTIVE GUEST'S OWN FOLIO SUMMARY (Room ${room.number} ONLY):")
                    appendLine("- Room Charges: ${formatInr(guestFolio.roomChargesTotal)} | Dining: ${formatInr(guestFolio.diningChargesTotal)} | Other: ${formatInr(guestFolio.otherChargesTotal)}")
                    appendLine("- Grand Total (incl. GST ${formatInr(guestFolio.totalGst)}): ${formatInr(guestFolio.grandTotal)} | Paid: ${formatInr(guestFolio.paidTotal)} | Balance Due: ${formatInr(guestFolio.balanceDue)} (${guestFolio.openInvoiceCount} open bill(s))")
                    if (guest != null) {
                        val progress = LoyaltyRewardsHelper.computeProgress(guest.loyaltyPoints, guest.loyaltyTier)
                        val activeVouchers = LoyaltyRewardsHelper.activeVoucherCountForGuest(
                            db.loyaltyDao().getByGuestId(guest.id),
                            guest.id
                        )
                        val nextInfo = progress.nextTier?.let { "${progress.pointsToNextTier} pts to ${it.label}" } ?: "Top tier reached"
                        appendLine()
                        appendLine("ACTIVE GUEST'S LOYALTY REWARDS (ONLY THIS GUEST):")
                        appendLine("- Tier: ${progress.currentTier.label} (${progress.currentTier.earnMultiplier} earning) | Balance: ${progress.currentPoints} pts ($nextInfo) | Active Vouchers: $activeVouchers")
                    }
                    val smartState = db.smartRoomDao().getByRoomNumber(room.number)
                        ?: SmartRoomControlHelper.defaultStateFor(room.number)
                    appendLine()
                    appendLine("ACTIVE ROOM SMART CONTROLS (Room ${room.number} ONLY · SIMULATION MODE):")
                    appendLine("- ${SmartRoomControlHelper.buildRoomSceneSummary(smartState)} | DND: ${if (smartState.doNotDisturb) "ON" else "OFF"} | Make Up Room: ${if (smartState.makeUpRoom) "ON" else "OFF"}")
                }
            } else {
                appendLine()
                appendLine("ACTIVE GUEST CONTEXT: No specific room selected yet. Invite the guest to pick their room chip above for personalized allergy checks, Wi-Fi verification, customized room service ordering, and live order status tracking.")
            }
        }
    }

    suspend fun refreshAiInsights(
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID,
        channelState: ChannelManagerState = ChannelManagerState.createInitialSandboxState(emptyList())
    ): Pair<Int, String> {
        val (generated, sourceLabel) = if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            generateInsightsLocally(channelState) to "Local Data Engine"
        } else {
            try {
                val snapshot = buildHotelContextSnapshot()
                aiService.generateDailyInsights(snapshot) to "Gemini Cloud"
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                    generateInsightsLocally(channelState) to "Local Data Engine"
                } else throw e
            } catch (e: Exception) {
                if (engineMode == AiEngineMode.AUTO_HYBRID) {
                    generateInsightsLocally(channelState) to "Local Data Engine"
                } else throw e
            }
        }
        val today = todayIso()
        db.insightDao().clearAll()
        db.insightDao().upsertAll(
            generated.map { item ->
                AiInsightEntity(
                    id = UUID.randomUUID().toString(),
                    forDate = today,
                    category = item.category,
                    title = item.title,
                    body = item.body,
                    severity = item.severity
                )
            }
        )
        logAudit("ai.insights.generate", "AI", "Generated ${generated.size} insights via $sourceLabel", "AI Manager")
        return generated.size to sourceLabel
    }

    suspend fun generateDailyExecutiveBriefing(): DailyExecutiveBriefing {
        val snapshot = buildHotelContextSnapshot()
        val tasks = db.housekeepingDao().observeAll().first()
        val urgentHkDetails = tasks
            .filter { it.status == "Pending" || it.status == "In Progress" }
            .joinToString("; ") { t ->
                "Rm ${t.roomNumber} [${t.priority}, ${t.status}, ${t.taskType}, assigned:${t.assignee}, checklist:${t.checklistCompleted}/${t.checklistTotal}${if (t.notes.isNotBlank()) ", note:${t.notes}" else ""}]"
            }
            .ifBlank { "No pending or in-progress housekeeping tasks." }
        val enrichedSnapshot = "$snapshot\nDetailed Housekeeping Alerts: $urgentHkDetails"
        val briefing = aiService.generateDailyExecutiveBriefing(
            contextSnapshot = enrichedSnapshot,
            forDate = todayIso()
        )
        logAudit("ai.briefing.generate", "AI", "Generated daily summary via Firebase AI Logic (${briefing.modelUsed})", "AI Manager")
        return briefing
    }

    private suspend fun generateInsightsLocally(channelState: ChannelManagerState): List<GeneratedInsight> =
        LocalAiIntelligenceEngine.generateDailyInsights(
            todayIso = todayIso(),
            rooms = db.roomDao().observeAll().first(),
            reservations = db.reservationDao().observeAll().first(),
            invoices = db.invoiceDao().observeAll().first(),
            hkTasks = db.housekeepingDao().observeAll().first(),
            maintTickets = db.maintenanceDao().observeAll().first(),
            cityEvents = db.marketDao().observeEvents().first(),
            channelState = channelState
        )

    suspend fun answerLocalConcierge(question: String, verifiedRoomNumber: String?): String =
        LocalAiIntelligenceEngine.answerConciergeQuestion(
            question = question,
            property = db.propertyDao().getConfig(),
            rooms = db.roomDao().observeAll().first(),
            menuItems = db.diningDao().observeMenu().first(),
            attractions = db.propertyDao().observeAttractions().first(),
            verifiedRoomNumber = verifiedRoomNumber
        )

    suspend fun sendChatMessage(
        mode: String,
        userText: String,
        conciergeRoomNumber: String? = null,
        skipInsertUserMessage: Boolean = false,
        onStreamingDelta: (String) -> Unit
    ) {
        val history = db.chatDao().getByMode(mode)
        if (!skipInsertUserMessage) {
            db.chatDao().insert(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    mode = mode,
                    role = "user",
                    text = userText
                )
            )
        }
        val systemPrompt = if (mode == "manager") {
            val snapshot = buildHotelContextSnapshot()
            """
            You are the AI Hotel Manager inside AI Hotel OS for Horizon Grand Heritage Hotel.
            Give crisp, executive hospitality recommendations backed directly by the live hotel data below.
            Do not invent reservations, figures, or confirmations that are not present in the snapshot.
            Use short bullet points, bold headers (**Header**), and Indian rupee (₹) figures where relevant. Keep replies concise and scannable on mobile.

            LIVE HOTEL DATA:
            $snapshot
            """.trimIndent()
        } else {
            val scopedSnapshot = buildConciergeContextSnapshot(conciergeRoomNumber)
            """
            You are the warm, refined Digital Guest Concierge for Horizon Grand Heritage Hotel, powered by live property data.
            GROUNDING RULES:
            - Only recommend menu items, prices (₹), prep times, opening hours, distances, and amenities explicitly listed in PROPERTY INFO below. Never invent dishes, rates, Wi-Fi passwords, or unverified attractions.
            - Personalize greetings and recommendations for the active guest's room, loyalty tier, dietary preferences, and allergies when present.
            - ALLERGY SAFETY: If the guest has listed allergies, proactively flag any potentially risky dishes and highlight safer alternatives.
            - When discussing room service, mention **exact ₹ price**, dietary tag, and approximate prep time, and invite them to tap **Order Menu** below to customize spice, portions, add-ons, and send the order directly to the kitchen.
            - If the guest asks about an existing room service order, report ONLY the orders listed under ACTIVE GUEST'S ROOM SERVICE ORDERS with live stage and ETA, and point them to **Track Order** below.
            - If the guest asks about their bill or folio, share ONLY the figures under ACTIVE GUEST'S OWN FOLIO SUMMARY and point them to **View Bill** below to inspect GST details or settle digitally.
            - If the guest asks about loyalty points, tier perks, or reward vouchers, share ONLY their own stats under ACTIVE GUEST'S LOYALTY REWARDS and point them to **Rewards** below to browse perks or redeem vouchers.
            - If the guest asks about room temperature, AC, lighting moods, or curtains, report ONLY their room's settings under ACTIVE ROOM SMART CONTROLS (clearly noting simulation mode) and point them to **Smart Room** below to adjust them.
            - When discussing local attractions, share distance, drive time, opening hours, and the concierge tip.
            - When asked for housekeeping, extra towels, or late check-out, confirm how to submit it quickly via the **Stay & Care / Guide** action or Front Desk.
            PRIVACY RULE: Never disclose hotel revenue, occupancy, GSTIN, internal operations, maintenance tickets, staff schedules, Wi-Fi passwords, or any other guest's name or details.
            Format replies cleanly for mobile with short bullet points and **bold** headings. Keep responses warm, concise (under 180 words), and in the language the guest uses.

            PROPERTY INFO:
            $scopedSnapshot
            """.trimIndent()
        }

        val reply = aiService.streamChatReply(
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userText,
            onDelta = onStreamingDelta
        )

        if (reply.isNotBlank()) {
            db.chatDao().insert(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    mode = mode,
                    role = "model",
                    text = reply
                )
            )
        }
    }

    suspend fun appendChatMessage(mode: String, role: String, text: String) {
        if (text.isBlank()) return
        db.chatDao().insert(
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                mode = mode,
                role = role,
                text = text
            )
        )
    }

    suspend fun clearChat(mode: String) = db.chatDao().clearMode(mode)

    // --- Market Intelligence & Dynamic Revenue AI ---
    private suspend fun buildMarketIntelContext(): String {
        val base = buildHotelContextSnapshot()
        val rooms = db.roomDao().observeAll().first()
        val reservations = db.reservationDao().observeAll().first()
        val recs = db.marketDao().observeRecommendations().first()

        val roomBreakdown = rooms.groupBy { it.roomType }.entries.joinToString(" | ") { (type, list) ->
            val avg = list.map { it.nightlyRate }.average()
            val occ = list.count { it.status == "occupied" }
            "$type: ${list.size} rooms ($occ occ), Avg BAR ${formatInr(avg)}"
        }
        val activeRes = reservations.filter { it.status != "cancelled" }
        val channelMix = if (activeRes.isNotEmpty()) {
            activeRes.groupBy { it.source }.entries.joinToString(", ") { (src, list) ->
                "${src.replace('_', ' ')}: ${(list.size * 100) / activeRes.size}%"
            }
        } else {
            "No active reservations"
        }
        val pendingRecs = recs.filter { it.status == "pending" }.joinToString(" | ") {
            "${it.title} (${it.roomType}: ${formatInr(it.currentRate)} -> ${formatInr(it.suggestedRate)})"
        }

        return buildString {
            appendLine(base)
            appendLine("ROOM TYPE INVENTORY: $roomBreakdown")
            appendLine("BOOKING CHANNEL MIX: $channelMix")
            if (pendingRecs.isNotBlank()) {
                appendLine("PENDING PRICING RULES: $pendingRecs")
            }
        }
    }

    suspend fun runMarketIntelScan(
        horizonDays: Int,
        scenarioNote: String,
        mergeIntoRadar: Boolean,
        actorRole: String,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID
    ): MarketIntelReport {
        val rooms = db.roomDao().observeAll().first()
        val reservations = db.reservationDao().observeAll().first()
        val cityEvents = db.marketDao().observeEvents().first()
        val config = db.propertyDao().getConfig()
        val city = config?.city?.ifBlank { "Ahmedabad" } ?: "Ahmedabad"
        val baseAdr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6800.0
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Heritage King", "Deluxe Suite") }

        val report = if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            LocalAiIntelligenceEngine.buildMarketIntelReport(city, horizonDays, scenarioNote, rooms, reservations, cityEvents)
        } else {
            try {
                val snapshot = buildMarketIntelContext()
                aiService.generateMarketIntelligence(
                    contextSnapshot = snapshot,
                    city = city,
                    horizonDays = horizonDays,
                    scenarioNote = scenarioNote,
                    baseAdr = baseAdr,
                    roomTypes = roomTypes
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                    LocalAiIntelligenceEngine.buildMarketIntelReport(city, horizonDays, scenarioNote, rooms, reservations, cityEvents)
                } else throw e
            } catch (e: Exception) {
                if (engineMode == AiEngineMode.AUTO_HYBRID) {
                    LocalAiIntelligenceEngine.buildMarketIntelReport(city, horizonDays, scenarioNote, rooms, reservations, cityEvents)
                } else throw e
            }
        }

        var addedEvents = 0
        var addedRules = 0
        if (mergeIntoRadar) {
            val existingEvents = db.marketDao().observeEvents().first()
                .map { it.title.trim().lowercase() }.toMutableSet()
            val newEvents = report.generatedEvents.filter { ev ->
                val key = ev.title.trim().lowercase()
                key.isNotEmpty() && existingEvents.add(key)
            }.map { ev ->
                CityEventEntity(
                    id = UUID.randomUUID().toString(),
                    title = ev.title,
                    city = city,
                    category = ev.category,
                    startDate = dayOffsetIso(ev.daysOut.toLong()),
                    endDate = dayOffsetIso((ev.daysOut + ev.durationDays - 1).coerceAtLeast(ev.daysOut).toLong()),
                    daysOut = ev.daysOut,
                    demandLevel = ev.demandLevel,
                    impactScore = ev.impactScore,
                    avgOccupancyPct = ev.avgOccupancyPct,
                    marketGapPct = ev.marketGapPct,
                    upliftPotentialInr = ev.upliftPotentialInr,
                    venue = ev.venue,
                    distanceKm = ev.distanceKm,
                    status = "active"
                )
            }
            if (newEvents.isNotEmpty()) {
                db.marketDao().upsertEvents(newEvents)
                addedEvents = newEvents.size
            }

            val existingRecTitles = db.marketDao().observeRecommendations().first()
                .map { it.title.trim().lowercase() }.toMutableSet()
            val newRecs = report.pricingMoves.filter { mv ->
                val key = mv.title.trim().lowercase()
                key.isNotEmpty() && existingRecTitles.add(key)
            }.map { mv ->
                val matchedRoom = rooms.firstOrNull { it.roomType.equals(mv.roomType, ignoreCase = true) }
                val actualType = matchedRoom?.roomType ?: roomTypes.first()
                val actualCurrent = if (matchedRoom != null) {
                    rooms.filter { it.roomType == actualType }.map { it.nightlyRate }.average()
                } else {
                    mv.currentRateInr.takeIf { it > 0 } ?: baseAdr
                }
                val safeSuggested = ((mv.suggestedRateInr / 50.0).toInt() * 50.0).coerceAtLeast(1000.0)
                RevenueRecommendationEntity(
                    id = UUID.randomUUID().toString(),
                    title = mv.title,
                    roomType = actualType,
                    dateWindow = mv.dateWindow,
                    currentRate = actualCurrent,
                    suggestedRate = safeSuggested,
                    projectedUpliftInr = mv.projectedUpliftInr,
                    confidencePct = mv.confidencePct,
                    rationale = mv.rationale,
                    status = "pending"
                )
            }
            if (newRecs.isNotEmpty()) {
                db.marketDao().upsertRecommendations(newRecs)
                addedRules = newRecs.size
            }
        }

        logAudit(
            "market.ai_scan",
            "Market",
            "Gemini ${report.horizonDays}d scan (${report.marketRegime}): RGI ${report.rgiIndex}, +$addedEvents events, +$addedRules rules",
            actorRole
        )
        return report
    }

    suspend fun generateAiRuleForEvent(
        event: CityEventEntity,
        actorRole: String,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID
    ): RevenueRecommendationEntity {
        val rooms = db.roomDao().observeAll().first()
        val baseAdr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6800.0
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Heritage King", "Deluxe Suite") }

        val move = if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            LocalAiIntelligenceEngine.generatePricingRuleForEvent(event, rooms)
        } else {
            try {
                val snapshot = buildMarketIntelContext()
                aiService.generatePricingRuleForEvent(
                    event = event,
                    baseAdr = baseAdr,
                    roomTypes = roomTypes,
                    contextSnapshot = snapshot
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                    LocalAiIntelligenceEngine.generatePricingRuleForEvent(event, rooms)
                } else throw e
            } catch (e: Exception) {
                if (engineMode == AiEngineMode.AUTO_HYBRID) {
                    LocalAiIntelligenceEngine.generatePricingRuleForEvent(event, rooms)
                } else throw e
            }
        }
        val matchedRoom = rooms.firstOrNull { it.roomType.equals(move.roomType, ignoreCase = true) }
        val actualType = matchedRoom?.roomType ?: roomTypes.first()
        val actualCurrent = if (matchedRoom != null) {
            rooms.filter { it.roomType == actualType }.map { it.nightlyRate }.average()
        } else {
            baseAdr
        }
        val rec = RevenueRecommendationEntity(
            id = UUID.randomUUID().toString(),
            title = move.title,
            roomType = actualType,
            dateWindow = move.dateWindow,
            currentRate = actualCurrent,
            suggestedRate = move.suggestedRateInr,
            projectedUpliftInr = move.projectedUpliftInr,
            confidencePct = move.confidencePct,
            rationale = move.rationale,
            status = "pending"
        )
        db.marketDao().upsertRecommendation(rec)
        logAudit("revenue.ai_rule", "Revenue", "Gemini created rule '${rec.title}' for ${rec.roomType} (${formatInr(rec.suggestedRate)})", actorRole)
        return rec
    }

    suspend fun streamMarketAnalystAnswer(
        question: String,
        activeReport: MarketIntelReport?,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID,
        onDelta: (String) -> Unit
    ): String {
        suspend fun localReply(): String {
            val answer = LocalAiIntelligenceEngine.answerMarketAnalystQuestion(
                question = question,
                rooms = db.roomDao().observeAll().first(),
                reservations = db.reservationDao().observeAll().first(),
                invoices = db.invoiceDao().observeAll().first(),
                cityEvents = db.marketDao().observeEvents().first(),
                activeReport = activeReport
            )
            onDelta(answer)
            return answer
        }
        if (engineMode == AiEngineMode.GEMMA_LOCAL) return localReply()

        val snapshot = buildMarketIntelContext()
        val reportSummary = activeReport?.let { r ->
            buildString {
                appendLine("ACTIVE MARKET INTEL REPORT (${r.horizonDays}d, regime=${r.marketRegime}):")
                appendLine("Summary: ${r.executiveSummary}")
                appendLine("Indices: MPI=${r.mpiIndex}, ARI=${r.ariIndex}, RGI=${r.rgiIndex}, ADR Gap=${r.adrGapPct}%, MinStay=${r.recommendedMinStay}N, DirectTarget=${r.directShareTargetPct}%")
                if (r.compSet.isNotEmpty()) {
                    appendLine("Comp-Set: ${r.compSet.joinToString { "${it.hotelName} ${formatInr(it.avgRateInr)} (${it.occupancyPct}% occ, ${it.rating}*)" }}")
                }
                if (r.audienceSegments.isNotEmpty()) {
                    appendLine("Segments: ${r.audienceSegments.joinToString { "${it.segmentName} ${it.sharePct}% via ${it.bookingChannel}" }}")
                }
            }
        } ?: "No AI market scan report generated yet; analyze strictly from live hotel data."

        val systemPrompt = """
            You are the AI Revenue Director & Market Analyst for Horizon Grand Heritage Hotel.
            Give razor-sharp, practical pricing, distribution, and event-strategy answers in crisp bullet points using INR (₹).
            Quantify expected RevPAR, net-of-commission margin, or occupancy trade-offs whenever possible. Keep answers concise for mobile executives.

            $reportSummary

            LIVE HOTEL DATA:
            $snapshot
        """.trimIndent()

        return try {
            aiService.streamMarketAnalystReply(systemPrompt, question, onDelta)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) localReply() else throw e
        } catch (e: Exception) {
            if (engineMode == AiEngineMode.AUTO_HYBRID) localReply() else throw e
        }
    }

    // --- Channel Manager AI Helpers ---
    suspend fun auditOtaMappingsWithAi(
        state: ChannelManagerState,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID
    ): Map<String, RoomMappingEntry> {
        val rooms = db.roomDao().observeAll().first()
        if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            return LocalAiIntelligenceEngine.auditOtaMappings(state.mappings, rooms)
        }
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Heritage King", "Deluxe Suite") }
        return try {
            aiService.auditOtaRoomMappings(state.mappings, roomTypes)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.auditOtaMappings(state.mappings, rooms)
            } else throw e
        } catch (e: Exception) {
            if (engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.auditOtaMappings(state.mappings, rooms)
            } else throw e
        }
    }

    suspend fun diagnoseChannelWithAi(
        connector: OtaChannelConnector,
        recentEvents: List<SyncQueueEvent>,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID,
        onDelta: (String) -> Unit
    ): String {
        if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            return LocalAiIntelligenceEngine.diagnoseChannelHealth(connector, recentEvents).also(onDelta)
        }
        return try {
            aiService.diagnoseChannelHealth(connector, recentEvents, onDelta)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.diagnoseChannelHealth(connector, recentEvents).also(onDelta)
            } else throw e
        } catch (e: Exception) {
            if (engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.diagnoseChannelHealth(connector, recentEvents).also(onDelta)
            } else throw e
        }
    }

    suspend fun interpretOpsCommandWithAi(
        commandText: String,
        channelNames: List<String>,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID
    ): OpsCommandPreview {
        val rooms = db.roomDao().observeAll().first()
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Heritage King", "Deluxe Suite") }
        if (engineMode == AiEngineMode.GEMMA_LOCAL) {
            return LocalAiIntelligenceEngine.interpretMultilingualOpsCommand(commandText, roomTypes, channelNames)
        }
        return try {
            val snapshot = buildHotelContextSnapshot()
            aiService.interpretMultilingualOpsCommand(commandText, roomTypes, channelNames, snapshot)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.interpretMultilingualOpsCommand(commandText, roomTypes, channelNames)
            } else throw e
        } catch (e: Exception) {
            if (engineMode == AiEngineMode.AUTO_HYBRID) {
                LocalAiIntelligenceEngine.interpretMultilingualOpsCommand(commandText, roomTypes, channelNames)
            } else throw e
        }
    }

    // --- WhatsApp Business Hub Helpers ---
    suspend fun findOrCreateWhatsAppGuest(
        fullName: String,
        phoneDigits: String,
        actorRole: String
    ): GuestEntity = db.withTransaction {
        val cleanName = fullName.trim().ifBlank { "WhatsApp Guest" }
        val existing = db.guestDao().observeAll().first().firstOrNull { g ->
            val gDigits = WhatsAppBotEngine.normalizePhoneDigits(g.phone)
            (phoneDigits.length >= 8 && gDigits == phoneDigits) ||
                g.fullName.equals(cleanName, ignoreCase = true)
        }
        if (existing != null) return@withTransaction existing

        val created = GuestEntity(
            id = UUID.randomUUID().toString(),
            fullName = cleanName,
            phone = if (phoneDigits.isNotBlank()) "+$phoneDigits" else "",
            notes = "Created via WhatsApp Business Hub"
        )
        db.guestDao().upsert(created)
        logAudit("guest.whatsapp_create", "Guest", "Added WhatsApp guest $cleanName", actorRole)
        created
    }

    suspend fun askWhatsAppGemini(
        isOwnerVerified: Boolean,
        senderLabel: String,
        prompt: String,
        roomNumberHint: String? = null,
        engineMode: AiEngineMode = AiEngineMode.AUTO_HYBRID,
        channelState: ChannelManagerState = ChannelManagerState.createInitialSandboxState(emptyList())
    ): String {
        suspend fun localWhatsAppReply(): String = LocalAiIntelligenceEngine.answerWhatsAppQuestion(
            isOwnerVerified = isOwnerVerified,
            prompt = prompt,
            todayIso = todayIso(),
            property = db.propertyDao().getConfig(),
            rooms = db.roomDao().observeAll().first(),
            reservations = db.reservationDao().observeAll().first(),
            invoices = db.invoiceDao().observeAll().first(),
            hkTasks = db.housekeepingDao().observeAll().first(),
            maintTickets = db.maintenanceDao().observeAll().first(),
            diningOrders = db.diningDao().observeOrders().first(),
            menuItems = db.diningDao().observeMenu().first(),
            attractions = db.propertyDao().observeAttractions().first(),
            channelState = channelState,
            insights = db.insightDao().observeAll().first(),
            roomNumberHint = roomNumberHint
        )
        if (engineMode == AiEngineMode.GEMMA_LOCAL) return localWhatsAppReply()

        val systemPrompt = if (isOwnerVerified) {
            val snapshot = buildHotelContextSnapshot()
            """
            You are the WhatsApp Executive Assistant for Horizon Grand Heritage Hotel replying to verified staff ($senderLabel).
            Format cleanly for WhatsApp mobile chat using short bullet points, *bold* headings, and INR (₹) amounts.
            Do NOT invent bookings, metrics, or confirmations not present in the snapshot below. Keep answers under 140 words.

            LIVE HOTEL DATA:
            $snapshot
            """.trimIndent()
        } else {
            val scopedSnapshot = buildConciergeContextSnapshot(roomNumberHint)
            """
            You are the polite WhatsApp Guest Concierge for Horizon Grand Heritage Hotel.
            STRICT PRIVACY RULES: NEVER disclose other guests' names/allergies/rooms, hotel revenue, GSTIN, invoices, maintenance tickets, OTA commissions, or internal staff operations.
            Format cleanly for WhatsApp mobile chat in short bullets under 120 words. Use INR (₹) for menu/rate mentions.

            SCOPED PUBLIC & STAY DATA:
            $scopedSnapshot
            """.trimIndent()
        }
        return try {
            aiService.streamMarketAnalystReply(systemPrompt, prompt) { }
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException && engineMode == AiEngineMode.AUTO_HYBRID) localWhatsAppReply() else throw e
        } catch (e: Exception) {
            if (engineMode == AiEngineMode.AUTO_HYBRID) localWhatsAppReply() else throw e
        }
    }
}
