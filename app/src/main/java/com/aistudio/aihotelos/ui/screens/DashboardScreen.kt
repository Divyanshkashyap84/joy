package com.aistudio.aihotelos.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.BrandWordmark
import com.aistudio.aihotelos.ui.components.EditorialSectionHeader
import com.aistudio.aihotelos.ui.components.MetricTile
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.RevenueTrendChart
import com.aistudio.aihotelos.ui.components.RoomInventoryBar
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DeepSidebarForest
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.relativeTimeAgo
import com.aistudio.aihotelos.util.shortDate
import com.aistudio.aihotelos.util.todayIso

private data class RoomStats(
    val occupied: Int,
    val available: Int,
    val cleaning: Int,
    val maintenance: Int,
    val total: Int,
    val occupancyPct: Int,
    val avgBar: Double,
    val revPar: Double
)

private data class FlowStepCardData(
    val number: String,
    val title: String,
    val countLabel: String,
    val isUrgent: Boolean,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    property: PropertyConfigEntity?,
    activeRole: StaffRole,
    rooms: List<RoomEntity>,
    reservations: List<ReservationEntity>,
    invoices: List<InvoiceEntity>,
    housekeepingTasks: List<HousekeepingTaskEntity>,
    maintenanceTickets: List<MaintenanceTicketEntity>,
    diningOrders: List<DiningOrderEntity>,
    cityEvents: List<CityEventEntity>,
    aiInsights: List<AiInsightEntity>,
    auditLogs: List<AuditLogEntity>,
    insightsState: AiTaskState,
    channelAlertCount: Int = 0,
    fullPulseMode: Boolean = false,
    onToggleFullPulse: (Boolean) -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onGenerateInsights: () -> Unit,
    onDismissInsightsError: () -> Unit,
    onUpdateReservationStatus: (ReservationEntity, String) -> Unit,
    onNavigateAiManager: () -> Unit,
    onNavigateBookings: () -> Unit,
    onNavigateRooms: () -> Unit,
    onNavigateHousekeeping: () -> Unit,
    onNavigateDining: () -> Unit,
    onNavigateMarket: () -> Unit,
    onNavigateChannels: () -> Unit = onNavigateMarket,
    onNavigateWhatsApp: () -> Unit,
    onNavigateAudit: () -> Unit,
    onNavigateRoleSettings: () -> Unit,
    onLaunchSmartScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = remember { todayIso() }

    // Memoize aggregations so 90/120Hz scrolling skips redundant list passes
    val roomStats = remember(rooms) {
        val occ = rooms.count { it.status == "occupied" }
        val avail = rooms.count { it.status == "available" }
        val clean = rooms.count { it.status == "cleaning" }
        val maint = rooms.count { it.status == "maintenance" }
        val tot = rooms.size.coerceAtLeast(1)
        val bar = if (rooms.isNotEmpty()) rooms.map { it.nightlyRate }.average() else 0.0
        RoomStats(
            occupied = occ,
            available = avail,
            cleaning = clean,
            maintenance = maint,
            total = tot,
            occupancyPct = (occ * 100) / tot,
            avgBar = bar,
            revPar = bar * (occ.toDouble() / tot)
        )
    }

    val (paidRevenue, openFolio, dailyTotals) = remember(invoices) {
        var paid = 0.0
        var open = 0.0
        val byDate = sortedMapOf<String, Double>()
        for (inv in invoices) {
            if (inv.status == "paid") paid += inv.totalAmount
            if (inv.status == "open") open += inv.totalAmount
            if (inv.status == "paid" || inv.status == "open") {
                byDate[inv.createdDate] = (byDate[inv.createdDate] ?: 0.0) + inv.totalAmount
            }
        }
        val list = byDate.entries.toList().takeLast(14).map { it.key to it.value.toFloat() }
        Triple(paid, open, list)
    }

    val chartPoints = remember(dailyTotals) { dailyTotals.map { it.second } }

    val (diningSales, activeKot) = remember(diningOrders) {
        diningOrders.sumOf { it.totalAmount } to diningOrders.count { it.status != "Served" }
    }
    val pendingHk = remember(housekeepingTasks) {
        housekeepingTasks.count { it.status == "Pending" || it.status == "In Progress" }
    }
    val openMaint = remember(maintenanceTickets) {
        maintenanceTickets.count { it.status != "Resolved" }
    }
    val (todayArrivals, todayDepartures, combinedMovements) = remember(reservations, today) {
        val arr = reservations.filter { it.checkIn == today && it.status != "cancelled" }
        val dep = reservations.filter { it.checkOut == today && it.status != "cancelled" }
        Triple(arr, dep, (arr + dep).distinctBy { it.id })
    }
    val pendingArrivalsCount = remember(todayArrivals) {
        todayArrivals.count { it.status == "confirmed" || it.status == "pending" }
    }
    val (allActiveEvents, shownEvents, totalUplift) = remember(cityEvents) {
        val active = cityEvents.filter { it.status == "active" }
        Triple(active, active.take(3), active.sumOf { it.upliftPotentialInr })
    }

    val openFolioCount = remember(invoices) { invoices.count { it.status == "open" } }
    val nextStepIndex = remember(pendingArrivalsCount, pendingHk, openMaint, openFolioCount, channelAlertCount) {
        when {
            pendingArrivalsCount > 0 -> 0
            (pendingHk + openMaint) > 0 -> 1
            openFolioCount > 0 -> 2
            channelAlertCount > 0 -> 3
            else -> 0
        }
    }

    val flowSteps = listOf(
        FlowStepCardData(
            number = "1",
            title = "Check-in",
            countLabel = if (pendingArrivalsCount > 0) "$pendingArrivalsCount waiting" else "${roomStats.available} rooms open",
            isUrgent = pendingArrivalsCount > 0,
            icon = Icons.Rounded.DocumentScanner,
            testTag = "flow_step_checkin",
            onClick = onLaunchSmartScan
        ),
        FlowStepCardData(
            number = "2",
            title = "Rooms & Ops",
            countLabel = if (pendingHk + openMaint > 0) "${pendingHk + openMaint} pending" else "All clear",
            isUrgent = pendingHk + openMaint > 0,
            icon = Icons.Rounded.CleaningServices,
            testTag = "flow_step_rooms",
            onClick = onNavigateHousekeeping
        ),
        FlowStepCardData(
            number = "3",
            title = "Desk & Bill",
            countLabel = if (openFolioCount > 0) "$openFolioCount open bill(s)" else "${todayDepartures.size} dep today",
            isUrgent = openFolioCount > 0,
            icon = Icons.Rounded.CalendarMonth,
            testTag = "flow_step_desk",
            onClick = onNavigateBookings
        ),
        FlowStepCardData(
            number = "4",
            title = "Sync & Grow",
            countLabel = if (channelAlertCount > 0) "$channelAlertCount alert(s)" else "${allActiveEvents.size} event(s)",
            isUrgent = channelAlertCount > 0,
            icon = Icons.Rounded.Sync,
            testTag = "flow_step_sync",
            onClick = if (channelAlertCount > 0) onNavigateChannels else onNavigateMarket
        )
    )

    val isRefreshing = insightsState is AiTaskState.Loading

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onGenerateInsights,
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Editorial Property Hero Banner
            item(key = "hero_banner", contentType = "hero") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = DeepSidebarForest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 186.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hotel_arrival),
                            contentDescription = "Horizon Grand Heritage Hotel arrival",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF0A1E1C).copy(alpha = 0.65f),
                                            Color(0xFF091C1A).copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrandWordmark(onDark = true)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = onOpenGuide,
                                        modifier = Modifier.testTag("dashboard_guide_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                            contentDescription = "How to use app",
                                            tint = ChampagneGold
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF1A3A35).copy(alpha = 0.92f),
                                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clickable { onNavigateRoleSettings() }
                                            .testTag("role_badge_chip")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = activeRole.displayLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ChampagneGold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Column {
                                Text(
                                    text = (property?.city ?: "Ahmedabad").uppercase() + " · " + today,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = property?.propertyName ?: "Horizon Grand Heritage Hotel",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFFCFBF4),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onNavigateAiManager,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ChampagneGold,
                                            contentColor = DeepSidebarForest
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("hero_ask_ai_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Ask AI Manager", style = MaterialTheme.typography.labelLarge)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val briefing = buildString {
                                                appendLine("${property?.propertyName ?: "Horizon Grand"} — Daily Briefing ($today)")
                                                appendLine("Occupancy: ${roomStats.occupancyPct}% (${roomStats.occupied}/${rooms.size} rooms · ${roomStats.available} open)")
                                                appendLine("ADR: ${formatInr(roomStats.avgBar)} | RevPAR: ${formatInr(roomStats.revPar)}")
                                                appendLine("Collected Revenue: ${formatInr(paidRevenue)} | Open Folios: ${formatInr(openFolio)}")
                                                appendLine("Ops: $pendingHk HK pending · $openMaint Maint open · $activeKot Active KOTs")
                                                appendLine("Events Uplift Radar: ${formatInr(totalUplift)} across ${allActiveEvents.size} events")
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, briefing)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Daily Briefing"))
                                        },
                                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share daily briefing", tint = ChampagneGold, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Smart Guest Check-in (Primary One-Tap Action)
            item(key = "smart_checkin", contentType = "action_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill("OFFLINE ID + QR", PillTone.EMERALD)
                                Text(
                                    text = "${todayArrivals.size} arr · ${todayDepartures.size} dep · ${roomStats.available} open",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Smart Guest Check-in",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Scan ID to auto-fill & check in — no typing needed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onLaunchSmartScan,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_smart_checkin_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan ID")
                        }
                    }
                }
            }

            // 3. Sequence-Based Daily Flow Stepper ("What should I do next?")
            item(key = "daily_flow_stepper", contentType = "stepper") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("YOUR DAILY FLOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Text("Follow Steps 1 → 4", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = onOpenGuide, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("How it works")
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        flowSteps.forEachIndexed { idx, stepData ->
                            FlowStepCard(
                                data = stepData,
                                isNextRecommended = idx == nextStepIndex
                            )
                        }
                    }
                }
            }

            // 4. Clean Mode Switcher: Today's Flow (Focused) vs Full Pulse (Analytics & Tools)
            item(key = "view_mode_toggle", contentType = "toggle") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeSegmentButton(
                            label = "Today's Flow",
                            selected = !fullPulseMode,
                            onClick = { onToggleFullPulse(false) },
                            modifier = Modifier.weight(1f).testTag("dashboard_mode_focus")
                        )
                        ModeSegmentButton(
                            label = "Full Pulse",
                            selected = fullPulseMode,
                            onClick = { onToggleFullPulse(true) },
                            modifier = Modifier.weight(1f).testTag("dashboard_mode_full")
                        )
                    }
                }
            }

            // 5. Primary KPIs Grid (2x2) + Room Inventory Strip
            item(key = "kpi_grid", contentType = "kpis") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "Occupancy",
                            value = "${roomStats.occupancyPct}%",
                            subtitle = "${roomStats.occupied} of ${rooms.size} · ADR ${formatInr(roomStats.avgBar)}",
                            icon = Icons.Rounded.Hotel,
                            accentDotColor = if (roomStats.occupancyPct >= 60) Color(0xFF2B7A62) else Color(0xFFC79B4B),
                            modifier = Modifier.weight(1f).clickable { onNavigateRooms() }
                        )
                        MetricTile(
                            label = "Collected Revenue",
                            value = formatInr(paidRevenue),
                            subtitle = "RevPAR ${formatInr(roomStats.revPar)} · Open ${formatInr(openFolio)}",
                            icon = Icons.Rounded.CurrencyRupee,
                            accentDotColor = Color(0xFFC79B4B),
                            modifier = Modifier.weight(1f).clickable { onNavigateBookings() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "Housekeeping",
                            value = "$pendingHk",
                            subtitle = "${roomStats.cleaning} turning over",
                            icon = Icons.Rounded.CleaningServices,
                            modifier = Modifier.weight(1f).clickable { onNavigateHousekeeping() }
                        )
                        MetricTile(
                            label = "Maintenance & F&B",
                            value = "$openMaint open",
                            subtitle = "$activeKot KOT · ${formatInr(diningSales)}",
                            icon = if (openMaint > 0) Icons.Rounded.Build else Icons.Rounded.Restaurant,
                            accentDotColor = if (openMaint > 1) Color(0xFFB54534) else null,
                            modifier = Modifier.weight(1f).clickable { onNavigateDining() }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth().clickable { onNavigateRooms() }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ROOM INVENTORY MIX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            RoomInventoryBar(
                                available = roomStats.available,
                                occupied = roomStats.occupied,
                                cleaning = roomStats.cleaning,
                                maintenance = roomStats.maintenance
                            )
                        }
                    }
                }
            }

            // 6. Today's Movements (kept in BOTH modes for fast front-desk flow)
            item(key = "movements_header", contentType = "header") {
                EditorialSectionHeader(
                    kicker = "Front Desk",
                    title = "Today's Movements",
                    trailing = { TextButton(onClick = onNavigateBookings) { Text("Open Desk") } }
                )
            }

            item(key = "movements_card", contentType = "card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (combinedMovements.isEmpty()) {
                            Text(
                                "No scheduled check-ins or check-outs for today. Pull down to refresh or tap Scan ID for walk-ins.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            combinedMovements.forEach { res ->
                                val isArrival = res.checkIn == today
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                        ) {
                                            Icon(
                                                if (isArrival) Icons.Rounded.Bed else Icons.Rounded.MeetingRoom,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(res.guestName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "Room ${res.roomNumber ?: "Unassigned"} · ${if (isArrival) "Arrival" else "Departure"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    when {
                                        res.status == "confirmed" -> OutlinedButton(
                                            onClick = { onUpdateReservationStatus(res, "checked_in") },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Check In", style = MaterialTheme.typography.labelMedium) }
                                        !isArrival && res.status == "checked_in" -> OutlinedButton(
                                            onClick = { onUpdateReservationStatus(res, "checked_out") },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Check Out", style = MaterialTheme.typography.labelMedium) }
                                        else -> StatusPill(
                                            text = res.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                            tone = roomStatusTone(res.status)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progressive disclosure CTA when in Today's Flow mode
            if (!fullPulseMode) {
                item(key = "expand_full_pulse", contentType = "cta") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleFullPulse(true) }
                            .testTag("dashboard_expand_pulse_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "More Insights Ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap for Quick Actions, Revenue Chart, ${aiInsights.size} AI Insights, ${allActiveEvents.size} City Events & Audit Log.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Show Full Pulse",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Full Pulse Sections (Hidden in Today's Flow mode to keep Home calm and uncluttered)
            if (fullPulseMode) {
                item(key = "quick_actions", contentType = "chips") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        QuickActionChip("New Booking", Icons.Rounded.Add, onNavigateBookings)
                        QuickActionChip("WhatsApp", Icons.AutoMirrored.Rounded.Chat, onNavigateWhatsApp)
                        QuickActionChip("Room QR", Icons.Rounded.QrCode2, onNavigateRooms)
                        QuickActionChip("Housekeeping", Icons.Rounded.CleaningServices, onNavigateHousekeeping)
                        QuickActionChip("Dining KOT", Icons.Rounded.Restaurant, onNavigateDining)
                        QuickActionChip("Market Radar", Icons.Rounded.Event, onNavigateMarket)
                    }
                }

                item(key = "revenue_chart", contentType = "chart") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("REVENUE PULSE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    Text(formatInr(paidRevenue + openFolio), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                                StatusPill(
                                    text = if (dailyTotals.size >= 2) "Live · ${dailyTotals.size}d ledger" else "Live · ${invoices.size} invoice(s)",
                                    tone = PillTone.NEUTRAL,
                                    icon = Icons.AutoMirrored.Rounded.TrendingUp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            if (chartPoints.size >= 2) {
                                RevenueTrendChart(values = chartPoints)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(shortDate(dailyTotals.first().first), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Latest (${shortDate(dailyTotals.last().first)}) · Paid + Open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Text(
                                    text = "Trend chart plots real invoice days once at least 2 distinct billing dates exist in the ledger (currently ${dailyTotals.size}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "insights_header", contentType = "header") {
                    EditorialSectionHeader(
                        kicker = "Live Intelligence",
                        title = "AI Executive Insights",
                        trailing = {
                            OutlinedButton(
                                onClick = onGenerateInsights,
                                enabled = insightsState !is AiTaskState.Loading,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("generate_insights_button")
                            ) {
                                if (insightsState is AiTaskState.Loading) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyzing…", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    )
                }

                if (insightsState is AiTaskState.Error) {
                    item(key = "insights_error", contentType = "error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(insightsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                                TextButton(onClick = onDismissInsightsError) { Text("Dismiss") }
                            }
                        }
                    }
                }

                items(aiInsights, key = { "insight_${it.id}" }, contentType = { "insight" }) { insight ->
                    val tone = when (insight.severity.lowercase()) {
                        "positive" -> PillTone.EMERALD
                        "warning" -> PillTone.AMBER
                        "critical" -> PillTone.CORAL
                        else -> PillTone.GOLD
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth().clickable {
                            when (insight.category.lowercase()) {
                                "revenue" -> onNavigateMarket()
                                "operations", "staff" -> onNavigateRooms()
                                "guest" -> onNavigateBookings()
                                else -> onNavigateAiManager()
                            }
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(text = insight.category.replaceFirstChar { it.uppercase() }, tone = tone)
                                Text(shortDate(insight.forDate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(insight.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(insight.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                item(key = "city_events_card", contentType = "events") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                                    ) {
                                        Icon(Icons.Rounded.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("City Events & Demand", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${formatInr(totalUplift)} across ${allActiveEvents.size} active event(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(onClick = onNavigateMarket, modifier = Modifier.testTag("open_market_intel_button")) {
                                    Text("Radar")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            shownEvents.forEachIndexed { idx, ev ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth().clickable { onNavigateMarket() }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${shortDate(ev.startDate)} · in ${ev.daysOut}d", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusPill(text = "${ev.demandLevel} · ${ev.impactScore}", tone = roomStatusTone(ev.demandLevel))
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            MiniStat("Occ", "${ev.avgOccupancyPct}%")
                                            MiniStat("Gap", "${ev.marketGapPct}%")
                                            MiniStat("Uplift", formatInr(ev.upliftPotentialInr))
                                        }
                                    }
                                }
                                if (idx < shownEvents.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                item(key = "audit_header", contentType = "header") {
                    EditorialSectionHeader(
                        kicker = "Audit Trail",
                        title = "Recent Activity",
                        trailing = { TextButton(onClick = onNavigateAudit) { Text("View All") } }
                    )
                }

                item(key = "audit_card", contentType = "card") {
                    AnimatedVisibility(visible = auditLogs.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                auditLogs.take(5).forEach { log ->
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${log.entityType} · ${log.actorRole} · ${relativeTimeAgo(log.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FlowStepCard(
    data: FlowStepCardData,
    isNextRecommended: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isNextRecommended) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isNextRecommended) 1.5.dp else 1.dp,
            color = if (isNextRecommended) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .width(146.dp)
            .clickable { data.onClick() }
            .testTag(data.testTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .background(
                            if (isNextRecommended) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape
                        )
                ) {
                    Text(
                        text = data.number,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isNextRecommended) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isNextRecommended) {
                    StatusPill("NEXT", PillTone.GOLD)
                } else {
                    Icon(
                        imageVector = data.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = data.countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (data.isUrgent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickActionChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = Modifier.heightIn(min = 48.dp).clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
