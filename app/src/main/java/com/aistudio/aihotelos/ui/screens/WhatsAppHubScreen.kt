package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.AiInsightEntity
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.WhatsAppBotEngine
import com.aistudio.aihotelos.data.WhatsAppChatMessage
import com.aistudio.aihotelos.data.WhatsAppConfig
import com.aistudio.aihotelos.data.WhatsAppHubState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DeepSidebarForest
import com.aistudio.aihotelos.util.formatTimeShort

internal val WhatsAppEmerald = Color(0xFF1B8A5A)
internal val WhatsAppBubbleOutLight = Color(0xFFDCF5E7)
internal val WhatsAppBubbleOutDark = Color(0xFF173D2D)

internal fun launchWhatsAppIntent(
    context: Context,
    phoneRaw: String,
    message: String,
    onLaunched: () -> Unit,
    onFallbackCopy: () -> Unit
) {
    val url = WhatsAppBotEngine.buildWhatsAppLaunchUrl(phoneRaw, message)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
        onLaunched()
    } catch (_: Exception) {
        copyToClipboard(context, "Hotel AI OS WhatsApp", message)
        onFallbackCopy()
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppHubScreen(
    state: WhatsAppHubState,
    isBusy: Boolean,
    activeRole: StaffRole,
    propertyConfig: PropertyConfigEntity?,
    rooms: List<RoomEntity>,
    reservations: List<ReservationEntity>,
    invoices: List<InvoiceEntity>,
    housekeepingTasks: List<HousekeepingTaskEntity>,
    maintenanceTickets: List<MaintenanceTicketEntity>,
    diningOrders: List<DiningOrderEntity>,
    channelState: ChannelManagerState,
    aiInsights: List<AiInsightEntity>,
    onSendBotMessage: (senderPhone: String, mode: String, text: String) -> Unit,
    onLogOutboundLaunch: (phone: String, label: String, message: String, tag: String) -> Unit,
    onClearHistory: () -> Unit,
    onSaveConfig: (WhatsAppConfig) -> Unit,
    onAddContact: (label: String, phone: String, role: StaffRole) -> Unit,
    onRemoveContact: (contactId: String) -> Unit,
    onToggleContactBriefing: (contactId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeContactsCount = remember(state.config.authorizedContacts) {
        state.config.authorizedContacts.count { it.active && it.phoneE164Digits.isNotBlank() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Branded WhatsApp Hub Header
        Surface(
            color = DeepSidebarForest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("whatsapp_back_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color(0xFFFCFBF4)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(WhatsAppEmerald, CircleShape)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "WhatsApp Business Hub",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFCFBF4),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "$activeContactsCount authorized # · ${if (state.config.hasMetaIdentifiers) "Webhook IDs set" else "wa.me live + sandbox bot"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5E2DA)
                            )
                        }
                    }
                    StatusPill(
                        text = if (state.config.hasMetaIdentifiers) "Meta Ready" else "Intent Live",
                        tone = PillTone.GOLD
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        Text(
                            "Outbound WhatsApp launches directly via wa.me. 24/7 automated inbound webhooks require a Meta Business Cloud API server.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE5ECE7)
                        )
                    }
                }
            }
        }

        // 3 Clean Tabs
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Chat Bot") },
                modifier = Modifier.testTag("whatsapp_tab_chat")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Quick Send") },
                modifier = Modifier.testTag("whatsapp_tab_send")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Setup") },
                modifier = Modifier.testTag("whatsapp_tab_setup")
            )
        }

        when (selectedTab) {
            0 -> WhatsAppChatTab(
                state = state,
                isBusy = isBusy,
                activeRole = activeRole,
                onSendBotMessage = onSendBotMessage,
                onLogOutboundLaunch = onLogOutboundLaunch,
                onClearHistory = onClearHistory
            )

            1 -> WhatsAppQuickSendTab(
                state = state,
                propertyConfig = propertyConfig,
                rooms = rooms,
                reservations = reservations,
                invoices = invoices,
                housekeepingTasks = housekeepingTasks,
                maintenanceTickets = maintenanceTickets,
                diningOrders = diningOrders,
                channelState = channelState,
                aiInsights = aiInsights,
                onLogOutboundLaunch = onLogOutboundLaunch
            )

            2 -> WhatsAppSetupTab(
                config = state.config,
                activeRole = activeRole,
                onSaveConfig = onSaveConfig,
                onAddContact = onAddContact,
                onRemoveContact = onRemoveContact,
                onToggleContactBriefing = onToggleContactBriefing
            )
        }
    }
}

@Composable
private fun WhatsAppChatTab(
    state: WhatsAppHubState,
    isBusy: Boolean,
    activeRole: StaffRole,
    onSendBotMessage: (String, String, String) -> Unit,
    onLogOutboundLaunch: (String, String, String, String) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("owner") }
    var senderPhone by remember {
        mutableStateOf(state.config.authorizedContacts.firstOrNull { it.active && it.phoneE164Digits.isNotBlank() }?.phoneE164Digits.orEmpty())
    }
    var draft by remember { mutableStateOf("") }
    var toastNote by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val ownerChips = listOf(
        "status", "revenue", "arrivals", "departures",
        "housekeeping", "maintenance", "ota", "insights", "rooms"
    )
    val guestChips = listOf(
        "availability", "menu", "wifi 101", "help"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Sender Identity & Privacy Mode Strip
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = mode == "owner",
                            onClick = { mode = "owner" },
                            label = { Text("Owner / Staff") },
                            leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("whatsapp_mode_owner")
                        )
                        FilterChip(
                            selected = mode == "guest",
                            onClick = { mode = "guest" },
                            label = { Text("Guest (Private)") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("whatsapp_mode_guest")
                        )
                    }
                    IconButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("whatsapp_clear_chat_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear WhatsApp chat log")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (mode == "owner") Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (mode == "owner") WhatsAppEmerald else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        if (mode == "owner") {
                            "Authorized mode (${activeRole.displayLabel}) · Full live KPIs, bookings & Gemini ops"
                        } else {
                            "Guest privacy isolation ON · Blocks revenue, GSTIN, other guests & internal ops"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                toastNote?.let { note ->
                    Text(note, style = MaterialTheme.typography.labelSmall, color = WhatsAppEmerald)
                }
            }
        }

        // Chat Transcript
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                WhatsAppMessageBubble(
                    message = msg,
                    onCopy = {
                        copyToClipboard(context, "WhatsApp Message", msg.text)
                        toastNote = "Copied message to clipboard"
                    },
                    onOpenInWhatsApp = {
                        val target = msg.senderPhone.ifBlank { senderPhone }
                        launchWhatsAppIntent(
                            context = context,
                            phoneRaw = target,
                            message = msg.text,
                            onLaunched = { onLogOutboundLaunch(target, msg.senderLabel, msg.text, "BOT_FORWARD") },
                            onFallbackCopy = { toastNote = "WhatsApp not installed — message copied to clipboard" }
                        )
                    }
                )
            }
            if (isBusy) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = WhatsAppEmerald)
                        Text("Processing WhatsApp command / Gemini AI...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Quick Command Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val chips = if (mode == "owner") ownerChips else guestChips
            chips.forEach { cmd ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    onClick = { onSendBotMessage(senderPhone, mode, cmd) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(cmd, style = MaterialTheme.typography.labelMedium, color = WhatsAppEmerald)
                    }
                }
            }
        }

        // Composer Row (Sender phone + message input)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = senderPhone,
                    onValueChange = { senderPhone = it },
                    label = { Text("Test Sender Number (with country code, e.g. 919876543210)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_sender_phone_input")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = {
                            Text(
                                if (mode == "owner") "Ask status, revenue, book Name 102 2026-12-26 2026-12-28..."
                                else "Ask availability, menu, or book..."
                            )
                        },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("whatsapp_chat_input")
                    )
                    IconButton(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isNotEmpty()) {
                                draft = ""
                                onSendBotMessage(senderPhone, mode, clean)
                            }
                        },
                        enabled = !isBusy && draft.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .background(WhatsAppEmerald, CircleShape)
                            .testTag("whatsapp_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send WhatsApp message", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsAppMessageBubble(
    message: WhatsAppChatMessage,
    onCopy: () -> Unit,
    onOpenInWhatsApp: () -> Unit
) {
    val isInbound = message.direction == "inbound"
    val bubbleColor = when {
        isInbound -> MaterialTheme.colorScheme.surface
        message.deliveryStatus == "Denied" -> MaterialTheme.colorScheme.errorContainer
        else -> WhatsAppBubbleOutLight
    }
    val textColor = when {
        isInbound -> MaterialTheme.colorScheme.onSurface
        message.deliveryStatus == "Denied" -> MaterialTheme.colorScheme.onErrorContainer
        else -> Color(0xFF10241A)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isInbound) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isInbound) 4.dp else 14.dp,
                bottomEnd = if (isInbound) 14.dp else 4.dp
            ),
            color = bubbleColor,
            border = if (isInbound) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)) else null,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        message.senderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isInbound) MaterialTheme.colorScheme.primary else Color(0xFF1B5E3E)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "${formatTimeShort(message.timestampMs)} · ${message.deliveryStatus}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor
                )
                if (!isInbound) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onOpenInWhatsApp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = WhatsAppEmerald)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelSmall, color = WhatsAppEmerald)
                        }
                        TextButton(
                            onClick = onCopy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = textColor.copy(alpha = 0.75f))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.75f))
                        }
                    }
                }
            }
        }
    }
}
