package com.aistudio.aihotelos.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DeepSidebarForest
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.shortDate
import com.aistudio.aihotelos.util.todayIso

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
    onGenerateInsights: () -> Unit,
    onDismissInsightsError: () -> Unit,
    onNavigateAiManager: () -> Unit,
    onNavigateBookings: () -> Unit,
    onNavigateRooms: () -> Unit,
    onNavigateMarket: () -> Unit,
    onNavigateRoleSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { todayIso() }
    val occupied = rooms.count { it.status == "occupied" }
    val available = rooms.count { it.status == "available" }
    val totalRooms = rooms.size.coerceAtLeast(1)
    val occupancyPct = (occupied * 100) / totalRooms
    val paidRevenue = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
    val openFolio = invoices.filter { it.status == "open" }.sumOf { it.totalAmount }
    val diningSales = diningOrders.sumOf { it.totalAmount }
    val pendingHk = housekeepingTasks.count { it.status == "Pending" || it.status == "In Progress" }
    val openMaint = maintenanceTickets.count { it.status != "Resolved" }
    val todayArrivals = reservations.filter { it.checkIn == today && it.status != "cancelled" }
    val todayDepartures = reservations.filter { it.checkOut == today && it.status != "cancelled" }
    val activeEvents = cityEvents.filter { it.status == "active" }.take(3)
    val totalUplift = activeEvents.sumOf { it.upliftPotentialInr }

    // Realistic 14-point revenue curve grounded on current collected revenue
    val revBase = (paidRevenue / 5.0).coerceAtLeast(12000.0).toFloat()
    val chartPoints = remember(revBase) {
        listOf(0.72f, 0.81f, 0.78f, 0.94f, 1.05f, 0.98f, 1.12f, 1.08f, 1.24f, 1.19f, 1.32f, 1.28f, 1.41f, 1.48f)
            .map { it * revBase }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Editorial Property Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = DeepSidebarForest,
                modifier = Modifier.fillMaxWidth().height(198.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hotel_arrival),
                        contentDescription = "Horizon Grand Heritage Hotel arrival",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A1E1C).copy(alpha = 0.65f),
                                        Color(0xFF091C1A).copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandWordmark(onDark = true)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF1A3A35).copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable { onNavigateRoleSettings() }
                                    .testTag("role_badge_chip")
                            ) {
                                Text(
                                    text = activeRole.displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampagneGold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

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
                                    modifier = Modifier.testTag("hero_ask_ai_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ask AI Manager", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(
                                    text = "$available rooms open",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE6ECE4)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Primary KPIs Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile(
                        label = "Occupancy",
                        value = "$occupancyPct%",
                        subtitle = "$occupied of ${rooms.size} rooms",
                        icon = Icons.Rounded.Hotel,
                        accentDotColor = if (occupancyPct >= 60) Color(0xFF2B7A62) else Color(0xFFC79B4B),
                        modifier = Modifier.weight(1f).clickable { onNavigateRooms() }
                    )
                    MetricTile(
                        label = "Collected Revenue",
                        value = formatInr(paidRevenue),
                        subtitle = "Open folio ${formatInr(openFolio)}",
                        icon = Icons.Rounded.CurrencyRupee,
                        accentDotColor = Color(0xFFC79B4B),
                        modifier = Modifier.weight(1f).clickable { onNavigateBookings() }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile(
                        label = "Housekeeping",
                        value = "$pendingHk",
                        subtitle = "${rooms.count { it.status == "cleaning" }} turning over",
                        icon = Icons.Rounded.CleaningServices,
                        modifier = Modifier.weight(1f).clickable { onNavigateRooms() }
                    )
                    MetricTile(
                        label = "Maintenance",
                        value = "$openMaint",
                        subtitle = "Dining ${formatInr(diningSales)}",
                        icon = if (openMaint > 0) Icons.Rounded.Build else Icons.Rounded.Restaurant,
                        accentDotColor = if (openMaint > 1) Color(0xFFB54534) else null,
                        modifier = Modifier.weight(1f).clickable { onNavigateRooms() }
                    )
                }
            }
        }

        // 3. Revenue Trend Card
        item {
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
                            Text(
                                text = "REVENUE PULSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = formatInr(paidRevenue + openFolio),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            text = "+14.2% pace",
                            tone = PillTone.EMERALD,
                            icon = Icons.Rounded.TrendingUp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    RevenueTrendChart(values = chartPoints)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("14d ago", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Today · Paid + Open Folios", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 4. Gemini AI Executive Insights
        item {
            EditorialSectionHeader(
                kicker = "Live Gemini Intelligence",
                title = "AI Executive Insights",
                trailing = {
                    OutlinedButton(
                        onClick = onGenerateInsights,
                        enabled = insightsState !is AiTaskState.Loading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("generate_insights_button")
                    ) {
                        if (insightsState is AiTaskState.Loading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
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
            item {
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
                            Text(
                                text = insightsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(onClick = onDismissInsightsError) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        items(aiInsights, key = { it.id }) { insight ->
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(text = insight.category.replaceFirstChar { it.uppercase() }, tone = tone)
                        Text(
                            text = shortDate(insight.forDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(insight.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(insight.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 5. City Events & Demand Radar Widget (mirrors src/components/market/city-events-widget.tsx)
        item {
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
                                    text = "Up to ${formatInr(totalUplift)} extra revenue",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = onNavigateMarket,
                            modifier = Modifier.testTag("open_market_intel_button")
                        ) {
                            Text("Radar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    activeEvents.forEachIndexed { idx, ev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateMarket() }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${shortDate(ev.startDate)} · in ${ev.daysOut}d",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = "${ev.demandLevel} · ${ev.impactScore}",
                                        tone = roomStatusTone(ev.demandLevel)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    MiniStat("Occ", "${ev.avgOccupancyPct}%")
                                    MiniStat("Gap", "${ev.marketGapPct}%")
                                    MiniStat("Uplift", formatInr(ev.upliftPotentialInr))
                                }
                            }
                        }
                        if (idx < activeEvents.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        // 6. Today's Movements (Arrivals & Departures)
        item {
            EditorialSectionHeader(
                kicker = "Front Desk",
                title = "Today's Movements",
                trailing = {
                    TextButton(onClick = onNavigateBookings) {
                        Text("Open Desk")
                    }
                }
            )
        }

        item {
            val combined = (todayArrivals + todayDepartures).distinctBy { it.id }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (combined.isEmpty()) {
                        Text(
                            "No scheduled check-ins or check-outs for today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        combined.forEach { res ->
                            val isArrival = res.checkIn == today
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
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
                                StatusPill(
                                    text = res.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                    tone = roomStatusTone(res.status)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Recent Audit Activity
        item {
            EditorialSectionHeader(kicker = "Audit Trail", title = "Recent Activity")
        }

        item {
            AnimatedVisibility(visible = auditLogs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        auditLogs.take(4).forEach { log ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${log.entityType} · ${log.actorRole}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
