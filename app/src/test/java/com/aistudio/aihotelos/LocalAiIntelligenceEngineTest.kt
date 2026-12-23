package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.LocalAiIntelligenceEngine
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.OtaChannelConnector
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.RoomMappingEntry
import com.aistudio.aihotelos.data.SyncQueueEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAiIntelligenceEngineTest {

    private val sampleRooms = listOf(
        RoomEntity(id = "r1", number = "101", floor = 1, roomType = "Heritage King", capacity = 2, nightlyRate = 6000.0, status = "occupied", cleanliness = "clean", qrToken = "qr1"),
        RoomEntity(id = "r2", number = "102", floor = 1, roomType = "Heritage King", capacity = 2, nightlyRate = 6000.0, status = "available", cleanliness = "dirty", qrToken = "qr2"),
        RoomEntity(id = "r3", number = "201", floor = 2, roomType = "Deluxe Suite", capacity = 3, nightlyRate = 10000.0, status = "occupied", cleanliness = "clean", qrToken = "qr3")
    )

    private val sampleReservations = listOf(
        ReservationEntity(
            id = "res1", reference = "HG-1001", guestId = "g1", guestName = "Aarav Patel",
            roomId = "r1", roomNumber = "101", roomType = "Heritage King", checkIn = "2026-12-23", checkOut = "2026-12-25",
            status = "checked_in", source = "direct_web", nightlyRate = 6000.0, totalBase = 12000.0,
            gstPercent = 12, gstAmount = 1440.0, totalWithTax = 13440.0
        )
    )

    private val sampleInvoices = listOf(
        InvoiceEntity(
            id = "i1", invoiceNumber = "INV-1", reservationId = "res1", guestName = "Aarav Patel",
            description = "Room stay", baseAmount = 12000.0, gstPercent = 12, gstAmount = 1440.0,
            totalAmount = 13440.0, status = "paid", paymentMethod = "upi", createdDate = "2026-12-23"
        )
    )

    private val sampleEvent = CityEventEntity(
        id = "ev1", title = "Navratri Heritage Fest", city = "Ahmedabad", category = "Cultural",
        startDate = "2026-12-26", endDate = "2026-12-28", daysOut = 3, demandLevel = "extreme",
        impactScore = 88, avgOccupancyPct = 92, marketGapPct = 18, upliftPotentialInr = 25000.0,
        venue = "Sabarmati Riverfront", distanceKm = 3.2
    )

    private val sampleChannelState = ChannelManagerState(
        connectors = listOf(
            OtaChannelConnector(
                id = "c1", name = "Booking.com", category = "OTA", health = ConnectorHealth.AUTH_EXPIRED,
                latencyMs = 0, commissionPct = 15.0, markupPct = 0.0, promoDiscountPct = 0.0,
                paymentFeePct = 1.5, cancellationRatePct = 10.0, paymentDelayDays = 7, queueDepth = 2,
                lastSyncEpochMs = 0L, capabilities = "ARI"
            )
        ),
        mappings = emptyList(),
        rateCells = emptyList(),
        rateHistory = emptyList(),
        syncQueue = emptyList(),
        protection = com.aistudio.aihotelos.data.InventoryProtectionConfig(),
        promotions = emptyList(),
        parityAlerts = emptyList(),
        settlements = emptyList()
    )

    private val sampleProperty = PropertyConfigEntity(
        propertyName = "Horizon Grand Heritage",
        city = "Ahmedabad",
        state = "Gujarat",
        address = "Ashram Rd",
        phone = "+91 79 2658 0000",
        checkInTime = "2:00 PM",
        checkOutTime = "11:00 AM",
        wifiSsid = "HGH-Guest",
        wifiSecurity = "WPA2",
        wifiPassword = "SECRET-PASSWORD-123",
        wifiBandwidthMbps = 500,
        welcomeTitle = "Welcome",
        gstNumber = "24ABCDE1234F1Z5"
    )

    @Test
    fun generateDailyInsights_computesRealMetricsFromLiveDb() {
        val insights = LocalAiIntelligenceEngine.generateDailyInsights(
            todayIso = "2026-12-23",
            rooms = sampleRooms,
            reservations = sampleReservations,
            invoices = sampleInvoices,
            hkTasks = emptyList(),
            maintTickets = emptyList(),
            cityEvents = listOf(sampleEvent),
            channelState = sampleChannelState
        )
        assertEquals(5, insights.size)
        assertTrue(insights.any { it.title.contains("67%") }) // 2/3 rooms occupied
        assertTrue(insights.any { it.title.contains("Navratri Heritage Fest") })
        assertTrue(insights.any { it.category == "revenue" && it.title.contains("13,440") })
    }

    @Test
    fun buildMarketIntelReport_generatesForecastAndPricingMovesWithoutCloudApi() {
        val report = LocalAiIntelligenceEngine.buildMarketIntelReport(
            city = "Ahmedabad",
            horizonDays = 10,
            scenarioNote = "festival surge",
            rooms = sampleRooms,
            reservations = sampleReservations,
            cityEvents = listOf(sampleEvent)
        )
        assertEquals(10, report.forecastDays.size)
        assertTrue(report.pricingMoves.isNotEmpty())
        assertTrue(report.executiveSummary.contains("Offline Local Engine"))
        assertTrue(report.compSet.isNotEmpty())
    }

    @Test
    fun generatePricingRuleForEvent_appliesExtremeDemandLift() {
        val move = LocalAiIntelligenceEngine.generatePricingRuleForEvent(sampleEvent, sampleRooms)
        assertTrue(move.suggestedRateInr > move.currentRateInr)
        assertTrue(move.title.contains("+20%"))
    }

    @Test
    fun answerConciergeQuestion_enforcesPrivacyAndHidesWifiPassword() {
        val revReply = LocalAiIntelligenceEngine.answerConciergeQuestion(
            question = "What is today's hotel revenue and GSTIN?",
            property = sampleProperty,
            rooms = sampleRooms,
            menuItems = emptyList(),
            attractions = emptyList(),
            verifiedRoomNumber = "101"
        )
        assertTrue(revReply.contains("private", ignoreCase = true))
        assertFalse(revReply.contains("13,440"))

        val wifiReply = LocalAiIntelligenceEngine.answerConciergeQuestion(
            question = "What is the wifi password?",
            property = sampleProperty,
            rooms = sampleRooms,
            menuItems = listOf(MenuItemEntity("m1", "Dal Tadka", "Mains", "Veg", 450.0, 20, "Classic yellow dal", true)),
            attractions = listOf(NearbyAttractionEntity("a1", "Sabarmati Ashram", "Heritage", 3.5, 12, "8 AM - 6 PM", "Peaceful riverfront")),
            verifiedRoomNumber = "101"
        )
        assertTrue(wifiReply.contains("HGH-Guest"))
        assertFalse(wifiReply.contains("SECRET-PASSWORD-123"))
    }

    @Test
    fun auditOtaMappings_detectsDuplicatesAndCapacityConflicts() {
        val mappings = listOf(
            RoomMappingEntry("m1", "c1", "Booking.com", "Heritage King", "Heritage King Room", "EP", 50, true, "Pending"),
            RoomMappingEntry("m2", "c1", "Booking.com", "Heritage King", "Heritage King Room", "EP", 50, true, "Pending"),
            RoomMappingEntry("m3", "c1", "Booking.com", "Deluxe Suite", "Suite", "CP", 50, false, "Pending")
        )
        val audited = LocalAiIntelligenceEngine.auditOtaMappings(mappings, sampleRooms)
        assertEquals("Approved", audited["m1"]?.status)
        assertEquals("Conflict", audited["m2"]?.status) // duplicate
        assertEquals("Conflict", audited["m3"]?.status) // capacity mismatch
    }

    @Test
    fun diagnoseChannelHealth_reportsAuthActionAndDeadLetterEvents() {
        val connector = sampleChannelState.connectors.first()
        val events = listOf(
            SyncQueueEvent("e1", "k1", "c1", "Booking.com", "ARI_UPDATE", "Push Rm 101", 1, 3, "Dead Letter")
        )
        val diag = LocalAiIntelligenceEngine.diagnoseChannelHealth(connector, events)
        assertTrue(diag.contains("Refresh Auth"))
        assertTrue(diag.contains("Dead Letter"))
    }

    @Test
    fun interpretMultilingualOpsCommand_parsesHinglishAndEnglishCommands() {
        val hinglish = LocalAiIntelligenceEngine.interpretMultilingualOpsCommand(
            rawText = "Heritage King rate badhao 10% 3 din",
            roomTypes = listOf("Heritage King", "Deluxe Suite"),
            channelNames = listOf("Booking.com")
        )
        assertEquals("RATE_ADJUST", hinglish.actionType)
        assertEquals("Hindi/Hinglish", hinglish.detectedLanguage)
        assertEquals("Heritage King", hinglish.roomType)
        assertEquals(10.0, hinglish.rateDeltaPct, 0.01)
        assertEquals(3, hinglish.daysCount)

        val stopSell = LocalAiIntelligenceEngine.interpretMultilingualOpsCommand(
            rawText = "stop sell 2 days",
            roomTypes = listOf("Heritage King"),
            channelNames = listOf("Booking.com")
        )
        assertEquals("STOP_SELL", stopSell.actionType)
        assertEquals(2, stopSell.daysCount)
    }

    @Test
    fun answerWhatsAppQuestion_isolatesGuestFromOwnerBriefing() {
        val ownerReply = LocalAiIntelligenceEngine.answerWhatsAppQuestion(
            isOwnerVerified = true,
            prompt = "revenue",
            todayIso = "2026-12-23",
            property = sampleProperty,
            rooms = sampleRooms,
            reservations = sampleReservations,
            invoices = sampleInvoices,
            hkTasks = emptyList(),
            maintTickets = emptyList(),
            diningOrders = emptyList(),
            menuItems = emptyList(),
            attractions = emptyList(),
            channelState = sampleChannelState,
            insights = emptyList()
        )
        assertTrue(ownerReply.contains("13,440"))

        val guestReply = LocalAiIntelligenceEngine.answerWhatsAppQuestion(
            isOwnerVerified = false,
            prompt = "what is the revenue?",
            todayIso = "2026-12-23",
            property = sampleProperty,
            rooms = sampleRooms,
            reservations = sampleReservations,
            invoices = sampleInvoices,
            hkTasks = emptyList(),
            maintTickets = emptyList(),
            diningOrders = emptyList(),
            menuItems = emptyList(),
            attractions = emptyList(),
            channelState = sampleChannelState,
            insights = emptyList()
        )
        assertFalse(guestReply.contains("13,440"))
        assertTrue(guestReply.contains("private", ignoreCase = true))
    }
}
