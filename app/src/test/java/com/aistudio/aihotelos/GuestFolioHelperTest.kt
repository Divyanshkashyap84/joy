package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.FolioLineCategory
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.GuestFolioHelper
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestFolioHelperTest {

    private val room101 = RoomEntity(
        id = "r1",
        number = "101",
        floor = 1,
        roomType = "Heritage Suite",
        capacity = 2,
        nightlyRate = 6500.0,
        status = "occupied",
        cleanliness = "clean",
        qrToken = "qr-101",
        activeGuestName = "Aarav Mehta"
    )

    private val room202 = RoomEntity(
        id = "r2",
        number = "202",
        floor = 2,
        roomType = "Deluxe King",
        capacity = 2,
        nightlyRate = 4800.0,
        status = "occupied",
        cleanliness = "clean",
        qrToken = "qr-202",
        activeGuestName = "Meera Nair"
    )

    private val guestAarav = GuestEntity(id = "g1", fullName = "Aarav Mehta")
    private val guestMeera = GuestEntity(id = "g2", fullName = "Meera Nair")

    private val res101 = ReservationEntity(
        id = "res1",
        reference = "RES-101",
        guestId = "g1",
        guestName = "Aarav Mehta",
        roomId = "r1",
        roomNumber = "101",
        roomType = "Heritage Suite",
        checkIn = "2026-12-22",
        checkOut = "2026-12-25",
        status = "checked_in",
        source = "direct_web",
        nightlyRate = 6500.0,
        totalBase = 19500.0,
        gstPercent = 12,
        gstAmount = 2340.0,
        totalWithTax = 21840.0,
        createdAt = 1000L
    )

    private val property = PropertyConfigEntity(
        propertyName = "Horizon Grand Heritage Hotel",
        city = "Ahmedabad",
        state = "Gujarat",
        address = "Ashram Road, Ahmedabad",
        phone = "+91 79 4000 1234",
        checkInTime = "14:00",
        checkOutTime = "11:00",
        wifiSsid = "HorizonGuest",
        wifiSecurity = "WPA3",
        wifiPassword = "secret",
        wifiBandwidthMbps = 300,
        welcomeTitle = "Welcome",
        gstNumber = "24ABCDE1234F1Z5"
    )

    @Test
    fun classifyInvoice_detectsDiningRoomAndOther() {
        val fnb = InvoiceEntity("i1", "FNB-101", null, "Aarav Mehta", "In-Room Dining: Chai", 380.0, 5, 19.0, 399.0, "open", "upi", "2026-12-24")
        val stay = InvoiceEntity("i2", "INV-201", "res1", "Aarav Mehta", "3 Nights Heritage Suite", 19500.0, 12, 2340.0, 21840.0, "open", "card", "2026-12-22")
        val ext = InvoiceEntity("i3", "INV-202", null, "Aarav Mehta", "Stay extension 1 night", 6500.0, 12, 780.0, 7280.0, "open", "upi", "2026-12-24")
        val other = InvoiceEntity("i4", "INV-203", null, "Aarav Mehta", "Airport Transfer Sedan", 1500.0, 18, 270.0, 1770.0, "paid", "cash", "2026-12-23")

        assertEquals(FolioLineCategory.DINING, GuestFolioHelper.classifyInvoice(fnb))
        assertEquals(FolioLineCategory.ROOM, GuestFolioHelper.classifyInvoice(stay))
        assertEquals(FolioLineCategory.ROOM, GuestFolioHelper.classifyInvoice(ext))
        assertEquals(FolioLineCategory.OTHER, GuestFolioHelper.classifyInvoice(other))
    }

    @Test
    fun extractRoomNumber_parsesRoomTokenSafely() {
        assertEquals("101", GuestFolioHelper.extractRoomNumber("Room 101 Dining Order · 2x Chai"))
        assertEquals("304-A", GuestFolioHelper.extractRoomNumber("Late checkout fee for room 304-A"))
        assertNull(GuestFolioHelper.extractRoomNumber("Airport Pickup Service"))
    }

    @Test
    fun buildGuestFolio_computesExactTotalsExcludesVoidRefundedAndSortsOpenFirst() {
        val invoices = listOf(
            // Paid room stay (older)
            InvoiceEntity("i1", "INV-100", "res1", "Aarav Mehta", "Room 101 Stay", 1000.0, 12, 120.0, 1120.0, "paid", "upi", "2026-12-22", 1000L),
            // Open dining order (newer)
            InvoiceEntity("i2", "FNB-101", null, "Aarav Mehta", "Room 101 Room Service", 500.0, 5, 25.0, 525.0, "open", "upi", "2026-12-24", 3000L),
            // Open other service (middle)
            InvoiceEntity("i3", "INV-102", null, "Aarav Mehta", "Laundry Service", 200.0, 18, 36.0, 236.0, "open", "card", "2026-12-23", 2000L),
            // Excluded: void & refunded
            InvoiceEntity("i4", "INV-103", "res1", "Aarav Mehta", "Voided charge", 999.0, 12, 119.88, 1118.88, "void", "cash", "2026-12-23", 4000L),
            InvoiceEntity("i5", "FNB-104", null, "Aarav Mehta", "Refunded coffee", 300.0, 5, 15.0, 315.0, "refunded", "upi", "2026-12-23", 5000L),
            // Different guest on same room number (historical stay) -> must NOT leak
            InvoiceEntity("i6", "INV-999", null, "Previous Guest", "Room 101 Old Stay", 4000.0, 12, 480.0, 4480.0, "open", "cash", "2026-12-01", 500L)
        )

        val folio = GuestFolioHelper.buildGuestFolio(room101, guestAarav, invoices, listOf(res101))

        assertEquals("Aarav Mehta", folio.guestName)
        assertEquals("101", folio.roomNumber)
        assertEquals("2026-12-22", folio.checkIn)
        assertEquals("2026-12-25", folio.checkOut)
        assertEquals(listOf("i2", "i3", "i1"), folio.lines.map { it.invoice.id })
        assertEquals(2, folio.openInvoiceCount)
        assertEquals(1, folio.paidInvoiceCount)
        assertEquals(1120.0, folio.roomChargesTotal, 0.001)
        assertEquals(525.0, folio.diningChargesTotal, 0.001)
        assertEquals(236.0, folio.otherChargesTotal, 0.001)
        assertEquals(1700.0, folio.subtotalBase, 0.001)
        assertEquals(181.0, folio.totalGst, 0.001)
        assertEquals(1881.0, folio.grandTotal, 0.001)
        assertEquals(1120.0, folio.paidTotal, 0.001)
        assertEquals(761.0, folio.balanceDue, 0.001)
    }

    @Test
    fun resolveAllActiveFolios_prioritizesRoomsWithOpenBalances() {
        val invoices = listOf(
            InvoiceEntity("i1", "INV-1", null, "Aarav Mehta", "Room 101 Stay", 1000.0, 12, 120.0, 1120.0, "paid", "upi", "2026-12-22"),
            InvoiceEntity("i2", "FNB-2", null, "Meera Nair", "Room 202 Dining", 800.0, 5, 40.0, 840.0, "open", "upi", "2026-12-24")
        )
        val vacant = room101.copy(id = "r3", number = "303", status = "available", activeGuestName = null)

        val folios = GuestFolioHelper.resolveAllActiveFolios(
            rooms = listOf(room101, room202, vacant),
            guests = listOf(guestAarav, guestMeera),
            invoices = invoices,
            reservations = emptyList()
        )

        assertEquals(listOf("202", "101"), folios.map { it.roomNumber })
        assertEquals(840.0, folios.first().balanceDue, 0.001)
        assertEquals(0.0, folios.last().balanceDue, 0.001)
    }

    @Test
    fun buildShareableReceiptText_containsGstinChargesAndTotals() {
        val invoices = listOf(
            InvoiceEntity("i1", "INV-100", "res1", "Aarav Mehta", "Room 101 Stay", 1000.0, 12, 120.0, 1120.0, "paid", "upi", "2026-12-22"),
            InvoiceEntity("i2", "FNB-101", null, "Aarav Mehta", "Masala Chai", 300.0, 5, 15.0, 315.0, "open", "upi", "2026-12-24")
        )
        val folio = GuestFolioHelper.buildGuestFolio(room101, guestAarav, invoices, listOf(res101))

        val receipt = GuestFolioHelper.buildShareableReceiptText(folio, property) { amt -> "₹%.2f".format(amt) }

        assertTrue(receipt.contains("Horizon Grand Heritage Hotel"))
        assertTrue(receipt.contains("GSTIN: 24ABCDE1234F1Z5"))
        assertTrue(receipt.contains("Guest Folio: Aarav Mehta"))
        assertTrue(receipt.contains("INV-100"))
        assertTrue(receipt.contains("PAID (UPI Instant Pay)"))
        assertTrue(receipt.contains("FNB-101"))
        assertTrue(receipt.contains("[DUE]"))
        assertTrue(receipt.contains("Total GST: ₹135.00"))
        assertTrue(receipt.contains("Paid: ₹1120.00"))
        assertTrue(receipt.contains("Balance Due: ₹315.00"))
    }
}
