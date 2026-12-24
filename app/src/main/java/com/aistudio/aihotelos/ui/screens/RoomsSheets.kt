package com.aistudio.aihotelos.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingTracker
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.DeterministicQrCode
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.shortDate

@Composable
internal fun RoomQrSheetContent(
    room: RoomEntity,
    property: PropertyConfigEntity?,
    onStatusChange: (String, String) -> Unit,
    onSaveDetails: (Double, String) -> Unit,
    onQuickClean: () -> Unit,
    onQuickMaint: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var showWifiPassword by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var rateText by remember(room.id, room.nightlyRate) { mutableStateOf(room.nightlyRate.toInt().toString()) }
    var notesText by remember(room.id, room.notes) { mutableStateOf(room.notes) }

    val ssid = property?.wifiSsid?.takeIf { it.isNotBlank() } ?: "Not configured"
    val password = property?.wifiPassword?.takeIf { it.isNotBlank() } ?: "Not configured"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ROOM ${room.number} · FLOOR ${room.floor} · MAX ${room.capacity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Text(room.roomType, style = MaterialTheme.typography.headlineMedium)
        if (!room.activeGuestName.isNullOrBlank()) {
            StatusPill("In-House: ${room.activeGuestName}", PillTone.GOLD)
        }

        DeterministicQrCode(token = room.qrToken, size = 180.dp)
        Text(
            text = "Preview pattern only (not ISO scannable) · Token: ${room.qrToken}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Stay-verified Wi-Fi card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(ssid, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (showWifiPassword) password else "•••••••••••• (${property?.wifiSecurity ?: "WPA3"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (copiedNotice) {
                            Text("Password copied!", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Row {
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Guest Wi-Fi", password))
                        copiedNotice = true
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Wi-Fi password", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { showWifiPassword = !showWifiPassword }) {
                        Icon(
                            if (showWifiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showWifiPassword) "Hide Wi-Fi password" else "Reveal Wi-Fi password"
                        )
                    }
                }
            }
        }

        // Quick Room Status controls
        Text("Room Operational State", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Start))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            FilterChip(selected = room.status == "available" && room.cleanliness == "inspected", onClick = { onStatusChange("available", "inspected") }, label = { Text("Ready") })
            FilterChip(selected = room.status == "available" && room.cleanliness == "clean", onClick = { onStatusChange("available", "clean") }, label = { Text("Clean") })
            FilterChip(selected = room.status == "occupied", onClick = { onStatusChange("occupied", room.cleanliness) }, label = { Text("Occupied") })
            FilterChip(selected = room.status == "cleaning", onClick = { onStatusChange("cleaning", "dirty") }, label = { Text("Cleaning") })
            FilterChip(selected = room.status == "maintenance", onClick = { onStatusChange("maintenance", "dirty") }, label = { Text("Maintenance") })
        }

        // Quick Dispatch Actions
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onQuickClean, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clean Task")
            }
            OutlinedButton(onClick = onQuickMaint, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log Issue")
            }
        }

        HorizontalDivider()

        // Edit Room Tariff & Notes
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Nightly BAR: ${formatInr(room.nightlyRate)}", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { editMode = !editMode }) {
                Text(if (editMode) "Cancel Edit" else "Edit Tariff & Notes")
            }
        }
        if (editMode) {
            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Nightly Rate (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Room Notes") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val rate = rateText.toDoubleOrNull() ?: room.nightlyRate
                    onSaveDetails(rate, notesText)
                    editMode = false
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save Room Details") }
        } else if (room.notes.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(room.notes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(
                onClick = {
                    val shareText = "${property?.propertyName ?: "Horizon Grand"}\nRoom ${room.number} Digital Concierge Pass\nToken: ${room.qrToken}\nWi-Fi: $ssid / $password"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Room QR Pass"))
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Pass")
            }
            Button(onClick = onClose, modifier = Modifier.weight(1f)) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewHousekeepingSheet(
    rooms: List<RoomEntity>,
    initialRoomNumber: String? = null,
    onCancel: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Int) -> Unit
) {
    val today = remember { dayOffsetIso(0) }
    val tomorrow = remember { dayOffsetIso(1) }
    val plusTwo = remember { dayOffsetIso(2) }

    var selectedRoomNum by remember(initialRoomNumber) { mutableStateOf(initialRoomNumber ?: rooms.firstOrNull()?.number ?: "101") }
    var roomExpanded by remember { mutableStateOf(false) }
    var taskType by remember { mutableStateOf("Turnover") }
    var priority by remember { mutableStateOf("High") }
    var assignee by remember { mutableStateOf("Kavita R.") }
    var scheduledDate by remember { mutableStateOf(today) }
    var shift by remember { mutableStateOf(HousekeepingShift.MORNING.id) }
    var scheduledTime by remember { mutableStateOf("09:30") }
    var estMinutes by remember { mutableIntStateOf(40) }
    var notes by remember { mutableStateOf("") }

    val templateCount = remember(taskType) { HousekeepingTracker.templateForTaskType(taskType).size }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Schedule Housekeeping Task", style = MaterialTheme.typography.headlineMedium)

        ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = it }) {
            OutlinedTextField(
                value = "Room $selectedRoomNum",
                onValueChange = {},
                readOnly = true,
                label = { Text("Room") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                rooms.forEach { rm ->
                    DropdownMenuItem(
                        text = { Text("Room ${rm.number} · ${rm.roomType} (${rm.cleanliness})") },
                        onClick = { selectedRoomNum = rm.number; roomExpanded = false }
                    )
                }
            }
        }

        Text("Task Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Turnover", "Stayover", "Deep Clean", "Inspection", "VIP Turndown").forEach { t ->
                FilterChip(
                    selected = taskType == t,
                    onClick = {
                        taskType = t
                        val defaultShift = HousekeepingShift.defaultForTaskType(t)
                        shift = defaultShift.id
                        scheduledTime = HousekeepingShift.defaultTimeFor(defaultShift)
                        estMinutes = HousekeepingShift.defaultDurationMinutes(t)
                    },
                    label = { Text(t) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Auto-creates a $templateCount-item $taskType inspection checklist in Room DB.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Text("Cleaning Schedule", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(today to "Today", tomorrow to "Tomorrow", plusTwo to shortDate(plusTwo)).forEach { (d, lbl) ->
                FilterChip(
                    selected = scheduledDate == d,
                    onClick = { scheduledDate = d },
                    label = { Text(lbl) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            HousekeepingShift.entries.forEach { s ->
                FilterChip(
                    selected = shift == s.id,
                    onClick = {
                        shift = s.id
                        scheduledTime = HousekeepingShift.defaultTimeFor(s)
                    },
                    label = { Text(s.id) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            HousekeepingTracker.timeSlotOptions.forEach { t ->
                FilterChip(
                    selected = scheduledTime == t,
                    onClick = { scheduledTime = t },
                    label = { Text(t) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            HousekeepingTracker.durationOptions.forEach { m ->
                FilterChip(
                    selected = estMinutes == m,
                    onClick = { estMinutes = m },
                    label = { Text("${m}m") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Urgent", "High", "Normal", "Low").forEach { p ->
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p },
                    label = { Text(p) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("Assign Staff", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            HousekeepingTracker.defaultStaffRoster.forEach { s ->
                FilterChip(
                    selected = assignee == s,
                    onClick = { assignee = s },
                    label = { Text(s) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Or enter staff name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Special instructions / notes") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cancel") }
            Button(
                onClick = {
                    onSave(selectedRoomNum, taskType, priority, assignee.trim(), notes.trim(), scheduledDate, shift, scheduledTime, estMinutes)
                },
                enabled = selectedRoomNum.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hk_dispatch_submit_button")
            ) { Text("Schedule") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewMaintenanceSheet(
    rooms: List<RoomEntity>,
    initialRoomNumber: String? = null,
    onCancel: () -> Unit,
    onSave: (String, String, String, String, String, Boolean, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedRoomNum by remember(initialRoomNumber) { mutableStateOf(initialRoomNumber ?: rooms.firstOrNull()?.number ?: "101") }
    var roomExpanded by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("HVAC") }
    var priority by remember { mutableStateOf("High") }
    var engineer by remember { mutableStateOf("Arjun Patel") }
    var holdRoom by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Report Maintenance Issue", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Issue Summary *") }, modifier = Modifier.fillMaxWidth())

        ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = it }) {
            OutlinedTextField(
                value = "Room $selectedRoomNum",
                onValueChange = {},
                readOnly = true,
                label = { Text("Room") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                modifier = Modifier.menuAnchor(androidx.compose.material3.MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                rooms.forEach { rm ->
                    DropdownMenuItem(
                        text = { Text("Room ${rm.number} · ${rm.roomType} (${rm.status})") },
                        onClick = { selectedRoomNum = rm.number; roomExpanded = false }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("HVAC", "Plumbing", "Electrical", "Lock/QR", "Furniture", "Wi-Fi").forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Urgent", "High", "Normal", "Low").forEach { p ->
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p; if (p == "Urgent") holdRoom = true },
                    label = { Text(p) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Arjun Patel", "Suresh V.", "Manoj D.", "Engineering Desk").forEach { e ->
                FilterChip(selected = engineer == e, onClick = { engineer = e }, label = { Text(e) })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Hold Room Out of Inventory", style = MaterialTheme.typography.titleSmall)
                Text("Marks unoccupied room as Maintenance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = holdRoom, onCheckedChange = { holdRoom = it })
        }

        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onSave(title.trim(), selectedRoomNum, category, priority, engineer.trim(), holdRoom, notes.trim()) },
                enabled = title.trim().length >= 3,
                modifier = Modifier.weight(1f)
            ) { Text("Log Ticket") }
        }
    }
}
