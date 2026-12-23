package com.aistudio.aihotelos.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val inrLocale = Locale("en", "IN")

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
 */
data class GstBreakdown(
    val baseAmount: Double,
    val nightlyRate: Double,
    val nights: Int,
    val taxRatePercent: Int,
    val taxAmount: Double,
    val totalWithTax: Double
)

fun calculateHospitalityGst(nightlyRate: Double, nights: Int = 1): GstBreakdown {
    val safeNights = nights.coerceAtLeast(1)
    val taxPercent = when {
        nightlyRate <= 1000.0 -> 0
        nightlyRate > 7500.0 -> 18
        else -> 12
    }
    val base = nightlyRate * safeNights
    val tax = base * taxPercent / 100.0
    return GstBreakdown(
        baseAmount = base,
        nightlyRate = nightlyRate,
        nights = safeNights,
        taxRatePercent = taxPercent,
        taxAmount = tax,
        totalWithTax = base + tax
    )
}

fun todayIso(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

fun dayOffsetIso(days: Long): String = LocalDate.now().plusDays(days).format(DateTimeFormatter.ISO_LOCAL_DATE)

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
