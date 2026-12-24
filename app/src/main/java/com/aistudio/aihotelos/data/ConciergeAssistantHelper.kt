package com.aistudio.aihotelos.data

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * High-level inquiry topics surfaced in the Guest Concierge experience.
 * Keeps prompt suggestions, quick-guide tabs, and reply follow-up actions aligned.
 */
enum class ConciergeTopic(val id: String, val label: String) {
    ALL("all", "All"),
    AMENITIES("amenities", "Amenities"),
    ATTRACTIONS("attractions", "Local Gems"),
    ROOM_SERVICE("room_service", "Room Service"),
    STAY_CARE("stay_care", "Stay & Care");

    companion object {
        fun fromId(id: String): ConciergeTopic =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

/**
 * Tab destinations inside the interactive Concierge Quick Guide sheet.
 */
enum class ConciergeGuideTab(val label: String) {
    AMENITIES("Amenities"),
    ATTRACTIONS("Local Gems"),
    ROOM_SERVICE("Room Service")
}

data class MenuItemEvaluation(
    val item: MenuItemEntity,
    val allergyWarning: String?,
    val matchesGuestDiet: Boolean
)

/**
 * Pure-Kotlin helper for the AI Guest Concierge.
 * Free of Android/org.json dependencies so it can be thoroughly tested on the JVM.
 */
object ConciergeAssistantHelper {

    private val allergenKeywords: Map<String, List<String>> = mapOf(
        "peanut" to listOf("peanut", "groundnut", "satay", "praline"),
        "nut" to listOf("nut", "almond", "cashew", "pistachio", "walnut", "badam", "kaju", "pista", "korma", "makhani"),
        "dairy" to listOf("dairy", "milk", "cream", "butter", "ghee", "paneer", "cheese", "curd", "yogurt", "lassi", "rabdi", "malai"),
        "gluten" to listOf("gluten", "wheat", "naan", "roti", "paratha", "bread", "toast", "pasta", "thepla", "bhakri", "kulcha", "puff"),
        "shellfish" to listOf("shellfish", "shrimp", "prawn", "crab", "lobster"),
        "egg" to listOf("egg", "omelette", "omelet", "bhurji", "mayo", "frittata"),
        "soy" to listOf("soy", "tofu", "edamame", "teriyaki")
    )

    fun resolveActiveGuest(
        roomNumber: String?,
        rooms: List<RoomEntity>,
        guests: List<GuestEntity>
    ): Pair<RoomEntity?, GuestEntity?> {
        if (roomNumber.isNullOrBlank()) return null to null
        val room = rooms.firstOrNull { it.number == roomNumber } ?: return null to null
        val guestName = room.activeGuestName?.trim().orEmpty()
        val guest = if (guestName.isNotEmpty()) {
            guests.firstOrNull { it.fullName.equals(guestName, ignoreCase = true) }
        } else {
            null
        }
        return room to guest
    }

    fun promptsForTopic(
        topic: ConciergeTopic,
        room: RoomEntity?,
        guest: GuestEntity?,
        property: PropertyConfigEntity?
    ): List<String> {
        val city = property?.city?.ifBlank { "the city" } ?: "the city"
        val roomTag = room?.let { " for Room ${it.number}" }.orEmpty()
        val dietHint = guest?.dietary?.trim()?.takeIf { it.isNotEmpty() }
        val allergyHint = guest?.allergies?.trim()?.takeIf { it.isNotEmpty() }

        return when (topic) {
            ConciergeTopic.AMENITIES -> listOf(
                "How do I connect to guest Wi-Fi$roomTag?",
                "What are check-in and check-out timings?",
                "What amenities and front-desk services are included?",
                "Is early check-in or late check-out possible?"
            )
            ConciergeTopic.ATTRACTIONS -> listOf(
                "Best heritage attractions nearby in $city?",
                "Suggest a relaxed half-day itinerary around $city",
                "Which nearby places are open this evening?",
                "Top local cultural spots within 15 minutes drive"
            )
            ConciergeTopic.ROOM_SERVICE -> listOf(
                when {
                    dietHint != null && allergyHint != null ->
                        "Recommend $dietHint dinner options safe from $allergyHint"
                    dietHint != null ->
                        "Recommend the best $dietHint dishes from room service"
                    allergyHint != null ->
                        "Which room service dishes are safe for my $allergyHint allergy?"
                    else ->
                        "Recommend a signature dinner from room service"
                },
                "What breakfast and beverages are available right now?",
                "Fastest room service dishes ready under 20 minutes?",
                "Pair a main course with a beverage from the menu"
            )
            ConciergeTopic.STAY_CARE -> listOf(
                "I'd like to request fresh towels & housekeeping$roomTag",
                "How can I extend my check-out time?",
                "Can you arrange evening turndown service$roomTag?",
                "Who do I call at the Front Desk for urgent assistance?"
            )
            ConciergeTopic.ALL -> listOf(
                if (dietHint != null || allergyHint != null) {
                    "Recommend room service matching my dietary preferences"
                } else {
                    "Recommend a signature dinner from room service"
                },
                "What are today's check-in, check-out & Wi-Fi details?",
                "Best heritage attractions nearby in $city?",
                "Suggest an evening itinerary in $city",
                "How do I request housekeeping or extra amenities$roomTag?"
            )
        }
    }

    fun extractDietaryTags(menu: List<MenuItemEntity>): List<String> {
        val dynamicTags = menu
            .filter { it.isAvailable }
            .map { it.dietaryTag.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        return listOf("All") + dynamicTags
    }

    fun detectAllergyWarning(item: MenuItemEntity, rawAllergies: String?): String? {
        val allergiesText = rawAllergies?.trim().orEmpty()
        if (allergiesText.isEmpty() || allergiesText.equals("none", ignoreCase = true)) return null

        val lowerAllergies = allergiesText.lowercase()
        val searchable = "${item.name} ${item.description} ${item.category}".lowercase()

        val tokens = lowerAllergies
            .split(",", ";", "/", "&", " and ")
            .map { it.trim() }
            .filter { it.length >= 3 }

        for ((canonical, keywords) in allergenKeywords) {
            val guestHasAllergen = keywords.any { kw -> lowerAllergies.contains(kw) }
            if (guestHasAllergen) {
                val dishMatches = keywords.any { kw -> searchable.contains(kw) }
                if (dishMatches) {
                    return "May contain ${canonical.replaceFirstChar { it.uppercase() }}"
                }
            }
        }

        // Direct custom token check for uncommon allergens (e.g., "sesame", "mushroom")
        for (token in tokens) {
            if (searchable.contains(token)) {
                return "Check allergen: ${token.replaceFirstChar { it.uppercase() }}"
            }
        }
        return null
    }

    fun filterAndEvaluateMenu(
        menu: List<MenuItemEntity>,
        guest: GuestEntity?,
        dietaryFilter: String = "All",
        categoryFilter: String = "All"
    ): List<MenuItemEvaluation> {
        val guestDiet = guest?.dietary?.trim().orEmpty().lowercase()
        return menu
            .filter { it.isAvailable }
            .filter { item ->
                dietaryFilter.equals("All", ignoreCase = true) ||
                    item.dietaryTag.equals(dietaryFilter, ignoreCase = true)
            }
            .filter { item ->
                categoryFilter.equals("All", ignoreCase = true) ||
                    item.category.equals(categoryFilter, ignoreCase = true)
            }
            .map { item ->
                val warning = detectAllergyWarning(item, guest?.allergies)
                val itemTag = item.dietaryTag.trim().lowercase()
                val matchesDiet = when {
                    guestDiet.isEmpty() || guestDiet == "none" -> false
                    guestDiet.contains("vegan") -> itemTag == "vegan"
                    guestDiet.contains("jain") -> itemTag == "jain"
                    guestDiet.contains("veg") -> itemTag in setOf("veg", "jain", "vegan")
                    else -> itemTag.contains(guestDiet)
                }
                MenuItemEvaluation(
                    item = item,
                    allergyWarning = warning,
                    matchesGuestDiet = matchesDiet
                )
            }
            .sortedWith(
                compareBy<MenuItemEvaluation> { it.allergyWarning != null }
                    .thenByDescending { it.matchesGuestDiet }
                    .thenBy { it.item.category }
                    .thenBy { it.item.name }
            )
    }

    fun detectReplyTopic(replyText: String): ConciergeTopic? {
        val lower = replyText.lowercase()
        if (lower.isBlank()) return null

        val roomServiceScore = countHits(
            lower,
            listOf("menu", "dish", "dinner", "breakfast", "lunch", "beverage", "prep", "room service", "order", "jain", "vegan", "paneer", "chai", "coffee", "₹")
        )
        val attractionScore = countHits(
            lower,
            listOf("attraction", "heritage", "drive", "km", "itinerary", "temple", "lake", "riverfront", "museum", "stepwell", "ashram", "opening hours", "visit")
        )
        val amenityScore = countHits(
            lower,
            listOf("wi-fi", "wifi", "ssid", "check-in", "check-out", "check in", "check out", "front desk", "bandwidth", "mbps", "amenity", "amenities")
        )
        val stayCareScore = countHits(
            lower,
            listOf("housekeeping", "towel", "turndown", "pillow", "cleaning", "late check-out", "extend")
        )

        val scores = listOf(
            ConciergeTopic.ROOM_SERVICE to roomServiceScore,
            ConciergeTopic.ATTRACTIONS to attractionScore,
            ConciergeTopic.AMENITIES to amenityScore,
            ConciergeTopic.STAY_CARE to stayCareScore
        )
        val best = scores.maxByOrNull { it.second } ?: return null
        return if (best.second >= 2) best.first else null
    }

    fun formatConciergeOrderSummary(itemName: String, quantity: Int): String {
        val safeQty = quantity.coerceIn(1, 10)
        return "${safeQty}× ${itemName.trim()}"
    }

    fun computeOrderTotal(unitPrice: Double, quantity: Int): Double {
        val safePrice = BigDecimal.valueOf(unitPrice.coerceAtLeast(0.0))
        val safeQty = BigDecimal.valueOf(quantity.coerceIn(1, 10).toLong())
        return safePrice.multiply(safeQty).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun guideTabForTopic(topic: ConciergeTopic): ConciergeGuideTab = when (topic) {
        ConciergeTopic.ATTRACTIONS -> ConciergeGuideTab.ATTRACTIONS
        ConciergeTopic.ROOM_SERVICE -> ConciergeGuideTab.ROOM_SERVICE
        else -> ConciergeGuideTab.AMENITIES
    }

    private fun countHits(text: String, keywords: List<String>): Int =
        keywords.count { text.contains(it) }
}
