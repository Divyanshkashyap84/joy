package com.aistudio.aihotelos.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.EmptyStateCard
import com.aistudio.aihotelos.ui.components.GuestFlagsRow
import com.aistudio.aihotelos.ui.components.GuestLoyaltyBadge
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.shortDate
import com.aistudio.aihotelos.util.todayIso
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeskScreen(
    reservations: List<ReservationEntity>,
    guests: List<GuestEntity>,
    rooms: List<RoomEntity>,
    invoices: List<InvoiceEntity>,
    onCreateReservation: (GuestEntity, RoomEntity, String, String, Int, Int, String, String) -> Unit,
    onUpdateReservationStatus: (ReservationEntity, String) -> Unit,
    onSaveGuest: (GuestEntity) -> Unit,
    onMarkInvoicePaid: (InvoiceEntity, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var showBookingSheet by remember { mutableStateOf(false) }
    var showGuestSheet by remember { mutableStateOf(false) }
    var editingGuest by remember { mutableStateOf<GuestEntity?>(null) }

    val tabs = listOf("Reservations", "Guests & CRM", "Billing & GST")

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header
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
                    if (selectedTab == 0) {
                        Button(
                            onClick = { showBookingSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("desk_new_booking_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Book")
                        }
                    } else if (selectedTab == 1) {
                        Button(
                            onClick = { editingGuest = null; showGuestSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("desk_add_guest_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guest")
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
                val filtered = reservations.filter { r ->
                    val matchesFilter = statusFilter == "all" || r.status == statusFilter
                    val q = search.trim().lowercase()
                    val matchesSearch = q.isEmpty() ||
                        r.guestName.lowercase().contains(q) ||
                        r.reference.lowercase().contains(q) ||
                        (r.roomNumber?.contains(q) == true)
                    matchesFilter && matchesSearch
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
                            placeholder = { Text("Search guest, room, or ref…") },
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
                            listOf("all" to "All", "confirmed" to "Confirmed", "checked_in" to "In-House", "checked_out" to "Departed", "cancelled" to "Cancelled").forEach { (key, label) ->
                                FilterChip(
                                    selected = statusFilter == key,
                                    onClick = { statusFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "No matching reservations",
                                subtitle = "Try clearing filters or create a walk-in booking from the Desk."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { res ->
                            ReservationCard(
                                reservation = res,
                                onCheckIn = { onUpdateReservationStatus(res, "checked_in") },
                                onCheckOut = { onUpdateReservationStatus(res, "checked_out") },
                                onCancel = { onUpdateReservationStatus(res, "cancelled") }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            1 -> {
                val filteredGuests = guests.filter { g ->
                    val q = search.trim().lowercase()
                    q.isEmpty() || g.fullName.lowercase().contains(q) || g.companyName.lowercase().contains(q) || g.email.lowercase().contains(q)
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
                            placeholder = { Text("Search guests, email, or company…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("guests_search")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("VIP: ${guests.count { it.isVip }}", PillTone.GOLD)
                            StatusPill("Platinum: ${guests.count { it.loyaltyTier == "platinum" }}", PillTone.EMERALD)
                            StatusPill("Corporate: ${guests.count { it.companyName.isNotBlank() }}", PillTone.NEUTRAL)
                        }
                    }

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
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            2 -> {
                var calcRate by remember { mutableStateOf(6500f) }
                var calcNights by remember { mutableIntStateOf(2) }
                val calcResult = calculateHospitalityGst(calcRate.toDouble(), calcNights)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Indian Hospitality GST Slab Calculator (packages/shared/src/index.ts)
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("GST Hospitality Slab Calculator", style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "≤ ₹1,000 → 0% · ₹1,001–₹7,500 → 12% · > ₹7,500 → 18%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Nightly Tariff: ${formatInr(calcRate.toDouble())}", style = MaterialTheme.typography.titleSmall)
                                    StatusPill("${calcResult.taxRatePercent}% GST Slab", PillTone.GOLD)
                                }
                                Slider(
                                    value = calcRate,
                                    onValueChange = { calcRate = it },
                                    valueRange = 500f..18000f,
                                    steps = 34
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Nights:", style = MaterialTheme.typography.bodySmall)
                                    listOf(1, 2, 3, 5).forEach { n ->
                                        FilterChip(
                                            selected = calcNights == n,
                                            onClick = { calcNights = n },
                                            label = { Text("${n}N") }
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("Base (${calcNights}N)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatInr(calcResult.baseAmount), style = MaterialTheme.typography.titleSmall)
                                    }
                                    Column {
                                        Text("GST (${calcResult.taxRatePercent}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatInr(calcResult.taxAmount), style = MaterialTheme.typography.titleSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Total Payable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatInr(calcResult.totalWithTax), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Invoices & Folios", style = MaterialTheme.typography.titleMedium)
                    }

                    items(invoices, key = { it.id }) { inv ->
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
                                    StatusPill(inv.status.replaceFirstChar { it.uppercase() }, roomStatusTone(inv.status))
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(inv.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "Base ${formatInr(inv.baseAmount)} + ${inv.gstPercent}% GST (${formatInr(inv.gstAmount)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(formatInr(inv.totalAmount), style = MaterialTheme.typography.titleMedium)
                                    }
                                    if (inv.status == "open") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = { onMarkInvoicePaid(inv, "upi") },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("Pay UPI", style = MaterialTheme.typography.labelMedium)
                                            }
                                            Button(
                                                onClick = { onMarkInvoicePaid(inv, "card") },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("Card", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    } else {
                                        StatusPill(inv.paymentMethod.uppercase(), PillTone.NEUTRAL, Icons.Rounded.CheckCircle)
                                    }
                                }
                            }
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
                rooms = rooms.filter { it.status == "available" },
                onCancel = { showBookingSheet = false },
                onConfirm = { g, r, cIn, cOut, adults, source, notes ->
                    onCreateReservation(g, r, cIn, cOut, adults, 0, source, notes)
                    showBookingSheet = false
                }
            )
        }
    }

    if (showGuestSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGuestSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            GuestFormSheetContent(
                existing = editingGuest,
                onCancel = { showGuestSheet = false },
                onSave = { guest ->
                    onSaveGuest(guest)
                    showGuestSheet = false
                }
            )
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: ReservationEntity,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit,
    onCancel: () -> Unit
) {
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
                    Text(reservation.guestName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${reservation.reference} · ${reservation.roomType} ${reservation.roomNumber?.let { "(#$it)" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = reservation.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    tone = roomStatusTone(reservation.status)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
            if (reservation.status == "confirmed" || reservation.status == "checked_in") {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (reservation.status == "confirmed") {
                        Button(onClick = onCheckIn, modifier = Modifier.weight(1f)) {
                            Text("Check In")
                        }
                        OutlinedButton(onClick = onCancel) {
                            Text("Cancel")
                        }
                    } else if (reservation.status == "checked_in") {
                        Button(onClick = onCheckOut, modifier = Modifier.weight(1f)) {
                            Text("Check Out & Clean")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookingDeskSheetContent(
    guests: List<GuestEntity>,
    rooms: List<RoomEntity>,
    onCancel: () -> Unit,
    onConfirm: (GuestEntity, RoomEntity, String, String, Int, String, String) -> Unit
) {
    var selectedGuest by remember { mutableStateOf(guests.firstOrNull()) }
    var selectedRoom by remember { mutableStateOf(rooms.firstOrNull()) }
    var guestExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var nights by remember { mutableIntStateOf(2) }
    var adults by remember { mutableIntStateOf(2) }
    var source by remember { mutableStateOf("front_desk") }
    var notes by remember { mutableStateOf("") }

    val checkIn = todayIso()
    val checkOut = dayOffsetIso(nights.toLong())
    val gst = selectedRoom?.let { calculateHospitalityGst(it.nightlyRate, nights) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Booking Desk · Live Availability", style = MaterialTheme.typography.headlineMedium)

        if (rooms.isEmpty()) {
            Text("No available rooms right now. Check out or inspect a cleaning room first.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            return
        }

        ExposedDropdownMenuBox(expanded = guestExpanded, onExpandedChange = { guestExpanded = it }) {
            OutlinedTextField(
                value = selectedGuest?.fullName ?: "Select guest",
                onValueChange = {},
                readOnly = true,
                label = { Text("Guest") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = guestExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = guestExpanded, onDismissRequest = { guestExpanded = false }) {
                guests.forEach { g ->
                    DropdownMenuItem(
                        text = { Text("${g.fullName} (${g.loyaltyTier.replaceFirstChar { it.uppercase() }})") },
                        onClick = { selectedGuest = g; guestExpanded = false }
                    )
                }
            }
        }

        ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = it }) {
            OutlinedTextField(
                value = selectedRoom?.let { "Room ${it.number} · ${it.roomType} (${formatInr(it.nightlyRate)}/N)" } ?: "Select room",
                onValueChange = {},
                readOnly = true,
                label = { Text("Available Room") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                rooms.forEach { r ->
                    DropdownMenuItem(
                        text = { Text("Room ${r.number} · ${r.roomType} · ${formatInr(r.nightlyRate)}/N") },
                        onClick = { selectedRoom = r; roomExpanded = false }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Stay:", style = MaterialTheme.typography.titleSmall)
            listOf(1, 2, 3, 5).forEach { n ->
                FilterChip(selected = nights == n, onClick = { nights = n }, label = { Text("${n}N") })
            }
        }
        Text("Dates: ${shortDate(checkIn)} → ${shortDate(checkOut)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Source:", style = MaterialTheme.typography.titleSmall)
            listOf("front_desk" to "Desk", "walk_in" to "Walk-in", "phone" to "Phone").forEach { (k, label) ->
                FilterChip(selected = source == k, onClick = { source = k }, label = { Text(label) })
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Special requests / notes") },
            modifier = Modifier.fillMaxWidth()
        )

        if (gst != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Base ${formatInr(gst.baseAmount)}", style = MaterialTheme.typography.bodySmall)
                        Text("GST (${gst.taxRatePercent}%): ${formatInr(gst.taxAmount)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Total ${formatInr(gst.totalWithTax)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val g = selectedGuest
                    val r = selectedRoom
                    if (g != null && r != null) onConfirm(g, r, checkIn, checkOut, adults, source, notes)
                },
                enabled = selectedGuest != null && selectedRoom != null,
                modifier = Modifier.weight(1f).testTag("confirm_booking_button")
            ) {
                Text("Confirm")
            }
        }
    }
}

@Composable
private fun GuestFormSheetContent(
    existing: GuestEntity?,
    onCancel: () -> Unit,
    onSave: (GuestEntity) -> Unit
) {
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var company by remember { mutableStateOf(existing?.companyName ?: "") }
    var tier by remember { mutableStateOf(existing?.loyaltyTier ?: "standard") }
    var isVip by remember { mutableStateOf(existing?.isVip ?: false) }
    var dietary by remember { mutableStateOf(existing?.dietary ?: "") }
    var allergies by remember { mutableStateOf(existing?.allergies ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (existing == null) "Add Guest Profile" else "Edit ${existing.fullName}", style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company (optional)") }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("standard", "silver", "gold", "platinum").forEach { t ->
                FilterChip(
                    selected = tier == t,
                    onClick = { tier = t },
                    label = { Text(t.replaceFirstChar { it.uppercase() }) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("VIP Guest", style = MaterialTheme.typography.titleSmall)
            Switch(checked = isVip, onCheckedChange = { isVip = it })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dietary, onValueChange = { dietary = it }, label = { Text("Dietary") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = allergies, onValueChange = { allergies = it }, label = { Text("Allergies") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Internal Notes") }, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp, top = 4.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val saved = (existing ?: GuestEntity(id = UUID.randomUUID().toString(), fullName = fullName.trim()))
                        .copy(
                            fullName = fullName.trim(),
                            email = email.trim(),
                            phone = phone.trim(),
                            companyName = company.trim(),
                            loyaltyTier = tier,
                            isVip = isVip,
                            dietary = dietary.trim(),
                            allergies = allergies.trim(),
                            notes = notes.trim()
                        )
                    onSave(saved)
                },
                enabled = fullName.trim().length >= 2,
                modifier = Modifier.weight(1f).testTag("save_guest_button")
            ) {
                Text("Save Guest")
            }
        }
    }
}
