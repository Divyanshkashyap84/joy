package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AiEngineMode
import com.aistudio.aihotelos.data.ChatMessageEntity
import com.aistudio.aihotelos.data.ConciergeAssistantHelper
import com.aistudio.aihotelos.data.ConciergeGuideTab
import com.aistudio.aihotelos.data.ConciergeTopic
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.GemmaLoadState
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.GuestFolioHelper
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.LoyaltyRewardItem
import com.aistudio.aihotelos.data.LoyaltyVoucherEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PendingLocalOpsProposal
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.RoomServiceHelper
import com.aistudio.aihotelos.data.RoomServiceTab
import com.aistudio.aihotelos.data.SmartRoomControlEntity
import com.aistudio.aihotelos.data.SmartRoomControlHelper
import com.aistudio.aihotelos.ui.AiTaskState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.util.formatTimeShort

@Composable
fun AiManagerScreen(
    chatMode: String,
    messages: List<ChatMessageEntity>,
    rooms: List<RoomEntity>,
    conciergeRoomNumber: String?,
    chatState: AiTaskState,
    aiEngineMode: AiEngineMode,
    gemmaState: GemmaLoadState,
    pendingProposal: PendingLocalOpsProposal?,
    onModeChange: (String) -> Unit,
    onSelectConciergeRoom: (String?) -> Unit,
    onSelectEngineMode: (AiEngineMode) -> Unit,
    onImportGemmaModel: (Uri) -> Unit,
    onReloadGemmaModel: () -> Unit,
    onRemoveGemmaModel: () -> Unit,
    onConfirmOpsProposal: () -> Unit,
    onDismissOpsProposal: () -> Unit,
    onSendMessage: (String) -> Unit,
    onRetryLastMessage: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    propertyConfig: PropertyConfigEntity? = null,
    nearbyAttractions: List<NearbyAttractionEntity> = emptyList(),
    menuItems: List<MenuItemEntity> = emptyList(),
    guests: List<GuestEntity> = emptyList(),
    diningOrders: List<DiningOrderEntity> = emptyList(),
    reservations: List<ReservationEntity> = emptyList(),
    invoices: List<InvoiceEntity> = emptyList(),
    loyaltyVouchers: List<LoyaltyVoucherEntity> = emptyList(),
    smartRoomControls: List<SmartRoomControlEntity> = emptyList(),
    onPlaceRoomServiceOrder: ((roomNumber: String, guestName: String, summary: String, totalAmount: Double) -> Unit)? = null,
    onAdvanceDiningOrder: ((DiningOrderEntity) -> Unit)? = null,
    onRequestHousekeeping: ((roomNumber: String, taskType: String, notes: String) -> Unit)? = null,
    onMarkInvoicePaid: ((InvoiceEntity, String) -> Unit)? = null,
    onSettleGuestFolio: ((List<String>, String) -> Unit)? = null,
    onRedeemLoyaltyVoucher: ((guestId: String, reward: LoyaltyRewardItem) -> Unit)? = null,
    onMarkLoyaltyVoucherUsed: ((LoyaltyVoucherEntity) -> Unit)? = null,
    onUpdateSmartRoomControl: ((SmartRoomControlEntity, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }
    var showGemmaSetup by remember { mutableStateOf(false) }
    var selectedConciergeTopic by remember { mutableStateOf(ConciergeTopic.ALL) }
    var activeGuideTab by remember { mutableStateOf<ConciergeGuideTab?>(null) }
    var activeRoomServiceTab by remember { mutableStateOf<RoomServiceTab?>(null) }
    var showGuestFolioSheet by remember { mutableStateOf(false) }
    var showLoyaltySheet by remember { mutableStateOf(false) }
    var showSmartRoomSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val busy = chatState is AiTaskState.Loading || chatState is AiTaskState.Streaming

    val occupiedRooms = remember(rooms) { rooms.filter { it.status == "occupied" }.ifEmpty { rooms.take(6) } }
    val occupiedCount = rooms.count { it.status == "occupied" }
    val (activeConciergeRoom, activeConciergeGuest) = remember(conciergeRoomNumber, rooms, guests) {
        ConciergeAssistantHelper.resolveActiveGuest(conciergeRoomNumber, rooms, guests)
    }
    val activeRoomOrders = remember(diningOrders, conciergeRoomNumber) {
        RoomServiceHelper.activeOrdersForRoom(diningOrders, conciergeRoomNumber)
    }
    val activeFolioBalance = remember(activeConciergeRoom, activeConciergeGuest, invoices, reservations) {
        if (activeConciergeRoom != null) {
            GuestFolioHelper.buildGuestFolio(
                room = activeConciergeRoom,
                guest = activeConciergeGuest,
                invoices = invoices,
                reservations = reservations
            ).balanceDue
        } else {
            0.0
        }
    }
    val activeSmartTempLabel = remember(activeConciergeRoom, smartRoomControls) {
        activeConciergeRoom?.let { rm ->
            val ctrl = smartRoomControls.firstOrNull { it.roomNumber == rm.number }
                ?: SmartRoomControlHelper.defaultStateFor(rm.number)
            if (ctrl.hvacMode == "off") "AC Off" else SmartRoomControlHelper.formatTempC(ctrl.targetTempC)
        }
    }

    val managerPrompts = remember {
        listOf(
            "Summarize today's operations & priorities",
            "revenue",
            "arrivals",
            "housekeeping",
            "ota health",
            "Predict tomorrow's occupancy & RevPAR"
        )
    }
    val conciergePrompts = remember(selectedConciergeTopic, activeConciergeRoom, activeConciergeGuest, propertyConfig) {
        ConciergeAssistantHelper.promptsForTopic(
            topic = selectedConciergeTopic,
            room = activeConciergeRoom,
            guest = activeConciergeGuest,
            property = propertyConfig
        )
    }
    val suggestions = if (chatMode == "manager") managerPrompts else conciergePrompts

    LaunchedEffect(messages.size, chatState) {
        val totalItems = messages.size + if (busy || chatState is AiTaskState.Error) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Editorial top bar with Manager / Concierge toggle + Live grounding badge
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (chatMode == "manager") "OPERATIONS COPILOT" else "GUEST EXPERIENCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (chatMode == "manager") stringResource(R.string.ai_manager_title) else stringResource(R.string.ai_concierge_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusPill("$occupiedCount/${rooms.size} occ", PillTone.EMERALD)
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.ai_clear_chat),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModePill(
                        label = "AI Manager",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = chatMode == "manager",
                        onClick = { onModeChange("manager") },
                        modifier = Modifier.weight(1f).testTag("ai_mode_manager")
                    )
                    ModePill(
                        label = "Guest Concierge",
                        icon = Icons.Rounded.RoomService,
                        selected = chatMode == "concierge",
                        onClick = { onModeChange("concierge") },
                        modifier = Modifier.weight(1f).testTag("ai_mode_concierge")
                    )
                }

                // Engine selector & Gemma 3 270M Setup trigger (Manager mode only)
                if (chatMode == "manager") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        AiEngineMode.entries.forEach { mode ->
                            FilterChip(
                                selected = aiEngineMode == mode,
                                onClick = { onSelectEngineMode(mode) },
                                label = { Text(mode.shortLabel) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_engine_chip_${mode.name.lowercase()}")
                            )
                        }
                        val gemmaPillLabel = when (gemmaState) {
                            is GemmaLoadState.Ready -> "Gemma Ready"
                            is GemmaLoadState.Importing -> "Importing…"
                            is GemmaLoadState.Initializing -> "Loading…"
                            is GemmaLoadState.Error -> "Model Error"
                            is GemmaLoadState.NotInstalled -> "Model Setup"
                        }
                        FilterChip(
                            selected = gemmaState is GemmaLoadState.Ready,
                            onClick = { showGemmaSetup = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (gemmaState is GemmaLoadState.Ready) Icons.Rounded.Memory else Icons.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(gemmaPillLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_gemma_setup_chip")
                        )
                    }
                }

                // Live Gemini Concierge engine badge, room context picker & topic browser
                if (chatMode == "concierge") {
                    Spacer(modifier = Modifier.height(8.dp))
                    ConciergeEngineStrip(
                        aiEngineMode = aiEngineMode,
                        activeRoom = activeConciergeRoom,
                        activeGuest = activeConciergeGuest,
                        onOpenGuide = { tab -> activeGuideTab = tab }
                    )
                    if (occupiedRooms.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            Text("Guest Room:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilterChip(
                                selected = conciergeRoomNumber == null,
                                onClick = { onSelectConciergeRoom(null) },
                                label = { Text("General") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("concierge_room_general")
                            )
                            occupiedRooms.forEach { rm ->
                                FilterChip(
                                    selected = conciergeRoomNumber == rm.number,
                                    onClick = { onSelectConciergeRoom(rm.number) },
                                    label = { Text("Rm ${rm.number}${rm.activeGuestName?.let { " · ${it.substringBefore(' ')}" } ?: ""}") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("concierge_room_${rm.number}")
                                )
                            }
                        }
                    }
                    if (activeRoomOrders.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        ConciergeActiveOrderBanner(
                            activeOrder = activeRoomOrders.first(),
                            extraActiveCount = (activeRoomOrders.size - 1).coerceAtLeast(0),
                            onTrackClick = { activeRoomServiceTab = RoomServiceTab.ORDERS }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    ConciergeTopicStrip(
                        selectedTopic = selectedConciergeTopic,
                        activeOrderCount = activeRoomOrders.size,
                        folioBalanceDue = activeFolioBalance,
                        loyaltyPoints = activeConciergeGuest?.loyaltyPoints,
                        smartTempLabel = activeSmartTempLabel,
                        onSelectTopic = { selectedConciergeTopic = it },
                        onOpenGuide = { tab ->
                            if (tab == ConciergeGuideTab.ROOM_SERVICE) activeRoomServiceTab = RoomServiceTab.MENU
                            else activeGuideTab = tab
                        },
                        onOpenRoomService = { tab -> activeRoomServiceTab = tab },
                        onOpenFolio = { showGuestFolioSheet = true },
                        onOpenRewards = { showLoyaltySheet = true },
                        onOpenSmartRoom = { showSmartRoomSheet = true }
                    )
                }
            }
        }

        // Chat stream
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && chatState is AiTaskState.Idle) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (chatMode == "manager") Icons.Rounded.AutoAwesome else Icons.Rounded.RoomService,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (chatMode == "manager") "Grounded in Live Property Data" else "Personalized Stay Concierge",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (chatMode == "manager") {
                                "Ask Gemini about live occupancy, RevPAR, arrivals, turnovers, pricing moves, or VIP dietary prep."
                            } else {
                                "Select a guest room above to personalize dining allergies, loyalty greeting, Wi-Fi & heritage guides."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            suggestions.forEach { prompt ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                                    modifier = Modifier.fillMaxWidth().clickable { onSendMessage(prompt) }
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val detectedTopic = remember(msg.text, chatMode, isUser) {
                    if (chatMode == "concierge" && !isUser) ConciergeAssistantHelper.detectReplyTopic(msg.text) else null
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    ChatBubble(
                        isUser = isUser,
                        text = msg.text,
                        timeLabel = formatTimeShort(msg.createdAt),
                        copied = copiedMsgId == msg.id,
                        onCopy = if (!isUser) {
                            {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("AI Hotel OS Reply", msg.text))
                                copiedMsgId = msg.id
                            }
                        } else null,
                        onShare = if (!isUser) {
                            {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg.text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share AI Response"))
                            }
                        } else null
                    )
                    if (detectedTopic != null && !busy) {
                        ConciergeContextualActions(
                            topic = detectedTopic,
                            onOpenGuide = { tab ->
                                if (tab == ConciergeGuideTab.ROOM_SERVICE) activeRoomServiceTab = RoomServiceTab.MENU
                                else activeGuideTab = tab
                            },
                            onOpenRoomService = { tab -> activeRoomServiceTab = tab },
                            onQuickAsk = onSendMessage
                        )
                    }
                }
            }

            if (chatState is AiTaskState.Streaming) {
                item {
                    ChatBubble(isUser = false, text = "${chatState.partialText} ▌", timeLabel = "Streaming…", copied = false, onCopy = null, onShare = null)
                }
            } else if (chatState is AiTaskState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text("Consulting live hotel state…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (chatState is AiTaskState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(chatState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(
                                    onClick = onDismissError,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Dismiss") }
                                TextButton(
                                    onClick = onRetryLastMessage,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline safety confirmation card for mutating operations proposed by Local Ops / Gemma 3 270M
        if (chatMode == "manager" && pendingProposal != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("pending_ops_proposal_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pendingProposal.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(pendingProposal.sourceBadge, PillTone.GOLD)
                    }
                    Text(
                        text = pendingProposal.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatInlineBold(pendingProposal.impactLine),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Allowed roles: ${pendingProposal.requiredRoleSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissOpsProposal,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cancel_ops_proposal_button")
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onConfirmOpsProposal,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("confirm_ops_proposal_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Confirm & Execute")
                        }
                    }
                }
            }
        }

        // Persistent quick-prompt chips when chat has history
        if (messages.isNotEmpty() && !busy) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                suggestions.take(4).forEach { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendMessage(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            text = if (chatMode == "manager") stringResource(R.string.ai_manager_hint) else stringResource(R.string.ai_concierge_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.weight(1f).testTag("ai_chat_input")
                )
                FilledIconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !busy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(48.dp).testTag("ai_chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showGemmaSetup) {
        GemmaSetupSheet(
            engineMode = aiEngineMode,
            gemmaState = gemmaState,
            onSelectEngineMode = onSelectEngineMode,
            onImportModelUri = onImportGemmaModel,
            onReloadModel = onReloadGemmaModel,
            onRemoveModel = onRemoveGemmaModel,
            onTryCommand = onSendMessage,
            onDismiss = { showGemmaSetup = false }
        )
    }

    activeGuideTab?.let { tab ->
        ConciergeGuideSheet(
            initialTab = tab,
            propertyConfig = propertyConfig,
            nearbyAttractions = nearbyAttractions,
            menuItems = menuItems,
            rooms = rooms,
            activeRoom = activeConciergeRoom,
            activeGuest = activeConciergeGuest,
            onAskConcierge = onSendMessage,
            onPlaceRoomServiceOrder = onPlaceRoomServiceOrder,
            onRequestHousekeeping = onRequestHousekeeping,
            onDismiss = { activeGuideTab = null }
        )
    }

    activeRoomServiceTab?.let { rsTab ->
        RoomServiceSheet(
            initialTab = rsTab,
            menuItems = menuItems,
            diningOrders = diningOrders,
            rooms = rooms,
            activeRoom = activeConciergeRoom,
            activeGuest = activeConciergeGuest,
            onAskConcierge = onSendMessage,
            onPlaceOrder = onPlaceRoomServiceOrder,
            onAdvanceOrder = onAdvanceDiningOrder,
            onDismiss = { activeRoomServiceTab = null }
        )
    }

    if (showGuestFolioSheet) {
        GuestFolioSheet(
            propertyConfig = propertyConfig,
            rooms = rooms,
            guests = guests,
            invoices = invoices,
            reservations = reservations,
            preselectedRoom = activeConciergeRoom,
            preselectedGuest = activeConciergeGuest,
            onMarkInvoicePaid = onMarkInvoicePaid,
            onSettleFolio = onSettleGuestFolio,
            onDismiss = { showGuestFolioSheet = false }
        )
    }

    if (showLoyaltySheet) {
        LoyaltyRewardsSheet(
            propertyConfig = propertyConfig,
            guests = guests,
            vouchers = loyaltyVouchers,
            preselectedGuest = activeConciergeGuest,
            onRedeemVoucher = onRedeemLoyaltyVoucher,
            onMarkVoucherUsed = onMarkLoyaltyVoucherUsed,
            onDismiss = { showLoyaltySheet = false }
        )
    }

    if (showSmartRoomSheet) {
        SmartRoomControlSheet(
            rooms = rooms,
            controls = smartRoomControls,
            preselectedRoom = activeConciergeRoom,
            onUpdateControl = { ctrl, note -> onUpdateSmartRoomControl?.invoke(ctrl, note) },
            onDismiss = { showSmartRoomSheet = false }
        )
    }
}

@Composable
private fun ModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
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
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChatBubble(
    isUser: Boolean,
    text: String,
    timeLabel: String,
    copied: Boolean,
    onCopy: (() -> Unit)?,
    onShare: (() -> Unit)?
) {
    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 316.dp)
        ) {
            Text(
                text = formatInlineBold(text),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (copied) {
                Text(" · Copied", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (onCopy != null) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy reply", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onShare != null) {
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share reply", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun formatInlineBold(raw: String) = buildAnnotatedString {
    val parts = raw.split("**")
    parts.forEachIndexed { idx, chunk ->
        if (idx % 2 == 1) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(chunk) }
        } else {
            append(chunk)
        }
    }
}
