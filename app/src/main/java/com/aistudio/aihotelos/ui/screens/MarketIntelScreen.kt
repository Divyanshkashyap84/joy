package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.AudienceSegment
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.MarketIntelReport
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.EmptyStateCard
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.relativeTimeAgo
import com.aistudio.aihotelos.util.shortDate
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketIntelScreen(
    rooms: List<RoomEntity>,
    events: List<CityEventEntity>,
    recommendations: List<RevenueRecommendationEntity>,
    propertyConfig: PropertyConfigEntity?,
    marketReport: MarketIntelReport?,
    marketScanState: AiTaskState,
    marketAnalystState: AiTaskState,
    marketAnalystQuestion: String,
    marketAnalystReply: String,
    pricingEventId: String?,
    onRunMarketScan: (horizonDays: Int, scenarioNote: String, mergeIntoRadar: Boolean) -> Unit,
    onDismissScanError: () -> Unit,
    onClearMarketReport: () -> Unit,
    onGenerateAiRuleForEvent: (CityEventEntity) -> Unit,
    onAskMarketAnalyst: (String) -> Unit,
    onDismissAnalystError: () -> Unit,
    onRecommendationAction: (RevenueRecommendationEntity, String) -> Unit,
    onAddCustomRecommendation: (RevenueRecommendationEntity) -> Unit,
    onApplySimulatedRate: (Float) -> Unit,
    onAddCityEvent: (CityEventEntity) -> Unit,
    onUpdateEventStatus: (CityEventEntity, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showAddEventSheet by remember { mutableStateOf(false) }

    val baseRate = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 6800.0
    val roomsCount = rooms.size.coerceAtLeast(1)
    val currentOccPct = if (rooms.isNotEmpty()) (rooms.count { it.status == "occupied" } * 100) / roomsCount else 72
    val propertyName = propertyConfig?.propertyName ?: "Horizon Grand Heritage Hotel"
    val cityName = propertyConfig?.city ?: "Ahmedabad"

    fun shareText(title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader(
            kicker = "AI Demand & Revenue",
            title = "Market Intel",
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (marketReport != null) {
                        IconButton(
                            onClick = { shareText("Market Intelligence Brief", marketReport.toShareableText(propertyName)) },
                            modifier = Modifier.testTag("market_share_report_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Market Intel report")
                        }
                    }
                    Button(
                        onClick = { showAddEventSheet = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("market_add_event_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Event")
                    }
                }
            }
        )

        val tabs = listOf("Overview", "Simulator", "Events", "Comp-Set")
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
                    modifier = Modifier.testTag("market_tab_${label.lowercase()}")
                )
            }
        }

        when (activeTab) {
            0 -> MarketOverviewTab(
                propertyName = propertyName,
                cityName = cityName,
                baseRate = baseRate,
                roomsCount = rooms.size,
                currentOccPct = currentOccPct,
                report = marketReport,
                scanState = marketScanState,
                onRunScan = onRunMarketScan,
                onDismissError = onDismissScanError,
                onClearReport = onClearMarketReport,
                onGoSimulator = { activeTab = 1 },
                onGoEvents = { activeTab = 2 },
                onGoCompSet = { activeTab = 3 }
            )

            1 -> MarketSimulatorTab(
                rooms = rooms,
                recommendations = recommendations,
                baseRate = baseRate,
                currentOccPct = currentOccPct,
                onApplySimulatedRate = onApplySimulatedRate,
                onRecommendationAction = onRecommendationAction,
                onRunScanPrompt = { activeTab = 0 }
            )

            2 -> MarketEventsTab(
                rooms = rooms,
                events = events,
                baseRate = baseRate,
                report = marketReport,
                pricingEventId = pricingEventId,
                onGenerateAiRule = onGenerateAiRuleForEvent,
                onAddCustomRecommendation = onAddCustomRecommendation,
                onUpdateEventStatus = onUpdateEventStatus,
                onRunScanPrompt = { activeTab = 0 }
            )

            3 -> MarketCompSetAnalystTab(
                propertyName = propertyName,
                baseRate = baseRate,
                currentOccPct = currentOccPct,
                report = marketReport,
                analystState = marketAnalystState,
                analystQuestion = marketAnalystQuestion,
                analystReply = marketAnalystReply,
                onAskAnalyst = onAskMarketAnalyst,
                onDismissAnalystError = onDismissAnalystError,
                onShareText = { title, body -> shareText(title, body) },
                onRunScanPrompt = { activeTab = 0 }
            )
        }
    }

    if (showAddEventSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddEventSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            MarketAddEventSheet(
                city = cityName,
                onCancel = { showAddEventSheet = false },
                onSave = { ev ->
                    onAddCityEvent(ev)
                    showAddEventSheet = false
                }
            )
        }
    }
}

@Composable
private fun MarketOverviewTab(
    propertyName: String,
    cityName: String,
    baseRate: Double,
    roomsCount: Int,
    currentOccPct: Int,
    report: MarketIntelReport?,
    scanState: AiTaskState,
    onRunScan: (Int, String, Boolean) -> Unit,
    onDismissError: () -> Unit,
    onClearReport: () -> Unit,
    onGoSimulator: () -> Unit,
    onGoEvents: () -> Unit,
    onGoCompSet: () -> Unit
) {
    var horizonDays by remember { mutableIntStateOf(report?.horizonDays ?: 14) }
    var scenarioNote by remember { mutableStateOf(report?.scenarioNote ?: "") }
    var mergeIntoRadar by remember { mutableStateOf(true) }
    var selectedDayIdx by remember(report) { mutableIntStateOf(0) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val isScanning = scanState is AiTaskState.Loading

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // AI Market Scan Control Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text("Gemini Market Intelligence", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "$cityName · $roomsCount rooms · Live BAR ${formatInr(baseRate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (report != null) {
                            IconButton(onClick = { showClearConfirm = true }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear saved report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Horizon:", style = MaterialTheme.typography.labelLarge)
                        listOf(7, 14, 30).forEach { h ->
                            FilterChip(
                                selected = horizonDays == h,
                                onClick = { horizonDays = h },
                                label = { Text("${h}d") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = scenarioNote,
                        onValueChange = { scenarioNote = it },
                        label = { Text("Scenario focus (optional)") },
                        placeholder = { Text("e.g. Kite Festival peak or corporate slowdown") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("market_scenario_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf("Festival surge", "Wedding weekend", "Corporate slowdown", "Direct-booking push").forEach { chip ->
                            FilterChip(
                                selected = scenarioNote == chip,
                                onClick = { scenarioNote = if (scenarioNote == chip) "" else chip },
                                label = { Text(chip) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = mergeIntoRadar,
                            onCheckedChange = { mergeIntoRadar = it }
                        )
                        Text(
                            "Auto-add discovered events & pricing rules to radar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { onRunScan(horizonDays, scenarioNote, mergeIntoRadar) },
                        enabled = !isScanning,
                        modifier = Modifier.fillMaxWidth().testTag("market_run_scan_btn")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing Market & Comp-Set...")
                        } else {
                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (report == null) "Run Gemini Market Scan" else "Refresh Gemini Market Scan")
                        }
                    }
                }
            }
        }

        if (scanState is AiTaskState.Error) {
            item {
                MarketErrorCard(
                    message = scanState.message,
                    onRetry = { onRunScan(horizonDays, scenarioNote, mergeIntoRadar) },
                    onDismiss = onDismissError
                )
            }
        }

        if (report == null) {
            item {
                MarketActionEmptyCard(
                    icon = Icons.Rounded.Radar,
                    title = "No Live Intelligence Report Yet",
                    subtitle = "Run a Gemini Market Scan above to generate a live ${horizonDays}-day demand & RevPAR forecast chart, comp-set rate-gap matrix, audience segments, and prioritized pricing actions grounded in $propertyName's live rooms and rates.",
                    actionLabel = if (isScanning) null else "Launch ${horizonDays}d Scan",
                    onAction = { onRunScan(horizonDays, scenarioNote, mergeIntoRadar) }
                )
            }
        } else {
            // Executive Regime Hero Card
            item {
                val regimeTone = when (report.marketRegime.lowercase()) {
                    "surging", "compressed" -> PillTone.GOLD
                    "soft" -> PillTone.CORAL
                    else -> PillTone.EMERALD
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF102A27), Color(0xFF1C4741))))
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("MARKET REGIME · ${report.horizonDays}D", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                StatusPill(report.marketRegime.replaceFirstChar { it.uppercase() }, regimeTone)
                            }
                            Text(
                                report.executiveSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFCFBF4)
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                HeroStat("ADR Gap", "${if (report.adrGapPct >= 0) "+" else ""}${report.adrGapPct}%")
                                HeroStat("Min Stay", "${report.recommendedMinStay} Night(s)")
                                HeroStat("Direct Goal", "${report.directShareTargetPct}%")
                                HeroStat("Occ Now", "$currentOccPct%")
                            }
                            Text(
                                "Generated ${relativeTimeAgo(report.generatedAtEpochMs)}" +
                                    if (report.scenarioNote.isNotBlank()) " · Scenario: ${report.scenarioNote}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1DBD2)
                            )
                        }
                    }
                }
            }

            // MPI / ARI / RGI Index Cards
            item {
                MarketIndexGaugeRow(
                    mpi = report.mpiIndex,
                    ari = report.ariIndex,
                    rgi = report.rgiIndex
                )
            }

            // Interactive Demand & RevPAR Forecast Chart
            item {
                DemandForecastChartCard(
                    days = report.forecastDays,
                    selectedIndex = selectedDayIdx,
                    onSelectIndex = { selectedDayIdx = it }
                )
            }

            // Quick jump actions
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onGoSimulator, modifier = Modifier.weight(1f)) {
                        Text("Simulator", maxLines = 1)
                    }
                    OutlinedButton(onClick = onGoEvents, modifier = Modifier.weight(1f)) {
                        Text("Segments (${report.audienceSegments.size})", maxLines = 1)
                    }
                    OutlinedButton(onClick = onGoCompSet, modifier = Modifier.weight(1f)) {
                        Text("Comp-Set", maxLines = 1)
                    }
                }
            }

            // Action Checklist
            if (report.actionChecklist.isNotEmpty()) {
                item {
                    Text("GM Action Checklist", style = MaterialTheme.typography.titleMedium)
                }
                items(report.actionChecklist) { action ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(action, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Saved Report?") },
            text = { Text("This clears the cached AI forecast, comp-set matrix, and segments. Tracked events and pricing rules stay in your database.") },
            confirmButton = {
                Button(onClick = {
                    showClearConfirm = false
                    onClearReport()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HeroStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChampagneGold.copy(alpha = 0.85f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFCFBF4))
    }
}

@Composable
private fun MarketSimulatorTab(
    rooms: List<RoomEntity>,
    recommendations: List<RevenueRecommendationEntity>,
    baseRate: Double,
    currentOccPct: Int,
    onApplySimulatedRate: (Float) -> Unit,
    onRecommendationAction: (RevenueRecommendationEntity, String) -> Unit,
    onRunScanPrompt: () -> Unit
) {
    var rateAdjPct by remember { mutableFloatStateOf(10f) }
    var demandSwingPct by remember { mutableFloatStateOf(10f) }
    var directSharePct by remember { mutableFloatStateOf(38f) }
    var otaCommissionPct by remember { mutableFloatStateOf(18f) }
    var enforceMinStay by remember { mutableStateOf(true) }
    var recFilter by remember { mutableStateOf("All") }
    var showApplyConfirm by remember { mutableStateOf(false) }

    val roomsCount = rooms.size.coerceAtLeast(1).toDouble()
    val currentOcc = currentOccPct / 100.0
    val simulatedOcc = (currentOcc + (demandSwingPct / 300.0) - (rateAdjPct / 280.0) + if (enforceMinStay) 0.04 else 0.0).coerceIn(0.30, 0.99)
    val simulatedRate = baseRate * (1.0 + rateAdjPct / 100.0)
    val grossRevPar = simulatedRate * simulatedOcc

    // Blended commission factor: direct web ~2% payment gateway vs OTA commission %
    val otaShare = 1.0 - (directSharePct / 100.0)
    val blendedCommPct = (otaShare * (otaCommissionPct / 100.0)) + ((directSharePct / 100.0) * 0.02)
    val netRevPar = grossRevPar * (1.0 - blendedCommPct)
    val gross3DayTotal = grossRevPar * roomsCount * 3
    val net3DayTotal = netRevPar * roomsCount * 3
    val baselineOtaComm = gross3DayTotal * (otaCommissionPct / 100.0)
    val directSavings3Day = (baselineOtaComm - (gross3DayTotal * blendedCommPct)).coerceAtLeast(0.0)

    val filteredRecs = when (recFilter) {
        "Pending" -> recommendations.filter { it.status == "pending" }
        "Approved" -> recommendations.filter { it.status == "approved" }
        "Dismissed" -> recommendations.filter { it.status == "dismissed" }
        else -> recommendations
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Revenue & Channel Mix Simulator", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Live base BAR ${formatInr(baseRate)} · ${rooms.size} rooms · $currentOccPct% occ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text("Rate Adjustment: ${if (rateAdjPct >= 0) "+" else ""}${rateAdjPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = rateAdjPct, onValueChange = { rateAdjPct = it }, valueRange = -20f..50f)

                    Text("Demand Swing: ${if (demandSwingPct >= 0) "+" else ""}${demandSwingPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = demandSwingPct, onValueChange = { demandSwingPct = it }, valueRange = -30f..60f)

                    Text("Direct Web Share: ${directSharePct.roundToInt()}% (OTA ${(100 - directSharePct.roundToInt())}%)", style = MaterialTheme.typography.labelLarge)
                    Slider(value = directSharePct, onValueChange = { directSharePct = it }, valueRange = 10f..80f)

                    Text("Avg OTA Commission: ${otaCommissionPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = otaCommissionPct, onValueChange = { otaCommissionPct = it }, valueRange = 12f..25f)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enforce 2-Night Min Stay", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enforceMinStay, onCheckedChange = { enforceMinStay = it })
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SimMetric("Proj. Occ", "${(simulatedOcc * 100).roundToInt()}%")
                        SimMetric("Gross RevPAR", formatInr(grossRevPar))
                        SimMetric("Net RevPAR", formatInr(netRevPar), highlight = true)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SimMetric("3-Day Gross", formatInr(gross3DayTotal))
                        SimMetric("3-Day Net", formatInr(net3DayTotal))
                        SimMetric("Comm. Saved", formatInr(directSavings3Day), highlight = true)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { showApplyConfirm = true },
                        modifier = Modifier.fillMaxWidth().testTag("market_apply_bulk_shift_btn")
                    ) {
                        Text("Apply ${if (rateAdjPct >= 0) "+" else ""}${rateAdjPct.roundToInt()}% BAR Shift Across ${rooms.size} Rooms")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI Pricing Queue (${recommendations.count { it.status == "pending" }} pending)", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRunScanPrompt) { Text("Scan More") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("All", "Pending", "Approved", "Dismissed").forEach { f ->
                    FilterChip(selected = recFilter == f, onClick = { recFilter = f }, label = { Text(f) })
                }
            }
        }

        if (filteredRecs.isEmpty()) {
            item {
                MarketActionEmptyCard(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    title = "No Pricing Rules Here",
                    subtitle = "Run a Gemini Market Scan or tap 'AI Price' on any city event to populate dynamic room-type recommendations.",
                    actionLabel = "Open AI Scan",
                    onAction = onRunScanPrompt
                )
            }
        } else {
            items(filteredRecs, key = { it.id }) { rec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            StatusPill("${rec.confidencePct}% conf", if (rec.status == "approved") PillTone.EMERALD else PillTone.GOLD)
                        }
                        Text(
                            "${rec.roomType} · ${rec.dateWindow} · ${formatInr(rec.currentRate)} → ${formatInr(rec.suggestedRate)} (Uplift ${formatInr(rec.projectedUpliftInr)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(rec.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (rec.status == "pending") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRecommendationAction(rec, "approved") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Approve Rate") }
                                OutlinedButton(onClick = { onRecommendationAction(rec, "dismissed") }) { Text("Dismiss") }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(rec.status.replaceFirstChar { it.uppercase() }, roomStatusTone(rec.status))
                                if (rec.status == "dismissed") {
                                    TextButton(onClick = { onRecommendationAction(rec, "pending") }) { Text("Restore") }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showApplyConfirm) {
        AlertDialog(
            onDismissRequest = { showApplyConfirm = false },
            title = { Text("Apply Bulk Rate Shift?") },
            text = { Text("Adjust nightly BAR across all ${rooms.size} rooms by ${if (rateAdjPct >= 0) "+" else ""}${rateAdjPct.roundToInt()}%? Existing reservations keep their booked rate.") },
            confirmButton = {
                Button(onClick = {
                    showApplyConfirm = false
                    onApplySimulatedRate(rateAdjPct)
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showApplyConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SimMetric(label: String, value: String, highlight: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MarketEventsTab(
    rooms: List<RoomEntity>,
    events: List<CityEventEntity>,
    baseRate: Double,
    report: MarketIntelReport?,
    pricingEventId: String?,
    onGenerateAiRule: (CityEventEntity) -> Unit,
    onAddCustomRecommendation: (RevenueRecommendationEntity) -> Unit,
    onUpdateEventStatus: (CityEventEntity, String) -> Unit,
    onRunScanPrompt: () -> Unit
) {
    var demandFilter by remember { mutableStateOf("All") }
    var showDismissed by remember { mutableStateOf(false) }

    val shownEvents = events.filter { ev ->
        (showDismissed || ev.status == "active") &&
            (demandFilter == "All" || ev.demandLevel.equals(demandFilter, ignoreCase = true))
    }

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
                Text("City Demand Radar", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showDismissed = !showDismissed }) {
                    Text(if (showDismissed) "Hide Dismissed" else "Show Dismissed")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("All", "Extreme", "High", "Moderate", "Low").forEach { f ->
                    FilterChip(selected = demandFilter == f, onClick = { demandFilter = f }, label = { Text(f) })
                }
            }
        }

        if (shownEvents.isEmpty()) {
            item {
                MarketActionEmptyCard(
                    icon = Icons.Rounded.Radar,
                    title = "No Matching Events",
                    subtitle = "Try clearing filters, adding an event manually, or running a Gemini Market Scan to discover upcoming city demand spikes.",
                    actionLabel = "Run AI Scan",
                    onAction = onRunScanPrompt
                )
            }
        } else {
            items(shownEvents, key = { it.id }) { ev ->
                val isPricingThis = pricingEventId == ev.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${ev.venue} · ${ev.distanceKm} km · ${ev.category} · in ${ev.daysOut}d",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill("${ev.demandLevel} · ${ev.impactScore}", roomStatusTone(ev.demandLevel))
                        }
                        Text(
                            "${shortDate(ev.startDate)} – ${shortDate(ev.endDate)} · Market Occ ${ev.avgOccupancyPct}% · Uplift ${formatInr(ev.upliftPotentialInr)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (ev.status == "active") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onGenerateAiRule(ev) },
                                    enabled = pricingEventId == null,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("event_ai_price_${ev.id}")
                                ) {
                                    if (isPricingThis) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Pricing...")
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("AI Price")
                                    }
                                }
                                TextButton(onClick = {
                                    val suggested = ((baseRate * 1.15) / 50.0).toInt() * 50.0
                                    onAddCustomRecommendation(
                                        RevenueRecommendationEntity(
                                            id = UUID.randomUUID().toString(),
                                            title = "Event BAR · ${ev.title.take(20)}",
                                            roomType = rooms.firstOrNull()?.roomType ?: "Heritage King",
                                            dateWindow = "${shortDate(ev.startDate)} – ${shortDate(ev.endDate)}",
                                            currentRate = baseRate,
                                            suggestedRate = suggested,
                                            projectedUpliftInr = ev.upliftPotentialInr * 0.4,
                                            confidencePct = ev.impactScore.coerceIn(55, 95),
                                            rationale = "Auto-created from ${ev.title} (${ev.demandLevel} demand, ${ev.avgOccupancyPct}% occ)."
                                        )
                                    )
                                }) { Text("Quick Rule") }
                                Spacer(modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = { onUpdateEventStatus(ev, "dismissed") }) { Text("Hide") }
                            }
                        } else {
                            OutlinedButton(onClick = { onUpdateEventStatus(ev, "active") }) { Text("Restore") }
                        }
                    }
                }
            }
        }

        // Audience Segments section (from Gemini Market Scan)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Audience & Booking Segments", style = MaterialTheme.typography.titleMedium)
            }
        }

        val segments = report?.audienceSegments.orEmpty()
        if (segments.isEmpty()) {
            item {
                MarketActionEmptyCard(
                    icon = Icons.Rounded.Groups,
                    title = "No Segment Intelligence Yet",
                    subtitle = "Run a Gemini Market Scan on the Overview tab to map guest segments, lead times, willingness-to-pay, and direct package offers.",
                    actionLabel = "Go to Overview",
                    onAction = onRunScanPrompt
                )
            }
        } else {
            items(segments) { seg ->
                AudienceSegmentCard(seg)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun AudienceSegmentCard(seg: AudienceSegment) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(seg.segmentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                StatusPill("${seg.sharePct}% share", PillTone.EMERALD)
            }
            Text(
                "Lead time: ${seg.avgLeadDays}d · WTP: ${seg.willingnessToPay} · Channel: ${seg.bookingChannel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(seg.recommendedOffer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MarketCompSetAnalystTab(
    propertyName: String,
    baseRate: Double,
    currentOccPct: Int,
    report: MarketIntelReport?,
    analystState: AiTaskState,
    analystQuestion: String,
    analystReply: String,
    onAskAnalyst: (String) -> Unit,
    onDismissAnalystError: () -> Unit,
    onShareText: (String, String) -> Unit,
    onRunScanPrompt: () -> Unit
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf("") }
    val isBusy = analystState is AiTaskState.Loading || analystState is AiTaskState.Streaming

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (report == null || report.compSet.isEmpty()) {
            item {
                MarketActionEmptyCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "No Comp-Set Benchmarks Yet",
                    subtitle = "Run a Gemini Market Scan to benchmark $propertyName against nearby peer hotels with rate-gap visualization.",
                    actionLabel = "Run Gemini Scan",
                    onAction = onRunScanPrompt
                )
            }
        } else {
            item {
                CompSetComparisonCard(
                    propertyName = propertyName,
                    yourAvgBar = baseRate,
                    yourOccPct = currentOccPct,
                    compSet = report.compSet
                )
            }
        }

        // Streaming AI Market Analyst Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("AI Revenue & Market Analyst", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Ask live questions grounded in your rates, occupancy & comp-set",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        listOf(
                            "Where are we underpriced?",
                            "How to shift OTA guests direct?",
                            "Best weekend package strategy?",
                            "Which room type drives RevPAR?"
                        ).forEach { quick ->
                            FilterChip(
                                selected = false,
                                onClick = { if (!isBusy) onAskAnalyst(quick) },
                                label = { Text(quick, maxLines = 1) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            placeholder = { Text("Ask revenue strategy question...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("market_analyst_input")
                        )
                        Button(
                            onClick = {
                                val q = promptText.trim()
                                if (q.isNotEmpty()) {
                                    promptText = ""
                                    onAskAnalyst(q)
                                }
                            },
                            enabled = promptText.isNotBlank() && !isBusy,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.testTag("market_analyst_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ask AI analyst", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (analystState is AiTaskState.Loading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Text("Thinking with live revenue telemetry...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (analystState is AiTaskState.Error) {
                        MarketErrorCard(
                            message = analystState.message,
                            onRetry = { if (analystQuestion.isNotBlank()) onAskAnalyst(analystQuestion) },
                            onDismiss = onDismissAnalystError
                        )
                    }

                    if (analystReply.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (analystQuestion.isNotBlank()) {
                                    Text(
                                        "Q: $analystQuestion",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    analystReply + if (analystState is AiTaskState.Streaming) " ▌" else "",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (analystState !is AiTaskState.Streaming) {
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Market Analysis", analystReply))
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy analysis", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onShareText("AI Market Analysis", analystReply) }) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Share analysis", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun MarketActionEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyStateCard(icon = icon, title = title, subtitle = subtitle)
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun MarketErrorCard(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRetry) { Text("Retry") }
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun MarketAddEventSheet(city: String, onCancel: () -> Unit, onSave: (CityEventEntity) -> Unit) {
    var title by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Conference") }
    var demand by remember { mutableStateOf("high") }
    var daysOut by remember { mutableIntStateOf(7) }
    var upliftText by remember { mutableStateOf("75000") }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Track City Demand Event", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Venue") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Festival", "Conference", "Corporate", "Culture", "Sports").forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("extreme", "high", "moderate", "low").forEach { d ->
                FilterChip(selected = demand == d, onClick = { demand = d }, label = { Text(d.replaceFirstChar { it.uppercase() }) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("In:", style = MaterialTheme.typography.labelLarge)
            listOf(2, 5, 7, 14, 30).forEach { d ->
                FilterChip(selected = daysOut == d, onClick = { daysOut = d }, label = { Text("${d}d") })
            }
        }
        OutlinedTextField(
            value = upliftText,
            onValueChange = { upliftText = it.filter { c -> c.isDigit() } },
            label = { Text("Projected Revenue Uplift (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val score = when (demand) {
                        "extreme" -> 94
                        "high" -> 82
                        "moderate" -> 66
                        else -> 48
                    }
                    onSave(
                        CityEventEntity(
                            id = UUID.randomUUID().toString(),
                            title = title.trim(),
                            city = city,
                            category = category,
                            startDate = dayOffsetIso(daysOut.toLong()),
                            endDate = dayOffsetIso((daysOut + 2).toLong()),
                            daysOut = daysOut,
                            demandLevel = demand,
                            impactScore = score,
                            avgOccupancyPct = (score - 4).coerceIn(50, 96),
                            marketGapPct = (score / 5).coerceIn(8, 28),
                            upliftPotentialInr = upliftText.toDoubleOrNull() ?: 60000.0,
                            venue = venue.trim().ifBlank { "City Convention District" },
                            distanceKm = 4.5
                        )
                    )
                },
                enabled = title.trim().length >= 3,
                modifier = Modifier.weight(1f)
            ) { Text("Track Event") }
        }
    }
}
