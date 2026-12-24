package com.aistudio.aihotelos.data

import java.math.BigDecimal
import java.math.RoundingMode

enum class HvacMode(val id: String, val label: String) {
    COOL("cool", "Cool"),
    AUTO("auto", "Auto"),
    HEAT("heat", "Heat"),
    FAN("fan", "Fan"),
    ECO("eco", "Eco"),
    OFF("off", "Off")
}

enum class FanSpeed(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LOW("low", "Low"),
    MEDIUM("medium", "Med"),
    HIGH("high", "High")
}

enum class LightingMood(
    val id: String,
    val label: String,
    val subtitle: String,
    val brightnessPct: Int,
    val warmthKelvin: Int
) {
    WELCOME("welcome", "Welcome", "Warm amber glow", 70, 3000),
    RELAX("relax", "Relax", "Soft evening hush", 45, 2600),
    READING("reading", "Reading", "Focused crisp beam", 85, 4000),
    BRIGHT("bright", "Bright", "Full daylight fill", 100, 4800),
    SLEEP("sleep", "Sleep", "Gentle night light", 12, 2400),
    OFF("off", "Lights Off", "Total darkness", 0, 2700)
}

enum class CurtainPreset(
    val id: String,
    val label: String,
    val blackoutPct: Int,
    val sheerPct: Int
) {
    OPEN_ALL("open_all", "Open All", 100, 100),
    SHEER_VIEW("sheer_view", "Sheer View", 100, 0),
    HALF_LIGHT("half_light", "Half Light", 50, 50),
    PRIVACY_CLOSE("privacy", "Privacy", 0, 0)
}

/**
 * Pure-Kotlin helper for smart room thermostat clamping, lighting mood presets,
 * motorized curtain presets, and concise room comfort summaries.
 */
object SmartRoomControlHelper {
    const val MIN_TEMP_C = 16.0
    const val MAX_TEMP_C = 30.0
    const val TEMP_STEP_C = 0.5
    const val MIN_KELVIN = 2400
    const val MAX_KELVIN = 5000

    fun defaultStateFor(roomNumber: String): SmartRoomControlEntity =
        SmartRoomControlEntity(roomNumber = roomNumber)

    fun clampTemp(tempC: Double): Double {
        val clamped = tempC.coerceIn(MIN_TEMP_C, MAX_TEMP_C)
        val steps = Math.round(clamped / TEMP_STEP_C)
        return BigDecimal.valueOf(steps * TEMP_STEP_C)
            .setScale(1, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun stepTemp(current: SmartRoomControlEntity, delta: Double): SmartRoomControlEntity =
        current.copy(
            targetTempC = clampTemp(current.targetTempC + delta),
            hvacMode = if (current.hvacMode == HvacMode.OFF.id) HvacMode.AUTO.id else current.hvacMode
        )

    fun hvacModeFor(id: String): HvacMode =
        HvacMode.entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HvacMode.COOL

    fun fanSpeedFor(id: String): FanSpeed =
        FanSpeed.entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FanSpeed.AUTO

    fun lightingMoodFor(id: String): LightingMood =
        LightingMood.entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LightingMood.WELCOME

    fun applyLightingMood(current: SmartRoomControlEntity, mood: LightingMood): SmartRoomControlEntity =
        current.copy(
            lightingMood = mood.id,
            lightBrightnessPct = mood.brightnessPct,
            lightWarmthKelvin = mood.warmthKelvin
        )

    fun applyCurtainPreset(current: SmartRoomControlEntity, preset: CurtainPreset): SmartRoomControlEntity =
        current.copy(
            blackoutCurtainPct = preset.blackoutPct.coerceIn(0, 100),
            sheerCurtainPct = preset.sheerPct.coerceIn(0, 100)
        )

    fun sanitize(control: SmartRoomControlEntity): SmartRoomControlEntity =
        control.copy(
            targetTempC = clampTemp(control.targetTempC),
            currentTempC = BigDecimal.valueOf(control.currentTempC.coerceIn(10.0, 42.0))
                .setScale(1, RoundingMode.HALF_UP).toDouble(),
            hvacMode = hvacModeFor(control.hvacMode).id,
            fanSpeed = fanSpeedFor(control.fanSpeed).id,
            lightingMood = lightingMoodFor(control.lightingMood).id,
            lightBrightnessPct = control.lightBrightnessPct.coerceIn(0, 100),
            lightWarmthKelvin = control.lightWarmthKelvin.coerceIn(MIN_KELVIN, MAX_KELVIN),
            blackoutCurtainPct = control.blackoutCurtainPct.coerceIn(0, 100),
            sheerCurtainPct = control.sheerCurtainPct.coerceIn(0, 100)
        )

    fun formatTempC(tempC: Double): String {
        val bd = BigDecimal.valueOf(tempC).setScale(1, RoundingMode.HALF_UP)
        val stripped = bd.stripTrailingZeros()
        return if (stripped.scale() <= 0) "${stripped.toPlainString()}°C" else "${bd.toPlainString()}°C"
    }

    fun tempProgressFraction(tempC: Double): Float =
        ((clampTemp(tempC) - MIN_TEMP_C) / (MAX_TEMP_C - MIN_TEMP_C)).toFloat().coerceIn(0f, 1f)

    fun curtainSummaryLabel(blackoutPct: Int, sheerPct: Int): String = when {
        blackoutPct == 0 && sheerPct == 0 -> "Privacy Closed"
        blackoutPct >= 95 && sheerPct >= 95 -> "Fully Open"
        blackoutPct >= 95 && sheerPct <= 5 -> "Sheer View"
        blackoutPct in 40..60 && sheerPct in 40..60 -> "Half Light"
        else -> "Blackout ${blackoutPct}% · Sheer ${sheerPct}%"
    }

    fun buildRoomSceneSummary(control: SmartRoomControlEntity): String {
        val hvac = hvacModeFor(control.hvacMode)
        val mood = lightingMoodFor(control.lightingMood)
        val hvacText = if (hvac == HvacMode.OFF) "AC Off" else "${formatTempC(control.targetTempC)} ${hvac.label}"
        val lightText = if (control.lightBrightnessPct == 0 || mood == LightingMood.OFF) {
            "Lights Off"
        } else {
            "${mood.label} (${control.lightBrightnessPct}%)"
        }
        val curtainText = curtainSummaryLabel(control.blackoutCurtainPct, control.sheerCurtainPct)
        return "$hvacText · $lightText · $curtainText"
    }
}
