package com.aistudio.aihotelos.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AnalyticsWindow(val label: String, val days: Int) {
    SEVEN_DAYS("7D", 7),
    FOURTEEN_DAYS("14D", 14),
    THIRTY_DAYS("30D", 30)
}

data class DailyAnalyticsPoint(
    val isoDate: String,
    val shortLabel: String,
    val revenuePaidInr: Double,
    val revenueOpenInr: Double,
    val occupiedRooms: Int,
    val totalRooms: Int,
    val revParInr: Double
) {
    val totalRevenueInr: Double get() = revenuePaidInr + revenueOpenInr
    val occupancyPct: Float get() = if (totalRooms > 0) (occupiedRooms * 100f) / totalRooms else 0f
}

data class OwnerAnalyticsSnapshot(
    val window: AnalyticsWindow,
    val points: List<DailyAnalyticsPoint>,
    val totalCollectedInr: Double,
    val totalOpenInr: Double,
    val avgOccupancyPct: Int,
    val peakOccupancyPct: Int,
    val peakOccupancyDate: String?,
    val peakRevenueInr: Double,
    val peakRevenueDate: String?,
    val activeRevenueDays: Int,
    val avgRevParInr: Double
)

object OwnerAnalyticsCalculator {
    private val shortLabelFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    fun compute(
        window: AnalyticsWindow,
        rooms: List<RoomEntity>,
        reservations: List<ReservationEntity>,
        invoices: List<InvoiceEntity>,
        todayIso: String
    ): OwnerAnalyticsSnapshot {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val totalRooms = rooms.size
        val liveOccupiedCount = rooms.count { it.status == "occupied" }
        val activeReservations = reservations.filter {
            it.status != "cancelled" && it.checkIn.isNotBlank() && it.checkOut.isNotBlank()
        }.mapNotNull { res ->
            val start = runCatching { LocalDate.parse(res.checkIn) }.getOrNull() ?: return@mapNotNull null
            val end = runCatching { LocalDate.parse(res.checkOut) }.getOrNull() ?: return@mapNotNull null
            val roomKey = res.roomId ?: res.roomNumber ?: res.id
            Triple(start, end, roomKey)
        }

        val paidByDate = mutableMapOf<String, Double>()
        val openByDate = mutableMapOf<String, Double>()
        for (inv in invoices) {
            when (inv.status.lowercase()) {
                "paid" -> paidByDate[inv.createdDate] = (paidByDate[inv.createdDate] ?: 0.0) + inv.totalAmount
                "open" -> openByDate[inv.createdDate] = (openByDate[inv.createdDate] ?: 0.0) + inv.totalAmount
            }
        }

        val points = (window.days - 1 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val paid = paidByDate[iso] ?: 0.0
            val open = openByDate[iso] ?: 0.0
            val resOccupied = activeReservations
                .filter { (start, end, _) -> !date.isBefore(start) && date.isBefore(end) }
                .map { it.third }
                .distinct()
                .size
            val occupied = if (date == today) {
                maxOf(resOccupied, liveOccupiedCount).coerceAtMost(totalRooms)
            } else {
                resOccupied.coerceAtMost(totalRooms)
            }
            val revPar = if (totalRooms > 0) (paid + open) / totalRooms else 0.0
            DailyAnalyticsPoint(
                isoDate = iso,
                shortLabel = date.format(shortLabelFmt),
                revenuePaidInr = paid,
                revenueOpenInr = open,
                occupiedRooms = occupied,
                totalRooms = totalRooms,
                revParInr = revPar
            )
        }

        val totalPaid = points.sumOf { it.revenuePaidInr }
        val totalOpen = points.sumOf { it.revenueOpenInr }
        val avgOcc = if (points.isNotEmpty()) points.map { it.occupancyPct }.average().roundToInt() else 0
        val peakOccPoint = points.maxByOrNull { it.occupancyPct }
        val peakRevPoint = points.maxByOrNull { it.totalRevenueInr }
        val activeDays = points.count { it.totalRevenueInr > 0.0 }
        val avgRevPar = if (points.isNotEmpty()) points.map { it.revParInr }.average() else 0.0

        return OwnerAnalyticsSnapshot(
            window = window,
            points = points,
            totalCollectedInr = totalPaid,
            totalOpenInr = totalOpen,
            avgOccupancyPct = avgOcc,
            peakOccupancyPct = peakOccPoint?.occupancyPct?.roundToInt() ?: 0,
            peakOccupancyDate = peakOccPoint?.takeIf { it.occupiedRooms > 0 }?.shortLabel,
            peakRevenueInr = peakRevPoint?.totalRevenueInr ?: 0.0,
            peakRevenueDate = peakRevPoint?.takeIf { it.totalRevenueInr > 0.0 }?.shortLabel,
            activeRevenueDays = activeDays,
            avgRevParInr = avgRevPar
        )
    }

    /** Formats INR axis tick values compactly (e.g., ₹0, ₹850, ₹51.3k, ₹1.4L). */
    fun formatCompactInr(amount: Double): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 100_000.0 -> {
                val lakhs = absVal / 100_000.0
                val rounded = if (lakhs >= 10.0) lakhs.roundToInt().toString() else String.format(Locale.ENGLISH, "%.1f", lakhs).removeSuffix(".0")
                "${sign}₹${rounded}L"
            }
            absVal >= 1_000.0 -> {
                val thousands = absVal / 1_000.0
                val rounded = if (thousands >= 10.0) thousands.roundToInt().toString() else String.format(Locale.ENGLISH, "%.1f", thousands).removeSuffix(".0")
                "${sign}₹${rounded}k"
            }
            else -> "${sign}₹${absVal.roundToInt()}"
        }
    }
}
