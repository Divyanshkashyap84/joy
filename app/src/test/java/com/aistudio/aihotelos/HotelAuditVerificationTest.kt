package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.ChannelManagerEngine
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.InventoryProtectionConfig
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.util.addDaysIso
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.isValidIsoDate
import com.aistudio.aihotelos.util.loyaltyTierForPoints
import com.aistudio.aihotelos.util.nextLoyaltyThreshold
import com.aistudio.aihotelos.util.nightsBetween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audit verification unit tests validating financial rounding precision,
 * collision-free idempotency keys, honest zero sandbox RTT reporting,
 * date/loyalty helpers, inventory edge cases, and RBAC rank hierarchy.
 */
class HotelAuditVerificationTest {

    private fun roomsFixture(): List<RoomEntity> = listOf(
        RoomEntity("r1", "101", 1, "Heritage King", 2, 6500.0, "available", "clean", "qr1"),
        RoomEntity("r2", "102", 1, "Heritage King", 2, 6500.0, "occupied", "clean", "qr2", "Aarav"),
        RoomEntity("r3", "103", 1, "Heritage King", 2, 6500.0, "out_of_service", "dirty", "qr3"),
        RoomEntity("r4", "201", 2, "Royal Suite", 3, 9500.0, "maintenance", "dirty", "qr4"),
        RoomEntity("r5", "202", 2, "Royal Suite", 3, 9500.0, "available", "inspected", "qr5")
    )

    @Test
    fun `bigdecimal hospitality GST preserves exact paise invariants across slab boundaries`() {
        val slab0Boundary = calculateHospitalityGst(1000.0, 3)
        assertEquals(0, slab0Boundary.taxRatePercent)
        assertEquals(0.0, slab0Boundary.taxAmount, 0.0)
        assertEquals(3000.0, slab0Boundary.totalWithTax, 0.0)

        val slab12LowBoundary = calculateHospitalityGst(1000.01, 1)
        assertEquals(12, slab12LowBoundary.taxRatePercent)
        assertEquals(slab12LowBoundary.taxAmount, slab12LowBoundary.cgstAmount + slab12LowBoundary.sgstAmount, 0.0001)
        assertEquals(slab12LowBoundary.totalWithTax, slab12LowBoundary.baseAmount + slab12LowBoundary.taxAmount, 0.0001)

        val slab12HighBoundary = calculateHospitalityGst(7500.0, 2)
        assertEquals(12, slab12HighBoundary.taxRatePercent)
        assertEquals(1800.0, slab12HighBoundary.taxAmount, 0.0)
        assertEquals(900.0, slab12HighBoundary.cgstAmount, 0.0)
        assertEquals(900.0, slab12HighBoundary.sgstAmount, 0.0)
        assertEquals(16800.0, slab12HighBoundary.totalWithTax, 0.0)

        val slab18LowBoundary = calculateHospitalityGst(7500.01, 1)
        assertEquals(18, slab18LowBoundary.taxRatePercent)
        assertEquals(slab18LowBoundary.taxAmount, slab18LowBoundary.cgstAmount + slab18LowBoundary.sgstAmount, 0.0001)
        assertEquals(slab18LowBoundary.totalWithTax, slab18LowBoundary.baseAmount + slab18LowBoundary.taxAmount, 0.0001)

        val oddPaise = calculateHospitalityGst(1001.33, 3)
        assertEquals(12, oddPaise.taxRatePercent)
        assertEquals(3003.99, oddPaise.baseAmount, 0.0)
        assertEquals(360.48, oddPaise.taxAmount, 0.0)
        assertEquals(180.24, oddPaise.cgstAmount, 0.0)
        assertEquals(180.24, oddPaise.sgstAmount, 0.0)
        assertEquals(3364.47, oddPaise.totalWithTax, 0.0)
    }

    @Test
    fun `bigdecimal dining GST splits odd-paise tax accurately without losing a paisa`() {
        val amounts = listOf(0.0, 1.0, 99.99, 333.33, 1001.33, 2499.75, 12345.67)
        for (amt in amounts) {
            val g = calculateDiningGst(amt)
            assertEquals(5, g.taxRatePercent)
            val cgstPlusSgst = java.math.BigDecimal.valueOf(g.cgstAmount)
                .add(java.math.BigDecimal.valueOf(g.sgstAmount))
                .toDouble()
            val basePlusTax = java.math.BigDecimal.valueOf(g.baseAmount)
                .add(java.math.BigDecimal.valueOf(g.taxAmount))
                .toDouble()
            assertEquals("CGST+SGST mismatch for $amt", g.taxAmount, cgstPlusSgst, 0.0)
            assertEquals("Base+Tax mismatch for $amt", g.totalWithTax, basePlusTax, 0.0)
        }
    }

    @Test
    fun `negative monetary inputs clamp safely to zero`() {
        val roomGst = calculateHospitalityGst(-5000.0, 0)
        assertEquals(0.0, roomGst.baseAmount, 0.0)
        assertEquals(0.0, roomGst.totalWithTax, 0.0)
        assertEquals(1, roomGst.nights)

        val diningGst = calculateDiningGst(-250.0)
        assertEquals(0.0, diningGst.baseAmount, 0.0)
        assertEquals(0.0, diningGst.taxAmount, 0.0)
        assertEquals(0.0, diningGst.totalWithTax, 0.0)
    }

    @Test
    fun `sandbox sync and self-healing emit UUID idempotency keys with zero collisions`() {
        var state = ChannelManagerState.createInitialSandboxState(roomsFixture())
        val keys = mutableSetOf<String>()

        repeat(200) {
            state = ChannelManagerEngine.syncSingleChannel(state, "booking")
            val newestKey = state.syncQueue.first().idempotencyKey
            assertTrue("Expected unique UUID-based idempotency key, got duplicate $newestKey", keys.add(newestKey))
            assertTrue("Expected idem- prefix on $newestKey", newestKey.startsWith("idem-book-"))
        }
        assertEquals(200, keys.size)
    }

    @Test
    fun `sandbox sync healing pause resume and auth refresh report zero fake network latency`() {
        val initial = ChannelManagerState.createInitialSandboxState(roomsFixture())

        val (syncedAll, count) = ChannelManagerEngine.syncAllChannels(initial)
        assertTrue(count > 0)
        val agodaAfterAll = syncedAll.connectors.first { it.id == "agoda" }
        assertEquals(ConnectorHealth.SYNCHRONIZED, agodaAfterAll.health)
        assertEquals(0, agodaAfterAll.latencyMs)

        val (healed, _) = ChannelManagerEngine.runSelfHealingCycle(initial)
        val agodaHealed = healed.connectors.first { it.id == "agoda" }
        assertEquals(0, agodaHealed.latencyMs)

        val paused = ChannelManagerEngine.toggleChannelPause(initial, "booking")
        assertEquals(ConnectorHealth.PAUSED, paused.connectors.first { it.id == "booking" }.health)
        val resumed = ChannelManagerEngine.toggleChannelPause(paused, "booking")
        assertEquals(0, resumed.connectors.first { it.id == "booking" }.latencyMs)

        val authed = ChannelManagerEngine.refreshChannelAuth(initial, "tripadvisor")
        val trip = authed.connectors.first { it.id == "tripadvisor" }
        assertEquals(ConnectorHealth.SYNCHRONIZED, trip.health)
        assertEquals(0, trip.latencyMs)
    }

    @Test
    fun `bulk rate updates clamp floor and generate distinct idempotency keys`() {
        var state = ChannelManagerState.createInitialSandboxState(roomsFixture())
        val keys = mutableSetOf<String>()
        repeat(100) { idx ->
            state = ChannelManagerEngine.bulkUpdateRates(
                state = state,
                roomTypeFilter = "Heritage King",
                dayIndices = setOf(0),
                newFixedRate = if (idx == 0) 200.0 else 5000.0 + idx,
                rateDeltaPct = null,
                minStay = 1,
                stopSell = null,
                cta = null,
                ctd = null,
                mealPlan = null,
                actor = "GM",
                summary = "Audit batch #$idx"
            )
            if (idx == 0) {
                val floored = state.rateCells.first { it.roomType == "Heritage King" && it.dayOffset == 0 }.rateInr
                assertEquals(1000.0, floored, 0.0)
            }
            keys.add(state.syncQueue.first().idempotencyKey)
        }
        assertEquals(100, keys.size)
        // Undo history capped at 12
        assertEquals(12, state.rateHistory.size)
    }

    @Test
    fun `inventory protection never returns negative sellable count under large buffer`() {
        val ledger = ChannelManagerEngine.calculateSellableInventory(
            roomsFixture(),
            InventoryProtectionConfig(safetyBufferRooms = 50, emergencyStopSell = false)
        )
        assertEquals(5, ledger.totalPhysical)
        assertEquals(1, ledger.occupied)
        assertEquals(2, ledger.outOfService)
        assertEquals(0, ledger.sellableRooms)
    }

    @Test
    fun `channel commercials clamp within safe operational bounds`() {
        val initial = ChannelManagerState.createInitialSandboxState(roomsFixture())
        val updated = ChannelManagerEngine.updateChannelCommercials(
            initial, "booking", commissionPct = 99.0, markupPct = -50.0, promoDiscountPct = 80.0
        )
        val booking = updated.connectors.first { it.id == "booking" }
        assertEquals(35.0, booking.commissionPct, 0.0)
        assertEquals(-15.0, booking.markupPct, 0.0)
        assertEquals(40.0, booking.promoDiscountPct, 0.0)
    }

    @Test
    fun `ISO date validation and nights calculation handle valid and invalid inputs`() {
        assertTrue(isValidIsoDate("2026-12-23"))
        assertFalse(isValidIsoDate("23-12-2026"))
        assertFalse(isValidIsoDate("2026-02-30"))
        assertFalse(isValidIsoDate(""))

        assertEquals(3, nightsBetween("2026-12-20", "2026-12-23"))
        assertEquals(1, nightsBetween("2026-12-23", "2026-12-20"))
        assertEquals(1, nightsBetween("bad", "date"))
        assertEquals("2026-12-26", addDaysIso("2026-12-23", 3))
    }

    @Test
    fun `loyalty tiers and next thresholds follow exact point brackets`() {
        assertEquals("standard", loyaltyTierForPoints(0))
        assertEquals("standard", loyaltyTierForPoints(2499))
        assertEquals("silver", loyaltyTierForPoints(2500))
        assertEquals("gold", loyaltyTierForPoints(6000))
        assertEquals("platinum", loyaltyTierForPoints(12000))

        assertEquals("Silver" to 2500, nextLoyaltyThreshold(100))
        assertEquals("Gold" to 6000, nextLoyaltyThreshold(3000))
        assertEquals("Platinum" to 12000, nextLoyaltyThreshold(9000))
        assertNull(nextLoyaltyThreshold(12500))
    }

    @Test
    fun `staff role hierarchy enforces least-privilege rank order`() {
        assertTrue(StaffRole.HOTEL_OWNER.rank > StaffRole.GENERAL_MANAGER.rank)
        assertTrue(StaffRole.GENERAL_MANAGER.rank > StaffRole.RECEPTIONIST.rank)
        assertTrue(StaffRole.GENERAL_MANAGER.rank > StaffRole.ACCOUNTANT.rank)
        assertTrue(StaffRole.RECEPTIONIST.rank > StaffRole.HOUSEKEEPING.rank)
        assertTrue(StaffRole.RECEPTIONIST.rank > StaffRole.RESTAURANT_STAFF.rank)
        assertTrue(StaffRole.HOUSEKEEPING.rank > StaffRole.MAINTENANCE.rank)
    }

    @Test
    fun `rate calendar undo returns null safely when history is empty`() {
        val initial = ChannelManagerState.createInitialSandboxState(roomsFixture())
        val (_, label) = ChannelManagerEngine.undoLastRateChange(initial)
        assertNull(label)
    }

    @Test
    fun `dead letter event retry stays blocked until connector auth or mapping is resolved`() {
        val initial = ChannelManagerState.createInitialSandboxState(roomsFixture())
        val mmtDead = initial.syncQueue.firstOrNull { it.channelId == "mmt" && it.status == "Dead Letter" }
        assertTrue("Expected an initial MMT dead-letter event", mmtDead != null)
        val afterRetry = ChannelManagerEngine.retrySyncEvent(initial, mmtDead!!.id)
        val stillDead = afterRetry.syncQueue.first { it.id == mmtDead.id }
        assertEquals("Dead Letter", stillDead.status)
        assertEquals(mmtDead.attempts + 1, stillDead.attempts)
        assertTrue(stillDead.diagnosticNote.contains("mapping", ignoreCase = true))
    }
}
