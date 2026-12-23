package com.aistudio.aihotelos.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.InventoryProtectionConfig
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.OpsCommandPreview
import com.aistudio.aihotelos.data.OtaChannelConnector
import com.aistudio.aihotelos.data.PromotionRule
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RateDayCell
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.EmeraldPrimary
import com.aistudio.aihotelos.ui.theme.GoldHighlight
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.ui.theme.StatusCoralText
import com.aistudio.aihotelos.ui.theme.StatusEmeraldText
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.relativeTimeAgo
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelManagerScreen(
    rooms: List<RoomEntity>,
    propertyConfig: PropertyConfigEntity?,
    attractions: List<NearbyAttractionEntity>,
    state: ChannelManagerState,
    mappingAuditBusy: Boolean,
    channelDiagState: AiTaskState,
    channelDiagTitle: String,
    channelDiagBody: String,
    opsCommandState: AiTaskState,
    opsPreview: OpsCommandPreview?,
    opsExecutionOutput: String,
    onSyncAll: () -> Unit,
    onSyncSingle: (String) -> Unit,
    onRunSelfHealing: () -> Unit,
    onTogglePause: (String) -> Unit,
    onRefreshAuth: (String) -> Unit,
    onUpdateCommercials: (String, Double, Double, Double) -> Unit,
    onUpdateProtection: (InventoryProtectionConfig) -> Unit,
    onBulkUpdateRates: (
        roomType: String,
        dayIndices: Set<Int>,
        fixedRate: Double?,
        deltaPct: Double?,
        minStay: Int?,
        stopSell: Boolean?,
        cta: Boolean?,
        ctd: Boolean?,
        mealPlan: String?,
        summary: String
    ) -> Unit,
    onUndoLastRate: () -> Unit,
    onApproveMapping: (String, String) -> Unit,
    onRunAiMappingAudit: () -> Unit,
    onRetrySyncEvent: (String) -> Unit,
    onAddPromotion: (PromotionRule) -> Unit,
    onTogglePromotion: (String) -> Unit,
    onResolveParity: (String) -> Unit,
    onReconcileSettlement: (String) -> Unit,
    onDiagnoseChannel: (String) -> Unit,
    onDismissChannelDiag: () -> Unit,
    onInterpretOpsCommand: (String) -> Unit,
    onConfirmOpsPreview: () -> Unit,
    onDismissOpsPreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var editingConnector by remember { mutableStateOf<OtaChannelConnector?>(null) }

    val baseAvgBar = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6800.0
    val issueCount = state.connectors.count {
        it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader(
            kicker = "Distribution Engine · 18 Channels",
            title = "OTA Channel Manager",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = onSyncAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("cm_sync_all_btn")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sync All")
                }
            }
        )

        val tabs = listOf(
            if (issueCount > 0) "Control ($issueCount)" else "Control",
            "Rates",
            "Profit",
            "Sync & Map",
            "AI Ops",
            "Readiness"
        )
        PrimaryScrollableTabRow(
            selectedTabIndex = activeTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("cm_tab_$idx")
                )
            }
        }

        when (activeTab) {
            0 -> ControlCenterTab(
                rooms = rooms,
                state = state,
                onSyncSingle = onSyncSingle,
                onRunSelfHealing = onRunSelfHealing,
                onTogglePause = onTogglePause,
                onRefreshAuth = onRefreshAuth,
                onUpdateProtection = onUpdateProtection,
                onEditCommercials = { editingConnector = it },
                onDiagnoseChannel = onDiagnoseChannel
            )
            1 -> RateCalendarTab(
                state = state,
                onBulkUpdateRates = onBulkUpdateRates,
                onUndoLastRate = onUndoLastRate
            )
            2 -> ProfitabilityAndFinanceTab(
                state = state,
                sampleBar = baseAvgBar,
                onAddPromotion = onAddPromotion,
                onTogglePromotion = onTogglePromotion,
                onResolveParity = onResolveParity,
                onReconcileSettlement = onReconcileSettlement
            )
            3 -> SyncQueueAndMappingTab(
                state = state,
                mappingAuditBusy = mappingAuditBusy,
                onRunSelfHealing = onRunSelfHealing,
                onRetrySyncEvent = onRetrySyncEvent,
                onApproveMapping = onApproveMapping,
                onRunAiMappingAudit = onRunAiMappingAudit
            )
            4 -> MultilingualAiOpsTab(
                opsCommandState = opsCommandState,
                opsPreview = opsPreview,
                opsExecutionOutput = opsExecutionOutput,
                onInterpretCommand = onInterpretOpsCommand,
                onConfirmPreview = onConfirmOpsPreview,
                onDismissPreview = onDismissOpsPreview
            )
            5 -> ChannelReadinessTab(
                rooms = rooms,
                propertyConfig = propertyConfig,
                attractions = attractions,
                state = state
            )
        }
    }

    if (editingConnector != null) {
        val c = editingConnector!!
        ModalBottomSheet(
            onDismissRequest = { editingConnector = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ChannelCommercialsSheet(
                connector = c,
                onCancel = { editingConnector = null },
                onSave = { comm, markup, promo ->
                    onUpdateCommercials(c.id, comm, markup, promo)
                    editingConnector = null
                }
            )
        }
    }

    if (channelDiagTitle.isNotBlank()) {
        AlertDialog(
            onDismissRequest = onDismissChannelDiag,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(channelDiagTitle, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (channelDiagState) {
                        is AiTaskState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Text("Running Gemini SRE root-cause check...")
                            }
                        }
                        is AiTaskState.Error -> {
                            Text(channelDiagState.message, color = MaterialTheme.colorScheme.error)
                        }
                        else -> {
                            Text(
                                channelDiagBody + if (channelDiagState is AiTaskState.Streaming) " ▌" else "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissChannelDiag) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ControlCenterTab(
    rooms: List<RoomEntity>,
    state: ChannelManagerState,
    onSyncSingle: (String) -> Unit,
    onRunSelfHealing: () -> Unit,
    onTogglePause: (String) -> Unit,
    onRefreshAuth: (String) -> Unit,
    onUpdateProtection: (InventoryProtectionConfig) -> Unit,
    onEditCommercials: (OtaChannelConnector) -> Unit,
    onDiagnoseChannel: (String) -> Unit
) {
    var categoryFilter by remember { mutableStateOf("All") }
    val filtered = state.connectors.filter { categoryFilter == "All" || it.category == categoryFilter }

    val totalRooms = rooms.size.coerceAtLeast(1)
    val booked = rooms.count { it.status == "occupied" }
    val maint = rooms.count { it.status == "maintenance" || it.status == "out_of_service" }
    val buffer = state.protection.safetyBufferRooms
    val sellable = if (state.protection.emergencyStopSell) 0 else (totalRooms - booked - maint - buffer).coerceAtLeast(0)
    val syncedCount = state.connectors.count { it.health == ConnectorHealth.SYNCHRONIZED }
    val avgLatency = state.connectors.filter { it.latencyMs > 0 }.map { it.latencyMs }.average().takeIf { !it.isNaN() }?.roundToInt() ?: 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Honest Sandbox Notice + Live SLA Overview
        item {
            Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF102A27), Color(0xFF1B453F))))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DISTRIBUTION CONTROL CENTER", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            StatusPill("Sandbox Adapters", PillTone.GOLD)
                        }
                        Text(
                            "Live local inventory ledger + atomic outbox. External OTA partner APIs (Booking.com, Expedia, etc.) run in sandbox mode pending commercial certification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE0E7DE)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ChannelKpi("Synced", "$syncedCount/${state.connectors.size}")
                            ChannelKpi("Avg Latency", "${avgLatency} ms")
                            ChannelKpi("Queue", "${state.syncQueue.count { it.status == "Retrying" || it.status == "Dead Letter" }} open")
                            ChannelKpi("Sellable", "$sellable rms")
                        }
                        OutlinedButton(
                            onClick = onRunSelfHealing,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ChampagneGold),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth().testTag("cm_self_heal_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run Self-Healing Recovery Cycle")
                        }
                    }
                }
            }
        }

        // Intelligent Overbooking Protection Engine
        item {
            OverbookingProtectionCard(
                totalRooms = totalRooms,
                booked = booked,
                maintenance = maint,
                config = state.protection,
                sellable = sellable,
                onUpdate = onUpdateProtection
            )
        }

        // Category Filter
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                listOf("All", "OTA", "Metasearch", "Wholesaler", "GDS", "Vacation Rental").forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat, maxLines = 1) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { c ->
            ConnectorHealthCard(
                connector = c,
                onSync = { onSyncSingle(c.id) },
                onTogglePause = { onTogglePause(c.id) },
                onRefreshAuth = { onRefreshAuth(c.id) },
                onEditCommercials = { onEditCommercials(c) },
                onDiagnose = { onDiagnoseChannel(c.id) }
            )
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ChannelKpi(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChampagneGold.copy(alpha = 0.85f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFCFBF4))
    }
}

@Composable
private fun OverbookingProtectionCard(
    totalRooms: Int,
    booked: Int,
    maintenance: Int,
    config: InventoryProtectionConfig,
    sellable: Int,
    onUpdate: (InventoryProtectionConfig) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val cBooked = if (isDark) Color(0xFF5D8F82) else EmeraldPrimary
    val cMaint = if (isDark) Color(0xFFF8B3A6) else StatusCoralText
    val cBuffer = if (isDark) ChampagneGold else GoldHighlight
    val cAvail = if (isDark) Color(0xFFA7E3C6) else StatusEmeraldText

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (config.emergencyStopSell) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (config.emergencyStopSell) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Overbooking Protection Engine", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$totalRooms total · $booked booked · $maintenance OOO · ${config.safetyBufferRooms} buffer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusPill(
                    if (config.emergencyStopSell) "STOP-SELL" else "$sellable sellable",
                    if (config.emergencyStopSell) PillTone.CORAL else if (sellable <= 2) PillTone.GOLD else PillTone.EMERALD
                )
            }

            // Stacked inventory bar
            Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                val r = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(color = cAvail.copy(alpha = 0.2f), cornerRadius = r, size = size)
                val totalF = totalRooms.toFloat().coerceAtLeast(1f)
                var x = 0f
                listOf(booked to cBooked, maintenance to cMaint, config.safetyBufferRooms to cBuffer, sellable to cAvail).forEach { (count, col) ->
                    val w = (count / totalF) * size.width
                    if (w > 0f) {
                        drawRect(color = col, topLeft = Offset(x, 0f), size = Size(w.coerceAtMost(size.width - x), size.height))
                        x += w
                    }
                }
            }

            Text("Safety Buffer: ${config.safetyBufferRooms} room(s) held off OTAs", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = config.safetyBufferRooms.toFloat(),
                onValueChange = { onUpdate(config.copy(safetyBufferRooms = it.roundToInt())) },
                valueRange = 0f..5f,
                steps = 4
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Emergency Stop-Sell (All Channels)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Switch(
                    checked = config.emergencyStopSell,
                    onCheckedChange = { onUpdate(config.copy(emergencyStopSell = it)) }
                )
            }
        }
    }
}

@Composable
private fun ConnectorHealthCard(
    connector: OtaChannelConnector,
    onSync: () -> Unit,
    onTogglePause: () -> Unit,
    onRefreshAuth: () -> Unit,
    onEditCommercials: () -> Unit,
    onDiagnose: () -> Unit
) {
    val tone = when (connector.health) {
        ConnectorHealth.SYNCHRONIZED -> PillTone.EMERALD
        ConnectorHealth.AUTO_RETRY, ConnectorHealth.RATE_LIMITED -> PillTone.AMBER
        ConnectorHealth.MAPPING_CONFLICT, ConnectorHealth.AUTH_EXPIRED -> PillTone.CORAL
        ConnectorHealth.PAUSED -> PillTone.NEUTRAL
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(connector.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${connector.category} · ${if (connector.latencyMs > 0) "${connector.latencyMs} ms" else "offline"} · Comm ${connector.commissionPct}% · ${relativeTimeAgo(connector.lastSyncEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(connector.health.label, tone)
            }
            Text(connector.capabilities, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            if (connector.diagnosticNote.isNotBlank()) {
                Text(
                    connector.diagnosticNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tone == PillTone.CORAL || tone == PillTone.AMBER) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (connector.health == ConnectorHealth.AUTH_EXPIRED) {
                    Button(onClick = onRefreshAuth, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Renew Token")
                    }
                } else {
                    OutlinedButton(onClick = onSync, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync")
                    }
                }
                OutlinedButton(onClick = onDiagnose, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Diagnose")
                }
                OutlinedButton(onClick = onEditCommercials, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terms")
                }
                IconButton(onClick = onTogglePause) {
                    Icon(
                        if (connector.health == ConnectorHealth.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (connector.health == ConnectorHealth.PAUSED) "Resume channel" else "Pause channel"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RateCalendarTab(
    state: ChannelManagerState,
    onBulkUpdateRates: (
        String, Set<Int>, Double?, Double?, Int?, Boolean?, Boolean?, Boolean?, String?, String
    ) -> Unit,
    onUndoLastRate: () -> Unit
) {
    val roomTypes = remember(state.rateCells) { state.rateCells.map { it.roomType }.distinct() }
    val dayHeaders = remember(state.rateCells) {
        state.rateCells.groupBy { it.dayOffset }.entries.sortedBy { it.key }.map { it.key to it.value.first().label }
    }
    var selectedCell by remember { mutableStateOf<RateDayCell?>(null) }
    var showBulkSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("7-Day Rate & Restrictions Grid", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap any cell to edit · v${state.rateCells.maxOfOrNull { it.version } ?: 1} · ${state.rateHistory.size} undo step(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onUndoLastRate,
                        enabled = state.rateHistory.isNotEmpty(),
                        modifier = Modifier.testTag("cm_undo_rate_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo last rate change")
                    }
                    Button(
                        onClick = { showBulkSheet = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("Bulk Edit") }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                    // Sticky Room Type Column
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.width(126.dp).height(34.dp), contentAlignment = Alignment.CenterStart) {
                            Text("Room Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        roomTypes.forEach { rt ->
                            Box(modifier = Modifier.width(126.dp).height(66.dp), contentAlignment = Alignment.CenterStart) {
                                Text(rt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            }
                        }
                    }

                    // 7-day cells
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayHeaders.forEach { (idx, label) ->
                                Box(modifier = Modifier.width(92.dp).height(34.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (idx == 4 || idx == 5) "$label★" else label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (idx == 4 || idx == 5) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        roomTypes.forEach { rt ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                dayHeaders.forEach { (dayIdx, _) ->
                                    val cell = state.rateCells.firstOrNull { it.roomType == rt && it.dayOffset == dayIdx }
                                    if (cell != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (cell.stopSell) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, if (cell.stopSell) MaterialTheme.colorScheme.error.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                            modifier = Modifier.width(92.dp).height(66.dp).clickable { selectedCell = cell }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(6.dp),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    formatInr(cell.rateInr),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (cell.stopSell) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    buildString {
                                                        if (cell.stopSell) append("STOP") else append("${cell.minStay}N min")
                                                        if (cell.closedToArrival) append(" · CTA")
                                                        if (cell.closedToDeparture) append(" · CTD")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (cell.stopSell) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick preset buttons
        item {
            Text("One-Tap Yield Actions", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = {
                    onBulkUpdateRates("All", setOf(4, 5), null, 10.0, 2, null, null, null, null, "Weekend +10% & 2N min stay")
                }) { Text("Weekend +10%") }
                OutlinedButton(onClick = {
                    onBulkUpdateRates("All", setOf(0, 1, 2), null, -8.0, 1, null, null, null, null, "Midweek -8% pickup boost")
                }) { Text("Midweek -8%") }
                OutlinedButton(onClick = {
                    onBulkUpdateRates("All", (0..6).toSet(), null, null, null, false, false, false, null, "Open all restrictions")
                }) { Text("Clear Stop-Sell") }
            }
        }

        if (state.rateHistory.isNotEmpty()) {
            item { Text("Version History", style = MaterialTheme.typography.titleMedium) }
            items(state.rateHistory.reversed().take(5), key = { it.id }) { h ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${h.actor} · ${relativeTimeAgo(h.timestampMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (h.id == state.rateHistory.last().id) {
                            TextButton(onClick = onUndoLastRate) { Text("Undo") }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (selectedCell != null) {
        val cell = selectedCell!!
        ModalBottomSheet(onDismissRequest = { selectedCell = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            RateCellEditorSheet(
                title = "${cell.roomType} · ${cell.label}",
                initialRate = cell.rateInr,
                initialMinStay = cell.minStay,
                initialStopSell = cell.stopSell,
                initialCta = cell.closedToArrival,
                initialCtd = cell.closedToDeparture,
                initialMealPlan = cell.mealPlan,
                onCancel = { selectedCell = null },
                onSave = { rate, minStay, stopSell, cta, ctd, meal ->
                    onBulkUpdateRates(
                        cell.roomType, setOf(cell.dayOffset),
                        rate, null, minStay, stopSell, cta, ctd, meal,
                        "${cell.roomType} ${cell.label} -> ${formatInr(rate)}${if (stopSell) " (STOP)" else ""}"
                    )
                    selectedCell = null
                }
            )
        }
    }

    if (showBulkSheet) {
        ModalBottomSheet(onDismissRequest = { showBulkSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            BulkRateEditSheet(
                roomTypes = listOf("All") + roomTypes,
                dayHeaders = dayHeaders,
                onCancel = { showBulkSheet = false },
                onApply = { rt, days, deltaPct, minStay, stopSell ->
                    onBulkUpdateRates(
                        rt, days, null, deltaPct, minStay, stopSell, null, null, null,
                        "Bulk ${rt} (${days.size}d): ${if (deltaPct >= 0) "+" else ""}${deltaPct.toInt()}%"
                    )
                    showBulkSheet = false
                }
            )
        }
    }
}

@Composable
private fun RateCellEditorSheet(
    title: String,
    initialRate: Double,
    initialMinStay: Int,
    initialStopSell: Boolean,
    initialCta: Boolean,
    initialCtd: Boolean,
    initialMealPlan: String,
    onCancel: () -> Unit,
    onSave: (Double, Int, Boolean, Boolean, Boolean, String) -> Unit
) {
    var rateText by remember { mutableStateOf(initialRate.toInt().toString()) }
    var minStay by remember { mutableIntStateOf(initialMinStay) }
    var stopSell by remember { mutableStateOf(initialStopSell) }
    var cta by remember { mutableStateOf(initialCta) }
    var ctd by remember { mutableStateOf(initialCtd) }
    var meal by remember { mutableStateOf(initialMealPlan) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = rateText,
            onValueChange = { rateText = it.filter { c -> c.isDigit() } },
            label = { Text("Nightly BAR (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Min Stay:", style = MaterialTheme.typography.labelLarge)
            listOf(1, 2, 3, 4).forEach { n ->
                FilterChip(selected = minStay == n, onClick = { minStay = n }, label = { Text("${n}N") })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("EP (Room Only)", "CP (Breakfast)", "MAP (Half Board)").forEach { mp ->
                FilterChip(selected = meal == mp, onClick = { meal = mp }, label = { Text(mp) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Stop-Sell (Close Inventory)")
            Switch(checked = stopSell, onCheckedChange = { stopSell = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Closed to Arrival (CTA)")
            Switch(checked = cta, onCheckedChange = { cta = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Closed to Departure (CTD)")
            Switch(checked = ctd, onCheckedChange = { ctd = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onSave((rateText.toDoubleOrNull() ?: initialRate).coerceAtLeast(1000.0), minStay, stopSell, cta, ctd, meal) },
                modifier = Modifier.weight(1f)
            ) { Text("Save & Push") }
        }
    }
}

@Composable
private fun BulkRateEditSheet(
    roomTypes: List<String>,
    dayHeaders: List<Pair<Int, String>>,
    onCancel: () -> Unit,
    onApply: (String, Set<Int>, Double, Int, Boolean?) -> Unit
) {
    var selectedType by remember { mutableStateOf("All") }
    var selectedDays by remember { mutableStateOf(dayHeaders.map { it.first }.toSet()) }
    var deltaPct by remember { mutableDoubleStateOf(10.0) }
    var minStay by remember { mutableIntStateOf(1) }
    var applyStopSell by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Bulk Update Rates & Restrictions", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            roomTypes.forEach { rt ->
                FilterChip(selected = selectedType == rt, onClick = { selectedType = rt }, label = { Text(rt) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            dayHeaders.forEach { (idx, label) ->
                FilterChip(
                    selected = selectedDays.contains(idx),
                    onClick = {
                        selectedDays = if (selectedDays.contains(idx)) selectedDays - idx else selectedDays + idx
                    },
                    label = { Text(label) }
                )
            }
        }
        Text("Rate Shift: ${if (deltaPct >= 0) "+" else ""}${deltaPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = deltaPct.toFloat(), onValueChange = { deltaPct = it.toDouble() }, valueRange = -25f..40f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Min Stay:", style = MaterialTheme.typography.labelLarge)
            listOf(1, 2, 3).forEach { n ->
                FilterChip(selected = minStay == n, onClick = { minStay = n }, label = { Text("${n}N") })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Apply Stop-Sell to selection")
            Switch(checked = applyStopSell, onCheckedChange = { applyStopSell = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onApply(selectedType, selectedDays, deltaPct, minStay, if (applyStopSell) true else null) },
                enabled = selectedDays.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("Apply Bulk") }
        }
    }
}

@Composable
private fun ChannelCommercialsSheet(
    connector: OtaChannelConnector,
    onCancel: () -> Unit,
    onSave: (Double, Double, Double) -> Unit
) {
    var comm by remember { mutableDoubleStateOf(connector.commissionPct) }
    var markup by remember { mutableDoubleStateOf(connector.markupPct) }
    var promo by remember { mutableDoubleStateOf(connector.promoDiscountPct) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${connector.name} Terms", style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
        }
        Text("Commission: ${comm.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = comm.toFloat(), onValueChange = { comm = it.toDouble() }, valueRange = 0f..30f)
        Text("Channel Markup: ${if (markup >= 0) "+" else ""}${markup.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = markup.toFloat(), onValueChange = { markup = it.toDouble() }, valueRange = -10f..25f)
        Text("Default Promo Discount: ${promo.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = promo.toFloat(), onValueChange = { promo = it.toDouble() }, valueRange = 0f..30f)
        HorizontalDivider()
        val sampleNet = (5000.0 * (1 + markup / 100.0)) * (1 - promo / 100.0) * (1 - (comm + connector.paymentFeePct) / 100.0)
        Text("Net per ₹5,000 base BAR ≈ ${formatInr(sampleNet)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(onClick = { onSave(comm, markup, promo) }, modifier = Modifier.weight(1f)) { Text("Save Terms") }
        }
    }
}
