package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.WhatsAppAuthorizedContact
import com.aistudio.aihotelos.data.WhatsAppBotEngine
import com.aistudio.aihotelos.data.WhatsAppConfig
import com.aistudio.aihotelos.data.WhatsAppIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppBotEngineTest {

    private fun sampleRooms(): List<RoomEntity> = listOf(
        RoomEntity("r1", "101", 1, "Heritage King", 2, 6500.0, "occupied", "clean", "qr1", "Aarav Mehta"),
        RoomEntity("r2", "102", 1, "Heritage King", 2, 6500.0, "available", "clean", "qr2"),
        RoomEntity("r3", "201", 2, "Royal Suite", 3, 9500.0, "available", "inspected", "qr3")
    )

    @Test
    fun `phone normalization and validation enforce E164 digit bounds`() {
        assertEquals("919876543210", WhatsAppBotEngine.normalizePhoneDigits("+91 98765-43210"))
        assertTrue(WhatsAppBotEngine.isValidPhoneDigits("+91 (987) 654-3210"))
        assertFalse(WhatsAppBotEngine.isValidPhoneDigits("12345"))
        assertFalse(WhatsAppBotEngine.isValidPhoneDigits("1234567890123456"))
        assertFalse(WhatsAppBotEngine.isValidPhoneDigits("abc-def"))
    }

    @Test
    fun `buildWhatsAppLaunchUrl encodes phone and message safely`() {
        val url = WhatsAppBotEngine.buildWhatsAppLaunchUrl("+91 98765 43210", "Ref: HGH-1\nTotal ₹7,280")
        assertTrue(url.startsWith("https://wa.me/919876543210?text="))
        assertFalse(url.contains("\n"))
        assertFalse(url.contains(" "))
        assertTrue(url.contains("%20"))

        val pickerUrl = WhatsAppBotEngine.buildWhatsAppLaunchUrl("", "Hello Guest")
        assertEquals("https://wa.me/?text=Hello%20Guest", pickerUrl)
    }

    @Test
    fun `authorized contact lookup enforces active matching phone and RBAC role`() {
        val cfg = WhatsAppConfig(
            authorizedContacts = listOf(
                WhatsAppAuthorizedContact("c1", "Owner", "+91 98765 43210", StaffRole.HOTEL_OWNER, active = true),
                WhatsAppAuthorizedContact("c2", "Former GM", "919999988888", StaffRole.GENERAL_MANAGER, active = false)
            )
        )
        assertEquals(StaffRole.HOTEL_OWNER, WhatsAppBotEngine.resolveSenderRole(cfg, "919876543210"))
        assertNull(WhatsAppBotEngine.resolveSenderRole(cfg, "919999988888"))
        assertNull(WhatsAppBotEngine.resolveSenderRole(cfg, "910000011111"))
    }

    @Test
    fun `owner intents parse briefings operations and explicit booking commands`() {
        assertEquals(WhatsAppIntent.StatusBriefing, WhatsAppBotEngine.parseIntent("status", isOwnerMode = true))
        assertEquals(WhatsAppIntent.RevenueReport, WhatsAppBotEngine.parseIntent("today revenue", isOwnerMode = true))
        assertEquals(WhatsAppIntent.ArrivalsReport, WhatsAppBotEngine.parseIntent("arrivals", isOwnerMode = true))
        assertEquals(WhatsAppIntent.DeparturesReport, WhatsAppBotEngine.parseIntent("departures", isOwnerMode = true))
        assertEquals(WhatsAppIntent.HousekeepingReport, WhatsAppBotEngine.parseIntent("hk", isOwnerMode = true))
        assertEquals(WhatsAppIntent.OtaHealthReport, WhatsAppBotEngine.parseIntent("ota sync status", isOwnerMode = true))
        assertEquals(WhatsAppIntent.InsightsReport, WhatsAppBotEngine.parseIntent("show insights", isOwnerMode = true))

        assertEquals(WhatsAppIntent.MarkRoomClean("103"), WhatsAppBotEngine.parseIntent("clean rm103", isOwnerMode = true))
        assertEquals(
            WhatsAppIntent.CreateMaintTicket("204", "AC not cooling"),
            WhatsAppBotEngine.parseIntent("ticket 204 AC not cooling", isOwnerMode = true)
        )
        assertEquals(
            WhatsAppIntent.BookRoom("Priya Nair", "102", "2026-12-25", "2026-12-27"),
            WhatsAppBotEngine.parseIntent("book Priya Nair 102 2026-12-25 2026-12-27", isOwnerMode = true)
        )
        assertTrue(WhatsAppBotEngine.parseIntent("What should I price suites this weekend?", isOwnerMode = true) is WhatsAppIntent.AskGemini)
    }

    @Test
    fun `guest mode blocks all internal owner keywords with privacy denial`() {
        val sensitive = listOf(
            "What is today's revenue?",
            "Send me GSTIN and tax total",
            "Show owner briefing",
            "Check OTA commissions",
            "List all guests",
            "Show audit log"
        )
        for (query in sensitive) {
            val intent = WhatsAppBotEngine.parseIntent(query, isOwnerMode = false)
            assertTrue("Expected GuestPrivacyDenied for '$query', got $intent", intent is WhatsAppIntent.GuestPrivacyDenied)
        }
    }

    @Test
    fun `guest mode allows availability menu wifi lookup housekeeping and booking requests`() {
        assertEquals(WhatsAppIntent.GuestAvailability, WhatsAppBotEngine.parseIntent("availability", isOwnerMode = false))
        assertEquals(WhatsAppIntent.GuestMenuInfo, WhatsAppBotEngine.parseIntent("menu", isOwnerMode = false))
        assertEquals(WhatsAppIntent.GuestWifiInfo("101"), WhatsAppBotEngine.parseIntent("wifi 101", isOwnerMode = false))
        assertEquals(
            WhatsAppIntent.GuestHousekeepingRequest("101", "extra towels"),
            WhatsAppBotEngine.parseIntent("request 101 extra towels", isOwnerMode = false)
        )
        assertEquals(
            WhatsAppIntent.GuestBookingLookup("HGH-1234ABCD"),
            WhatsAppBotEngine.parseIntent("booking HGH-1234ABCD", isOwnerMode = false)
        )
        assertEquals(
            WhatsAppIntent.BookRoom("Rohan Sharma", "201", "2026-12-28", "2026-12-30"),
            WhatsAppBotEngine.parseIntent("book Rohan Sharma 201 2026-12-28 2026-12-30", isOwnerMode = false)
        )
    }

    @Test
    fun `invalid booking date range falls back cleanly instead of creating BookRoom intent`() {
        val reversed = WhatsAppBotEngine.parseIntent("book Guest Name 102 2026-12-28 2026-12-25", isOwnerMode = false)
        assertFalse(reversed is WhatsAppIntent.BookRoom)

        val badDate = WhatsAppBotEngine.parseIntent("book Guest Name 102 2026-02-30 2026-03-02", isOwnerMode = true)
        assertFalse(badDate is WhatsAppIntent.BookRoom)
    }

    @Test
    fun `owner briefing and invoice messages include exact live figures`() {
        val rooms = sampleRooms()
        val res = listOf(
            ReservationEntity("res1", "HGH-1001", "g1", "Aarav Mehta", "r1", "101", "Heritage King", "2026-12-23", "2026-12-25", 2, 0, "checked_in", "whatsapp", 6500.0, 13000.0, 12, 1560.0, 14560.0)
        )
        val inv = listOf(
            InvoiceEntity("i1", "INV-2026-1", "res1", "Aarav Mehta", "Room 101 · 2 Nights", 13000.0, 12, 1560.0, 14560.0, "paid", "upi", "2026-12-23")
        )
        val insights = listOf(
            AiInsightEntity("in1", "2026-12-23", "revenue", "Raise Suite BAR", "Weekend demand is strong.", "positive")
        )
        val briefing = WhatsAppBotEngine.buildOwnerDailyBriefing(
            "Horizon Grand", "2026-12-23", rooms, res, inv,
            emptyList(), emptyList(), emptyList(),
            ChannelManagerState.createInitialSandboxState(rooms), insights
        )
        assertTrue(briefing.contains("33%"))
        assertTrue(briefing.contains("Raise Suite BAR"))

        val invoiceMsg = WhatsAppBotEngine.buildInvoiceWhatsAppMessage("Horizon Grand", "24ABCDE1234F1Z5", inv.first())
        assertTrue(invoiceMsg.contains("INV-2026-1"))
        assertTrue(invoiceMsg.contains("24ABCDE1234F1Z5"))
        assertTrue(invoiceMsg.contains("14,560.00"))
        assertTrue(invoiceMsg.contains("780.00"))

        val confirmMsg = WhatsAppBotEngine.buildBookingConfirmationMessage("Horizon Grand", res.first(), "14:00", "11:00", "HorizonGuest")
        assertNotNull(confirmMsg)
        assertTrue(confirmMsg.contains("HGH-1001"))
        assertTrue(confirmMsg.contains("14,560.00"))
    }
}
