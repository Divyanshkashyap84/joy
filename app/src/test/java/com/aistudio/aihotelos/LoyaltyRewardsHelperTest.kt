package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.LoyaltyRewardsHelper
import com.aistudio.aihotelos.data.LoyaltyVoucherEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RewardCategory
import com.aistudio.aihotelos.data.RewardEligibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoyaltyRewardsHelperTest {

    private val property = PropertyConfigEntity(
        propertyName = "Horizon Grand Heritage Hotel",
        city = "Ahmedabad",
        state = "Gujarat",
        address = "Ashram Road, Ahmedabad",
        phone = "+91 79 4012 8800",
        checkInTime = "14:00",
        checkOutTime = "11:00",
        wifiSsid = "HorizonGuest",
        wifiSecurity = "WPA3",
        wifiPassword = "secret",
        wifiBandwidthMbps = 500,
        welcomeTitle = "Welcome",
        gstNumber = "24AABCH7120K1Z5"
    )

    @Test
    fun computeProgress_preservesEarnedTierAndComputesFraction() {
        // Silver member whose spendable balance dipped below 2500 after redeeming
        val dipped = LoyaltyRewardsHelper.computeProgress(points = 1200, explicitTierId = "silver")
        assertEquals("silver", dipped.currentTier.id)
        assertEquals("gold", dipped.nextTier?.id)
        assertEquals(4800, dipped.pointsToNextTier)
        assertEquals(0f, dipped.progressFraction, 0.001f)

        // Gold halfway to Platinum (6000..12000 -> 9000 is 0.5)
        val midGold = LoyaltyRewardsHelper.computeProgress(points = 9000, explicitTierId = "gold")
        assertEquals("gold", midGold.currentTier.id)
        assertEquals("platinum", midGold.nextTier?.id)
        assertEquals(3000, midGold.pointsToNextTier)
        assertEquals(0.5f, midGold.progressFraction, 0.001f)

        // Platinum top tier
        val top = LoyaltyRewardsHelper.computeProgress(points = 18400, explicitTierId = "platinum")
        assertEquals("platinum", top.currentTier.id)
        assertNull(top.nextTier)
        assertEquals(0, top.pointsToNextTier)
        assertEquals(1f, top.progressFraction, 0.001f)
    }

    @Test
    fun evaluateReward_handlesAvailableNeedPointsAndTierLocked() {
        val chai = LoyaltyRewardsHelper.catalog.first { it.id == "rwd_chai" }       // 450 pts, standard
        val transfer = LoyaltyRewardsHelper.catalog.first { it.id == "rwd_transfer" } // 2000 pts, silver
        val night = LoyaltyRewardsHelper.catalog.first { it.id == "rwd_night" }      // 6500 pts, platinum

        val avail = LoyaltyRewardsHelper.evaluateReward(guestPoints = 1200, guestTierId = "standard", reward = chai)
        assertEquals(RewardEligibility.AVAILABLE, avail.eligibility)
        assertEquals(0, avail.pointsShort)

        val locked = LoyaltyRewardsHelper.evaluateReward(guestPoints = 2200, guestTierId = "standard", reward = transfer)
        assertEquals(RewardEligibility.TIER_LOCKED, locked.eligibility)
        assertEquals("Silver", locked.requiredTierLabel)

        val needPts = LoyaltyRewardsHelper.evaluateReward(guestPoints = 5000, guestTierId = "platinum", reward = night)
        assertEquals(RewardEligibility.NEED_POINTS, needPts.eligibility)
        assertEquals(1500, needPts.pointsShort)
    }

    @Test
    fun vouchersForGuest_scopesByGuestAndSortsActiveFirstNewestFirst() {
        val vouchers = listOf(
            LoyaltyVoucherEntity("v1", "g1", "Aarav", "r1", "Used Older", "Dining", "C1", 450, 750.0, "used", 1000L, "2027-03-01"),
            LoyaltyVoucherEntity("v2", "g1", "Aarav", "r2", "Active Older", "Dining", "C2", 800, 1200.0, "active", 2000L, "2027-03-10"),
            LoyaltyVoucherEntity("v3", "g2", "Meera", "r3", "Other Guest", "Wellness", "C3", 2600, 3200.0, "active", 5000L, "2027-03-15"),
            LoyaltyVoucherEntity("v4", "g1", "Aarav", "r4", "Active Newer", "Upgrade", "C4", 3500, 4500.0, "active", 4000L, "2027-03-20")
        )

        val g1List = LoyaltyRewardsHelper.vouchersForGuest(vouchers, "g1")
        assertEquals(listOf("v4", "v2", "v1"), g1List.map { it.id })
        assertEquals(2, LoyaltyRewardsHelper.activeVoucherCountForGuest(vouchers, "g1"))
    }

    @Test
    fun filterCatalog_returnsCategoryMatches() {
        val dining = LoyaltyRewardsHelper.filterCatalog(RewardCategory.DINING)
        assertTrue(dining.isNotEmpty())
        assertTrue(dining.all { it.category == RewardCategory.DINING })
        assertEquals(LoyaltyRewardsHelper.catalog.size, LoyaltyRewardsHelper.filterCatalog(null).size)
    }

    @Test
    fun buildShareableVoucherText_containsCodeGuestAndExpiry() {
        val voucher = LoyaltyVoucherEntity(
            id = "v1",
            guestId = "g1",
            guestName = "Aarav Mehta",
            rewardId = "rwd_dining_1k",
            title = "₹1,000 Heritage Dining Credit",
            category = "Dining",
            voucherCode = "HGH-RWD-8A4P2K",
            pointsSpent = 1200,
            monetaryValueInr = 1000.0,
            status = "active",
            expiresDate = "2027-03-24",
            notes = "Valid on food & beverages"
        )
        val text = LoyaltyRewardsHelper.buildShareableVoucherText(voucher, property)
        assertTrue(text.contains("Horizon Grand Heritage Hotel"))
        assertTrue(text.contains("HGH-RWD-8A4P2K"))
        assertTrue(text.contains("Aarav Mehta"))
        assertTrue(text.contains("2027-03-24"))
        assertTrue(text.contains("ACTIVE"))
        assertTrue(text.contains("1200 pts"))
    }
}
