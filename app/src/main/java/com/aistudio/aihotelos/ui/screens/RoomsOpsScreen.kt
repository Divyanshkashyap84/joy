package com.aistudio.aihotelos.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.HousekeepingChecklistItemEntity
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.HousekeepingTracker
import com.aistudio.aihotelos.data.HousekeepingViewMode
import com.aistudio.aihotelos.data.MaintenanceTicketEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.SmartRoomControlEntity
import com.aistudio.aihotelos.ui.components.EmptyStateCard
import com.aistudio.aihotelos.ui.components.RoomInventoryBar
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.relativeTimeAgo
import com.aistudio.aihotelos.util.todayIso

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomsOpsScreen(
    rooms: List<RoomEntity>,
    housekeepingTasks: List<HousekeepingTaskEntity>,
    housekeepingChecklistItems: List<HousekeepingChecklistItemEntity> = emptyList(),
    maintenanceTickets: List<MaintenanceTicketEntity>,
    propertyConfig: PropertyConfigEntity?,
    initialTab: Int = 0,
    onUpdateRoomStatus: (RoomEntity, String, String) -> Unit,
    onUpdateRoomDetails: (RoomEntity, Double, String) -> Unit,
    onAddHousekeepingTask: (String, String, String, String, String, String, String, String, Int) -> Unit,
    onUpdateHousekeepingScheduleAndAssignment: (HousekeepingTaskEntity, String, String, String, String, Int, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onToggleChecklistItem: (HousekeepingChecklistItemEntity, Boolean) -> Unit = { _, _ -> },
    onSetItemInspection: (HousekeepingChecklistItemEntity, Boolean?) -> Unit = { _, _ -> },
    onAddChecklistItem: (HousekeepingTaskEntity, String, String) -> Unit = { _, _, _ -> },
    onDeleteChecklistItem: (HousekeepingChecklistItemEntity) -> Unit = {},
    onCompleteInspection: (HousekeepingTaskEntity, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateHousekeepingChecklist: (HousekeepingTaskEntity, Int) -> Unit,
    onAdvanceHousekeepingTask: (HousekeepingTaskEntity) -> Unit,
    onDeleteHousekeepingTask: (HousekeepingTaskEntity) -> Unit,
    onAddMaintenanceTicket: (String, String, String, String, String, Boolean, String) -> Unit,
    onAdvanceMaintenanceTicket: (MaintenanceTicketEntity) -> Unit,
    onDeleteMaintenanceTicket: (MaintenanceTicketEntity) -> Unit,
    smartRoomControls: List<SmartRoomControlEntity> = emptyList(),
    onUpdateSmartRoomControl: ((SmartRoomControlEntity, String?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val today = remember { todayIso() }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var floorFilter by remember { mutableIntStateOf(0) } // 0 = All
    var roomStatusFilter by remember { mutableStateOf("all") }
    var hkViewMode by remember { mutableStateOf(HousekeepingViewMode.SCHEDULE) }
    var hkStatusFilter by remember { mutableStateOf("all") }
    var hkDateFilter by remember { mutableStateOf("all") }
    var hkStaffFilter by remember { mutableStateOf<String?>(null) }
    var maintFilter by remember { mutableStateOf("all") }

    // Track by ID so sheets always reflect live Room DB state
    var qrRoomId by remember { mutableStateOf<String?>(null) }
    var showSmartRoomSheet by remember { mutableStateOf(false) }
    var smartRoomPreselect by remember { mutableStateOf<RoomEntity?>(null) }
    var selectedHkTaskId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<HousekeepingTaskEntity?>(null) }
    var showTaskSheet by remember { mutableStateOf(false) }
    var taskPreselectRoom by remember { mutableStateOf<String?>(null) }
    var showTicketSheet by remember { mutableStateOf(false) }
    var ticketPreselectRoom by remember { mutableStateOf<String?>(null) }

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
                            onClick = { taskPreselectRoom = null; showTaskSheet = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_hk_task_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Task")
                        }
                        2 -> Button(
                            onClick = { ticketPreselectRoom = null; showTicketSheet = true },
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
                val filteredRooms = rooms.filter { r ->
                    val floorOk = floorFilter == 0 || r.floor == floorFilter
                    val statusOk = roomStatusFilter == "all" || r.status == roomStatusFilter
                    floorOk && statusOk
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                                            colors = listOf(Color(0xFF0E2522).copy(alpha = 0.88f), Color.Transparent)
                                        )
                                    )
                                )
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(16.dp)
                                ) {
                                    Text("SMART ROOM QR", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    Text(
                                        "${rooms.count { it.status == "available" }} Ready · ${rooms.count { it.status == "occupied" }} Occupied",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color(0xFFFCFBF4)
                                    )
                                    Text("Tap any room for QR pass, Wi-Fi, tariff & dispatch", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE3EAE2))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RoomInventoryBar(
                                available = rooms.count { it.status == "available" },
                                occupied = rooms.count { it.status == "occupied" },
                                cleaning = rooms.count { it.status == "cleaning" },
                                maintenance = rooms.count { it.status == "maintenance" },
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                smartRoomPreselect = rooms.firstOrNull { it.status == "occupied" } ?: rooms.firstOrNull()
                                showSmartRoomSheet = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("rooms_open_smart_controls_button")
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Smart Room Controls · Climate, Lights & Curtains")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(0 to "All Floors", 1 to "Floor 1", 2 to "Floor 2", 3 to "Floor 3", 4 to "Floor 4").forEach { (f, label) ->
                                FilterChip(selected = floorFilter == f, onClick = { floorFilter = f }, label = { Text(label) })
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("all" to "All", "available" to "Open", "occupied" to "Occupied", "cleaning" to "Cleaning", "maintenance" to "Maint").forEach { (k, label) ->
                                FilterChip(selected = roomStatusFilter == k, onClick = { roomStatusFilter = k }, label = { Text(label) })
                            }
                        }
                    }

                    if (filteredRooms.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.MeetingRoom,
                                title = "No rooms match filters",
                                subtitle = "Switch to All Floors or clear the status chip."
                            )
                        }
                    } else {
                        items(filteredRooms, key = { it.id }) { room ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { qrRoomId = room.id }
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
                                        onClick = { qrRoomId = room.id },
                                        modifier = Modifier.testTag("room_qr_btn_${room.number}")
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = "Open Room QR", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            1 -> {
                val hkSummary = remember(rooms, housekeepingTasks, housekeepingChecklistItems) {
                    HousekeepingTracker.summarize(rooms, housekeepingTasks, housekeepingChecklistItems)
                }
                val checksByTask = remember(housekeepingChecklistItems) {
                    housekeepingChecklistItems.groupBy { it.taskId }
                }
                val roomsByNumber = remember(rooms) {
                    rooms.associateBy { it.number }
                }
                val staffWorkload = remember(housekeepingTasks) {
                    HousekeepingTracker.buildStaffWorkload(housekeepingTasks)
                }
                val filteredTasks = remember(housekeepingTasks, hkStatusFilter, hkDateFilter, hkStaffFilter, today) {
                    HousekeepingTracker.filterAndSortTasks(
                        tasks = housekeepingTasks,
                        statusFilter = hkStatusFilter,
                        dateFilter = hkDateFilter,
                        staffFilter = hkStaffFilter,
                        todayIso = today
                    )
                }
                val tasksByShift = remember(filteredTasks) {
                    filteredTasks.groupBy { HousekeepingShift.fromId(it.shift) }
                        .toSortedMap(compareBy { it.order })
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HousekeepingSummaryStrip(summary = hkSummary)
                    }

                    // View mode switcher: Schedule | Room Status | Staff
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            HousekeepingViewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = hkViewMode == mode,
                                    onClick = { hkViewMode = mode },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("hk_mode_${mode.name.lowercase()}")
                                )
                            }
                            if (!hkStaffFilter.isNullOrBlank()) {
                                FilterChip(
                                    selected = true,
                                    onClick = { hkStaffFilter = null },
                                    label = { Text("Staff: $hkStaffFilter ×") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    when (hkViewMode) {
                        HousekeepingViewMode.SCHEDULE -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                        listOf("all" to "All Dates", "today" to "Today", "upcoming" to "Upcoming").forEach { (k, label) ->
                                            FilterChip(
                                                selected = hkDateFilter == k,
                                                onClick = { hkDateFilter = k },
                                                label = { Text(label) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                        listOf(
                                            "all" to "All (${housekeepingTasks.size})",
                                            "Pending" to "Pending (${hkSummary.pendingTasks})",
                                            "In Progress" to "In Progress (${hkSummary.inProgressTasks})",
                                            "Completed" to "Clean (${hkSummary.completedTasks})",
                                            "Inspected" to "Inspected (${hkSummary.inspectedTasks})"
                                        ).forEach { (k, label) ->
                                            FilterChip(
                                                selected = hkStatusFilter == k,
                                                onClick = { hkStatusFilter = k },
                                                label = { Text(label) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredTasks.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.CleaningServices,
                                        title = "No scheduled tasks here",
                                        subtitle = "Clear filters or tap + Task to schedule a cleaning shift."
                                    )
                                }
                            } else {
                                tasksByShift.forEach { (shift, shiftTasks) ->
                                    item(key = "shift_${shift.id}") {
                                        HousekeepingShiftHeader(
                                            shift = shift,
                                            taskCount = shiftTasks.size,
                                            totalMinutes = shiftTasks.sumOf { it.estimatedMinutes }
                                        )
                                    }
                                    items(shiftTasks, key = { it.id }) { task ->
                                        HousekeepingScheduleCard(
                                            task = task,
                                            room = roomsByNumber[task.roomNumber],
                                            checklistItems = checksByTask[task.id].orEmpty(),
                                            todayIso = today,
                                            onOpenDetail = { selectedHkTaskId = task.id },
                                            onAdvance = { onAdvanceHousekeepingTask(task) },
                                            onRequestDelete = { pendingDeleteTask = task }
                                        )
                                    }
                                }
                            }
                        }

                        HousekeepingViewMode.ROOMS -> {
                            val groupedRooms = rooms.groupBy { it.floor }.toSortedMap()
                            item {
                                Text(
                                    "Live Room Cleanliness Board · Tap Dirty / Clean / Inspected to update Room DB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            groupedRooms.forEach { (floor, floorRooms) ->
                                item(key = "hk_floor_$floor") {
                                    Text(
                                        "FLOOR $floor (${floorRooms.size} ROOMS)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(floorRooms, key = { "hk_rm_${it.id}" }) { room ->
                                    val activeTask = housekeepingTasks.firstOrNull {
                                        it.roomNumber == room.number && it.status in setOf("Pending", "In Progress")
                                    } ?: housekeepingTasks.firstOrNull { it.roomNumber == room.number }
                                    HousekeepingRoomStatusCard(
                                        room = room,
                                        activeTask = activeTask,
                                        onSetCleanliness = { status, clean -> onUpdateRoomStatus(room, status, clean) },
                                        onOpenTask = { t -> selectedHkTaskId = t.id },
                                        onScheduleTask = {
                                            taskPreselectRoom = room.number
                                            showTaskSheet = true
                                        }
                                    )
                                }
                            }
                        }

                        HousekeepingViewMode.STAFF -> {
                            item {
                                Text(
                                    "Tap any team member to filter their assigned cleaning schedule.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (staffWorkload.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.CleaningServices,
                                        title = "No staff assignments yet",
                                        subtitle = "Schedule a room cleaning task to assign housekeeping staff."
                                    )
                                }
                            } else {
                                items(staffWorkload, key = { it.staffName }) { wl ->
                                    HousekeepingStaffCard(
                                        workload = wl,
                                        isFiltered = hkStaffFilter.equals(wl.staffName, ignoreCase = true),
                                        onSelect = {
                                            hkStaffFilter = if (hkStaffFilter.equals(wl.staffName, ignoreCase = true)) null else wl.staffName
                                            hkViewMode = HousekeepingViewMode.SCHEDULE
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }

            2 -> {
                val filteredTickets = maintenanceTickets.filter { maintFilter == "all" || it.status == maintFilter }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("all" to "All (${maintenanceTickets.size})", "Open" to "Open", "In Progress" to "In Progress", "Resolved" to "Resolved").forEach { (k, label) ->
                                FilterChip(selected = maintFilter == k, onClick = { maintFilter = k }, label = { Text(label) })
                            }
                        }
                    }

                    if (filteredTickets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Build,
                                title = "No tickets in this queue",
                                subtitle = "Everything looks healthy. Tap + Ticket to log an engineering issue."
                            )
                        }
                    } else {
                        items(filteredTickets, key = { it.id }) { ticket ->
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
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill(ticket.priority, roomStatusTone(ticket.priority))
                                            IconButton(onClick = { onDeleteMaintenanceTicket(ticket) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ticket", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    Text(
                                        "Room ${ticket.roomNumber} · ${ticket.category} · ${ticket.assignedTo} · ${relativeTimeAgo(ticket.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                        OutlinedButton(onClick = { onAdvanceMaintenanceTicket(ticket) }) {
                                            Text(
                                                when (ticket.status) {
                                                    "Open" -> "Start Work"
                                                    "In Progress" -> "Resolve"
                                                    else -> "Reopen"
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
        }
    }

    val liveQrRoom = qrRoomId?.let { id -> rooms.firstOrNull { it.id == id } }
    if (liveQrRoom != null) {
        ModalBottomSheet(
            onDismissRequest = { qrRoomId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            RoomQrSheetContent(
                room = liveQrRoom,
                property = propertyConfig,
                onStatusChange = { st, cl -> onUpdateRoomStatus(liveQrRoom, st, cl) },
                onSaveDetails = { rate, notes -> onUpdateRoomDetails(liveQrRoom, rate, notes) },
                onQuickClean = {
                    val rmNum = liveQrRoom.number
                    qrRoomId = null
                    taskPreselectRoom = rmNum
                    selectedTab = 1
                    showTaskSheet = true
                },
                onQuickMaint = {
                    val rmNum = liveQrRoom.number
                    qrRoomId = null
                    ticketPreselectRoom = rmNum
                    selectedTab = 2
                    showTicketSheet = true
                },
                onClose = { qrRoomId = null }
            )
        }
    }

    val liveHkTask = selectedHkTaskId?.let { id -> housekeepingTasks.firstOrNull { it.id == id } }
    if (liveHkTask != null) {
        val taskRoom = rooms.firstOrNull { it.number == liveHkTask.roomNumber }
        val taskChecks = housekeepingChecklistItems.filter { it.taskId == liveHkTask.id }.sortedBy { it.sortOrder }
        ModalBottomSheet(
            onDismissRequest = { selectedHkTaskId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            HousekeepingDetailSheet(
                task = liveHkTask,
                room = taskRoom,
                checklistItems = taskChecks,
                onUpdateScheduleAndAssignment = { staff, shift, date, time, mins, prio, notes ->
                    onUpdateHousekeepingScheduleAndAssignment(liveHkTask, staff, shift, date, time, mins, prio, notes)
                },
                onToggleChecklistItem = onToggleChecklistItem,
                onSetItemInspection = onSetItemInspection,
                onAddChecklistItem = { cat, label -> onAddChecklistItem(liveHkTask, cat, label) },
                onDeleteChecklistItem = onDeleteChecklistItem,
                onCompleteInspection = { inspector, notes, approve ->
                    onCompleteInspection(liveHkTask, inspector, notes, approve)
                },
                onDeleteTask = {
                    onDeleteHousekeepingTask(liveHkTask)
                    selectedHkTaskId = null
                },
                onClose = { selectedHkTaskId = null }
            )
        }
    }

    pendingDeleteTask?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTask = null },
            title = { Text("Delete Housekeeping Task?") },
            text = { Text("Remove ${task.taskType} schedule and checklist for Room ${task.roomNumber}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteHousekeepingTask(task)
                        pendingDeleteTask = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteTask = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    if (showTaskSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTaskSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            NewHousekeepingSheet(
                rooms = rooms,
                initialRoomNumber = taskPreselectRoom,
                onCancel = { showTaskSheet = false },
                onSave = { rm, type, prio, assignee, notes, date, shift, time, mins ->
                    onAddHousekeepingTask(rm, type, prio, assignee, notes, date, shift, time, mins)
                    showTaskSheet = false
                }
            )
        }
    }

    if (showTicketSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTicketSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            NewMaintenanceSheet(
                rooms = rooms,
                initialRoomNumber = ticketPreselectRoom,
                onCancel = { showTicketSheet = false },
                onSave = { title, rm, cat, prio, engineer, holdRoom, notes ->
                    onAddMaintenanceTicket(title, rm, cat, prio, engineer, holdRoom, notes)
                    showTicketSheet = false
                }
            )
        }
    }

    if (showSmartRoomSheet) {
        SmartRoomControlSheet(
            rooms = rooms,
            controls = smartRoomControls,
            preselectedRoom = smartRoomPreselect,
            onUpdateControl = { ctrl, note -> onUpdateSmartRoomControl?.invoke(ctrl, note) },
            onDismiss = { showSmartRoomSheet = false }
        )
    }
}
