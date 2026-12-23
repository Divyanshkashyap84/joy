package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.ChannelManagerEngine
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.InventoryProtectionConfig
import com.aistudio.aihotelos.data.PromotionRule
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.SyncQueueEvent
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.calculateHospitalityGst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelManagerEngineTest {

    private fun sampleRooms(): List<RoomEntity> = listOf(
        RoomEntity("r1", "101", 1, "Heritage King", 2, 6500.0, "occupied", "clean", "qr1", "Aarav"),
        RoomEntity("r2", "102", 1, "Heritage King", 2, 6500.0, "available", "clean", "qr2"),
        RoomEntity("r3", "103", 1, "Heritage King", 2, 6500.0, "maintenance", "dirty", "qr3"),
        RoomEntity("r4", "201", 2, "Deluxe Suite", 3, 9500.0, "available", "inspected", "qr4"),
        RoomEntity("r5", "202", 2, "Deluxe Suite", 3, 9500.0, "occupied", "clean", "qr5", "Meera")
    )

    @Test
    fun `overbooking protection calculates sellable rooms and enforces emergency stop sell`() {
        val rooms = sampleRooms()
        val normal = ChannelManagerEngine.calculateSellableInventory(
            rooms,
            InventoryProtectionConfig(safetyBufferRooms = 1, emergencyStopSell = false)
        )
        assertEquals(5, normal.totalPhysical)
        assertEquals(2, normal.occupied)
        assertEquals(1, normal.outOfService)
        assertEquals(1, normal.safetyBuffer)
        assertEquals(1, normal.sellableRooms)

        val stopped = ChannelManagerEngine.calculateSellableInventory(
            rooms,
            InventoryProtectionConfig(safetyBufferRooms = 0, emergencyStopSell = true)
        )
        assertEquals(0, stopped.sellableRooms)
        assertTrue(stopped.emergencyStopSell)
    }

    @Test
    fun `idempotency guard prevents duplicate replay events`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val event = SyncQueueEvent(
            id = "e1",
            idempotencyKey = "idem-unique-1001",
            channelId = "booking",
            channelName = "Booking.com",
            eventType = "ARI_UPDATE",
            summary = "Deduct 1 room",
            version = 99,
            attempts = 1,
            status = "Acknowledged"
        )
        val first = ChannelManagerEngine.ingestIdempotentEvent(initial, event)
        assertTrue(first.accepted)

        val replay = ChannelManagerEngine.ingestIdempotentEvent(first.state, event.copy(id = "e2"))
        assertFalse(replay.accepted)
        assertEquals(first.state.syncQueue.size, replay.state.syncQueue.size)
    }

    @Test
    fun `monotonic version guard rejects stale out of order update`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val newer = SyncQueueEvent(
            id = "e-new",
            idempotencyKey = "idem-ver-50",
            channelId = "expedia",
            channelName = "Expedia",
            eventType = "ARI_UPDATE",
            summary = "Version 50",
            version = 50,
            attempts = 1,
            status = "Acknowledged"
        )
        val afterNew = ChannelManagerEngine.ingestIdempotentEvent(initial, newer)
        assertTrue(afterNew.accepted)

        val stale = newer.copy(id = "e-stale", idempotencyKey = "idem-ver-42", version = 42, summary = "Stale v42")
        val afterStale = ChannelManagerEngine.ingestIdempotentEvent(afterNew.state, stale)
        assertFalse(afterStale.accepted)
        assertTrue(afterStale.reason.contains("Stale version"))
    }

    @Test
    fun `self healing recovers transient failures and escalates auth and mapping conflicts`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val (healed, counts) = ChannelManagerEngine.runSelfHealingCycle(initial)
        val (healedCount, escalatedCount) = counts
        assertTrue("Expected at least one healed transient event", healedCount >= 1)
        assertTrue("Expected auth/mapping failures to remain escalated", escalatedCount >= 1)

        val agoda = healed.connectors.first { it.id == "agoda" }
        assertEquals(ConnectorHealth.SYNCHRONIZED, agoda.health)

        val tripadvisor = healed.connectors.first { it.id == "tripadvisor" }
        assertEquals(ConnectorHealth.AUTH_EXPIRED, tripadvisor.health)

        val mmt = healed.connectors.first { it.id == "mmt" }
        assertEquals(ConnectorHealth.MAPPING_CONFLICT, mmt.health)
    }

    @Test
    fun `resolving mapping conflict restores blocked connector`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val mmtConflict = initial.mappings.first { it.channelId == "mmt" && it.status == "Conflict" }
        val resolved = ChannelManagerEngine.approveOrResolveMapping(initial, mmtConflict.id, "Approved")
        val mmt = resolved.connectors.first { it.id == "mmt" }
        assertEquals(ConnectorHealth.SYNCHRONIZED, mmt.health)
    }

    @Test
    fun `rate calendar bulk update records history and undo restores exact prior rate`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val beforeRate = initial.rateCells.first { it.roomType == "Heritage King" && it.dayOffset == 4 }.rateInr

        val updated = ChannelManagerEngine.bulkUpdateRates(
            state = initial,
            roomTypeFilter = "Heritage King",
            dayIndices = setOf(4, 5),
            newFixedRate = null,
            rateDeltaPct = 20.0,
            minStay = 2,
            stopSell = null,
            cta = null,
            ctd = null,
            mealPlan = null,
            actor = "GM",
            summary = "Test +20%"
        )
        val afterRate = updated.rateCells.first { it.roomType == "Heritage King" && it.dayOffset == 4 }.rateInr
        assertTrue(afterRate > beforeRate)
        assertEquals(1, updated.rateHistory.size)

        val (reverted, label) = ChannelManagerEngine.undoLastRateChange(updated)
        assertNotNull(label)
        val revertedRate = reverted.rateCells.first { it.roomType == "Heritage King" && it.dayOffset == 4 }.rateInr
        assertEquals(beforeRate, revertedRate, 0.01)
    }

    @Test
    fun `discount stacking detector flags multiple stackable active offers on same channel`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val risks = ChannelManagerEngine.detectStackingRiskChannels(initial)
        assertTrue(risks.containsKey("Booking.com"))
        assertEquals(18.0, risks["Booking.com"] ?: 0.0, 0.01)

        val nonStackState = ChannelManagerEngine.addPromotion(
            initial.copy(promotions = emptyList()),
            PromotionRule("x1", "Exclusive Deal", "booking", "Booking.com", 10.0, 2, stackable = false, active = true)
        )
        assertTrue(ChannelManagerEngine.detectStackingRiskChannels(nonStackState).isEmpty())
    }

    @Test
    fun `indian hospitality GST slabs and CGST SGST split are exact`() {
        val low = calculateHospitalityGst(900.0, 2)
        assertEquals(0, low.taxRatePercent)
        assertEquals(1800.0, low.totalWithTax, 0.01)

        val mid = calculateHospitalityGst(6500.0, 1)
        assertEquals(12, mid.taxRatePercent)
        assertEquals(390.0, mid.cgstAmount, 0.01)
        assertEquals(390.0, mid.sgstAmount, 0.01)
        assertEquals(7280.0, mid.totalWithTax, 0.01)

        val luxury = calculateHospitalityGst(9500.0, 2)
        assertEquals(18, luxury.taxRatePercent)
        assertEquals(22420.0, luxury.totalWithTax, 0.01)

        val dining = calculateDiningGst(1000.0)
        assertEquals(5, dining.taxRatePercent)
        assertEquals(1050.0, dining.totalWithTax, 0.01)
    }

    @Test
    fun `reservation lifecycle publishes versioned ARI event to outbox`() {
        val initial = ChannelManagerState.createInitialSandboxState(sampleRooms())
        val updated = ChannelManagerEngine.publishReservationInventoryEvent(initial, "HGH-9910", "New Booking", sampleRooms())
        assertEquals(initial.syncQueue.size + 1, updated.syncQueue.size)
        assertTrue(updated.syncQueue.first().summary.contains("HGH-9910"))
    }

    @Test
    fun `high throughput replay test processes 500 events with zero duplicates`() {
        var state = ChannelManagerState.createInitialSandboxState(sampleRooms())
        var accepted = 0
        var rejected = 0
        val startMs = System.nanoTime()
        for (i in 1..250) {
            val ev = SyncQueueEvent(
                id = "t-$i",
                idempotencyKey = "load-idem-$i",
                channelId = "booking",
                channelName = "Booking.com",
                eventType = "ARI_UPDATE",
                summary = "Event $i",
                version = 100 + i,
                attempts = 1,
                status = "Acknowledged"
            )
            val r1 = ChannelManagerEngine.ingestIdempotentEvent(state, ev)
            state = r1.state
            if (r1.accepted) accepted++ else rejected++

            // Replay exact duplicate
            val r2 = ChannelManagerEngine.ingestIdempotentEvent(state, ev.copy(id = "dup-$i"))
            state = r2.state
            if (r2.accepted) accepted++ else rejected++
        }
        val elapsedMs = (System.nanoTime() - startMs) / 1_000_000.0
        assertEquals(250, accepted)
        assertEquals(250, rejected)
        assertTrue("Expected 500 idempotency checks under 500ms, took ${elapsedMs}ms", elapsedMs < 500.0)
    }
}
