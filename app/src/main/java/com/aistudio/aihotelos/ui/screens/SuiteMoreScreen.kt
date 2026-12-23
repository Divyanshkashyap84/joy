package com.aistudio.aihotelos.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.shortDate
import kotlin.math.roundToInt

enum class SuiteSubPage { HUB, DINING, MARKET, PROPERTY, AUDIT, ROLE_THEME }

@Composable
fun SuiteMoreScreen(
    initialPage: SuiteSubPage = SuiteSubPage.HUB,
    rooms: List<RoomEntity>,
    menuItems: List<MenuItemEntity>,
    diningOrders: List<DiningOrderEntity>,
    cityEvents: List<CityEventEntity>,
    recommendations: List<RevenueRecommendationEntity>,
    propertyConfig: PropertyConfigEntity?,
    attractions: List<NearbyAttractionEntity>,
    auditLogs: List<AuditLogEntity>,
    activeRole: StaffRole,
    isDemoMode: Boolean,
    themeMode: ThemeMode,
    onPlaceDiningOrder: (String, String, String, Double) -> Unit,
    onAdvanceDiningOrder: (DiningOrderEntity) -> Unit,
    onRecommendationAction: (RevenueRecommendationEntity, String) -> Unit,
    onDismissEvent: (CityEventEntity) -> Unit,
    onSavePropertyConfig: (PropertyConfigEntity) -> Unit,
    onSelectRole: (StaffRole) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var page by remember(initialPage) { mutableStateOf(initialPage) }

    if (page != SuiteSubPage.HUB) {
        BackHandler { page = SuiteSubPage.HUB }
    }

    when (page) {
        SuiteSubPage.HUB -> SuiteHub(
            activeRole = activeRole,
            themeMode = themeMode,
            isDemoMode = isDemoMode,
            pendingRecs = recommendations.count { it.status == "pending" },
            activeOrders = diningOrders.count { it.status != "Served" },
            onOpen = { page = it },
            modifier = modifier
        )

        SuiteSubPage.DINING -> DiningKdsView(
            rooms = rooms,
            menuItems = menuItems,
            orders = diningOrders,
            onPlaceOrder = onPlaceDiningOrder,
            onAdvanceOrder = onAdvanceDiningOrder,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.MARKET -> MarketRevenueView(
            events = cityEvents,
            recommendations = recommendations,
            onRecommendationAction = onRecommendationAction,
            onDismissEvent = onDismissEvent,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.PROPERTY -> PropertyConfigView(
            config = propertyConfig,
            attractions = attractions,
            onSave = onSavePropertyConfig,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.AUDIT -> AuditLogsView(
            logs = auditLogs,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.ROLE_THEME -> RoleAndThemeView(
            activeRole = activeRole,
            isDemoMode = isDemoMode,
            themeMode = themeMode,
            onSelectRole = onSelectRole,
            onToggleDemoMode = onToggleDemoMode,
            onSelectTheme = onSelectTheme,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )
    }
}

@Composable
private fun SubPageHeader(kicker: String, title: String, onBack: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(kicker.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text(title, style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

@Composable
private fun SuiteHub(
    activeRole: StaffRole,
    themeMode: ThemeMode,
    isDemoMode: Boolean,
    pendingRecs: Int,
    activeOrders: Int,
    onOpen: (SuiteSubPage) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("ENTERPRISE SUITE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Text("Studio & Controls", style = MaterialTheme.typography.headlineLarge)
            Spacer(modifier = Modifier.height(8.dp))
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(128.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hotel_pavilion),
                        contentDescription = "Hotel pavilion architecture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color(0xFF0E2522).copy(alpha = 0.88f), Color(0xFF0E2522).copy(alpha = 0.25f)))
                        )
                    )
                    Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
                        Text("ACTIVE WORKSPACE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Text(activeRole.displayLabel, style = MaterialTheme.typography.headlineMedium, color = Color(0xFFFCFBF4))
                        Text(activeRole.permissionsSummary, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE0E7DE))
                    }
                }
            }
        }

        item {
            HubRowCard(
                icon = Icons.Rounded.Restaurant,
                title = "In-Room Dining & KDS",
                subtitle = "Curated menu catalog and live kitchen ticket queue",
                badge = if (activeOrders > 0) "$activeOrders active" else null,
                onClick = { onOpen(SuiteSubPage.DINING) },
                testTag = "hub_dining_card"
            )
        }
        item {
            HubRowCard(
                icon = Icons.Rounded.Radar,
                title = "Market Intel & Revenue",
                subtitle = "City demand events, BAR recommendations & rate simulator",
                badge = if (pendingRecs > 0) "$pendingRecs pending" else null,
                onClick = { onOpen(SuiteSubPage.MARKET) },
                testTag = "hub_market_card"
            )
        }
        item {
            HubRowCard(
                icon = Icons.Rounded.Wifi,
                title = "Room QR, Wi-Fi & Property",
                subtitle = "Branding, guest Wi-Fi credentials, GST & nearby gems",
                onClick = { onOpen(SuiteSubPage.PROPERTY) },
                testTag = "hub_property_card"
            )
        }
        item {
            HubRowCard(
                icon = Icons.Rounded.History,
                title = "Audit Logs & Activity",
                subtitle = "Immutable trail of bookings, rooms, dining & AI events",
                onClick = { onOpen(SuiteSubPage.AUDIT) },
                testTag = "hub_audit_card"
            )
        }
        item {
            HubRowCard(
                icon = Icons.Rounded.Shield,
                title = "Staff Role & Appearance",
                subtitle = "${activeRole.displayLabel} · ${themeMode.label} theme" + if (isDemoMode) " · Demo Read-Only" else "",
                onClick = { onOpen(SuiteSubPage.ROLE_THEME) },
                testTag = "hub_role_theme_card"
            )
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun HubRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        if (badge != null) StatusPill(badge, PillTone.GOLD)
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DiningKdsView(
    rooms: List<RoomEntity>,
    menuItems: List<MenuItemEntity>,
    orders: List<DiningOrderEntity>,
    onPlaceOrder: (String, String, String, Double) -> Unit,
    onAdvanceOrder: (DiningOrderEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableStateOf("All") }
    val occupiedRooms = rooms.filter { it.status == "occupied" }.ifEmpty { rooms.take(4) }
    var targetRoom by remember { mutableStateOf(occupiedRooms.firstOrNull()) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("F&B Operations", "In-Room Dining & KDS", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(152.dp)) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dining_preview),
                            contentDescription = "Curated in-room dining tray",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF0E2522).copy(alpha = 0.84f)))
                            )
                        )
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Text("KITCHEN DISPLAY QUEUE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            Text("${orders.count { it.status != "Served" }} Active KOT Tickets", style = MaterialTheme.typography.titleLarge, color = Color(0xFFFCFBF4))
                        }
                    }
                }
            }

            item { Text("Live Kitchen Orders", style = MaterialTheme.typography.titleMedium) }
            items(orders, key = { it.id }) { order ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Room ${order.roomNumber} · ${order.guestName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            StatusPill(order.status, roomStatusTone(order.status))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(formatInr(order.totalAmount), style = MaterialTheme.typography.titleSmall)
                            if (order.status != "Served") {
                                OutlinedButton(onClick = { onAdvanceOrder(order) }) {
                                    Text(
                                        when (order.status) {
                                            "New" -> "Start Prep"
                                            "Preparing" -> "Mark Ready"
                                            else -> "Mark Served"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Quick Room Charge Order", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    occupiedRooms.take(5).forEach { r ->
                        FilterChip(
                            selected = targetRoom?.id == r.id,
                            onClick = { targetRoom = r },
                            label = { Text("Rm ${r.number}") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("All", "Signature", "Mains", "Breakfast", "Beverages").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
            }

            val shownMenu = if (category == "All") menuItems else menuItems.filter { it.category == category }
            items(shownMenu, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                StatusPill(item.dietaryTag, if (item.dietaryTag == "Vegan" || item.dietaryTag == "Jain") PillTone.EMERALD else PillTone.NEUTRAL)
                            }
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("${formatInr(item.price)} · ${item.prepMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val r = targetRoom ?: rooms.firstOrNull()
                                if (r != null) {
                                    onPlaceOrder(r.number, r.activeGuestName ?: "Walk-in Guest", "1× ${item.name}", item.price)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Order")
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun MarketRevenueView(
    events: List<CityEventEntity>,
    recommendations: List<RevenueRecommendationEntity>,
    onRecommendationAction: (RevenueRecommendationEntity, String) -> Unit,
    onDismissEvent: (CityEventEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rateAdjPct by remember { mutableFloatStateOf(15f) }
    var attendanceSwingPct by remember { mutableFloatStateOf(10f) }
    var enforceMinStay by remember { mutableStateOf(true) }

    val baseRate = 6800.0
    val roomsCount = 16.0
    val simulatedOcc = (0.72 + (attendanceSwingPct / 300.0) - (rateAdjPct / 280.0) + if (enforceMinStay) 0.04 else 0.0).coerceIn(0.35, 0.99)
    val simulatedRate = baseRate * (1.0 + rateAdjPct / 100.0)
    val simulatedRevPar = simulatedRate * simulatedOcc
    val projectedRevenue = simulatedRevPar * roomsCount * 3 // 3-day event window

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Demand Radar", "Market & Revenue", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // What-if simulator (mirrors runEventRevenueSimulationFn in demand.functions.ts)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Event-to-Revenue Simulator", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Rate Adjustment: ${if (rateAdjPct >= 0) "+" else ""}${rateAdjPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = rateAdjPct, onValueChange = { rateAdjPct = it }, valueRange = -20f..50f)
                        Text("Attendance Swing: ${if (attendanceSwingPct >= 0) "+" else ""}${attendanceSwingPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = attendanceSwingPct, onValueChange = { attendanceSwingPct = it }, valueRange = -30f..60f)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Enforce 2-Night Min Stay", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = enforceMinStay, onCheckedChange = { enforceMinStay = it })
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Proj. Occ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(simulatedOcc * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium)
                            }
                            Column {
                                Text("RevPAR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatInr(simulatedRevPar), style = MaterialTheme.typography.titleMedium)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("3-Day Total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatInr(projectedRevenue), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item { Text("AI Pricing Recommendations", style = MaterialTheme.typography.titleMedium) }
            items(recommendations, key = { it.id }) { rec ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            StatusPill("${rec.confidencePct}% conf", if (rec.status == "approved") PillTone.EMERALD else PillTone.GOLD)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${rec.roomType} · ${rec.dateWindow} · ${formatInr(rec.currentRate)} → ${formatInr(rec.suggestedRate)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(rec.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (rec.status == "pending") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onRecommendationAction(rec, "approved") }, modifier = Modifier.weight(1f)) {
                                    Text("Approve Rate")
                                }
                                OutlinedButton(onClick = { onRecommendationAction(rec, "dismissed") }) {
                                    Text("Dismiss")
                                }
                            }
                        } else {
                            StatusPill(rec.status.replaceFirstChar { it.uppercase() }, roomStatusTone(rec.status))
                        }
                    }
                }
            }

            item { Text("Tracked City Events", style = MaterialTheme.typography.titleMedium) }
            items(events.filter { it.status == "active" }, key = { it.id }) { ev ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${ev.venue} · ${ev.distanceKm} km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("${ev.demandLevel} · ${ev.impactScore}", roomStatusTone(ev.demandLevel))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${shortDate(ev.startDate)} · Uplift ${formatInr(ev.upliftPotentialInr)}", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { onDismissEvent(ev) }) { Text("Dismiss") }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun PropertyConfigView(
    config: PropertyConfigEntity?,
    attractions: List<NearbyAttractionEntity>,
    onSave: (PropertyConfigEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(config) { mutableStateOf(config?.propertyName ?: "Horizon Grand Heritage Hotel") }
    var city by remember(config) { mutableStateOf(config?.city ?: "Ahmedabad") }
    var wifiSsid by remember(config) { mutableStateOf(config?.wifiSsid ?: "HorizonGrand-Guest-5G") }
    var wifiPassword by remember(config) { mutableStateOf(config?.wifiPassword ?: "HGH-Stay-2026!") }
    var checkInTime by remember(config) { mutableStateOf(config?.checkInTime ?: "14:00") }
    var checkOutTime by remember(config) { mutableStateOf(config?.checkOutTime ?: "11:00") }
    var gstNumber by remember(config) { mutableStateOf(config?.gstNumber ?: "") }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Concierge Config", "Property & Wi-Fi", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Identity & Guest Wi-Fi", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Property Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = wifiSsid, onValueChange = { wifiSsid = it }, label = { Text("Guest Wi-Fi SSID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = wifiPassword, onValueChange = { wifiPassword = it }, label = { Text("Wi-Fi Password") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = checkInTime, onValueChange = { checkInTime = it }, label = { Text("Check-In") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = checkOutTime, onValueChange = { checkOutTime = it }, label = { Text("Check-Out") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = gstNumber, onValueChange = { gstNumber = it }, label = { Text("GSTIN Number") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val updated = (config ?: PropertyConfigEntity(
                                    propertyName = name, city = city, state = "Gujarat", address = "", phone = "",
                                    checkInTime = checkInTime, checkOutTime = checkOutTime, wifiSsid = wifiSsid,
                                    wifiSecurity = "WPA3", wifiPassword = wifiPassword, wifiBandwidthMbps = 500,
                                    welcomeTitle = "Welcome to your room", gstNumber = gstNumber
                                )).copy(
                                    propertyName = name.trim(),
                                    city = city.trim(),
                                    wifiSsid = wifiSsid.trim(),
                                    wifiPassword = wifiPassword.trim(),
                                    checkInTime = checkInTime.trim(),
                                    checkOutTime = checkOutTime.trim(),
                                    gstNumber = gstNumber.trim()
                                )
                                onSave(updated)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Configuration") }
                    }
                }
            }

            item { Text("Curated Nearby Places", style = MaterialTheme.typography.titleMedium) }
            items(attractions, key = { it.id }) { place ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("${place.name} · ${place.distanceKm} km (${place.driveMinutes} min)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${place.category} · ${place.openingHours}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(place.conciergeTip, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun AuditLogsView(
    logs: List<AuditLogEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Security & Compliance", "Audit Trail", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(logs, key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill(log.entityType, PillTone.NEUTRAL)
                            Text(log.actorRole, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(log.action, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RoleAndThemeView(
    activeRole: StaffRole,
    isDemoMode: Boolean,
    themeMode: ThemeMode,
    onSelectRole: (StaffRole) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Access & Style", "Role & Appearance", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { m ->
                                FilterChip(
                                    selected = themeMode == m,
                                    onClick = { onSelectTheme(m) },
                                    label = { Text(m.label) }
                                )
                            }
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("View-Only Demo Mode", style = MaterialTheme.typography.titleSmall)
                                Text("Block saves & edits while showcasing the workspace", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = isDemoMode, onCheckedChange = onToggleDemoMode)
                        }
                    }
                }
            }

            item { Text("Active Staff Role", style = MaterialTheme.typography.titleMedium) }
            items(StaffRole.entries) { role ->
                val selected = activeRole == role
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRole(role) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(role.displayLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(role.permissionsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) StatusPill("Active", PillTone.EMERALD)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
