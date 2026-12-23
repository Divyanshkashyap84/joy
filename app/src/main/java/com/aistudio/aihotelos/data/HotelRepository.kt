package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.todayIso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    val maintenanceTickets: Flow<List<MaintenanceTicketEntity>> = db.maintenanceDao().observeAll()
    val menuItems: Flow<List<MenuItemEntity>> = db.diningDao().observeMenu()
    val diningOrders: Flow<List<DiningOrderEntity>> = db.diningDao().observeOrders()
    val cityEvents: Flow<List<CityEventEntity>> = db.marketDao().observeEvents()
    val revenueRecommendations: Flow<List<RevenueRecommendationEntity>> = db.marketDao().observeRecommendations()
    val aiInsights: Flow<List<AiInsightEntity>> = db.insightDao().observeAll()
    val propertyConfig: Flow<PropertyConfigEntity?> = db.propertyDao().observeConfig()
    val nearbyAttractions: Flow<List<NearbyAttractionEntity>> = db.propertyDao().observeAttractions()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditDao().observeRecent()

    fun observeChat(mode: String): Flow<List<ChatMessageEntity>> = db.chatDao().observeByMode(mode)

    suspend fun ensureSeeded() = HotelSeedData.seedIfEmpty(db)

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
        actorRole: String
    ) {
        val nights = nightsBetween(checkIn, checkOut)
        val gst = calculateHospitalityGst(room.nightlyRate, nights)
        val ref = "HGH-${(1000..9999).random()}"
        val resId = UUID.randomUUID().toString()
        val status = if (checkIn <= todayIso() && room.status == "available") "checked_in" else "confirmed"

        db.reservationDao().upsert(
            ReservationEntity(
                id = resId,
                reference = ref,
                guestId = guest.id,
                guestName = guest.fullName,
                roomId = room.id,
                roomNumber = room.number,
                roomType = room.roomType,
                checkIn = checkIn,
                checkOut = checkOut,
                adults = adults,
                children = children,
                status = status,
                source = source,
                nightlyRate = room.nightlyRate,
                totalBase = gst.baseAmount,
                gstPercent = gst.taxRatePercent,
                gstAmount = gst.taxAmount,
                totalWithTax = gst.totalWithTax,
                notes = notes
            )
        )

        db.invoiceDao().upsert(
            InvoiceEntity(
                id = UUID.randomUUID().toString(),
                invoiceNumber = "INV-${(2000..9999).random()}",
                reservationId = resId,
                guestName = guest.fullName,
                description = "Room ${room.number} · $nights Night(s) ${room.roomType}",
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
            db.roomDao().update(room.copy(status = "occupied", activeGuestName = guest.fullName))
        }
        logAudit("booking.desk", "Reservation", "Booked $ref · ${guest.fullName} in Room ${room.number} (${formatInr(gst.totalWithTax)})", actorRole)
    }

    suspend fun updateReservationStatus(reservation: ReservationEntity, newStatus: String, actorRole: String) {
        db.reservationDao().upsert(reservation.copy(status = newStatus))
        val room = reservation.roomId?.let { db.roomDao().getById(it) }
        if (room != null) {
            when (newStatus) {
                "checked_in" -> db.roomDao().update(room.copy(status = "occupied", activeGuestName = reservation.guestName))
                "checked_out" -> {
                    db.roomDao().update(room.copy(status = "cleaning", cleanliness = "dirty", activeGuestName = null))
                    db.housekeepingDao().upsert(
                        HousekeepingTaskEntity(
                            id = UUID.randomUUID().toString(),
                            roomNumber = room.number,
                            taskType = "Turnover",
                            priority = "High",
                            status = "Pending",
                            assignee = "Unassigned",
                            notes = "Auto-dispatched after checkout of ${reservation.guestName}"
                        )
                    )
                }
                "cancelled" -> if (room.status == "occupied") {
                    db.roomDao().update(room.copy(status = "available", activeGuestName = null))
                }
            }
        }
        logAudit("reservation.$newStatus", "Reservation", "${reservation.reference} (${reservation.guestName}) -> ${newStatus.replace('_', ' ')}", actorRole)
    }

    // --- Guests ---
    suspend fun saveGuest(guest: GuestEntity, actorRole: String) {
        db.guestDao().upsert(guest)
        logAudit("guest.upsert", "Guest", "Saved guest profile for ${guest.fullName} (${guest.loyaltyTier})", actorRole)
    }

    // --- Rooms & Operations ---
    suspend fun updateRoomStatus(room: RoomEntity, status: String, cleanliness: String, actorRole: String) {
        val activeGuest = if (status == "occupied") room.activeGuestName else null
        db.roomDao().update(room.copy(status = status, cleanliness = cleanliness, activeGuestName = activeGuest))
        logAudit("room.status", "Room", "Room ${room.number} set to $status / $cleanliness", actorRole)
    }

    suspend fun addHousekeepingTask(roomNumber: String, taskType: String, priority: String, assignee: String, notes: String, actorRole: String) {
        db.housekeepingDao().upsert(
            HousekeepingTaskEntity(
                id = UUID.randomUUID().toString(),
                roomNumber = roomNumber,
                taskType = taskType,
                priority = priority,
                status = "Pending",
                assignee = assignee.ifBlank { "Housekeeping Team" },
                notes = notes
            )
        )
        logAudit("housekeeping.create", "Housekeeping", "Created $priority $taskType task for Room $roomNumber", actorRole)
    }

    suspend fun advanceHousekeepingTask(task: HousekeepingTaskEntity, actorRole: String) {
        val nextStatus = when (task.status) {
            "Pending" -> "In Progress"
            "In Progress" -> "Completed"
            "Completed" -> "Inspected"
            else -> "Inspected"
        }
        val nextDone = if (nextStatus == "In Progress") (task.checklistTotal / 2).coerceAtLeast(1) else task.checklistTotal
        db.housekeepingDao().upsert(task.copy(status = nextStatus, checklistCompleted = nextDone, updatedAt = System.currentTimeMillis()))

        if (nextStatus == "Completed" || nextStatus == "Inspected") {
            val room = db.roomDao().getByNumber(task.roomNumber)
            if (room != null && room.status == "cleaning") {
                db.roomDao().update(room.copy(status = "available", cleanliness = if (nextStatus == "Inspected") "inspected" else "clean"))
            }
        }
        logAudit("housekeeping.update", "Housekeeping", "Room ${task.roomNumber} task moved to $nextStatus", actorRole)
    }

    suspend fun addMaintenanceTicket(title: String, roomNumber: String, category: String, priority: String, notes: String, actorRole: String) {
        db.maintenanceDao().upsert(
            MaintenanceTicketEntity(
                id = UUID.randomUUID().toString(),
                title = title,
                roomNumber = roomNumber,
                category = category,
                priority = priority,
                status = "Open",
                notes = notes
            )
        )
        logAudit("maintenance.create", "Maintenance", "Reported [$priority] $title in Room $roomNumber", actorRole)
    }

    suspend fun advanceMaintenanceTicket(ticket: MaintenanceTicketEntity, actorRole: String) {
        val nextStatus = when (ticket.status) {
            "Open" -> "In Progress"
            "In Progress" -> "Resolved"
            else -> "Resolved"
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

    // --- Invoices ---
    suspend fun markInvoicePaid(invoice: InvoiceEntity, paymentMethod: String, actorRole: String) {
        db.invoiceDao().upsert(invoice.copy(status = "paid", paymentMethod = paymentMethod))
        logAudit("invoice.paid", "Invoice", "${invoice.invoiceNumber} settled via ${paymentMethod.uppercase()} (${formatInr(invoice.totalAmount)})", actorRole)
    }

    // --- In-Room Dining & KDS ---
    suspend fun placeDiningOrder(roomNumber: String, guestName: String, summary: String, totalAmount: Double, actorRole: String) {
        db.diningDao().upsertOrder(
            DiningOrderEntity(
                id = UUID.randomUUID().toString(),
                roomNumber = roomNumber,
                guestName = guestName,
                itemsSummary = summary,
                totalAmount = totalAmount,
                status = "New"
            )
        )
        val gst = totalAmount * 0.05
        db.invoiceDao().upsert(
            InvoiceEntity(
                id = UUID.randomUUID().toString(),
                invoiceNumber = "FNB-${(1000..9999).random()}",
                reservationId = null,
                guestName = guestName,
                description = "Room $roomNumber Dining · $summary",
                baseAmount = totalAmount,
                gstPercent = 5,
                gstAmount = gst,
                totalAmount = totalAmount + gst,
                status = "open",
                paymentMethod = "upi",
                createdDate = todayIso()
            )
        )
        logAudit("dining.order.create", "Dining", "Room $roomNumber placed order: $summary (${formatInr(totalAmount)})", actorRole)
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

    // --- Revenue & Market ---
    suspend fun updateRecommendationStatus(rec: RevenueRecommendationEntity, status: String, actorRole: String) {
        db.marketDao().upsertRecommendation(rec.copy(status = status))
        if (status == "approved") {
            val allRooms = db.roomDao().observeAll().first()
            allRooms.filter { it.roomType == rec.roomType }.forEach { room ->
                db.roomDao().update(room.copy(nightlyRate = rec.suggestedRate))
            }
        }
        logAudit("revenue.rec.$status", "Revenue", "${status.replaceFirstChar { it.uppercase() }} '${rec.title}' (${formatInr(rec.suggestedRate)})", actorRole)
    }

    suspend fun dismissCityEvent(event: CityEventEntity, actorRole: String) {
        db.marketDao().upsertEvent(event.copy(status = "dismissed"))
        logAudit("market.event.dismiss", "Market", "Dismissed city event ${event.title}", actorRole)
    }

    // --- Property Config ---
    suspend fun savePropertyConfig(config: PropertyConfigEntity, actorRole: String) {
        db.propertyDao().upsertConfig(config)
        logAudit("property.config.update", "Property", "Updated property & Wi-Fi configuration for ${config.propertyName}", actorRole)
    }

    // --- AI Insights & Chat ---
    suspend fun buildHotelContextSnapshot(): String {
        val rooms = db.roomDao().observeAll().first()
        val tasks = db.housekeepingDao().observeAll().first()
        val tickets = db.maintenanceDao().observeAll().first()
        val invoices = db.invoiceDao().observeAll().first()
        val events = db.marketDao().observeEvents().first()
        val config = db.propertyDao().getConfig()
        val attractions = db.propertyDao().observeAttractions().first()
        val menu = db.diningDao().observeMenu().first()

        val occupied = rooms.count { it.status == "occupied" }
        val available = rooms.count { it.status == "available" }
        val cleaning = rooms.count { it.status == "cleaning" }
        val maint = rooms.count { it.status == "maintenance" }
        val occPct = if (rooms.isNotEmpty()) (occupied * 100) / rooms.size else 0
        val paidRev = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
        val openRev = invoices.filter { it.status == "open" }.sumOf { it.totalAmount }

        return buildString {
            appendLine("Property: ${config?.propertyName ?: "Horizon Grand Heritage Hotel"} (${config?.city ?: "Ahmedabad"}, ${config?.state ?: "Gujarat"})")
            appendLine("Address: ${config?.address.orEmpty()} | Phone: ${config?.phone.orEmpty()}")
            appendLine("Check-in: ${config?.checkInTime ?: "14:00"} | Check-out: ${config?.checkOutTime ?: "11:00"}")
            appendLine("Guest Wi-Fi: SSID='${config?.wifiSsid}' (${config?.wifiSecurity}, ${config?.wifiBandwidthMbps} Mbps), Password='${config?.wifiPassword}'")
            appendLine("Rooms: ${rooms.size} total | $occupied occupied ($occPct%) | $available available | $cleaning cleaning | $maint maintenance")
            appendLine("Revenue: Paid ${formatInr(paidRev)} | Open folio ${formatInr(openRev)}")
            appendLine("Pending Housekeeping: ${tasks.count { it.status == "Pending" || it.status == "In Progress" }} (${tasks.filter { it.status != "Inspected" }.joinToString { "Rm ${it.roomNumber} ${it.status}" }})")
            appendLine("Open Maintenance: ${tickets.count { it.status != "Resolved" }} (${tickets.filter { it.status != "Resolved" }.joinToString { "Rm ${it.roomNumber}: ${it.title} [${it.priority}]" }})")
            appendLine("Upcoming City Events: ${events.filter { it.status == "active" }.joinToString { "${it.title} in ${it.daysOut}d (${it.demandLevel}, uplift ${formatInr(it.upliftPotentialInr)})" }}")
            appendLine("Signature Dining: ${menu.take(5).joinToString { "${it.name} (${formatInr(it.price)})" }}")
            appendLine("Nearby Attractions: ${attractions.joinToString { "${it.name} (${it.distanceKm} km, ${it.driveMinutes} min drive)" }}")
        }
    }

    suspend fun refreshAiInsights(): Int {
        val snapshot = buildHotelContextSnapshot()
        val generated = aiService.generateDailyInsights(snapshot)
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
        logAudit("ai.insights.generate", "AI", "Generated ${generated.size} Gemini executive insights", "AI Manager")
        return generated.size
    }

    suspend fun sendChatMessage(
        mode: String,
        userText: String,
        onStreamingDelta: (String) -> Unit
    ) {
        val history = db.chatDao().getByMode(mode)
        db.chatDao().insert(
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                mode = mode,
                role = "user",
                text = userText
            )
        )
        val snapshot = buildHotelContextSnapshot()
        val systemPrompt = if (mode == "manager") {
            """
            You are the AI Hotel Manager inside AI Hotel OS for Horizon Grand Heritage Hotel.
            Give crisp, executive hospitality recommendations backed directly by the live hotel data below.
            Use short bullet points and Indian rupee (₹) figures where relevant. Keep replies concise and scannable on mobile.

            LIVE HOTEL DATA:
            $snapshot
            """.trimIndent()
        } else {
            """
            You are the warm, refined Digital Guest Concierge for Horizon Grand Heritage Hotel.
            Help guests with Wi-Fi details, check-in/out timings, in-room dining suggestions, and nearby curated attractions using the live property info below.
            Reply politely, concisely, and in the language the guest uses.

            PROPERTY INFO:
            $snapshot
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

    suspend fun clearChat(mode: String) = db.chatDao().clearMode(mode)
}
