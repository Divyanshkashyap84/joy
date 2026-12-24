package com.aistudio.aihotelos.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.LoyaltyRewardItem
import com.aistudio.aihotelos.data.LoyaltyVoucherEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.ReservationFilter
import com.aistudio.aihotelos.data.ReservationTracker
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.EmptyStateCard
import com.aistudio.aihotelos.ui.components.GuestFlagsRow
import com.aistudio.aihotelos.ui.components.GuestLoyaltyBadge
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.shortDate
import com.aistudio.aihotelos.util.todayIso

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeskScreen(
    reservations: List<ReservationEntity>,
    guests: List<GuestEntity>,
    rooms: List<RoomEntity>,
    invoices: List<InvoiceEntity>,
    propertyConfig: PropertyConfigEntity?,
    initialTab: Int = 0,
    onCreateReservation: (GuestEntity, RoomEntity, String, String, Int, Int, String, String, Boolean) -> Unit,
    onUpdateReservationStatus: (ReservationEntity, String) -> Unit,
    onReassignReservationRoom: (ReservationEntity, RoomEntity) -> Unit,
    onExtendReservationStay: (ReservationEntity, Int) -> Unit = { _, _ -> },
    onSaveGuest: (GuestEntity) -> Unit,
    onDeleteGuest: (GuestEntity) -> Unit,
    onCreateManualInvoice: (String, String, Double, Int, String, Boolean) -> Unit,
    onMarkInvoicePaid: (InvoiceEntity, String) -> Unit,
    onRefundInvoice: (InvoiceEntity) -> Unit,
    onSettleGuestFolio: ((List<String>, String) -> Unit)? = null,
    loyaltyVouchers: List<LoyaltyVoucherEntity> = emptyList(),
    onRedeemLoyaltyVoucher: ((guestId: String, reward: LoyaltyRewardItem) -> Unit)? = null,
    onMarkLoyaltyVoucherUsed: ((LoyaltyVoucherEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val today = remember { todayIso() }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var search by remember { mutableStateOf("") }
    var selectedResFilter by remember { mutableStateOf(ReservationFilter.ALL) }
    var guestFilter by remember { mutableStateOf("all") }
    var invoiceFilter by remember { mutableStateOf("all") }
    var showBookingSheet by remember { mutableStateOf(false) }
    var bookingGuest by remember { mutableStateOf<GuestEntity?>(null) }
    var selectedReservationId by remember { mutableStateOf<String?>(null) }
    var pendingStatusAction by remember { mutableStateOf<Pair<ReservationEntity, String>?>(null) }
    var showGuestSheet by remember { mutableStateOf(false) }
    var editingGuest by remember { mutableStateOf<GuestEntity?>(null) }
    var showInvoiceSheet by remember { mutableStateOf(false) }
    var showGuestFolioSheet by remember { mutableStateOf(false) }
    var showLoyaltySheet by remember { mutableStateOf(false) }
    var loyaltyPreselectedGuest by remember { mutableStateOf<GuestEntity?>(null) }

    val tabs = listOf("Reservations", "Guests & CRM", "Billing & GST")

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("FRONT DESK & PMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text("Bookings & Guests", style = MaterialTheme.typography.headlineMedium)
                    }
                    when (selectedTab) {
                        0 -> Button(
                            onClick = { bookingGuest = null; showBookingSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("desk_new_booking_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Book")
                        }
                        1 -> Button(
                            onClick = { editingGuest = null; showGuestSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("desk_add_guest_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guest")
                        }
                        2 -> Button(
                            onClick = { showInvoiceSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("desk_add_invoice_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Invoice")
                        }
                    }
                }
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx; search = "" },
                            text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val resSummary = remember(reservations, today) {
                    ReservationTracker.summarize(reservations, today)
                }
                val filtered = remember(reservations, selectedResFilter, search, today) {
                    ReservationTracker.filterAndSort(reservations, selectedResFilter, search, today)
                }
                val visibleFilters = remember(resSummary, selectedResFilter) {
                    listOf(
                        ReservationFilter.ALL,
                        ReservationFilter.ARRIVALS,
                        ReservationFilter.DUE_OUT,
                        ReservationFilter.OVERDUE,
                        ReservationFilter.PENDING,
                        ReservationFilter.CONFIRMED,
                        ReservationFilter.IN_HOUSE,
                        ReservationFilter.DEPARTED,
                        ReservationFilter.NO_SHOW,
                        ReservationFilter.CANCELLED
                    ).filter { f ->
                        when (f) {
                            ReservationFilter.OVERDUE,
                            ReservationFilter.PENDING,
                            ReservationFilter.NO_SHOW -> resSummary.countFor(f) > 0 || selectedResFilter == f
                            else -> true
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ReservationStatusTrackerStrip(
                            summary = resSummary,
                            selectedFilter = selectedResFilter,
                            onSelectFilter = { selectedResFilter = it }
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search guest, room, type, source, or ref…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("reservations_search")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            visibleFilters.forEach { filter ->
                                val count = resSummary.countFor(filter)
                                FilterChip(
                                    selected = selectedResFilter == filter,
                                    onClick = { selectedResFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("res_filter_${filter.id}")
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "No matching reservations",
                                subtitle = "Try clearing filters or create a new room booking from the Desk."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { res ->
                            ReservationCard(
                                reservation = res,
                                todayIso = today,
                                onOpenDetail = { selectedReservationId = res.id },
                                onConfirmBooking = { onUpdateReservationStatus(res, "confirmed") },
                                onCheckIn = { onUpdateReservationStatus(res, "checked_in") },
                                onCheckOut = { onUpdateReservationStatus(res, "checked_out") },
                                onRequestCancel = { pendingStatusAction = res to "cancelled" }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            1 -> {
                val filteredGuests = guests.filter { g ->
                    val matchesTier = when (guestFilter) {
                        "vip" -> g.isVip
                        "platinum" -> g.loyaltyTier == "platinum"
                        "gold" -> g.loyaltyTier == "gold"
                        "corporate" -> g.companyName.isNotBlank()
                        "blocked" -> g.isBlacklisted
                        else -> true
                    }
                    val q = search.trim().lowercase()
                    val matchesSearch = q.isEmpty() ||
                        g.fullName.lowercase().contains(q) ||
                        g.companyName.lowercase().contains(q) ||
                        g.email.lowercase().contains(q) ||
                        g.phone.lowercase().contains(q) ||
                        g.loyaltyTier.lowercase().contains(q)
                    matchesTier && matchesSearch
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search guests, phone, email, or company…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("guests_search")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf(
                                "all" to "All (${guests.size})",
                                "vip" to "VIP (${guests.count { it.isVip }})",
                                "platinum" to "Platinum (${guests.count { it.loyaltyTier == "platinum" }})",
                                "gold" to "Gold (${guests.count { it.loyaltyTier == "gold" }})",
                                "corporate" to "Corporate (${guests.count { it.companyName.isNotBlank() }})",
                                "blocked" to "Blocked (${guests.count { it.isBlacklisted }})"
                            ).forEach { (key, label) ->
                                FilterChip(selected = guestFilter == key, onClick = { guestFilter = key }, label = { Text(label) })
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val activeVouchersCount = remember(loyaltyVouchers) {
                            loyaltyVouchers.count { it.status.equals("active", ignoreCase = true) }
                        }
                        OutlinedButton(
                            onClick = {
                                loyaltyPreselectedGuest = null
                                showLoyaltySheet = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("desk_open_loyalty_rewards_button")
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (activeVouchersCount > 0) "Loyalty Rewards & Vouchers ($activeVouchersCount active)"
                                else "Loyalty Rewards & Tier Perks"
                            )
                        }
                    }

                    if (filteredGuests.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Search,
                                title = "No matching guest profiles",
                                subtitle = "Adjust your search or add a new guest from the Desk."
                            )
                        }
                    } else {
                        items(filteredGuests, key = { it.id }) { guest ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingGuest = guest; showGuestSheet = true }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(guest.fullName, style = MaterialTheme.typography.titleMedium)
                                            if (guest.companyName.isNotBlank()) {
                                                Text(guest.companyName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        GuestLoyaltyBadge(guest.loyaltyTier)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    GuestFlagsRow(guest.isVip, guest.isBlacklisted, guest.companyName.isNotBlank())
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (guest.phone.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(guest.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text("${guest.staysCount} stays · ${guest.loyaltyPoints} pts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    if (guest.dietary.isNotBlank() || guest.allergies.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = listOfNotNull(
                                                guest.dietary.takeIf { it.isNotBlank() }?.let { "Diet: $it" },
                                                guest.allergies.takeIf { it.isNotBlank() }?.let { "Allergy: $it" }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            2 -> {
                var isDiningMode by remember { mutableStateOf(false) }
                var rateText by remember { mutableStateOf("6500") }
                var calcNights by remember { mutableIntStateOf(2) }
                val rateVal = rateText.toDoubleOrNull() ?: 0.0
                val calcResult = if (isDiningMode) calculateDiningGst(rateVal) else calculateHospitalityGst(rateVal, calcNights)

                val paidSum = invoices.filter { it.status == "paid" }.sumOf { it.totalAmount }
                val openSum = invoices.filter { it.status == "open" }.sumOf { it.totalAmount }
                val gstCollected = invoices.filter { it.status == "paid" }.sumOf { it.gstAmount }
                val filteredInvoices = invoices.filter { inv ->
                    val matchStatus = invoiceFilter == "all" || inv.status == invoiceFilter
                    val q = search.trim().lowercase()
                    val matchQ = q.isEmpty() || inv.guestName.lowercase().contains(q) || inv.invoiceNumber.lowercase().contains(q) || inv.description.lowercase().contains(q)
                    matchStatus && matchQ
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Ledger Summary Strip
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            LedgerMiniCard("Collected", formatInr(paidSum), PillTone.EMERALD, Modifier.weight(1f))
                            LedgerMiniCard("Open", formatInr(openSum), PillTone.AMBER, Modifier.weight(1f))
                            LedgerMiniCard("GST Paid", formatInr(gstCollected), PillTone.GOLD, Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showGuestFolioSheet = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("desk_open_guest_folio_button")
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Guest Folio & Digital Settlement")
                        }
                    }

                    // Expanded GST Calculator
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("GST Slab Calculator", style = MaterialTheme.typography.titleMedium)
                                    }
                                    StatusPill("${calcResult.taxRatePercent}% GST", PillTone.GOLD)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = !isDiningMode, onClick = { isDiningMode = false }, label = { Text("Room Stay (0/12/18%)") })
                                    FilterChip(selected = isDiningMode, onClick = { isDiningMode = true }, label = { Text("F&B Dining (5%)") })
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = rateText,
                                    onValueChange = { rateText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                    label = { Text(if (isDiningMode) "Food & Beverage Subtotal (₹)" else "Nightly Room Tariff (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Slider(
                                    value = rateVal.toFloat().coerceIn(500f, 18000f),
                                    onValueChange = { rateText = it.toInt().toString() },
                                    valueRange = 500f..18000f
                                )
                                if (!isDiningMode) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Nights:", style = MaterialTheme.typography.bodySmall)
                                        listOf(1, 2, 3, 5, 7).forEach { n ->
                                            FilterChip(selected = calcNights == n, onClick = { calcNights = n }, label = { Text("${n}N") })
                                        }
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("Base", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatInr(calcResult.baseAmount), style = MaterialTheme.typography.titleSmall)
                                    }
                                    Column {
                                        Text("CGST / SGST", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${formatInrExact(calcResult.cgstAmount)} each", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatInrExact(calcResult.totalWithTax), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search invoice #, guest, or item…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("all" to "All (${invoices.size})", "open" to "Open", "paid" to "Paid", "refunded" to "Refunded").forEach { (k, label) ->
                                FilterChip(selected = invoiceFilter == k, onClick = { invoiceFilter = k }, label = { Text(label) })
                            }
                        }
                    }

                    if (filteredInvoices.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Receipt,
                                title = "No invoices match",
                                subtitle = "Adjust filters or issue a manual charge invoice."
                            )
                        }
                    } else {
                        items(filteredInvoices, key = { it.id }) { inv ->
                            InvoiceCard(
                                inv = inv,
                                onPay = { method -> onMarkInvoicePaid(inv, method) },
                                onRefund = { onRefundInvoice(inv) },
                                onShare = {
                                    val receipt = com.aistudio.aihotelos.data.WhatsAppBotEngine.buildInvoiceWhatsAppMessage(
                                        propertyName = propertyConfig?.propertyName ?: "Horizon Grand Heritage Hotel",
                                        gstin = propertyConfig?.gstNumber.orEmpty(),
                                        invoice = inv
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, receipt)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share GST Invoice"))
                                }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }

    if (showBookingSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBookingSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            BookingDeskSheetContent(
                guests = guests,
                rooms = rooms.filter { it.status != "maintenance" && it.status != "out_of_service" },
                existingReservations = reservations,
                preselectedGuest = bookingGuest,
                onCancel = { showBookingSheet = false },
                onConfirm = { g, r, cIn, cOut, adults, children, source, notes, checkInNow ->
                    onCreateReservation(g, r, cIn, cOut, adults, children, source, notes, checkInNow)
                    showBookingSheet = false
                }
            )
        }
    }

    val activeRes = reservations.firstOrNull { it.id == selectedReservationId }
    if (activeRes != null) {
        val linkedInv = invoices.firstOrNull { it.reservationId == activeRes.id }
        ModalBottomSheet(
            onDismissRequest = { selectedReservationId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ReservationDetailSheet(
                reservation = activeRes,
                todayIso = today,
                availableRooms = rooms.filter { (it.status != "maintenance" && it.status != "out_of_service") || it.id == activeRes.roomId },
                existingReservations = reservations,
                linkedInvoice = linkedInv,
                onReassignRoom = { rm -> onReassignReservationRoom(activeRes, rm) },
                onExtendStay = { extraNights -> onExtendReservationStay(activeRes, extraNights) },
                onStatusChange = { st -> onUpdateReservationStatus(activeRes, st) },
                onRequestStatusConfirm = { st -> pendingStatusAction = activeRes to st },
                onShare = {
                    val slip = """
                        ${propertyConfig?.propertyName ?: "Horizon Grand Heritage Hotel"}
                        Reservation Slip: ${activeRes.reference}
                        Guest: ${activeRes.guestName}
                        Room: ${activeRes.roomNumber ?: "Assigned at check-in"} (${activeRes.roomType})
                        Dates: ${shortDate(activeRes.checkIn)} → ${shortDate(activeRes.checkOut)}
                        Total: ${formatInrExact(activeRes.totalWithTax)} (incl. ${activeRes.gstPercent}% GST)
                        Status: ${ReservationTracker.statusDisplayLabel(activeRes.status).uppercase()}
                    """.trimIndent()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, slip)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Reservation Slip"))
                },
                onClose = { selectedReservationId = null }
            )
        }
    }

    pendingStatusAction?.let { (res, targetStatus) ->
        ReservationStatusActionDialog(
            reservation = res,
            targetStatus = targetStatus,
            onDismiss = { pendingStatusAction = null },
            onConfirm = {
                onUpdateReservationStatus(res, targetStatus)
                pendingStatusAction = null
            }
        )
    }

    if (showGuestSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGuestSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            GuestFormSheetContent(
                existing = editingGuest,
                pastReservations = editingGuest?.let { g -> reservations.filter { it.guestId == g.id } }.orEmpty(),
                onBookAgain = { g ->
                    showGuestSheet = false
                    bookingGuest = g
                    showBookingSheet = true
                },
                onDelete = { g ->
                    onDeleteGuest(g)
                    showGuestSheet = false
                },
                onCancel = { showGuestSheet = false },
                onSave = { guest ->
                    onSaveGuest(guest)
                    showGuestSheet = false
                }
            )
        }
    }

    if (showInvoiceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInvoiceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ManualInvoiceSheetContent(
                guests = guests,
                onCancel = { showInvoiceSheet = false },
                onCreate = { gName, desc, base, gst, method, paid ->
                    onCreateManualInvoice(gName, desc, base, gst, method, paid)
                    showInvoiceSheet = false
                }
            )
        }
    }

    if (showGuestFolioSheet) {
        GuestFolioSheet(
            propertyConfig = propertyConfig,
            rooms = rooms,
            guests = guests,
            invoices = invoices,
            reservations = reservations,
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
            preselectedGuest = loyaltyPreselectedGuest,
            onRedeemVoucher = onRedeemLoyaltyVoucher,
            onMarkVoucherUsed = onMarkLoyaltyVoucherUsed,
            onDismiss = { showLoyaltySheet = false }
        )
    }
}

@Composable
private fun LedgerMiniCard(label: String, value: String, tone: PillTone, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusPill(label, tone)
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun InvoiceCard(
    inv: InvoiceEntity,
    onPay: (String) -> Unit,
    onRefund: () -> Unit,
    onShare: () -> Unit
) {
    var showPayMethods by remember { mutableStateOf(false) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(inv.guestName, style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(inv.status.replaceFirstChar { it.uppercase() }, roomStatusTone(inv.status))
                    IconButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share GST receipt", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(inv.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Base ${formatInr(inv.baseAmount)} + ${inv.gstPercent}% GST (${formatInrExact(inv.gstAmount)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(formatInrExact(inv.totalAmount), style = MaterialTheme.typography.titleMedium)
                }
                when (inv.status) {
                    "open" -> OutlinedButton(onClick = { showPayMethods = !showPayMethods }) {
                        Text(if (showPayMethods) "Close" else "Settle")
                    }
                    "paid" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(inv.paymentMethod.uppercase(), PillTone.NEUTRAL, Icons.Rounded.CheckCircle)
                        TextButton(onClick = onRefund) { Text("Refund", color = MaterialTheme.colorScheme.error) }
                    }
                    else -> StatusPill("Refunded", PillTone.AMBER)
                }
            }
            if (showPayMethods && inv.status == "open") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("upi" to "UPI", "card" to "Card", "cash" to "Cash", "bank_transfer" to "Bank").forEach { (k, label) ->
                        Button(
                            onClick = { onPay(k); showPayMethods = false },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: ReservationEntity,
    todayIso: String,
    onOpenDetail: () -> Unit,
    onConfirmBooking: () -> Unit,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit,
    onRequestCancel: () -> Unit
) {
    val urgency = ReservationTracker.urgencyBadgeLabel(reservation, todayIso)
    val urgencyTone = when {
        ReservationTracker.isOverdue(reservation, todayIso) -> PillTone.CORAL
        ReservationTracker.isDueOutToday(reservation, todayIso) -> PillTone.AMBER
        else -> PillTone.EMERALD
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (ReservationTracker.isOverdue(reservation, todayIso)) 1.5.dp else 1.dp,
            color = if (ReservationTracker.isOverdue(reservation, todayIso)) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reservation_card_${reservation.reference}")
            .clickable { onOpenDetail() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(reservation.guestName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${reservation.reference} · ${reservation.roomType} ${reservation.roomNumber?.let { "(#$it)" } ?: "(Unassigned)"} · ${reservation.adults}A${if (reservation.children > 0) " ${reservation.children}C" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    text = ReservationTracker.statusDisplayLabel(reservation.status),
                    tone = roomStatusTone(reservation.status)
                )
            }
            if (urgency != null) {
                Spacer(modifier = Modifier.height(6.dp))
                StatusPill(text = urgency, tone = urgencyTone)
            }
            Spacer(modifier = Modifier.height(8.dp))
            ReservationProgressStepper(status = reservation.status, compact = true)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${shortDate(reservation.checkIn)} → ${shortDate(reservation.checkOut)} (${nightsBetween(reservation.checkIn, reservation.checkOut)}N)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${formatInr(reservation.totalWithTax)} incl. ${reservation.gstPercent}% GST",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (reservation.status in ReservationTracker.activeStatuses) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (reservation.status) {
                        "pending" -> {
                            Button(
                                onClick = onConfirmBooking,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("res_confirm_${reservation.reference}")
                            ) { Text("Confirm") }
                            OutlinedButton(
                                onClick = onRequestCancel,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("res_cancel_${reservation.reference}")
                            ) { Text("Cancel") }
                        }
                        "confirmed" -> {
                            Button(
                                onClick = onCheckIn,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("res_checkin_${reservation.reference}")
                            ) { Text("Check In") }
                            OutlinedButton(
                                onClick = onRequestCancel,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("res_cancel_${reservation.reference}")
                            ) { Text("Cancel") }
                        }
                        "checked_in" -> {
                            Button(
                                onClick = onCheckOut,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("res_checkout_${reservation.reference}")
                            ) { Text("Check Out & Clean") }
                            OutlinedButton(
                                onClick = onOpenDetail,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Manage") }
                        }
                    }
                }
            }
        }
    }
}
