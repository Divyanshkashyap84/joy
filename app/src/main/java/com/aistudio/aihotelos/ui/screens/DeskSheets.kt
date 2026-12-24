package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.ReservationTracker
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.GuestFlagsRow
import com.aistudio.aihotelos.ui.components.GuestLoyaltyBadge
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.util.addDaysIso
import com.aistudio.aihotelos.util.calculateHospitalityGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.nextLoyaltyThreshold
import com.aistudio.aihotelos.util.nightsBetween
import com.aistudio.aihotelos.util.shortDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookingDeskSheetContent(
    guests: List<GuestEntity>,
    rooms: List<RoomEntity>,
    existingReservations: List<ReservationEntity> = emptyList(),
    preselectedGuest: GuestEntity? = null,
    onCancel: () -> Unit,
    onConfirm: (GuestEntity, RoomEntity, String, String, Int, Int, String, String, Boolean) -> Unit
) {
    var selectedGuest by remember(preselectedGuest) { mutableStateOf(preselectedGuest ?: guests.firstOrNull()) }
    var guestExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var checkInOffset by remember { mutableIntStateOf(0) }
    var nights by remember { mutableIntStateOf(2) }
    var adults by remember { mutableIntStateOf(2) }
    var children by remember { mutableIntStateOf(0) }
    var source by remember { mutableStateOf("front_desk") }
    var notes by remember { mutableStateOf("") }
    var checkInNow by remember { mutableStateOf(true) }

    val checkIn = dayOffsetIso(checkInOffset.toLong())
    val checkOut = addDaysIso(checkIn, nights.toLong())

    val roomConflicts = remember(rooms, existingReservations, checkIn, checkOut) {
        rooms.associate { rm ->
            rm.id to ReservationTracker.findOverlapping(existingReservations, rm.id, checkIn, checkOut)
        }
    }
    var selectedRoom by remember {
        mutableStateOf(rooms.firstOrNull { roomConflicts[it.id] == null && it.status == "available" } ?: rooms.firstOrNull())
    }
    val selectedConflict = selectedRoom?.let { roomConflicts[it.id] }
    val canImmediateCheckIn = checkInOffset == 0 && selectedRoom?.status == "available"

    val maxCap = (selectedRoom?.capacity ?: 2).coerceAtLeast(1)
    if (adults > maxCap) adults = maxCap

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
            Text(
                "No available rooms right now. Check out or inspect a cleaning room first.",
                color = MaterialTheme.colorScheme.error
            )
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
                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = guestExpanded, onDismissRequest = { guestExpanded = false }) {
                guests.forEach { g ->
                    DropdownMenuItem(
                        text = {
                            val flag = if (g.isBlacklisted) " · BLOCKED" else if (g.isVip) " · VIP" else ""
                            Text("${g.fullName} (${g.loyaltyTier.replaceFirstChar { it.uppercase() }}$flag)")
                        },
                        onClick = { selectedGuest = g; guestExpanded = false }
                    )
                }
            }
        }

        if (selectedGuest?.isBlacklisted == true) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                    Text(
                        "Warning: This guest is marked Blocked. Confirm authorization before booking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = it }) {
            OutlinedTextField(
                value = selectedRoom?.let { "Rm ${it.number} · ${it.roomType} (Max ${it.capacity}) · ${formatInr(it.nightlyRate)}/N" } ?: "Select room",
                onValueChange = {},
                readOnly = true,
                label = { Text("Room (Live Date Availability)") },
                isError = selectedConflict != null,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                rooms.forEach { r ->
                    val conflict = roomConflicts[r.id]
                    val stateTag = when {
                        conflict != null -> " · Booked (${conflict.reference})"
                        r.status == "occupied" -> " · Occupied today"
                        r.status == "cleaning" -> " · Cleaning"
                        else -> " · Ready"
                    }
                    DropdownMenuItem(
                        text = { Text("Rm ${r.number} · ${r.roomType} · ${formatInr(r.nightlyRate)}/N$stateTag") },
                        enabled = conflict == null,
                        onClick = {
                            selectedRoom = r
                            if (adults > r.capacity) adults = r.capacity
                            roomExpanded = false
                        }
                    )
                }
            }
        }

        if (selectedConflict != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                    Text(
                        "Date conflict: Room ${selectedRoom?.number} is booked by ${selectedConflict.guestName} (${selectedConflict.reference}: ${shortDate(selectedConflict.checkIn)} → ${shortDate(selectedConflict.checkOut)}). Pick another room or shift dates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Text("Check-in Date", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(0 to "Today", 1 to "Tomorrow", 2 to "+2d", 4 to "+4d", 7 to "+7d").forEach { (off, label) ->
                FilterChip(
                    selected = checkInOffset == off,
                    onClick = { checkInOffset = off },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("Length of Stay", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(1, 2, 3, 4, 5, 7).forEach { n ->
                FilterChip(
                    selected = nights == n,
                    onClick = { nights = n },
                    label = { Text("${n}N") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (canImmediateCheckIn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = checkInNow,
                    onClick = { checkInNow = true },
                    label = { Text("Check-In Now") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("booking_mode_checkin_now")
                )
                FilterChip(
                    selected = !checkInNow,
                    onClick = { checkInNow = false },
                    label = { Text("Hold as Confirmed") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("booking_mode_hold_confirmed")
                )
            }
        }
        val arrivalModeText = when {
            canImmediateCheckIn && checkInNow -> "Immediate check-in (marks room occupied)"
            checkInOffset == 0 && selectedRoom?.status != "available" -> "Held as Confirmed (room is ${selectedRoom?.status ?: "busy"})"
            else -> "Confirmed arrival"
        }
        Text(
            "Dates: ${shortDate(checkIn)} → ${shortDate(checkOut)} · $arrivalModeText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Adults & Children Steppers
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepperBox(
                label = "Adults (max $maxCap)",
                value = adults,
                onDec = { if (adults > 1) adults-- },
                onInc = { if (adults < maxCap) adults++ },
                modifier = Modifier.weight(1f)
            )
            StepperBox(
                label = "Children",
                value = children,
                onDec = { if (children > 0) children-- },
                onInc = { if (children < 4) children++ },
                modifier = Modifier.weight(1f)
            )
        }

        Text("Booking Source", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                "front_desk" to "Desk",
                "walk_in" to "Walk-in",
                "phone" to "Phone",
                "direct_web" to "Direct Web",
                "ota_booking" to "OTA"
            ).forEach { (k, label) ->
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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Room Tariff ($nights × ${formatInr(gst.nightlyRate)})", style = MaterialTheme.typography.bodySmall)
                        Text(formatInr(gst.baseAmount), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CGST (${gst.taxRatePercent / 2}%) + SGST (${gst.taxRatePercent / 2}%)", style = MaterialTheme.typography.bodySmall)
                        Text(formatInrExact(gst.taxAmount), style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Payable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(formatInrExact(gst.totalWithTax), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
            Button(
                onClick = {
                    val g = selectedGuest
                    val r = selectedRoom
                    if (g != null && r != null) {
                        onConfirm(g, r, checkIn, checkOut, adults, children, source, notes.trim(), canImmediateCheckIn && checkInNow)
                    }
                },
                enabled = selectedGuest != null && selectedRoom != null && selectedConflict == null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("confirm_booking_button")
            ) {
                Text(if (canImmediateCheckIn && checkInNow) "Book & Check In" else "Confirm Booking")
            }
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onDec) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
                }
                Text("$value", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onInc) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun ReservationDetailSheet(
    reservation: ReservationEntity,
    todayIso: String,
    availableRooms: List<RoomEntity>,
    existingReservations: List<ReservationEntity> = emptyList(),
    linkedInvoice: InvoiceEntity?,
    onReassignRoom: (RoomEntity) -> Unit,
    onExtendStay: (Int) -> Unit = {},
    onStatusChange: (String) -> Unit,
    onRequestStatusConfirm: (String) -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit
) {
    var showRoomPicker by remember { mutableStateOf(false) }
    var showExtendPicker by remember { mutableStateOf(false) }
    val nights = nightsBetween(reservation.checkIn, reservation.checkOut)
    val urgency = ReservationTracker.urgencyBadgeLabel(reservation, todayIso)
    val isActive = reservation.status in ReservationTracker.activeStatuses

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(reservation.reference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text(reservation.guestName, style = MaterialTheme.typography.headlineMedium)
            }
            StatusPill(
                ReservationTracker.statusDisplayLabel(reservation.status),
                roomStatusTone(reservation.status)
            )
        }

        if (urgency != null) {
            val tone = when {
                ReservationTracker.isOverdue(reservation, todayIso) -> PillTone.CORAL
                ReservationTracker.isDueOutToday(reservation, todayIso) -> PillTone.AMBER
                else -> PillTone.EMERALD
            }
            StatusPill(urgency, tone)
        }

        ReservationProgressStepper(status = reservation.status, compact = false)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailRow("Room", "${reservation.roomNumber ?: "Unassigned"} · ${reservation.roomType}")
                DetailRow("Stay", "${shortDate(reservation.checkIn)} → ${shortDate(reservation.checkOut)} ($nights Night${if (nights > 1) "s" else ""})")
                DetailRow("Guests", "${reservation.adults} Adult${if (reservation.adults > 1) "s" else ""}${if (reservation.children > 0) ", ${reservation.children} Child" else ""}")
                DetailRow("Channel", reservation.source.replace('_', ' ').replaceFirstChar { it.uppercase() })
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DetailRow("Base Tariff", formatInr(reservation.totalBase))
                DetailRow("GST (${reservation.gstPercent}%)", formatInrExact(reservation.gstAmount))
                DetailRow("Total", formatInrExact(reservation.totalWithTax), bold = true)
            }
        }

        if (reservation.notes.isNotBlank()) {
            Text("Notes: ${reservation.notes}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (linkedInvoice != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(linkedInvoice.invoiceNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Folio · ${formatInrExact(linkedInvoice.totalAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(linkedInvoice.status.replaceFirstChar { it.uppercase() }, roomStatusTone(linkedInvoice.status))
                }
            }
        }

        if (isActive) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showExtendPicker = !showExtendPicker; if (showExtendPicker) showRoomPicker = false },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("res_detail_extend_toggle")
                ) {
                    Text(if (showExtendPicker) "Hide Extend" else "Extend Stay")
                }
                if (availableRooms.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showRoomPicker = !showRoomPicker; if (showRoomPicker) showExtendPicker = false },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("res_detail_move_toggle")
                    ) {
                        Text(if (showRoomPicker) "Hide Move" else "Move Room")
                    }
                }
            }

            if (showExtendPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Add extra nights (updates folio & GST in Room)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(1, 2, 3).forEach { extra ->
                            val newCheckOut = addDaysIso(reservation.checkOut, extra.toLong())
                            val conflict = reservation.roomId?.let { rid ->
                                ReservationTracker.findOverlapping(
                                    existingReservations,
                                    rid,
                                    reservation.checkIn,
                                    newCheckOut,
                                    excludeReservationId = reservation.id
                                )
                            }
                            FilterChip(
                                selected = false,
                                enabled = conflict == null,
                                onClick = {
                                    onExtendStay(extra)
                                    showExtendPicker = false
                                },
                                label = {
                                    Text(if (conflict != null) "+${extra}N (Booked)" else "+${extra}N → ${shortDate(newCheckOut)}")
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("res_extend_${extra}n")
                            )
                        }
                    }
                }
            }

            if (showRoomPicker) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    availableRooms.forEach { rm ->
                        val isCurrent = rm.id == reservation.roomId
                        val conflict = if (isCurrent) null else ReservationTracker.findOverlapping(
                            existingReservations,
                            rm.id,
                            reservation.checkIn,
                            reservation.checkOut,
                            excludeReservationId = reservation.id
                        )
                        val busyNow = !isCurrent && rm.status == "occupied"
                        FilterChip(
                            selected = isCurrent,
                            enabled = conflict == null && !busyNow,
                            onClick = {
                                if (!isCurrent) onReassignRoom(rm)
                                showRoomPicker = false
                            },
                            label = {
                                val tag = when {
                                    isCurrent -> " (Current)"
                                    conflict != null -> " (Conflict)"
                                    busyNow -> " (Occupied)"
                                    else -> ""
                                }
                                Text("Rm ${rm.number} · ${formatInr(rm.nightlyRate)}$tag")
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        when (reservation.status) {
            "pending" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onStatusChange("confirmed") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_confirm_button")
                    ) { Text("Confirm Booking") }
                    OutlinedButton(
                        onClick = { onRequestStatusConfirm("no_show") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("detail_noshow_button")
                    ) { Text("No-Show") }
                }
                TextButton(
                    onClick = { onRequestStatusConfirm("cancelled") },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("detail_cancel_button")
                ) { Text("Cancel Reservation") }
            }
            "confirmed" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onStatusChange("checked_in") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_checkin_button")
                    ) { Text("Check In") }
                    OutlinedButton(
                        onClick = { onRequestStatusConfirm("no_show") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("detail_noshow_button")
                    ) { Text("No-Show") }
                }
                TextButton(
                    onClick = { onRequestStatusConfirm("cancelled") },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("detail_cancel_button")
                ) { Text("Cancel Reservation") }
            }
            "checked_in" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onStatusChange("checked_out") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("detail_checkout_button")
                    ) { Text("Check Out & Clean") }
                    OutlinedButton(
                        onClick = { onRequestStatusConfirm("cancelled") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("detail_cancel_button")
                    ) { Text("Cancel") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Slip")
            }
            Button(onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Done") }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun GuestFormSheetContent(
    existing: GuestEntity?,
    pastReservations: List<ReservationEntity>,
    onBookAgain: ((GuestEntity) -> Unit)?,
    onDelete: ((GuestEntity) -> Unit)?,
    onCancel: () -> Unit,
    onSave: (GuestEntity) -> Unit
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
    var nationality by remember(existing) { mutableStateOf(existing?.nationality ?: "Indian") }
    var idDocument by remember(existing) { mutableStateOf(existing?.idDocument ?: "") }
    var company by remember(existing) { mutableStateOf(existing?.companyName ?: "") }
    var tier by remember(existing) { mutableStateOf(existing?.loyaltyTier ?: "standard") }
    var isVip by remember(existing) { mutableStateOf(existing?.isVip ?: false) }
    var isBlacklisted by remember(existing) { mutableStateOf(existing?.isBlacklisted ?: false) }
    var smoking by remember(existing) { mutableStateOf(existing?.smoking ?: false) }
    var bedPref by remember(existing) { mutableStateOf(existing?.bedPreference ?: "") }
    var floorPref by remember(existing) { mutableStateOf(existing?.floorPreference ?: "") }
    var dietary by remember(existing) { mutableStateOf(existing?.dietary ?: "") }
    var allergies by remember(existing) { mutableStateOf(existing?.allergies ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (existing == null) "Add Guest Profile" else existing.fullName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            if (existing != null && onDelete != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete guest", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (existing != null) {
            val nextTier = nextLoyaltyThreshold(existing.loyaltyPoints)
            val totalSpend = pastReservations.filter { it.status != "cancelled" }.sumOf { it.totalWithTax }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        GuestLoyaltyBadge(existing.loyaltyTier)
                        Text("${existing.loyaltyPoints} pts · ${existing.staysCount} stays · ${formatInr(totalSpend)}", style = MaterialTheme.typography.labelMedium)
                    }
                    if (nextTier != null) {
                        val progress = (existing.loyaltyPoints.toFloat() / nextTier.second.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp))
                        Text("${nextTier.second - existing.loyaltyPoints} pts to ${nextTier.first}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Top tier reached · Complimentary suite upgrades eligible", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    GuestFlagsRow(existing.isVip, existing.isBlacklisted, existing.companyName.isNotBlank())
                }
            }
            if (onBookAgain != null) {
                OutlinedButton(onClick = { onBookAgain(existing) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Book New Stay for ${existing.fullName.substringBefore(' ')}")
                }
            }
        }

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = nationality, onValueChange = { nationality = it }, label = { Text("Nationality") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = idDocument, onValueChange = { idDocument = it }, label = { Text("ID / Passport") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, modifier = Modifier.weight(1f))
        }

        Text("Loyalty Tier", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("standard", "silver", "gold", "platinum").forEach { t ->
                FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.replaceFirstChar { it.uppercase() }) })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("VIP Guest", style = MaterialTheme.typography.titleSmall)
            Switch(checked = isVip, onCheckedChange = { isVip = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Smoking Room Preference", style = MaterialTheme.typography.titleSmall)
            Switch(checked = smoking, onCheckedChange = { smoking = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Blocked / Watchlist", style = MaterialTheme.typography.titleSmall, color = if (isBlacklisted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Switch(checked = isBlacklisted, onCheckedChange = { isBlacklisted = it })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bedPref, onValueChange = { bedPref = it }, label = { Text("Bed Pref") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = floorPref, onValueChange = { floorPref = it }, label = { Text("Floor Pref") }, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dietary, onValueChange = { dietary = it }, label = { Text("Dietary") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = allergies, onValueChange = { allergies = it }, label = { Text("Allergies") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Internal Notes") }, modifier = Modifier.fillMaxWidth())

        if (pastReservations.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Stay History (${pastReservations.size})", style = MaterialTheme.typography.titleSmall)
            pastReservations.take(4).forEach { res ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${res.reference} · Rm ${res.roomNumber ?: "—"}", style = MaterialTheme.typography.labelMedium)
                            Text("${shortDate(res.checkIn)} → ${shortDate(res.checkOut)} · ${formatInr(res.totalWithTax)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(res.status.replace('_', ' '), roomStatusTone(res.status))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp, top = 4.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    val saved = (existing ?: GuestEntity(id = UUID.randomUUID().toString(), fullName = fullName.trim()))
                        .copy(
                            fullName = fullName.trim(),
                            email = email.trim(),
                            phone = phone.trim(),
                            nationality = nationality.trim().ifBlank { "Indian" },
                            idDocument = idDocument.trim(),
                            companyName = company.trim(),
                            loyaltyTier = tier,
                            isVip = isVip,
                            isBlacklisted = isBlacklisted,
                            smoking = smoking,
                            bedPreference = bedPref.trim(),
                            floorPreference = floorPref.trim(),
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

    if (confirmDelete && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Guest Profile?") },
            text = { Text("Remove ${existing.fullName} from the CRM directory? Past invoices remain intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(existing)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun ManualInvoiceSheetContent(
    guests: List<GuestEntity>,
    onCancel: () -> Unit,
    onCreate: (String, String, Double, Int, String, Boolean) -> Unit
) {
    var guestName by remember { mutableStateOf(guests.firstOrNull()?.fullName ?: "") }
    var description by remember { mutableStateOf("Airport Transfer & Chauffeur") }
    var amountText by remember { mutableStateOf("2500") }
    var gstPercent by remember { mutableIntStateOf(18) }
    var method by remember { mutableStateOf("upi") }
    var markPaid by remember { mutableStateOf(false) }

    val base = amountText.toDoubleOrNull() ?: 0.0
    val tax = base * gstPercent / 100.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Issue Manual Invoice", style = MaterialTheme.typography.headlineMedium)

        Text("Quick Charge Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(
                Triple("Airport Transfer", "2500", 5),
                Triple("Spa Treatment", "3800", 18),
                Triple("Laundry Express", "950", 18),
                Triple("Early Check-in", "1800", 12),
                Triple("Minibar Refill", "1200", 18)
            ).forEach { (label, amt, gst) ->
                FilterChip(
                    selected = description == label,
                    onClick = { description = label; amountText = amt; gstPercent = gst },
                    label = { Text(label) }
                )
            }
        }

        OutlinedTextField(value = guestName, onValueChange = { guestName = it }, label = { Text("Guest / Company Name *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Charge Description *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Base Amount (₹) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("GST:", style = MaterialTheme.typography.titleSmall)
            listOf(0, 5, 12, 18).forEach { pct ->
                FilterChip(selected = gstPercent == pct, onClick = { gstPercent = pct }, label = { Text("$pct%") })
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("upi" to "UPI", "card" to "Card", "cash" to "Cash", "bank_transfer" to "Bank").forEach { (k, label) ->
                FilterChip(selected = method == k, onClick = { method = k }, label = { Text(label) })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Mark Paid Immediately", style = MaterialTheme.typography.titleSmall)
            Switch(checked = markPaid, onCheckedChange = { markPaid = it })
        }

        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total incl. $gstPercent% GST (${formatInrExact(tax)})", style = MaterialTheme.typography.bodySmall)
                Text(formatInrExact(base + tax), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onCreate(guestName.trim(), description.trim(), base, gstPercent, method, markPaid) },
                enabled = guestName.isNotBlank() && description.isNotBlank() && base > 0.0,
                modifier = Modifier.weight(1f)
            ) { Text("Issue Invoice") }
        }
    }
}
