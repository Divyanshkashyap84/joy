package com.aistudio.aihotelos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.data.configureAppCheck
import com.aistudio.aihotelos.ui.HotelViewModel
import com.aistudio.aihotelos.ui.screens.AiManagerScreen
import com.aistudio.aihotelos.ui.screens.DashboardScreen
import com.aistudio.aihotelos.ui.screens.DeskScreen
import com.aistudio.aihotelos.ui.screens.RoomsOpsScreen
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
}

@Composable
private fun HotelOsRoot(vm: HotelViewModel) {
    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var suiteInitialPage by remember { mutableStateOf(SuiteSubPage.HUB) }

    val activeRole by vm.activeRole.collectAsStateWithLifecycle()
    val isDemoMode by vm.isDemoMode.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val rooms by vm.rooms.collectAsStateWithLifecycle()
    val guests by vm.guests.collectAsStateWithLifecycle()
    val reservations by vm.reservations.collectAsStateWithLifecycle()
    val invoices by vm.invoices.collectAsStateWithLifecycle()
    val hkTasks by vm.housekeepingTasks.collectAsStateWithLifecycle()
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
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val insightsState by vm.insightsState.collectAsStateWithLifecycle()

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

                when (activeTab) {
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
                        onGenerateInsights = { vm.generateDailyInsights() },
                        onDismissInsightsError = { vm.dismissInsightsError() },
                        onNavigateAiManager = { activeTab = AppTab.AI },
                        onNavigateBookings = { activeTab = AppTab.DESK },
                        onNavigateRooms = { activeTab = AppTab.ROOMS },
                        onNavigateMarket = {
                            suiteInitialPage = SuiteSubPage.MARKET
                            activeTab = AppTab.SUITE
                        },
                        onNavigateRoleSettings = {
                            suiteInitialPage = SuiteSubPage.ROLE_THEME
                            activeTab = AppTab.SUITE
                        }
                    )

                    AppTab.AI -> AiManagerScreen(
                        chatMode = chatMode,
                        messages = chatMessages,
                        chatState = chatState,
                        onModeChange = { vm.setChatMode(it) },
                        onSendMessage = { vm.sendAiMessage(it) },
                        onClearChat = { vm.clearAiChat() },
                        onDismissError = { vm.dismissChatError() }
                    )

                    AppTab.DESK -> DeskScreen(
                        reservations = reservations,
                        guests = guests,
                        rooms = rooms,
                        invoices = invoices,
                        onCreateReservation = { g, r, cIn, cOut, a, c, s, n ->
                            vm.createReservation(g, r, cIn, cOut, a, c, s, n)
                        },
                        onUpdateReservationStatus = { res, st -> vm.updateReservationStatus(res, st) },
                        onSaveGuest = { vm.saveGuest(it) },
                        onMarkInvoicePaid = { inv, m -> vm.markInvoicePaid(inv, m) }
                    )

                    AppTab.ROOMS -> RoomsOpsScreen(
                        rooms = rooms,
                        housekeepingTasks = hkTasks,
                        maintenanceTickets = maintTickets,
                        propertyConfig = propertyConfig,
                        onUpdateRoomStatus = { r, st, cl -> vm.updateRoomStatus(r, st, cl) },
                        onAddHousekeepingTask = { rm, t, p, a, n -> vm.addHousekeepingTask(rm, t, p, a, n) },
                        onAdvanceHousekeepingTask = { vm.advanceHousekeepingTask(it) },
                        onAddMaintenanceTicket = { ti, rm, c, p, n -> vm.addMaintenanceTicket(ti, rm, c, p, n) },
                        onAdvanceMaintenanceTicket = { vm.advanceMaintenanceTicket(it) }
                    )

                    AppTab.SUITE -> SuiteMoreScreen(
                        initialPage = suiteInitialPage,
                        rooms = rooms,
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
                        onPlaceDiningOrder = { rm, gn, sum, tot -> vm.placeDiningOrder(rm, gn, sum, tot) },
                        onAdvanceDiningOrder = { vm.advanceDiningOrder(it) },
                        onRecommendationAction = { rec, st -> vm.updateRecommendationStatus(rec, st) },
                        onDismissEvent = { vm.dismissCityEvent(it) },
                        onSavePropertyConfig = { vm.savePropertyConfig(it) },
                        onSelectRole = { vm.setRole(it) },
                        onToggleDemoMode = { vm.setDemoMode(it) },
                        onSelectTheme = { vm.setThemeMode(it) }
                    )
                }
            }
        }

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.SUITE) suiteInitialPage = SuiteSubPage.HUB
                                    activeTab = tab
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
                                    if (tab == AppTab.SUITE) suiteInitialPage = SuiteSubPage.HUB
                                    activeTab = tab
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
}
