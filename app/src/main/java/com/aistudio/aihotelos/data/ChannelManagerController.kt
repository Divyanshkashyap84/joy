package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.formatInr
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Pure state-transition engine for the local/sandbox OTA Channel Manager.
 * Enforces versioned updates, idempotency keys, undo history, and self-healing retry rules.
 */
object ChannelManagerEngine {

    private fun nextVersion(state: ChannelManagerState): Int =
        ((state.rateCells.maxOfOrNull { it.version } ?: 1) + 1).coerceAtLeast(
            (state.syncQueue.maxOfOrNull { it.version } ?: 1) + 1
        )

    private fun newEvent(
        channelId: String,
        channelName: String,
        eventType: String,
        summary: String,
        version: Int,
        status: String = "Acknowledged",
        errorCategory: String = "",
        diagnosticNote: String = ""
    ) = SyncQueueEvent(
        id = UUID.randomUUID().toString(),
        idempotencyKey = "idem-${channelId.take(4)}-${UUID.randomUUID().toString().replace("-", "").take(12)}",
        channelId = channelId,
        channelName = channelName,
        eventType = eventType,
        summary = summary,
        version = version,
        attempts = 1,
        status = status,
        errorCategory = errorCategory,
        diagnosticNote = diagnosticNote
    )

    fun syncAllChannels(state: ChannelManagerState): Pair<ChannelManagerState, Int> {
        val ver = nextVersion(state)
        val now = System.currentTimeMillis()
        val updatedEvents = mutableListOf<SyncQueueEvent>()
        var syncedCount = 0

        val connectors = state.connectors.map { c ->
            when (c.health) {
                ConnectorHealth.SYNCHRONIZED -> {
                    syncedCount++
                    updatedEvents.add(newEvent(c.id, c.name, "ARI_UPDATE", "Verified sandbox ARI snapshot (v$ver)", ver, "Acknowledged"))
                    c.copy(lastSyncEpochMs = now, queueDepth = 0)
                }
                ConnectorHealth.AUTO_RETRY, ConnectorHealth.RATE_LIMITED -> {
                    syncedCount++
                    updatedEvents.add(newEvent(c.id, c.name, "ARI_UPDATE", "Auto-recovered transient throttling & synced (v$ver)", ver, "Healed"))
                    c.copy(health = ConnectorHealth.SYNCHRONIZED, latencyMs = 0, queueDepth = 0, lastSyncEpochMs = now, diagnosticNote = "Recovered in sandbox queue (no live network RTT)")
                }
                else -> c
            }
        }
        return state.copy(
            connectors = connectors,
            syncQueue = (updatedEvents.take(8) + state.syncQueue).take(60)
        ) to syncedCount
    }

    fun syncSingleChannel(state: ChannelManagerState, channelId: String): ChannelManagerState {
        val ver = nextVersion(state)
        val now = System.currentTimeMillis()
        val target = state.connectors.firstOrNull { it.id == channelId } ?: return state
        val (newHealth, status, note) = when (target.health) {
            ConnectorHealth.AUTH_EXPIRED -> Triple(ConnectorHealth.AUTH_EXPIRED, "Dead Letter", "Renew credentials before retrying")
            ConnectorHealth.MAPPING_CONFLICT -> Triple(ConnectorHealth.MAPPING_CONFLICT, "Dead Letter", "Resolve room mapping conflict first")
            ConnectorHealth.PAUSED -> Triple(ConnectorHealth.PAUSED, "Queued", "Channel is paused")
            else -> Triple(ConnectorHealth.SYNCHRONIZED, "Acknowledged", "Sandbox ARI acknowledged (v$ver)")
        }
        val connectors = state.connectors.map {
            if (it.id == channelId) {
                it.copy(
                    health = newHealth,
                    queueDepth = if (newHealth == ConnectorHealth.SYNCHRONIZED) 0 else it.queueDepth,
                    latencyMs = if (newHealth == ConnectorHealth.SYNCHRONIZED) 0 else it.latencyMs,
                    lastSyncEpochMs = if (newHealth == ConnectorHealth.SYNCHRONIZED) now else it.lastSyncEpochMs,
                    diagnosticNote = note
                )
            } else it
        }
        val ev = newEvent(target.id, target.name, "ARI_UPDATE", "Manual sync ${target.name} (v$ver)", ver, status, if (status == "Dead Letter") target.health.label else "", note)
        return state.copy(connectors = connectors, syncQueue = (listOf(ev) + state.syncQueue).take(60))
    }

    fun runSelfHealingCycle(state: ChannelManagerState): Pair<ChannelManagerState, Pair<Int, Int>> {
        val ver = nextVersion(state)
        val now = System.currentTimeMillis()
        var healedCount = 0
        var escalatedCount = 0
        val newEvents = mutableListOf<SyncQueueEvent>()

        val healedQueue = state.syncQueue.map { ev ->
            when (ev.status) {
                "Retrying", "Queued" -> {
                    healedCount++
                    ev.copy(status = "Healed", attempts = ev.attempts + 1, diagnosticNote = "Auto-resolved by self-healing worker (v$ver)")
                }
                "Dead Letter" -> {
                    val connector = state.connectors.firstOrNull { it.id == ev.channelId }
                    if (connector?.health == ConnectorHealth.SYNCHRONIZED) {
                        healedCount++
                        ev.copy(status = "Healed", attempts = ev.attempts + 1, diagnosticNote = "Replayed after conflict clearance")
                    } else {
                        escalatedCount++
                        ev
                    }
                }
                else -> ev
            }
        }

        val healedConnectors = state.connectors.map { c ->
            when (c.health) {
                ConnectorHealth.AUTO_RETRY, ConnectorHealth.RATE_LIMITED -> {
                    newEvents.add(newEvent(c.id, c.name, "ARI_UPDATE", "Self-healed ${c.health.label} via backoff replay", ver, "Healed"))
                    c.copy(health = ConnectorHealth.SYNCHRONIZED, latencyMs = 0, queueDepth = 0, lastSyncEpochMs = now, diagnosticNote = "Auto-healed in sandbox queue (no live network RTT)")
                }
                ConnectorHealth.AUTH_EXPIRED, ConnectorHealth.MAPPING_CONFLICT -> c
                else -> c
            }
        }

        return state.copy(
            connectors = healedConnectors,
            syncQueue = (newEvents + healedQueue).take(60)
        ) to (healedCount to escalatedCount)
    }

    fun toggleChannelPause(state: ChannelManagerState, channelId: String): ChannelManagerState {
        val now = System.currentTimeMillis()
        val connectors = state.connectors.map { c ->
            if (c.id == channelId) {
                if (c.health == ConnectorHealth.PAUSED) {
                    c.copy(health = ConnectorHealth.SYNCHRONIZED, latencyMs = 0, lastSyncEpochMs = now, diagnosticNote = "Resumed sandbox channel distribution")
                } else {
                    c.copy(health = ConnectorHealth.PAUSED, latencyMs = 0, diagnosticNote = "Paused by hotel manager")
                }
            } else c
        }
        return state.copy(connectors = connectors)
    }

    fun refreshChannelAuth(state: ChannelManagerState, channelId: String): ChannelManagerState {
        val ver = nextVersion(state)
        val now = System.currentTimeMillis()
        val target = state.connectors.firstOrNull { it.id == channelId } ?: return state
        val connectors = state.connectors.map {
            if (it.id == channelId) {
                it.copy(health = ConnectorHealth.SYNCHRONIZED, latencyMs = 0, queueDepth = 0, lastSyncEpochMs = now, diagnosticNote = "Sandbox token renewed & verified")
            } else it
        }
        val ev = newEvent(target.id, target.name, "ARI_UPDATE", "Auth renewed & backlog replayed (v$ver)", ver, "Healed")
        return state.copy(connectors = connectors, syncQueue = (listOf(ev) + state.syncQueue).take(60))
    }

    fun updateChannelCommercials(
        state: ChannelManagerState,
        channelId: String,
        commissionPct: Double,
        markupPct: Double,
        promoDiscountPct: Double
    ): ChannelManagerState {
        val connectors = state.connectors.map {
            if (it.id == channelId) {
                it.copy(
                    commissionPct = commissionPct.coerceIn(0.0, 35.0),
                    markupPct = markupPct.coerceIn(-15.0, 40.0),
                    promoDiscountPct = promoDiscountPct.coerceIn(0.0, 40.0)
                )
            } else it
        }
        return state.copy(connectors = connectors)
    }

    fun updateProtection(state: ChannelManagerState, config: InventoryProtectionConfig): ChannelManagerState {
        val ver = nextVersion(state)
        val ev = if (config.emergencyStopSell != state.protection.emergencyStopSell) {
            newEvent(
                "all", "All Connected Channels",
                "STOP_SELL",
                if (config.emergencyStopSell) "EMERGENCY STOP-SELL broadcast (v$ver)" else "Stop-sell lifted across channels (v$ver)",
                ver, "Acknowledged"
            )
        } else null
        return state.copy(
            protection = config,
            syncQueue = if (ev != null) (listOf(ev) + state.syncQueue).take(60) else state.syncQueue
        )
    }

    fun bulkUpdateRates(
        state: ChannelManagerState,
        roomTypeFilter: String,
        dayIndices: Set<Int>,
        newFixedRate: Double?,
        rateDeltaPct: Double?,
        minStay: Int?,
        stopSell: Boolean?,
        cta: Boolean?,
        ctd: Boolean?,
        mealPlan: String?,
        actor: String,
        summary: String
    ): ChannelManagerState {
        val ver = nextVersion(state)
        val snapshot = RateHistoryEntry(
            id = UUID.randomUUID().toString(),
            summary = summary,
            actor = actor,
            timestampMs = System.currentTimeMillis(),
            previousCells = state.rateCells
        )
        val updatedCells = state.rateCells.map { cell ->
            val matchType = roomTypeFilter == "All" || cell.roomType.equals(roomTypeFilter, ignoreCase = true)
            val matchDay = dayIndices.contains(cell.dayOffset)
            if (matchType && matchDay) {
                val nextRate = when {
                    newFixedRate != null -> newFixedRate
                    rateDeltaPct != null -> (((cell.rateInr * (1.0 + rateDeltaPct / 100.0)) / 50.0).roundToInt() * 50.0)
                    else -> cell.rateInr
                }.coerceAtLeast(1000.0)
                cell.copy(
                    rateInr = nextRate,
                    minStay = minStay ?: cell.minStay,
                    stopSell = stopSell ?: cell.stopSell,
                    closedToArrival = cta ?: cell.closedToArrival,
                    closedToDeparture = ctd ?: cell.closedToDeparture,
                    mealPlan = mealPlan ?: cell.mealPlan,
                    version = ver
                )
            } else cell
        }
        val pushEvents = state.connectors
            .filter { it.health == ConnectorHealth.SYNCHRONIZED }
            .take(4)
            .map { c -> newEvent(c.id, c.name, if (stopSell == true) "STOP_SELL" else "RATE_PUSH", "$summary (v$ver)", ver, "Acknowledged") }
        return state.copy(
            rateCells = updatedCells,
            rateHistory = (state.rateHistory + snapshot).takeLast(12),
            syncQueue = (pushEvents + state.syncQueue).take(60)
        )
    }

    fun undoLastRateChange(state: ChannelManagerState): Pair<ChannelManagerState, String?> {
        val last = state.rateHistory.lastOrNull() ?: return state to null
        val ver = nextVersion(state)
        val ev = newEvent("all", "All Connected Channels", "RATE_PUSH", "Reverted rate version: ${last.summary} (v$ver)", ver, "Acknowledged")
        return state.copy(
            rateCells = last.previousCells,
            rateHistory = state.rateHistory.dropLast(1),
            syncQueue = (listOf(ev) + state.syncQueue).take(60)
        ) to last.summary
    }

    fun approveOrResolveMapping(state: ChannelManagerState, mappingId: String, newStatus: String): ChannelManagerState {
        val target = state.mappings.firstOrNull { it.id == mappingId } ?: return state
        val updatedMappings = state.mappings.map {
            if (it.id == mappingId) it.copy(status = newStatus, capacityMatch = true, aiNote = if (newStatus == "Approved") "Verified & approved by hotel staff" else it.aiNote)
            else it
        }
        // If conflict resolved for this channel, auto-restore connector if it was blocked on mapping conflict
        val hasRemainingConflict = updatedMappings.any { it.channelId == target.channelId && it.status == "Conflict" }
        val updatedConnectors = state.connectors.map { c ->
            if (c.id == target.channelId && c.health == ConnectorHealth.MAPPING_CONFLICT && !hasRemainingConflict) {
                c.copy(health = ConnectorHealth.SYNCHRONIZED, queueDepth = 0, lastSyncEpochMs = System.currentTimeMillis(), diagnosticNote = "Mapping conflict cleared & synced")
            } else c
        }
        return state.copy(mappings = updatedMappings, connectors = updatedConnectors)
    }

    fun addPromotion(state: ChannelManagerState, promo: PromotionRule): ChannelManagerState =
        state.copy(promotions = listOf(promo) + state.promotions)

    fun togglePromotion(state: ChannelManagerState, promoId: String): ChannelManagerState =
        state.copy(promotions = state.promotions.map { if (it.id == promoId) it.copy(active = !it.active) else it })

    fun detectStackingRiskChannels(state: ChannelManagerState): Map<String, Double> {
        return state.promotions
            .filter { it.active && it.stackable }
            .groupBy { it.channelName }
            .mapValues { (_, list) -> if (list.size >= 2) list.sumOf { it.discountPct } else 0.0 }
            .filterValues { it > 0.0 }
    }

    fun resolveParityAlert(state: ChannelManagerState, alertId: String): ChannelManagerState =
        state.copy(parityAlerts = state.parityAlerts.map { if (it.id == alertId) it.copy(status = "Resolved") else it })

    fun reconcileSettlement(state: ChannelManagerState, settlementId: String): ChannelManagerState =
        state.copy(settlements = state.settlements.map {
            if (it.id == settlementId) it.copy(settledNetInr = it.expectedNetInr, status = "Matched") else it
        })

    fun retrySyncEvent(state: ChannelManagerState, eventId: String): ChannelManagerState {
        val ver = nextVersion(state)
        val queue = state.syncQueue.map { ev ->
            if (ev.id == eventId) {
                val connector = state.connectors.firstOrNull { it.id == ev.channelId }
                when (connector?.health) {
                    ConnectorHealth.AUTH_EXPIRED -> ev.copy(attempts = ev.attempts + 1, diagnosticNote = "Still blocked: renew token in Control tab")
                    ConnectorHealth.MAPPING_CONFLICT -> ev.copy(attempts = ev.attempts + 1, diagnosticNote = "Still blocked: approve mapping in Sync tab")
                    else -> ev.copy(status = "Healed", attempts = ev.attempts + 1, version = ver, diagnosticNote = "Replayed cleanly (v$ver)")
                }
            } else ev
        }
        return state.copy(syncQueue = queue)
    }

    fun buildChannelProfitSummary(state: ChannelManagerState, sampleBar: Double): String {
        val ranked = state.connectors
            .filter { it.health != ConnectorHealth.PAUSED }
            .map { c ->
                val gross = sampleBar * (1.0 + c.markupPct / 100.0)
                val promo = gross * (c.promoDiscountPct / 100.0)
                val afterPromo = gross - promo
                val comm = afterPromo * (c.commissionPct / 100.0)
                val payFee = afterPromo * (c.paymentFeePct / 100.0)
                val net = afterPromo - comm - payFee
                c.name to net
            }
            .sortedByDescending { it.second }
        val top = ranked.take(4).joinToString("\n") { (name, net) -> "• $name: ${formatInr(net)} net/night" }
        return "Top Net-Profitable Channels (at ${formatInr(sampleBar)} base BAR):\n$top"
    }

    data class InventoryLedgerResult(
        val totalPhysical: Int,
        val occupied: Int,
        val outOfService: Int,
        val safetyBuffer: Int,
        val emergencyStopSell: Boolean,
        val sellableRooms: Int
    )

    data class EventIngestResult(
        val state: ChannelManagerState,
        val accepted: Boolean,
        val reason: String
    )

    fun calculateSellableInventory(
        rooms: List<RoomEntity>,
        protection: InventoryProtectionConfig
    ): InventoryLedgerResult {
        val total = rooms.size
        val occupied = rooms.count { it.status == "occupied" }
        val oos = rooms.count { it.status == "maintenance" || it.status == "out_of_service" }
        val buffer = protection.safetyBufferRooms.coerceAtLeast(0)
        val sellable = if (protection.emergencyStopSell) 0 else (total - occupied - oos - buffer).coerceAtLeast(0)
        return InventoryLedgerResult(
            totalPhysical = total,
            occupied = occupied,
            outOfService = oos,
            safetyBuffer = buffer,
            emergencyStopSell = protection.emergencyStopSell,
            sellableRooms = sellable
        )
    }

    /**
     * Strict idempotency + monotonic version guard:
     * - Duplicate idempotencyKey -> rejected cleanly (0 duplicate side effects)
     * - Stale version (< latest version for same channel) -> rejected cleanly
     */
    fun ingestIdempotentEvent(
        state: ChannelManagerState,
        event: SyncQueueEvent
    ): EventIngestResult {
        if (event.idempotencyKey.isBlank()) {
            return EventIngestResult(state, false, "Missing idempotency key")
        }
        if (state.syncQueue.any { it.idempotencyKey == event.idempotencyKey }) {
            return EventIngestResult(state, false, "Duplicate idempotencyKey '${event.idempotencyKey}' ignored")
        }
        val latestForChannel = state.syncQueue
            .filter { it.channelId == event.channelId && it.eventType == event.eventType && it.status != "Dead Letter" }
            .maxOfOrNull { it.version } ?: 0
        if (event.version < latestForChannel) {
            return EventIngestResult(
                state,
                false,
                "Stale version v${event.version} rejected (latest for ${event.channelName} is v$latestForChannel)"
            )
        }
        return EventIngestResult(
            state = state.copy(syncQueue = (listOf(event) + state.syncQueue).take(80)),
            accepted = true,
            reason = "Accepted v${event.version} (${event.idempotencyKey})"
        )
    }

    fun publishReservationInventoryEvent(
        state: ChannelManagerState,
        reference: String,
        actionLabel: String,
        rooms: List<RoomEntity>
    ): ChannelManagerState {
        val ver = nextVersion(state)
        val ledger = calculateSellableInventory(rooms, state.protection)
        val ev = SyncQueueEvent(
            id = UUID.randomUUID().toString(),
            idempotencyKey = "res-$reference-${actionLabel.lowercase().replace(' ', '-')}-v$ver",
            channelId = "all",
            channelName = "All Connected Channels",
            eventType = "ARI_UPDATE",
            summary = "$actionLabel ($reference) · Sellable ${ledger.sellableRooms}/${ledger.totalPhysical} rooms (v$ver)",
            version = ver,
            attempts = 1,
            status = "Acknowledged"
        )
        return ingestIdempotentEvent(state, ev).state
    }
}
