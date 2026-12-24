package com.aistudio.aihotelos.data

import java.util.UUID

/**
 * Standard hotel cleaning shifts used to group and sort scheduled housekeeping tasks.
 */
enum class HousekeepingShift(val id: String, val label: String, val hoursLabel: String, val order: Int) {
    MORNING("Morning", "Morning Shift", "07:00 – 12:00", 0),
    AFTERNOON("Afternoon", "Afternoon Shift", "12:00 – 17:00", 1),
    EVENING("Evening", "Evening Turndown", "17:00 – 22:00", 2),
    NIGHT("Night", "Night Duty", "22:00 – 07:00", 3);

    companion object {
        fun fromId(raw: String): HousekeepingShift =
            entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: MORNING

        fun defaultForTaskType(taskType: String): HousekeepingShift = when (taskType.lowercase()) {
            "vip turndown", "turndown" -> EVENING
            "deep clean", "inspection" -> AFTERNOON
            "guest request" -> AFTERNOON
            else -> MORNING
        }

        fun defaultTimeFor(shift: HousekeepingShift): String = when (shift) {
            MORNING -> "09:30"
            AFTERNOON -> "13:30"
            EVENING -> "18:30"
            NIGHT -> "22:30"
        }

        fun defaultDurationMinutes(taskType: String): Int = when (taskType.lowercase()) {
            "deep clean" -> 60
            "turnover" -> 40
            "inspection" -> 20
            "vip turndown", "turndown" -> 25
            "guest request" -> 15
            else -> 30
        }
    }
}

enum class HousekeepingViewMode(val label: String) {
    SCHEDULE("Schedule"),
    ROOMS("Room Status"),
    STAFF("Staff")
}

data class ChecklistTemplateItem(
    val category: String,
    val label: String
)

data class HousekeepingSummary(
    val dirtyRooms: Int = 0,
    val inProgressRooms: Int = 0,
    val cleanRooms: Int = 0,
    val inspectedRooms: Int = 0,
    val pendingTasks: Int = 0,
    val inProgressTasks: Int = 0,
    val completedTasks: Int = 0,
    val inspectedTasks: Int = 0,
    val unassignedTasks: Int = 0,
    val failedChecks: Int = 0,
    val totalScheduledMinutes: Int = 0
)

data class StaffWorkloadSummary(
    val staffName: String,
    val pendingCount: Int,
    val inProgressCount: Int,
    val completedCount: Int,
    val inspectedCount: Int,
    val totalMinutes: Int,
    val activeRoomNumbers: List<String>
) {
    val activeCount: Int get() = pendingCount + inProgressCount
    val totalCount: Int get() = pendingCount + inProgressCount + completedCount + inspectedCount
}

/**
 * Pure-Kotlin housekeeping tracker handling cleaning schedule filtering/sorting,
 * staff workload aggregation, room readiness summaries, and inspection checklist templates.
 */
object HousekeepingTracker {

    val defaultStaffRoster: List<String> = listOf(
        "Kavita R.",
        "Deepak M.",
        "Sunita P.",
        "Neha K.",
        "Ramesh T."
    )

    val timeSlotOptions: List<String> = listOf(
        "08:00", "09:30", "11:00", "12:30", "14:00", "15:30", "17:30", "19:00", "21:00"
    )

    val durationOptions: List<Int> = listOf(15, 20, 30, 40, 45, 60)

    fun templateForTaskType(taskType: String): List<ChecklistTemplateItem> = when (taskType.lowercase()) {
        "turnover" -> listOf(
            ChecklistTemplateItem("Bedroom", "Strip & replace fresh bed linen, pillows & duvet"),
            ChecklistTemplateItem("Bedroom", "Dust furniture, headboard, lamps & vacuum floor"),
            ChecklistTemplateItem("Bathroom", "Sanitize shower, WC, vanity & polish mirrors"),
            ChecklistTemplateItem("Amenities", "Replenish towels, bathrobes & herbal toiletries"),
            ChecklistTemplateItem("Minibar", "Restock water bottles, tea/coffee & verify minibar"),
            ChecklistTemplateItem("Safety & QR", "Test AC, smart lock, lighting & room QR pass")
        )
        "deep clean" -> listOf(
            ChecklistTemplateItem("Bedroom", "Wash curtains/throws & sanitize mattress protector"),
            ChecklistTemplateItem("Bedroom", "Vacuum under bed, drapes & polish wood paneling"),
            ChecklistTemplateItem("Bathroom", "Descale rain shower, grout lines & chrome fixtures"),
            ChecklistTemplateItem("Bathroom", "Deep-sanitize drains, exhaust grill & glass doors"),
            ChecklistTemplateItem("Amenities", "Replace full linen & towel set with inspected stock"),
            ChecklistTemplateItem("Balcony/Glass", "Polish window panes, balcony rail & veranda tiles"),
            ChecklistTemplateItem("Safety & QR", "Inspect AC filters, switches, safe & room QR")
        )
        "stayover" -> listOf(
            ChecklistTemplateItem("Bedroom", "Remake bed neatly & tidy bedside surfaces"),
            ChecklistTemplateItem("Bathroom", "Replace used towels & wipe vanity mirror"),
            ChecklistTemplateItem("Amenities", "Top up drinking water, tea/coffee & tissue box"),
            ChecklistTemplateItem("General", "Empty trash bins & refresh room fragrance")
        )
        "vip turndown", "turndown" -> listOf(
            ChecklistTemplateItem("Bedroom", "Turn down duvet, dim lights & draw curtains"),
            ChecklistTemplateItem("Bedroom", "Place slippers & bedside linen mat"),
            ChecklistTemplateItem("Amenities", "Arrange fresh floral/jasmine note & welcome water"),
            ChecklistTemplateItem("Bathroom", "Refresh bath mat & top up hand towels"),
            ChecklistTemplateItem("General", "Quiet ambient check (22°C AC, zero clutter)")
        )
        "inspection" -> listOf(
            ChecklistTemplateItem("Bedroom", "Zero dust, odor-free air & crisp bed symmetry"),
            ChecklistTemplateItem("Bathroom", "Dry, spotless glass & sealed toiletry kit"),
            ChecklistTemplateItem("Amenities", "Exact towel count & welcome collateral aligned"),
            ChecklistTemplateItem("Minibar", "Full minibar inventory & sealed glassware"),
            ChecklistTemplateItem("Safety & QR", "AC at 22°C, Wi-Fi active, smart lock & QR ready")
        )
        else -> listOf(
            ChecklistTemplateItem("Request", "Verify guest request details & room entry etiquette"),
            ChecklistTemplateItem("Request", "Deliver requested linen/amenity items cleanly"),
            ChecklistTemplateItem("General", "Confirm tidy presentation & close request log")
        )
    }

    fun buildChecklistEntities(
        taskId: String,
        taskType: String,
        completedCount: Int = 0,
        markPassed: Boolean = false
    ): List<HousekeepingChecklistItemEntity> {
        val template = templateForTaskType(taskType)
        val clampedDone = completedCount.coerceIn(0, template.size)
        return template.mapIndexed { idx, item ->
            val done = idx < clampedDone
            HousekeepingChecklistItemEntity(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                category = item.category,
                label = item.label,
                isCompleted = done,
                passedInspection = if (markPassed && done) true else null,
                sortOrder = idx
            )
        }
    }

    fun deriveTaskStatusFromChecklist(
        items: List<HousekeepingChecklistItemEntity>,
        currentStatus: String
    ): String {
        if (items.isEmpty()) return currentStatus
        val hasFailedCheck = items.any { it.passedInspection == false }
        if (hasFailedCheck) return "In Progress"
        val doneCount = items.count { it.isCompleted }
        return when {
            doneCount == 0 -> "Pending"
            doneCount < items.size -> "In Progress"
            currentStatus == "Inspected" -> "Inspected"
            else -> "Completed"
        }
    }

    fun summarize(
        rooms: List<RoomEntity>,
        tasks: List<HousekeepingTaskEntity>,
        checklistItems: List<HousekeepingChecklistItemEntity>
    ): HousekeepingSummary {
        return HousekeepingSummary(
            dirtyRooms = rooms.count { it.cleanliness == "dirty" },
            inProgressRooms = rooms.count { it.cleanliness == "in_progress" },
            cleanRooms = rooms.count { it.cleanliness == "clean" },
            inspectedRooms = rooms.count { it.cleanliness == "inspected" },
            pendingTasks = tasks.count { it.status == "Pending" },
            inProgressTasks = tasks.count { it.status == "In Progress" },
            completedTasks = tasks.count { it.status == "Completed" },
            inspectedTasks = tasks.count { it.status == "Inspected" },
            unassignedTasks = tasks.count {
                it.status in setOf("Pending", "In Progress") &&
                    (it.assignee.isBlank() || it.assignee.equals("Unassigned", ignoreCase = true))
            },
            failedChecks = checklistItems.count { it.passedInspection == false },
            totalScheduledMinutes = tasks.filter { it.status in setOf("Pending", "In Progress") }
                .sumOf { it.estimatedMinutes.coerceAtLeast(0) }
        )
    }

    fun buildStaffWorkload(tasks: List<HousekeepingTaskEntity>): List<StaffWorkloadSummary> {
        val grouped = tasks.groupBy { task ->
            task.assignee.trim().ifBlank { "Unassigned" }
        }
        return grouped.map { (name, list) ->
            val activeRooms = list
                .filter { it.status in setOf("Pending", "In Progress") }
                .map { it.roomNumber }
                .distinct()
                .sorted()
            StaffWorkloadSummary(
                staffName = name,
                pendingCount = list.count { it.status == "Pending" },
                inProgressCount = list.count { it.status == "In Progress" },
                completedCount = list.count { it.status == "Completed" },
                inspectedCount = list.count { it.status == "Inspected" },
                totalMinutes = list.filter { it.status in setOf("Pending", "In Progress") }
                    .sumOf { it.estimatedMinutes.coerceAtLeast(0) },
                activeRoomNumbers = activeRooms
            )
        }.sortedWith(
            compareByDescending<StaffWorkloadSummary> { it.staffName.equals("Unassigned", ignoreCase = true) }
                .thenByDescending { it.activeCount }
                .thenBy { it.staffName }
        )
    }

    fun filterAndSortTasks(
        tasks: List<HousekeepingTaskEntity>,
        statusFilter: String,
        dateFilter: String,
        staffFilter: String?,
        todayIso: String
    ): List<HousekeepingTaskEntity> {
        return tasks.filter { task ->
            val statusOk = statusFilter == "all" || task.status == statusFilter
            val taskDate = task.scheduledDate.ifBlank { todayIso }
            val dateOk = when (dateFilter) {
                "today" -> taskDate == todayIso
                "upcoming" -> taskDate > todayIso
                else -> true
            }
            val staffOk = staffFilter.isNullOrBlank() ||
                task.assignee.trim().ifBlank { "Unassigned" }.equals(staffFilter, ignoreCase = true)
            statusOk && dateOk && staffOk
        }.sortedWith(
            compareBy<HousekeepingTaskEntity>(
                { statusSortRank(it.status) },
                { it.scheduledDate.ifBlank { todayIso } },
                { HousekeepingShift.fromId(it.shift).order },
                { it.scheduledTime.ifBlank { "10:00" } },
                { prioritySortRank(it.priority) },
                { it.roomNumber }
            )
        )
    }

    fun statusSortRank(status: String): Int = when (status) {
        "In Progress" -> 0
        "Pending" -> 1
        "Completed" -> 2
        "Inspected" -> 3
        else -> 4
    }

    fun prioritySortRank(priority: String): Int = when (priority) {
        "Urgent" -> 0
        "High" -> 1
        "Normal" -> 2
        "Low" -> 3
        else -> 4
    }
}
