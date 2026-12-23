package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.shortDate
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Zero-API, pure-Kotlin local intelligence engine backing all 9 AI capabilities in AI Hotel OS.
 * Every metric, forecast, rule, mapping audit, and diagnostic is deterministically computed from
 * live Room database records and ChannelManagerState — zero external network or cloud API required.
 */
object LocalAiIntelligenceEngine {

    /** 1. Home Dashboard Daily Executive Insights (computed directly from live hotel state). */
    fun generateDailyInsights(
        todayIso: String,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        invoices: List<InvoiceEntity>,
        hkTasks: List<HousekeepingTaskEntity>,
        maintTickets: List<MaintenanceTicketEntity>,
        cityEvents: List<CityEventEntity>,
        channelState: ChannelManagerState
    ): List<GeneratedInsight> {
        val out = mutableListOf<GeneratedInsight>()
        val totalRooms = rooms.size.coerceAtLeast(1)
        val occRooms = rooms.count { it.status == "occupied" }
        val occPct = ((occRooms * 100.0) / totalRooms).roundToInt()
        val avgAdr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 0.0
        val revPar = (avgAdr * occRooms) / totalRooms

        val occSeverity = when {
            occPct >= 80 -> "positive"
            occPct >= 50 -> "info"
            else -> "warning"
        }
        out += GeneratedInsight(
            category = "occupancy",
            title = "Live Occupancy $occPct% · RevPAR ${formatInr(revPar)}",
            body = "$occRooms of ${rooms.size} rooms occupied at ${formatInr(avgAdr)} avg ADR on $todayIso. " +
                if (occPct >= 80) "Strong compression — protect remaining inventory with min-stay or rate lift."
                else if (occPct < 50) "Headroom available — consider direct-booking promo or corporate day-use push."
                else "Balanced pace — focus on high-margin direct conversions.",
            severity = occSeverity
        )

        val paidRev = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
        val openFolios = invoices.filter { it.status == "open" }
        val openSum = openFolios.sumOf { it.totalAmount }
        out += GeneratedInsight(
            category = "revenue",
            title = "Collected ${formatInr(paidRev)} · ${openFolios.size} Open Folio(s)",
            body = if (openFolios.isNotEmpty()) {
                "${formatInrExact(openSum)} remains unsettled across ${openFolios.size} folio(s). Prioritize desk settlement before check-out to prevent leakage."
            } else {
                "All recorded folios are settled. Total GST recorded on paid invoices: ${formatInrExact(invoices.filter { it.status == "paid" }.sumOf { it.gstAmount })}."
            },
            severity = if (openSum > avgAdr * 2) "warning" else "positive"
        )

        val dirtyRooms = rooms.count { it.cleanliness != "clean" }
        val pendingHk = hkTasks.count { it.status == "Pending" || it.status == "In Progress" }
        val openMaint = maintTickets.filter { it.status != "Resolved" }
        val urgentMaint = openMaint.count { it.priority.equals("Urgent", ignoreCase = true) }
        out += GeneratedInsight(
            category = "operations",
            title = "Turnovers: $pendingHk HK · ${openMaint.size} Maint Open",
            body = "$dirtyRooms room(s) require cleaning or inspection. " +
                if (urgentMaint > 0) "$urgentMaint urgent maintenance ticket(s) need immediate engineering escalation."
                else "No urgent engineering blockers logged.",
            severity = if (urgentMaint > 0) "critical" else if (dirtyRooms > 3 || pendingHk > 4) "warning" else "info"
        )

        val arrivals = reservations.count { it.checkIn == todayIso && it.status != "cancelled" }
        val departures = reservations.count { it.checkOut == todayIso && it.status != "cancelled" }
        val topEvent = cityEvents.filter { it.status == "active" }.maxByOrNull { it.impactScore }
        if (topEvent != null) {
            out += GeneratedInsight(
                category = "revenue",
                title = "Event Signal: ${topEvent.title}",
                body = "${topEvent.daysOut}d out at ${topEvent.venue} (impact ${topEvent.impactScore}/100, demand ${topEvent.demandLevel}). Review room pricing rules before peak pickup.",
                severity = if (topEvent.impactScore >= 75) "positive" else "info"
            )
        } else {
            out += GeneratedInsight(
                category = "guest",
                title = "Front Desk: $arrivals Arrival(s) · $departures Departure(s)",
                body = "Schedule room readiness checks ahead of check-in window and pre-verify guest preferences.",
                severity = "info"
            )
        }

        val degradedOta = channelState.connectors.count {
            it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED
        }
        val parityOpen = channelState.parityAlerts.count { it.status == "Open" }
        out += GeneratedInsight(
            category = "operations",
            title = "Distribution: $degradedOta Alert(s) · $parityOpen Parity Issue(s)",
            body = if (degradedOta > 0 || parityOpen > 0) {
                "Sandbox channel monitor flagged $degradedOta connector alert(s) and $parityOpen open parity mismatch(es). Run Self-Heal or inspect Channel Hub."
            } else {
                "All active sandbox channel connectors are synchronized with zero open parity alerts."
            },
            severity = if (degradedOta > 0) "warning" else "positive"
        )

        return out
    }

    /** 2. Offline Market Intelligence Scan grounded in live Room DB inventory & city events. */
    fun buildMarketIntelReport(
        city: String,
        horizonDays: Int,
        scenarioNote: String,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        cityEvents: List<CityEventEntity>
    ): MarketIntelReport {
        val safeHorizon = horizonDays.coerceIn(7, 30)
        val totalRooms = rooms.size.coerceAtLeast(1)
        val liveOcc = ((rooms.count { it.status == "occupied" } * 100.0) / totalRooms).roundToInt()
        val baseAdr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6500.0
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Deluxe Room", "Suite") }
        val activeEvents = cityEvents.filter { it.status == "active" }

        val forecastDays = (0 until safeHorizon).map { offset ->
            val iso = dayOffsetIso(offset.toLong())
            val bookedOnDay = reservations.count {
                it.status != "cancelled" && it.checkIn <= iso && it.checkOut > iso
            }
            val bookedPct = ((bookedOnDay * 100.0) / totalRooms).roundToInt()
            val eventBoost = activeEvents
                .filter { offset in it.daysOut until (it.daysOut + 2) }
                .sumOf { (it.impactScore * 0.22).roundToInt() }
            val scenarioBoost = when {
                scenarioNote.contains("surge", ignoreCase = true) ||
                    scenarioNote.contains("festival", ignoreCase = true) ||
                    scenarioNote.contains("wedding", ignoreCase = true) -> 12
                scenarioNote.contains("slow", ignoreCase = true) ||
                    scenarioNote.contains("monsoon", ignoreCase = true) -> -10
                else -> 0
            }
            val estOcc = (maxOf(liveOcc - offset * 2, bookedPct) + eventBoost + scenarioBoost).coerceIn(22, 98)
            val demandMult = when {
                estOcc >= 85 -> 1.18
                estOcc >= 70 -> 1.09
                estOcc >= 50 -> 1.00
                else -> 0.93
            }
            val forecastAdr = roundTo50(baseAdr * demandMult)
            val revPar = (forecastAdr * estOcc) / 100.0
            val level = when {
                estOcc >= 85 -> "extreme"
                estOcc >= 70 -> "high"
                estOcc >= 50 -> "moderate"
                else -> "low"
            }
            val driver = activeEvents.firstOrNull { offset in it.daysOut until (it.daysOut + 2) }?.title
                ?: if (bookedOnDay > 0) "$bookedOnDay booked stay(s) on books" else "Baseline local pace"

            DemandForecastDay(
                dayLabel = if (offset == 0) "Today" else shortDate(iso),
                isoDate = iso,
                occupancyPct = estOcc,
                forecastAdrInr = forecastAdr,
                revParInr = revPar,
                demandLevel = level,
                driverNote = driver
            )
        }

        val avgForecastOcc = forecastDays.map { it.occupancyPct }.average().roundToInt()
        val regime = when {
            avgForecastOcc >= 80 -> "surging"
            avgForecastOcc >= 68 -> "compressed"
            avgForecastOcc >= 48 -> "balanced"
            else -> "soft"
        }

        val mpi = (90 + (avgForecastOcc - 55) * 0.6).roundToInt().coerceIn(75, 130)
        val ari = if (scenarioNote.contains("premium", ignoreCase = true)) 106 else 101
        val rgi = ((mpi * ari) / 100.0).roundToInt()
        val recommendedMinStay = if (avgForecastOcc >= 82) 2 else 1

        // Relative positioning reference bands derived from live base ADR (clearly labeled local estimates)
        val compSet = listOf(
            CompSetBenchmark(
                hotelName = "Local Upper-Upscale Tier (Est.)",
                tier = "Upper Upscale",
                avgRateInr = roundTo50(baseAdr * 1.15),
                occupancyPct = (avgForecastOcc + 4).coerceIn(30, 96),
                rating = 4.4,
                distanceKm = 2.0,
                positioningNote = "Reference band derived from your live ADR (+15%). Connect live rate-shopper feed for real competitor rates."
            ),
            CompSetBenchmark(
                hotelName = "Local Direct Peer Tier (Est.)",
                tier = "Upscale Peer",
                avgRateInr = roundTo50(baseAdr * 1.00),
                occupancyPct = avgForecastOcc,
                rating = 4.2,
                distanceKm = 1.5,
                positioningNote = "Parity target baseline matching your current avg ADR."
            ),
            CompSetBenchmark(
                hotelName = "Local Value Tier (Est.)",
                tier = "Midscale",
                avgRateInr = roundTo50(baseAdr * 0.82),
                occupancyPct = (avgForecastOcc + 6).coerceIn(30, 97),
                rating = 3.9,
                distanceKm = 2.8,
                positioningNote = "Price floor reference (-18% vs your avg ADR)."
            )
        )

        val directShare = reservations.count {
            it.source.contains("direct", ignoreCase = true) || it.source.contains("walk", ignoreCase = true)
        }
        val resCount = reservations.size.coerceAtLeast(1)
        val currentDirectPct = ((directShare * 100.0) / resCount).roundToInt()

        val segments = listOf(
            AudienceSegment(
                segmentName = "Direct / Walk-In Guests",
                sharePct = currentDirectPct.coerceIn(10, 80),
                avgLeadDays = 3,
                willingnessToPay = "High",
                bookingChannel = "Direct / WhatsApp",
                recommendedOffer = "Complimentary early check-in + 5% direct perk"
            ),
            AudienceSegment(
                segmentName = "OTA Leisure & Weekend",
                sharePct = (100 - currentDirectPct).coerceIn(20, 90),
                avgLeadDays = 9,
                willingnessToPay = "Medium-High",
                bookingChannel = "OTA Channels",
                recommendedOffer = "2-night minimum stay on peak dates"
            )
        )

        val pricingMoves = roomTypes.take(3).mapIndexed { idx, rType ->
            val typeRooms = rooms.filter { it.roomType == rType }
            val currentRate = if (typeRooms.isNotEmpty()) typeRooms.map { it.nightlyRate }.average() else baseAdr
            val pctDelta = when (regime) {
                "surging" -> 12.0 + (idx * 2.0)
                "compressed" -> 7.0
                "balanced" -> 3.0
                else -> -5.0
            }
            val suggested = roundTo50(currentRate * (1.0 + pctDelta / 100.0)).coerceAtLeast(1000.0)
            val uplift = (suggested - currentRate) * typeRooms.size.coerceAtLeast(1) * 3.0
            GeneratedPricingMove(
                title = "${if (pctDelta >= 0) "Yield Lift" else "Pace Boost"} · $rType",
                roomType = rType,
                dateWindow = "Next ${minOf(safeHorizon, 7)} days",
                currentRateInr = currentRate,
                suggestedRateInr = suggested,
                projectedUpliftInr = uplift,
                confidencePct = if (activeEvents.isNotEmpty()) 78 else 68,
                rationale = "Local model computed from ${typeRooms.size} live $rType room(s), $avgForecastOcc% avg projected occupancy, and ${activeEvents.size} tracked event(s)."
            )
        }

        val checklist = listOf(
            "Review ${pricingMoves.size} local rate rule(s) generated from live inventory",
            "Maintain min-stay = $recommendedMinStay night(s) for peak horizon days",
            "Direct share is currently $currentDirectPct% — target ${(currentDirectPct + 10).coerceAtMost(75)}% via WhatsApp/Direct perks",
            "Connect an external rate-shopper API if live competitor scraping is required"
        )

        return MarketIntelReport(
            horizonDays = safeHorizon,
            scenarioNote = scenarioNote.ifBlank { "Offline local forecast (live Room DB)" },
            marketRegime = regime,
            executiveSummary = "Offline Local Engine ($city · ${safeHorizon}d): Avg projected occupancy **$avgForecastOcc%** ($regime regime), baseline ADR **${formatInr(baseAdr)}**, estimated RGI **$rgi**. Computed directly from your live rooms, reservations, and tracked city events — zero cloud API required.",
            mpiIndex = mpi,
            ariIndex = ari,
            rgiIndex = rgi,
            adrGapPct = 0,
            recommendedMinStay = recommendedMinStay,
            directShareTargetPct = (currentDirectPct + 10).coerceAtMost(75),
            forecastDays = forecastDays,
            compSet = compSet,
            audienceSegments = segments,
            generatedEvents = emptyList(),
            pricingMoves = pricingMoves,
            actionChecklist = checklist
        )
    }

    /** 3. Local Event-Linked Dynamic Pricing Rule generator. */
    fun generatePricingRuleForEvent(
        event: CityEventEntity,
        rooms: List<RoomEntity>
    ): GeneratedPricingMove {
        val roomTypes = rooms.map { it.roomType }.distinct().ifEmpty { listOf("Deluxe Room") }
        val targetType = if (event.impactScore >= 75 && roomTypes.size > 1) roomTypes.last() else roomTypes.first()
        val matching = rooms.filter { it.roomType == targetType }
        val currentAdr = if (matching.isNotEmpty()) matching.map { it.nightlyRate }.average()
        else if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6500.0

        val upliftPct = when {
            event.demandLevel.equals("extreme", true) || event.impactScore >= 85 -> 20.0
            event.demandLevel.equals("high", true) || event.impactScore >= 70 -> 14.0
            event.demandLevel.equals("moderate", true) -> 8.0
            else -> 4.0
        }
        val suggested = roundTo50(currentAdr * (1.0 + upliftPct / 100.0)).coerceAtLeast(1000.0)
        val roomCount = matching.size.coerceAtLeast(1)
        val projectedUplift = (suggested - currentAdr) * roomCount * 2.0

        return GeneratedPricingMove(
            title = "${event.title.take(28)} +${upliftPct.roundToInt()}%",
            roomType = targetType,
            dateWindow = "${shortDate(event.startDate)} – ${shortDate(event.endDate)}",
            currentRateInr = currentAdr,
            suggestedRateInr = suggested,
            projectedUpliftInr = projectedUplift,
            confidencePct = (60 + event.impactScore / 4).coerceIn(60, 90),
            rationale = "Local engine rule: +${upliftPct.roundToInt()}% based on event demand (${event.demandLevel}, score ${event.impactScore}/100) across $roomCount $targetType room(s)."
        )
    }

    /** 4. Offline Market Analyst Q&A grounded in live Room DB + saved MarketIntelReport. */
    fun answerMarketAnalystQuestion(
        question: String,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        invoices: List<InvoiceEntity>,
        cityEvents: List<CityEventEntity>,
        activeReport: MarketIntelReport?
    ): String {
        val lower = question.lowercase()
        val total = rooms.size.coerceAtLeast(1)
        val occ = rooms.count { it.status == "occupied" }
        val occPct = ((occ * 100.0) / total).roundToInt()
        val adr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 0.0
        val revPar = (adr * occ) / total
        val paid = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
        val gst = invoices.filter { it.status == "paid" }.sumOf { it.gstAmount }
        val topEvent = cityEvents.filter { it.status == "active" }.maxByOrNull { it.impactScore }

        return buildString {
            appendLine("**Local Market Analyst (No Cloud API)**")
            when {
                lower.contains("gst") || lower.contains("tax") || lower.contains("revenue") -> {
                    appendLine("• Collected Revenue: **${formatInrExact(paid)}** (GST: ${formatInrExact(gst)})")
                    appendLine("• Sample GST slab on avg ADR (${formatInr(adr)}): **${calculateHospitalityGst(adr, 1).taxRatePercent}%**")
                }
                lower.contains("event") || lower.contains("demand") -> {
                    val active = cityEvents.filter { it.status == "active" }.sortedByDescending { it.impactScore }
                    if (active.isEmpty()) appendLine("• No active city events tracked.")
                    active.take(4).forEach {
                        appendLine("• **${it.title}** (${it.daysOut}d out) · ${it.demandLevel} · score ${it.impactScore}/100")
                    }
                }
                lower.contains("comp") || lower.contains("benchmark") || lower.contains("parity") -> {
                    if (activeReport != null && activeReport.compSet.isNotEmpty()) {
                        activeReport.compSet.forEach {
                            appendLine("• ${it.hotelName}: **${formatInr(it.avgRateInr)}** (${it.occupancyPct}% est. occ)")
                        }
                    } else {
                        appendLine("• Your live ADR baseline is **${formatInr(adr)}**. Run **Market Scan** for local reference bands.")
                    }
                }
                lower.contains("price") || lower.contains("rate") || lower.contains("strategy") -> {
                    val rec = when {
                        occPct >= 80 -> "Raise BAR by **+10% to +15%** and enforce 2-night min-stay."
                        occPct >= 55 -> "Hold parity with slight **+5%** lift on top suites."
                        else -> "Keep flexible BAR; push **direct WhatsApp perks** before discounting."
                    }
                    appendLine("• Live Occupancy: **$occPct%** ($occ/${rooms.size}) · ADR: **${formatInr(adr)}**")
                    appendLine("• Recommendation: $rec")
                    if (topEvent != null) appendLine("• Next event lever: **${topEvent.title}** (${topEvent.daysOut}d out).")
                }
                else -> {
                    appendLine("• Occupancy: **$occPct%** ($occ/${rooms.size}) · ADR: **${formatInr(adr)}** · RevPAR: **${formatInr(revPar)}**")
                    appendLine("• Reservations on books: **${reservations.count { it.status != "cancelled" }}** · Paid revenue: **${formatInr(paid)}**")
                    if (activeReport != null) {
                        appendLine("• Active forecast regime: **${activeReport.marketRegime}** (RGI **${activeReport.rgiIndex}**, horizon ${activeReport.horizonDays}d)")
                    }
                    if (topEvent != null) {
                        appendLine("• Top tracked event: **${topEvent.title}** (impact ${topEvent.impactScore}/100)")
                    }
                }
            }
        }.trim()
    }

    /** 5. Privacy-isolated Local Guest Concierge (never leaks other guests, revenue, or unverified Wi-Fi). */
    fun answerConciergeQuestion(
        question: String,
        property: PropertyConfigEntity?,
        rooms: List<RoomEntity>,
        menuItems: List<MenuItemEntity>,
        attractions: List<NearbyAttractionEntity>,
        verifiedRoomNumber: String?
    ): String {
        val lower = question.lowercase()
        val propName = property?.propertyName ?: "our hotel"
        val checkIn = property?.checkInTime ?: "2:00 PM"
        val checkOut = property?.checkOutTime ?: "11:00 AM"

        // Strict privacy guard — never answer internal hotel or other-guest queries
        val restricted = listOf("revenue", "profit", "gstin", "salary", "audit", "ota", "commission", "all guests", "other guest", "maintenance ticket")
        if (restricted.any { lower.contains(it) }) {
            return "I'm happy to help with stay details, dining, check-in timings, or local attractions, but internal hotel records are private."
        }

        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("password") || lower.contains("internet")) {
            return if (!verifiedRoomNumber.isNullOrBlank()) {
                val ssid = property?.wifiSsid?.ifBlank { "Guest Wi-Fi" } ?: "Guest Wi-Fi"
                "For **Room $verifiedRoomNumber**, connect to **$ssid**. Please confirm the daily passcode at Front Desk (or via Reception intercom) for security."
            } else {
                "Please select your verified room number above or contact Front Desk for the guest Wi-Fi password."
            }
        }

        if (lower.contains("check-in") || lower.contains("check in") || lower.contains("check-out") || lower.contains("check out") || lower.contains("time") || lower.contains("timing")) {
            return "**$propName Timings**\n• Check-in: **$checkIn**\n• Check-out: **$checkOut**\nEarly check-in or late check-out is subject to room availability at Front Desk."
        }

        if (lower.contains("menu") || lower.contains("food") || lower.contains("dinner") || lower.contains("lunch") || lower.contains("breakfast") || lower.contains("diet") || lower.contains("eat")) {
            val available = menuItems.filter { it.isAvailable }
            return buildString {
                appendLine("**In-Room Dining Highlights**")
                if (available.isEmpty()) appendLine("• Please call Room Service for today's chef specials.")
                available.take(6).forEach {
                    appendLine("• **${it.name}** (${it.category}) — ${formatInr(it.price)} · ${it.dietaryTag}")
                }
            }.trim()
        }

        if (lower.contains("attract") || lower.contains("nearby") || lower.contains("visit") || lower.contains("tour") || lower.contains("itinerary") || lower.contains("heritage") || lower.contains("place")) {
            return buildString {
                appendLine("**Curated Nearby Attractions**")
                if (attractions.isEmpty()) appendLine("• Ask Front Desk for our curated city heritage map.")
                attractions.take(6).forEach {
                    appendLine("• **${it.name}** (${it.distanceKm} km) — ${it.conciergeTip}")
                }
            }.trim()
        }

        val availRooms = rooms.count { it.status == "available" && it.cleanliness == "clean" }
        return buildString {
            appendLine("Welcome to **$propName**!")
            if (!verifiedRoomNumber.isNullOrBlank()) appendLine("Assisting guest in **Room $verifiedRoomNumber**.")
            appendLine("• Check-in **$checkIn** · Check-out **$checkOut**")
            appendLine("• Ask me about **dining menu**, **nearby attractions**, **check-in/out times**, or **Wi-Fi**.")
            if (availRooms > 0) appendLine("• We currently have **$availRooms** clean room(s) available for upgrades/extensions.")
        }.trim()
    }

    /** 6. Deterministic Rule-Based OTA Room Mapping Validator (no cloud API). */
    fun auditOtaMappings(
        mappings: List<RoomMappingEntry>,
        rooms: List<RoomEntity>
    ): Map<String, RoomMappingEntry> {
        val knownTypes = rooms.map { it.roomType }.distinct()
        val seenKeys = mutableSetOf<String>()
        return mappings.associate { entry ->
            val internalTokens = entry.internalRoomType.lowercase().split(" ", "-", "_").filter { it.length > 2 }.toSet()
            val externalTokens = entry.externalRoomName.lowercase().split(" ", "-", "_").filter { it.length > 2 }.toSet()
            val overlap = internalTokens.intersect(externalTokens).size
            val union = internalTokens.union(externalTokens).size.coerceAtLeast(1)
            val simPct = ((overlap * 100.0) / union).roundToInt()

            val dupKey = "${entry.channelId}|${entry.externalRoomName.lowercase()}|${entry.ratePlan.lowercase()}"
            val isDuplicate = !seenKeys.add(dupKey)
            val internalExists = knownTypes.isEmpty() || knownTypes.any { it.equals(entry.internalRoomType, ignoreCase = true) }

            val confidence = when {
                isDuplicate || !internalExists || !entry.capacityMatch -> (simPct / 2).coerceIn(15, 55)
                simPct >= 50 -> (78 + simPct / 5).coerceIn(80, 98)
                else -> (62 + simPct / 3).coerceIn(58, 79)
            }
            val newStatus = when {
                isDuplicate || !internalExists || !entry.capacityMatch -> "Conflict"
                confidence >= 78 -> "Approved"
                else -> "Pending"
            }
            val reason = when {
                isDuplicate -> "Duplicate mapping detected on ${entry.channelName} for same room & rate plan."
                !internalExists -> "Internal room type '${entry.internalRoomType}' not found in live Room DB."
                !entry.capacityMatch -> "Guest capacity mismatch between internal room and OTA listing."
                newStatus == "Approved" -> "Local audit verified room-type token match ($simPct%) & capacity parity."
                else -> "Partial name match ($simPct%). Verify manually before live distribution."
            }
            entry.id to entry.copy(confidencePct = confidence, status = newStatus, aiNote = reason)
        }
    }

    /** 7. Real-State OTA Channel Health Diagnostic Report (no cloud API). */
    fun diagnoseChannelHealth(
        connector: OtaChannelConnector,
        recentEvents: List<SyncQueueEvent>
    ): String = buildString {
        appendLine("**Local Channel Diagnostic — ${connector.name}**")
        appendLine("• Adapter: **${if (connector.isSandboxAdapter) "Sandbox (Not Live Commercial)" else "Live"}** · Category: ${connector.category}")
        appendLine("• Health: **${connector.health.label}** · Queue Depth: **${connector.queueDepth}**")
        appendLine("• Commercials: Comm ${connector.commissionPct}% · Markup ${connector.markupPct}% · Promo ${connector.promoDiscountPct}%")
        if (connector.diagnosticNote.isNotBlank()) appendLine("• Current Note: ${connector.diagnosticNote}")
        appendLine()
        appendLine("**Recommended Action**")
        when (connector.health) {
            ConnectorHealth.AUTH_EXPIRED -> appendLine("• Tap **Refresh Auth** to rotate sandbox credentials, then re-sync ARI.")
            ConnectorHealth.MAPPING_CONFLICT -> appendLine("• Run **AI Mapping Audit** and resolve conflicted room/rate-plan pairs.")
            ConnectorHealth.RATE_LIMITED -> appendLine("• Wait for backoff window or reduce bulk rate push frequency.")
            ConnectorHealth.AUTO_RETRY -> appendLine("• Run **Self-Heal Cycle** to retry queued idempotent outbox events.")
            ConnectorHealth.PAUSED -> appendLine("• Channel is paused by staff. Unpause only when rates & inventory are verified.")
            ConnectorHealth.SYNCHRONIZED -> appendLine("• Healthy in sandbox simulation. Commercial activation requires live partner API approval.")
        }
        val failed = recentEvents.filter { it.status == "Dead Letter" || it.status == "Retrying" }
        if (failed.isNotEmpty()) {
            appendLine()
            appendLine("**Recent Outbox Issues (${failed.size})**")
            failed.take(4).forEach { ev ->
                appendLine("• `${ev.eventType}` (${ev.status}, attempt ${ev.attempts}): ${ev.summary}")
            }
        }
    }.trim()

    /** 8. Offline Multilingual Channel Ops Command Parser (English + Hindi/Hinglish + Gujarati keywords). */
    fun interpretMultilingualOpsCommand(
        rawText: String,
        roomTypes: List<String>,
        channelNames: List<String>
    ): OpsCommandPreview {
        val text = rawText.trim()
        val lower = text.lowercase()
        val isHinglish = listOf("badhao", "ghatao", "band", "karo", "chalu", "khholo", "kamra", "rate badhao", "sabhi", "dekho", "kholo").any { lower.contains(it) }
        val lang = if (isHinglish) "Hindi/Hinglish" else "English"

        val matchedType = roomTypes.firstOrNull { lower.contains(it.lowercase()) } ?: "All"
        val matchedChannel = channelNames.firstOrNull { lower.contains(it.lowercase()) } ?: ""
        val pctRegex = Regex("""([+-]?\d{1,2}(?:\.\d+)?)\s*%?""")
        val daysRegex = Regex("""(\d{1,2})\s*(?:day|days|din|d)\b""", RegexOption.IGNORE_CASE)
        val days = daysRegex.find(text)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 30) ?: 1

        return when {
            lower.contains("stop sell") || lower.contains("stop-sell") || lower.contains("band karo") || lower.contains("close sell") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "STOP_SELL",
                    title = "Stop-Sell · $matchedType",
                    summary = "Places stop-sell on $matchedType for next $days day(s) inside sandbox calendar.",
                    roomType = matchedType,
                    daysCount = days,
                    requiresConfirmation = true
                )
            lower.contains("open sell") || lower.contains("reopen") || lower.contains("chalu") || lower.contains("kholo") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "OPEN_SELL",
                    title = "Re-Open Sell · $matchedType",
                    summary = "Lifts stop-sell on $matchedType for next $days day(s).",
                    roomType = matchedType,
                    daysCount = days,
                    requiresConfirmation = true
                )
            lower.contains("undo") || lower.contains("revert") || lower.contains("wapas") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "UNDO_RATE",
                    title = "Undo Last Rate Change",
                    summary = "Restores previous cell rates from channel history stack.",
                    requiresConfirmation = true
                )
            lower.contains("diagnos") || lower.contains("health") || lower.contains("check") && matchedChannel.isNotEmpty() ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "DIAGNOSE_CHANNEL",
                    title = "Diagnose ${matchedChannel.ifBlank { "Channel" }}",
                    summary = "Generates local health & outbox diagnostic report.",
                    targetChannelName = matchedChannel,
                    requiresConfirmation = false
                )
            lower.contains("profit") || lower.contains("commission") || lower.contains("net revenue") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "PROFIT_REPORT",
                    title = "Channel Profitability Report",
                    summary = "Summarizes effective net margin across connected channels.",
                    requiresConfirmation = false
                )
            lower.contains("reconcil") || lower.contains("settlement") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "RECONCILE",
                    title = "Settlement Reconciliation Summary",
                    summary = "Checks matched vs discrepant OTA settlement lines.",
                    requiresConfirmation = false
                )
            lower.contains("arrival") ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "ARRIVALS_REPORT",
                    title = "Today's Arrivals Report",
                    summary = "Reads today's arriving reservations from local DB.",
                    requiresConfirmation = false
                )
            (lower.contains("rate") || lower.contains("price") || lower.contains("tarif")) && pctRegex.containsMatchIn(text) -> {
                val rawPct = pctRegex.find(text)?.groupValues?.get(1)?.toDoubleOrNull() ?: 5.0
                val isDown = lower.contains("drop") || lower.contains("lower") || lower.contains("cut") || lower.contains("decrease") || lower.contains("ghatao") || lower.contains("kam")
                val delta = (if (isDown && rawPct > 0) -rawPct else rawPct).coerceIn(-25.0, 40.0)
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "RATE_ADJUST",
                    title = "Rate Shift ${if (delta >= 0) "+" else ""}${delta.roundToInt()}% · $matchedType",
                    summary = "Adjusts $matchedType rates by ${if (delta >= 0) "+" else ""}${delta.roundToInt()}% for $days day(s).",
                    roomType = matchedType,
                    daysCount = days,
                    rateDeltaPct = delta,
                    requiresConfirmation = true
                )
            }
            else ->
                OpsCommandPreview(
                    originalCommand = text,
                    detectedLanguage = lang,
                    actionType = "INFO",
                    title = "Offline Ops Help",
                    summary = "Try: 'increase Heritage King rates 10% for 3 days', 'stop sell 2 days', 'rate badhao 5%', 'diagnose Booking.com', or 'profit report'.",
                    requiresConfirmation = false
                )
        }
    }

    /** 9. Offline WhatsApp Hub AI Fallback (mode-scoped owner vs privacy-isolated guest). */
    fun answerWhatsAppQuestion(
        isOwnerVerified: Boolean,
        prompt: String,
        todayIso: String,
        property: PropertyConfigEntity?,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        invoices: List<InvoiceEntity>,
        hkTasks: List<HousekeepingTaskEntity>,
        maintTickets: List<MaintenanceTicketEntity>,
        diningOrders: List<DiningOrderEntity>,
        menuItems: List<MenuItemEntity>,
        attractions: List<NearbyAttractionEntity>,
        channelState: ChannelManagerState,
        insights: List<AiInsightEntity>,
        roomNumberHint: String? = null
    ): String {
        return if (isOwnerVerified) {
            val proposal = GemmaLocalOpsRouter.parseNaturalLanguage(prompt)
            val resolved = if (proposal is LocalOpsActionProposal.None) LocalOpsActionProposal.QueryBriefing else proposal
            GemmaLocalOpsRouter.executeReadQuery(
                proposal = resolved,
                propertyName = property?.propertyName ?: "Horizon Grand Heritage Hotel",
                todayIso = todayIso,
                rooms = rooms,
                reservations = reservations,
                invoices = invoices,
                hkTasks = hkTasks,
                maintTickets = maintTickets,
                diningOrders = diningOrders,
                channelState = channelState,
                insights = insights
            ).replace("**", "*")
        } else {
            answerConciergeQuestion(
                question = prompt,
                property = property,
                rooms = rooms,
                menuItems = menuItems,
                attractions = attractions,
                verifiedRoomNumber = roomNumberHint
            ).replace("**", "*")
        }
    }

    private fun roundTo50(value: Double): Double =
        (abs(value) / 50.0).roundToInt() * 50.0 * (if (value < 0) -1.0 else 1.0)
}
