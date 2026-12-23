package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.aistudio.aihotelos.data.WhatsAppConfig
import com.aistudio.aihotelos.data.WhatsAppHubState
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr

@Composable
fun WhatsAppQuickSendTab(
    state: WhatsAppHubState,
    propertyConfig: PropertyConfigEntity?,
    rooms: List<RoomEntity>,
    reservations: List<ReservationEntity>,
    invoices: List<InvoiceEntity>,
    housekeepingTasks: List<HousekeepingTaskEntity>,
    maintenanceTickets: List<MaintenanceTicketEntity>,
    diningOrders: List<DiningOrderEntity>,
    channelState: ChannelManagerState,
    aiInsights: List<AiInsightEntity>,
    onLogOutboundLaunch: (phone: String, label: String, message: String, tag: String) -> Unit
) {
    val context = LocalContext.current
    val propName = propertyConfig?.propertyName ?: "Horizon Grand Heritage Hotel"
    val today = remember { dayOffsetIso(0) }

    val defaultOwnerPhone = remember(state.config.authorizedContacts) {
        state.config.authorizedContacts.firstOrNull { it.active && it.phoneE164Digits.isNotBlank() }?.phoneE164Digits.orEmpty()
    }
    var briefingPhone by remember(defaultOwnerPhone) { mutableStateOf(defaultOwnerPhone) }
    var guestPhone by remember { mutableStateOf("") }
    var customPhone by remember { mutableStateOf("") }
    var customBody by remember { mutableStateOf("") }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val briefingText = remember(
        propName, today, rooms, reservations, invoices,
        housekeepingTasks, maintenanceTickets, diningOrders, channelState, aiInsights
    ) {
        WhatsAppBotEngine.buildOwnerDailyBriefing(
            propName, today, rooms, reservations, invoices,
            housekeepingTasks, maintenanceTickets, diningOrders, channelState, aiInsights
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        statusFeedback?.let { note ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WhatsAppBubbleOutLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF10241A),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 1. Owner Daily Executive Briefing
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Owner Executive Briefing", style = MaterialTheme.typography.titleMedium)
                        StatusPill("Live DB", PillTone.EMERALD)
                    }
                    OutlinedTextField(
                        value = briefingPhone,
                        onValueChange = { briefingPhone = it },
                        label = { Text("Owner WhatsApp # (e.g. 919876543210)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("whatsapp_briefing_phone")
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            briefingText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                launchWhatsAppIntent(
                                    context = context,
                                    phoneRaw = briefingPhone,
                                    message = briefingText,
                                    onLaunched = {
                                        onLogOutboundLaunch(briefingPhone, "Owner Briefing", briefingText, "OWNER_BRIEFING")
                                        statusFeedback = "Opened WhatsApp with live Owner Briefing."
                                    },
                                    onFallbackCopy = { statusFeedback = "WhatsApp app unavailable — briefing copied to clipboard." }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("whatsapp_send_briefing_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Briefing")
                        }
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Daily Briefing", briefingText)
                                statusFeedback = "Daily briefing copied to clipboard."
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy briefing", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 2. Guest Booking Confirmations
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Booking Confirmations", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = guestPhone,
                    onValueChange = { guestPhone = it },
                    label = { Text("Recipient WhatsApp # (leave blank to pick inside WhatsApp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_guest_target_phone")
                )
            }
        }
        items(reservations.take(5), key = { it.id }) { res ->
            val msg = remember(res, propertyConfig) {
                WhatsAppBotEngine.buildBookingConfirmationMessage(
                    propertyName = propName,
                    reservation = res,
                    checkInTime = propertyConfig?.checkInTime ?: "14:00",
                    checkOutTime = propertyConfig?.checkOutTime ?: "11:00",
                    wifiSsid = propertyConfig?.wifiSsid.orEmpty()
                )
            }
            QuickTemplateRowCard(
                title = "${res.guestName} · Rm ${res.roomNumber ?: "TBA"}",
                subtitle = "${res.reference} · ${res.checkIn} to ${res.checkOut} · ${formatInr(res.totalWithTax)}",
                badge = res.status.replace('_', ' '),
                onSend = {
                    launchWhatsAppIntent(
                        context = context,
                        phoneRaw = guestPhone,
                        message = msg,
                        onLaunched = {
                            onLogOutboundLaunch(guestPhone, res.guestName, msg, "BOOKING_CONFIRM")
                            statusFeedback = "Opened WhatsApp confirmation for ${res.reference}."
                        },
                        onFallbackCopy = { statusFeedback = "Copied booking confirmation for ${res.reference}." }
                    )
                }
            )
        }

        // 3. GST Tax Invoices
        item {
            Text("GST Tax Invoices", style = MaterialTheme.typography.titleMedium)
        }
        items(invoices.take(5), key = { it.id }) { inv ->
            val msg = remember(inv, propertyConfig) {
                WhatsAppBotEngine.buildInvoiceWhatsAppMessage(
                    propertyName = propName,
                    gstin = propertyConfig?.gstNumber.orEmpty(),
                    invoice = inv
                )
            }
            QuickTemplateRowCard(
                title = "${inv.invoiceNumber} · ${inv.guestName}",
                subtitle = "${inv.description} · ${formatInr(inv.totalAmount)}",
                badge = inv.status,
                onSend = {
                    launchWhatsAppIntent(
                        context = context,
                        phoneRaw = guestPhone,
                        message = msg,
                        onLaunched = {
                            onLogOutboundLaunch(guestPhone, inv.guestName, msg, "INVOICE_SHARE")
                            statusFeedback = "Opened WhatsApp with invoice ${inv.invoiceNumber}."
                        },
                        onFallbackCopy = { statusFeedback = "Copied invoice ${inv.invoiceNumber} to clipboard." }
                    )
                }
            )
        }

        // 4. Custom WhatsApp Dispatch
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom Message Dispatch", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = customPhone,
                        onValueChange = { customPhone = it },
                        label = { Text("Phone # with country code (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customBody,
                        onValueChange = { customBody = it },
                        label = { Text("Message text") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val clean = customBody.trim()
                            if (clean.isNotEmpty()) {
                                launchWhatsAppIntent(
                                    context = context,
                                    phoneRaw = customPhone,
                                    message = clean,
                                    onLaunched = {
                                        onLogOutboundLaunch(customPhone, "Custom Contact", clean, "CUSTOM_SEND")
                                        statusFeedback = "Opened WhatsApp composer."
                                    },
                                    onFallbackCopy = { statusFeedback = "Message copied to clipboard." }
                                )
                            }
                        },
                        enabled = customBody.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open in WhatsApp")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickTemplateRowCard(
    title: String,
    subtitle: String,
    badge: String,
    onSend: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    StatusPill(badge, PillTone.NEUTRAL)
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onSend,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Send via WhatsApp", modifier = Modifier.size(16.dp), tint = WhatsAppEmerald)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Send", color = WhatsAppEmerald)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppSetupTab(
    config: WhatsAppConfig,
    activeRole: StaffRole,
    onSaveConfig: (WhatsAppConfig) -> Unit,
    onAddContact: (label: String, phone: String, role: StaffRole) -> Unit,
    onRemoveContact: (contactId: String) -> Unit,
    onToggleContactBriefing: (contactId: String) -> Unit
) {
    var businessName by remember(config.businessDisplayName) { mutableStateOf(config.businessDisplayName) }
    var businessPhone by remember(config.businessPhoneDigits) { mutableStateOf(config.businessPhoneDigits) }
    var phoneNumberId by remember(config.phoneNumberId) { mutableStateOf(config.phoneNumberId) }
    var wabaId by remember(config.wabaId) { mutableStateOf(config.wabaId) }
    var webhookUrl by remember(config.webhookEndpointUrl) { mutableStateOf(config.webhookEndpointUrl) }
    var guestAutoReply by remember(config.guestAutoReplyEnabled) { mutableStateOf(config.guestAutoReplyEnabled) }
    var notifyNewBooking by remember(config.notifyNewBooking) { mutableStateOf(config.notifyNewBooking) }
    var notifyCheckInOut by remember(config.notifyCheckInOut) { mutableStateOf(config.notifyCheckInOut) }
    var notifyOtaAlerts by remember(config.notifyOtaAlerts) { mutableStateOf(config.notifyOtaAlerts) }
    var notifyBriefing by remember(config.notifyDailyBriefing) { mutableStateOf(config.notifyDailyBriefing) }

    var newLabel by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf(StaffRole.HOTEL_OWNER) }
    var roleMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Security Banner
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Meta Cloud API Architecture Note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Access tokens and webhook verify secrets are NEVER stored inside the Android app. Host the Meta webhook on your HTTPS server, then enter your public identifiers below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Authorized Owner / Staff Numbers
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Authorized Owner & Staff Numbers", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Only active numbers listed here can run owner/staff queries, bookings, and room ops commands via WhatsApp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    config.authorizedContacts.forEach { contact ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${if (contact.phoneE164Digits.isNotBlank()) "+${contact.phoneE164Digits}" else "No number set"} · ${contact.role.displayLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleContactBriefing(contact.id) }) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = "Toggle daily briefings",
                                        tint = if (contact.receiveBriefings) WhatsAppEmerald else MaterialTheme.colorScheme.outline
                                    )
                                }
                                IconButton(onClick = { onRemoveContact(contact.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove contact")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Label (e.g. Owner Mobile)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("whatsapp_add_label")
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("WhatsApp # with country code (e.g. 919876543210)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("whatsapp_add_phone")
                    )
                    ExposedDropdownMenuBox(
                        expanded = roleMenuExpanded,
                        onExpandedChange = { roleMenuExpanded = !roleMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = newRole.displayLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Authorized Role") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        )
                        ExposedDropdownMenu(
                            expanded = roleMenuExpanded,
                            onDismissRequest = { roleMenuExpanded = false }
                        ) {
                            StaffRole.entries.forEach { role ->
                                DropdownMenuItem(
                                    text = { Text(role.displayLabel) },
                                    onClick = {
                                        newRole = role
                                        roleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (newLabel.isNotBlank() && WhatsAppBotEngine.isValidPhoneDigits(newPhone)) {
                                onAddContact(newLabel, newPhone, newRole)
                                newLabel = ""
                                newPhone = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppEmerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("whatsapp_add_contact_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Authorize Number")
                    }
                }
            }
        }

        // Meta Business Identifiers & Automation Rules
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business Identifiers & Alerts", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("WhatsApp Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = businessPhone,
                        onValueChange = { businessPhone = it },
                        label = { Text("Hotel WhatsApp Business # (digits)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phoneNumberId,
                        onValueChange = { phoneNumberId = it },
                        label = { Text("Meta Phone Number ID (public identifier)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = wabaId,
                        onValueChange = { wabaId = it },
                        label = { Text("WhatsApp Business Account ID (WABA ID)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = webhookUrl,
                        onValueChange = { webhookUrl = it },
                        label = { Text("HTTPS Webhook Endpoint URL (backend server)") },
                        placeholder = { Text("https://api.yourhotel.com/webhooks/whatsapp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ToggleRow("Guest auto-reply (concierge & availability)", guestAutoReply) { guestAutoReply = it }
                    ToggleRow("Notify owner on new WhatsApp bookings", notifyNewBooking) { notifyNewBooking = it }
                    ToggleRow("Notify on check-in / check-out", notifyCheckInOut) { notifyCheckInOut = it }
                    ToggleRow("Notify on OTA sync / auth alerts", notifyOtaAlerts) { notifyOtaAlerts = it }
                    ToggleRow("Daily executive briefing (${config.briefingTimeLabel})", notifyBriefing) { notifyBriefing = it }

                    Button(
                        onClick = {
                            onSaveConfig(
                                config.copy(
                                    businessDisplayName = businessName,
                                    businessPhoneDigits = businessPhone,
                                    phoneNumberId = phoneNumberId,
                                    wabaId = wabaId,
                                    webhookEndpointUrl = webhookUrl,
                                    guestAutoReplyEnabled = guestAutoReply,
                                    notifyNewBooking = notifyNewBooking,
                                    notifyCheckInOut = notifyCheckInOut,
                                    notifyOtaAlerts = notifyOtaAlerts,
                                    notifyDailyBriefing = notifyBriefing
                                )
                            )
                        },
                        enabled = activeRole == StaffRole.SUPER_ADMIN || activeRole == StaffRole.HOTEL_OWNER || activeRole == StaffRole.GENERAL_MANAGER,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("whatsapp_save_config_btn")
                    ) {
                        Text("Save WhatsApp Settings")
                    }
                    if (activeRole != StaffRole.SUPER_ADMIN && activeRole != StaffRole.HOTEL_OWNER && activeRole != StaffRole.GENERAL_MANAGER) {
                        Text(
                            "Sign in as Super Admin, Hotel Owner, or General Manager to edit WhatsApp settings.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
