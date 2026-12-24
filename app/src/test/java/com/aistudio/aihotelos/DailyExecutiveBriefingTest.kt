package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.DailyExecutiveBriefing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyExecutiveBriefingTest {

    @Test
    fun buildValidatedTrimsAndPreservesAllFields() {
        val briefing = DailyExecutiveBriefing.buildValidated(
            forDate = " 2026-12-23 ",
            headline = " Strong occupancy with two urgent turnovers ",
            occupancySummary = " 8 of 12 rooms are occupied (67%), with 2 arrivals due today. ",
            revenueSummary = " Collected revenue stands at ₹64,500 with ₹12,800 open in folios. ",
            housekeepingSummary = " Room 103 turnover is Urgent; Room 303 is In Progress. ",
            priorityAction = " Clear Room 103 turnover before the 14:30 arrival. ",
            alertLevel = "URGENT",
            modelUsed = "gemini-4-hydrogen",
            generatedAtMs = 1_766_500_000_000L
        )

        assertNotNull(briefing)
        assertEquals("2026-12-23", briefing?.forDate)
        assertEquals("Strong occupancy with two urgent turnovers", briefing?.headline)
        assertEquals("urgent", briefing?.alertLevel)
        assertEquals("gemini-4-hydrogen", briefing?.modelUsed)
    }

    @Test
    fun normalizeAlertLevelDefaultsInvalidValuesToNormal() {
        assertEquals("normal", DailyExecutiveBriefing.normalizeAlertLevel("unknown"))
        assertEquals("normal", DailyExecutiveBriefing.normalizeAlertLevel(null))
        assertEquals("attention", DailyExecutiveBriefing.normalizeAlertLevel(" Attention "))
        assertEquals("urgent", DailyExecutiveBriefing.normalizeAlertLevel("URGENT"))
    }

    @Test
    fun buildValidatedRejectsEmptyHeadlineOrAllBlankSummaries() {
        assertNull(
            DailyExecutiveBriefing.buildValidated(
                forDate = "2026-12-23",
                headline = "   ",
                occupancySummary = "50% occupied.",
                revenueSummary = "₹25,000 collected.",
                housekeepingSummary = "All clear.",
                priorityAction = "None",
                alertLevel = "normal"
            )
        )
        assertNull(
            DailyExecutiveBriefing.buildValidated(
                forDate = "2026-12-23",
                headline = "Headline only",
                occupancySummary = "",
                revenueSummary = "  ",
                housekeepingSummary = "",
                priorityAction = "",
                alertLevel = "normal"
            )
        )
        assertNull(DailyExecutiveBriefing.fromJsonString(null))
        assertNull(DailyExecutiveBriefing.fromJsonString(""))
    }

    @Test
    fun shareTextIncludesPropertyAndAllThreeSections() {
        val briefing = DailyExecutiveBriefing(
            forDate = "2026-12-23",
            headline = "Balanced operations",
            occupancySummary = "75% occupied.",
            revenueSummary = "₹48,000 paid.",
            housekeepingSummary = "Room 103 pending.",
            priorityAction = "Inspect Room 103.",
            alertLevel = "attention",
            modelUsed = "gemini-3.5-flash-lite"
        )
        val text = briefing.toShareText("Horizon Grand")
        assertTrue(text.contains("Horizon Grand"))
        assertTrue(text.contains("Occupancy: 75% occupied."))
        assertTrue(text.contains("Revenue: ₹48,000 paid."))
        assertTrue(text.contains("Housekeeping Alerts: Room 103 pending."))
        assertTrue(text.contains("gemini-3.5-flash-lite"))
    }
}
