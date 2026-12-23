package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.ChannelManagerEngine
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.OpsCommandPreview
import com.aistudio.aihotelos.data.PromotionRule
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.EmeraldPrimary
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.ui.theme.StatusCoralText
import com.aistudio.aihotelos.ui.theme.StatusEmeraldText
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.relativeTimeAgo
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfitabilityAndFinanceTab(
    state: ChannelManagerState,
    sampleBar: Double,
    onAddPromotion: (PromotionRule) -> Unit,
    onTogglePromotion: (String) -> Unit,
    onResolveParity: (String) -> Unit,
    onReconcileSettlement: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var calcRate by remember { mutableFloatStateOf(sampleBar.toFloat().coerceIn(2000f, 15000f)) }
    var calcComm by remember { mutableFloatStateOf(18f) }
    var calcDiscount by remember { mutableFloatStateOf(10f) }
    var calcFee by remember { mutableFloatStateOf(2f) }
    var showAddPromo by remember { mutableStateOf(false) }

    val afterPromo = calcRate * (1f - calcDiscount / 100f)
    val commissionAmt = afterPromo * (calcComm / 100f)
    val feeAmt = afterPromo * (calcFee / 100f)
    val netAmt = (afterPromo - commissionAmt - feeAmt).coerceAtLeast(0f)
    val deductions = (calcRate - netAmt).coerceAtLeast(0f)

    val stackingRisks = remember(state.promotions) { ChannelManagerEngine.detectStackingRiskChannels(state) }

    val rankedChannels = remember(state.connectors, calcRate) {
        state.connectors
            .filter { it.health != ConnectorHealth.PAUSED }
            .map { c ->
                val g = calcRate * (1.0 + c.markupPct / 100.0)
                val p = g * (1.0 - c.promoDiscountPct / 100.0)
                val net = p * (1.0 - (c.commissionPct + c.paymentFeePct) / 100.0)
                Triple(c, net, ((net / calcRate) * 100.0).roundToInt())
            }
            .sortedByDescending { it.second }
    }

    val netColor = if (isDark) Color(0xFFA7E3C6) else StatusEmeraldText
    val dedColor = if (isDark) Color(0xFFF8B3A6) else StatusCoralText

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // OTA Profitability Calculator
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("OTA Profitability Calculator", style = MaterialTheme.typography.titleMedium)
                    Text("Base Rate: ${formatInr(calcRate.toDouble())}", style = MaterialTheme.typography.labelLarge)
                    Slider(value = calcRate, onValueChange = { calcRate = it }, valueRange = 2000f..15000f)
                    Text("OTA Commission: ${calcComm.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = calcComm, onValueChange = { calcComm = it }, valueRange = 0f..30f)
                    Text("Hotel-Funded Promo Discount: ${calcDiscount.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = calcDiscount, onValueChange = { calcDiscount = it }, valueRange = 0f..30f)
                    Text("Payment Fee: ${calcFee.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = calcFee, onValueChange = { calcFee = it }, valueRange = 0f..5f)

                    Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                        val r = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        val netW = (netAmt / calcRate).coerceIn(0f, 1f) * size.width
                        drawRoundRect(color = dedColor, cornerRadius = r, size = size)
                        drawRoundRect(color = netColor, cornerRadius = r, size = Size(netW, size.height))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Net Booking Revenue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatInr(netAmt.toDouble()), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Distribution Deductions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatInr(deductions.toDouble()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Top Channels by Net Margin
        item { Text("Channel Net-Revenue Ranking", style = MaterialTheme.typography.titleMedium) }
        items(rankedChannels.take(5), key = { it.first.id }) { (c, net, retainPct) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Comm ${c.commissionPct}% · Markup +${c.markupPct}% · Payout ${c.paymentDelayDays}d · Cancel ${c.cancellationRatePct}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatInr(net), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        StatusPill("$retainPct% kept", if (retainPct >= 82) PillTone.EMERALD else PillTone.GOLD)
                    }
                }
            }
        }

        // Promotion Manager & Stacking Warning
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Promotion Manager", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showAddPromo = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Promo")
                }
            }
        }
        if (stackingRisks.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            "Discount stacking detected: " + stackingRisks.entries.joinToString { "${it.key} (${it.value.roundToInt()}% combined)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
        items(state.promotions, key = { it.id }) { p ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${p.channelName} · ${p.discountPct.roundToInt()}% off · ${p.minNights}N min · ${if (p.stackable) "Stackable" else "Exclusive"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = p.active, onCheckedChange = { onTogglePromotion(p.id) })
                }
            }
        }

        // Rate Parity Alerts
        item { Text("Rate Parity Monitor", style = MaterialTheme.typography.titleMedium) }
        items(state.parityAlerts, key = { it.id }) { a ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${a.channelName} · ${a.roomType}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Direct ${formatInr(a.directRateInr)} vs OTA ${formatInr(a.channelRateInr)} (${a.gapPct}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (a.status == "Open") {
                        OutlinedButton(onClick = { onResolveParity(a.id) }) { Text("Resolve") }
                    } else {
                        StatusPill("Matched", PillTone.EMERALD)
                    }
                }
            }
        }

        // Financial Reconciliation Ledger
        item { Text("OTA Settlement Reconciliation", style = MaterialTheme.typography.titleMedium) }
        items(state.settlements, key = { it.id }) { s ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${s.channelName} · #${s.bookingRef}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        StatusPill(
                            s.status,
                            when (s.status) {
                                "Matched" -> PillTone.EMERALD
                                "Discrepancy" -> PillTone.CORAL
                                else -> PillTone.AMBER
                            }
                        )
                    }
                    Text(
                        "Gross ${formatInr(s.grossInr)} · Expected Net ${formatInr(s.expectedNetInr)} · Settled ${formatInr(s.settledNetInr)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (s.status != "Matched") {
                        Button(onClick = { onReconcileSettlement(s.id) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Text("Mark Reconciled")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddPromo) {
        ModalBottomSheet(onDismissRequest = { showAddPromo = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            AddPromotionSheet(
                channelNames = state.connectors.map { it.id to it.name },
                onCancel = { showAddPromo = false },
                onSave = { p ->
                    onAddPromotion(p)
                    showAddPromo = false
                }
            )
        }
    }
}

@Composable
private fun AddPromotionSheet(
    channelNames: List<Pair<String, String>>,
    onCancel: () -> Unit,
    onSave: (PromotionRule) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var discount by remember { mutableDoubleStateOf(10.0) }
    var minNights by remember { mutableIntStateOf(2) }
    var stackable by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Create Channel Promotion", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Offer Name *") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            channelNames.take(8).forEachIndexed { i, (_, name) ->
                FilterChip(selected = selectedIdx == i, onClick = { selectedIdx = i }, label = { Text(name) })
            }
        }
        Text("Discount: ${discount.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = discount.toFloat(), onValueChange = { discount = it.toDouble() }, valueRange = 5f..35f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Min Nights:", style = MaterialTheme.typography.labelLarge)
            listOf(1, 2, 3, 4).forEach { n -> FilterChip(selected = minNights == n, onClick = { minNights = n }, label = { Text("${n}N") }) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Allow stacking with other offers")
            Switch(checked = stackable, onCheckedChange = { stackable = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val (cid, cname) = channelNames.getOrElse(selectedIdx) { "booking" to "Booking.com" }
                    onSave(PromotionRule(UUID.randomUUID().toString(), title.trim(), cid, cname, discount, minNights, stackable, true))
                },
                enabled = title.trim().length >= 3,
                modifier = Modifier.weight(1f)
            ) { Text("Save Offer") }
        }
    }
}

@Composable
internal fun SyncQueueAndMappingTab(
    state: ChannelManagerState,
    mappingAuditBusy: Boolean,
    onRunSelfHealing: () -> Unit,
    onRetrySyncEvent: (String) -> Unit,
    onApproveMapping: (String, String) -> Unit,
    onRunAiMappingAudit: () -> Unit
) {
    var queueFilter by remember { mutableStateOf("All") }
    val filteredQueue = state.syncQueue.filter { queueFilter == "All" || it.status == queueFilter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // AI-Assisted Room Mapping Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Room Mapping Studio", style = MaterialTheme.typography.titleMedium)
                    Text("Approve ambiguous pairs before channel activation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onRunAiMappingAudit,
                    enabled = !mappingAuditBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("cm_ai_mapping_btn")
                ) {
                    if (mappingAuditBusy) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Audit")
                }
            }
        }
        items(state.mappings, key = { it.id }) { m ->
            val tone = when (m.status) {
                "Approved" -> PillTone.EMERALD
                "Conflict" -> PillTone.CORAL
                else -> PillTone.AMBER
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.channelName} · ${m.confidencePct}% match", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        StatusPill(m.status, tone)
                    }
                    Text("${m.internalRoomType}  ↔  ${m.externalRoomName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Plan: ${m.ratePlan} · ${m.aiNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.status != "Approved") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onApproveMapping(m.id, "Approved") }) { Text(if (m.status == "Conflict") "Resolve & Approve" else "Approve") }
                        }
                    }
                }
            }
        }

        // Durable Transactional Outbox Queue
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Transactional Outbox Queue", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRunSelfHealing) { Text("Self-Heal All") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("All", "Retrying", "Dead Letter", "Healed", "Acknowledged").forEach { st ->
                    FilterChip(selected = queueFilter == st, onClick = { queueFilter = st }, label = { Text(st) })
                }
            }
        }
        items(filteredQueue, key = { it.id }) { ev ->
            val tone = when (ev.status) {
                "Acknowledged", "Healed" -> PillTone.EMERALD
                "Retrying", "Queued" -> PillTone.AMBER
                else -> PillTone.CORAL
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${ev.channelName} · ${ev.eventType} v${ev.version}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        StatusPill(ev.status, tone)
                    }
                    Text(ev.summary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Key: ${ev.idempotencyKey} · Attempts: ${ev.attempts} · ${relativeTimeAgo(ev.createdAtMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ev.diagnosticNote.isNotBlank()) {
                        Text(ev.diagnosticNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (ev.status == "Retrying" || ev.status == "Dead Letter") {
                        OutlinedButton(onClick = { onRetrySyncEvent(ev.id) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Retry Now")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
internal fun MultilingualAiOpsTab(
    opsCommandState: AiTaskState,
    opsPreview: OpsCommandPreview?,
    opsExecutionOutput: String,
    onInterpretCommand: (String) -> Unit,
    onConfirmPreview: () -> Unit,
    onDismissPreview: () -> Unit
) {
    var commandText by remember { mutableStateOf("") }
    val isBusy = opsCommandState is AiTaskState.Loading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Multilingual AI Operations", style = MaterialTheme.typography.titleMedium)
                            Text("English · हिन्दी · ગુજરાતી — preview before execution", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(
                            "Increase weekend prices by 10%",
                            "Why is Agoda not updating?",
                            "Which OTA made the most profit?",
                            "वीकेंड का रेट 10% बढ़ाओ",
                            "આવતીકાલના આગમન બતાવો",
                            "Find missing OTA payments",
                            "Undo my last rate change"
                        ).forEach { cmd ->
                            FilterChip(
                                selected = false,
                                onClick = { if (!isBusy) onInterpretCommand(cmd) },
                                label = { Text(cmd, maxLines = 1) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commandText,
                            onValueChange = { commandText = it },
                            placeholder = { Text("Type command in English / Hindi / Gujarati...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("cm_ai_ops_input")
                        )
                        Button(
                            onClick = {
                                val t = commandText.trim()
                                if (t.isNotEmpty()) {
                                    commandText = ""
                                    onInterpretCommand(t)
                                }
                            },
                            enabled = commandText.isNotBlank() && !isBusy,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.testTag("cm_ai_ops_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Interpret command", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (isBusy) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Text("Interpreting command via Gemini...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (opsCommandState is AiTaskState.Error) {
                        Text(opsCommandState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        if (opsPreview != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("VALIDATED ACTION PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            StatusPill("${opsPreview.detectedLanguage} · ${opsPreview.actionType}", PillTone.GOLD)
                        }
                        Text(opsPreview.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("\"${opsPreview.originalCommand}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(opsPreview.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Scope: ${opsPreview.roomType} · Day +${opsPreview.dayOffset} (${opsPreview.daysCount}d)" +
                                if (opsPreview.rateDeltaPct != 0.0) " · Δ ${opsPreview.rateDeltaPct.roundToInt()}%" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onDismissPreview, modifier = Modifier.weight(1f)) { Text("Cancel") }
                            Button(
                                onClick = onConfirmPreview,
                                modifier = Modifier.weight(1f).testTag("cm_ai_ops_confirm_btn")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Confirm & Run")
                            }
                        }
                    }
                }
            }
        }

        if (opsExecutionOutput.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("EXECUTION RESULT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(opsExecutionOutput, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
