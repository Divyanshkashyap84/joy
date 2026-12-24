package com.aistudio.aihotelos.data

enum class RewardCategory(val id: String, val label: String) {
    DINING("dining", "Dining"),
    UPGRADE("upgrade", "Upgrade"),
    WELLNESS("wellness", "Wellness"),
    STAY_CREDIT("stay_credit", "Stay Credit")
}

enum class RewardEligibility {
    AVAILABLE,
    NEED_POINTS,
    TIER_LOCKED
}

data class LoyaltyTierSpec(
    val id: String,
    val label: String,
    val rank: Int,
    val minPoints: Int,
    val maxPoints: Int?,
    val earnMultiplier: String,
    val tagline: String,
    val perks: List<String>
)

data class LoyaltyRewardItem(
    val id: String,
    val title: String,
    val description: String,
    val category: RewardCategory,
    val pointsCost: Int,
    val monetaryValueInr: Double,
    val minTierId: String = "standard",
    val termsNote: String = "Valid for 90 days from redemption"
)

data class GuestLoyaltyProgress(
    val currentTier: LoyaltyTierSpec,
    val nextTier: LoyaltyTierSpec?,
    val currentPoints: Int,
    val pointsToNextTier: Int,
    val progressFraction: Float
)

data class RewardEvaluation(
    val reward: LoyaltyRewardItem,
    val eligibility: RewardEligibility,
    val pointsShort: Int,
    val requiredTierLabel: String
)

/**
 * Pure-Kotlin loyalty program catalog, tier progression calculator, perk definitions,
 * voucher eligibility evaluator, and shareable voucher text builder.
 */
object LoyaltyRewardsHelper {

    val tiers: List<LoyaltyTierSpec> = listOf(
        LoyaltyTierSpec(
            id = "standard",
            label = "Standard",
            rank = 0,
            minPoints = 0,
            maxPoints = 2499,
            earnMultiplier = "1.0×",
            tagline = "Heritage Circle Member",
            perks = listOf(
                "Earn 1 pt per ₹100 eligible stay spend",
                "Complimentary welcome masala chai at check-in",
                "Member-only digital check-out & GST receipt"
            )
        ),
        LoyaltyTierSpec(
            id = "silver",
            label = "Silver",
            rank = 1,
            minPoints = 2500,
            maxPoints = 5999,
            earnMultiplier = "1.25×",
            tagline = "Elevated Stay Privileges",
            perks = listOf(
                "1.25× points on room & in-room dining spend",
                "Priority 12:30 PM late check-out (subject to availability)",
                "10% savings on curated courtyard dining",
                "Unlocks Airport Sedan & Spa voucher redemptions"
            )
        ),
        LoyaltyTierSpec(
            id = "gold",
            label = "Gold",
            rank = 2,
            minPoints = 6000,
            maxPoints = 11999,
            earnMultiplier = "1.5×",
            tagline = "Signature Heritage Patron",
            perks = listOf(
                "1.5× points earning across stays & dining",
                "Guaranteed 2:00 PM late check-out",
                "Complimentary room upgrade to next category on arrival",
                "Artisanal welcome fruit & sweet platter"
            )
        ),
        LoyaltyTierSpec(
            id = "platinum",
            label = "Platinum",
            rank = 3,
            minPoints = 12000,
            maxPoints = null,
            earnMultiplier = "2.0×",
            tagline = "Royal Sanctuary Circle",
            perks = listOf(
                "2.0× points earning on every stay & dining folio",
                "Complimentary Royal Suite upgrade eligibility",
                "Dedicated terrace butler & priority concierge desk",
                "Flexible 11:00 AM early check-in & 4:00 PM late check-out"
            )
        )
    )

    val catalog: List<LoyaltyRewardItem> = listOf(
        LoyaltyRewardItem(
            id = "rwd_chai",
            title = "Royal Chai & High Tea for Two",
            description = "Artisanal Assam masala chai pot with seasonal heritage farsan in the courtyard veranda.",
            category = RewardCategory.DINING,
            pointsCost = 450,
            monetaryValueInr = 750.0,
            minTierId = "standard",
            termsNote = "Served daily 16:00–18:30 · Valid 90 days"
        ),
        LoyaltyRewardItem(
            id = "rwd_late_co",
            title = "Guaranteed 2 PM Late Check-Out",
            description = "Relax past standard 11:00 AM departure with a confirmed afternoon keycard extension.",
            category = RewardCategory.STAY_CREDIT,
            pointsCost = 800,
            monetaryValueInr = 1200.0,
            minTierId = "standard",
            termsNote = "Present code at Front Desk before 10:00 AM"
        ),
        LoyaltyRewardItem(
            id = "rwd_dining_1k",
            title = "₹1,000 Heritage Dining Credit",
            description = "Apply directly toward in-room dining orders or rooftop dinner on your active folio.",
            category = RewardCategory.DINING,
            pointsCost = 1200,
            monetaryValueInr = 1000.0,
            minTierId = "standard",
            termsNote = "Valid on food & beverages (excl. taxes)"
        ),
        LoyaltyRewardItem(
            id = "rwd_transfer",
            title = "Complimentary Airport Sedan",
            description = "Private AC chauffeur transfer between Sardar Vallabhbhai Patel Airport and the hotel.",
            category = RewardCategory.STAY_CREDIT,
            pointsCost = 2000,
            monetaryValueInr = 2200.0,
            minTierId = "silver",
            termsNote = "Reserve at least 4 hours before flight time"
        ),
        LoyaltyRewardItem(
            id = "rwd_spa",
            title = "60-Min Ayurvedic Courtyard Spa",
            description = "Restorative warm-oil heritage therapy for one guest with herbal infusion ritual.",
            category = RewardCategory.WELLNESS,
            pointsCost = 2600,
            monetaryValueInr = 3200.0,
            minTierId = "silver",
            termsNote = "Appointments available 10:00–20:00"
        ),
        LoyaltyRewardItem(
            id = "rwd_upgrade",
            title = "Emerald Suite Room Upgrade",
            description = "Elevate one confirmed Heritage King night into a spacious Emerald Suite.",
            category = RewardCategory.UPGRADE,
            pointsCost = 3500,
            monetaryValueInr = 4500.0,
            minTierId = "gold",
            termsNote = "Subject to suite inventory on check-in day"
        ),
        LoyaltyRewardItem(
            id = "rwd_thali",
            title = "Private Rooftop Royal Thali Dinner",
            description = "Curated five-course Gujarati heritage tasting menu for two under lantern lighting.",
            category = RewardCategory.DINING,
            pointsCost = 4200,
            monetaryValueInr = 4800.0,
            minTierId = "gold",
            termsNote = "Advance confirmation with Concierge required"
        ),
        LoyaltyRewardItem(
            id = "rwd_night",
            title = "Complimentary Heritage King Night",
            description = "Redeem one full base-tariff night stay including artisan breakfast for two.",
            category = RewardCategory.STAY_CREDIT,
            pointsCost = 6500,
            monetaryValueInr = 6200.0,
            minTierId = "platinum",
            termsNote = "Taxes extra as per applicable GST slab"
        )
    )

    fun tierSpecFor(tierId: String): LoyaltyTierSpec =
        tiers.firstOrNull { it.id.equals(tierId.trim(), ignoreCase = true) } ?: tiers.first()

    fun tierSpecForPoints(points: Int): LoyaltyTierSpec =
        tiers.lastOrNull { points >= it.minPoints } ?: tiers.first()

    fun computeProgress(points: Int, explicitTierId: String? = null): GuestLoyaltyProgress {
        val safePoints = points.coerceAtLeast(0)
        val byPoints = tierSpecForPoints(safePoints)
        val explicit = explicitTierId?.let { tierSpecFor(it) }
        // Preserve highest status tier (so spending points never strips earned status)
        val current = if (explicit != null && explicit.rank > byPoints.rank) explicit else byPoints
        val next = tiers.firstOrNull { it.rank == current.rank + 1 }

        if (next == null) {
            return GuestLoyaltyProgress(
                currentTier = current,
                nextTier = null,
                currentPoints = safePoints,
                pointsToNextTier = 0,
                progressFraction = 1f
            )
        }
        val range = (next.minPoints - current.minPoints).coerceAtLeast(1)
        val progress = ((safePoints - current.minPoints).toFloat() / range.toFloat()).coerceIn(0f, 1f)
        val needed = (next.minPoints - safePoints).coerceAtLeast(0)
        return GuestLoyaltyProgress(
            currentTier = current,
            nextTier = next,
            currentPoints = safePoints,
            pointsToNextTier = needed,
            progressFraction = progress
        )
    }

    fun evaluateReward(
        guestPoints: Int,
        guestTierId: String,
        reward: LoyaltyRewardItem
    ): RewardEvaluation {
        val currentTier = tierSpecFor(guestTierId)
        val byPointsTier = tierSpecForPoints(guestPoints)
        val effectiveRank = maxOf(currentTier.rank, byPointsTier.rank)
        val requiredTier = tierSpecFor(reward.minTierId)
        val pointsShort = (reward.pointsCost - guestPoints).coerceAtLeast(0)

        val eligibility = when {
            effectiveRank < requiredTier.rank -> RewardEligibility.TIER_LOCKED
            pointsShort > 0 -> RewardEligibility.NEED_POINTS
            else -> RewardEligibility.AVAILABLE
        }
        return RewardEvaluation(
            reward = reward,
            eligibility = eligibility,
            pointsShort = pointsShort,
            requiredTierLabel = requiredTier.label
        )
    }

    fun vouchersForGuest(
        vouchers: List<LoyaltyVoucherEntity>,
        guestId: String
    ): List<LoyaltyVoucherEntity> =
        vouchers.filter { it.guestId == guestId }
            .sortedWith(
                compareBy<LoyaltyVoucherEntity> {
                    when (it.status.lowercase()) {
                        "active" -> 0
                        "used" -> 1
                        else -> 2
                    }
                }.thenByDescending { it.redeemedAt }
            )

    fun activeVoucherCountForGuest(
        vouchers: List<LoyaltyVoucherEntity>,
        guestId: String
    ): Int = vouchers.count { it.guestId == guestId && it.status.equals("active", ignoreCase = true) }

    fun filterCatalog(category: RewardCategory?): List<LoyaltyRewardItem> =
        if (category == null) catalog else catalog.filter { it.category == category }

    fun buildShareableVoucherText(
        voucher: LoyaltyVoucherEntity,
        property: PropertyConfigEntity?
    ): String = buildString {
        appendLine(property?.propertyName ?: "Horizon Grand Heritage Hotel")
        appendLine("LOYALTY REWARD VOUCHER")
        appendLine("────────────────────────────")
        appendLine("Reward: ${voucher.title}")
        appendLine("Guest: ${voucher.guestName}")
        appendLine("Voucher Code: ${voucher.voucherCode}")
        appendLine("Category: ${voucher.category}")
        appendLine("Status: ${voucher.status.uppercase()}")
        appendLine("Valid Until: ${voucher.expiresDate}")
        appendLine("Points Redeemed: ${voucher.pointsSpent} pts")
        if (voucher.notes.isNotBlank()) {
            appendLine("Note: ${voucher.notes}")
        }
        appendLine("────────────────────────────")
        append("Present this code at the Front Desk or via Guest Concierge.")
    }
}
