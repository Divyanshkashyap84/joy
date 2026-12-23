package com.aistudio.aihotelos.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.InventoryProtectionConfig
import com.aistudio.aihotelos.data.MarketIntelReport
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.OpsCommandPreview
import com.aistudio.aihotelos.data.PromotionRule
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoleAuthStoreState
import com.aistudio.aihotelos.data.WhatsAppConfig
import com.aistudio.aihotelos.data.WhatsAppHubState
import androidx.compose.material.icons.rounded.Sync

enum class SuiteSubPage { HUB, WHATSAPP, CHANNELS, DINING, MARKET, PROPERTY, AUDIT, ROLE_THEME }

@Composable
fun SuiteMoreScreen(
    initialPage: SuiteSubPage = SuiteSubPage.HUB,
    navNonce: Int = 0,
    rooms: List<RoomEntity>,
    reservations: List<ReservationEntity>,
    invoices: List<InvoiceEntity>,
    housekeepingTasks: List<com.aistudio.aihotelos.data.HousekeepingTaskEntity>,
    maintenanceTickets: List<MaintenanceTicketEntity>,
    aiInsights: List<AiInsightEntity>,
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
    whatsAppState: WhatsAppHubState,
    whatsAppBusy: Boolean,
    onWhatsAppSendBot: (String, String, String) -> Unit,
    onWhatsAppLogLaunch: (String, String, String, String) -> Unit,
    onWhatsAppClearHistory: () -> Unit,
    onWhatsAppSaveConfig: (WhatsAppConfig) -> Unit,
    onWhatsAppAddContact: (String, String, StaffRole) -> Unit,
    onWhatsAppRemoveContact: (String) -> Unit,
    onWhatsAppToggleBriefing: (String) -> Unit,
    marketReport: MarketIntelReport?,
    marketScanState: AiTaskState,
    marketAnalystState: AiTaskState,
    marketAnalystQuestion: String,
    marketAnalystReply: String,
    pricingEventId: String?,
    onRunMarketScan: (Int, String, Boolean) -> Unit,
    onDismissScanError: () -> Unit,
    onClearMarketReport: () -> Unit,
    onGenerateAiRuleForEvent: (CityEventEntity) -> Unit,
    onAskMarketAnalyst: (String) -> Unit,
    onDismissAnalystError: () -> Unit,
    channelState: ChannelManagerState,
    mappingAuditBusy: Boolean,
    channelDiagState: AiTaskState,
    channelDiagTitle: String,
    channelDiagBody: String,
    opsCommandState: AiTaskState,
    opsPreview: OpsCommandPreview?,
    opsExecutionOutput: String,
    onSyncAllChannels: () -> Unit,
    onSyncSingleChannel: (String) -> Unit,
    onRunSelfHealing: () -> Unit,
    onToggleChannelPause: (String) -> Unit,
    onRefreshChannelAuth: (String) -> Unit,
    onUpdateChannelCommercials: (String, Double, Double, Double) -> Unit,
    onUpdateProtection: (InventoryProtectionConfig) -> Unit,
    onBulkUpdateRates: (String, Set<Int>, Double?, Double?, Int?, Boolean?, Boolean?, Boolean?, String?, String) -> Unit,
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
    onPlaceDiningOrder: (String, String, String, Double) -> Unit,
    onAdvanceDiningOrder: (DiningOrderEntity) -> Unit,
    onToggleMenuAvailability: (MenuItemEntity) -> Unit,
    onSaveMenuItem: (MenuItemEntity) -> Unit,
    onRecommendationAction: (RevenueRecommendationEntity, String) -> Unit,
    onAddCustomRecommendation: (RevenueRecommendationEntity) -> Unit,
    onApplySimulatedRate: (Float) -> Unit,
    onAddCityEvent: (CityEventEntity) -> Unit,
    onUpdateEventStatus: (CityEventEntity, String) -> Unit,
    onSavePropertyConfig: (PropertyConfigEntity) -> Unit,
    onSaveAttraction: (NearbyAttractionEntity) -> Unit,
    onDeleteAttraction: (NearbyAttractionEntity) -> Unit,
    onSelectRole: (StaffRole) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onResetDemoData: () -> Unit,
    onOpenGuide: () -> Unit = {},
    roleAuthState: RoleAuthStoreState = RoleAuthStoreState(),
    onOpenLogin: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    onAdminResetPassword: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    // Fix: key on navNonce so repeated deep-links (e.g., Home -> Radar -> Back -> Home -> Radar) always open cleanly
    var page by remember(initialPage, navNonce) { mutableStateOf(initialPage) }

    if (page != SuiteSubPage.HUB) {
        BackHandler { page = SuiteSubPage.HUB }
    }

    when (page) {
        SuiteSubPage.HUB -> SuiteHub(
            activeRole = activeRole,
            themeMode = themeMode,
            isDemoMode = isDemoMode,
            channelAlerts = channelState.connectors.count { it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED },
            pendingRecs = recommendations.count { it.status == "pending" },
            activeOrders = diningOrders.count { it.status != "Served" },
            auditCount = auditLogs.size,
            waAuthCount = whatsAppState.config.authorizedContacts.count { it.active && it.phoneE164Digits.isNotBlank() },
            onOpen = { page = it },
            onOpenGuide = onOpenGuide,
            modifier = modifier
        )

        SuiteSubPage.WHATSAPP -> WhatsAppHubScreen(
            state = whatsAppState,
            isBusy = whatsAppBusy,
            activeRole = activeRole,
            propertyConfig = propertyConfig,
            rooms = rooms,
            reservations = reservations,
            invoices = invoices,
            housekeepingTasks = housekeepingTasks,
            maintenanceTickets = maintenanceTickets,
            diningOrders = diningOrders,
            channelState = channelState,
            aiInsights = aiInsights,
            onSendBotMessage = onWhatsAppSendBot,
            onLogOutboundLaunch = onWhatsAppLogLaunch,
            onClearHistory = onWhatsAppClearHistory,
            onSaveConfig = onWhatsAppSaveConfig,
            onAddContact = onWhatsAppAddContact,
            onRemoveContact = onWhatsAppRemoveContact,
            onToggleContactBriefing = onWhatsAppToggleBriefing,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.CHANNELS -> ChannelManagerScreen(
            rooms = rooms,
            propertyConfig = propertyConfig,
            attractions = attractions,
            state = channelState,
            mappingAuditBusy = mappingAuditBusy,
            channelDiagState = channelDiagState,
            channelDiagTitle = channelDiagTitle,
            channelDiagBody = channelDiagBody,
            opsCommandState = opsCommandState,
            opsPreview = opsPreview,
            opsExecutionOutput = opsExecutionOutput,
            onSyncAll = onSyncAllChannels,
            onSyncSingle = onSyncSingleChannel,
            onRunSelfHealing = onRunSelfHealing,
            onTogglePause = onToggleChannelPause,
            onRefreshAuth = onRefreshChannelAuth,
            onUpdateCommercials = onUpdateChannelCommercials,
            onUpdateProtection = onUpdateProtection,
            onBulkUpdateRates = onBulkUpdateRates,
            onUndoLastRate = onUndoLastRate,
            onApproveMapping = onApproveMapping,
            onRunAiMappingAudit = onRunAiMappingAudit,
            onRetrySyncEvent = onRetrySyncEvent,
            onAddPromotion = onAddPromotion,
            onTogglePromotion = onTogglePromotion,
            onResolveParity = onResolveParity,
            onReconcileSettlement = onReconcileSettlement,
            onDiagnoseChannel = onDiagnoseChannel,
            onDismissChannelDiag = onDismissChannelDiag,
            onInterpretOpsCommand = onInterpretOpsCommand,
            onConfirmOpsPreview = onConfirmOpsPreview,
            onDismissOpsPreview = onDismissOpsPreview,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.DINING -> DiningKdsView(
            rooms = rooms,
            menuItems = menuItems,
            orders = diningOrders,
            onPlaceOrder = onPlaceDiningOrder,
            onAdvanceOrder = onAdvanceDiningOrder,
            onToggleMenuAvailability = onToggleMenuAvailability,
            onSaveMenuItem = onSaveMenuItem,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.MARKET -> MarketIntelScreen(
            rooms = rooms,
            events = cityEvents,
            recommendations = recommendations,
            propertyConfig = propertyConfig,
            marketReport = marketReport,
            marketScanState = marketScanState,
            marketAnalystState = marketAnalystState,
            marketAnalystQuestion = marketAnalystQuestion,
            marketAnalystReply = marketAnalystReply,
            pricingEventId = pricingEventId,
            onRunMarketScan = onRunMarketScan,
            onDismissScanError = onDismissScanError,
            onClearMarketReport = onClearMarketReport,
            onGenerateAiRuleForEvent = onGenerateAiRuleForEvent,
            onAskMarketAnalyst = onAskMarketAnalyst,
            onDismissAnalystError = onDismissAnalystError,
            onRecommendationAction = onRecommendationAction,
            onAddCustomRecommendation = onAddCustomRecommendation,
            onApplySimulatedRate = onApplySimulatedRate,
            onAddCityEvent = onAddCityEvent,
            onUpdateEventStatus = onUpdateEventStatus,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )

        SuiteSubPage.PROPERTY -> PropertyConfigView(
            config = propertyConfig,
            attractions = attractions,
            onSave = onSavePropertyConfig,
            onSaveAttraction = onSaveAttraction,
            onDeleteAttraction = onDeleteAttraction,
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
            roleAuthState = roleAuthState,
            isDemoMode = isDemoMode,
            themeMode = themeMode,
            onSelectRole = onSelectRole,
            onOpenLogin = onOpenLogin,
            onSignOut = onSignOut,
            onAdminResetPassword = onAdminResetPassword,
            onToggleDemoMode = onToggleDemoMode,
            onSelectTheme = onSelectTheme,
            onResetDemoData = onResetDemoData,
            onBack = { page = SuiteSubPage.HUB },
            modifier = modifier
        )
    }
}

private enum class SuiteCategory(val label: String) {
    ALL("All"),
    GUESTS("01 · Guests"),
    REVENUE("02 · Growth"),
    SETUP("03 · Setup")
}

@Composable
private fun SuiteHub(
    activeRole: StaffRole,
    themeMode: ThemeMode,
    isDemoMode: Boolean,
    channelAlerts: Int,
    pendingRecs: Int,
    activeOrders: Int,
    auditCount: Int,
    waAuthCount: Int,
    onOpen: (SuiteSubPage) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableStateOf(SuiteCategory.ALL) }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "suite_header") {
            Text("ENTERPRISE SUITE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Text("Organized by Workflow", style = MaterialTheme.typography.headlineLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Pick a step below — Guest service, Revenue growth, or Setup & help.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "suite_hero") {
            Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(118.dp)) {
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

        item(key = "suite_filter_chips") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                SuiteCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("suite_filter_${cat.name.lowercase()}")
                    )
                }
            }
        }

        if (category == SuiteCategory.ALL || category == SuiteCategory.GUESTS) {
            item(key = "hdr_guests") {
                SuiteGroupHeader("01 · Guest & Front Desk", "Handle guest messages & dining orders")
            }
            item(key = "card_wa") {
                HubRowCard(
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    title = "WhatsApp Business Hub",
                    subtitle = "Owner insights, booking bot, guest concierge & wa.me confirmations",
                    badge = if (waAuthCount > 0) "$waAuthCount #" else "wa.me Live",
                    onClick = { onOpen(SuiteSubPage.WHATSAPP) },
                    testTag = "hub_whatsapp_card"
                )
            }
            item(key = "card_dining") {
                HubRowCard(
                    icon = Icons.Rounded.Restaurant,
                    title = "In-Room Dining & KDS",
                    subtitle = "Order cart, menu editor & kitchen ticket queue",
                    badge = if (activeOrders > 0) "$activeOrders active" else null,
                    onClick = { onOpen(SuiteSubPage.DINING) },
                    testTag = "hub_dining_card"
                )
            }
        }

        if (category == SuiteCategory.ALL || category == SuiteCategory.REVENUE) {
            item(key = "hdr_revenue") {
                SuiteGroupHeader("02 · Distribution & Growth", "Sync OTAs, monitor demand & optimize rates")
            }
            item(key = "card_channels") {
                HubRowCard(
                    icon = Icons.Rounded.Sync,
                    title = "OTA Channel Manager",
                    subtitle = "18 channels, rate calendar, overbooking guard & self-healing sync",
                    badge = if (channelAlerts > 0) "$channelAlerts alerts" else "Synced",
                    onClick = { onOpen(SuiteSubPage.CHANNELS) },
                    testTag = "hub_channels_card"
                )
            }
            item(key = "card_market") {
                HubRowCard(
                    icon = Icons.Rounded.Radar,
                    title = "Market Intel & Revenue",
                    subtitle = "City demand events, live BAR simulator & pricing rules",
                    badge = if (pendingRecs > 0) "$pendingRecs pending" else null,
                    onClick = { onOpen(SuiteSubPage.MARKET) },
                    testTag = "hub_market_card"
                )
            }
        }

        if (category == SuiteCategory.ALL || category == SuiteCategory.SETUP) {
            item(key = "hdr_setup") {
                SuiteGroupHeader("03 · Setup, Help & Security", "Learn the app, configure property & roles")
            }
            item(key = "card_guide") {
                HubRowCard(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    title = "How to Use AI Hotel OS",
                    subtitle = "Interactive 5-step walkthrough so staff never feel lost",
                    badge = "Guide",
                    onClick = onOpenGuide,
                    testTag = "hub_guide_card"
                )
            }
            item(key = "card_property") {
                HubRowCard(
                    icon = Icons.Rounded.Wifi,
                    title = "Room QR, Wi-Fi & Property",
                    subtitle = "Branding, address, guest Wi-Fi, GSTIN & nearby gems",
                    onClick = { onOpen(SuiteSubPage.PROPERTY) },
                    testTag = "hub_property_card"
                )
            }
            item(key = "card_audit") {
                HubRowCard(
                    icon = Icons.Rounded.History,
                    title = "Audit Logs & Activity",
                    subtitle = "Searchable, exportable trail of all hotel operations",
                    badge = if (auditCount > 0) "$auditCount" else null,
                    onClick = { onOpen(SuiteSubPage.AUDIT) },
                    testTag = "hub_audit_card"
                )
            }
            item(key = "card_role") {
                HubRowCard(
                    icon = Icons.Rounded.Shield,
                    title = "Staff Role & Appearance",
                    subtitle = "${activeRole.displayLabel} · ${themeMode.label} theme" + if (isDemoMode) " · Demo Read-Only" else "",
                    onClick = { onOpen(SuiteSubPage.ROLE_THEME) },
                    testTag = "hub_role_theme_card"
                )
            }
        }

        item(key = "suite_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SuiteGroupHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.testTag(testTag)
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
