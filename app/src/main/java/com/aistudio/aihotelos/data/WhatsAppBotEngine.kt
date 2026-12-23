package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.isValidIsoDate
import com.aistudio.aihotelos.util.nightsBetween
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Parsed WhatsApp chat intent routed cleanly by [WhatsAppBotEngine].
 * Pure Kotlin (zero Android SDK dependency) for fast JVM unit testing.
 */
sealed interface WhatsAppIntent {
    // Owner / Staff intents
    data object Help : WhatsAppIntent
    data object StatusBriefing : WhatsAppIntent
    data object RevenueReport : WhatsAppIntent
    data object ArrivalsReport : WhatsAppIntent
    data object DeparturesReport : WhatsAppIntent
    data object HousekeepingReport : WhatsAppIntent
    data object MaintenanceReport : WhatsAppIntent
    data object RoomsReport : WhatsAppIntent
    data object OtaHealthReport : WhatsAppIntent
    data object InsightsReport : WhatsAppIntent
    data class MarkRoomClean(val roomNumber: String) : WhatsAppIntent
    data class CreateMaintTicket(val roomNumber: String, val issue: String) : WhatsAppIntent
    data class BookRoom(
        val guestName: String,
        val roomNumber: String,
        val checkInIso: String,
        val checkOutIso: String
    ) : WhatsAppIntent

    // Guest intents (privacy-isolated)
    data object GuestHelp : WhatsAppIntent
    data object GuestAvailability : WhatsAppIntent
    data object GuestMenuInfo : WhatsAppIntent
    data class GuestWifiInfo(val roomNumber: String?) : WhatsAppIntent
    data class GuestHousekeepingRequest(val roomNumber: String, val note: String) : WhatsAppIntent
    data class GuestBookingLookup(val referenceOrHint: String) : WhatsAppIntent
    data class GuestPrivacyDenied(val topic: String) : WhatsAppIntent

    // Natural-language fallback (routed to live Gemini with mode-scoped snapshot)
    data class AskGemini(val prompt: String) : WhatsAppIntent
}

object WhatsAppBotEngine {

    private val OWNER_BOOKING_REGEX = Regex(
        """^(?:book|reserve)\s+(.+?)\s+(\d{2,4})\s+(\d{4}-\d{2}-\d{2})\s+(\d{4}-\d{2}-\d{2})$""",
        RegexOption.IGNORE_CASE
    )
    private val CLEAN_ROOM_REGEX = Regex("""^(?:clean|ready|cleaned)\s+(?:rm|room\s*)?(\d{2,4})$""", RegexOption.IGNORE_CASE)
    private val TICKET_REGEX = Regex("""^(?:ticket|maint|maintenance|fix)\s+(?:rm|room\s*)?(\d{2,4})\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val WIFI_REGEX = Regex("""^(?:wifi|wi-fi|internet|password)(?:\s+(?:rm|room\s*)?(\d{2,4}))?""", RegexOption.IGNORE_CASE)
    private val GUEST_REQ_REGEX = Regex("""^(?:request|need|housekeeping|towels?|water)\s+(?:rm|room\s*)?(\d{2,4})\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val REF_LOOKUP_REGEX = Regex("""^(?:booking|status|my\s+booking)\s+([A-Za-z0-9-]+)$""", RegexOption.IGNORE_CASE)

    private val RESTRICTED_GUEST_KEYWORDS = listOf(
        "revenue", "collection", "folio", "gstin", "tax total", "profit",
        "owner", "briefing", "ota", "channel", "booking.com", "expedia",
        "settlement", "commission", "parity", "maintenance ticket", "other guest",
        "all guests", "guest list", "staff list", "salary", "audit log"
    )

    /** Retains digits only from a phone number string (for E.164 normalization). */
    fun normalizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() }

    /** Validates normalized phone digits are within E.164 operational bounds (8–15 digits). */
    fun isValidPhoneDigits(raw: String): Boolean {
        val digits = normalizePhoneDigits(raw)
        return digits.length in 8..15
    }

    /** Safely encodes a live outbound WhatsApp click-to-chat URL (`https://wa.me/...`). */
    fun buildWhatsAppLaunchUrl(phoneRaw: String, message: String): String {
        val digits = normalizePhoneDigits(phoneRaw)
        val encodedText = URLEncoder.encode(message.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return if (digits.length in 8..15) {
            "https://wa.me/$digits?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }
    }

    /**
     * Checks whether [senderPhone] belongs to an active authorized owner/staff WhatsApp number.
     * Returns null for unrecognized / guest numbers.
     */
    fun resolveAuthorizedContact(config: WhatsAppConfig, senderPhone: String): WhatsAppAuthorizedContact? {
        val target = normalizePhoneDigits(senderPhone)
        if (target.length < 8) return null
        return config.authorizedContacts.firstOrNull {
            it.active && normalizePhoneDigits(it.phoneE164Digits) == target
        }
    }

    fun resolveSenderRole(config: WhatsAppConfig, senderPhone: String): StaffRole? =
        resolveAuthorizedContact(config, senderPhone)?.role

    /** Parses an inbound WhatsApp message strictly within the authorized mode (`owner` vs `guest`). */
    fun parseIntent(rawText: String, isOwnerMode: Boolean): WhatsAppIntent {
        val text = rawText.trim()
        if (text.isEmpty()) return if (isOwnerMode) WhatsAppIntent.Help else WhatsAppIntent.GuestHelp
        val lower = text.lowercase()

        // Both owner & guest support booking syntax with explicit room + ISO dates
        OWNER_BOOKING_REGEX.matchEntire(text)?.let { m ->
            val guestName = m.groupValues[1].trim()
            val roomNo = m.groupValues[2].trim()
            val checkIn = m.groupValues[3].trim()
            val checkOut = m.groupValues[4].trim()
            if (isValidIsoDate(checkIn) && isValidIsoDate(checkOut) && checkOut > checkIn) {
                return WhatsAppIntent.BookRoom(guestName, roomNo, checkIn, checkOut)
            }
        }

        if (!isOwnerMode) {
            // Strict guest privacy gate before routing anywhere (including Gemini!)
            RESTRICTED_GUEST_KEYWORDS.firstOrNull { lower.contains(it) }?.let { kw ->
                return WhatsAppIntent.GuestPrivacyDenied(kw)
            }
            return when {
                lower in setOf("hi", "hello", "hey", "help", "menu help", "commands", "start") ->
                    WhatsAppIntent.GuestHelp
                lower.contains("avail") || lower.contains("room rate") || lower.contains("price") || lower == "rooms" ->
                    WhatsAppIntent.GuestAvailability
                lower.contains("food") || lower.contains("dining") || lower == "menu" || lower.contains("breakfast") ->
                    WhatsAppIntent.GuestMenuInfo
                WIFI_REGEX.containsMatchIn(text) -> {
                    val rm = WIFI_REGEX.find(text)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    WhatsAppIntent.GuestWifiInfo(rm)
                }
                GUEST_REQ_REGEX.matchEntire(text) != null -> {
                    val m = GUEST_REQ_REGEX.matchEntire(text)!!
                    WhatsAppIntent.GuestHousekeepingRequest(m.groupValues[1].trim(), m.groupValues[2].trim())
                }
                REF_LOOKUP_REGEX.matchEntire(text) != null -> {
                    val m = REF_LOOKUP_REGEX.matchEntire(text)!!
                    WhatsAppIntent.GuestBookingLookup(m.groupValues[1].trim())
                }
                else -> WhatsAppIntent.AskGemini(text)
            }
        }

        // Owner / Staff command routing
        CLEAN_ROOM_REGEX.matchEntire(text)?.let {
            return WhatsAppIntent.MarkRoomClean(it.groupValues[1].trim())
        }
        TICKET_REGEX.matchEntire(text)?.let {
            return WhatsAppIntent.CreateMaintTicket(it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        return when {
            lower in setOf("hi", "hello", "help", "commands", "?", "start") -> WhatsAppIntent.Help
            lower.contains("briefing") || lower == "status" || lower.contains("summary") || lower.contains("occupancy") || lower == "kpi" ->
                WhatsAppIntent.StatusBriefing
            lower.contains("revenue") || lower.contains("folio") || lower.contains("gst") || lower.contains("invoice") || lower.contains("collection") ->
                WhatsAppIntent.RevenueReport
            lower.contains("arrival") || lower.contains("check in") || lower.contains("check-in") ->
                WhatsAppIntent.ArrivalsReport
            lower.contains("departure") || lower.contains("check out") || lower.contains("check-out") ->
                WhatsAppIntent.DeparturesReport
            lower.contains("housekeep") || lower == "hk" || lower.contains("dirty") ->
                WhatsAppIntent.HousekeepingReport
            lower.contains("maint") || lower.contains("repair") || lower.contains("ticket") ->
                WhatsAppIntent.MaintenanceReport
            lower == "rooms" || lower.contains("inventory") || lower.contains("available") ->
                WhatsAppIntent.RoomsReport
            lower.contains("ota") || lower.contains("channel") || lower.contains("sync") || lower.contains("booking.com") ->
                WhatsAppIntent.OtaHealthReport
            lower.contains("insight") || lower.contains("ai tip") || lower.contains("advice") ->
                WhatsAppIntent.InsightsReport
            else -> WhatsAppIntent.AskGemini(text)
        }
    }

    fun buildOwnerDailyBriefing(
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
    ): String {
        val total = rooms.size
        val occupied = rooms.count { it.status == "occupied" }
        val available = rooms.count { it.status == "available" }
        val oos = rooms.count { it.status == "maintenance" || it.status == "out_of_service" }
        val occPct = if (total > 0) ((occupied * 100.0) / total).toInt() else 0
        val avgAdr = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 0.0
        val revPar = if (total > 0) (avgAdr * occupied) / total else 0.0

        val paidRev = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
        val openFolio = invoices.filter { it.status == "open" }.sumOf { it.totalAmount }
        val arrivals = reservations.count { it.checkIn == todayIso && it.status != "cancelled" }
        val departures = reservations.count { it.checkOut == todayIso && it.status != "cancelled" }
        val pendingHk = hkTasks.count { it.status == "Pending" || it.status == "In Progress" }
        val openMaint = maintTickets.count { it.status != "Resolved" }
        val activeKot = diningOrders.count { it.status != "Served" }
        val otaAlerts = channelState.connectors.count {
            it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED
        }

        return buildString {
            appendLine("*$propertyName — Executive WhatsApp Briefing ($todayIso)*")
            appendLine("• Occupancy: *$occPct%* ($occupied occ · $available open · $oos OOS / $total total)")
            appendLine("• ADR: ${formatInr(avgAdr)} | RevPAR: ${formatInr(revPar)}")
            appendLine("• Collected: *${formatInr(paidRev)}* | Open Folios: ${formatInr(openFolio)}")
            appendLine("• Front Desk: $arrivals arrival(s) · $departures departure(s)")
            appendLine("• Operations: $pendingHk HK pending · $openMaint maint open · $activeKot active KOT")
            appendLine("• OTA Sandbox Alerts: $otaAlerts channel(s) need attention")
            insights.firstOrNull()?.let {
                appendLine("• Top Insight: ${it.title} — ${it.body}")
            }
        }.trim()
    }

    fun buildBookingConfirmationMessage(
        propertyName: String,
        reservation: ReservationEntity,
        checkInTime: String,
        checkOutTime: String,
        wifiSsid: String
    ): String {
        val nights = nightsBetween(reservation.checkIn, reservation.checkOut)
        val gst = calculateHospitalityGst(reservation.nightlyRate, nights)
        return buildString {
            appendLine("*Booking Confirmation — $propertyName*")
            appendLine("Ref: *${reservation.reference}* (${reservation.status.replace('_', ' ').uppercase()})")
            appendLine("Guest: ${reservation.guestName}")
            appendLine("Room: ${reservation.roomNumber ?: "TBA"} · ${reservation.roomType}")
            appendLine("Dates: ${reservation.checkIn} to ${reservation.checkOut} ($nights night(s))")
            appendLine("Check-in: $checkInTime | Check-out: $checkOutTime")
            appendLine("Tariff Base: ${formatInrExact(gst.baseAmount)}")
            appendLine("GST (${gst.taxRatePercent}%): ${formatInrExact(gst.taxAmount)} (CGST ${formatInrExact(gst.cgstAmount)} + SGST ${formatInrExact(gst.sgstAmount)})")
            appendLine("Total Payable: *${formatInrExact(gst.totalWithTax)}*")
            if (wifiSsid.isNotBlank()) {
                appendLine("Guest Wi-Fi: $wifiSsid (password provided at check-in)")
            }
            append("Reply *help* on WhatsApp anytime for room requests or concierge assistance.")
        }.trim()
    }

    fun buildInvoiceWhatsAppMessage(
        propertyName: String,
        gstin: String,
        invoice: InvoiceEntity
    ): String {
        val gst = calculateHospitalityGst(invoice.baseAmount, 1)
        // Prefer stored invoice values for exactness while keeping exact half split
        val cgst = java.math.BigDecimal.valueOf(invoice.gstAmount)
            .divide(java.math.BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP)
            .toDouble()
        val sgst = java.math.BigDecimal.valueOf(invoice.gstAmount)
            .subtract(java.math.BigDecimal.valueOf(cgst))
            .setScale(2, java.math.RoundingMode.HALF_UP)
            .toDouble()
        return buildString {
            appendLine("*$propertyName — Tax Invoice*")
            if (gstin.isNotBlank()) appendLine("GSTIN: $gstin")
            appendLine("Invoice: *${invoice.invoiceNumber}* (${invoice.status.uppercase()})")
            appendLine("Guest: ${invoice.guestName}")
            appendLine("Details: ${invoice.description}")
            appendLine("Base: ${formatInrExact(invoice.baseAmount)}")
            appendLine("CGST (${invoice.gstPercent / 2.0}%): ${formatInrExact(cgst)}")
            appendLine("SGST (${invoice.gstPercent / 2.0}%): ${formatInrExact(sgst)}")
            appendLine("Total: *${formatInrExact(invoice.totalAmount)}*")
            append("Method: ${invoice.paymentMethod.uppercase()} · Date: ${invoice.createdDate}")
            // Silence unused reference warning cleanly
            if (gst.taxRatePercent < 0) append("")
        }.trim()
    }

    fun ownerHelpText(): String = buildString {
        appendLine("*Owner & Staff WhatsApp Commands*")
        appendLine("• *status* / *occupancy* — Full live briefing")
        appendLine("• *revenue* — Paid, open folios & GST totals")
        appendLine("• *arrivals* / *departures* — Today's desk movements")
        appendLine("• *rooms* — Live inventory & room numbers")
        appendLine("• *housekeeping* / *maintenance* — Pending ops")
        appendLine("• *ota* — Channel Manager sandbox status")
        appendLine("• *insights* — Latest AI executive insights")
        appendLine("• *book <Guest> <RoomNo> <YYYY-MM-DD> <YYYY-MM-DD>*")
        appendLine("• *clean <RoomNo>* — Mark room clean & ready")
        appendLine("• *ticket <RoomNo> <Issue>* — Raise maintenance ticket")
        append("Or send any natural question to ask live Gemini AI!")
    }

    fun guestHelpText(propertyName: String): String = buildString {
        appendLine("*Welcome to $propertyName WhatsApp Concierge*")
        appendLine("• *availability* — Open room types & nightly rates")
        appendLine("• *book <Your Name> <RoomNo> <YYYY-MM-DD> <YYYY-MM-DD>* — Request booking")
        appendLine("• *booking <REF>* — Check your reservation status")
        appendLine("• *menu* — In-room dining dishes & prices")
        appendLine("• *wifi <RoomNo>* — Guest Wi-Fi details")
        appendLine("• *request <RoomNo> <Need>* — Housekeeping request")
        append("Or ask anything about the hotel, dining, or local attractions!")
    }

    fun formatGuestAvailability(rooms: List<RoomEntity>): String {
        val openRooms = rooms.filter { it.status == "available" }
        if (openRooms.isEmpty()) {
            return "Currently all rooms are occupied or under service. Please reply with your desired dates or call Front Desk for waitlist options."
        }
        val grouped = openRooms.groupBy { it.roomType }
        return buildString {
            appendLine("*Available Rooms Right Now*")
            grouped.forEach { (type, list) ->
                val minRate = list.minOf { it.nightlyRate }
                val nums = list.take(4).joinToString(", ") { it.number }
                appendLine("• *$type* — ${list.size} open from ${formatInr(minRate)}/night (Rm $nums)")
            }
            appendLine()
            append("To book via WhatsApp, reply:\n*book Full Name RoomNo YYYY-MM-DD YYYY-MM-DD*")
        }.trim()
    }
}
