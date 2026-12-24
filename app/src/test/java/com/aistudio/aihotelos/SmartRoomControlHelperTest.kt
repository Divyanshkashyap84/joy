package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.CurtainPreset
import com.aistudio.aihotelos.data.HvacMode
import com.aistudio.aihotelos.data.LightingMood
import com.aistudio.aihotelos.data.SmartRoomControlEntity
import com.aistudio.aihotelos.data.SmartRoomControlHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartRoomControlHelperTest {

    @Test
    fun clampTemp_enforcesBoundsAndHalfDegreeSteps() {
        assertEquals(16.0, SmartRoomControlHelper.clampTemp(12.0), 0.001)
        assertEquals(30.0, SmartRoomControlHelper.clampTemp(36.0), 0.001)
        assertEquals(22.5, SmartRoomControlHelper.clampTemp(22.4), 0.001)
        assertEquals(22.0, SmartRoomControlHelper.clampTemp(22.2), 0.001)
    }

    @Test
    fun stepTemp_wakesOffHvacAndRespectsLimits() {
        val offState = SmartRoomControlEntity(roomNumber = "101", targetTempC = 22.0, hvacMode = HvacMode.OFF.id)
        val stepped = SmartRoomControlHelper.stepTemp(offState, 0.5)
        assertEquals(22.5, stepped.targetTempC, 0.001)
        assertEquals(HvacMode.AUTO.id, stepped.hvacMode)

        val maxed = SmartRoomControlHelper.stepTemp(offState.copy(targetTempC = 30.0), 0.5)
        assertEquals(30.0, maxed.targetTempC, 0.001)
    }

    @Test
    fun applyLightingMood_updatesBrightnessAndWarmth() {
        val initial = SmartRoomControlHelper.defaultStateFor("201")
        val relax = SmartRoomControlHelper.applyLightingMood(initial, LightingMood.RELAX)
        assertEquals("relax", relax.lightingMood)
        assertEquals(45, relax.lightBrightnessPct)
        assertEquals(2600, relax.lightWarmthKelvin)

        val off = SmartRoomControlHelper.applyLightingMood(relax, LightingMood.OFF)
        assertEquals(0, off.lightBrightnessPct)
        assertEquals("off", off.lightingMood)
    }

    @Test
    fun applyCurtainPreset_setsExactBlackoutAndSheerPositions() {
        val initial = SmartRoomControlHelper.defaultStateFor("301")
        val sheer = SmartRoomControlHelper.applyCurtainPreset(initial, CurtainPreset.SHEER_VIEW)
        assertEquals(100, sheer.blackoutCurtainPct)
        assertEquals(0, sheer.sheerCurtainPct)
        assertEquals("Sheer View", SmartRoomControlHelper.curtainSummaryLabel(sheer.blackoutCurtainPct, sheer.sheerCurtainPct))

        val privacy = SmartRoomControlHelper.applyCurtainPreset(sheer, CurtainPreset.PRIVACY_CLOSE)
        assertEquals(0, privacy.blackoutCurtainPct)
        assertEquals(0, privacy.sheerCurtainPct)
        assertEquals("Privacy Closed", SmartRoomControlHelper.curtainSummaryLabel(privacy.blackoutCurtainPct, privacy.sheerCurtainPct))
    }

    @Test
    fun sanitize_clampsOutOfRangeValuesAndNormalizesEnums() {
        val dirty = SmartRoomControlEntity(
            roomNumber = "402",
            targetTempC = 99.0,
            currentTempC = -5.0,
            hvacMode = "invalid",
            fanSpeed = "turbo",
            lightingMood = "disco",
            lightBrightnessPct = 150,
            lightWarmthKelvin = 9000,
            blackoutCurtainPct = -10,
            sheerCurtainPct = 120
        )
        val clean = SmartRoomControlHelper.sanitize(dirty)
        assertEquals(30.0, clean.targetTempC, 0.001)
        assertEquals(10.0, clean.currentTempC, 0.001)
        assertEquals("cool", clean.hvacMode)
        assertEquals("auto", clean.fanSpeed)
        assertEquals("welcome", clean.lightingMood)
        assertEquals(100, clean.lightBrightnessPct)
        assertEquals(5000, clean.lightWarmthKelvin)
        assertEquals(0, clean.blackoutCurtainPct)
        assertEquals(100, clean.sheerCurtainPct)
    }

    @Test
    fun buildRoomSceneSummary_formatsConciseStatusString() {
        val state = SmartRoomControlEntity(
            roomNumber = "101",
            targetTempC = 22.0,
            hvacMode = "cool",
            lightingMood = "relax",
            lightBrightnessPct = 45,
            blackoutCurtainPct = 100,
            sheerCurtainPct = 0
        )
        val summary = SmartRoomControlHelper.buildRoomSceneSummary(state)
        assertTrue(summary.contains("22°C Cool"))
        assertTrue(summary.contains("Relax (45%)"))
        assertTrue(summary.contains("Sheer View"))
    }
}
