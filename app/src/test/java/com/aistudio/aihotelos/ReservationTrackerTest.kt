package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.ReservationFilter
import com.aistudio.aihotelos.data.ReservationTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReservationTrackerTest {

    private val today = "2026-12-24"

    private fun res(
        id: String,
        ref: String,
        guest: String,
        roomId: String?,
        roomNumber: String?,
        checkIn: String,
        checkOut: String,
        status: String,
        source: String = "front_desk"
    ) = ReservationEntity(
        id = id,
        reference = ref,
        guestId = "g-$id",
        guestName = guest,
        roomId = roomId,
        roomNumber = roomNumber,
        roomType = "Heritage King",
        checkIn = checkIn,
        checkOut = checkOut,
        adults = 2,
        children = 0,
        status = status,
        source = source,
        nightlyRate = 5400.0,
        totalBase = 10800.0,
        gstPercent = 12,
        gstAmount = 1296.0,
        totalWithTax = 12096.0,
        notes = "",
        createdAt = 1000L
    )

    private fun sampleReservations() = listOf(
        res("1", "HGH-101", "Aarav Mehta", "r101", "101", "2026-12-22", "2026-12-23", "checked_in"), // Overdue checkout
        res("2", "HGH-102", "Priya Deshmukh", "r102", "102", "2026-12-23", "2026-12-25", "confirmed"), // Late arrival
        res("3", "HGH-103", "Vikram Singh", "r103", "103", "2026-12-22", "2026-12-24", "checked_in"), // Due out today
        res("4", "HGH-104", "Meera Nair", "r104", "104", "2026-12-24", "2026-12-26", "confirmed"), // Arriving today
        res("5", "HGH-105", "Rohan Kulkarni", "r105", "105", "2026-12-24", "2026-12-27", "pending"), // Pending arriving today
        res("6", "HGH-106", "Claire Bennett", "r106", "106", "2026-12-23", "2026-12-27", "checked_in"), // In-house
        res("7", "HGH-107", "Ananya Sharma", "r107", "107", "2026-12-20", "2026-12-22", "checked_out"), // Departed
        res("8", "HGH-108", "Siddharth Joshi", "r108", "108", "2026-12-24", "2026-12-25", "cancelled"), // Cancelled
        res("9", "HGH-109", "Dev Kapoor", "r109", "109", "2026-12-23", "2026-12-24", "no_show") // No-Show
    )

    @Test
    fun `summarize computes accurate arrivals, due-out, in-house, overdue, and terminal counts`() {
        val summary = ReservationTracker.summarize(sampleReservations(), today)
        assertEquals(9, summary.total)
        assertEquals(2, summary.arrivalsToday) // HGH-104 confirmed + HGH-105 pending
        assertEquals(1, summary.dueOutToday)   // HGH-103
        assertEquals(3, summary.inHouse)       // HGH-101, HGH-103, HGH-106
        assertEquals(1, summary.overdueCheckout) // HGH-101
        assertEquals(1, summary.overdueArrival)  // HGH-102
        assertEquals(2, summary.totalOverdue)
        assertEquals(1, summary.pending)
        assertEquals(2, summary.confirmed)
        assertEquals(1, summary.departed)
        assertEquals(1, summary.cancelled)
        assertEquals(1, summary.noShow)
    }

    @Test
    fun `filterAndSort prioritizes overdue checkouts, late arrivals, due-out, and arrivals today`() {
        val ordered = ReservationTracker.filterAndSort(sampleReservations(), ReservationFilter.ALL, "", today)
        assertEquals("HGH-101", ordered[0].reference) // Overdue checkout first
        assertEquals("HGH-102", ordered[1].reference) // Late arrival second
        assertEquals("HGH-103", ordered[2].reference) // Due out today third
        assertTrue(ordered.subList(3, 5).map { it.reference }.toSet() == setOf("HGH-104", "HGH-105"))

        val overdueOnly = ReservationTracker.filterAndSort(sampleReservations(), ReservationFilter.OVERDUE, "", today)
        assertEquals(listOf("HGH-101", "HGH-102"), overdueOnly.map { it.reference })

        val searchMatch = ReservationTracker.filterAndSort(sampleReservations(), ReservationFilter.ALL, "106", today)
        assertEquals(listOf("HGH-106"), searchMatch.map { it.reference })
    }

    @Test
    fun `findOverlapping detects conflicts and allows same-day checkout-checkin turnaround`() {
        val existing = sampleReservations()

        // Overlaps HGH-104 (r104, 24->26)
        val conflict = ReservationTracker.findOverlapping(existing, "r104", "2026-12-25", "2026-12-28")
        assertNotNull(conflict)
        assertEquals("HGH-104", conflict?.reference)

        // Same-day turnaround after HGH-104 checks out on 26th -> allowed
        assertNull(ReservationTracker.findOverlapping(existing, "r104", "2026-12-26", "2026-12-28"))

        // Cancelled and no-show bookings must NOT block the room
        assertNull(ReservationTracker.findOverlapping(existing, "r108", "2026-12-24", "2026-12-25"))
        assertNull(ReservationTracker.findOverlapping(existing, "r109", "2026-12-23", "2026-12-24"))

        // Extending/editing self excludes own reservation id
        assertNull(
            ReservationTracker.findOverlapping(
                existing,
                "r104",
                "2026-12-24",
                "2026-12-28",
                excludeReservationId = "4"
            )
        )
    }

    @Test
    fun `allowedNextStatuses and progressStep enforce stay lifecycle state machine`() {
        assertEquals(setOf("confirmed", "cancelled", "no_show"), ReservationTracker.allowedNextStatuses("pending"))
        assertEquals(setOf("checked_in", "cancelled", "no_show"), ReservationTracker.allowedNextStatuses("confirmed"))
        assertEquals(setOf("checked_out", "cancelled"), ReservationTracker.allowedNextStatuses("checked_in"))
        assertTrue(ReservationTracker.allowedNextStatuses("checked_out").isEmpty())
        assertTrue(ReservationTracker.allowedNextStatuses("cancelled").isEmpty())
        assertTrue(ReservationTracker.allowedNextStatuses("no_show").isEmpty())

        assertEquals(0, ReservationTracker.progressStep("pending"))
        assertEquals(1, ReservationTracker.progressStep("confirmed"))
        assertEquals(2, ReservationTracker.progressStep("checked_in"))
        assertEquals(3, ReservationTracker.progressStep("checked_out"))
        assertEquals(-1, ReservationTracker.progressStep("cancelled"))
        assertEquals(-1, ReservationTracker.progressStep("no_show"))
    }

    @Test
    fun `urgencyBadgeLabel flags actionable arrivals and departures clearly`() {
        val list = sampleReservations().associateBy { it.reference }
        assertEquals("Overdue Check-Out", ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-101"), today))
        assertEquals("Late Arrival", ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-102"), today))
        assertEquals("Due Out Today", ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-103"), today))
        assertEquals("Arriving Today", ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-104"), today))
        assertNull(ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-106"), today))
        assertNull(ReservationTracker.urgencyBadgeLabel(list.getValue("HGH-107"), today))
    }
}
