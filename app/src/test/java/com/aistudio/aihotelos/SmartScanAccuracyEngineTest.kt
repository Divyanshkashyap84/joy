package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.AdaptiveRouteDecision
import com.aistudio.aihotelos.data.FieldConfidence
import com.aistudio.aihotelos.data.IdDocumentType
import com.aistudio.aihotelos.data.SmartScanAccuracyEngine
import com.aistudio.aihotelos.data.SmartScanIdParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartScanAccuracyEngineTest {

    @Test
    fun repairDigitsOnly_resolvesCommonOcrAmbiguities() {
        assertEquals("00112568", SmartScanAccuracyEngine.repairDigitsOnly("OQILZSGb"))
        assertEquals("0012568", SmartScanAccuracyEngine.repairDigitsOnly("ODIZSGB"))
        assertEquals("560001", SmartScanAccuracyEngine.repairDigitsOnly("S6OO0I"))
    }

    @Test
    fun repairLettersOnly_resolvesCommonOcrAmbiguities() {
        assertEquals("OIZSGB", SmartScanAccuracyEngine.repairLettersOnly("012568"))
        assertEquals("ABCPK", SmartScanAccuracyEngine.repairLettersOnly("ABCPK"))
    }

    @Test
    fun extractPanWithCorrection_recoversNoisyDigitsAndFlagsCorrection() {
        val clean = SmartScanAccuracyEngine.extractPanWithCorrection("INCOME TAX DEPARTMENT\nABCDE1234F")
        assertNotNull(clean)
        assertEquals("ABCDE1234F", clean?.first)
        assertFalse(clean?.second ?: true)

        val noisy = SmartScanAccuracyEngine.extractPanWithCorrection("PERMANENT ACCOUNT NUMBER\nA8CDE12O4F")
        assertNotNull(noisy)
        assertEquals("ABCDE1204F", noisy?.first)
        assertTrue(noisy?.second ?: false)
    }

    @Test
    fun extractPostalCode_extractsCleanAndRepairedIndianPin() {
        val clean = SmartScanAccuracyEngine.extractPostalCode("MG Road, Bengaluru 560001")
        assertEquals("560001", clean.first)
        assertFalse(clean.second)

        val repaired = SmartScanAccuracyEngine.extractPostalCode("Indiranagar, Bengaluru S6OO38")
        assertEquals("560038", repaired.first)
        assertTrue(repaired.second)
    }

    @Test
    fun evaluateMultiPass_panCardClassifiedAndAutoMasksAndFlagsNormalizedNumber() {
        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = """
                INCOME TAX DEPARTMENT
                PERMANENT ACCOUNT NUMBER
                Name: Rohan Kulkarni
                A8CDE12O4F
                14/08/1991
            """.trimIndent(),
            todayIso = "2026-12-23",
            extractionLatencyMs = 42L
        )
        assertEquals(IdDocumentType.PAN_CARD, draft.documentType)
        assertTrue(draft.maskedDocumentNumber.endsWith("204F"))
        assertFalse(draft.maskedDocumentNumber.contains("ABCDE"))
        assertTrue("maskedDocumentNumber" in draft.correctedFieldKeys)
        assertTrue(draft.fieldAssessments["maskedDocumentNumber"]?.requiresReview == true)
    }

    @Test
    fun evaluateMultiPass_visaDocumentDetected() {
        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = """
                INDIA E-VISA
                ENTRY PERMIT
                VALID UNTIL 15/06/2027
                Name: Clara Bennett
                DOB 22/04/1988
            """.trimIndent(),
            todayIso = "2026-12-23",
            extractionLatencyMs = 31L
        )
        assertEquals(IdDocumentType.VISA, draft.documentType)
    }

    @Test
    fun evaluateMultiPass_dualPassAgreementBoostsConfidenceAndMarksAutoAccepted() {
        val front = """
            UNIQUE IDENTIFICATION AUTHORITY OF INDIA
            Name: Meera Nair
            DOB: 12/05/1990
            Female
            XXXX XXXX 4829
        """.trimIndent()

        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = front,
            secondaryFrontText = front,
            backText = "Address: 14 Lake View, Kochi, Kerala 682011",
            qrPayload = """<PrintLetterBarcodeData uid="999988884829" name="Meera Nair" dob="1990-05-12" pc="682011" />""",
            todayIso = "2026-12-23",
            extractionLatencyMs = 68L
        )

        assertTrue(draft.dualPassUsed)
        assertTrue(draft.qrDetected)
        assertEquals("682011", draft.postalCode)
        // Must NEVER store raw 12-digit UID from QR
        assertEquals("XXXX-XXXX-4829", draft.maskedDocumentNumber)
        assertTrue((draft.fieldAssessments["fullName"]?.scorePct ?: 0) >= 95)
        assertTrue(draft.fieldAssessments["fullName"]?.autoAccepted == true)
        assertTrue(draft.fieldAssessments["maskedDocumentNumber"]?.autoAccepted == true)
        assertTrue(draft.crossChecks.any { it.label == "Dual-Pass OCR Agreement" && it.passed == true })
        assertTrue(draft.crossChecks.any { it.label == "QR ↔ OCR ID Suffix" && it.passed == true })
    }

    @Test
    fun evaluateMultiPass_dualPassDisagreementPenalizesAndNeverSilentlyMutatesLegalName() {
        val pass1 = """
            UNIQUE IDENTIFICATION AUTHORITY OF INDIA
            Name: Karnal Sharma
            DOB: 03/09/1994
            XXXX XXXX 1234
        """.trimIndent()
        val pass2 = """
            UNIQUE IDENTIFICATION AUTHORITY OF INDIA
            Name: Komal Sharma
            DOB: 03/09/1994
            XXXX XXXX 5678
        """.trimIndent()

        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = pass1,
            secondaryFrontText = pass2,
            todayIso = "2026-12-23",
            extractionLatencyMs = 95L
        )

        // Legal name MUST NOT be silently mutated (pass 1 kept verbatim for receptionist review)
        assertEquals("Karnal Sharma", draft.fullName)
        assertTrue(draft.crossChecks.any { it.label == "Dual-Pass OCR Agreement" && it.passed == false })
        assertTrue(draft.fieldAssessments["fullName"]?.requiresReview == true)
        assertTrue(draft.fieldAssessments["maskedDocumentNumber"]?.requiresReview == true)
    }

    @Test
    fun evaluateMultiPass_qrSuffixMismatchFlaggedAsConflict() {
        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = """
                AADHAAR
                Name: Vikram Patel
                DOB: 19/01/1989
                XXXX XXXX 1111
            """.trimIndent(),
            qrPayload = """<PrintLetterBarcodeData uid="222233339999" name="Vikram Patel" />""",
            todayIso = "2026-12-23",
            extractionLatencyMs = 45L
        )
        assertTrue(draft.crossChecks.any { it.label == "QR ↔ OCR ID Suffix" && it.passed == false })
    }

    @Test
    fun evaluateMultiPass_passportMrzCrossChecksAndFutureDobAndUnderageWarnings() {
        val l1 = "P<INDMEHTA<<AARAV<<<<<<<<<<<<<<<<<<<<<<<<<<<"
        val pass = "Z9876543<"
        val dob = "900715"
        val exp = "220101" // expired relative to 2026-12-23
        val l2 = pass +
            SmartScanIdParser.computeMrzCheckDigit(pass) +
            "IND" +
            dob +
            SmartScanIdParser.computeMrzCheckDigit(dob) +
            "M" +
            exp +
            SmartScanIdParser.computeMrzCheckDigit(exp) +
            "<<<<<<<<<<<<<<0"
        val fullMrzText = "REPUBLIC OF INDIA\nSURNAME: MEHTA\n$l1\n$l2"

        val draft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = fullMrzText,
            todayIso = "2026-12-23",
            extractionLatencyMs = 28L
        )
        assertEquals(IdDocumentType.INDIAN_PASSPORT, draft.documentType)
        assertTrue(draft.mrzChecksumValid == true)
        assertTrue(draft.isExpired)
        assertTrue(draft.crossChecks.any { it.label == "MRZ Check Digits (ICAO 9303)" && it.passed == true })
        assertTrue(draft.crossChecks.any { it.label == "MRZ ↔ Visual Text" && it.passed == true })
        assertTrue(draft.crossChecks.any { it.label == "Document Validity" && it.passed == false })

        // Future DOB check
        val futureDobDraft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = "GOVERNMENT ID\nName: Test Guest\nDOB: 01/01/2030",
            todayIso = "2026-12-23",
            extractionLatencyMs = 15L
        )
        assertTrue(futureDobDraft.crossChecks.any { it.label == "DOB Sanity" && it.passed == false })
        assertEquals(FieldConfidence.LOW, futureDobDraft.fieldAssessments["dobIso"]?.level)

        // Underage check (<18)
        val minorDraft = SmartScanAccuracyEngine.evaluateMultiPass(
            primaryFrontText = "AADHAAR\nName: Kabir Rao\nDOB: 10/06/2015\nXXXX XXXX 4321",
            todayIso = "2026-12-23",
            extractionLatencyMs = 15L
        )
        assertTrue(minorDraft.warnings.any { it.contains("under 18", ignoreCase = true) })
    }

    @Test
    fun decideNextRoute_routesProceedSecondaryAndRecaptureProperly() {
        val emptyDraft = SmartScanIdParser.parseDocument(frontText = "", todayIso = "2026-12-23")
        assertEquals(AdaptiveRouteDecision.REQUEST_RECAPTURE, SmartScanAccuracyEngine.decideNextRoute(emptyDraft, false))

        val uncertainDraft = SmartScanIdParser.parseDocument(
            frontText = "AADHAAR\nName: Anita Joshi\nDOB: 05/03/1992",
            todayIso = "2026-12-23"
        )
        assertEquals(AdaptiveRouteDecision.RUN_SECONDARY_OCR, SmartScanAccuracyEngine.decideNextRoute(uncertainDraft, false))

        val mrzDraft = SmartScanIdParser.parseDocument(
            frontText = "P<INDNAIR<<DEV<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<\n" +
                "K1234567<" + SmartScanIdParser.computeMrzCheckDigit("K1234567<") +
                "IND" + "880412" + SmartScanIdParser.computeMrzCheckDigit("880412") +
                "M" + "320411" + SmartScanIdParser.computeMrzCheckDigit("320411") + "<<<<<<<<<<<<<<0",
            todayIso = "2026-12-23"
        )
        assertEquals(AdaptiveRouteDecision.PROCEED, SmartScanAccuracyEngine.decideNextRoute(mrzDraft, false))
        assertNull(mrzDraft.verhoeffChecksumValid)
    }

    @Test
    fun extractHintsFromQr_neverRetainsFullTwelveDigitAadhaar() {
        val hints = SmartScanAccuracyEngine.extractHintsFromQr(
            """<PrintLetterBarcodeData uid="492817364512" name="Priya Verma" dob="1995-02-14" pc="400001" />"""
        )
        assertEquals("4512", hints["suffix"])
        assertEquals("Priya Verma", hints["name"])
        assertEquals("1995-02-14", hints["dob"])
        assertEquals("400001", hints["pin"])
        assertFalse(hints.values.any { it.contains("492817364512") })
    }
}
