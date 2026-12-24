package com.aistudio.aihotelos

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.data.configureAppCheck
import com.aistudio.aihotelos.ui.HotelViewModel
import com.aistudio.aihotelos.ui.screens.AiManagerScreen
import com.aistudio.aihotelos.ui.screens.AppGuideDialog
import com.aistudio.aihotelos.ui.screens.DashboardScreen
import com.aistudio.aihotelos.ui.screens.DeskScreen
import com.aistudio.aihotelos.ui.screens.GuideDestination
import com.aistudio.aihotelos.ui.screens.RoomsOpsScreen
import com.aistudio.aihotelos.ui.screens.SmartScanCheckInDialog
import com.aistudio.aihotelos.ui.screens.StaffLoginDialog
import com.aistudio.aihotelos.ui.screens.SuiteMoreScreen
import com.aistudio.aihotelos.ui.screens.SuiteSubPage
import com.aistudio.aihotelos.ui.theme.AiHotelOsTheme
import com.aistudio.aihotelos.ui.theme.StatusAmberBg
import com.aistudio.aihotelos.ui.theme.StatusAmberText

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    AI(R.string.nav_ai_manager, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    DESK(R.string.nav_bookings, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_desk"),
    ROOMS(R.string.nav_rooms, Icons.Rounded.MeetingRoom, Icons.Outlined.MeetingRoom, "nav_rooms"),
    SUITE(R.string.nav_more, Icons.Rounded.Widgets, Icons.Outlined.Widgets, "nav_suite")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        requestHighestSupportedRefreshRate()
        setContent {
            val vm: HotelViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val isDark = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            AiHotelOsTheme(darkTheme = isDark) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HotelOsRoot(vm)
                }
            }
        }
    }

    /**
     * Requests the device's highest native refresh rate mode (e.g. 90Hz/120Hz) matching the
     * current resolution so scrolling, animations, and tab transitions stay silky smooth.
     */
    private fun requestHighestSupportedRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                val params = window.attributes
                params.preferredDisplayModeId = bestMode.modeId
                window.attributes = params
            }
        }
    }
}

@Composable
private fun HotelOsRoot(vm: HotelViewModel) {
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var suiteInitialPage by remember { mutableStateOf(SuiteSubPage.HUB) }
    var suiteNavNonce by remember { mutableStateOf(0) }
    var roomsInitialTab by remember { mutableStateOf(0) }
    var showSmartScanDialog by remember { mutableStateOf(false) }
    var showAppGuideDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var loginInitialEmail by remember { mutableStateOf("") }

    val guideCompleted by vm.guideCompleted.collectAsStateWithLifecycle()
    val dashboardFullPulse by vm.dashboardFullPulse.collectAsStateWithLifecycle()
    val roleAuthState by vm.roleAuthState.collectAsStateWithLifecycle()
    val authBusy by vm.authBusy.collectAsStateWithLifecycle()
    val authError by vm.authError.collectAsStateWithLifecycle()
    val isSessionLocked = roleAuthState.credentialHashes.isNotEmpty() && roleAuthState.signedInEmail == null

    LaunchedEffect(guideCompleted, isSessionLocked) {
        if (!isSessionLocked && guideCompleted == false) {
            showAppGuideDialog = true
        }
    }

    val activeRole by vm.activeRole.collectAsStateWithLifecycle()
    val isDemoMode by vm.isDemoMode.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val rooms by vm.rooms.collectAsStateWithLifecycle()
    val guests by vm.guests.collectAsStateWithLifecycle()
    val reservations by vm.reservations.collectAsStateWithLifecycle()
    val invoices by vm.invoices.collectAsStateWithLifecycle()
    val loyaltyVouchers by vm.loyaltyVouchers.collectAsStateWithLifecycle()
    val smartRoomControls by vm.smartRoomControls.collectAsStateWithLifecycle()
    val hkTasks by vm.housekeepingTasks.collectAsStateWithLifecycle()
    val hkChecklistItems by vm.housekeepingChecklistItems.collectAsStateWithLifecycle()
    val maintTickets by vm.maintenanceTickets.collectAsStateWithLifecycle()
    val menuItems by vm.menuItems.collectAsStateWithLifecycle()
    val diningOrders by vm.diningOrders.collectAsStateWithLifecycle()
    val cityEvents by vm.cityEvents.collectAsStateWithLifecycle()
    val revenueRecs by vm.revenueRecommendations.collectAsStateWithLifecycle()
    val aiInsights by vm.aiInsights.collectAsStateWithLifecycle()
    val propertyConfig by vm.propertyConfig.collectAsStateWithLifecycle()
    val attractions by vm.nearbyAttractions.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val chatMode by vm.chatMode.collectAsStateWithLifecycle()
    val conciergeRoom by vm.conciergeRoomNumber.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val aiEngineMode by vm.aiEngineMode.collectAsStateWithLifecycle()
    val gemmaState by vm.gemmaState.collectAsStateWithLifecycle()
    val pendingLocalOpsProposal by vm.pendingLocalOpsProposal.collectAsStateWithLifecycle()
    val insightsState by vm.insightsState.collectAsStateWithLifecycle()
    val dailyBriefingState by vm.dailyBriefingState.collectAsStateWithLifecycle()
    val cachedDailyBriefing by vm.cachedDailyBriefing.collectAsStateWithLifecycle()

    LaunchedEffect(rooms.size, isSessionLocked, isDemoMode, cachedDailyBriefing?.forDate) {
        if (!isSessionLocked && !isDemoMode && rooms.isNotEmpty()) {
            vm.autoGenerateDailyBriefingIfNeeded()
        }
    }
    val marketReport by vm.marketIntelReport.collectAsStateWithLifecycle()
    val marketScanState by vm.marketScanState.collectAsStateWithLifecycle()
    val marketAnalystState by vm.marketAnalystState.collectAsStateWithLifecycle()
    val marketAnalystQuestion by vm.marketAnalystQuestion.collectAsStateWithLifecycle()
    val marketAnalystReply by vm.marketAnalystReply.collectAsStateWithLifecycle()
    val pricingEventId by vm.pricingEventId.collectAsStateWithLifecycle()
    val channelState by vm.channelState.collectAsStateWithLifecycle()
    val mappingAuditBusy by vm.mappingAuditBusy.collectAsStateWithLifecycle()
    val channelDiagState by vm.channelDiagState.collectAsStateWithLifecycle()
    val channelDiagTitle by vm.channelDiagTitle.collectAsStateWithLifecycle()
    val channelDiagBody by vm.channelDiagBody.collectAsStateWithLifecycle()
    val opsCommandState by vm.opsCommandState.collectAsStateWithLifecycle()
    val opsPreview by vm.opsPreview.collectAsStateWithLifecycle()
    val opsExecutionOutput by vm.opsExecutionOutput.collectAsStateWithLifecycle()
    val whatsAppState by vm.whatsAppState.collectAsStateWithLifecycle()
    val whatsAppBusy by vm.whatsAppBusy.collectAsStateWithLifecycle()

    fun openSuitePage(page: SuiteSubPage) {
        suiteInitialPage = page
        suiteNavNonce++
        activeTab = AppTab.SUITE
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toast.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Column(modifier = contentModifier.fillMaxSize()) {
                if (isDemoMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StatusAmberBg)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "View-Only Demo Mode · Edits are disabled",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusAmberText
                        )
                        TextButton(onClick = { vm.setDemoMode(false) }) {
                            Text("Unlock", color = StatusAmberText)
                        }
                    }
                }

                val channelAlertCount = remember(channelState) {
                    channelState.connectors.count {
                        it.health != ConnectorHealth.SYNCHRONIZED && it.health != ConnectorHealth.PAUSED
                    }
                }

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(110))
                    },
                    label = "tab_transition"
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> DashboardScreen(
                            property = propertyConfig,
                            activeRole = activeRole,
                            rooms = rooms,
                            reservations = reservations,
                            invoices = invoices,
                            housekeepingTasks = hkTasks,
                            maintenanceTickets = maintTickets,
                            diningOrders = diningOrders,
                            cityEvents = cityEvents,
                            aiInsights = aiInsights,
                            auditLogs = auditLogs,
                            insightsState = insightsState,
                            dailyBriefingState = dailyBriefingState,
                            cachedDailyBriefing = cachedDailyBriefing,
                            onRefreshDailyBriefing = { vm.refreshDailyBriefing(isAutomatic = false) },
                            onDismissDailyBriefingError = { vm.dismissDailyBriefingError() },
                            channelAlertCount = channelAlertCount,
                            fullPulseMode = dashboardFullPulse,
                            onToggleFullPulse = { vm.setDashboardFullPulse(it) },
                            onOpenGuide = { showAppGuideDialog = true },
                            onGenerateInsights = { vm.generateDailyInsights() },
                            onDismissInsightsError = { vm.dismissInsightsError() },
                            onUpdateReservationStatus = { res, st -> vm.updateReservationStatus(res, st) },
                            onNavigateAiManager = { activeTab = AppTab.AI },
                            onNavigateBookings = { activeTab = AppTab.DESK },
                            onNavigateRooms = { roomsInitialTab = 0; activeTab = AppTab.ROOMS },
                            onNavigateHousekeeping = { roomsInitialTab = 1; activeTab = AppTab.ROOMS },
                            onNavigateDining = { openSuitePage(SuiteSubPage.DINING) },
                            onNavigateMarket = { openSuitePage(SuiteSubPage.MARKET) },
                            onNavigateChannels = { openSuitePage(SuiteSubPage.CHANNELS) },
                            onNavigateWhatsApp = { openSuitePage(SuiteSubPage.WHATSAPP) },
                            onNavigateAudit = { openSuitePage(SuiteSubPage.AUDIT) },
                            onNavigateRoleSettings = { openSuitePage(SuiteSubPage.ROLE_THEME) },
                            onLaunchSmartScan = { showSmartScanDialog = true }
                        )

                    AppTab.AI -> AiManagerScreen(
                        chatMode = chatMode,
                        messages = chatMessages,
                        rooms = rooms,
                        conciergeRoomNumber = conciergeRoom,
                        chatState = chatState,
                        aiEngineMode = aiEngineMode,
                        gemmaState = gemmaState,
                        pendingProposal = pendingLocalOpsProposal,
                        propertyConfig = propertyConfig,
                        nearbyAttractions = attractions,
                        menuItems = menuItems,
                        guests = guests,
                        diningOrders = diningOrders,
                        reservations = reservations,
                        invoices = invoices,
                        loyaltyVouchers = loyaltyVouchers,
                        smartRoomControls = smartRoomControls,
                        onModeChange = { vm.setChatMode(it) },
                        onSelectConciergeRoom = { vm.setConciergeRoom(it) },
                        onSelectEngineMode = { vm.setAiEngineMode(it) },
                        onImportGemmaModel = { vm.importGemmaModel(it) },
                        onReloadGemmaModel = { vm.reloadGemmaModel() },
                        onRemoveGemmaModel = { vm.removeGemmaModel() },
                        onConfirmOpsProposal = { vm.confirmLocalOpsProposal() },
                        onDismissOpsProposal = { vm.dismissLocalOpsProposal() },
                        onSendMessage = { vm.sendAiMessage(it) },
                        onRetryLastMessage = { vm.retryLastAiMessage() },
                        onClearChat = { vm.clearAiChat() },
                        onDismissError = { vm.dismissChatError() },
                        onPlaceRoomServiceOrder = { roomNo, guestName, summary, total ->
                            vm.placeDiningOrder(roomNo, guestName, summary, total)
                        },
                        onAdvanceDiningOrder = { order ->
                            vm.advanceDiningOrder(order)
                        },
                        onRequestHousekeeping = { roomNo, taskType, notes ->
                            vm.addHousekeepingTask(
                                roomNumber = roomNo,
                                taskType = taskType,
                                priority = "High",
                                assignee = "Concierge Desk",
                                notes = notes
                            )
                        },
                        onMarkInvoicePaid = { inv, m -> vm.markInvoicePaid(inv, m) },
                        onSettleGuestFolio = { ids, m -> vm.settleGuestFolio(ids, m) },
                        onRedeemLoyaltyVoucher = { gId, reward -> vm.redeemLoyaltyVoucher(gId, reward) },
                        onMarkLoyaltyVoucherUsed = { v -> vm.markLoyaltyVoucherUsed(v) },
                        onUpdateSmartRoomControl = { ctrl, note -> vm.updateSmartRoomControl(ctrl, note) }
                    )

                    AppTab.DESK -> DeskScreen(
                        reservations = reservations,
                        guests = guests,
                        rooms = rooms,
                        invoices = invoices,
                        propertyConfig = propertyConfig,
                        onCreateReservation = { g, r, cIn, cOut, a, c, s, n, checkInNow ->
                            vm.createReservation(g, r, cIn, cOut, a, c, s, n, checkInNow)
                        },
                        onUpdateReservationStatus = { res, st -> vm.updateReservationStatus(res, st) },
                        onReassignReservationRoom = { res, rm -> vm.reassignReservationRoom(res, rm) },
                        onExtendReservationStay = { res, extraNights -> vm.extendReservationStay(res, extraNights) },
                        onSaveGuest = { vm.saveGuest(it) },
                        onDeleteGuest = { vm.deleteGuest(it) },
                        onCreateManualInvoice = { gName, desc, base, gst, method, paid ->
                            vm.createManualInvoice(gName, desc, base, gst, method, paid)
                        },
                        onMarkInvoicePaid = { inv, m -> vm.markInvoicePaid(inv, m) },
                        onRefundInvoice = { vm.refundInvoice(it) },
                        onSettleGuestFolio = { ids, m -> vm.settleGuestFolio(ids, m) },
                        loyaltyVouchers = loyaltyVouchers,
                        onRedeemLoyaltyVoucher = { gId, reward -> vm.redeemLoyaltyVoucher(gId, reward) },
                        onMarkLoyaltyVoucherUsed = { v -> vm.markLoyaltyVoucherUsed(v) }
                    )

                    AppTab.ROOMS -> RoomsOpsScreen(
                        rooms = rooms,
                        housekeepingTasks = hkTasks,
                        housekeepingChecklistItems = hkChecklistItems,
                        maintenanceTickets = maintTickets,
                        propertyConfig = propertyConfig,
                        initialTab = roomsInitialTab,
                        onUpdateRoomStatus = { r, st, cl -> vm.updateRoomStatus(r, st, cl) },
                        onUpdateRoomDetails = { r, rate, notes -> vm.updateRoomDetails(r, rate, notes) },
                        onAddHousekeepingTask = { rm, t, p, a, n, d, sh, tm, mins ->
                            vm.addHousekeepingTask(rm, t, p, a, n, d, sh, tm, mins)
                        },
                        onUpdateHousekeepingScheduleAndAssignment = { task, staff, shift, date, time, mins, prio, notes ->
                            vm.updateHousekeepingScheduleAndAssignment(task, staff, shift, date, time, mins, prio, notes)
                        },
                        onToggleChecklistItem = { item, done -> vm.toggleHousekeepingChecklistItem(item, done) },
                        onSetItemInspection = { item, passed -> vm.setHousekeepingItemInspection(item, passed) },
                        onAddChecklistItem = { task, cat, label -> vm.addHousekeepingChecklistItem(task, cat, label) },
                        onDeleteChecklistItem = { item -> vm.deleteHousekeepingChecklistItem(item) },
                        onCompleteInspection = { task, inspector, notes, approve ->
                            vm.completeHousekeepingInspection(task, inspector, notes, approve)
                        },
                        onUpdateHousekeepingChecklist = { task, done -> vm.updateHousekeepingChecklist(task, done) },
                        onAdvanceHousekeepingTask = { vm.advanceHousekeepingTask(it) },
                        onDeleteHousekeepingTask = { vm.deleteHousekeepingTask(it) },
                        onAddMaintenanceTicket = { ti, rm, c, p, eng, hold, n -> vm.addMaintenanceTicket(ti, rm, c, p, eng, hold, n) },
                        onAdvanceMaintenanceTicket = { vm.advanceMaintenanceTicket(it) },
                        onDeleteMaintenanceTicket = { vm.deleteMaintenanceTicket(it) },
                        smartRoomControls = smartRoomControls,
                        onUpdateSmartRoomControl = { ctrl, note -> vm.updateSmartRoomControl(ctrl, note) }
                    )

                    AppTab.SUITE -> SuiteMoreScreen(
                        initialPage = suiteInitialPage,
                        navNonce = suiteNavNonce,
                        rooms = rooms,
                        reservations = reservations,
                        invoices = invoices,
                        housekeepingTasks = hkTasks,
                        maintenanceTickets = maintTickets,
                        aiInsights = aiInsights,
                        menuItems = menuItems,
                        diningOrders = diningOrders,
                        cityEvents = cityEvents,
                        recommendations = revenueRecs,
                        propertyConfig = propertyConfig,
                        attractions = attractions,
                        auditLogs = auditLogs,
                        activeRole = activeRole,
                        isDemoMode = isDemoMode,
                        themeMode = themeMode,
                        whatsAppState = whatsAppState,
                        whatsAppBusy = whatsAppBusy,
                        onWhatsAppSendBot = { phone, mode, txt -> vm.sendWhatsAppBotMessage(phone, mode, txt) },
                        onWhatsAppLogLaunch = { phone, label, msg, tag -> vm.logOutboundWhatsAppDispatch(phone, label, msg, tag) },
                        onWhatsAppClearHistory = { vm.clearWhatsAppHistory() },
                        onWhatsAppSaveConfig = { vm.saveWhatsAppConfig(it) },
                        onWhatsAppAddContact = { l, p, r -> vm.addWhatsAppAuthorizedContact(l, p, r) },
                        onWhatsAppRemoveContact = { vm.removeWhatsAppAuthorizedContact(it) },
                        onWhatsAppToggleBriefing = { vm.toggleWhatsAppContactBriefing(it) },
                        marketReport = marketReport,
                        marketScanState = marketScanState,
                        marketAnalystState = marketAnalystState,
                        marketAnalystQuestion = marketAnalystQuestion,
                        marketAnalystReply = marketAnalystReply,
                        pricingEventId = pricingEventId,
                        onRunMarketScan = { h, s, m -> vm.runMarketIntelScan(h, s, m) },
                        onDismissScanError = { vm.dismissMarketScanError() },
                        onClearMarketReport = { vm.clearMarketIntelReport() },
                        onGenerateAiRuleForEvent = { vm.generateAiRuleForEvent(it) },
                        onAskMarketAnalyst = { vm.askMarketAnalyst(it) },
                        onDismissAnalystError = { vm.dismissMarketAnalystError() },
                        channelState = channelState,
                        mappingAuditBusy = mappingAuditBusy,
                        channelDiagState = channelDiagState,
                        channelDiagTitle = channelDiagTitle,
                        channelDiagBody = channelDiagBody,
                        opsCommandState = opsCommandState,
                        opsPreview = opsPreview,
                        opsExecutionOutput = opsExecutionOutput,
                        onSyncAllChannels = { vm.syncAllChannels() },
                        onSyncSingleChannel = { vm.syncSingleChannel(it) },
                        onRunSelfHealing = { vm.runSelfHealingCycle() },
                        onToggleChannelPause = { vm.toggleChannelPause(it) },
                        onRefreshChannelAuth = { vm.refreshChannelAuth(it) },
                        onUpdateChannelCommercials = { id, c, m, p -> vm.updateChannelCommercials(id, c, m, p) },
                        onUpdateProtection = { vm.updateInventoryProtection(it) },
                        onBulkUpdateRates = { rt, days, fixed, delta, minS, stop, cta, ctd, meal, sum ->
                            vm.bulkUpdateRates(rt, days, fixed, delta, minS, stop, cta, ctd, meal, sum)
                        },
                        onUndoLastRate = { vm.undoLastRateChange() },
                        onApproveMapping = { id, st -> vm.approveMapping(id, st) },
                        onRunAiMappingAudit = { vm.runAiMappingAudit() },
                        onRetrySyncEvent = { vm.retrySyncEvent(it) },
                        onAddPromotion = { vm.addPromotion(it) },
                        onTogglePromotion = { vm.togglePromotion(it) },
                        onResolveParity = { vm.resolveParityAlert(it) },
                        onReconcileSettlement = { vm.reconcileSettlement(it) },
                        onDiagnoseChannel = { vm.diagnoseChannelWithAi(it) },
                        onDismissChannelDiag = { vm.dismissChannelDiag() },
                        onInterpretOpsCommand = { vm.interpretOpsCommand(it) },
                        onConfirmOpsPreview = { vm.confirmAndExecuteOpsPreview() },
                        onDismissOpsPreview = { vm.dismissOpsPreview() },
                        onPlaceDiningOrder = { rm, gn, sum, tot -> vm.placeDiningOrder(rm, gn, sum, tot) },
                        onAdvanceDiningOrder = { vm.advanceDiningOrder(it) },
                        onToggleMenuAvailability = { vm.toggleMenuItemAvailability(it) },
                        onSaveMenuItem = { vm.saveMenuItem(it) },
                        onRecommendationAction = { rec, st -> vm.updateRecommendationStatus(rec, st) },
                        onAddCustomRecommendation = { vm.addCustomRecommendation(it) },
                        onApplySimulatedRate = { vm.applySimulatedRate(it) },
                        onAddCityEvent = { vm.addCityEvent(it) },
                        onUpdateEventStatus = { ev, st -> vm.updateCityEventStatus(ev, st) },
                        onSavePropertyConfig = { vm.savePropertyConfig(it) },
                        onSaveAttraction = { vm.saveAttraction(it) },
                        onDeleteAttraction = { vm.deleteAttraction(it) },
                        onSelectRole = { vm.setRole(it) },
                        onToggleDemoMode = { vm.setDemoMode(it) },
                        onSelectTheme = { vm.setThemeMode(it) },
                        onResetDemoData = { vm.resetDemoData() },
                        onOpenGuide = { showAppGuideDialog = true },
                        roleAuthState = roleAuthState,
                        onOpenLogin = { presetEmail ->
                            loginInitialEmail = presetEmail
                            vm.clearAuthError()
                            showLoginDialog = true
                        },
                        onSignOut = {
                            vm.signOutSession()
                        },
                        onAdminResetPassword = { targetEmail, newPw ->
                            vm.adminResetStaffPassword(targetEmail, newPw)
                        }
                    )
                    }
                }
            }
        }

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.SUITE) openSuitePage(SuiteSubPage.HUB)
                                    else activeTab = tab
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    mainContent(Modifier.weight(1f))
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.SUITE) openSuitePage(SuiteSubPage.HUB)
                                    else activeTab = tab
                                },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { padding ->
                mainContent(Modifier.padding(padding))
            }
        }
    }

    if (showSmartScanDialog) {
        SmartScanCheckInDialog(
            guests = guests,
            reservations = reservations,
            rooms = rooms,
            onCompleteCheckIn = { draft, phone, email, existingGuest, matchedRes, walkInRoom, nights, adults, consent ->
                vm.completeSmartScanCheckIn(
                    draft = draft,
                    phone = phone,
                    email = email,
                    existingGuest = existingGuest,
                    matchedReservation = matchedRes,
                    walkInRoom = walkInRoom,
                    nights = nights,
                    adults = adults,
                    consentConfirmed = consent,
                    onFinished = { showSmartScanDialog = false }
                )
            },
            onDismiss = { showSmartScanDialog = false }
        )
    }

    if (showAppGuideDialog) {
        AppGuideDialog(
            activeRole = activeRole,
            onJumpTo = { dest ->
                showAppGuideDialog = false
                vm.setGuideCompleted(true)
                when (dest) {
                    GuideDestination.SMART_SCAN -> showSmartScanDialog = true
                    GuideDestination.ROOMS -> { roomsInitialTab = 0; activeTab = AppTab.ROOMS }
                    GuideDestination.DESK -> activeTab = AppTab.DESK
                    GuideDestination.CHANNELS -> openSuitePage(SuiteSubPage.CHANNELS)
                    GuideDestination.AI_MANAGER -> activeTab = AppTab.AI
                }
            },
            onFinish = {
                showAppGuideDialog = false
                vm.setGuideCompleted(true)
            }
        )
    }

    if (showLoginDialog || isSessionLocked) {
        StaffLoginDialog(
            authState = roleAuthState,
            authBusy = authBusy,
            authError = authError,
            allowDismiss = !isSessionLocked,
            initialEmail = loginInitialEmail,
            onSignIn = { email, pw ->
                vm.signInWithEmail(email, pw) {
                    showLoginDialog = false
                }
            },
            onClaimPassword = { email, newPw, confirmPw ->
                vm.claimRolePassword(email, newPw, confirmPw) {
                    showLoginDialog = false
                }
            },
            onClearError = { vm.clearAuthError() },
            onDismiss = {
                if (!isSessionLocked) showLoginDialog = false
            }
        )
    }
}
