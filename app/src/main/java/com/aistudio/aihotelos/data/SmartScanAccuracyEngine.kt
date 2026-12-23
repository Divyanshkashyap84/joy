package com.aistudio.aihotelos.data

import com.aistudio.aihotelos.util.isValidIsoDate
import java.time.LocalDate
import java.time.Period

/**
 * Pure-Kotlin multi-stage Document Intelligence Accuracy Engine:
 * - Context-aware character disambiguation (`O/0`, `I/1`, `S/5`, `B/8`, `Z/2`, `G/6`, `D/0`, `Q/O`)
 *   ONLY inside structured numeric/code zones (NEVER silently alters a guest's legal name!).
 * - Dual-pass OCR reconciliation (original frame vs enhanced contrast pass).
 * - Independent cross-validation: MRZ <-> visual text, front <-> back, QR <-> OCR, DOB/expiry sanity.
 * - Field-level numeric confidence scoring & 95% auto-acceptance gating.
 * - Adaptive OCR routing (`PROCEED`, `RUN_SECONDARY_OCR`, `REQUEST_RECAPTURE`).
 */
object SmartScanAccuracyEngine {

    private val PAN_REGEX = Regex("""\b([A-Z]{5}\d{4}[A-Z])\b""")
    private val PIN_REGEX = Regex("""\b([1-9]\d{5})\b""")

    /** Disambiguates visually similar OCR characters ONLY when a numeric digit is structurally expected. */
    fun repairDigitsOnly(raw: String): String = buildString(raw.length) {
        for (ch in raw.uppercase()) {
            append(
                when (ch) {
                    'O', 'Q', 'D' -> '0'
                    'I', 'L' -> '1'
                    'Z' -> '2'
                    'S' -> '5'
                    'G' -> '6'
                    'B' -> '8'
                    else -> ch
                }
            )
        }
    }

    /** Disambiguates visually similar OCR characters ONLY when an uppercase letter is structurally expected. */
    fun repairLettersOnly(raw: String): String = buildString(raw.length) {
        for (ch in raw.uppercase()) {
            append(
                when (ch) {
                    '0' -> 'O'
                    '1' -> 'I'
                    '2' -> 'Z'
                    '5' -> 'S'
                    '6' -> 'G'
                    '8' -> 'B'
                    else -> ch
                }
            )
        }
    }

    /** Attempts strict PAN format recovery (`AAAAA9999A`) with character-class disambiguation. */
    fun extractPanWithCorrection(text: String): Pair<String, Boolean>? {
        val compactTokens = text.uppercase().split(Regex("[\\s,;:]+")).filter { it.length == 10 }
        for (tok in compactTokens) {
            if (PAN_REGEX.matches(tok)) return tok to false
            val candidate = repairLettersOnly(tok.substring(0, 5)) +
                repairDigitsOnly(tok.substring(5, 9)) +
                repairLettersOnly(tok.substring(9, 10))
            if (PAN_REGEX.matches(candidate)) return candidate to true
        }
        return null
    }

    /** Extracts a validated Indian 6-digit postal PIN code (with context repair on numeric token). */
    fun extractPostalCode(text: String): Pair<String, Boolean> {
        PIN_REGEX.find(text)?.let { return it.groupValues[1] to false }
        val candidates = text.uppercase().split(Regex("[\\s,;:-]+")).filter { it.length == 6 }
        for (tok in candidates) {
            val repaired = repairDigitsOnly(tok)
            if (PIN_REGEX.matches(repaired)) return repaired to true
        }
        return "" to false
    }

    /**
     * Parses a QR code payload (including supported Aadhaar numeric/XML tags or key-value DL QR)
     * strictly for cross-validation & masking (never stores raw 12-digit Aadhaar).
     */
    fun extractHintsFromQr(rawQr: String): Map<String, String> {
        val hints = mutableMapOf<String, String>()
        if (rawQr.isBlank()) return hints
        Regex("""name\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE).find(rawQr)?.let {
            hints["name"] = it.groupValues[1].trim()
        }
        Regex("""(?:dob|yob)\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE).find(rawQr)?.let {
            hints["dob"] = it.groupValues[1].trim()
        }
        Regex("""(?:pc|pincode)\s*=\s*"(\d{6})"""", RegexOption.IGNORE_CASE).find(rawQr)?.let {
            hints["pin"] = it.groupValues[1].trim()
        }
        Regex("""uid\s*=\s*"(\d{12})"""", RegexOption.IGNORE_CASE).find(rawQr)?.let {
            hints["suffix"] = it.groupValues[1].takeLast(4)
        }
        return hints
    }

    /**
     * Adaptive routing decision after Pass 1 OCR.
     * - `PROCEED`: High confidence & verified format — no second OCR pass needed (saves latency & battery).
     * - `RUN_SECONDARY_OCR`: Uncertain/missing core fields — triggers Pass 2 enhanced-contrast OCR!
     * - `REQUEST_RECAPTURE`: Unreadable image with almost no structured data.
     */
    fun decideNextRoute(primaryDraft: ScannedGuestDraft, hasBackText: Boolean): AdaptiveRouteDecision {
        val hasName = primaryDraft.fullName.trim().length >= 3
        val hasId = primaryDraft.maskedDocumentNumber.isNotBlank()
        val mrzOk = primaryDraft.mrzChecksumValid == true
        val verhoeffOk = primaryDraft.verhoeffChecksumValid == true

        if (!hasName && !hasId && primaryDraft.warnings.any { it.contains("No readable text", ignoreCase = true) }) {
            return AdaptiveRouteDecision.REQUEST_RECAPTURE
        }
        if (mrzOk && hasName && primaryDraft.dobIso.isNotBlank()) {
            return AdaptiveRouteDecision.PROCEED
        }
        if (hasName && hasId && verhoeffOk && (!primaryDraft.documentType.supportsBackSide || hasBackText || primaryDraft.address.isNotBlank())) {
            return AdaptiveRouteDecision.PROCEED
        }
        return AdaptiveRouteDecision.RUN_SECONDARY_OCR
    }

    /**
     * Full multi-stage evaluation combining Pass 1 OCR, optional Pass 2 enhanced OCR,
     * optional front/back text, and optional QR payload into a single calibrated [ScannedGuestDraft].
     */
    fun evaluateMultiPass(
        primaryFrontText: String,
        secondaryFrontText: String = "",
        backText: String = "",
        qrPayload: String = "",
        todayIso: String,
        extractionLatencyMs: Long
    ): ScannedGuestDraft {
        val pass1 = SmartScanIdParser.parseDocument(
            frontText = primaryFrontText,
            backText = backText,
            todayIso = todayIso,
            extractionLatencyMs = extractionLatencyMs
        )
        val dualPassUsed = secondaryFrontText.isNotBlank()
        val pass2 = if (dualPassUsed) {
            SmartScanIdParser.parseDocument(
                frontText = secondaryFrontText,
                backText = backText,
                todayIso = todayIso,
                extractionLatencyMs = extractionLatencyMs
            )
        } else null

        val correctedKeys = mutableSetOf<String>()
        val extraWarnings = mutableListOf<String>()
        val crossChecks = mutableListOf<CrossValidationCheck>()

        // Merge PAN / Visa specialization if primary parser classified as OTHER_GOV_ID
        val combinedFront = listOf(primaryFrontText, secondaryFrontText).filter { it.isNotBlank() }.joinToString("\n")
        val combinedAll = listOf(combinedFront, backText).filter { it.isNotBlank() }.joinToString("\n")
        val upperAll = combinedAll.uppercase()

        var docType = pass1.documentType
        var maskedNo = pass1.maskedDocumentNumber
        var suffix = pass1.documentSuffix
        var fullName = pass1.fullName.ifBlank { pass2?.fullName.orEmpty() }
        var dobIso = pass1.dobIso.ifBlank { pass2?.dobIso.orEmpty() }
        var expiryIso = pass1.documentExpiryIso.ifBlank { pass2?.documentExpiryIso.orEmpty() }
        var address = pass1.address.ifBlank { pass2?.address.orEmpty() }
        var nationality = pass1.nationality.ifBlank { pass2?.nationality.orEmpty() }
        var gender = pass1.gender.ifBlank { pass2?.gender.orEmpty() }

        // Detect PAN Card or Visa when applicable
        if (docType == IdDocumentType.OTHER_GOV_ID) {
            val panHit = extractPanWithCorrection(combinedFront)
            if (panHit != null && (upperAll.contains("INCOME TAX") || upperAll.contains("PERMANENT ACCOUNT") || upperAll.contains("PAN"))) {
                docType = IdDocumentType.PAN_CARD
                maskedNo = SmartScanIdParser.maskDocumentNumber(panHit.first, IdDocumentType.PAN_CARD)
                suffix = panHit.first.takeLast(4)
                if (panHit.second) correctedKeys += "maskedDocumentNumber"
            } else if (upperAll.contains("VISA") && (upperAll.contains("ENTRY") || upperAll.contains("PERMIT") || upperAll.contains("VALID"))) {
                docType = IdDocumentType.VISA
            }
        }

        // Fill missing masked number from Pass 2 (never overwrite valid Pass 1 checksum!)
        if (maskedNo.isBlank() && pass2 != null && pass2.maskedDocumentNumber.isNotBlank()) {
            maskedNo = pass2.maskedDocumentNumber
            suffix = pass2.documentSuffix
        }

        // Postal PIN extraction with context-aware numeric repair (back -> address -> full scan -> QR)
        val qrHintsPre = extractHintsFromQr(qrPayload)
        val pinCandidate = listOf(backText, address, combinedAll)
            .map { extractPostalCode(it) }
            .firstOrNull { it.first.isNotBlank() }
            ?: (qrHintsPre["pin"].orEmpty() to false)
        val postalCode = pinCandidate.first
        val pinCorrected = pinCandidate.second
        if (pinCorrected && postalCode.isNotBlank()) correctedKeys += "postalCode"

        // Cross-check 1: Passport MRZ vs visual printed zone
        val mrzOk = pass1.mrzChecksumValid ?: pass2?.mrzChecksumValid
        if (docType == IdDocumentType.INDIAN_PASSPORT || docType == IdDocumentType.INTERNATIONAL_PASSPORT) {
            if (mrzOk != null) {
                crossChecks += CrossValidationCheck(
                    label = "MRZ Check Digits (ICAO 9303)",
                    passed = mrzOk,
                    detail = if (mrzOk) "Passport number, DOB & expiry check digits match." else "One or more MRZ check digits failed."
                )
            }
            if (fullName.isNotBlank() && primaryFrontText.lines().size > 2) {
                val surname = fullName.substringAfterLast(' ').uppercase()
                val visualMatches = surname.length >= 3 && primaryFrontText.uppercase().lines()
                    .filterNot { it.contains("<<") }
                    .any { it.contains(surname) }
                crossChecks += CrossValidationCheck(
                    label = "MRZ ↔ Visual Text",
                    passed = if (visualMatches) true else null,
                    detail = if (visualMatches) "Surname matches printed passport line." else "Verify visual name against MRZ manually."
                )
            }
        }

        // Cross-check 2: Aadhaar Verhoeff checksum
        val verhoeffOk = pass1.verhoeffChecksumValid ?: pass2?.verhoeffChecksumValid
        if (docType == IdDocumentType.AADHAAR && verhoeffOk != null) {
            crossChecks += CrossValidationCheck(
                label = "Aadhaar Verhoeff Checksum",
                passed = verhoeffOk,
                detail = if (verhoeffOk) "Number structure passed Verhoeff checksum (masked)." else "Checksum mismatch — verify last 4 digits visually."
            )
        }

        // Cross-check 3: Dual-pass agreement
        if (pass2 != null) {
            val nameAgree = pass1.fullName.isNotBlank() && pass1.fullName.equals(pass2.fullName, ignoreCase = true)
            val idAgree = pass1.documentSuffix.isNotBlank() && pass1.documentSuffix == pass2.documentSuffix
            crossChecks += CrossValidationCheck(
                label = "Dual-Pass OCR Agreement",
                passed = nameAgree && idAgree,
                detail = when {
                    nameAgree && idAgree -> "Original & enhanced contrast passes agreed on name and ID suffix."
                    !nameAgree && !idAgree -> "Passes disagreed — review name and ID number carefully."
                    !nameAgree -> "Name differed between passes — verify visually."
                    else -> "ID suffix differed between passes — verify last 4 digits."
                }
            )
        }

        // Cross-check 4: QR Payload cross-verification
        val qrHints = extractHintsFromQr(qrPayload)
        val qrDetected = qrPayload.isNotBlank()
        if (qrDetected) {
            val qrSuffix = qrHints["suffix"]
            val qrName = qrHints["name"]
            if (!qrSuffix.isNullOrBlank() && suffix.isNotBlank()) {
                val match = qrSuffix == suffix
                crossChecks += CrossValidationCheck(
                    label = "QR ↔ OCR ID Suffix",
                    passed = match,
                    detail = if (match) "QR code matches printed last 4 digits (••••$suffix)." else "QR suffix differs from OCR — verify card manually."
                )
            }
            if (fullName.isBlank() && !qrName.isNullOrBlank()) fullName = qrName
            if (dobIso.isBlank() && !qrHints["dob"].isNullOrBlank()) dobIso = qrHints["dob"].orEmpty()
        }

        // Cross-check 5: Front vs Back completeness
        if (docType.supportsBackSide) {
            crossChecks += CrossValidationCheck(
                label = "Front + Back Coverage",
                passed = if (backText.isNotBlank() && address.isNotBlank()) true else null,
                detail = if (backText.isNotBlank()) "Back side captured and merged." else "Back side optional — scan for full address."
            )
        }

        // Date sanity checks: future DOB, expired ID, underage warning
        val isExpired = todayIso.isNotBlank() && isValidIsoDate(expiryIso) && expiryIso < todayIso
        if (isExpired) {
            crossChecks += CrossValidationCheck("Document Validity", false, "Document appears expired ($expiryIso).")
            extraWarnings += "Document appears EXPIRED ($expiryIso)."
        } else if (isValidIsoDate(expiryIso)) {
            crossChecks += CrossValidationCheck("Document Validity", true, "Valid until $expiryIso.")
        }
        if (todayIso.isNotBlank() && isValidIsoDate(dobIso)) {
            if (dobIso > todayIso) {
                crossChecks += CrossValidationCheck("DOB Sanity", false, "DOB cannot be in the future ($dobIso).")
                extraWarnings += "Invalid DOB detected — please correct."
            } else {
                val age = runCatching { Period.between(LocalDate.parse(dobIso), LocalDate.parse(todayIso)).years }.getOrNull()
                if (age != null && age < 18) {
                    extraWarnings += "Guest appears under 18 ($age yrs). Ensure accompanying adult registration."
                }
            }
        }

        // Build calibrated per-field confidence scores (NEVER AI-invented!)
        val dualNameAgree = pass2 != null && pass1.fullName.isNotBlank() && pass1.fullName.equals(pass2.fullName, ignoreCase = true)
        val dualIdAgree = pass2 != null && pass1.documentSuffix.isNotBlank() && pass1.documentSuffix == pass2.documentSuffix
        val dualDobAgree = pass2 != null && pass1.dobIso.isNotBlank() && pass1.dobIso == pass2.dobIso
        val qrIdMatch = !qrHints["suffix"].isNullOrBlank() && qrHints["suffix"] == suffix

        val assessments = linkedMapOf<String, FieldAssessment>()
        assessments["fullName"] = scoreField(
            key = "fullName",
            label = "Full Legal Name",
            present = fullName.length >= 3,
            baseScore = when {
                mrzOk == true -> 95
                dualNameAgree -> 96
                fullName.length >= 5 -> 86
                fullName.isNotBlank() -> 72
                else -> 0
            },
            penalty = if ("fullName" in correctedKeys) 18 else 0,
            reason = when {
                fullName.isBlank() -> "Missing — enter legal name"
                mrzOk == true -> "Extracted from verified MRZ"
                dualNameAgree -> "Matched across dual OCR passes"
                else -> "Verify exact spelling against ID"
            }
        )
        assessments["maskedDocumentNumber"] = scoreField(
            key = "maskedDocumentNumber",
            label = "Document Number (Masked)",
            present = maskedNo.isNotBlank(),
            baseScore = when {
                mrzOk == true || verhoeffOk == true || qrIdMatch -> 98
                dualIdAgree -> 95
                maskedNo.isNotBlank() -> 84
                else -> 0
            },
            penalty = if ("maskedDocumentNumber" in correctedKeys) 15 else 0,
            reason = when {
                maskedNo.isBlank() -> "Missing — enter last 4 chars"
                qrIdMatch -> "Verified against QR code"
                mrzOk == true -> "ICAO 9303 MRZ check digit passed"
                verhoeffOk == true -> "Verhoeff checksum passed (masked)"
                "maskedDocumentNumber" in correctedKeys -> "Character ambiguity auto-normalized — review"
                else -> "Verify last 4 characters"
            }
        )
        assessments["dobIso"] = scoreField(
            key = "dobIso",
            label = "Date of Birth",
            present = dobIso.isNotBlank(),
            baseScore = when {
                !isValidIsoDate(dobIso) && dobIso.isNotBlank() -> 65
                todayIso.isNotBlank() && isValidIsoDate(dobIso) && dobIso > todayIso -> 35
                mrzOk == true -> 98
                dualDobAgree -> 95
                isValidIsoDate(dobIso) -> 85
                else -> 0
            },
            penalty = 0,
            reason = when {
                dobIso.isBlank() -> "Missing — enter YYYY-MM-DD"
                mrzOk == true -> "MRZ check digit passed"
                !isValidIsoDate(dobIso) -> "Partial year/date — verify exact DOB"
                else -> "Confirm against ID card"
            }
        )
        assessments["address"] = scoreField(
            key = "address",
            label = "Address",
            present = address.isNotBlank(),
            baseScore = if (address.length >= 16) 86 else if (address.isNotBlank()) 72 else 0,
            penalty = 0,
            reason = if (address.isNotBlank()) "Extracted from ID — confirm street & city" else "Optional — scan back side if needed"
        )
        assessments["postalCode"] = scoreField(
            key = "postalCode",
            label = "Postal PIN",
            present = postalCode.isNotBlank(),
            baseScore = if (postalCode.length == 6 && !pinCorrected) 90 else if (pinCorrected) 72 else 0,
            penalty = 0,
            reason = when {
                postalCode.isBlank() -> "Optional"
                pinCorrected -> "Digit ambiguity corrected — verify PIN"
                else -> "6-digit Indian PIN format valid"
            }
        )

        val confidenceMap = assessments.mapValues { it.value.level }
        val route = decideNextRoute(
            pass1.copy(fullName = fullName, maskedDocumentNumber = maskedNo, dobIso = dobIso, address = address),
            hasBackText = backText.isNotBlank()
        )
        val mergedWarnings = (pass1.warnings + extraWarnings).distinct()

        return ScannedGuestDraft(
            documentType = docType,
            fullName = fullName,
            dobIso = dobIso,
            gender = gender,
            nationality = nationality,
            maskedDocumentNumber = maskedNo,
            documentSuffix = suffix,
            documentExpiryIso = expiryIso,
            address = address,
            postalCode = postalCode,
            issuingCountryCode = pass1.issuingCountryCode,
            frontScanned = primaryFrontText.isNotBlank(),
            backScanned = backText.isNotBlank(),
            qrDetected = qrDetected,
            dualPassUsed = dualPassUsed,
            mrzChecksumValid = mrzOk,
            verhoeffChecksumValid = verhoeffOk,
            isExpired = isExpired,
            ocrEngineLabel = buildString {
                append("ML Kit On-Device")
                if (dualPassUsed) append(" · Dual-Pass")
                if (qrDetected) append(" + QR")
            },
            routeDecision = if (dualPassUsed && route == AdaptiveRouteDecision.RUN_SECONDARY_OCR) {
                AdaptiveRouteDecision.PROCEED
            } else route,
            extractionLatencyMs = extractionLatencyMs,
            confidenceMap = confidenceMap,
            fieldAssessments = assessments,
            crossChecks = crossChecks,
            correctedFieldKeys = correctedKeys,
            warnings = mergedWarnings
        )
    }

    private fun scoreField(
        key: String,
        label: String,
        present: Boolean,
        baseScore: Int,
        penalty: Int,
        reason: String
    ): FieldAssessment {
        if (!present) {
            val optional = key == "address" || key == "postalCode"
            return FieldAssessment(
                fieldKey = key,
                label = label,
                scorePct = 0,
                level = FieldConfidence.MISSING,
                autoAccepted = false,
                requiresReview = !optional,
                reason = reason
            )
        }
        val finalScore = (baseScore - penalty).coerceIn(10, 99)
        val level = when {
            finalScore >= ScannedGuestDraft.AUTO_ACCEPT_THRESHOLD_PCT -> FieldConfidence.HIGH
            finalScore >= 75 -> FieldConfidence.MEDIUM
            else -> FieldConfidence.LOW
        }
        val autoOk = finalScore >= ScannedGuestDraft.AUTO_ACCEPT_THRESHOLD_PCT
        return FieldAssessment(
            fieldKey = key,
            label = label,
            scorePct = finalScore,
            level = level,
            autoAccepted = autoOk,
            requiresReview = !autoOk,
            reason = reason
        )
    }
}
