package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.AnalyticsWindow
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.OwnerAnalyticsCalculator
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OwnerAnalyticsCalculatorTest {

    private val rooms = listOf(
        RoomEntity("r1", "101", 1, "King", 2, 5000.0, "occupied", "clean", "qr1"),
        RoomEntity("r2", "102", 1, "King", 2, 5000.0, "available", "clean", "qr2"),
        RoomEntity("r3", "103", 1, "Suite", 3, 8000.0, "occupied", "clean", "qr3"),
        RoomEntity("r4", "104", 1, "Suite", 3, 8000.0, "cleaning", "dirty", "qr4")
    )

    @Test
    fun computeProducesExactDayCountAndChronologicalOrder() {
        val snap7 = OwnerAnalyticsCalculator.compute(AnalyticsWindow.SEVEN_DAYS, rooms, emptyList(), emptyList(), "2026-12-23")
        val snap30 = OwnerAnalyticsCalculator.compute(AnalyticsWindow.THIRTY_DAYS, rooms, emptyList(), emptyList(), "2026-12-23")

        assertEquals(7, snap7.points.size)
        assertEquals("2026-12-17", snap7.points.first().isoDate)
        assertEquals("2026-12-23", snap7.points.last().isoDate)
        assertEquals(30, snap30.points.size)
        assertEquals("2026-11-24", snap30.points.first().isoDate)
    }

    @Test
    fun computeAggregatesPaidAndOpenRevenueAndIgnoresRefunded() {
        val invoices = listOf(
            InvoiceEntity("i1", "INV-1", null, "Guest A", "Room", 10000.0, 12, 1200.0, 11200.0, "paid", "upi", "2026-12-22"),
            InvoiceEntity("i2", "INV-2", null, "Guest B", "Room", 5000.0, 12, 600.0, 5600.0, "open", "card", "2026-12-22"),
            InvoiceEntity("i3", "INV-3", null, "Guest C", "Room", 8000.0, 18, 1440.0, 9440.0, "paid", "card", "2026-12-23"),
            InvoiceEntity("i4", "INV-4", null, "Guest D", "Room", 4000.0, 12, 480.0, 4480.0, "refunded", "card", "2026-12-23")
        )

        val snap = OwnerAnalyticsCalculator.compute(AnalyticsWindow.SEVEN_DAYS, rooms, emptyList(), invoices, "2026-12-23")

        assertEquals(20640.0, snap.totalCollectedInr, 0.01)
        assertEquals(5600.0, snap.totalOpenInr, 0.01)
        assertEquals(2, snap.activeRevenueDays)
        assertEquals(16800.0, snap.peakRevenueInr, 0.01)
        assertEquals("22 Dec", snap.peakRevenueDate)
        assertEquals(2, snap.points.last().occupiedRooms) // live occupied rooms fallback on today
    }

    @Test
    fun computeCalculatesStayNightOccupancyAndSkipsCancelledReservations() {
        val reservations = listOf(
            ReservationEntity("res1", "H1", "g1", "A", "r1", "101", "King", "2026-12-21", "2026-12-24", 1, 0, "checked_in", "direct", 5000.0, 15000.0, 12, 1800.0, 16800.0),
            ReservationEntity("res2", "H2", "g2", "B", "r2", "102", "King", "2026-12-21", "2026-12-23", 1, 0, "checked_out", "direct", 5000.0, 10000.0, 12, 1200.0, 11200.0),
            ReservationEntity("res3", "H3", "g3", "C", "r3", "103", "Suite", "2026-12-21", "2026-12-23", 1, 0, "cancelled", "ota", 8000.0, 16000.0, 18, 2880.0, 18880.0)
        )

        val snap = OwnerAnalyticsCalculator.compute(AnalyticsWindow.SEVEN_DAYS, rooms, reservations, emptyList(), "2026-12-23")
        val dec21 = snap.points.first { it.isoDate == "2026-12-21" }
        val dec22 = snap.points.first { it.isoDate == "2026-12-22" }
        val dec20 = snap.points.first { it.isoDate == "2026-12-20" }

        assertEquals(2, dec21.occupiedRooms)
        assertEquals(50f, dec21.occupancyPct, 0.01f)
        assertEquals(2, dec22.occupiedRooms)
        assertEquals(0, dec20.occupiedRooms)
        assertEquals(50, snap.peakOccupancyPct)
    }

    @Test
    fun formatCompactInrFormatsUnitsCleanly() {
        assertEquals("₹0", OwnerAnalyticsCalculator.formatCompactInr(0.0))
        assertEquals("₹850", OwnerAnalyticsCalculator.formatCompactInr(850.0))
        assertEquals("₹5.6k", OwnerAnalyticsCalculator.formatCompactInr(5600.0))
        assertEquals("₹51k", OwnerAnalyticsCalculator.formatCompactInr(51330.0))
        assertEquals("₹1.4L", OwnerAnalyticsCalculator.formatCompactInr(140000.0))
        assertEquals("-₹2.5k", OwnerAnalyticsCalculator.formatCompactInr(-2500.0))
    }

    @Test
    fun emptyDataLeavesPeakRevenueDateNull() {
        val snap = OwnerAnalyticsCalculator.compute(AnalyticsWindow.SEVEN_DAYS, emptyList(), emptyList(), emptyList(), "2026-12-23")
        assertNull(snap.peakRevenueDate)
        assertNull(snap.peakOccupancyDate)
        assertEquals(0, snap.avgOccupancyPct)
    }
}
