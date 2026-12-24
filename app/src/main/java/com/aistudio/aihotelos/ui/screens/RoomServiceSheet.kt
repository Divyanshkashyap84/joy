package com.aistudio.aihotelos.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.ConciergeAssistantHelper
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.DiningOrderStage
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.MenuItemEvaluation
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.RoomServiceAddOn
import com.aistudio.aihotelos.data.RoomServiceCartLine
import com.aistudio.aihotelos.data.RoomServiceHelper
import com.aistudio.aihotelos.data.RoomServiceTab
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.relativeTimeAgo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomServiceSheet(
    initialTab: RoomServiceTab,
    menuItems: List<MenuItemEntity>,
    diningOrders: List<DiningOrderEntity>,
    rooms: List<RoomEntity>,
    activeRoom: RoomEntity?,
    activeGuest: GuestEntity?,
    onAskConcierge: (String) -> Unit,
    onPlaceOrder: ((roomNumber: String, guestName: String, summary: String, totalAmount: Double) -> Unit)?,
    onAdvanceOrder: ((DiningOrderEntity) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedCategory by remember { mutableStateOf("All") }
    var dietaryFilter by remember { mutableStateOf("All") }
    var customizingEval by remember { mutableStateOf<MenuItemEvaluation?>(null) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    val cartLines = remember { mutableStateListOf<RoomServiceCartLine>() }

    val categories = remember(menuItems) { RoomServiceHelper.extractCategories(menuItems) }
    val dietaryTags = remember(menuItems) { ConciergeAssistantHelper.extractDietaryTags(menuItems) }
    val evaluatedMenu = remember(menuItems, activeGuest, dietaryFilter, selectedCategory) {
        ConciergeAssistantHelper.filterAndEvaluateMenu(
            menu = menuItems,
            guest = activeGuest,
            dietaryFilter = dietaryFilter,
            categoryFilter = selectedCategory
        )
    }

    val cartCount = cartLines.sumOf { it.quantity }
    val cartSubtotal = RoomServiceHelper.computeCartSubtotal(cartLines)
    val cartGst = remember(cartSubtotal) { calculateDiningGst(cartSubtotal) }
    val activeRoomOrderCount = remember(diningOrders, activeRoom?.number) {
        RoomServiceHelper.activeOrdersForRoom(diningOrders, activeRoom?.number).size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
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
                        text = stringResource(R.string.room_service_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.room_service_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (activeRoom != null) {
                    StatusPill("Rm ${activeRoom.number}", PillTone.EMERALD)
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("room_service_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Primary mode tabs: Order Menu | Order Status (N)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeSwitchChip(
                    label = RoomServiceTab.MENU.label,
                    icon = Icons.Rounded.Restaurant,
                    selected = activeTab == RoomServiceTab.MENU,
                    onClick = { activeTab = RoomServiceTab.MENU },
                    modifier = Modifier.weight(1f).testTag("room_service_tab_menu")
                )
                ModeSwitchChip(
                    label = if (activeRoomOrderCount > 0) "Order Status ($activeRoomOrderCount)" else RoomServiceTab.ORDERS.label,
                    icon = Icons.Rounded.DeliveryDining,
                    selected = activeTab == RoomServiceTab.ORDERS,
                    onClick = { activeTab = RoomServiceTab.ORDERS },
                    modifier = Modifier.weight(1f).testTag("room_service_tab_orders")
                )
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "room_service_tab_transition",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { tab ->
                when (tab) {
                    RoomServiceTab.MENU -> {
                        RoomServiceMenuPane(
                            categories = categories,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            dietaryTags = dietaryTags,
                            dietaryFilter = dietaryFilter,
                            onSelectDiet = { dietaryFilter = it },
                            evaluatedMenu = evaluatedMenu,
                            cartLines = cartLines,
                            activeRoom = activeRoom,
                            activeGuest = activeGuest,
                            onCustomizeClick = { customizingEval = it },
                            onAskAiClick = { eval ->
                                onDismiss()
                                onAskConcierge("Tell me about ${eval.item.name} (${formatInr(eval.item.price)}) and suggest how to customize or pair it with my meal.")
                            }
                        )
                    }
                    RoomServiceTab.ORDERS -> {
                        RoomServiceOrdersPane(
                            diningOrders = diningOrders,
                            activeRoom = activeRoom,
                            onAskConciergeAboutOrder = { order ->
                                onDismiss()
                                onAskConcierge(
                                    "What is the current status and estimated arrival time for my Room ${order.roomNumber} dining order (${order.itemsSummary})?"
                                )
                            },
                            onAdvanceOrder = onAdvanceOrder,
                            onBrowseMenu = { activeTab = RoomServiceTab.MENU }
                        )
                    }
                }
            }

            // Sticky Tray / Checkout Bar
            if (activeTab == RoomServiceTab.MENU && cartLines.isNotEmpty() && onPlaceOrder != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("room_service_cart_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$cartCount item${if (cartCount == 1) "" else "s"} in tray" +
                                    (activeRoom?.let { " · Rm ${it.number}" }.orEmpty()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${formatInrExact(cartGst.totalWithTax)} incl. 5% GST",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { cartLines.clear() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Clear") }
                            Button(
                                onClick = { showCheckoutDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("room_service_review_order_button")
                            ) {
                                Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Review")
                            }
                        }
                    }
                }
            }
        }
    }

    customizingEval?.let { eval ->
        ItemCustomizerDialog(
            evaluation = eval,
            onAddToCart = { line ->
                cartLines.add(line)
                customizingEval = null
            },
            onDismiss = { customizingEval = null }
        )
    }

    if (showCheckoutDialog && cartLines.isNotEmpty() && onPlaceOrder != null) {
        RoomServiceCheckoutDialog(
            cartLines = cartLines.toList(),
            rooms = rooms,
            preselectedRoom = activeRoom,
            preselectedGuest = activeGuest,
            onRemoveLine = { lineId -> cartLines.removeAll { it.lineId == lineId } },
            onPlaceOrder = { roomNumber, guestName ->
                val summary = RoomServiceHelper.buildCartSummary(cartLines)
                val subtotal = RoomServiceHelper.computeCartSubtotal(cartLines)
                onPlaceOrder(roomNumber, guestName, summary, subtotal)
                cartLines.clear()
                showCheckoutDialog = false
                activeTab = RoomServiceTab.ORDERS
            },
            onDismiss = { showCheckoutDialog = false }
        )
    }
}

@Composable
private fun ModeSwitchChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomServiceMenuPane(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    dietaryTags: List<String>,
    dietaryFilter: String,
    onSelectDiet: (String) -> Unit,
    evaluatedMenu: List<MenuItemEvaluation>,
    cartLines: List<RoomServiceCartLine>,
    activeRoom: RoomEntity?,
    activeGuest: GuestEntity?,
    onCustomizeClick: (MenuItemEvaluation) -> Unit,
    onAskAiClick: (MenuItemEvaluation) -> Unit
) {
    val selectedTabIdx = categories.indexOf(selectedCategory).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        // Editorial Category Tabs
        SecondaryScrollableTabRow(
            selectedTabIndex = selectedTabIdx,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 16.dp
        ) {
            categories.forEach { cat ->
                Tab(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    text = { Text(cat, fontWeight = if (selectedCategory == cat) FontWeight.SemiBold else FontWeight.Normal) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("room_service_cat_${cat.lowercase().replace(" ", "_")}")
                )
            }
        }

        // Dietary filter chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            dietaryTags.forEach { tag ->
                FilterChip(
                    selected = dietaryFilter == tag,
                    onClick = { onSelectDiet(tag) },
                    label = { Text(tag) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("room_service_diet_${tag.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(112.dp)) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dining_preview),
                            contentDescription = "In-room dining presentation",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xFF0E2522).copy(alpha = 0.88f))
                                    )
                                )
                        )
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Text(
                                text = "CRAFTED TO ORDER · 5% DINING GST",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Text(
                                text = activeGuest?.fullName?.substringBefore(' ')?.let { "Fresh dining for $it" }
                                    ?: activeRoom?.let { "Serving Room ${it.number}" }
                                    ?: "Customize spice, portions & add-ons",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFCFBF4)
                            )
                        }
                    }
                }
            }

            if (evaluatedMenu.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Fastfood, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No dishes match $selectedCategory · $dietaryFilter", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(evaluatedMenu, key = { it.item.id }) { eval ->
                    val item = eval.item
                    val inTrayQty = cartLines.filter { it.item.id == item.id }.sumOf { it.quantity }
                    val dietTone = when (item.dietaryTag.lowercase()) {
                        "veg", "jain", "vegan" -> PillTone.EMERALD
                        else -> PillTone.CORAL
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            when {
                                inTrayQty > 0 -> MaterialTheme.colorScheme.primary
                                eval.allergyWarning != null -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${item.category} · ~${item.prepMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatInr(item.price),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                StatusPill(item.dietaryTag, dietTone)
                                if (inTrayQty > 0) StatusPill("$inTrayQty in tray", PillTone.GOLD)
                                if (eval.matchesGuestDiet) StatusPill("Matches diet", PillTone.EMERALD)
                                if (eval.allergyWarning != null) StatusPill(eval.allergyWarning, PillTone.CORAL)
                            }

                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onAskAiClick(eval) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("room_service_ask_ai_${item.id}")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ask AI")
                                }
                                Button(
                                    onClick = { onCustomizeClick(eval) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("room_service_customize_${item.id}")
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (inTrayQty > 0) "Add Another" else "Customize")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RoomServiceOrdersPane(
    diningOrders: List<DiningOrderEntity>,
    activeRoom: RoomEntity?,
    onAskConciergeAboutOrder: (DiningOrderEntity) -> Unit,
    onAdvanceOrder: ((DiningOrderEntity) -> Unit)?,
    onBrowseMenu: () -> Unit
) {
    var showAllRooms by remember(activeRoom) { mutableStateOf(activeRoom == null) }
    val filteredOrders = remember(diningOrders, activeRoom?.number, showAllRooms) {
        RoomServiceHelper.ordersForRoom(
            orders = diningOrders,
            roomNumber = if (showAllRooms) null else activeRoom?.number
        )
    }
    val nowMs = remember(diningOrders.size) { System.currentTimeMillis() }

    Column(modifier = Modifier.fillMaxSize()) {
        if (activeRoom != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                FilterChip(
                    selected = !showAllRooms,
                    onClick = { showAllRooms = false },
                    label = { Text("Room ${activeRoom.number}") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("order_filter_my_room")
                )
                FilterChip(
                    selected = showAllRooms,
                    onClick = { showAllRooms = true },
                    label = { Text("All Rooms (${diningOrders.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("order_filter_all_rooms")
                )
            }
        }

        if (filteredOrders.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    ) {
                        Icon(Icons.Rounded.RoomService, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Text("No room service orders yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Customize dishes from the menu to send a live order straight to the kitchen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onBrowseMenu,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("order_empty_browse_menu")
                    ) { Text("Browse Menu") }
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filteredOrders, key = { it.id }) { order ->
                val stage = RoomServiceHelper.stageForStatus(order.status)
                val etaMin = RoomServiceHelper.estimateMinutesRemaining(order, nowMs)
                val nextLabel = RoomServiceHelper.nextStatusActionLabel(order.status)
                val tone = when (stage) {
                    DiningOrderStage.NEW -> PillTone.AMBER
                    DiningOrderStage.PREPARING -> PillTone.GOLD
                    DiningOrderStage.READY -> PillTone.EMERALD
                    DiningOrderStage.SERVED -> PillTone.NEUTRAL
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (stage == DiningOrderStage.READY) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("order_tracker_card_${order.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Room ${order.roomNumber} · ${order.guestName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${formatInr(order.totalAmount)} · ${relativeTimeAgo(order.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(stage.label, tone)
                        }

                        Text(
                            text = order.itemsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // 4-step visual progress tracker
                        OrderStageProgressBar(currentStage = stage)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (stage == DiningOrderStage.SERVED) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (stage == DiningOrderStage.SERVED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (stage == DiningOrderStage.SERVED) {
                                    stage.shortNote
                                } else {
                                    "${stage.shortNote} · ~$etaMin min remaining"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onAskConciergeAboutOrder(order) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("order_ask_concierge_${order.id}")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ask Concierge")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (nextLabel != null && onAdvanceOrder != null) {
                                OutlinedButton(
                                    onClick = { onAdvanceOrder(order) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("order_advance_${order.id}")
                                ) {
                                    Text(nextLabel)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun OrderStageProgressBar(currentStage: DiningOrderStage) {
    val stages = DiningOrderStage.entries
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            stages.forEachIndexed { idx, stage ->
                val done = idx < currentStage.stepIndex
                val active = idx == currentStage.stepIndex
                val circleColor = when {
                    done || active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (active) 24.dp else 18.dp)
                        .background(circleColor, CircleShape)
                ) {
                    if (done) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                    } else if (active) {
                        Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.onPrimary, CircleShape))
                    }
                }
                if (idx < stages.lastIndex) {
                    val lineColor = if (idx < currentStage.stepIndex) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(lineColor, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            stages.forEach { stage ->
                Text(
                    text = stage.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (stage == currentStage) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (stage.stepIndex <= currentStage.stepIndex) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ItemCustomizerDialog(
    evaluation: MenuItemEvaluation,
    onAddToCart: (RoomServiceCartLine) -> Unit,
    onDismiss: () -> Unit
) {
    val item = evaluation.item
    val config = remember(item.id, item.category) { RoomServiceHelper.customizationConfigFor(item) }
    var selectedPortion by remember(config) { mutableStateOf(config.portionOptions.first()) }
    var selectedSpice by remember(config) { mutableStateOf(config.spiceOptions.firstOrNull().orEmpty()) }
    val selectedAddOns = remember { mutableStateListOf<RoomServiceAddOn>() }
    val selectedMods = remember { mutableStateListOf<String>() }
    var specialNotes by remember { mutableStateOf("") }
    var quantity by remember { mutableIntStateOf(1) }

    val unitPrice = RoomServiceHelper.computeCustomizedUnitPrice(item.price, selectedPortion.second, selectedAddOns)
    val lineTotal = RoomServiceHelper.computeLineTotal(unitPrice, quantity)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${item.category} · ${item.dietaryTag} · ~${item.prepMinutes} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (evaluation.allergyWarning != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${evaluation.allergyWarning} — select modifiers or add a kitchen note below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Portion Size
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Portion Size", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        config.portionOptions.forEach { option ->
                            val label = if (option.second > 0.0) "${option.first} (+${formatInr(option.second)})" else option.first
                            FilterChip(
                                selected = selectedPortion.first == option.first,
                                onClick = { selectedPortion = option },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                // Spice / Style
                if (config.spiceLabel != null && config.spiceOptions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(config.spiceLabel, style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            config.spiceOptions.forEach { opt ->
                                FilterChip(
                                    selected = selectedSpice == opt,
                                    onClick = { selectedSpice = opt },
                                    label = { Text(opt) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                // Add-Ons
                if (config.addOns.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Optional Add-Ons", style = MaterialTheme.typography.labelLarge)
                        config.addOns.forEach { addOn ->
                            val checked = selectedAddOns.any { it.id == addOn.id }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (checked) selectedAddOns.removeAll { it.id == addOn.id }
                                        else selectedAddOns.add(addOn)
                                    }
                                    .padding(end = 6.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (!checked) selectedAddOns.add(addOn)
                                        } else {
                                            selectedAddOns.removeAll { it.id == addOn.id }
                                        }
                                    }
                                )
                                Text(addOn.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("+${formatInr(addOn.priceInr)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // Dietary & Prep Modifiers
                if (config.dietaryModifiers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Preferences", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            config.dietaryModifiers.forEach { mod ->
                                val selected = mod in selectedMods
                                FilterChip(
                                    selected = selected,
                                    onClick = { if (selected) selectedMods.remove(mod) else selectedMods.add(mod) },
                                    label = { Text(mod) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = specialNotes,
                    onValueChange = { specialNotes = it },
                    label = { Text("Special kitchen note (optional)") },
                    placeholder = { Text("e.g., Extra cutlery, ring doorbell") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("customizer_notes_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quantity", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (quantity > 1) quantity-- },
                            enabled = quantity > 1,
                            modifier = Modifier.testTag("customizer_qty_minus")
                        ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity") }
                        Text("$quantity", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
                        IconButton(
                            onClick = { if (quantity < 10) quantity++ },
                            enabled = quantity < 10,
                            modifier = Modifier.testTag("customizer_qty_plus")
                        ) { Icon(Icons.Rounded.Add, contentDescription = "Increase quantity") }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAddToCart(
                        RoomServiceCartLine(
                            item = item,
                            quantity = quantity,
                            spiceOrStyle = selectedSpice,
                            portion = selectedPortion.first,
                            portionDeltaInr = selectedPortion.second,
                            selectedAddOns = selectedAddOns.toList(),
                            dietaryMods = selectedMods.toList(),
                            specialNotes = specialNotes.trim()
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("customizer_add_to_tray_button")
            ) {
                Text("Add to Tray · ${formatInr(lineTotal)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun RoomServiceCheckoutDialog(
    cartLines: List<RoomServiceCartLine>,
    rooms: List<RoomEntity>,
    preselectedRoom: RoomEntity?,
    preselectedGuest: GuestEntity?,
    onRemoveLine: (String) -> Unit,
    onPlaceOrder: (roomNumber: String, guestName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val occupiedRooms = remember(rooms) { rooms.filter { it.status == "occupied" }.ifEmpty { rooms.take(4) } }
    var chosenRoom by remember(preselectedRoom, occupiedRooms) {
        mutableStateOf(preselectedRoom ?: occupiedRooms.firstOrNull())
    }
    val subtotal = RoomServiceHelper.computeCartSubtotal(cartLines)
    val gst = remember(subtotal) { calculateDiningGst(subtotal) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Room Service Order") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (occupiedRooms.isNotEmpty()) {
                    Text("Deliver to Room", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        occupiedRooms.forEach { rm ->
                            FilterChip(
                                selected = chosenRoom?.number == rm.number,
                                onClick = { chosenRoom = rm },
                                label = { Text("Rm ${rm.number}") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                cartLines.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.formatLineSummary(), style = MaterialTheme.typography.bodySmall)
                            Text(formatInr(line.lineTotal), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onRemoveLine(line.lineId) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove item", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatInrExact(gst.baseAmount), style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dining GST (${gst.taxRatePercent}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatInrExact(gst.taxAmount), style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total (Room Folio)", style = MaterialTheme.typography.labelLarge)
                    Text(formatInrExact(gst.totalWithTax), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val room = chosenRoom ?: return@Button
                    val guestName = room.activeGuestName ?: preselectedGuest?.fullName ?: "In-House Guest"
                    onPlaceOrder(room.number, guestName)
                },
                enabled = chosenRoom != null && cartLines.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("room_service_place_order_button")
            ) { Text("Place Order") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
