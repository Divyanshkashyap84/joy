package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AiEngineMode
import com.aistudio.aihotelos.data.ConciergeAssistantHelper
import com.aistudio.aihotelos.data.ConciergeGuideTab
import com.aistudio.aihotelos.data.ConciergeTopic
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.DiningOrderStage
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.MenuItemEvaluation
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.RoomServiceHelper
import com.aistudio.aihotelos.data.RoomServiceTab
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact

@Composable
fun ConciergeEngineStrip(
    aiEngineMode: AiEngineMode,
    activeRoom: RoomEntity?,
    activeGuest: GuestEntity?,
    onOpenGuide: (ConciergeGuideTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val (engineLabel, engineTone) = when (aiEngineMode) {
        AiEngineMode.CLOUD_GEMINI -> stringResource(R.string.concierge_badge_cloud) to PillTone.EMERALD
        AiEngineMode.AUTO_HYBRID -> stringResource(R.string.concierge_badge_hybrid) to PillTone.GOLD
        AiEngineMode.GEMMA_LOCAL -> stringResource(R.string.concierge_badge_local) to PillTone.NEUTRAL
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(engineLabel, engineTone)
            OutlinedButton(
                onClick = { onOpenGuide(ConciergeGuideTab.AMENITIES) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_guide_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RoomService,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.concierge_open_guide))
            }
        }

        if (activeRoom != null) {
            val guestFirstName = activeGuest?.fullName?.substringBefore(' ')
                ?: activeRoom.activeGuestName?.substringBefore(' ')
                ?: "Guest"
            val tier = activeGuest?.loyaltyTier?.replaceFirstChar { it.uppercase() } ?: "Standard"
            val dietary = activeGuest?.dietary?.trim().orEmpty()
            val allergies = activeGuest?.allergies?.trim().orEmpty()
            val hasAllergy = allergies.isNotEmpty() && !allergies.equals("none", ignoreCase = true)

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasAllergy) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (hasAllergy) MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("concierge_guest_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (hasAllergy) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (hasAllergy) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rm ${activeRoom.number} · $guestFirstName ($tier)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val prefsLine = buildList {
                            if (dietary.isNotEmpty()) add("Diet: $dietary")
                            if (hasAllergy) add("Allergy alert: $allergies")
                        }.joinToString(" · ").ifEmpty { "${activeRoom.roomType} · Personalized stay context active" }
                        Text(
                            text = prefsLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasAllergy) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConciergeActiveOrderBanner(
    activeOrder: DiningOrderEntity,
    extraActiveCount: Int,
    onTrackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stage = RoomServiceHelper.stageForStatus(activeOrder.status)
    val etaMin = RoomServiceHelper.estimateMinutesRemaining(activeOrder, System.currentTimeMillis())
    val tone = when (stage) {
        DiningOrderStage.NEW -> PillTone.AMBER
        DiningOrderStage.PREPARING -> PillTone.GOLD
        DiningOrderStage.READY -> PillTone.EMERALD
        DiningOrderStage.SERVED -> PillTone.NEUTRAL
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("concierge_active_order_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeliveryDining,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rm ${activeOrder.roomNumber}" + if (extraActiveCount > 0) " (+$extraActiveCount more)" else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(stage.label, tone)
                }
                Text(
                    text = "${activeOrder.itemsSummary} · ~$etaMin min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onTrackClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_banner_track_button")
            ) {
                Text(stringResource(R.string.concierge_track_order))
            }
        }
    }
}

@Composable
fun ConciergeTopicStrip(
    selectedTopic: ConciergeTopic,
    activeOrderCount: Int = 0,
    folioBalanceDue: Double = 0.0,
    loyaltyPoints: Int? = null,
    smartTempLabel: String? = null,
    onSelectTopic: (ConciergeTopic) -> Unit,
    onOpenGuide: (ConciergeGuideTab) -> Unit,
    onOpenRoomService: ((RoomServiceTab) -> Unit)? = null,
    onOpenFolio: (() -> Unit)? = null,
    onOpenRewards: (() -> Unit)? = null,
    onOpenSmartRoom: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        ConciergeTopic.entries.forEach { topic ->
            val icon = when (topic) {
                ConciergeTopic.ALL -> Icons.Rounded.AutoAwesome
                ConciergeTopic.AMENITIES -> Icons.Rounded.Wifi
                ConciergeTopic.ATTRACTIONS -> Icons.Rounded.Explore
                ConciergeTopic.ROOM_SERVICE -> Icons.Rounded.Restaurant
                ConciergeTopic.STAY_CARE -> Icons.Rounded.CleaningServices
            }
            FilterChip(
                selected = selectedTopic == topic,
                onClick = { onSelectTopic(topic) },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(topic.label) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_topic_${topic.id}")
            )
        }
        OutlinedButton(
            onClick = {
                if (onOpenRoomService != null) onOpenRoomService(RoomServiceTab.MENU)
                else onOpenGuide(ConciergeGuideTab.ROOM_SERVICE)
            },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("concierge_quick_order_chip")
        ) {
            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.concierge_browse_menu))
        }
        if (onOpenRoomService != null && activeOrderCount > 0) {
            OutlinedButton(
                onClick = { onOpenRoomService(RoomServiceTab.ORDERS) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_quick_track_chip")
            ) {
                Icon(Icons.Rounded.DeliveryDining, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("${stringResource(R.string.concierge_track_order)} ($activeOrderCount)")
            }
        }
        if (onOpenFolio != null) {
            OutlinedButton(
                onClick = onOpenFolio,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_quick_folio_chip")
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val label = if (folioBalanceDue > 0.0) {
                    "Bill · ${formatInr(folioBalanceDue)}"
                } else {
                    stringResource(R.string.concierge_view_bill)
                }
                Text(label)
            }
        }
        if (onOpenRewards != null) {
            OutlinedButton(
                onClick = onOpenRewards,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_quick_rewards_chip")
            ) {
                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val label = if (loyaltyPoints != null && loyaltyPoints > 0) {
                    "Rewards · $loyaltyPoints pts"
                } else {
                    stringResource(R.string.concierge_view_rewards)
                }
                Text(label)
            }
        }
        if (onOpenSmartRoom != null) {
            OutlinedButton(
                onClick = onOpenSmartRoom,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_quick_smart_room_chip")
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val label = if (!smartTempLabel.isNullOrBlank()) {
                    "Room · $smartTempLabel"
                } else {
                    stringResource(R.string.concierge_smart_room)
                }
                Text(label)
            }
        }
    }
}

@Composable
fun ConciergeContextualActions(
    topic: ConciergeTopic,
    onOpenGuide: (ConciergeGuideTab) -> Unit,
    onOpenRoomService: ((RoomServiceTab) -> Unit)? = null,
    onQuickAsk: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .padding(top = 4.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        when (topic) {
            ConciergeTopic.ROOM_SERVICE -> {
                ActionFollowUpChip(
                    label = stringResource(R.string.concierge_browse_menu),
                    icon = Icons.Rounded.Restaurant,
                    onClick = {
                        if (onOpenRoomService != null) onOpenRoomService(RoomServiceTab.MENU)
                        else onOpenGuide(ConciergeGuideTab.ROOM_SERVICE)
                    },
                    testTag = "concierge_followup_menu"
                )
                if (onOpenRoomService != null) {
                    ActionFollowUpChip(
                        label = stringResource(R.string.concierge_track_order),
                        icon = Icons.Rounded.DeliveryDining,
                        onClick = { onOpenRoomService(RoomServiceTab.ORDERS) },
                        testTag = "concierge_followup_track_order"
                    )
                }
                ActionFollowUpChip(
                    label = "Pair Beverage",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { onQuickAsk("Suggest a refreshing beverage to pair with those dishes") },
                    testTag = "concierge_followup_pair"
                )
            }
            ConciergeTopic.ATTRACTIONS -> {
                ActionFollowUpChip(
                    label = stringResource(R.string.concierge_view_attractions),
                    icon = Icons.Rounded.Explore,
                    onClick = { onOpenGuide(ConciergeGuideTab.ATTRACTIONS) },
                    testTag = "concierge_followup_attractions"
                )
                ActionFollowUpChip(
                    label = "Build Itinerary",
                    icon = Icons.Rounded.Schedule,
                    onClick = { onQuickAsk("Turn these nearby attractions into a relaxed half-day itinerary") },
                    testTag = "concierge_followup_itinerary"
                )
            }
            ConciergeTopic.AMENITIES -> {
                ActionFollowUpChip(
                    label = stringResource(R.string.concierge_view_amenities),
                    icon = Icons.Rounded.Wifi,
                    onClick = { onOpenGuide(ConciergeGuideTab.AMENITIES) },
                    testTag = "concierge_followup_amenities"
                )
            }
            ConciergeTopic.STAY_CARE -> {
                ActionFollowUpChip(
                    label = stringResource(R.string.concierge_request_care),
                    icon = Icons.Rounded.CleaningServices,
                    onClick = { onOpenGuide(ConciergeGuideTab.AMENITIES) },
                    testTag = "concierge_followup_care"
                )
            }
            ConciergeTopic.ALL -> Unit
        }
    }
}

@Composable
private fun ActionFollowUpChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        leadingIcon = {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConciergeGuideSheet(
    initialTab: ConciergeGuideTab,
    propertyConfig: PropertyConfigEntity?,
    nearbyAttractions: List<NearbyAttractionEntity>,
    menuItems: List<MenuItemEntity>,
    rooms: List<RoomEntity>,
    activeRoom: RoomEntity?,
    activeGuest: GuestEntity?,
    onAskConcierge: (String) -> Unit,
    onPlaceRoomServiceOrder: ((roomNumber: String, guestName: String, summary: String, totalAmount: Double) -> Unit)?,
    onRequestHousekeeping: ((roomNumber: String, taskType: String, notes: String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var dietaryFilter by remember { mutableStateOf("All") }
    var revealWifi by remember { mutableStateOf(false) }
    var wifiCopied by remember { mutableStateOf(false) }
    var pendingOrderEval by remember { mutableStateOf<MenuItemEvaluation?>(null) }

    val dietaryTags = remember(menuItems) { ConciergeAssistantHelper.extractDietaryTags(menuItems) }
    val evaluatedMenu = remember(menuItems, activeGuest, dietaryFilter) {
        ConciergeAssistantHelper.filterAndEvaluateMenu(
            menu = menuItems,
            guest = activeGuest,
            dietaryFilter = dietaryFilter
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.concierge_guide_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.concierge_guide_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (activeRoom != null) {
                    StatusPill("Rm ${activeRoom.number}", PillTone.EMERALD)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConciergeGuideTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("concierge_guide_tab_${tab.name.lowercase()}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                ConciergeGuideTab.AMENITIES -> {
                    AmenitiesTabContent(
                        propertyConfig = propertyConfig,
                        activeRoom = activeRoom,
                        revealWifi = revealWifi,
                        wifiCopied = wifiCopied,
                        onToggleRevealWifi = { revealWifi = !revealWifi },
                        onCopyWifi = { pwd ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Guest Wi-Fi Password", pwd))
                            wifiCopied = true
                        },
                        onAskConcierge = { q ->
                            onDismiss()
                            onAskConcierge(q)
                        },
                        onRequestHousekeeping = onRequestHousekeeping?.let { callback ->
                            { taskType, notes ->
                                val rm = activeRoom?.number ?: return@let
                                callback(rm, taskType, notes)
                                onDismiss()
                            }
                        }
                    )
                }
                ConciergeGuideTab.ATTRACTIONS -> {
                    AttractionsTabContent(
                        attractions = nearbyAttractions,
                        onAskAboutAttraction = { attr ->
                            onDismiss()
                            onAskConcierge("Tell me more about ${attr.name} (${attr.distanceKm} km away), best time to visit, and tips from the hotel.")
                        }
                    )
                }
                ConciergeGuideTab.ROOM_SERVICE -> {
                    RoomServiceTabContent(
                        dietaryTags = dietaryTags,
                        selectedDiet = dietaryFilter,
                        onSelectDiet = { dietaryFilter = it },
                        items = evaluatedMenu,
                        canOrder = onPlaceRoomServiceOrder != null,
                        onOrderClick = { eval -> pendingOrderEval = eval },
                        onPairClick = { eval ->
                            onDismiss()
                            onAskConcierge("Tell me about ${eval.item.name} (${formatInr(eval.item.price)}) and suggest a good pairing from the menu.")
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    pendingOrderEval?.let { eval ->
        ConciergeOrderConfirmDialog(
            evaluation = eval,
            rooms = rooms,
            preselectedRoom = activeRoom,
            preselectedGuest = activeGuest,
            onConfirm = { roomNumber, guestName, qty ->
                val summary = ConciergeAssistantHelper.formatConciergeOrderSummary(eval.item.name, qty)
                val total = ConciergeAssistantHelper.computeOrderTotal(eval.item.price, qty)
                onPlaceRoomServiceOrder?.invoke(roomNumber, guestName, summary, total)
                pendingOrderEval = null
                onDismiss()
            },
            onDismiss = { pendingOrderEval = null }
        )
    }
}

@Composable
private fun AmenitiesTabContent(
    propertyConfig: PropertyConfigEntity?,
    activeRoom: RoomEntity?,
    revealWifi: Boolean,
    wifiCopied: Boolean,
    onToggleRevealWifi: () -> Unit,
    onCopyWifi: (String) -> Unit,
    onAskConcierge: (String) -> Unit,
    onRequestHousekeeping: ((taskType: String, notes: String) -> Unit)?
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Guest Wi-Fi", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = propertyConfig?.let { "${it.wifiSsid} · ${it.wifiSecurity} · ${it.wifiBandwidthMbps} Mbps" }
                                    ?: "Ask Front Desk for current Wi-Fi network details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (propertyConfig != null && activeRoom != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (revealWifi) propertyConfig.wifiPassword else "••••••••••••",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onToggleRevealWifi,
                                modifier = Modifier.testTag("concierge_wifi_reveal")
                            ) {
                                Icon(
                                    imageVector = if (revealWifi) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (revealWifi) "Hide Wi-Fi password" else "Reveal Wi-Fi password"
                                )
                            }
                            IconButton(
                                onClick = { onCopyWifi(propertyConfig.wifiPassword) },
                                modifier = Modifier.testTag("concierge_wifi_copy")
                            ) {
                                Icon(
                                    imageVector = if (wifiCopied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Wi-Fi password",
                                    tint = if (wifiCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (wifiCopied) {
                            Text(
                                text = "Password copied for Room ${activeRoom.number}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = "Select a verified occupied room chip at the top of chat to reveal/copy the Wi-Fi passcode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoStatTile(
                    icon = Icons.Rounded.Schedule,
                    label = "Check-In",
                    value = propertyConfig?.checkInTime ?: "14:00",
                    modifier = Modifier.weight(1f)
                )
                InfoStatTile(
                    icon = Icons.Rounded.Schedule,
                    label = "Check-Out",
                    value = propertyConfig?.checkOutTime ?: "11:00",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (propertyConfig != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(propertyConfig.propertyName, style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(propertyConfig.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Front Desk · ${propertyConfig.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Text("Quick Stay Requests", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            Spacer(modifier = Modifier.height(6.dp))
            val requestRows = listOf(
                Triple("Fresh Towels", "Stayover", "Guest requested fresh towels via Concierge AI"),
                Triple("Room Cleaning", "Stayover", "Guest requested room tidy-up via Concierge AI"),
                Triple("Evening Turndown", "VIP Turndown", "Guest requested evening turndown service via Concierge AI")
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                requestRows.forEachIndexed { idx, (label, taskType, notes) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                ) {
                                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (activeRoom != null && onRequestHousekeeping != null) {
                                OutlinedButton(
                                    onClick = { onRequestHousekeeping(taskType, notes) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("concierge_hk_request_$idx")
                                ) {
                                    Text("Request")
                                }
                            } else {
                                TextButton(
                                    onClick = { onAskConcierge("How do I request $label?") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Ask AI")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AttractionsTabContent(
    attractions: List<NearbyAttractionEntity>,
    onAskAboutAttraction: (NearbyAttractionEntity) -> Unit
) {
    if (attractions.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
            Text("No nearby attractions configured yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        items(attractions, key = { it.id }) { attr ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(attr.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        StatusPill(attr.category, PillTone.GOLD)
                    }
                    Text(
                        text = "${attr.distanceKm} km · ${attr.driveMinutes} min drive · ${attr.openingHours}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (attr.conciergeTip.isNotBlank()) {
                        Text(attr.conciergeTip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onAskAboutAttraction(attr) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("concierge_ask_attraction_${attr.id}")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ask Gemini Tips")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomServiceTabContent(
    dietaryTags: List<String>,
    selectedDiet: String,
    onSelectDiet: (String) -> Unit,
    items: List<MenuItemEvaluation>,
    canOrder: Boolean,
    onOrderClick: (MenuItemEvaluation) -> Unit,
    onPairClick: (MenuItemEvaluation) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            dietaryTags.forEach { tag ->
                FilterChip(
                    selected = selectedDiet == tag,
                    onClick = { onSelectDiet(tag) },
                    label = { Text(tag) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                Text("No available dishes match this filter.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 410.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(items, key = { it.item.id }) { eval ->
                val item = eval.item
                val dietTone = when (item.dietaryTag.lowercase()) {
                    "veg", "jain", "vegan" -> PillTone.EMERALD
                    else -> PillTone.CORAL
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (eval.allergyWarning != null) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(item.dietaryTag, dietTone)
                            if (eval.matchesGuestDiet) {
                                StatusPill("Matches diet", PillTone.EMERALD)
                            }
                            if (eval.allergyWarning != null) {
                                StatusPill(eval.allergyWarning, PillTone.CORAL)
                            }
                        }
                        if (item.description.isNotBlank()) {
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onPairClick(eval) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pair with AI")
                            }
                            if (canOrder) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = { onOrderClick(eval) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("concierge_order_item_${item.id}")
                                ) {
                                    Text("Order")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConciergeOrderConfirmDialog(
    evaluation: MenuItemEvaluation,
    rooms: List<RoomEntity>,
    preselectedRoom: RoomEntity?,
    preselectedGuest: GuestEntity?,
    onConfirm: (roomNumber: String, guestName: String, quantity: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val occupiedRooms = remember(rooms) { rooms.filter { it.status == "occupied" }.ifEmpty { rooms.take(4) } }
    var chosenRoom by remember(preselectedRoom, occupiedRooms) {
        mutableStateOf(preselectedRoom ?: occupiedRooms.firstOrNull())
    }
    var quantity by remember { mutableIntStateOf(1) }

    val subtotal = ConciergeAssistantHelper.computeOrderTotal(evaluation.item.price, quantity)
    val gst = remember(subtotal) { calculateDiningGst(subtotal) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Order to Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(evaluation.item.name, style = MaterialTheme.typography.titleMedium)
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
                                text = "${evaluation.allergyWarning} — please confirm with kitchen notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (occupiedRooms.isNotEmpty()) {
                    Text("Deliver to Room", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quantity", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (quantity > 1) quantity-- },
                            enabled = quantity > 1,
                            modifier = Modifier.testTag("concierge_order_qty_minus")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                        Text("$quantity", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
                        IconButton(
                            onClick = { if (quantity < 5) quantity++ },
                            enabled = quantity < 5,
                            modifier = Modifier.testTag("concierge_order_qty_plus")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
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
                    Text("Total (added to folio)", style = MaterialTheme.typography.labelLarge)
                    Text(formatInrExact(gst.totalWithTax), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val room = chosenRoom ?: return@Button
                    val guestName = room.activeGuestName
                        ?: preselectedGuest?.fullName
                        ?: "In-House Guest"
                    onConfirm(room.number, guestName, quantity)
                },
                enabled = chosenRoom != null,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("concierge_order_confirm_button")
            ) {
                Text("Send to Kitchen")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
