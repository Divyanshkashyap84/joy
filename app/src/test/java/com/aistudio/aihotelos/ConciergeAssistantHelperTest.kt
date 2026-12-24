package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.ConciergeAssistantHelper
import com.aistudio.aihotelos.data.ConciergeGuideTab
import com.aistudio.aihotelos.data.ConciergeTopic
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConciergeAssistantHelperTest {

    private val sampleProperty = PropertyConfigEntity(
        id = 1,
        propertyName = "Horizon Grand Heritage Hotel",
        city = "Ahmedabad",
        state = "Gujarat",
        address = "Heritage Road",
        phone = "+91 79 4000 1234",
        checkInTime = "14:00",
        checkOutTime = "11:00",
        wifiSsid = "Horizon-Guest-5G",
        wifiSecurity = "WPA3",
        wifiPassword = "secret",
        wifiBandwidthMbps = 300,
        welcomeTitle = "Welcome",
        gstNumber = "24AABCH1234F1Z5"
    )

    private val room101 = RoomEntity(
        id = "r1",
        number = "101",
        floor = 1,
        roomType = "Heritage King",
        capacity = 2,
        nightlyRate = 6500.0,
        status = "occupied",
        cleanliness = "clean",
        qrToken = "QR-101",
        activeGuestName = "Aarav Mehta"
    )

    private val guestAarav = GuestEntity(
        id = "g1",
        fullName = "Aarav Mehta",
        loyaltyTier = "platinum",
        dietary = "Veg",
        allergies = "Peanuts, Dairy"
    )

    private val menu = listOf(
        MenuItemEntity(
            id = "m1",
            name = "Paneer Butter Masala",
            category = "Mains",
            dietaryTag = "Veg",
            price = 480.0,
            prepMinutes = 20,
            description = "Rich tomato gravy finished with cream and butter",
            isAvailable = true
        ),
        MenuItemEntity(
            id = "m2",
            name = "Jain Dal Khichdi",
            category = "Mains",
            dietaryTag = "Jain",
            price = 340.0,
            prepMinutes = 15,
            description = "Comforting rice and lentil bowl with light cumin",
            isAvailable = true
        ),
        MenuItemEntity(
            id = "m3",
            name = "Peanut Chikki Sundae",
            category = "Signature",
            dietaryTag = "Veg",
            price = 290.0,
            prepMinutes = 10,
            description = "Crunchy peanut brittle over dessert",
            isAvailable = true
        ),
        MenuItemEntity(
            id = "m4",
            name = "Sold Out Thali",
            category = "Mains",
            dietaryTag = "Veg",
            price = 620.0,
            prepMinutes = 25,
            description = "Unavailable dish",
            isAvailable = false
        ),
        MenuItemEntity(
            id = "m5",
            name = "Grilled Chicken Tikka",
            category = "Mains",
            dietaryTag = "Non-Veg",
            price = 560.0,
            prepMinutes = 22,
            description = "Smoked char-grilled chicken skewers",
            isAvailable = true
        )
    )

    @Test
    fun resolveActiveGuest_matchesCaseInsensitively() {
        val (room, guest) = ConciergeAssistantHelper.resolveActiveGuest(
            roomNumber = "101",
            rooms = listOf(room101),
            guests = listOf(guestAarav.copy(fullName = "aarav mehta"))
        )
        assertEquals("101", room?.number)
        assertNotNull(guest)
    }

    @Test
    fun resolveActiveGuest_returnsNullsForBlankOrMissingRoom() {
        assertEquals(null to null, ConciergeAssistantHelper.resolveActiveGuest(null, listOf(room101), listOf(guestAarav)))
        assertEquals(null to null, ConciergeAssistantHelper.resolveActiveGuest("999", listOf(room101), listOf(guestAarav)))
    }

    @Test
    fun promptsForTopic_personalizesDietAllergyAndCity() {
        val roomServicePrompts = ConciergeAssistantHelper.promptsForTopic(
            topic = ConciergeTopic.ROOM_SERVICE,
            room = room101,
            guest = guestAarav,
            property = sampleProperty
        )
        assertTrue(roomServicePrompts.first().contains("Veg", ignoreCase = true))
        assertTrue(roomServicePrompts.first().contains("Peanuts, Dairy", ignoreCase = true))

        val attractionPrompts = ConciergeAssistantHelper.promptsForTopic(
            topic = ConciergeTopic.ATTRACTIONS,
            room = room101,
            guest = guestAarav,
            property = sampleProperty
        )
        assertTrue(attractionPrompts.any { it.contains("Ahmedabad") })
    }

    @Test
    fun filterAndEvaluateMenu_excludesUnavailableFlagsAllergensAndSortsSafeMatchesFirst() {
        val results = ConciergeAssistantHelper.filterAndEvaluateMenu(
            menu = menu,
            guest = guestAarav,
            dietaryFilter = "All"
        )

        // Unavailable dish excluded
        assertTrue(results.none { it.item.id == "m4" })

        // Jain Dal Khichdi matches Veg diet and has zero allergen warnings -> first!
        assertEquals("m2", results.first().item.id)
        assertNull(results.first().allergyWarning)
        assertTrue(results.first().matchesGuestDiet)

        // Peanut & Dairy dishes flagged and sorted after safe options
        val paneer = results.first { it.item.id == "m1" }
        assertNotNull(paneer.allergyWarning)
        assertTrue(paneer.allergyWarning!!.contains("Dairy", ignoreCase = true))

        val peanut = results.first { it.item.id == "m3" }
        assertNotNull(peanut.allergyWarning)
        assertTrue(peanut.allergyWarning!!.contains("Peanut", ignoreCase = true))
    }

    @Test
    fun filterAndEvaluateMenu_respectsDietaryFilter() {
        val vegOnly = ConciergeAssistantHelper.filterAndEvaluateMenu(
            menu = menu,
            guest = null,
            dietaryFilter = "Jain"
        )
        assertEquals(listOf("m2"), vegOnly.map { it.item.id })
    }

    @Test
    fun detectAllergyWarning_supportsCustomAllergenToken() {
        val warning = ConciergeAssistantHelper.detectAllergyWarning(menu[1], "sesame, cumin")
        assertNotNull(warning)
        assertTrue(warning!!.contains("Cumin", ignoreCase = true))
    }

    @Test
    fun detectReplyTopic_identifiesCoreConciergeDomains() {
        assertEquals(
            ConciergeTopic.ROOM_SERVICE,
            ConciergeAssistantHelper.detectReplyTopic("Try our Jain Dal Khichdi from room service for ₹340, ready in ~15 min prep.")
        )
        assertEquals(
            ConciergeTopic.ATTRACTIONS,
            ConciergeAssistantHelper.detectReplyTopic("Adalaj Stepwell is 12 km (25 min drive). Great heritage itinerary stop; opening hours 8 AM.")
        )
        assertEquals(
            ConciergeTopic.AMENITIES,
            ConciergeAssistantHelper.detectReplyTopic("Connect to Guest Wi-Fi SSID Horizon-Guest-5G (300 Mbps). Check-in is 14:00, check-out 11:00.")
        )
        assertEquals(
            ConciergeTopic.STAY_CARE,
            ConciergeAssistantHelper.detectReplyTopic("We can send fresh towels and schedule housekeeping or evening turndown.")
        )
        assertNull(ConciergeAssistantHelper.detectReplyTopic("Hello!"))
    }

    @Test
    fun orderSummaryAndTotal_computeExactRoundedAmounts() {
        assertEquals("3× Jain Dal Khichdi", ConciergeAssistantHelper.formatConciergeOrderSummary(" Jain Dal Khichdi ", 3))
        assertEquals(1020.0, ConciergeAssistantHelper.computeOrderTotal(340.0, 3), 0.001)
        assertEquals(599.98, ConciergeAssistantHelper.computeOrderTotal(199.993, 3), 0.001)
    }

    @Test
    fun extractDietaryTags_returnsSortedAvailableTagsWithAllFirst() {
        val tags = ConciergeAssistantHelper.extractDietaryTags(menu)
        assertEquals(listOf("All", "Jain", "Non-Veg", "Veg"), tags)
    }

    @Test
    fun guideTabForTopic_mapsAccurately() {
        assertEquals(ConciergeGuideTab.ATTRACTIONS, ConciergeAssistantHelper.guideTabForTopic(ConciergeTopic.ATTRACTIONS))
        assertEquals(ConciergeGuideTab.ROOM_SERVICE, ConciergeAssistantHelper.guideTabForTopic(ConciergeTopic.ROOM_SERVICE))
        assertEquals(ConciergeGuideTab.AMENITIES, ConciergeAssistantHelper.guideTabForTopic(ConciergeTopic.AMENITIES))
        assertEquals(ConciergeGuideTab.AMENITIES, ConciergeAssistantHelper.guideTabForTopic(ConciergeTopic.STAY_CARE))
    }
}
