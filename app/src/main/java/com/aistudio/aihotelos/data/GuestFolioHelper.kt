package com.aistudio.aihotelos.data

import java.math.BigDecimal
import java.math.RoundingMode

enum class FolioLineCategory(val id: String, val label: String) {
    ROOM("room", "Room Charges"),
    DINING("dining", "Restaurant & Dining"),
    OTHER("other", "Other Services")
}

enum class PaymentMethodOption(val id: String, val label: String, val subtitle: String) {
    UPI("upi", "UPI Instant Pay", "GPay, PhonePe, Paytm or BHIM"),
    CARD("card", "Credit / Debit Card", "Visa, Mastercard, RuPay"),
    BANK("bank_transfer", "Net Banking / NEFT", "Instant bank settlement"),
    CASH("cash", "Pay at Front Desk", "Record cash settlement at desk")
}

data class GuestFolioLine(
    val invoice: InvoiceEntity,
    val category: FolioLineCategory,
    val roomNumber: String?
)

data class GuestFolioSummary(
    val guestName: String,
    val roomNumber: String?,
    val roomType: String?,
    val checkIn: String?,
    val checkOut: String?,
    val nights: Int?,
    val roomChargesTotal: Double,
    val diningChargesTotal: Double,
    val otherChargesTotal: Double,
    val subtotalBase: Double,
    val totalGst: Double,
    val grandTotal: Double,
    val paidTotal: Double,
    val balanceDue: Double,
    val openInvoiceCount: Int,
    val paidInvoiceCount: Int,
    val lines: List<GuestFolioLine>,
    val openInvoices: List<InvoiceEntity>
)

/**
 * Pure-Kotlin helper for building consolidated real-time guest folios,
 * classifying room/restaurant/other charges, computing exact INR GST totals,
 * and generating shareable digital receipts.
 */
object GuestFolioHelper {

    private val roomNumberRegex = Regex("""\bRoom\s+([A-Za-z0-9-]+)\b""", RegexOption.IGNORE_CASE)

    fun classifyInvoice(invoice: InvoiceEntity): FolioLineCategory {
        val desc = invoice.description.lowercase()
        val num = invoice.invoiceNumber.uppercase()
        return when {
            num.startsWith("FNB") || desc.contains("dining") || desc.contains("restaurant") || desc.contains("kot") || desc.contains("room service") ->
                FolioLineCategory.DINING
            !invoice.reservationId.isNullOrBlank() || desc.contains("stay") || desc.contains("night") || desc.contains("extension") || desc.contains("tariff") ->
                FolioLineCategory.ROOM
            else -> FolioLineCategory.OTHER
        }
    }

    fun extractRoomNumber(description: String): String? =
        roomNumberRegex.find(description)?.groupValues?.get(1)

    fun paymentMethodLabel(methodId: String): String =
        PaymentMethodOption.entries.firstOrNull { it.id.equals(methodId, ignoreCase = true) }?.label
            ?: methodId.replace('_', ' ').uppercase()

    fun buildGuestFolio(
        room: RoomEntity?,
        guest: GuestEntity?,
        invoices: List<InvoiceEntity>,
        reservations: List<ReservationEntity>,
        guestNameOverride: String? = null
    ): GuestFolioSummary {
        val resolvedName = guestNameOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: guest?.fullName?.trim()?.takeIf { it.isNotEmpty() }
            ?: room?.activeGuestName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "In-House Guest"

        val matchingReservations = reservations.filter { res ->
            res.status != "cancelled" && (
                (room != null && res.roomNumber == room.number && (res.status == "checked_in" || res.guestName.equals(resolvedName, ignoreCase = true))) ||
                    res.guestName.equals(resolvedName, ignoreCase = true)
                )
        }.sortedByDescending { it.createdAt }

        val activeReservation = matchingReservations.firstOrNull { it.status == "checked_in" }
            ?: matchingReservations.firstOrNull()
        val resIds = matchingReservations.map { it.id }.toSet()

        val activeInvoices = invoices.filter { inv ->
            val st = inv.status.lowercase()
            if (st == "void" || st == "refunded") return@filter false
            val matchesRes = !inv.reservationId.isNullOrBlank() && inv.reservationId in resIds
            val matchesName = inv.guestName.equals(resolvedName, ignoreCase = true)
            val matchesRoom = room != null && extractRoomNumber(inv.description)?.equals(room.number, ignoreCase = true) == true
            matchesRes || matchesName || (matchesRoom && matchesName)
        }.sortedWith(
            compareBy<InvoiceEntity> { it.status != "open" }
                .thenByDescending { it.createdAt }
        )

        val lines = activeInvoices.map { inv ->
            GuestFolioLine(
                invoice = inv,
                category = classifyInvoice(inv),
                roomNumber = extractRoomNumber(inv.description) ?: room?.number ?: activeReservation?.roomNumber
            )
        }

        var roomTotal = BigDecimal.ZERO
        var diningTotal = BigDecimal.ZERO
        var otherTotal = BigDecimal.ZERO
        var subtotalBase = BigDecimal.ZERO
        var totalGst = BigDecimal.ZERO
        var grandTotal = BigDecimal.ZERO
        var paidTotal = BigDecimal.ZERO
        var balanceDue = BigDecimal.ZERO

        lines.forEach { line ->
            val inv = line.invoice
            val amt = bd(inv.totalAmount)
            val base = bd(inv.baseAmount)
            val tax = bd(inv.gstAmount)
            when (line.category) {
                FolioLineCategory.ROOM -> roomTotal = roomTotal.add(amt)
                FolioLineCategory.DINING -> diningTotal = diningTotal.add(amt)
                FolioLineCategory.OTHER -> otherTotal = otherTotal.add(amt)
            }
            subtotalBase = subtotalBase.add(base)
            totalGst = totalGst.add(tax)
            grandTotal = grandTotal.add(amt)
            if (inv.status.equals("paid", ignoreCase = true)) {
                paidTotal = paidTotal.add(amt)
            } else if (inv.status.equals("open", ignoreCase = true)) {
                balanceDue = balanceDue.add(amt)
            }
        }

        val openInvoices = activeInvoices.filter { it.status.equals("open", ignoreCase = true) }
        val paidCount = activeInvoices.count { it.status.equals("paid", ignoreCase = true) }

        return GuestFolioSummary(
            guestName = resolvedName,
            roomNumber = room?.number ?: activeReservation?.roomNumber,
            roomType = room?.roomType ?: activeReservation?.roomType,
            checkIn = activeReservation?.checkIn,
            checkOut = activeReservation?.checkOut,
            nights = null,
            roomChargesTotal = round2(roomTotal),
            diningChargesTotal = round2(diningTotal),
            otherChargesTotal = round2(otherTotal),
            subtotalBase = round2(subtotalBase),
            totalGst = round2(totalGst),
            grandTotal = round2(grandTotal),
            paidTotal = round2(paidTotal),
            balanceDue = round2(balanceDue),
            openInvoiceCount = openInvoices.size,
            paidInvoiceCount = paidCount,
            lines = lines,
            openInvoices = openInvoices
        )
    }

    fun resolveAllActiveFolios(
        rooms: List<RoomEntity>,
        guests: List<GuestEntity>,
        invoices: List<InvoiceEntity>,
        reservations: List<ReservationEntity>
    ): List<GuestFolioSummary> {
        val occupiedRooms = rooms.filter { it.status == "occupied" }
        val built = occupiedRooms.map { rm ->
            val guest = rm.activeGuestName?.let { name ->
                guests.firstOrNull { it.fullName.equals(name, ignoreCase = true) }
            }
            buildGuestFolio(
                room = rm,
                guest = guest,
                invoices = invoices,
                reservations = reservations
            )
        }
        return built.sortedWith(
            compareByDescending<GuestFolioSummary> { it.balanceDue > 0.0 }
                .thenByDescending { it.balanceDue }
                .thenBy { it.roomNumber.orEmpty() }
        )
    }

    fun buildShareableReceiptText(
        folio: GuestFolioSummary,
        property: PropertyConfigEntity?,
        formatAmount: (Double) -> String
    ): String = buildString {
        appendLine(property?.propertyName ?: "Horizon Grand Heritage Hotel")
        if (!property?.address.isNullOrBlank()) appendLine(property?.address)
        if (!property?.gstNumber.isNullOrBlank()) appendLine("GSTIN: ${property?.gstNumber}")
        if (!property?.phone.isNullOrBlank()) appendLine("Front Desk: ${property?.phone}")
        appendLine("────────────────────────────")
        appendLine("Guest Folio: ${folio.guestName}")
        if (!folio.roomNumber.isNullOrBlank()) {
            appendLine("Room: ${folio.roomNumber}${folio.roomType?.let { " ($it)" }.orEmpty()}")
        }
        if (!folio.checkIn.isNullOrBlank() && !folio.checkOut.isNullOrBlank()) {
            appendLine("Stay: ${folio.checkIn} to ${folio.checkOut}")
        }
        appendLine("────────────────────────────")
        if (folio.lines.isEmpty()) {
            appendLine("No posted charges yet.")
        } else {
            folio.lines.forEach { line ->
                val inv = line.invoice
                val statusTag = if (inv.status == "paid") "PAID (${paymentMethodLabel(inv.paymentMethod)})" else "DUE"
                appendLine("${inv.invoiceNumber} · ${line.category.label} [$statusTag]")
                appendLine("  ${inv.description}")
                appendLine("  Base ${formatAmount(inv.baseAmount)} + ${inv.gstPercent}% GST (${formatAmount(inv.gstAmount)}) = ${formatAmount(inv.totalAmount)}")
            }
        }
        appendLine("────────────────────────────")
        appendLine("Subtotal (Excl. GST): ${formatAmount(folio.subtotalBase)}")
        appendLine("Total GST: ${formatAmount(folio.totalGst)}")
        appendLine("Grand Total: ${formatAmount(folio.grandTotal)}")
        appendLine("Paid: ${formatAmount(folio.paidTotal)}")
        appendLine("Balance Due: ${formatAmount(folio.balanceDue)}")
    }.trim()

    private fun bd(value: Double): BigDecimal =
        BigDecimal.valueOf(value.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)

    private fun round2(value: BigDecimal): Double =
        value.setScale(2, RoundingMode.HALF_UP).toDouble()
}
