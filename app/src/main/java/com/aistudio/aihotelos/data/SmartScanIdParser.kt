package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.isValidIsoDate
import kotlin.math.abs

/**
 * Pure-Kotlin, zero-network document intelligence engine for SmartScan Check-in.
 * - ICAO 9303 TD3 Passport MRZ parser with full 7-3-1 weighted check-digit validation.
 * - Verhoeff checksum validator + UIDAI-compliant Aadhaar masking (discards first 8 digits).
 * - Dedicated extractors for Indian/International Passport, Aadhaar, Driving Licence, Voter ID.
 * - Zero raw PII logged; never fabricates missing fields.
 *
 * NOTE: OCR and checksum validation confirm format consistency only — NOT government identity authentication.
 */
object SmartScanIdParser {

    // Verhoeff dihedral group D5 multiplication table
    private val VERHOEFF_D = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 2, 3, 4, 0, 6, 7, 8, 9, 5),
        intArrayOf(2, 3, 4, 0, 1, 7, 8, 9, 5, 6),
        intArrayOf(3, 4, 0, 1, 2, 8, 9, 5, 6, 7),
        intArrayOf(4, 0, 1, 2, 3, 9, 5, 6, 7, 8),
        intArrayOf(5, 9, 8, 7, 6, 0, 4, 3, 2, 1),
        intArrayOf(6, 5, 9, 8, 7, 1, 0, 4, 3, 2),
        intArrayOf(7, 6, 5, 9, 8, 2, 1, 0, 4, 3),
        intArrayOf(8, 7, 6, 5, 9, 3, 2, 1, 0, 4),
        intArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1, 0)
    )
    private val VERHOEFF_P = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9),
        intArrayOf(1, 5, 7, 6, 2, 8, 3, 0, 9, 4),
        intArrayOf(5, 8, 0, 3, 7, 9, 6, 1, 4, 2),
        intArrayOf(8, 9, 1, 6, 0, 4, 3, 5, 2, 7),
        intArrayOf(9, 4, 5, 3, 1, 2, 6, 8, 7, 0),
        intArrayOf(4, 2, 8, 6, 5, 7, 3, 9, 0, 1),
        intArrayOf(2, 7, 9, 3, 8, 0, 6, 4, 1, 5),
        intArrayOf(7, 0, 4, 6, 9, 1, 3, 2, 5, 8)
    )

    private val AADHAAR_REGEX = Regex("""\b(\d{4})[\s-]?(\d{4})[\s-]?(\d{4})\b""")
    private val AADHAAR_MASKED_REGEX = Regex("""\b[Xx\*]{4}[\s-]?[Xx\*]{4}[\s-]?(\d{4})\b""")
    private val DL_REGEX = Regex("""\b([A-Z]{2})[\s-]?(\d{2})[\s-]?(\d{4}|\d{2})?[\s-]?(\d{7,11})\b""")
    private val EPIC_REGEX = Regex("""\b([A-Z]{3}\d{7})\b""")
    private val DOB_DMY_REGEX = Regex("""\b(\d{2})[/\-.](\d{2})[/\-.](\d{4})\b""")
    private val YOB_REGEX = Regex("""(?:Year\s*of\s*Birth|YOB|DOB|जन्म\s*वर्ष|जन्म\s*तिथि)[:\s]*((?:19|20)\d{2})""", RegexOption.IGNORE_CASE)
    private val MRZ_LINE1_REGEX = Regex("""P[A-Z<][A-Z<]{3}[A-Z0-9<]{20,}""")
    private val MRZ_LINE2_REGEX = Regex("""[A-Z0-9<]{9}\d[A-Z<]{3}\d{6}\d[MFX<]\d{6}\d[A-Z0-9<]{14,16}\d""")

    private val COUNTRY_NAMES = mapOf(
        "IND" to "Indian",
        "USA" to "American",
        "GBR" to "British",
        "CAN" to "Canadian",
        "AUS" to "Australian",
        "DEU" to "German",
        "FRA" to "French",
        "JPN" to "Japanese",
        "SGP" to "Singaporean",
        "ARE" to "Emirati",
        "NPL" to "Nepalese",
        "BGD" to "Bangladeshi",
        "LKA" to "Sri Lankan"
    )

    /**
     * Classifies and extracts fields from front (and optional back) on-device OCR text.
     */
    fun parseDocument(
        frontText: String,
        backText: String = "",
        todayIso: String = "",
        extractionLatencyMs: Long = 0L
    ): ScannedGuestDraft {
        val combined = listOf(frontText.trim(), backText.trim()).filter { it.isNotEmpty() }.joinToString("\n")
        if (combined.isBlank()) {
            return ScannedGuestDraft(
                frontScanned = frontText.isNotBlank(),
                backScanned = backText.isNotBlank(),
                extractionLatencyMs = extractionLatencyMs,
                warnings = listOf("No readable text detected. Improve lighting or move the document closer.")
            )
        }

        // 1. Check for ICAO 9303 Passport MRZ first (highest reliability)
        val mrzDraft = tryParseTd3Mrz(combined, todayIso, frontText.isNotBlank(), backText.isNotBlank(), extractionLatencyMs)
        if (mrzDraft != null) return mrzDraft

        val upper = combined.uppercase()
        val hasBack = backText.isNotBlank()
        val hasFront = frontText.isNotBlank()

        return when {
            upper.contains("AADHAAR") || upper.contains("UNIQUE IDENTIFICATION") ||
                upper.contains("UIDAI") || upper.contains("आधार") ||
                upper.contains("मेरा आधार") || AADHAAR_MASKED_REGEX.containsMatchIn(combined) ->
                parseAadhaar(frontText, backText, hasFront, hasBack, extractionLatencyMs)

            upper.contains("DRIVING LICENCE") || upper.contains("DRIVING LICENSE") ||
                upper.contains("TRANSPORT") && upper.contains("LICENCE") ||
                DL_REGEX.containsMatchIn(upper) && (upper.contains("DL") || upper.contains("VALID")) ->
                parseDrivingLicence(frontText, backText, todayIso, hasFront, hasBack, extractionLatencyMs)

            upper.contains("ELECTION COMMISSION") || upper.contains("EPIC") ||
                upper.contains("ELECTOR") || EPIC_REGEX.containsMatchIn(upper) ->
                parseVoterId(frontText, backText, hasFront, hasBack, extractionLatencyMs)

            upper.contains("PASSPORT") && (upper.contains("REPUBLIC OF INDIA") || upper.contains("IND")) ->
                parseGenericId(IdDocumentType.INDIAN_PASSPORT, frontText, backText, todayIso, hasFront, hasBack, extractionLatencyMs)

            upper.contains("PASSPORT") ->
                parseGenericId(IdDocumentType.INTERNATIONAL_PASSPORT, frontText, backText, todayIso, hasFront, hasBack, extractionLatencyMs)

            else ->
                parseGenericId(IdDocumentType.OTHER_GOV_ID, frontText, backText, todayIso, hasFront, hasBack, extractionLatencyMs)
        }
    }

    /** Real Verhoeff checksum validator for 12-digit Aadhaar numbers. */
    fun isValidVerhoeff(digitsOnly: String): Boolean {
        if (digitsOnly.length != 12 || !digitsOnly.all { it.isDigit() }) return false
        var checksum = 0
        val reversed = digitsOnly.reversed()
        for (i in reversed.indices) {
            val digit = reversed[i] - '0'
            checksum = VERHOEFF_D[checksum][VERHOEFF_P[i % 8][digit]]
        }
        return checksum == 0
    }

    /** Real ICAO 9303 7-3-1 weighted mod-10 MRZ check-digit calculation. */
    fun computeMrzCheckDigit(input: String): Int {
        val weights = intArrayOf(7, 3, 1)
        var sum = 0
        input.forEachIndexed { idx, ch ->
            val value = when {
                ch in '0'..'9' -> ch - '0'
                ch in 'A'..'Z' -> (ch - 'A') + 10
                else -> 0 // '<' filler
            }
            sum += value * weights[idx % 3]
        }
        return sum % 10
    }

    /** Masks any document identifier down to its last 4 visible characters (UIDAI safe for Aadhaar). */
    fun maskDocumentNumber(raw: String, type: IdDocumentType): String {
        val compact = raw.filter { it.isLetterOrDigit() }.uppercase()
        if (compact.length <= 4) return compact
        val suffix = compact.takeLast(4)
        return if (type == IdDocumentType.AADHAAR) {
            "XXXX-XXXX-$suffix"
        } else {
            "${"X".repeat((compact.length - 4).coerceIn(2, 6))}$suffix"
        }
    }

    /** Evaluates raw Y-plane luminance samples (0..255) for low light, glare, and sharpness blur. */
    fun evaluateLuminanceGrid(
        luminanceBytes: ByteArray,
        width: Int,
        height: Int,
        step: Int = 4
    ): FrameQualityMetrics {
        if (width < 16 || height < 16 || luminanceBytes.isEmpty()) {
            return FrameQualityMetrics(0.0, 0.0, 0.0, true, false, true, false, "Position ID inside frame")
        }
        var sum = 0.0
        var glareCount = 0
        var sampleCount = 0
        var laplacianSum = 0.0
        var laplacianSqSum = 0.0
        var lapCount = 0

        val maxRow = height - step
        val maxCol = width - step
        var y = step
        while (y < maxRow) {
            var x = step
            while (x < maxCol) {
                val idx = y * width + x
                if (idx < luminanceBytes.size) {
                    val v = luminanceBytes[idx].toInt() and 0xFF
                    sum += v
                    if (v >= 245) glareCount++
                    sampleCount++

                    val up = luminanceBytes[(y - step) * width + x].toInt() and 0xFF
                    val down = luminanceBytes[(y + step) * width + x].toInt() and 0xFF
                    val left = luminanceBytes[y * width + (x - step)].toInt() and 0xFF
                    val right = luminanceBytes[y * width + (x + step)].toInt() and 0xFF
                    val lap = (4 * v - up - down - left - right).toDouble()
                    laplacianSum += lap
                    laplacianSqSum += lap * lap
                    lapCount++
                }
                x += step
            }
            y += step
        }

        val avgLum = if (sampleCount > 0) sum / sampleCount else 0.0
        val glareRatio = if (sampleCount > 0) glareCount.toDouble() / sampleCount else 0.0
        val meanLap = if (lapCount > 0) laplacianSum / lapCount else 0.0
        val sharpness = if (lapCount > 0) (laplacianSqSum / lapCount) - (meanLap * meanLap) else 0.0

        val isLowLight = avgLum < 60.0
        val hasGlare = glareRatio > 0.14
        val isBlurry = sharpness < 180.0
        val acceptable = !isLowLight && !hasGlare && !isBlurry
        val hint = when {
            isLowLight -> "Low light · Turn on flashlight"
            hasGlare -> "Glare detected · Tilt card slightly"
            isBlurry -> "Hold steady to focus"
            else -> "Document clear · Hold steady"
        }
        return FrameQualityMetrics(avgLum, glareRatio, sharpness, isLowLight, hasGlare, isBlurry, acceptable, hint)
    }

    /** Searches live guests for probable duplicate profiles (never auto-merges without confirmation). */
    fun findDuplicateGuests(draft: ScannedGuestDraft, guests: List<GuestEntity>): List<DuplicateGuestMatch> {
        val normName = draft.fullName.trim().lowercase()
        val suffix = draft.documentSuffix.uppercase()
        return guests.mapNotNull { g ->
            val docUpper = g.idDocument.uppercase()
            when {
                suffix.length == 4 && docUpper.endsWith(suffix) ->
                    DuplicateGuestMatch(g, "Matching ID suffix (••••$suffix)")
                normName.length >= 4 && g.fullName.trim().lowercase() == normName ->
                    DuplicateGuestMatch(g, "Exact name match")
                normName.length >= 6 && g.fullName.trim().lowercase().contains(normName) ->
                    DuplicateGuestMatch(g, "Similar name match")
                else -> null
            }
        }
    }

    /** Searches confirmed/pending reservations matching the scanned guest draft. */
    fun findMatchingReservations(draft: ScannedGuestDraft, reservations: List<ReservationEntity>): List<SmartReservationMatch> {
        val normName = draft.fullName.trim().lowercase()
        if (normName.length < 3) return emptyList()
        val tokens = normName.split(" ").filter { it.length >= 3 }.toSet()
        return reservations
            .filter { it.status == "confirmed" || it.status == "pending" }
            .mapNotNull { r ->
                val rName = r.guestName.trim().lowercase()
                when {
                    rName == normName -> SmartReservationMatch(r, "Exact guest name match")
                    tokens.isNotEmpty() && tokens.all { rName.contains(it) } -> SmartReservationMatch(r, "All name parts match")
                    else -> null
                }
            }
    }

    private fun tryParseTd3Mrz(
        text: String,
        todayIso: String,
        frontScanned: Boolean,
        backScanned: Boolean,
        latencyMs: Long
    ): ScannedGuestDraft? {
        val cleanedLines = text.lines()
            .map { it.uppercase().replace(" ", "").replace("«", "<") }
            .filter { it.length >= 30 }

        val line1 = cleanedLines.firstOrNull { it.startsWith("P") && it.contains("<<") && MRZ_LINE1_REGEX.containsMatchIn(it) }
            ?: return null
        val line2 = cleanedLines.firstOrNull { it != line1 && it.length >= 42 && it.count { c -> c.isDigit() } >= 10 }
            ?: return null

        val l1 = line1.padEnd(44, '<').take(44)
        val l2 = line2.padEnd(44, '<').take(44)

        val issuer = l1.substring(2, 5).replace("<", "")
        val namesPart = l1.substring(5, 44).split("<<")
        val surname = namesPart.getOrNull(0)?.replace("<", " ")?.trim().orEmpty()
        val given = namesPart.getOrNull(1)?.replace("<", " ")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val fullName = listOf(given, surname).filter { it.isNotEmpty() }.joinToString(" ").toTitleCase()

        val rawPassport = l2.substring(0, 9).replace("<", "")
        val passCheckDigit = l2[9].digitToIntOrNull()
        val natCode = l2.substring(10, 13).replace("<", "")
        val dobRaw = l2.substring(13, 19)
        val dobCheckDigit = l2[19].digitToIntOrNull()
        val sexChar = l2[20]
        val expRaw = l2.substring(21, 27)
        val expCheckDigit = l2[27].digitToIntOrNull()

        val passValid = passCheckDigit != null && computeMrzCheckDigit(l2.substring(0, 9)) == passCheckDigit
        val dobValid = dobCheckDigit != null && computeMrzCheckDigit(dobRaw) == dobCheckDigit
        val expValid = expCheckDigit != null && computeMrzCheckDigit(expRaw) == expCheckDigit
        val allChecksValid = passValid && dobValid && expValid

        val dobIso = parseMrzDate(dobRaw, isExpiry = false)
        val expIso = parseMrzDate(expRaw, isExpiry = true)
        val docType = if (issuer == "IND" || natCode == "IND") {
            IdDocumentType.INDIAN_PASSPORT
        } else {
            IdDocumentType.INTERNATIONAL_PASSPORT
        }
        val expired = todayIso.isNotBlank() && expIso.isNotBlank() && expIso < todayIso
        val gender = when (sexChar) {
            'M' -> "Male"
            'F' -> "Female"
            else -> ""
        }
        val warnings = mutableListOf<String>()
        if (!allChecksValid) warnings += "One or more MRZ check digits failed — verify passport number & dates manually."
        if (expired) warnings += "Passport appears EXPIRED ($expIso). Request valid alternate ID."

        val confidence = mapOf(
            "fullName" to if (fullName.length >= 3) FieldConfidence.HIGH else FieldConfidence.LOW,
            "maskedDocumentNumber" to if (passValid) FieldConfidence.HIGH else FieldConfidence.LOW,
            "dobIso" to if (dobValid && dobIso.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.LOW,
            "documentExpiryIso" to if (expValid && expIso.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.LOW,
            "nationality" to if (natCode.length == 3) FieldConfidence.HIGH else FieldConfidence.MEDIUM
        )

        return ScannedGuestDraft(
            documentType = docType,
            fullName = fullName,
            dobIso = dobIso,
            gender = gender,
            nationality = COUNTRY_NAMES[natCode] ?: natCode,
            maskedDocumentNumber = maskDocumentNumber(rawPassport, docType),
            documentSuffix = rawPassport.takeLast(4).uppercase(),
            documentExpiryIso = expIso,
            issuingCountryCode = issuer,
            frontScanned = frontScanned,
            backScanned = backScanned,
            mrzChecksumValid = allChecksValid,
            isExpired = expired,
            extractionLatencyMs = latencyMs,
            confidenceMap = confidence,
            warnings = warnings
        )
    }

    private fun parseAadhaar(
        frontText: String,
        backText: String,
        frontScanned: Boolean,
        backScanned: Boolean,
        latencyMs: Long
    ): ScannedGuestDraft {
        val combined = "$frontText\n$backText"
        val fullMatch = AADHAAR_REGEX.find(combined)
        val maskedMatch = AADHAAR_MASKED_REGEX.find(combined)

        var masked = ""
        var suffix = ""
        var verhoeffValid: Boolean? = null
        val warnings = mutableListOf<String>()

        if (fullMatch != null) {
            val raw12 = fullMatch.groupValues[1] + fullMatch.groupValues[2] + fullMatch.groupValues[3]
            suffix = raw12.takeLast(4)
            masked = "XXXX-XXXX-$suffix" // Immediately discard first 8 digits (UIDAI minimization)
            verhoeffValid = isValidVerhoeff(raw12)
            if (!verhoeffValid) {
                warnings += "Aadhaar checksum check failed — verify last 4 digits visually."
            }
        } else if (maskedMatch != null) {
            suffix = maskedMatch.groupValues[1]
            masked = "XXXX-XXXX-$suffix"
            verhoeffValid = null
        }

        val dobIso = extractIsoDate(frontText) ?: extractYearOfBirth(frontText)
        val gender = extractGender(frontText)
        val name = extractLikelyName(
            frontText,
            skipKeywords = listOf("GOVERNMENT", "INDIA", "AADHAAR", "UNIQUE", "AUTHORITY", "DOB", "YEAR", "MALE", "FEMALE", "ADDRESS", "भारत", "सरकार", "आधार")
        )
        val address = extractAddressBlock(backText.ifBlank { frontText })

        if (backText.isBlank() && address.isBlank()) {
            warnings += "Tip: Scan the back side of Aadhaar to capture the address automatically."
        }
        val confidence = mapOf(
            "fullName" to if (name.length >= 3) FieldConfidence.MEDIUM else FieldConfidence.MISSING,
            "maskedDocumentNumber" to when {
                verhoeffValid == true -> FieldConfidence.HIGH
                masked.isNotBlank() -> FieldConfidence.MEDIUM
                else -> FieldConfidence.MISSING
            },
            "dobIso" to when {
                isValidIsoDate(dobIso) -> FieldConfidence.MEDIUM
                dobIso.isNotBlank() -> FieldConfidence.LOW
                else -> FieldConfidence.MISSING
            },
            "address" to if (address.length >= 10) FieldConfidence.MEDIUM else FieldConfidence.MISSING
        )

        return ScannedGuestDraft(
            documentType = IdDocumentType.AADHAAR,
            fullName = name,
            dobIso = dobIso,
            gender = gender,
            nationality = "Indian",
            maskedDocumentNumber = masked,
            documentSuffix = suffix,
            address = address,
            frontScanned = frontScanned,
            backScanned = backScanned,
            verhoeffChecksumValid = verhoeffValid,
            extractionLatencyMs = latencyMs,
            confidenceMap = confidence,
            warnings = warnings
        )
    }

    private fun parseDrivingLicence(
        frontText: String,
        backText: String,
        todayIso: String,
        frontScanned: Boolean,
        backScanned: Boolean,
        latencyMs: Long
    ): ScannedGuestDraft {
        val combined = "$frontText\n$backText"
        val dlMatch = DL_REGEX.find(combined.uppercase())
        val rawNo = dlMatch?.value?.filter { it.isLetterOrDigit() }.orEmpty()
        val masked = if (rawNo.isNotBlank()) maskDocumentNumber(rawNo, IdDocumentType.DRIVING_LICENCE) else ""
        val dates = DOB_DMY_REGEX.findAll(combined).map { toIsoFromDmy(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.filter { isValidIsoDate(it) }.toList()
        val dobIso = dates.minOrNull().orEmpty()
        val expiryIso = if (dates.size >= 2) dates.maxOrNull().orEmpty() else ""
        val expired = todayIso.isNotBlank() && expiryIso.isNotBlank() && expiryIso < todayIso
        val name = extractLikelyName(
            frontText,
            skipKeywords = listOf("DRIVING", "LICENCE", "LICENSE", "UNION", "INDIA", "MOTOR", "TRANSPORT", "VALID", "DOB", "ADDRESS", "AUTHORITY")
        )
        val address = extractAddressBlock(backText.ifBlank { frontText })
        val warnings = mutableListOf<String>()
        if (expired) warnings += "Driving Licence appears EXPIRED ($expiryIso)."

        return ScannedGuestDraft(
            documentType = IdDocumentType.DRIVING_LICENCE,
            fullName = name,
            dobIso = dobIso,
            nationality = "Indian",
            maskedDocumentNumber = masked,
            documentSuffix = rawNo.takeLast(4).uppercase(),
            documentExpiryIso = expiryIso,
            address = address,
            frontScanned = frontScanned,
            backScanned = backScanned,
            isExpired = expired,
            extractionLatencyMs = latencyMs,
            confidenceMap = mapOf(
                "fullName" to if (name.length >= 3) FieldConfidence.MEDIUM else FieldConfidence.MISSING,
                "maskedDocumentNumber" to if (masked.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.MISSING,
                "dobIso" to if (dobIso.isNotBlank()) FieldConfidence.MEDIUM else FieldConfidence.MISSING,
                "address" to if (address.length >= 10) FieldConfidence.MEDIUM else FieldConfidence.MISSING
            ),
            warnings = warnings
        )
    }

    private fun parseVoterId(
        frontText: String,
        backText: String,
        frontScanned: Boolean,
        backScanned: Boolean,
        latencyMs: Long
    ): ScannedGuestDraft {
        val combined = "$frontText\n$backText"
        val epic = EPIC_REGEX.find(combined.uppercase())?.groupValues?.get(1).orEmpty()
        val masked = if (epic.isNotBlank()) maskDocumentNumber(epic, IdDocumentType.VOTER_ID) else ""
        val dobIso = extractIsoDate(frontText) ?: extractYearOfBirth(frontText)
        val name = extractLikelyName(
            frontText,
            skipKeywords = listOf("ELECTION", "COMMISSION", "INDIA", "ELECTOR", "IDENTITY", "CARD", "FATHER", "HUSBAND", "ADDRESS")
        )
        val address = extractAddressBlock(backText.ifBlank { frontText })

        return ScannedGuestDraft(
            documentType = IdDocumentType.VOTER_ID,
            fullName = name,
            dobIso = dobIso,
            gender = extractGender(frontText),
            nationality = "Indian",
            maskedDocumentNumber = masked,
            documentSuffix = epic.takeLast(4).uppercase(),
            address = address,
            frontScanned = frontScanned,
            backScanned = backScanned,
            extractionLatencyMs = latencyMs,
            confidenceMap = mapOf(
                "fullName" to if (name.length >= 3) FieldConfidence.MEDIUM else FieldConfidence.MISSING,
                "maskedDocumentNumber" to if (epic.isNotBlank()) FieldConfidence.HIGH else FieldConfidence.MISSING,
                "dobIso" to if (dobIso.isNotBlank()) FieldConfidence.LOW else FieldConfidence.MISSING,
                "address" to if (address.length >= 10) FieldConfidence.MEDIUM else FieldConfidence.MISSING
            )
        )
    }

    private fun parseGenericId(
        type: IdDocumentType,
        frontText: String,
        backText: String,
        todayIso: String,
        frontScanned: Boolean,
        backScanned: Boolean,
        latencyMs: Long
    ): ScannedGuestDraft {
        val combined = "$frontText\n$backText"
        val dobIso = extractIsoDate(frontText).orEmpty()
        val idToken = Regex("""\b([A-Z]{1,3}\d{5,10}|\d{8,12})\b""").find(combined.uppercase())?.value.orEmpty()
        val name = extractLikelyName(
            frontText,
            skipKeywords = listOf("GOVERNMENT", "IDENTITY", "CARD", "PASSPORT", "REPUBLIC", "DOB", "DATE", "EXPIRY", "ADDRESS")
        )
        val address = extractAddressBlock(backText.ifBlank { frontText })
        val warnings = mutableListOf("Unrecognized template — please verify all extracted fields carefully.")
        return ScannedGuestDraft(
            documentType = type,
            fullName = name,
            dobIso = dobIso,
            gender = extractGender(frontText),
            nationality = if (type == IdDocumentType.INDIAN_PASSPORT) "Indian" else "",
            maskedDocumentNumber = if (idToken.isNotBlank()) maskDocumentNumber(idToken, type) else "",
            documentSuffix = idToken.takeLast(4).uppercase(),
            address = address,
            frontScanned = frontScanned,
            backScanned = backScanned,
            isExpired = false,
            extractionLatencyMs = latencyMs,
            confidenceMap = mapOf(
                "fullName" to if (name.length >= 3) FieldConfidence.LOW else FieldConfidence.MISSING,
                "maskedDocumentNumber" to if (idToken.isNotBlank()) FieldConfidence.LOW else FieldConfidence.MISSING,
                "dobIso" to if (dobIso.isNotBlank()) FieldConfidence.LOW else FieldConfidence.MISSING
            ),
            warnings = warnings
        )
    }

    private fun parseMrzDate(yyMmDd: String, isExpiry: Boolean): String {
        if (yyMmDd.length != 6 || !yyMmDd.all { it.isDigit() }) return ""
        val yy = yyMmDd.substring(0, 2).toIntOrNull() ?: return ""
        val mm = yyMmDd.substring(2, 4)
        val dd = yyMmDd.substring(4, 6)
        val century = if (isExpiry) 2000 else if (yy > 30) 1900 else 2000
        val iso = "${century + yy}-$mm-$dd"
        return if (isValidIsoDate(iso)) iso else ""
    }

    private fun extractIsoDate(text: String): String? =
        DOB_DMY_REGEX.findAll(text)
            .map { toIsoFromDmy(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
            .firstOrNull { isValidIsoDate(it) }

    private fun toIsoFromDmy(dd: String, mm: String, yyyy: String): String = "$yyyy-$mm-$dd"

    private fun extractYearOfBirth(text: String): String =
        YOB_REGEX.find(text)?.groupValues?.get(1).orEmpty()

    private fun extractGender(text: String): String = when {
        Regex("""\b(FEMALE|महिला|F)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "Female"
        Regex("""\b(MALE|पुरुष|M)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "Male"
        else -> ""
    }

    private fun extractLikelyName(text: String, skipKeywords: List<String>): String {
        val labelMatch = Regex("""(?:Name|नाम)[: \t]+([A-Za-z][A-Za-z \t.]{2,40})""", RegexOption.IGNORE_CASE).find(text)
        if (labelMatch != null) return labelMatch.groupValues[1].trim().toTitleCase()

        return text.lines()
            .map { it.trim() }
            .filter { line ->
                line.length in 4..42 &&
                    line.count { c -> c.isLetter() } >= line.length * 0.65 &&
                    !line.any { c -> c.isDigit() } &&
                    skipKeywords.none { kw -> line.contains(kw, ignoreCase = true) }
            }
            .firstOrNull()
            ?.toTitleCase()
            .orEmpty()
    }

    private fun extractAddressBlock(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val startIdx = lines.indexOfFirst {
            it.contains("Address", ignoreCase = true) || it.contains("पता") || it.contains("S/O", ignoreCase = true) || it.contains("C/O", ignoreCase = true)
        }
        if (startIdx == -1) return ""
        return lines.subList(startIdx, minOf(startIdx + 4, lines.size))
            .joinToString(", ")
            .replace(Regex("""^(?:Address|पता)[:\s]*""", RegexOption.IGNORE_CASE), "")
            .take(160)
            .trim()
    }

    private fun String.toTitleCase(): String =
        lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
}
