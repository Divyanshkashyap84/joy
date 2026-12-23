package com.aistudio.aihotelos.data

enum class IdDocumentType(
    val displayLabel: String,
    val shortCode: String,
    val supportsBackSide: Boolean,
    val requiresMasking: Boolean
) {
    AADHAAR("Aadhaar Card", "AADHAAR", supportsBackSide = true, requiresMasking = true),
    INDIAN_PASSPORT("Indian Passport", "IND-PASSPORT", supportsBackSide = false, requiresMasking = true),
    INTERNATIONAL_PASSPORT("International Passport", "INT-PASSPORT", supportsBackSide = false, requiresMasking = true),
    DRIVING_LICENCE("Driving Licence", "DL", supportsBackSide = true, requiresMasking = true),
    VOTER_ID("Voter ID (EPIC)", "VOTER", supportsBackSide = true, requiresMasking = true),
    PAN_CARD("PAN Card", "PAN", supportsBackSide = false, requiresMasking = true),
    VISA("Visa Document", "VISA", supportsBackSide = false, requiresMasking = true),
    OTHER_GOV_ID("Government ID", "GOV-ID", supportsBackSide = true, requiresMasking = true)
}

enum class FieldConfidence {
    HIGH,
    MEDIUM,
    LOW,
    MISSING
}

enum class AdaptiveRouteDecision {
    PROCEED,
    RUN_SECONDARY_OCR,
    REQUEST_RECAPTURE
}

data class FieldAssessment(
    val fieldKey: String,
    val label: String,
    val scorePct: Int, // 0..99 heuristic confidence calibrated by real signals (NOT AI-invented)
    val level: FieldConfidence,
    val autoAccepted: Boolean,
    val requiresReview: Boolean,
    val reason: String
)

data class CrossValidationCheck(
    val label: String,
    val passed: Boolean?, // true = match, false = conflict, null = not applicable/unavailable
    val detail: String
)

/**
 * Privacy-minimized guest identity draft extracted strictly on-device.
 * NEVER retains full unmasked Aadhaar numbers.
 */
data class ScannedGuestDraft(
    val documentType: IdDocumentType = IdDocumentType.OTHER_GOV_ID,
    val fullName: String = "",
    val dobIso: String = "",
    val gender: String = "",
    val nationality: String = "",
    val maskedDocumentNumber: String = "",
    val documentSuffix: String = "", // last 4 digits/chars only for duplicate check
    val documentExpiryIso: String = "",
    val address: String = "",
    val postalCode: String = "",
    val issuingCountryCode: String = "",
    val frontScanned: Boolean = false,
    val backScanned: Boolean = false,
    val qrDetected: Boolean = false,
    val dualPassUsed: Boolean = false,
    val mrzChecksumValid: Boolean? = null,
    val verhoeffChecksumValid: Boolean? = null,
    val isExpired: Boolean = false,
    val ocrEngineLabel: String = "ML Kit On-Device (Latin + Devanagari + QR)",
    val routeDecision: AdaptiveRouteDecision = AdaptiveRouteDecision.PROCEED,
    val extractionLatencyMs: Long = 0L,
    val confidenceMap: Map<String, FieldConfidence> = emptyMap(),
    val fieldAssessments: Map<String, FieldAssessment> = emptyMap(),
    val crossChecks: List<CrossValidationCheck> = emptyList(),
    val correctedFieldKeys: Set<String> = emptySet(),
    val warnings: List<String> = emptyList()
) {
    /** Formatted value safe to persist in `GuestEntity.idDocument` (never raw Aadhaar). */
    val safeStorageIdDocument: String
        get() = if (maskedDocumentNumber.isBlank()) "" else "${documentType.shortCode}:$maskedDocumentNumber"

    val fieldsRequiringReview: List<FieldAssessment>
        get() = fieldAssessments.values.filter { it.requiresReview }

    companion object {
        const val AUTO_ACCEPT_THRESHOLD_PCT = 95
    }
}

data class FrameQualityMetrics(
    val luminanceAvg: Double,
    val glareRatio: Double,
    val sharpnessScore: Double,
    val isLowLight: Boolean,
    val hasGlare: Boolean,
    val isBlurry: Boolean,
    val isAcceptable: Boolean,
    val guidanceHint: String
)

data class DuplicateGuestMatch(
    val guest: GuestEntity,
    val matchReason: String
)

data class SmartReservationMatch(
    val reservation: ReservationEntity,
    val matchReason: String
)
