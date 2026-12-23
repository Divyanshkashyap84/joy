package com.aistudio.aihotelos.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val inrLocale = Locale.forLanguageTag("en-IN")

private fun roundMoney(value: BigDecimal): Double =
    value.setScale(2, RoundingMode.HALF_UP).toDouble()

/** Formats a rupee value cleanly (e.g., ₹12,500). */
fun formatInr(amountRupees: Double): String {
    val nf = NumberFormat.getCurrencyInstance(inrLocale)
    nf.maximumFractionDigits = 0
    return nf.format(amountRupees)
}

/** Formats minor units (paise) into INR with decimals (ported from packages/shared/src/index.ts). */
fun formatInrExact(amountRupees: Double): String {
    val nf = NumberFormat.getCurrencyInstance(inrLocale)
    nf.minimumFractionDigits = 2
    nf.maximumFractionDigits = 2
    return nf.format(amountRupees)
}

/**
 * Indian hospitality GST slab calculation — exact business rule from packages/shared/src/index.ts:
 * - Room rate <= ₹1,000: 0%
 * - Room rate ₹1,001 to ₹7,500: 12%
 * - Room rate > ₹7,500: 18%
 * Uses BigDecimal with HALF_UP rounding to avoid IEEE-754 floating-point drift.
 */
data class GstBreakdown(
    val baseAmount: Double,
    val nightlyRate: Double,
    val nights: Int,
    val taxRatePercent: Int,
    val taxAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalWithTax: Double
)

fun calculateHospitalityGst(nightlyRate: Double, nights: Int = 1): GstBreakdown {
    val safeRate = BigDecimal.valueOf(nightlyRate.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
    val safeNights = nights.coerceAtLeast(1)
    val taxPercent = when {
        safeRate <= BigDecimal.valueOf(1000) -> 0
        safeRate > BigDecimal.valueOf(7500) -> 18
        else -> 12
    }
    val base = safeRate.multiply(BigDecimal.valueOf(safeNights.toLong())).setScale(2, RoundingMode.HALF_UP)
    val tax = base.multiply(BigDecimal.valueOf(taxPercent.toLong()))
        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
    val cgst = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP)
    val sgst = tax.subtract(cgst).setScale(2, RoundingMode.HALF_UP)
    val total = base.add(tax).setScale(2, RoundingMode.HALF_UP)
    return GstBreakdown(
        baseAmount = roundMoney(base),
        nightlyRate = roundMoney(safeRate),
        nights = safeNights,
        taxRatePercent = taxPercent,
        taxAmount = roundMoney(tax),
        cgstAmount = roundMoney(cgst),
        sgstAmount = roundMoney(sgst),
        totalWithTax = roundMoney(total)
    )
}

fun calculateDiningGst(subtotal: Double): GstBreakdown {
    val safeBase = BigDecimal.valueOf(subtotal.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
    val taxPercent = 5
    val tax = safeBase.multiply(BigDecimal.valueOf(taxPercent.toLong()))
        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
    val cgst = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP)
    val sgst = tax.subtract(cgst).setScale(2, RoundingMode.HALF_UP)
    val total = safeBase.add(tax).setScale(2, RoundingMode.HALF_UP)
    return GstBreakdown(
        baseAmount = roundMoney(safeBase),
        nightlyRate = roundMoney(safeBase),
        nights = 1,
        taxRatePercent = taxPercent,
        taxAmount = roundMoney(tax),
        cgstAmount = roundMoney(cgst),
        sgstAmount = roundMoney(sgst),
        totalWithTax = roundMoney(total)
    )
}

fun todayIso(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

fun dayOffsetIso(days: Long): String = LocalDate.now().plusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE)

fun addDaysIso(baseIso: String, days: Long): String {
    return try {
        LocalDate.parse(baseIso).plusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (_: Exception) {
        dayOffsetIso(days)
    }
}

fun isValidIsoDate(value: String): Boolean {
    return try {
        LocalDate.parse(value)
        true
    } catch (_: Exception) {
        false
    }
}

fun nightsBetween(checkInIso: String, checkOutIso: String): Int {
    return try {
        val start = LocalDate.parse(checkInIso)
        val end = LocalDate.parse(checkOutIso)
        ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(1)
    } catch (_: Exception) {
        1
    }
}

fun shortDate(isoDate: String): String {
    return try {
        LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH))
    } catch (_: Exception) {
        isoDate
    }
}

fun relativeTimeAgo(epochMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        diffSec < 604_800L -> "${diffSec / 86_400L}d ago"
        else -> Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH))
    }
}

fun formatTimeShort(epochMs: Long): String {
    return Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH))
}

fun loyaltyTierForPoints(points: Int): String = when {
    points >= 12000 -> "platinum"
    points >= 6000 -> "gold"
    points >= 2500 -> "silver"
    else -> "standard"
}

fun nextLoyaltyThreshold(points: Int): Pair<String, Int>? = when {
    points < 2500 -> "Silver" to 2500
    points < 6000 -> "Gold" to 6000
    points < 12000 -> "Platinum" to 12000
    else -> null
}
