package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.isValidIsoDate
import com.aistudio.aihotelos.util.nightsBetween

/**
 * Pure-Kotlin local operations router for the AI Manager (Gemma 3 270M + Hybrid engine).
 * Zero Android SDK or org.json dependencies so every parser rule is directly JVM unit-testable.
 */
object GemmaLocalOpsRouter {

    const val MIN_RATE_SHIFT_PCT = -25f
    const val MAX_RATE_SHIFT_PCT = 40f

    private val BOOKING_REGEX = Regex(
        """^(?:book|reserve|new\s+booking(?:\s+for)?)\s+(.+?)\s+(?:rm|room\s*)?(\d{2,4})\s+(\d{4}-\d{2}-\d{2})\s+(?:to\s+)?(\d{4}-\d{2}-\d{2})$""",
        RegexOption.IGNORE_CASE
    )
    private val CHECK_IN_REGEX = Regex(
        """^(?:check[\s-]?in)\s+(?:rm|room\s*)?(\d{2,4})$""",
        RegexOption.IGNORE_CASE
    )
    private val CHECK_OUT_REGEX = Regex(
        """^(?:check[\s-]?out)\s+(?:rm|room\s*)?(\d{2,4})$""",
        RegexOption.IGNORE_CASE
    )
    private val CLEAN_REGEX = Regex(
        """^(?:mark\s+)?(?:clean|ready|cleaned)\s+(?:rm|room\s*)?(\d{2,4})$|^(?:mark\s+)?(?:rm|room\s*)?(\d{2,4})\s+(?:as\s+)?(?:clean|ready|cleaned)$""",
        RegexOption.IGNORE_CASE
    )
    private val HK_TASK_REGEX = Regex(
        """^(?:hk|housekeeping|assign\s+housekeeping|turnover)\s+(?:rm|room\s*)?(\d{2,4})\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val TICKET_REGEX = Regex(
        """^(?:ticket|maint|maintenance|report\s+issue|fix)\s+(?:rm|room\s*)?(\d{2,4})\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val RATE_SHIFT_REGEX = Regex(
        """^(?:shift|adjust|change|increase|raise|bump|decrease|lower|drop|cut)\s+(?:all\s+)?(?:room\s+)?rates?(?:\s+by)?\s*([+-]?\d{1,2}(?:\.\d+)?)\s*%?$""",
        RegexOption.IGNORE_CASE
    )

    private val JSON_BLOCK_REGEX = Regex("""```(?:json)?\s*(\{[\s\S]*?\})\s*```""", RegexOption.IGNORE_CASE)
    private val INLINE_JSON_REGEX = Regex("""(\{[^{}]*"action"\s*:[^{}]*\})""")
    private val JSON_FIELD_REGEX = Regex(""""([a-zA-Z_]+)"\s*:\s*(?:"((?:\\.|[^"\\])*)"|(-?\d+(?:\.\d+)?)|(true|false))""")

    private val STRATEGIC_KEYWORDS = listOf(
        "strategy", "predict", "forecast", "draft", "write a", "compose",
        "why", "compare", "market", "competitor", "email", "message for",
        "welcome note", "itinerary", "recommend", "analyze", "optimiz",
        "revpar", "adr trend", "weekend pricing", "explain"
    )

    /** Maps a natural-language command into a deterministic [LocalOpsActionProposal]. */
    fun parseNaturalLanguage(rawInput: String): LocalOpsActionProposal {
        val text = rawInput.trim()
        if (text.isEmpty()) return LocalOpsActionProposal.Help
        val lower = text.lowercase()

        // 1. Booking creation
        BOOKING_REGEX.matchEntire(text)?.let { m ->
            val guest = m.groupValues[1].trim()
            val roomNo = m.groupValues[2].trim()
            val checkIn = m.groupValues[3].trim()
            val checkOut = m.groupValues[4].trim()
            if (guest.length >= 2 && isValidIsoDate(checkIn) && isValidIsoDate(checkOut) && checkOut > checkIn) {
                return LocalOpsActionProposal.BookRoom(guest, roomNo, checkIn, checkOut)
            }
        }

        // 2. Front-desk check-in / check-out
        CHECK_IN_REGEX.matchEntire(text)?.let { m ->
            return LocalOpsActionProposal.CheckInRoom(m.groupValues[1].trim())
        }
        CHECK_OUT_REGEX.matchEntire(text)?.let { m ->
            return LocalOpsActionProposal.CheckOutRoom(m.groupValues[1].trim())
        }

        // 3. Mark room clean
        CLEAN_REGEX.matchEntire(text)?.let { m ->
            val roomNo = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
            if (roomNo.isNotBlank()) return LocalOpsActionProposal.MarkRoomClean(roomNo)
        }

        // 4. Assign housekeeping task
        HK_TASK_REGEX.matchEntire(text)?.let { m ->
            val roomNo = m.groupValues[1].trim()
            val rawDetail = m.groupValues[2].trim()
            if (rawDetail.length >= 2 && !isPureQueryPhrase(lower)) {
                val priority = extractPriority(rawDetail)
                val taskType = when {
                    rawDetail.contains("deep", ignoreCase = true) -> "Deep Clean"
                    rawDetail.contains("turn", ignoreCase = true) -> "Turnover"
                    rawDetail.contains("inspect", ignoreCase = true) -> "Inspection"
                    rawDetail.contains("turndown", ignoreCase = true) -> "Turndown"
                    else -> "Refresh"
                }
                return LocalOpsActionProposal.CreateHousekeepingTask(roomNo, taskType, priority, rawDetail)
            }
        }

        // 5. Maintenance ticket
        TICKET_REGEX.matchEntire(text)?.let { m ->
            val roomNo = m.groupValues[1].trim()
            val issue = m.groupValues[2].trim()
            if (issue.length >= 2) {
                val priority = extractPriority(issue)
                val holdRoom = issue.contains("hold", ignoreCase = true) ||
                    issue.contains("oos", ignoreCase = true) ||
                    issue.contains("out of service", ignoreCase = true)
                return LocalOpsActionProposal.CreateMaintenanceTicket(roomNo, issue, priority, holdRoom)
            }
        }

        // 6. Bulk room rate adjustment
        RATE_SHIFT_REGEX.matchEntire(text)?.let { m ->
            val rawNum = m.groupValues[1].toFloatOrNull()
            if (rawNum != null && rawNum != 0f) {
                val isDecrease = lower.startsWith("decrease") ||
                    lower.startsWith("lower") ||
                    lower.startsWith("drop") ||
                    lower.startsWith("cut")
                val signed = if (isDecrease && rawNum > 0f) -rawNum else rawNum
                return LocalOpsActionProposal.ShiftRoomRates(clampRateShift(signed))
            }
        }

        // 7. Read-only operational queries
        return when {
            lower in setOf("help", "commands", "ops", "menu", "what can you do", "what can you do?") ->
                LocalOpsActionProposal.Help
            lower.contains("briefing") || lower.contains("today's operations") || lower.contains("daily summary") || lower == "status" ->
                LocalOpsActionProposal.QueryBriefing
            lower.contains("revenue") || lower.contains("collection") || lower.contains("gst") || lower.contains("folio") ->
                LocalOpsActionProposal.QueryRevenue
            lower.contains("arrival") || lower.contains("check-ins today") || lower.contains("checking in") ->
                LocalOpsActionProposal.QueryArrivals
            lower.contains("departure") || lower.contains("check-outs today") || lower.contains("checking out") ->
                LocalOpsActionProposal.QueryDepartures
            lower.contains("housekeeping") || lower.contains("dirty room") || lower.contains("turnovers") ->
                LocalOpsActionProposal.QueryHousekeeping
            lower.contains("maintenance") || lower.contains("open ticket") || lower.contains("repair") ->
                LocalOpsActionProposal.QueryMaintenance
            lower.contains("ota") || lower.contains("channel health") || lower.contains("sync status") || lower.contains("booking.com") ->
                LocalOpsActionProposal.QueryOtaHealth
            lower.contains("room list") || lower.contains("room status") || lower.contains("available room") || lower == "rooms" ->
                LocalOpsActionProposal.QueryRooms
            lower.contains("insight") || lower.contains("alerts") ->
                LocalOpsActionProposal.QueryInsights
            else -> LocalOpsActionProposal.None
        }
    }

    /**
     * Parses a strict flat JSON tool call emitted by an on-device Gemma 3 270M model.
     * Returns null for non-JSON chat replies or malformed / out-of-range payloads.
     */
    fun parseGemmaStructuredJson(rawModelOutput: String): LocalOpsActionProposal? {
        val candidate = JSON_BLOCK_REGEX.find(rawModelOutput)?.groupValues?.get(1)
            ?: INLINE_JSON_REGEX.find(rawModelOutput)?.groupValues?.get(1)
            ?: return null

        val fields = mutableMapOf<String, String>()
        JSON_FIELD_REGEX.findAll(candidate).forEach { m ->
            val key = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty {
                m.groupValues[3].ifEmpty { m.groupValues[4] }
            }.replace("\\\"", "\"").replace("\\\\", "\\").trim()
            fields[key] = value
        }

        val action = fields["action"]?.lowercase()?.replace("-", "_") ?: return null
        val room = fields["room"] ?: fields["room_number"] ?: fields["roomnumber"] ?: ""

        return when (action) {
            "briefing", "status" -> LocalOpsActionProposal.QueryBriefing
            "revenue", "gst" -> LocalOpsActionProposal.QueryRevenue
            "arrivals" -> LocalOpsActionProposal.QueryArrivals
            "departures" -> LocalOpsActionProposal.QueryDepartures
            "housekeeping" -> LocalOpsActionProposal.QueryHousekeeping
            "maintenance" -> LocalOpsActionProposal.QueryMaintenance
            "rooms" -> LocalOpsActionProposal.QueryRooms
            "ota_health", "ota" -> LocalOpsActionProposal.QueryOtaHealth
            "insights" -> LocalOpsActionProposal.QueryInsights
            "check_in", "checkin" -> room.takeIf { isValidRoomNumber(it) }?.let {
                LocalOpsActionProposal.CheckInRoom(it)
            }
            "check_out", "checkout" -> room.takeIf { isValidRoomNumber(it) }?.let {
                LocalOpsActionProposal.CheckOutRoom(it)
            }
            "mark_clean", "clean_room" -> room.takeIf { isValidRoomNumber(it) }?.let {
                LocalOpsActionProposal.MarkRoomClean(it)
            }
            "book_room", "create_booking" -> {
                val guest = fields["guest"] ?: fields["guest_name"] ?: ""
                val checkIn = fields["check_in"] ?: fields["checkin"] ?: ""
                val checkOut = fields["check_out"] ?: fields["checkout"] ?: ""
                if (guest.length >= 2 && isValidRoomNumber(room) && isValidIsoDate(checkIn) && isValidIsoDate(checkOut) && checkOut > checkIn) {
                    LocalOpsActionProposal.BookRoom(guest, room, checkIn, checkOut)
                } else null
            }
            "create_housekeeping_task", "housekeeping_task" -> {
                val note = fields["note"] ?: fields["notes"] ?: "Requested via AI Manager"
                val taskType = fields["task_type"]?.takeIf { it.isNotBlank() } ?: "Refresh"
                val priority = normalizePriority(fields["priority"])
                room.takeIf { isValidRoomNumber(it) }?.let {
                    LocalOpsActionProposal.CreateHousekeepingTask(it, taskType, priority, note)
                }
            }
            "create_maintenance_ticket", "maintenance_ticket" -> {
                val issue = fields["issue"] ?: fields["title"] ?: ""
                val priority = normalizePriority(fields["priority"])
                val holdRoom = fields["hold_room"]?.equals("true", ignoreCase = true) == true
                if (isValidRoomNumber(room) && issue.length >= 2) {
                    LocalOpsActionProposal.CreateMaintenanceTicket(room, issue, priority, holdRoom)
                } else null
            }
            "shift_rates", "adjust_rates" -> {
                val pct = fields["pct"]?.toFloatOrNull() ?: fields["percent"]?.toFloatOrNull()
                if (pct != null && pct != 0f) {
                    LocalOpsActionProposal.ShiftRoomRates(clampRateShift(pct))
                } else null
            }
            else -> null
        }
    }

    /** Clamps bulk rate shift percentages to safe operational guardrails. */
    fun clampRateShift(rawPct: Float): Float = rawPct.coerceIn(MIN_RATE_SHIFT_PCT, MAX_RATE_SHIFT_PCT)

    /** Returns true when a query is open-ended strategy/drafting better suited for Cloud Gemini in Hybrid mode. */
    fun isLikelyStrategicQuery(rawInput: String): Boolean {
        val lower = rawInput.lowercase()
        return STRATEGIC_KEYWORDS.any { lower.contains(it) } || rawInput.length > 140
    }

    /** Returns the StaffRole allow-list for executing a proposal. */
    fun requiredRolesFor(proposal: LocalOpsActionProposal): Set<StaffRole> = when (proposal) {
        is LocalOpsActionProposal.BookRoom,
        is LocalOpsActionProposal.CheckInRoom,
        is LocalOpsActionProposal.CheckOutRoom ->
            setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.RECEPTIONIST)
        is LocalOpsActionProposal.MarkRoomClean,
        is LocalOpsActionProposal.CreateHousekeepingTask ->
            setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.RECEPTIONIST, StaffRole.HOUSEKEEPING)
        is LocalOpsActionProposal.CreateMaintenanceTicket ->
            setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER, StaffRole.MAINTENANCE, StaffRole.HOUSEKEEPING)
        is LocalOpsActionProposal.ShiftRoomRates ->
            setOf(StaffRole.SUPER_ADMIN, StaffRole.HOTEL_OWNER, StaffRole.GENERAL_MANAGER)
        else -> StaffRole.entries.toSet()
    }

    fun roleSummary(roles: Set<StaffRole>): String =
        roles.joinToString(", ") { it.displayLabel }

    /**
     * Compact instruction prompt tuned for Gemma 3 270M (`gemma-3-270m-it`) context limits.
     */
    fun buildGemmaSystemPrompt(compactHotelSnapshot: String): String = """
        You are the on-device AI Manager for AI Hotel OS.
        Keep answers short, factual, and grounded ONLY in the snapshot below. Do not invent bookings or prices.
        When the user asks to perform a hotel operation, respond with a SINGLE JSON object using one of these actions:
        {"action":"briefing"}
        {"action":"revenue"}
        {"action":"arrivals"}
        {"action":"departures"}
        {"action":"housekeeping"}
        {"action":"maintenance"}
        {"action":"rooms"}
        {"action":"ota_health"}
        {"action":"check_in","room":"204"}
        {"action":"check_out","room":"204"}
        {"action":"mark_clean","room":"204"}
        {"action":"book_room","guest":"Full Name","room":"204","check_in":"YYYY-MM-DD","check_out":"YYYY-MM-DD"}
        {"action":"create_housekeeping_task","room":"204","task_type":"Deep Clean","priority":"High","note":"details"}
        {"action":"create_maintenance_ticket","room":"204","issue":"AC leaking","priority":"Urgent","hold_room":true}
        {"action":"shift_rates","pct":10}

        SNAPSHOT:
        ${compactHotelSnapshot.take(1800)}
    """.trimIndent()

    /** Executes read-only queries against live hotel snapshots with exact BigDecimal GST math. */
    fun executeReadQuery(
        proposal: LocalOpsActionProposal,
        propertyName: String,
        todayIso: String,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        invoices: List<InvoiceEntity>,
        hkTasks: List<HousekeepingTaskEntity>,
        maintTickets: List<MaintenanceTicketEntity>,
        diningOrders: List<DiningOrderEntity>,
        channelState: ChannelManagerState,
        insights: List<AiInsightEntity>
    ): String = when (proposal) {
        LocalOpsActionProposal.QueryBriefing -> WhatsAppBotEngine.buildOwnerDailyBriefing(
            propertyName = propertyName,
            todayIso = todayIso,
            rooms = rooms,
            reservations = reservations,
            invoices = invoices,
            hkTasks = hkTasks,
            maintTickets = maintTickets,
            diningOrders = diningOrders,
            channelState = channelState,
            insights = insights
        ).replace("*", "**")

        LocalOpsActionProposal.QueryRevenue -> {
            val paid = invoices.filter { it.status == "paid" }
            val open = invoices.filter { it.status == "open" }
            val refunded = invoices.filter { it.status == "refunded" }
            val totalTax = paid.sumOf { it.gstAmount }
            val totalBase = paid.sumOf { it.baseAmount }
            val totalCollected = paid.sumOf { it.totalAmount }
            buildString {
                appendLine("**Revenue & GST Ledger ($todayIso)**")
                appendLine("• Collected (Paid): **${formatInrExact(totalCollected)}** (${paid.size} folio(s))")
                appendLine("• Taxable Base: ${formatInrExact(totalBase)} · GST Collected: ${formatInrExact(totalTax)}")
                appendLine("• Open Folios: **${formatInrExact(open.sumOf { it.totalAmount })}** (${open.size} pending)")
                if (refunded.isNotEmpty()) {
                    appendLine("• Refunded: ${formatInrExact(refunded.sumOf { it.totalAmount })} (${refunded.size})")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryArrivals -> {
            val arrivals = reservations.filter { it.checkIn == todayIso && it.status != "cancelled" }
            buildString {
                appendLine("**Today's Arrivals ($todayIso) — ${arrivals.size}**")
                if (arrivals.isEmpty()) appendLine("• No arrivals scheduled today.")
                arrivals.forEach { r ->
                    appendLine("• Rm ${r.roomNumber} · **${r.guestName}** (${r.reference}) · ${r.status.replace('_', ' ')}")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryDepartures -> {
            val deps = reservations.filter { it.checkOut == todayIso && it.status != "cancelled" }
            buildString {
                appendLine("**Today's Departures ($todayIso) — ${deps.size}**")
                if (deps.isEmpty()) appendLine("• No departures scheduled today.")
                deps.forEach { r ->
                    appendLine("• Rm ${r.roomNumber} · **${r.guestName}** (${r.reference}) · ${r.status.replace('_', ' ')}")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryHousekeeping -> {
            val active = hkTasks.filter { it.status == "Pending" || it.status == "In Progress" }
            val dirtyRooms = rooms.filter { it.cleanliness != "clean" }
            buildString {
                appendLine("**Housekeeping Queue — ${active.size} active task(s)**")
                appendLine("• Rooms needing cleaning/inspection: ${dirtyRooms.joinToString(", ") { "Rm ${it.number}" }.ifBlank { "None" }}")
                active.take(10).forEach { t ->
                    appendLine("• Rm ${t.roomNumber} · **${t.taskType}** (${t.priority}) · ${t.status} · ${t.assignee}")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryMaintenance -> {
            val open = maintTickets.filter { it.status != "Resolved" }
            buildString {
                appendLine("**Maintenance Tickets — ${open.size} open**")
                if (open.isEmpty()) appendLine("• No open maintenance issues.")
                open.take(10).forEach { t ->
                    appendLine("• Rm ${t.roomNumber} · **${t.title}** (${t.priority}) · ${t.status}")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryRooms -> {
            val occ = rooms.count { it.status == "occupied" }
            val avail = rooms.count { it.status == "available" }
            val maint = rooms.count { it.status == "maintenance" || it.status == "out_of_service" }
            buildString {
                appendLine("**Room Inventory (${rooms.size} total)**")
                appendLine("• Occupied: **$occ** · Available: **$avail** · Maintenance/OOS: **$maint**")
                rooms.sortedBy { it.number }.forEach { rm ->
                    appendLine("• Rm ${rm.number} (${rm.roomType}) · ${rm.status} / ${rm.cleanliness} · ${formatInr(rm.nightlyRate)}")
                }
            }.trim()
        }

        LocalOpsActionProposal.QueryOtaHealth -> {
            val synced = channelState.connectors.count { it.health == ConnectorHealth.SYNCHRONIZED }
            val paused = channelState.connectors.count { it.health == ConnectorHealth.PAUSED }
            val degraded = channelState.connectors.filter {
                it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED
            }
            buildString {
                appendLine("**OTA Channel Health (Sandbox Connectors)**")
                appendLine("• Synchronized: **$synced** · Paused: **$paused** · Needs Attention: **${degraded.size}**")
                degraded.take(8).forEach { c ->
                    appendLine("• ${c.name}: **${c.health.name.replace('_', ' ')}**")
                }
                appendLine("• Note: Commercial live OTA connections require partner API credentials.")
            }.trim()
        }

        LocalOpsActionProposal.QueryInsights -> buildString {
            appendLine("**Active AI Insights (${insights.size})**")
            if (insights.isEmpty()) appendLine("• No insights saved yet. Tap Refresh on Home Dashboard.")
            insights.take(6).forEach { ins ->
                appendLine("• **${ins.title}** (${ins.category}): ${ins.body}")
            }
        }.trim()

        else -> opsHelpMarkdown()
    }

    /** Formats a preview summary + impact line for a mutating [LocalOpsActionProposal]. */
    fun describeBookingImpact(room: RoomEntity?, checkInIso: String, checkOutIso: String): String {
        val nights = nightsBetween(checkInIso, checkOutIso)
        if (room == null) return "Room not found in current inventory."
        val gst = calculateHospitalityGst(room.nightlyRate, nights)
        return "$nights night(s) · Base ${formatInrExact(gst.baseAmount)} + ${gst.taxRatePercent}% GST (${formatInrExact(gst.taxAmount)}) = **${formatInrExact(gst.totalWithTax)}**"
    }

    fun opsHelpMarkdown(): String = """
        **Gemma 3 270M Local Ops Commands**
        All write actions show a **Confirm / Cancel** preview card and obey your active staff role.

        **Instant Read Queries (Offline)**
        • `status` / `daily briefing`
        • `revenue` / `gst summary`
        • `arrivals` / `departures`
        • `housekeeping` / `maintenance`
        • `rooms` / `ota health` / `insights`

        **Guided Write Operations (Preview Required)**
        • `book Priya Sharma 204 2026-12-25 2026-12-27`
        • `check in 204` / `check out 204`
        • `clean 204`
        • `hk 203 deep clean high extra towels`
        • `ticket 301 AC leaking urgent hold`
        • `increase rates by 10%` / `drop rates 5%`
    """.trimIndent()

    private fun isPureQueryPhrase(lower: String): Boolean =
        lower.endsWith("?") || lower.contains("queue") || lower.contains("list") || lower.contains("status")

    private fun extractPriority(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("urgent") || lower.contains("critical") || lower.contains("emergency") -> "Urgent"
            lower.contains("high") || lower.contains("vip") || lower.contains("asap") -> "High"
            else -> "Normal"
        }
    }

    private fun normalizePriority(raw: String?): String = when (raw?.lowercase()) {
        "urgent", "critical" -> "Urgent"
        "high" -> "High"
        else -> "Normal"
    }

    private fun isValidRoomNumber(raw: String): Boolean =
        raw.length in 2..4 && raw.all { it.isDigit() }
}
