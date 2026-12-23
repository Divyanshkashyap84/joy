package com.aistudio.aihotelos.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.DeterministicQrCode
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.formatInr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsOpsScreen(
    rooms: List<RoomEntity>,
    housekeepingTasks: List<HousekeepingTaskEntity>,
    maintenanceTickets: List<MaintenanceTicketEntity>,
    propertyConfig: PropertyConfigEntity?,
    onUpdateRoomStatus: (RoomEntity, String, String) -> Unit,
    onAddHousekeepingTask: (String, String, String, String, String) -> Unit,
    onAdvanceHousekeepingTask: (HousekeepingTaskEntity) -> Unit,
    onAddMaintenanceTicket: (String, String, String, String, String) -> Unit,
    onAdvanceMaintenanceTicket: (MaintenanceTicketEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var floorFilter by remember { mutableIntStateOf(0) } // 0 = All
    var qrRoom by remember { mutableStateOf<RoomEntity?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var showTicketSheet by remember { mutableStateOf(false) }

    val tabs = listOf("Rooms & QR", "Housekeeping", "Maintenance")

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
                        Text("OPERATIONS & CONCIERGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text("Rooms & Care", style = MaterialTheme.typography.headlineMedium)
                    }
                    when (selectedTab) {
                        1 -> Button(
                            onClick = { showTaskSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_hk_task_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Task")
                        }
                        2 -> Button(
                            onClick = { showTicketSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_maint_ticket_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ticket")
                        }
                    }
                }
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val filteredRooms = if (floorFilter == 0) rooms else rooms.filter { it.floor == floorFilter }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Editorial suite banner
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().height(126.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_suite_preview),
                                    contentDescription = "Heritage hotel suite interior",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier.fillMaxSize().background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFF0E2522).copy(alpha = 0.86f), Color.Transparent)
                                        )
                                    )
                                )
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(16.dp)
                                ) {
                                    Text("SMART ROOM QR", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    Text("${rooms.count { it.status == "available" }} Ready · ${rooms.count { it.status == "occupied" }} Occupied", style = MaterialTheme.typography.titleLarge, color = Color(0xFFFCFBF4))
                                    Text("Tap any room to view QR pass & Wi-Fi", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE3EAE2))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(0 to "All Floors", 1 to "Floor 1", 2 to "Floor 2", 3 to "Floor 3", 4 to "Floor 4").forEach { (f, label) ->
                                FilterChip(
                                    selected = floorFilter == f,
                                    onClick = { floorFilter = f },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    items(filteredRooms, key = { it.id }) { room ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { qrRoom = room }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(room.number, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(room.roomType, style = MaterialTheme.typography.titleMedium)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(room.status.replace('_', ' ').replaceFirstChar { it.uppercase() }, roomStatusTone(room.status))
                                        StatusPill(room.cleanliness.replace('_', ' ').replaceFirstChar { it.uppercase() }, roomStatusTone(room.cleanliness))
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = room.activeGuestName?.let { "Guest: $it · ${formatInr(room.nightlyRate)}/N" }
                                            ?: "${formatInr(room.nightlyRate)}/night · ${room.notes.ifBlank { "Floor ${room.floor}" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { qrRoom = room },
                                    modifier = Modifier.testTag("room_qr_btn_${room.number}")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = "Open Room QR", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(housekeepingTasks, key = { it.id }) { task ->
                        val progress = if (task.checklistTotal > 0) task.checklistCompleted.toFloat() / task.checklistTotal else 0f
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text("Room ${task.roomNumber} · ${task.taskType}", style = MaterialTheme.typography.titleMedium)
                                    }
                                    StatusPill(task.priority, roomStatusTone(task.priority))
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Assigned: ${task.assignee} · ${task.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill("${task.status} (${task.checklistCompleted}/${task.checklistTotal})", roomStatusTone(task.status))
                                    if (task.status != "Inspected") {
                                        OutlinedButton(onClick = { onAdvanceHousekeepingTask(task) }) {
                                            Text(
                                                when (task.status) {
                                                    "Pending" -> "Start Clean"
                                                    "In Progress" -> "Mark Clean"
                                                    else -> "Mark Inspected"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(maintenanceTickets, key = { it.id }) { ticket ->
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Text(ticket.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    StatusPill(ticket.priority, roomStatusTone(ticket.priority))
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Room ${ticket.roomNumber} · ${ticket.category} · ${ticket.assignedTo}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (ticket.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(ticket.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(ticket.status, roomStatusTone(ticket.status))
                                    if (ticket.status != "Resolved") {
                                        OutlinedButton(onClick = { onAdvanceMaintenanceTicket(ticket) }) {
                                            Text(if (ticket.status == "Open") "Start Work" else "Resolve Ticket")
                                        }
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

    qrRoom?.let { room ->
        ModalBottomSheet(
            onDismissRequest = { qrRoom = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            RoomQrSheetContent(
                room = room,
                property = propertyConfig,
                onStatusChange = { st, cl ->
                    onUpdateRoomStatus(room, st, cl)
                    qrRoom = room.copy(status = st, cleanliness = cl)
                },
                onClose = { qrRoom = null }
            )
        }
    }

    if (showTaskSheet) {
        ModalBottomSheet(onDismissRequest = { showTaskSheet = false }) {
            NewHousekeepingSheet(
                rooms = rooms,
                onCancel = { showTaskSheet = false },
                onSave = { rm, type, prio, assignee, notes ->
                    onAddHousekeepingTask(rm, type, prio, assignee, notes)
                    showTaskSheet = false
                }
            )
        }
    }

    if (showTicketSheet) {
        ModalBottomSheet(onDismissRequest = { showTicketSheet = false }) {
            NewMaintenanceSheet(
                rooms = rooms,
                onCancel = { showTicketSheet = false },
                onSave = { title, rm, cat, prio, notes ->
                    onAddMaintenanceTicket(title, rm, cat, prio, notes)
                    showTicketSheet = false
                }
            )
        }
    }
}

@Composable
private fun RoomQrSheetContent(
    room: RoomEntity,
    property: PropertyConfigEntity?,
    onStatusChange: (String, String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var showWifiPassword by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ROOM ${room.number} · DIGITAL PASS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Text(room.roomType, style = MaterialTheme.typography.headlineMedium)

        DeterministicQrCode(token = room.qrToken, size = 186.dp)
        Text(
            text = "Token: ${room.qrToken}",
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
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(property?.wifiSsid ?: "HorizonGrand-Guest-5G", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (showWifiPassword) property?.wifiPassword ?: "HGH-Stay-2026!" else "•••••••••••• (${property?.wifiSecurity ?: "WPA3"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { showWifiPassword = !showWifiPassword }) {
                    Icon(
                        if (showWifiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showWifiPassword) "Hide Wi-Fi password" else "Reveal Wi-Fi password"
                    )
                }
            }
        }

        // Quick Room Status controls
        Text("Update Room State", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Start))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            FilterChip(selected = room.status == "available" && room.cleanliness == "inspected", onClick = { onStatusChange("available", "inspected") }, label = { Text("Ready") })
            FilterChip(selected = room.status == "occupied", onClick = { onStatusChange("occupied", "clean") }, label = { Text("Occupied") })
            FilterChip(selected = room.status == "cleaning", onClick = { onStatusChange("cleaning", "dirty") }, label = { Text("Cleaning") })
            FilterChip(selected = room.status == "maintenance", onClick = { onStatusChange("maintenance", "dirty") }, label = { Text("Maintenance") })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(
                onClick = {
                    val shareText = "${property?.propertyName ?: "Horizon Grand"}\nRoom ${room.number} Digital Concierge Pass\nToken: ${room.qrToken}\nWi-Fi: ${property?.wifiSsid ?: "HorizonGrand-Guest-5G"} / ${property?.wifiPassword ?: "HGH-Stay-2026!"}"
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

@Composable
private fun NewHousekeepingSheet(
    rooms: List<RoomEntity>,
    onCancel: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var roomNumber by remember { mutableStateOf(rooms.firstOrNull()?.number ?: "101") }
    var taskType by remember { mutableStateOf("Turnover") }
    var priority by remember { mutableStateOf("High") }
    var assignee by remember { mutableStateOf("Kavita R.") }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Dispatch Housekeeping Task", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = roomNumber, onValueChange = { roomNumber = it }, label = { Text("Room Number") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Turnover", "Stayover", "Deep Clean", "Inspection").forEach { t ->
                FilterChip(selected = taskType == t, onClick = { taskType = t }, label = { Text(t) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Urgent", "High", "Normal", "Low").forEach { p ->
                FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
            }
        }
        OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Staff Assignee") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onSave(roomNumber.trim(), taskType, priority, assignee.trim(), notes.trim()) },
                enabled = roomNumber.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text("Dispatch") }
        }
    }
}

@Composable
private fun NewMaintenanceSheet(
    rooms: List<RoomEntity>,
    onCancel: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var roomNumber by remember { mutableStateOf(rooms.firstOrNull()?.number ?: "101") }
    var category by remember { mutableStateOf("HVAC") }
    var priority by remember { mutableStateOf("High") }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Report Maintenance Issue", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Issue Summary *") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = roomNumber, onValueChange = { roomNumber = it }, label = { Text("Room Number") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("HVAC", "Plumbing", "Electrical", "Lock/QR", "Furniture").forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Urgent", "High", "Normal", "Low").forEach { p ->
                FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
            }
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = { onSave(title.trim(), roomNumber.trim(), category, priority, notes.trim()) },
                enabled = title.trim().length >= 3,
                modifier = Modifier.weight(1f)
            ) { Text("Log Ticket") }
        }
    }
}
