package com.aistudio.aihotelos.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Blinds
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ModeFanOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.CurtainPreset
import com.aistudio.aihotelos.data.FanSpeed
import com.aistudio.aihotelos.data.HvacMode
import com.aistudio.aihotelos.data.LightingMood
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.SmartRoomControlEntity
import com.aistudio.aihotelos.data.SmartRoomControlHelper
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartRoomControlSheet(
    rooms: List<RoomEntity>,
    controls: List<SmartRoomControlEntity>,
    preselectedRoom: RoomEntity? = null,
    onUpdateControl: (SmartRoomControlEntity, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortedRooms = remember(rooms) {
        rooms.sortedWith(
            compareByDescending<RoomEntity> { it.status == "occupied" }
                .thenBy { it.floor }
                .thenBy { it.number }
        )
    }

    var selectedRoomNumber by remember(preselectedRoom, sortedRooms) {
        mutableStateOf(
            preselectedRoom?.number
                ?: sortedRooms.firstOrNull()?.number
                ?: "101"
        )
    }

    val selectedRoom = remember(selectedRoomNumber, sortedRooms) {
        sortedRooms.firstOrNull { it.number == selectedRoomNumber } ?: preselectedRoom
    }
    val persistedControl = remember(selectedRoomNumber, controls) {
        controls.firstOrNull { it.roomNumber == selectedRoomNumber }
            ?: SmartRoomControlHelper.defaultStateFor(selectedRoomNumber)
    }

    // Local draft values for buttery-smooth slider dragging before committing to Room DB
    var brightnessDraft by remember(persistedControl.roomNumber) {
        mutableFloatStateOf(persistedControl.lightBrightnessPct.toFloat())
    }
    var warmthDraft by remember(persistedControl.roomNumber) {
        mutableFloatStateOf(persistedControl.lightWarmthKelvin.toFloat())
    }
    var blackoutDraft by remember(persistedControl.roomNumber) {
        mutableFloatStateOf(persistedControl.blackoutCurtainPct.toFloat())
    }
    var sheerDraft by remember(persistedControl.roomNumber) {
        mutableFloatStateOf(persistedControl.sheerCurtainPct.toFloat())
    }

    LaunchedEffect(persistedControl) {
        brightnessDraft = persistedControl.lightBrightnessPct.toFloat()
        warmthDraft = persistedControl.lightWarmthKelvin.toFloat()
        blackoutDraft = persistedControl.blackoutCurtainPct.toFloat()
        sheerDraft = persistedControl.sheerCurtainPct.toFloat()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.93f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.smart_room_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.smart_room_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("smart_room_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Prominent Simulation Mode indicator (transparent hardware state notice)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("smart_room_sim_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.smart_room_simulation_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            // Room selector chips
            if (sortedRooms.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    sortedRooms.forEach { rm ->
                        val guestShort = rm.activeGuestName?.substringBefore(' ')
                        val label = if (guestShort != null) "Rm ${rm.number} · $guestShort" else "Rm ${rm.number}"
                        FilterChip(
                            selected = selectedRoomNumber == rm.number,
                            onClick = { selectedRoomNumber = rm.number },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_room_chip_${rm.number}")
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Thermostat Dial & HVAC Card
                item {
                    ThermostatControlCard(
                        room = selectedRoom,
                        control = persistedControl,
                        onStepTemp = { delta ->
                            val next = SmartRoomControlHelper.stepTemp(persistedControl, delta)
                            onUpdateControl(next, "Climate set to ${SmartRoomControlHelper.formatTempC(next.targetTempC)}")
                        },
                        onSelectHvacMode = { mode ->
                            val next = persistedControl.copy(hvacMode = mode.id)
                            onUpdateControl(next, "HVAC mode -> ${mode.label}")
                        },
                        onSelectFanSpeed = { fan ->
                            val next = persistedControl.copy(fanSpeed = fan.id)
                            onUpdateControl(next, "Fan speed -> ${fan.label}")
                        }
                    )
                }

                // 2. Smart Lighting Moods Card
                item {
                    LightingMoodControlCard(
                        control = persistedControl,
                        brightnessDraft = brightnessDraft,
                        warmthDraft = warmthDraft,
                        onSelectMood = { mood ->
                            val next = SmartRoomControlHelper.applyLightingMood(persistedControl, mood)
                            brightnessDraft = next.lightBrightnessPct.toFloat()
                            warmthDraft = next.lightWarmthKelvin.toFloat()
                            onUpdateControl(next, "Lighting -> ${mood.label}")
                        },
                        onBrightnessChange = { brightnessDraft = it },
                        onBrightnessFinish = {
                            val pct = brightnessDraft.roundToInt().coerceIn(0, 100)
                            val next = persistedControl.copy(
                                lightBrightnessPct = pct,
                                lightingMood = if (pct == 0) LightingMood.OFF.id else persistedControl.lightingMood
                            )
                            onUpdateControl(next, "Brightness set to $pct%")
                        },
                        onWarmthChange = { warmthDraft = it },
                        onWarmthFinish = {
                            val k = (warmthDraft / 100f).roundToInt() * 100
                            val clampedK = k.coerceIn(SmartRoomControlHelper.MIN_KELVIN, SmartRoomControlHelper.MAX_KELVIN)
                            warmthDraft = clampedK.toFloat()
                            onUpdateControl(persistedControl.copy(lightWarmthKelvin = clampedK), "Light warmth set to ${clampedK}K")
                        }
                    )
                }

                // 3. Motorized Curtains & Sheers Card
                item {
                    MotorizedCurtainsCard(
                        blackoutDraft = blackoutDraft,
                        sheerDraft = sheerDraft,
                        onApplyPreset = { preset ->
                            val next = SmartRoomControlHelper.applyCurtainPreset(persistedControl, preset)
                            blackoutDraft = next.blackoutCurtainPct.toFloat()
                            sheerDraft = next.sheerCurtainPct.toFloat()
                            onUpdateControl(next, "Curtains -> ${preset.label}")
                        },
                        onBlackoutChange = { blackoutDraft = it },
                        onBlackoutFinish = {
                            val pct = blackoutDraft.roundToInt().coerceIn(0, 100)
                            onUpdateControl(persistedControl.copy(blackoutCurtainPct = pct), "Blackout drapes ${pct}% open")
                        },
                        onSheerChange = { sheerDraft = it },
                        onSheerFinish = {
                            val pct = sheerDraft.roundToInt().coerceIn(0, 100)
                            onUpdateControl(persistedControl.copy(sheerCurtainPct = pct), "Sheer curtains ${pct}% open")
                        }
                    )
                }

                // 4. Privacy & Service Flags
                item {
                    RoomServiceFlagsCard(
                        doNotDisturb = persistedControl.doNotDisturb,
                        makeUpRoom = persistedControl.makeUpRoom,
                        onToggleDnd = { enabled ->
                            val next = persistedControl.copy(
                                doNotDisturb = enabled,
                                makeUpRoom = if (enabled) false else persistedControl.makeUpRoom
                            )
                            onUpdateControl(next, if (enabled) "Do Not Disturb ON" else "Do Not Disturb OFF")
                        },
                        onToggleMur = { enabled ->
                            val next = persistedControl.copy(
                                makeUpRoom = enabled,
                                doNotDisturb = if (enabled) false else persistedControl.doNotDisturb
                            )
                            onUpdateControl(next, if (enabled) "Make Up Room requested" else "Make Up Room cleared")
                        }
                    )
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun ThermostatControlCard(
    room: RoomEntity?,
    control: SmartRoomControlEntity,
    onStepTemp: (Double) -> Unit,
    onSelectHvacMode: (HvacMode) -> Unit,
    onSelectFanSpeed: (FanSpeed) -> Unit
) {
    val activeMode = SmartRoomControlHelper.hvacModeFor(control.hvacMode)
    val activeFan = SmartRoomControlHelper.fanSpeedFor(control.fanSpeed)
    val isOff = activeMode == HvacMode.OFF
    val targetFraction = SmartRoomControlHelper.tempProgressFraction(control.targetTempC)
    val animatedFraction by animateFloatAsState(
        targetValue = if (isOff) 0f else targetFraction,
        animationSpec = spring(),
        label = "thermostat_arc"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0E3A30),
                            Color(0xFF165141),
                            Color(0xFF1F6E57)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CLIMATE & THERMOSTAT", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Text(
                            text = room?.let { "Room ${it.number} · ${it.roomType}" } ?: "Room ${control.roomNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFCFBF4)
                        )
                    }
                    StatusPill(
                        text = if (isOff) "Standby" else activeMode.label,
                        tone = if (isOff) PillTone.NEUTRAL else PillTone.GOLD
                    )
                }

                // Semicircular Canvas Dial Gauge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Canvas(modifier = Modifier.size(196.dp)) {
                        val strokeWidth = 14.dp.toPx()
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f + 12.dp.toPx())
                        val startAngle = 150f
                        val totalSweep = 240f

                        // Track arc
                        drawArc(
                            color = Color.White.copy(alpha = 0.16f),
                            startAngle = startAngle,
                            sweepAngle = totalSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        // Active gradient arc
                        val activeSweep = totalSweep * animatedFraction
                        if (activeSweep > 1f) {
                            drawArc(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF6DD6C0),
                                        ChampagneGold,
                                        Color(0xFFEF8B67)
                                    )
                                ),
                                startAngle = startAngle,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )

                            // Knob indicator on arc tip
                            val angleRad = Math.toRadians((startAngle + activeSweep).toDouble())
                            val radius = arcSize.width / 2f
                            val cx = topLeft.x + radius
                            val cy = topLeft.y + radius
                            val kx = cx + (radius * cos(angleRad)).toFloat()
                            val ky = cy + (radius * sin(angleRad)).toFloat()
                            drawCircle(
                                color = Color(0xFFFCFBF4),
                                radius = 10.dp.toPx(),
                                center = Offset(kx, ky)
                            )
                            drawCircle(
                                color = ChampagneGold,
                                radius = 5.dp.toPx(),
                                center = Offset(kx, ky)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 18.dp)
                    ) {
                        Text(
                            text = if (isOff) "OFF" else SmartRoomControlHelper.formatTempC(control.targetTempC),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCFBF4)
                        )
                        Text(
                            text = "Ambient ${SmartRoomControlHelper.formatTempC(control.currentTempC)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold.copy(alpha = 0.92f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = { onStepTemp(-SmartRoomControlHelper.TEMP_STEP_C) },
                                enabled = control.targetTempC > SmartRoomControlHelper.MIN_TEMP_C,
                                modifier = Modifier.testTag("smart_room_temp_down")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease temperature")
                            }
                            FilledTonalIconButton(
                                onClick = { onStepTemp(SmartRoomControlHelper.TEMP_STEP_C) },
                                enabled = control.targetTempC < SmartRoomControlHelper.MAX_TEMP_C,
                                modifier = Modifier.testTag("smart_room_temp_up")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase temperature")
                            }
                        }
                    }
                }

                // HVAC Modes
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    HvacMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            HvacMode.COOL -> Icons.Rounded.AcUnit
                            HvacMode.AUTO -> Icons.Rounded.AutoMode
                            HvacMode.HEAT -> Icons.Rounded.LocalFireDepartment
                            HvacMode.FAN -> Icons.Rounded.ModeFanOff
                            HvacMode.ECO -> Icons.Rounded.Eco
                            HvacMode.OFF -> Icons.Rounded.PowerSettingsNew
                        }
                        FilterChip(
                            selected = activeMode == mode,
                            onClick = { onSelectHvacMode(mode) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(mode.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("smart_room_hvac_${mode.id}")
                        )
                    }
                }

                // Fan Speed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fan",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChampagneGold
                    )
                    FanSpeed.entries.forEach { fan ->
                        FilterChip(
                            selected = activeFan == fan,
                            enabled = !isOff,
                            onClick = { onSelectFanSpeed(fan) },
                            label = { Text(fan.label, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("smart_room_fan_${fan.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LightingMoodControlCard(
    control: SmartRoomControlEntity,
    brightnessDraft: Float,
    warmthDraft: Float,
    onSelectMood: (LightingMood) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessFinish: () -> Unit,
    onWarmthChange: (Float) -> Unit,
    onWarmthFinish: () -> Unit
) {
    val activeMood = SmartRoomControlHelper.lightingMoodFor(control.lightingMood)
    val warmthFraction = ((warmthDraft - SmartRoomControlHelper.MIN_KELVIN) /
        (SmartRoomControlHelper.MAX_KELVIN - SmartRoomControlHelper.MIN_KELVIN)).coerceIn(0f, 1f)
    val previewColor = lerp(Color(0xFFFFB763), Color(0xFFDCEEFF), warmthFraction)
    val previewAlpha = (brightnessDraft / 100f).coerceIn(0.05f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("LIGHTING MOODS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text("Ambient Scenes & Dimming", style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    text = if (brightnessDraft.roundToInt() == 0) "Off" else "${brightnessDraft.roundToInt()}%",
                    tone = if (brightnessDraft.roundToInt() == 0) PillTone.NEUTRAL else PillTone.GOLD
                )
            }

            // Live Glow Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF1A2220))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    previewColor.copy(alpha = previewAlpha * 0.25f),
                                    previewColor.copy(alpha = previewAlpha),
                                    previewColor.copy(alpha = previewAlpha * 0.25f)
                                )
                            )
                        )
                )
            }

            // 2x3 Mood Preset Grid
            val rows = LightingMood.entries.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowMoods ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMoods.forEach { mood ->
                            val selected = activeMood == mood
                            val icon: ImageVector = when (mood) {
                                LightingMood.WELCOME -> Icons.Rounded.WbTwilight
                                LightingMood.RELAX -> Icons.Rounded.Weekend
                                LightingMood.READING -> Icons.Rounded.MenuBook
                                LightingMood.BRIGHT -> Icons.Rounded.WbSunny
                                LightingMood.SLEEP -> Icons.Rounded.Bedtime
                                LightingMood.OFF -> Icons.Rounded.PowerSettingsNew
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectMood(mood) }
                                    .testTag("smart_room_mood_${mood.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = mood.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Brightness slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.LightMode, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Brightness", style = MaterialTheme.typography.labelLarge)
                    }
                    Text("${brightnessDraft.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = brightnessDraft,
                    onValueChange = onBrightnessChange,
                    onValueChangeFinished = onBrightnessFinish,
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("smart_room_brightness_slider")
                )
            }

            // Warmth slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Color Warmth", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${(warmthDraft / 100f).roundToInt() * 100}K",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = warmthDraft,
                    onValueChange = onWarmthChange,
                    onValueChangeFinished = onWarmthFinish,
                    valueRange = SmartRoomControlHelper.MIN_KELVIN.toFloat()..SmartRoomControlHelper.MAX_KELVIN.toFloat(),
                    modifier = Modifier.testTag("smart_room_warmth_slider")
                )
            }
        }
    }
}

@Composable
private fun MotorizedCurtainsCard(
    blackoutDraft: Float,
    sheerDraft: Float,
    onApplyPreset: (CurtainPreset) -> Unit,
    onBlackoutChange: (Float) -> Unit,
    onBlackoutFinish: () -> Unit,
    onSheerChange: (Float) -> Unit,
    onSheerFinish: () -> Unit
) {
    val animBlackoutOpen by animateFloatAsState(
        targetValue = (blackoutDraft / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "curtain_blackout"
    )
    val animSheerOpen by animateFloatAsState(
        targetValue = (sheerDraft / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "curtain_sheer"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("MOTORIZED CURTAINS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text("Drapes & Day Sheers", style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    text = SmartRoomControlHelper.curtainSummaryLabel(blackoutDraft.roundToInt(), sheerDraft.roundToInt()),
                    tone = PillTone.EMERALD
                )
            }

            // Live Window Canvas Preview
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                val w = size.width
                val h = size.height

                // Warm courtyard sky behind glass
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF8AB8CC),
                            Color(0xFFD6E6DF),
                            Color(0xFFF6E9CD)
                        )
                    ),
                    size = size
                )
                // Window mullions
                val mullionColor = Color(0xFFFFFFFF).copy(alpha = 0.55f)
                drawLine(mullionColor, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 3.dp.toPx())
                drawLine(mullionColor, Offset(0f, h * 0.58f), Offset(w, h * 0.58f), strokeWidth = 2.dp.toPx())

                // Translucent inner sheers (sliding outward from center as sheerOpen -> 1)
                val sheerClosedFraction = (1f - animSheerOpen).coerceIn(0f, 1f)
                val sheerWidth = (w / 2f) * (0.10f + 0.90f * sheerClosedFraction)
                val sheerColor = Color(0xFFFCFBF4).copy(alpha = 0.68f)
                drawRect(sheerColor, topLeft = Offset.Zero, size = Size(sheerWidth, h))
                drawRect(sheerColor, topLeft = Offset(w - sheerWidth, 0f), size = Size(sheerWidth, h))

                // Outer forest-emerald blackout drapes
                val blackoutClosedFraction = (1f - animBlackoutOpen).coerceIn(0f, 1f)
                val drapeWidth = (w / 2f) * (0.08f + 0.92f * blackoutClosedFraction)
                val drapeColor = Color(0xFF0E3A30)
                val pleatColor = Color(0xFF1F6E57).copy(alpha = 0.45f)

                drawRect(drapeColor, topLeft = Offset.Zero, size = Size(drapeWidth, h))
                drawRect(drapeColor, topLeft = Offset(w - drapeWidth, 0f), size = Size(drapeWidth, h))

                // Subtle vertical drape pleats
                for (i in 1..3) {
                    val lx = drapeWidth * (i / 4f)
                    val rx = w - drapeWidth * (i / 4f)
                    drawLine(pleatColor, Offset(lx, 0f), Offset(lx, h), strokeWidth = 2.dp.toPx())
                    drawLine(pleatColor, Offset(rx, 0f), Offset(rx, h), strokeWidth = 2.dp.toPx())
                }

                // Curtain rod across top
                drawRoundRect(
                    color = ChampagneGold,
                    topLeft = Offset(0f, 0f),
                    size = Size(w, 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }

            // Preset buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                CurtainPreset.entries.forEach { preset ->
                    OutlinedButton(
                        onClick = { onApplyPreset(preset) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_room_curtain_preset_${preset.id}")
                    ) {
                        Icon(Icons.Rounded.Blinds, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(preset.label)
                    }
                }
            }

            // Blackout slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Blackout Drapes Open", style = MaterialTheme.typography.labelLarge)
                    Text("${blackoutDraft.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = blackoutDraft,
                    onValueChange = onBlackoutChange,
                    onValueChangeFinished = onBlackoutFinish,
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("smart_room_blackout_slider")
                )
            }

            // Sheer slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Day Sheers Open", style = MaterialTheme.typography.labelLarge)
                    Text("${sheerDraft.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
                Slider(
                    value = sheerDraft,
                    onValueChange = onSheerChange,
                    onValueChangeFinished = onSheerFinish,
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("smart_room_sheer_slider")
                )
            }
        }
    }
}

@Composable
private fun RoomServiceFlagsCard(
    doNotDisturb: Boolean,
    makeUpRoom: Boolean,
    onToggleDnd: (Boolean) -> Unit,
    onToggleMur: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("CORRIDOR PANEL SIGNALS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.DoNotDisturbOn, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("Do Not Disturb", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Mutes doorbell chime outside room", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = doNotDisturb,
                    onCheckedChange = onToggleDnd,
                    modifier = Modifier.testTag("smart_room_dnd_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("Make Up Room", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Signals housekeeping corridor indicator", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = makeUpRoom,
                    onCheckedChange = onToggleMur,
                    modifier = Modifier.testTag("smart_room_mur_switch")
                )
            }
        }
    }
}
