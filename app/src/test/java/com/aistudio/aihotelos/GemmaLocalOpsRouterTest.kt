package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.GemmaLocalOpsRouter
import com.aistudio.aihotelos.data.LocalOpsActionProposal
import com.aistudio.aihotelos.data.StaffRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GemmaLocalOpsRouterTest {

    @Test
    fun parseNaturalLanguage_bookingValidDates_returnsBookRoomProposal() {
        val result = GemmaLocalOpsRouter.parseNaturalLanguage("book Priya Sharma 204 2026-12-25 2026-12-27")
        assertTrue(result is LocalOpsActionProposal.BookRoom)
        val booking = result as LocalOpsActionProposal.BookRoom
        assertEquals("Priya Sharma", booking.guestName)
        assertEquals("204", booking.roomNumber)
        assertEquals("2026-12-25", booking.checkInIso)
        assertEquals("2026-12-27", booking.checkOutIso)
        assertTrue(booking.isMutation)
    }

    @Test
    fun parseNaturalLanguage_bookingInvalidDateOrder_doesNotCreateMutation() {
        val result = GemmaLocalOpsRouter.parseNaturalLanguage("book Priya Sharma 204 2026-12-28 2026-12-25")
        assertFalse(result is LocalOpsActionProposal.BookRoom)
    }

    @Test
    fun parseNaturalLanguage_checkInOutAndClean_parsedCorrectly() {
        val checkIn = GemmaLocalOpsRouter.parseNaturalLanguage("check in room 105")
        val checkOut = GemmaLocalOpsRouter.parseNaturalLanguage("check-out 202")
        val cleanA = GemmaLocalOpsRouter.parseNaturalLanguage("clean 301")
        val cleanB = GemmaLocalOpsRouter.parseNaturalLanguage("mark room 302 as clean")

        assertEquals(LocalOpsActionProposal.CheckInRoom("105"), checkIn)
        assertEquals(LocalOpsActionProposal.CheckOutRoom("202"), checkOut)
        assertEquals(LocalOpsActionProposal.MarkRoomClean("301"), cleanA)
        assertEquals(LocalOpsActionProposal.MarkRoomClean("302"), cleanB)
    }

    @Test
    fun parseNaturalLanguage_housekeepingAndMaintenance_extractsPriorityAndHoldFlag() {
        val hk = GemmaLocalOpsRouter.parseNaturalLanguage("hk 203 deep clean high extra towels")
        assertTrue(hk is LocalOpsActionProposal.CreateHousekeepingTask)
        hk as LocalOpsActionProposal.CreateHousekeepingTask
        assertEquals("203", hk.roomNumber)
        assertEquals("Deep Clean", hk.taskType)
        assertEquals("High", hk.priority)

        val ticket = GemmaLocalOpsRouter.parseNaturalLanguage("ticket 301 AC leaking urgent hold")
        assertTrue(ticket is LocalOpsActionProposal.CreateMaintenanceTicket)
        ticket as LocalOpsActionProposal.CreateMaintenanceTicket
        assertEquals("301", ticket.roomNumber)
        assertEquals("Urgent", ticket.priority)
        assertTrue(ticket.holdRoom)
    }

    @Test
    fun parseNaturalLanguage_rateShift_clampsToSafeGuardrails() {
        val raise = GemmaLocalOpsRouter.parseNaturalLanguage("increase rates by 80%") as LocalOpsActionProposal.ShiftRoomRates
        val drop = GemmaLocalOpsRouter.parseNaturalLanguage("drop rates 50%") as LocalOpsActionProposal.ShiftRoomRates
        val exact = GemmaLocalOpsRouter.parseNaturalLanguage("lower rates by 7.5%") as LocalOpsActionProposal.ShiftRoomRates

        assertEquals(GemmaLocalOpsRouter.MAX_RATE_SHIFT_PCT, raise.pctChange, 0.001f)
        assertEquals(GemmaLocalOpsRouter.MIN_RATE_SHIFT_PCT, drop.pctChange, 0.001f)
        assertEquals(-7.5f, exact.pctChange, 0.001f)
    }

    @Test
    fun parseNaturalLanguage_readQueries_areNonMutating() {
        assertEquals(LocalOpsActionProposal.QueryBriefing, GemmaLocalOpsRouter.parseNaturalLanguage("daily briefing"))
        assertEquals(LocalOpsActionProposal.QueryRevenue, GemmaLocalOpsRouter.parseNaturalLanguage("show revenue & gst"))
        assertEquals(LocalOpsActionProposal.QueryArrivals, GemmaLocalOpsRouter.parseNaturalLanguage("today's arrivals"))
        assertEquals(LocalOpsActionProposal.QueryDepartures, GemmaLocalOpsRouter.parseNaturalLanguage("departures"))
        assertEquals(LocalOpsActionProposal.QueryHousekeeping, GemmaLocalOpsRouter.parseNaturalLanguage("pending housekeeping"))
        assertEquals(LocalOpsActionProposal.QueryMaintenance, GemmaLocalOpsRouter.parseNaturalLanguage("open maintenance tickets"))
        assertEquals(LocalOpsActionProposal.QueryOtaHealth, GemmaLocalOpsRouter.parseNaturalLanguage("ota health"))
        assertEquals(LocalOpsActionProposal.QueryRooms, GemmaLocalOpsRouter.parseNaturalLanguage("rooms"))
        assertEquals(LocalOpsActionProposal.Help, GemmaLocalOpsRouter.parseNaturalLanguage("help"))

        assertFalse(LocalOpsActionProposal.QueryRevenue.isMutation)
        assertFalse(LocalOpsActionProposal.QueryOtaHealth.isMutation)
    }

    @Test
    fun parseGemmaStructuredJson_fencedAndInlineToolCalls_parsedSafely() {
        val fenced = """
            Sure, here is the requested action:
            ```json
            {"action":"book_room","guest":"Aarav Mehta","room":"204","check_in":"2026-12-26","check_out":"2026-12-28"}
            ```
        """.trimIndent()
        val parsedBooking = GemmaLocalOpsRouter.parseGemmaStructuredJson(fenced)
        assertNotNull(parsedBooking)
        assertTrue(parsedBooking is LocalOpsActionProposal.BookRoom)
        assertEquals("Aarav Mehta", (parsedBooking as LocalOpsActionProposal.BookRoom).guestName)

        val inlineTicket = """{"action":"create_maintenance_ticket","room":"401","issue":"Door lock jammed","priority":"Urgent","hold_room":true}"""
        val parsedTicket = GemmaLocalOpsRouter.parseGemmaStructuredJson(inlineTicket)
        assertTrue(parsedTicket is LocalOpsActionProposal.CreateMaintenanceTicket)
        parsedTicket as LocalOpsActionProposal.CreateMaintenanceTicket
        assertTrue(parsedTicket.holdRoom)
        assertEquals("Urgent", parsedTicket.priority)

        val inlineShift = """{"action":"shift_rates","pct":99}"""
        val parsedShift = GemmaLocalOpsRouter.parseGemmaStructuredJson(inlineShift) as LocalOpsActionProposal.ShiftRoomRates
        assertEquals(GemmaLocalOpsRouter.MAX_RATE_SHIFT_PCT, parsedShift.pctChange, 0.001f)
    }

    @Test
    fun parseGemmaStructuredJson_malformedOrInvalidPayloads_returnNullSafely() {
        assertNull(GemmaLocalOpsRouter.parseGemmaStructuredJson("Plain conversational answer with no JSON."))
        assertNull(GemmaLocalOpsRouter.parseGemmaStructuredJson("""{"action":"unknown_op","room":"101"}"""))
        assertNull(GemmaLocalOpsRouter.parseGemmaStructuredJson("""{"action":"check_in","room":"abc"}"""))
        assertNull(GemmaLocalOpsRouter.parseGemmaStructuredJson("""{"action":"book_room","guest":"A","room":"204","check_in":"2026-12-29","check_out":"2026-12-25"}"""))
        assertNull(GemmaLocalOpsRouter.parseGemmaStructuredJson("""{"action":"shift_rates","pct":0}"""))
    }

    @Test
    fun requiredRolesFor_enforcesLeastPrivilegeRbac() {
        val rateRoles = GemmaLocalOpsRouter.requiredRolesFor(LocalOpsActionProposal.ShiftRoomRates(5f))
        assertEquals(setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER), rateRoles)

        val deskRoles = GemmaLocalOpsRouter.requiredRolesFor(LocalOpsActionProposal.CheckInRoom("101"))
        assertTrue(StaffRole.RECEPTIONIST in deskRoles)
        assertFalse(StaffRole.HOUSEKEEPING in deskRoles)

        val hkRoles = GemmaLocalOpsRouter.requiredRolesFor(LocalOpsActionProposal.MarkRoomClean("102"))
        assertTrue(StaffRole.HOUSEKEEPING in hkRoles)
        assertFalse(StaffRole.ACCOUNTANT in hkRoles)
    }

    @Test
    fun isLikelyStrategicQuery_distinguishesComplexPromptsFromSimpleCommands() {
        assertTrue(GemmaLocalOpsRouter.isLikelyStrategicQuery("Suggest a weekend pricing strategy for Navratri"))
        assertTrue(GemmaLocalOpsRouter.isLikelyStrategicQuery("Draft a VIP welcome note for arrivals"))
        assertFalse(GemmaLocalOpsRouter.isLikelyStrategicQuery("clean 204"))
        assertFalse(GemmaLocalOpsRouter.isLikelyStrategicQuery("revenue"))
    }
}
