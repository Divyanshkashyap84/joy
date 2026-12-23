package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.IdDocumentType
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.SmartScanIdParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartScanIdParserTest {

    @Test
    fun parseDocument_validIndianPassportMrz_extractsFieldsAndValidatesCheckDigits() {
        // Synthetic ICAO 9303 TD3 test fixture with valid check digits
        val passNo = "Z1234567<"
        val passCheck = SmartScanIdParser.computeMrzCheckDigit(passNo)
        val dob = "900514"
        val dobCheck = SmartScanIdParser.computeMrzCheckDigit(dob)
        val exp = "300820"
        val expCheck = SmartScanIdParser.computeMrzCheckDigit(exp)
        val line1 = "P<INDSHARMA<<PRIYA<<<<<<<<<<<<<<<<<<<<<<<<<<"
        val line2 = "${passNo}${passCheck}IND${dob}${dobCheck}F${exp}${expCheck}<<<<<<<<<<<<<<00"

        val draft = SmartScanIdParser.parseDocument(
            frontText = "$line1\n$line2",
            todayIso = "2026-12-23"
        )

        assertEquals(IdDocumentType.INDIAN_PASSPORT, draft.documentType)
        assertEquals("Priya Sharma", draft.fullName)
        assertEquals("1990-05-14", draft.dobIso)
        assertEquals("2030-08-20", draft.documentExpiryIso)
        assertEquals("Indian", draft.nationality)
        assertEquals("Female", draft.gender)
        assertEquals(true, draft.mrzChecksumValid)
        assertFalse(draft.isExpired)
        assertTrue(draft.maskedDocumentNumber.endsWith("4567"))
    }

    @Test
    fun parseDocument_expiredPassport_flagsWarning() {
        val passNo = "A9876543<"
        val line1 = "P<GBRDAVIS<<JAMES<<<<<<<<<<<<<<<<<<<<<<<<<<<"
        val line2 = "${passNo}${SmartScanIdParser.computeMrzCheckDigit(passNo)}GBR850101${SmartScanIdParser.computeMrzCheckDigit("850101")}M200101${SmartScanIdParser.computeMrzCheckDigit("200101")}<<<<<<<<<<<<<<00"

        val draft = SmartScanIdParser.parseDocument(frontText = "$line1\n$line2", todayIso = "2026-12-23")
        assertEquals(IdDocumentType.INTERNATIONAL_PASSPORT, draft.documentType)
        assertEquals("British", draft.nationality)
        assertTrue(draft.isExpired)
        assertTrue(draft.warnings.any { it.contains("EXPIRED", ignoreCase = true) })
    }

    @Test
    fun parseDocument_aadhaar_masksNumberAndNeverRetainsRawDigits() {
        val front = """
            Government of India
            Rohan Kulkarni
            DOB: 12/04/1992
            Male
            1234 5678 9012
            UIDAI
        """.trimIndent()
        val back = """
            Unique Identification Authority of India
            Address: 14 Ashram Road, Ahmedabad, Gujarat 380009
        """.trimIndent()

        val draft = SmartScanIdParser.parseDocument(frontText = front, backText = back)
        assertEquals(IdDocumentType.AADHAAR, draft.documentType)
        assertEquals("XXXX-XXXX-9012", draft.maskedDocumentNumber)
        assertEquals("9012", draft.documentSuffix)
        assertFalse(draft.safeStorageIdDocument.contains("1234"))
        assertFalse(draft.safeStorageIdDocument.contains("5678"))
        assertEquals("1992-04-12", draft.dobIso)
        assertTrue(draft.address.contains("Ashram Road"))
    }

    @Test
    fun parseDocument_voterIdAndDrivingLicence_extractedProperly() {
        val voter = SmartScanIdParser.parseDocument(
            frontText = "ELECTION COMMISSION OF INDIA\nMeera Desai\nABC1234567\nFemale\nDOB: 01/03/1988"
        )
        assertEquals(IdDocumentType.VOTER_ID, voter.documentType)
        assertTrue(voter.maskedDocumentNumber.endsWith("4567"))

        val dl = SmartScanIdParser.parseDocument(
            frontText = "DRIVING LICENCE\nGJ01 20180012345\nVikram Joshi\n15/06/1985\nValid Till 14/06/2035",
            todayIso = "2026-12-23"
        )
        assertEquals(IdDocumentType.DRIVING_LICENCE, dl.documentType)
        assertEquals("1985-06-15", dl.dobIso)
        assertEquals("2035-06-14", dl.documentExpiryIso)
        assertFalse(dl.isExpired)
    }

    @Test
    fun findDuplicateGuestsAndReservations_matchesAccurately() {
        val draft = SmartScanIdParser.parseDocument("Government of India\nPriya Sharma\nXXXX XXXX 4567\nUIDAI")
        val guests = listOf(
            GuestEntity(id = "g1", fullName = "Priya Sharma", idDocument = "AADHAAR:XXXX-XXXX-4567")
        )
        val reservations = listOf(
            ReservationEntity(
                id = "r1", reference = "HG-500", guestId = "g1", guestName = "Priya Sharma",
                roomId = "rm1", roomNumber = "204", roomType = "Deluxe Suite", checkIn = "2026-12-23", checkOut = "2026-12-25",
                status = "confirmed", source = "front_desk", nightlyRate = 7000.0, totalBase = 14000.0,
                gstPercent = 12, gstAmount = 1680.0, totalWithTax = 15680.0
            )
        )
        val dups = SmartScanIdParser.findDuplicateGuests(draft, guests)
        val resMatches = SmartScanIdParser.findMatchingReservations(draft, reservations)
        assertEquals(1, dups.size)
        assertEquals(1, resMatches.size)
        assertEquals("HG-500", resMatches.first().reservation.reference)
    }

    @Test
    fun evaluateLuminanceGrid_detectsLowLightAndGlare() {
        val dark = ByteArray(64 * 64) { 20 }
        val qDark = SmartScanIdParser.evaluateLuminanceGrid(dark, 64, 64)
        assertTrue(qDark.isLowLight)
        assertFalse(qDark.isAcceptable)

        val bright = ByteArray(64 * 64) { 252.toByte() }
        val qBright = SmartScanIdParser.evaluateLuminanceGrid(bright, 64, 64)
        assertTrue(qBright.hasGlare)
        assertFalse(qBright.isAcceptable)
    }
}
