package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatTimeShort
import org.json.JSONArray
import org.json.JSONObject

data class DemandForecastDay(
    val dayLabel: String,
    val isoDate: String,
    val occupancyPct: Int,
    val forecastAdrInr: Double,
    val revParInr: Double,
    val demandLevel: String,    // extreme | high | moderate | low
    val driverNote: String
)

data class CompSetBenchmark(
    val hotelName: String,
    val tier: String,
    val avgRateInr: Double,
    val occupancyPct: Int,
    val rating: Double,
    val distanceKm: Double,
    val positioningNote: String
)

data class AudienceSegment(
    val segmentName: String,
    val sharePct: Int,
    val avgLeadDays: Int,
    val willingnessToPay: String, // High | Medium-High | Medium | Value
    val bookingChannel: String,
    val recommendedOffer: String
)

data class GeneratedCityEvent(
    val title: String,
    val category: String,
    val venue: String,
    val daysOut: Int,
    val durationDays: Int,
    val demandLevel: String,
    val impactScore: Int,
    val avgOccupancyPct: Int,
    val marketGapPct: Int,
    val upliftPotentialInr: Double,
    val distanceKm: Double
)

data class GeneratedPricingMove(
    val title: String,
    val roomType: String,
    val dateWindow: String,
    val currentRateInr: Double,
    val suggestedRateInr: Double,
    val projectedUpliftInr: Double,
    val confidencePct: Int,
    val rationale: String
)

data class MarketIntelReport(
    val horizonDays: Int,
    val scenarioNote: String,
    val marketRegime: String,       // surging | compressed | balanced | soft
    val executiveSummary: String,
    val mpiIndex: Int,
    val ariIndex: Int,
    val rgiIndex: Int,
    val adrGapPct: Int,
    val recommendedMinStay: Int,
    val directShareTargetPct: Int,
    val forecastDays: List<DemandForecastDay>,
    val compSet: List<CompSetBenchmark>,
    val audienceSegments: List<AudienceSegment>,
    val generatedEvents: List<GeneratedCityEvent>,
    val pricingMoves: List<GeneratedPricingMove>,
    val actionChecklist: List<String>,
    val generatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun toJsonString(): String {
        val root = JSONObject().apply {
            put("horizonDays", horizonDays)
            put("scenarioNote", scenarioNote)
            put("marketRegime", marketRegime)
            put("executiveSummary", executiveSummary)
            put("mpiIndex", mpiIndex)
            put("ariIndex", ariIndex)
            put("rgiIndex", rgiIndex)
            put("adrGapPct", adrGapPct)
            put("recommendedMinStay", recommendedMinStay)
            put("directShareTargetPct", directShareTargetPct)
            put("generatedAtEpochMs", generatedAtEpochMs)

            put("forecastDays", JSONArray().apply {
                forecastDays.forEach { d ->
                    put(JSONObject().apply {
                        put("dayLabel", d.dayLabel)
                        put("isoDate", d.isoDate)
                        put("occupancyPct", d.occupancyPct)
                        put("forecastAdrInr", d.forecastAdrInr)
                        put("revParInr", d.revParInr)
                        put("demandLevel", d.demandLevel)
                        put("driverNote", d.driverNote)
                    })
                }
            })

            put("compSet", JSONArray().apply {
                compSet.forEach { c ->
                    put(JSONObject().apply {
                        put("hotelName", c.hotelName)
                        put("tier", c.tier)
                        put("avgRateInr", c.avgRateInr)
                        put("occupancyPct", c.occupancyPct)
                        put("rating", c.rating)
                        put("distanceKm", c.distanceKm)
                        put("positioningNote", c.positioningNote)
                    })
                }
            })

            put("audienceSegments", JSONArray().apply {
                audienceSegments.forEach { s ->
                    put(JSONObject().apply {
                        put("segmentName", s.segmentName)
                        put("sharePct", s.sharePct)
                        put("avgLeadDays", s.avgLeadDays)
                        put("willingnessToPay", s.willingnessToPay)
                        put("bookingChannel", s.bookingChannel)
                        put("recommendedOffer", s.recommendedOffer)
                    })
                }
            })

            put("generatedEvents", JSONArray().apply {
                generatedEvents.forEach { e ->
                    put(JSONObject().apply {
                        put("title", e.title)
                        put("category", e.category)
                        put("venue", e.venue)
                        put("daysOut", e.daysOut)
                        put("durationDays", e.durationDays)
                        put("demandLevel", e.demandLevel)
                        put("impactScore", e.impactScore)
                        put("avgOccupancyPct", e.avgOccupancyPct)
                        put("marketGapPct", e.marketGapPct)
                        put("upliftPotentialInr", e.upliftPotentialInr)
                        put("distanceKm", e.distanceKm)
                    })
                }
            })

            put("pricingMoves", JSONArray().apply {
                pricingMoves.forEach { p ->
                    put(JSONObject().apply {
                        put("title", p.title)
                        put("roomType", p.roomType)
                        put("dateWindow", p.dateWindow)
                        put("currentRateInr", p.currentRateInr)
                        put("suggestedRateInr", p.suggestedRateInr)
                        put("projectedUpliftInr", p.projectedUpliftInr)
                        put("confidencePct", p.confidencePct)
                        put("rationale", p.rationale)
                    })
                }
            })

            put("actionChecklist", JSONArray().apply {
                actionChecklist.forEach { put(it) }
            })
        }
        return root.toString()
    }

    fun toShareableText(propertyName: String): String = buildString {
        appendLine("$propertyName — Market Intelligence Brief (${horizonDays}d)")
        appendLine("Regime: ${marketRegime.uppercase()} | Generated ${formatTimeShort(generatedAtEpochMs)}")
        if (scenarioNote.isNotBlank()) appendLine("Scenario: $scenarioNote")
        appendLine()
        appendLine(executiveSummary)
        appendLine()
        appendLine("Benchmark Indices: MPI $mpiIndex | ARI $ariIndex | RGI $rgiIndex")
        appendLine("ADR Gap vs Comp-Set: ${if (adrGapPct >= 0) "+" else ""}${adrGapPct}% | Min Stay: ${recommendedMinStay}N | Direct Target: ${directShareTargetPct}%")
        if (forecastDays.isNotEmpty()) {
            appendLine()
            appendLine("Forecast Highlights:")
            forecastDays.take(7).forEach { d ->
                appendLine("• ${d.dayLabel}: ${d.occupancyPct}% occ · ADR ${formatInr(d.forecastAdrInr)} · RevPAR ${formatInr(d.revParInr)} (${d.demandLevel})")
            }
        }
        if (compSet.isNotEmpty()) {
            appendLine()
            appendLine("Comp-Set:")
            compSet.forEach { c ->
                appendLine("• ${c.hotelName} (${c.tier}): ${formatInr(c.avgRateInr)} · ${c.occupancyPct}% occ · ${c.rating}★")
            }
        }
        if (actionChecklist.isNotEmpty()) {
            appendLine()
            appendLine("Priority Actions:")
            actionChecklist.forEachIndexed { idx, a -> appendLine("${idx + 1}. $a") }
        }
    }

    companion object {
        fun fromJsonString(raw: String): MarketIntelReport? {
            return try {
                val root = JSONObject(raw)
                val forecastArr = root.optJSONArray("forecastDays") ?: JSONArray()
                val forecasts = buildList {
                    for (i in 0 until forecastArr.length()) {
                        val o = forecastArr.getJSONObject(i)
                        val adr = o.optDouble("forecastAdrInr", 0.0).coerceAtLeast(0.0)
                        val occ = o.optInt("occupancyPct", 70).coerceIn(1, 100)
                        val revPar = o.optDouble("revParInr", adr * occ / 100.0).coerceAtLeast(0.0)
                        add(
                            DemandForecastDay(
                                dayLabel = o.optString("dayLabel", "Day ${i + 1}"),
                                isoDate = o.optString("isoDate", ""),
                                occupancyPct = occ,
                                forecastAdrInr = adr,
                                revParInr = revPar,
                                demandLevel = o.optString("demandLevel", "moderate"),
                                driverNote = o.optString("driverNote", "")
                            )
                        )
                    }
                }

                val compArr = root.optJSONArray("compSet") ?: JSONArray()
                val comps = buildList {
                    for (i in 0 until compArr.length()) {
                        val o = compArr.getJSONObject(i)
                        add(
                            CompSetBenchmark(
                                hotelName = o.optString("hotelName", "Peer Property"),
                                tier = o.optString("tier", "Upper Upscale"),
                                avgRateInr = o.optDouble("avgRateInr", 0.0).coerceAtLeast(0.0),
                                occupancyPct = o.optInt("occupancyPct", 70).coerceIn(1, 100),
                                rating = o.optDouble("rating", 4.3).coerceIn(1.0, 5.0),
                                distanceKm = o.optDouble("distanceKm", 2.0).coerceAtLeast(0.1),
                                positioningNote = o.optString("positioningNote", "")
                            )
                        )
                    }
                }

                val segArr = root.optJSONArray("audienceSegments") ?: JSONArray()
                val segments = buildList {
                    for (i in 0 until segArr.length()) {
                        val o = segArr.getJSONObject(i)
                        add(
                            AudienceSegment(
                                segmentName = o.optString("segmentName", "Segment"),
                                sharePct = o.optInt("sharePct", 20).coerceIn(1, 100),
                                avgLeadDays = o.optInt("avgLeadDays", 7).coerceAtLeast(0),
                                willingnessToPay = o.optString("willingnessToPay", "Medium"),
                                bookingChannel = o.optString("bookingChannel", "Direct Web"),
                                recommendedOffer = o.optString("recommendedOffer", "")
                            )
                        )
                    }
                }

                val evArr = root.optJSONArray("generatedEvents") ?: JSONArray()
                val events = buildList {
                    for (i in 0 until evArr.length()) {
                        val o = evArr.getJSONObject(i)
                        add(
                            GeneratedCityEvent(
                                title = o.optString("title", "City Demand Event"),
                                category = o.optString("category", "Conference"),
                                venue = o.optString("venue", "City Center"),
                                daysOut = o.optInt("daysOut", 5).coerceIn(0, 120),
                                durationDays = o.optInt("durationDays", 2).coerceIn(1, 14),
                                demandLevel = o.optString("demandLevel", "high"),
                                impactScore = o.optInt("impactScore", 78).coerceIn(20, 100),
                                avgOccupancyPct = o.optInt("avgOccupancyPct", 82).coerceIn(30, 99),
                                marketGapPct = o.optInt("marketGapPct", 12).coerceIn(-10, 50),
                                upliftPotentialInr = o.optDouble("upliftPotentialInr", 50000.0).coerceAtLeast(0.0),
                                distanceKm = o.optDouble("distanceKm", 4.0).coerceAtLeast(0.2)
                            )
                        )
                    }
                }

                val moveArr = root.optJSONArray("pricingMoves") ?: JSONArray()
                val moves = buildList {
                    for (i in 0 until moveArr.length()) {
                        val o = moveArr.getJSONObject(i)
                        add(
                            GeneratedPricingMove(
                                title = o.optString("title", "Rate Optimization"),
                                roomType = o.optString("roomType", "Heritage King"),
                                dateWindow = o.optString("dateWindow", "Next 7 Days"),
                                currentRateInr = o.optDouble("currentRateInr", 0.0).coerceAtLeast(0.0),
                                suggestedRateInr = o.optDouble("suggestedRateInr", 0.0).coerceAtLeast(0.0),
                                projectedUpliftInr = o.optDouble("projectedUpliftInr", 0.0).coerceAtLeast(0.0),
                                confidencePct = o.optInt("confidencePct", 80).coerceIn(30, 99),
                                rationale = o.optString("rationale", "")
                            )
                        )
                    }
                }

                val checkArr = root.optJSONArray("actionChecklist") ?: JSONArray()
                val checklist = buildList {
                    for (i in 0 until checkArr.length()) {
                        val str = checkArr.optString(i, "").trim()
                        if (str.isNotEmpty()) add(str)
                    }
                }

                MarketIntelReport(
                    horizonDays = root.optInt("horizonDays", 14).coerceIn(7, 30),
                    scenarioNote = root.optString("scenarioNote", ""),
                    marketRegime = root.optString("marketRegime", "balanced"),
                    executiveSummary = root.optString("executiveSummary", ""),
                    mpiIndex = root.optInt("mpiIndex", 100).coerceIn(50, 180),
                    ariIndex = root.optInt("ariIndex", 100).coerceIn(50, 180),
                    rgiIndex = root.optInt("rgiIndex", 100).coerceIn(50, 180),
                    adrGapPct = root.optInt("adrGapPct", 0).coerceIn(-50, 50),
                    recommendedMinStay = root.optInt("recommendedMinStay", 1).coerceIn(1, 5),
                    directShareTargetPct = root.optInt("directShareTargetPct", 45).coerceIn(10, 90),
                    forecastDays = forecasts,
                    compSet = comps,
                    audienceSegments = segments,
                    generatedEvents = events,
                    pricingMoves = moves,
                    actionChecklist = checklist,
                    generatedAtEpochMs = root.optLong("generatedAtEpochMs", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
