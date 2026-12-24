package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.HousekeepingChecklistItemEntity
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.HousekeepingTracker
import com.aistudio.aihotelos.data.RoomEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HousekeepingTrackerTest {

    private val today = "2026-12-24"
    private val tomorrow = "2026-12-25"

    private fun room(num: String, cleanliness: String, status: String = "available") =
        RoomEntity("r$num", num, num.first().digitToInt(), "Heritage King", 2, 5400.0, status, cleanliness, "qr-$num")

    private fun task(
        id: String,
        roomNumber: String,
        taskType: String,
        priority: String,
        status: String,
        assignee: String,
        date: String,
        shift: String,
        time: String,
        minutes: Int = 30
    ) = HousekeepingTaskEntity(
        id = id,
        roomNumber = roomNumber,
        taskType = taskType,
        priority = priority,
        status = status,
        assignee = assignee,
        scheduledDate = date,
        shift = shift,
        scheduledTime = time,
        estimatedMinutes = minutes
    )

    @Test
    fun `templateForTaskType generates distinct checklists per task type`() {
        val turnover = HousekeepingTracker.buildChecklistEntities("t1", "Turnover", completedCount = 2)
        assertEquals(6, turnover.size)
        assertEquals(2, turnover.count { it.isCompleted })
        assertTrue(turnover.all { it.passedInspection == null })

        val deepClean = HousekeepingTracker.buildChecklistEntities("t2", "Deep Clean", completedCount = 7, markPassed = true)
        assertEquals(7, deepClean.size)
        assertTrue(deepClean.all { it.isCompleted && it.passedInspection == true })

        val turndown = HousekeepingTracker.templateForTaskType("VIP Turndown")
        assertEquals(5, turndown.size)
        assertEquals(HousekeepingShift.EVENING, HousekeepingShift.defaultForTaskType("VIP Turndown"))
    }

    @Test
    fun `deriveTaskStatusFromChecklist transitions accurately and flags failed checks`() {
        val items = HousekeepingTracker.buildChecklistEntities("t1", "Stayover", completedCount = 0)
        assertEquals("Pending", HousekeepingTracker.deriveTaskStatusFromChecklist(items, "Pending"))

        val partial = items.mapIndexed { idx, it -> it.copy(isCompleted = idx < 2) }
        assertEquals("In Progress", HousekeepingTracker.deriveTaskStatusFromChecklist(partial, "Pending"))

        val complete = items.map { it.copy(isCompleted = true) }
        assertEquals("Completed", HousekeepingTracker.deriveTaskStatusFromChecklist(complete, "In Progress"))
        assertEquals("Inspected", HousekeepingTracker.deriveTaskStatusFromChecklist(complete, "Inspected"))

        val failed = complete.mapIndexed { idx, it -> if (idx == 0) it.copy(passedInspection = false) else it }
        assertEquals("In Progress", HousekeepingTracker.deriveTaskStatusFromChecklist(failed, "Inspected"))
    }

    @Test
    fun `summarize aggregates room cleanliness, unassigned tasks, failed checks, and queued minutes`() {
        val rooms = listOf(
            room("101", "dirty", "cleaning"),
            room("102", "in_progress", "cleaning"),
            room("103", "clean", "available"),
            room("104", "inspected", "available")
        )
        val tasks = listOf(
            task("h1", "101", "Turnover", "Urgent", "Pending", "Unassigned", today, "Morning", "09:30", 40),
            task("h2", "102", "Turnover", "High", "In Progress", "Kavita R.", today, "Morning", "10:00", 35),
            task("h3", "103", "Stayover", "Normal", "Completed", "Deepak M.", today, "Afternoon", "13:00", 25)
        )
        val checks = listOf(
            HousekeepingChecklistItemEntity("c1", "h2", "Bathroom", "Mirror spotless", isCompleted = false, passedInspection = false, sortOrder = 0),
            HousekeepingChecklistItemEntity("c2", "h3", "Bedroom", "Bed crisp", isCompleted = true, passedInspection = true, sortOrder = 0)
        )
        val s = HousekeepingTracker.summarize(rooms, tasks, checks)
        assertEquals(1, s.dirtyRooms)
        assertEquals(1, s.inProgressRooms)
        assertEquals(1, s.cleanRooms)
        assertEquals(1, s.inspectedRooms)
        assertEquals(1, s.unassignedTasks)
        assertEquals(1, s.failedChecks)
        assertEquals(75, s.totalScheduledMinutes)
    }

    @Test
    fun `buildStaffWorkload places Unassigned first and groups active room numbers`() {
        val tasks = listOf(
            task("h1", "103", "Turnover", "Urgent", "Pending", "Unassigned", today, "Morning", "09:00", 40),
            task("h2", "201", "Turnover", "High", "In Progress", "Kavita R.", today, "Morning", "09:30", 30),
            task("h3", "202", "Stayover", "Normal", "Pending", "Kavita R.", today, "Morning", "11:00", 20),
            task("h4", "301", "Deep Clean", "Low", "Inspected", "Ramesh T.", today, "Afternoon", "14:00", 60)
        )
        val workload = HousekeepingTracker.buildStaffWorkload(tasks)
        assertEquals("Unassigned", workload[0].staffName)
        assertEquals("Kavita R.", workload[1].staffName)
        assertEquals(2, workload[1].activeCount)
        assertEquals(50, workload[1].totalMinutes)
        assertEquals(listOf("201", "202"), workload[1].activeRoomNumbers)
        assertEquals("Ramesh T.", workload[2].staffName)
        assertEquals(0, workload[2].activeCount)
        assertEquals(1, workload[2].inspectedCount)
    }

    @Test
    fun `filterAndSortTasks respects date, staff, status, and shift ordering`() {
        val tasks = listOf(
            task("h1", "201", "VIP Turndown", "Normal", "Pending", "Sunita P.", today, "Evening", "18:30", 25),
            task("h2", "103", "Turnover", "Urgent", "Pending", "Kavita R.", today, "Morning", "09:00", 40),
            task("h3", "401", "Deep Clean", "Low", "Pending", "Ramesh T.", tomorrow, "Afternoon", "14:00", 60),
            task("h4", "303", "Turnover", "High", "In Progress", "Deepak M.", today, "Morning", "11:00", 40)
        )
        val todayOrdered = HousekeepingTracker.filterAndSortTasks(tasks, "all", "today", null, today)
        // In Progress first (303), then Morning Pending (103), then Evening Pending (201)
        assertEquals(listOf("303", "103", "201"), todayOrdered.map { it.roomNumber })

        val upcoming = HousekeepingTracker.filterAndSortTasks(tasks, "all", "upcoming", null, today)
        assertEquals(listOf("401"), upcoming.map { it.roomNumber })

        val kavitaOnly = HousekeepingTracker.filterAndSortTasks(tasks, "all", "all", "Kavita R.", today)
        assertEquals(listOf("103"), kavitaOnly.map { it.roomNumber })
    }
}
