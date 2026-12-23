package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.shortDate
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

enum class ConnectorHealth(val label: String) {
    SYNCHRONIZED("Synchronized"),
    AUTO_RETRY("Auto Retry"),
    MAPPING_CONFLICT("Mapping Conflict"),
    AUTH_EXPIRED("Auth Expired"),
    RATE_LIMITED("Rate Limited"),
    PAUSED("Paused")
}

data class OtaChannelConnector(
    val id: String,
    val name: String,
    val category: String,          // OTA | Metasearch | Wholesaler | GDS | Vacation Rental
    val health: ConnectorHealth,
    val latencyMs: Int,
    val commissionPct: Double,
    val markupPct: Double,
    val promoDiscountPct: Double,
    val paymentFeePct: Double,
    val cancellationRatePct: Double,
    val paymentDelayDays: Int,
    val queueDepth: Int,
    val lastSyncEpochMs: Long,
    val capabilities: String,
    val diagnosticNote: String = "",
    val isSandboxAdapter: Boolean = true
)

data class RoomMappingEntry(
    val id: String,
    val channelId: String,
    val channelName: String,
    val internalRoomType: String,
    val externalRoomName: String,
    val ratePlan: String,
    val confidencePct: Int,
    val capacityMatch: Boolean,
    val status: String,            // Pending | Approved | Conflict
    val aiNote: String = ""
)

data class RateDayCell(
    val dayOffset: Int,
    val isoDate: String,
    val label: String,
    val roomType: String,
    val rateInr: Double,
    val minStay: Int = 1,
    val stopSell: Boolean = false,
    val closedToArrival: Boolean = false,
    val closedToDeparture: Boolean = false,
    val mealPlan: String = "EP (Room Only)",
    val version: Int = 1
)

data class RateHistoryEntry(
    val id: String,
    val summary: String,
    val actor: String,
    val timestampMs: Long,
    val previousCells: List<RateDayCell>
)

data class SyncQueueEvent(
    val id: String,
    val idempotencyKey: String,
    val channelId: String,
    val channelName: String,
    val eventType: String,         // ARI_UPDATE | RATE_PUSH | STOP_SELL | RESERVATION_ACK | MAPPING_CHECK
    val summary: String,
    val version: Int,
    val attempts: Int,
    val status: String,            // Queued | Retrying | Acknowledged | Healed | Dead Letter
    val errorCategory: String = "",
    val diagnosticNote: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class InventoryProtectionConfig(
    val safetyBufferRooms: Int = 1,
    val sharedPoolEnabled: Boolean = true,
    val emergencyStopSell: Boolean = false,
    val reservationHoldMinutes: Int = 15,
    val staleInventoryAlertMinutes: Int = 10
)

data class PromotionRule(
    val id: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val discountPct: Double,
    val minNights: Int,
    val stackable: Boolean,
    val active: Boolean = true
)

data class RateParityAlert(
    val id: String,
    val roomType: String,
    val directRateInr: Double,
    val channelName: String,
    val channelRateInr: Double,
    val gapPct: Int,
    val status: String = "Open"    // Open | Resolved | Ignored
)

data class SettlementEntry(
    val id: String,
    val channelName: String,
    val bookingRef: String,
    val grossInr: Double,
    val commissionInr: Double,
    val taxInr: Double,
    val expectedNetInr: Double,
    val settledNetInr: Double,
    val status: String             // Matched | Discrepancy | Pending Payout
)

data class OpsCommandPreview(
    val originalCommand: String,
    val detectedLanguage: String,
    val actionType: String,        // RATE_ADJUST | STOP_SELL | OPEN_SELL | UNDO_RATE | DIAGNOSE_CHANNEL | PROFIT_REPORT | ARRIVALS_REPORT | RECONCILE | INFO
    val title: String,
    val summary: String,
    val roomType: String = "All",
    val dayOffset: Int = 0,
    val daysCount: Int = 1,
    val rateDeltaPct: Double = 0.0,
    val targetChannelName: String = "",
    val requiresConfirmation: Boolean = true
)

data class ChannelManagerState(
    val connectors: List<OtaChannelConnector>,
    val mappings: List<RoomMappingEntry>,
    val rateCells: List<RateDayCell>,
    val rateHistory: List<RateHistoryEntry>,
    val syncQueue: List<SyncQueueEvent>,
    val protection: InventoryProtectionConfig,
    val promotions: List<PromotionRule>,
    val parityAlerts: List<RateParityAlert>,
    val settlements: List<SettlementEntry>
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("connectors", JSONArray().apply {
            connectors.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("category", c.category)
                    put("health", c.health.name)
                    put("latencyMs", c.latencyMs)
                    put("commissionPct", c.commissionPct)
                    put("markupPct", c.markupPct)
                    put("promoDiscountPct", c.promoDiscountPct)
                    put("paymentFeePct", c.paymentFeePct)
                    put("cancellationRatePct", c.cancellationRatePct)
                    put("paymentDelayDays", c.paymentDelayDays)
                    put("queueDepth", c.queueDepth)
                    put("lastSyncEpochMs", c.lastSyncEpochMs)
                    put("capabilities", c.capabilities)
                    put("diagnosticNote", c.diagnosticNote)
                    put("isSandboxAdapter", c.isSandboxAdapter)
                })
            }
        })
        root.put("mappings", JSONArray().apply {
            mappings.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("channelId", m.channelId)
                    put("channelName", m.channelName)
                    put("internalRoomType", m.internalRoomType)
                    put("externalRoomName", m.externalRoomName)
                    put("ratePlan", m.ratePlan)
                    put("confidencePct", m.confidencePct)
                    put("capacityMatch", m.capacityMatch)
                    put("status", m.status)
                    put("aiNote", m.aiNote)
                })
            }
        })
        root.put("rateCells", JSONArray().apply {
            rateCells.forEach { r -> put(rateCellToJson(r)) }
        })
        root.put("rateHistory", JSONArray().apply {
            rateHistory.takeLast(10).forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("summary", h.summary)
                    put("actor", h.actor)
                    put("timestampMs", h.timestampMs)
                    put("previousCells", JSONArray().apply {
                        h.previousCells.forEach { put(rateCellToJson(it)) }
                    })
                })
            }
        })
        root.put("syncQueue", JSONArray().apply {
            syncQueue.take(60).forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("idempotencyKey", e.idempotencyKey)
                    put("channelId", e.channelId)
                    put("channelName", e.channelName)
                    put("eventType", e.eventType)
                    put("summary", e.summary)
                    put("version", e.version)
                    put("attempts", e.attempts)
                    put("status", e.status)
                    put("errorCategory", e.errorCategory)
                    put("diagnosticNote", e.diagnosticNote)
                    put("createdAtMs", e.createdAtMs)
                })
            }
        })
        root.put("protection", JSONObject().apply {
            put("safetyBufferRooms", protection.safetyBufferRooms)
            put("sharedPoolEnabled", protection.sharedPoolEnabled)
            put("emergencyStopSell", protection.emergencyStopSell)
            put("reservationHoldMinutes", protection.reservationHoldMinutes)
            put("staleInventoryAlertMinutes", protection.staleInventoryAlertMinutes)
        })
        root.put("promotions", JSONArray().apply {
            promotions.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("channelId", p.channelId)
                    put("channelName", p.channelName)
                    put("discountPct", p.discountPct)
                    put("minNights", p.minNights)
                    put("stackable", p.stackable)
                    put("active", p.active)
                })
            }
        })
        root.put("parityAlerts", JSONArray().apply {
            parityAlerts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("roomType", a.roomType)
                    put("directRateInr", a.directRateInr)
                    put("channelName", a.channelName)
                    put("channelRateInr", a.channelRateInr)
                    put("gapPct", a.gapPct)
                    put("status", a.status)
                })
            }
        })
        root.put("settlements", JSONArray().apply {
            settlements.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("channelName", s.channelName)
                    put("bookingRef", s.bookingRef)
                    put("grossInr", s.grossInr)
                    put("commissionInr", s.commissionInr)
                    put("taxInr", s.taxInr)
                    put("expectedNetInr", s.expectedNetInr)
                    put("settledNetInr", s.settledNetInr)
                    put("status", s.status)
                })
            }
        })
        return root.toString()
    }

    companion object {
        private fun rateCellToJson(r: RateDayCell) = JSONObject().apply {
            put("dayOffset", r.dayOffset)
            put("isoDate", r.isoDate)
            put("label", r.label)
            put("roomType", r.roomType)
            put("rateInr", r.rateInr)
            put("minStay", r.minStay)
            put("stopSell", r.stopSell)
            put("closedToArrival", r.closedToArrival)
            put("closedToDeparture", r.closedToDeparture)
            put("mealPlan", r.mealPlan)
            put("version", r.version)
        }

        private fun rateCellFromJson(o: JSONObject) = RateDayCell(
            dayOffset = o.optInt("dayOffset", 0),
            isoDate = o.optString("isoDate", dayOffsetIso(o.optInt("dayOffset", 0).toLong())),
            label = o.optString("label", shortDate(dayOffsetIso(o.optInt("dayOffset", 0).toLong()))),
            roomType = o.optString("roomType", "Heritage King"),
            rateInr = o.optDouble("rateInr", 6500.0).coerceAtLeast(500.0),
            minStay = o.optInt("minStay", 1).coerceIn(1, 7),
            stopSell = o.optBoolean("stopSell", false),
            closedToArrival = o.optBoolean("closedToArrival", false),
            closedToDeparture = o.optBoolean("closedToDeparture", false),
            mealPlan = o.optString("mealPlan", "EP (Room Only)"),
            version = o.optInt("version", 1).coerceAtLeast(1)
        )

        fun fromJsonString(raw: String): ChannelManagerState? {
            return try {
                val root = JSONObject(raw)
                val connArr = root.optJSONArray("connectors") ?: JSONArray()
                val connectors = buildList {
                    for (i in 0 until connArr.length()) {
                        val o = connArr.getJSONObject(i)
                        val health = ConnectorHealth.entries.firstOrNull { it.name == o.optString("health") }
                            ?: ConnectorHealth.SYNCHRONIZED
                        add(
                            OtaChannelConnector(
                                id = o.optString("id"),
                                name = o.optString("name"),
                                category = o.optString("category", "OTA"),
                                health = health,
                                latencyMs = o.optInt("latencyMs", 0),
                                commissionPct = o.optDouble("commissionPct", 15.0),
                                markupPct = o.optDouble("markupPct", 0.0),
                                promoDiscountPct = o.optDouble("promoDiscountPct", 0.0),
                                paymentFeePct = o.optDouble("paymentFeePct", 2.0),
                                cancellationRatePct = o.optDouble("cancellationRatePct", 8.0),
                                paymentDelayDays = o.optInt("paymentDelayDays", 7),
                                queueDepth = o.optInt("queueDepth", 0),
                                lastSyncEpochMs = o.optLong("lastSyncEpochMs", System.currentTimeMillis()),
                                capabilities = o.optString("capabilities", "ARI • Reservations • Restrictions"),
                                diagnosticNote = o.optString("diagnosticNote", ""),
                                isSandboxAdapter = o.optBoolean("isSandboxAdapter", true)
                            )
                        )
                    }
                }
                if (connectors.isEmpty()) return null

                val mapArr = root.optJSONArray("mappings") ?: JSONArray()
                val mappings = buildList {
                    for (i in 0 until mapArr.length()) {
                        val o = mapArr.getJSONObject(i)
                        add(
                            RoomMappingEntry(
                                id = o.optString("id"),
                                channelId = o.optString("channelId"),
                                channelName = o.optString("channelName"),
                                internalRoomType = o.optString("internalRoomType"),
                                externalRoomName = o.optString("externalRoomName"),
                                ratePlan = o.optString("ratePlan", "BAR"),
                                confidencePct = o.optInt("confidencePct", 90),
                                capacityMatch = o.optBoolean("capacityMatch", true),
                                status = o.optString("status", "Pending"),
                                aiNote = o.optString("aiNote", "")
                            )
                        )
                    }
                }

                val cellArr = root.optJSONArray("rateCells") ?: JSONArray()
                val rateCells = buildList {
                    for (i in 0 until cellArr.length()) add(rateCellFromJson(cellArr.getJSONObject(i)))
                }

                val histArr = root.optJSONArray("rateHistory") ?: JSONArray()
                val rateHistory = buildList {
                    for (i in 0 until histArr.length()) {
                        val o = histArr.getJSONObject(i)
                        val prevArr = o.optJSONArray("previousCells") ?: JSONArray()
                        val prev = buildList {
                            for (j in 0 until prevArr.length()) add(rateCellFromJson(prevArr.getJSONObject(j)))
                        }
                        add(
                            RateHistoryEntry(
                                id = o.optString("id", UUID.randomUUID().toString()),
                                summary = o.optString("summary", "Rate update"),
                                actor = o.optString("actor", "GM"),
                                timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                                previousCells = prev
                            )
                        )
                    }
                }

                val queueArr = root.optJSONArray("syncQueue") ?: JSONArray()
                val syncQueue = buildList {
                    for (i in 0 until queueArr.length()) {
                        val o = queueArr.getJSONObject(i)
                        add(
                            SyncQueueEvent(
                                id = o.optString("id"),
                                idempotencyKey = o.optString("idempotencyKey"),
                                channelId = o.optString("channelId"),
                                channelName = o.optString("channelName"),
                                eventType = o.optString("eventType", "ARI_UPDATE"),
                                summary = o.optString("summary"),
                                version = o.optInt("version", 1),
                                attempts = o.optInt("attempts", 1),
                                status = o.optString("status", "Acknowledged"),
                                errorCategory = o.optString("errorCategory", ""),
                                diagnosticNote = o.optString("diagnosticNote", ""),
                                createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val pObj = root.optJSONObject("protection") ?: JSONObject()
                val protection = InventoryProtectionConfig(
                    safetyBufferRooms = pObj.optInt("safetyBufferRooms", 1).coerceIn(0, 6),
                    sharedPoolEnabled = pObj.optBoolean("sharedPoolEnabled", true),
                    emergencyStopSell = pObj.optBoolean("emergencyStopSell", false),
                    reservationHoldMinutes = pObj.optInt("reservationHoldMinutes", 15),
                    staleInventoryAlertMinutes = pObj.optInt("staleInventoryAlertMinutes", 10)
                )

                val promoArr = root.optJSONArray("promotions") ?: JSONArray()
                val promos = buildList {
                    for (i in 0 until promoArr.length()) {
                        val o = promoArr.getJSONObject(i)
                        add(
                            PromotionRule(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                channelId = o.optString("channelId"),
                                channelName = o.optString("channelName"),
                                discountPct = o.optDouble("discountPct", 10.0),
                                minNights = o.optInt("minNights", 1),
                                stackable = o.optBoolean("stackable", false),
                                active = o.optBoolean("active", true)
                            )
                        )
                    }
                }

                val parityArr = root.optJSONArray("parityAlerts") ?: JSONArray()
                val parityAlerts = buildList {
                    for (i in 0 until parityArr.length()) {
                        val o = parityArr.getJSONObject(i)
                        add(
                            RateParityAlert(
                                id = o.optString("id"),
                                roomType = o.optString("roomType"),
                                directRateInr = o.optDouble("directRateInr", 0.0),
                                channelName = o.optString("channelName"),
                                channelRateInr = o.optDouble("channelRateInr", 0.0),
                                gapPct = o.optInt("gapPct", 0),
                                status = o.optString("status", "Open")
                            )
                        )
                    }
                }

                val setArr = root.optJSONArray("settlements") ?: JSONArray()
                val settlements = buildList {
                    for (i in 0 until setArr.length()) {
                        val o = setArr.getJSONObject(i)
                        add(
                            SettlementEntry(
                                id = o.optString("id"),
                                channelName = o.optString("channelName"),
                                bookingRef = o.optString("bookingRef"),
                                grossInr = o.optDouble("grossInr", 0.0),
                                commissionInr = o.optDouble("commissionInr", 0.0),
                                taxInr = o.optDouble("taxInr", 0.0),
                                expectedNetInr = o.optDouble("expectedNetInr", 0.0),
                                settledNetInr = o.optDouble("settledNetInr", 0.0),
                                status = o.optString("status", "Matched")
                            )
                        )
                    }
                }

                ChannelManagerState(
                    connectors = connectors,
                    mappings = mappings,
                    rateCells = rateCells,
                    rateHistory = rateHistory,
                    syncQueue = syncQueue,
                    protection = protection,
                    promotions = promos,
                    parityAlerts = parityAlerts,
                    settlements = settlements
                )
            } catch (_: Exception) {
                null
            }
        }

        fun createInitialSandboxState(rooms: List<RoomEntity>): ChannelManagerState {
            val now = System.currentTimeMillis()
            val connectors = listOf(
                OtaChannelConnector("booking", "Booking.com", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 15.0, 4.0, 5.0, 2.0, 14.0, 15, 0, now - 45_000, "ARI • Reservations • Promos • Content"),
                OtaChannelConnector("expedia", "Expedia", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 18.0, 6.0, 0.0, 2.2, 11.0, 10, 0, now - 60_000, "ARI • Reservations • Occupancy Pricing"),
                OtaChannelConnector("agoda", "Agoda", "OTA", ConnectorHealth.AUTO_RETRY, 0, 17.5, 5.0, 8.0, 2.0, 16.0, 21, 3, now - 280_000, "ARI • Reservations • Promotions", "Transient HTTP 429 rate limit — backoff retry scheduled (sandbox)"),
                OtaChannelConnector("airbnb", "Airbnb", "Vacation Rental", ConnectorHealth.SYNCHRONIZED, 0, 14.0, 2.0, 0.0, 2.5, 7.0, 3, 0, now - 35_000, "ARI • Reservations • Messaging • Content"),
                OtaChannelConnector("mmt", "MakeMyTrip", "OTA", ConnectorHealth.MAPPING_CONFLICT, 0, 18.0, 5.0, 10.0, 1.8, 12.0, 7, 2, now - 540_000, "ARI • Reservations • GST • Offers", "External room 'Heritage Double' lacks meal-plan mapping"),
                OtaChannelConnector("goibibo", "Goibibo", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 18.0, 5.0, 8.0, 1.8, 13.0, 7, 0, now - 70_000, "ARI • Reservations • Indian GST"),
                OtaChannelConnector("tripcom", "Trip.com", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 16.0, 4.0, 0.0, 2.1, 9.0, 14, 0, now - 95_000, "ARI • Reservations • Multi-Currency"),
                OtaChannelConnector("traveloka", "Traveloka", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 16.5, 3.0, 0.0, 2.0, 10.0, 14, 0, now - 110_000, "ARI • Reservations • Restrictions"),
                OtaChannelConnector("cleartrip", "Cleartrip", "OTA", ConnectorHealth.RATE_LIMITED, 0, 17.0, 4.0, 5.0, 1.9, 11.0, 10, 1, now - 310_000, "ARI • Reservations • Promos", "Burst throttling detected during peak batch push (sandbox)"),
                OtaChannelConnector("easemytrip", "EaseMyTrip", "OTA", ConnectorHealth.SYNCHRONIZED, 0, 15.0, 2.0, 0.0, 1.8, 9.0, 7, 0, now - 85_000, "ARI • Reservations • GST"),
                OtaChannelConnector("hotelbeds", "Hotelbeds", "Wholesaler", ConnectorHealth.SYNCHRONIZED, 0, 20.0, 8.0, 0.0, 1.5, 18.0, 30, 0, now - 130_000, "Net Rates • Allocations • Contracts"),
                OtaChannelConnector("webbeds", "WebBeds", "Wholesaler", ConnectorHealth.PAUSED, 0, 19.0, 7.0, 0.0, 1.5, 15.0, 30, 0, now - 3_600_000, "Net Rates • Stop-Sell • Allocations", "Paused pending seasonal contract review"),
                OtaChannelConnector("vrbo", "Vrbo", "Vacation Rental", ConnectorHealth.SYNCHRONIZED, 0, 15.0, 3.0, 0.0, 2.5, 6.0, 5, 0, now - 105_000, "ARI • Reservations • Content"),
                OtaChannelConnector("google_hotels", "Google Hotels", "Metasearch", ConnectorHealth.SYNCHRONIZED, 0, 10.0, 0.0, 0.0, 2.0, 5.0, 2, 0, now - 25_000, "Live Rates • Direct Free Booking Links"),
                OtaChannelConnector("tripadvisor", "Tripadvisor", "Metasearch", ConnectorHealth.AUTH_EXPIRED, 0, 12.0, 0.0, 0.0, 2.0, 6.0, 7, 1, now - 7_200_000, "Metasearch • Rate Feed • Reviews", "API token expired — renew sandbox credentials"),
                OtaChannelConnector("sabre", "Sabre", "GDS", ConnectorHealth.SYNCHRONIZED, 0, 14.0, 5.0, 0.0, 2.0, 4.0, 21, 0, now - 160_000, "Corporate Rates • BAR • GDS Feed"),
                OtaChannelConnector("amadeus", "Amadeus", "GDS", ConnectorHealth.SYNCHRONIZED, 0, 14.5, 5.0, 0.0, 2.0, 4.0, 21, 0, now - 150_000, "Corporate Rates • Negotiated • GDS"),
                OtaChannelConnector("travelport", "Travelport", "GDS", ConnectorHealth.SYNCHRONIZED, 0, 14.0, 5.0, 0.0, 2.0, 5.0, 21, 0, now - 175_000, "Global Agency • Corporate BAR")
            )

            val groupedRates = if (rooms.isNotEmpty()) {
                rooms.groupBy { it.roomType }.mapValues { (_, list) -> list.map { it.nightlyRate }.average() }
            } else {
                linkedMapOf("Heritage King" to 6500.0, "Deluxe Suite" to 9200.0, "Royal Courtyard" to 12500.0)
            }

            val rateCells = mutableListOf<RateDayCell>()
            groupedRates.forEach { (type, base) ->
                for (day in 0..6) {
                    val iso = dayOffsetIso(day.toLong())
                    val weekendBump = if (day == 4 || day == 5) 1.15 else if (day == 6) 1.08 else 1.0
                    val rounded = (((base * weekendBump) / 50.0).roundToInt() * 50.0).coerceAtLeast(1000.0)
                    rateCells.add(
                        RateDayCell(
                            dayOffset = day,
                            isoDate = iso,
                            label = shortDate(iso),
                            roomType = type,
                            rateInr = rounded,
                            minStay = if (day == 4 || day == 5) 2 else 1,
                            mealPlan = if (type.contains("Suite", true)) "CP (Breakfast)" else "EP (Room Only)"
                        )
                    )
                }
            }

            val roomTypes = groupedRates.keys.toList()
            val t0 = roomTypes.getOrElse(0) { "Heritage King" }
            val t1 = roomTypes.getOrElse(1) { t0 }
            val t2 = roomTypes.getOrElse(2) { t1 }

            val mappings = listOf(
                RoomMappingEntry("m1", "booking", "Booking.com", t0, "$t0 Double Room", "BAR - Flexible", 98, true, "Approved", "Exact capacity & bedding match"),
                RoomMappingEntry("m2", "expedia", "Expedia", t1, "Executive $t1", "Standard Rate", 94, true, "Pending", "Amenity overlap 94% — confirm breakfast inclusion"),
                RoomMappingEntry("m3", "agoda", "Agoda", t0, "Deluxe King Heritage", "Non-Refundable", 91, true, "Pending", "Verify cancellation policy before auto-sync"),
                RoomMappingEntry("m4", "mmt", "MakeMyTrip", t2, "Heritage Double Special", "EP / CP Split", 68, false, "Conflict", "Meal-plan code mismatch & lower occupancy limit"),
                RoomMappingEntry("m5", "airbnb", "Airbnb", t1, "Private Heritage Suite", "Direct Flex", 97, true, "Approved", "Verified instant-book mapping")
            )

            val syncQueue = listOf(
                SyncQueueEvent("q1", "idem-bk-901", "booking", "Booking.com", "ARI_UPDATE", "Pushed 7-day inventory ledger (v14)", 14, 1, "Acknowledged", createdAtMs = now - 45_000),
                SyncQueueEvent("q2", "idem-ag-442", "agoda", "Agoda", "RATE_PUSH", "Weekend BAR surge push (+15%)", 14, 2, "Retrying", "Rate Limit (429)", "Exponential backoff retry in 30s", now - 210_000),
                SyncQueueEvent("q3", "idem-mm-218", "mmt", "MakeMyTrip", "MAPPING_CHECK", "Rate plan EP/CP validation failed", 13, 3, "Dead Letter", "Mapping Conflict", "Human approval needed in Room Mapping", now - 540_000),
                SyncQueueEvent("q4", "idem-ct-104", "cleartrip", "Cleartrip", "ARI_UPDATE", "Batch inventory sync throttled", 14, 2, "Retrying", "Rate Limit (429)", "Queued for staggered retry worker", now - 310_000),
                SyncQueueEvent("q5", "idem-ta-087", "tripadvisor", "Tripadvisor", "RATE_PUSH", "Live metasearch feed rejected", 12, 3, "Dead Letter", "Auth Expired (401)", "Renew connector token in Control tab", now - 7_200_000),
                SyncQueueEvent("q6", "idem-ex-775", "expedia", "Expedia", "RESERVATION_ACK", "Confirmed booking #EXP-8821 atomically", 14, 1, "Acknowledged", createdAtMs = now - 90_000)
            )

            val promotions = listOf(
                PromotionRule("p1", "Early Bird 14D", "booking", "Booking.com", 10.0, 2, stackable = true, active = true),
                PromotionRule("p2", "Mobile Member Deal", "booking", "Booking.com", 8.0, 1, stackable = true, active = true),
                PromotionRule("p3", "Weekend Heritage Escape", "mmt", "MakeMyTrip", 12.0, 2, stackable = false, active = true),
                PromotionRule("p4", "Direct Stay Perk", "google_hotels", "Google Hotels", 5.0, 2, stackable = false, active = true)
            )

            val d0 = groupedRates[t0] ?: 6500.0
            val d1 = groupedRates[t1] ?: 9200.0
            val parityAlerts = listOf(
                RateParityAlert("pa1", t0, d0, "Agoda", ((d0 * 0.91) / 50.0).roundToInt() * 50.0, -9, "Open"),
                RateParityAlert("pa2", t1, d1, "MakeMyTrip", ((d1 * 0.94) / 50.0).roundToInt() * 50.0, -6, "Open"),
                RateParityAlert("pa3", t0, d0, "Expedia", d0, 0, "Resolved")
            )

            val settlements = listOf(
                SettlementEntry("s1", "Booking.com", "BK-49102", 19500.0, 2925.0, 2340.0, 14235.0, 14235.0, "Matched"),
                SettlementEntry("s2", "MakeMyTrip", "MMT-78411", 13000.0, 2340.0, 1560.0, 9100.0, 8450.0, "Discrepancy"),
                SettlementEntry("s3", "Agoda", "AGD-33219", 18400.0, 3220.0, 3312.0, 11868.0, 0.0, "Pending Payout"),
                SettlementEntry("s4", "Expedia", "EXP-88210", 25000.0, 4500.0, 4500.0, 16000.0, 16000.0, "Matched")
            )

            return ChannelManagerState(
                connectors = connectors,
                mappings = mappings,
                rateCells = rateCells,
                rateHistory = emptyList(),
                syncQueue = syncQueue,
                protection = InventoryProtectionConfig(),
                promotions = promotions,
                parityAlerts = parityAlerts,
                settlements = settlements
            )
        }
    }
}
