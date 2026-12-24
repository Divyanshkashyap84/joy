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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.HousekeepingChecklistItemEntity
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.HousekeepingTracker
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.shortDate

@Composable
internal fun HousekeepingDetailSheet(
    task: HousekeepingTaskEntity,
    room: RoomEntity?,
    checklistItems: List<HousekeepingChecklistItemEntity>,
    onUpdateScheduleAndAssignment: (String, String, String, String, Int, String, String) -> Unit,
    onToggleChecklistItem: (HousekeepingChecklistItemEntity, Boolean) -> Unit,
    onSetItemInspection: (HousekeepingChecklistItemEntity, Boolean?) -> Unit,
    onAddChecklistItem: (String, String) -> Unit,
    onDeleteChecklistItem: (HousekeepingChecklistItemEntity) -> Unit,
    onCompleteInspection: (String, String, Boolean) -> Unit,
    onDeleteTask: () -> Unit,
    onClose: () -> Unit
) {
    val today = remember { dayOffsetIso(0) }
    val tomorrow = remember { dayOffsetIso(1) }
    val plusTwo = remember { dayOffsetIso(2) }

    var showScheduleEditor by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var assignee by remember(task.id, task.assignee) { mutableStateOf(task.assignee) }
    var shift by remember(task.id, task.shift) { mutableStateOf(task.shift.ifBlank { "Morning" }) }
    var scheduledDate by remember(task.id, task.scheduledDate) { mutableStateOf(task.scheduledDate.ifBlank { today }) }
    var scheduledTime by remember(task.id, task.scheduledTime) { mutableStateOf(task.scheduledTime.ifBlank { "09:30" }) }
    var estMinutes by remember(task.id, task.estimatedMinutes) { mutableIntStateOf(task.estimatedMinutes.coerceAtLeast(15)) }
    var priority by remember(task.id, task.priority) { mutableStateOf(task.priority) }
    var notes by remember(task.id, task.notes) { mutableStateOf(task.notes) }

    var newCheckLabel by remember { mutableStateOf("") }
    var newCheckCategory by remember { mutableStateOf("Bedroom") }

    var inspectorName by remember(task.id, task.inspectorName) { mutableStateOf(task.inspectorName.ifBlank { "Neha K." }) }
    var inspectionNotes by remember(task.id, task.inspectionNotes) { mutableStateOf(task.inspectionNotes) }

    val doneCount = checklistItems.count { it.isCompleted }
    val totalCount = checklistItems.size.coerceAtLeast(1)
    val failedCount = checklistItems.count { it.passedInspection == false }
    val passedCount = checklistItems.count { it.passedInspection == true }
    val progress = doneCount.toFloat() / totalCount.toFloat()
    val groupedChecks = remember(checklistItems) { checklistItems.groupBy { it.category } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "HOUSEKEEPING · ${task.taskType.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("Room ${task.roomNumber}", style = MaterialTheme.typography.headlineMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(task.status, roomStatusTone(task.status))
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("hk_detail_delete_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Room & Schedule Summary Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${if (task.scheduledDate == today) "Today" else shortDate(task.scheduledDate.ifBlank { today })} · ${task.shift} ${task.scheduledTime} (${task.estimatedMinutes}m)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusPill(task.priority, roomStatusTone(task.priority))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    StatusPill("Staff: ${task.assignee}", PillTone.NEUTRAL)
                    if (room != null) {
                        StatusPill("Room: ${room.status.replace('_', ' ')}", roomStatusTone(room.status))
                        StatusPill("Cleanliness: ${room.cleanliness.replace('_', ' ')}", roomStatusTone(room.cleanliness))
                    }
                }
                if (task.notes.isNotBlank()) {
                    Text(task.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        OutlinedButton(
            onClick = { showScheduleEditor = !showScheduleEditor },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hk_toggle_schedule_editor")
        ) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (showScheduleEditor) "Hide Schedule & Staff Editor" else "Edit Cleaning Schedule & Staff")
        }

        if (showScheduleEditor) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Date", style = MaterialTheme.typography.labelLarge)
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

                    Text("Shift", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        HousekeepingShift.entries.forEach { s ->
                            FilterChip(
                                selected = shift == s.id,
                                onClick = { shift = s.id },
                                label = { Text(s.id) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    Text("Time Slot", style = MaterialTheme.typography.labelLarge)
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

                    Text("Estimated Duration", style = MaterialTheme.typography.labelLarge)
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

                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Urgent", "High", "Normal", "Low").forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    Text("Assign Staff", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        HousekeepingTracker.defaultStaffRoster.forEach { staff ->
                            FilterChip(
                                selected = assignee == staff,
                                onClick = { assignee = staff },
                                label = { Text(staff) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = assignee,
                        onValueChange = { assignee = it },
                        label = { Text("Staff name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Task notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateScheduleAndAssignment(assignee, shift, scheduledDate, scheduledTime, estMinutes, priority, notes)
                            showScheduleEditor = false
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hk_save_schedule_button")
                    ) {
                        Text("Save Schedule & Assignment")
                    }
                }
            }
        }

        HorizontalDivider()

        // Inspection Checklist Header & Progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Inspection Checklist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "$doneCount/$totalCount cleaned · $passedCount passed${if (failedCount > 0) " · $failedCount failed" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (failedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill("${(progress * 100).toInt()}%", if (failedCount > 0) PillTone.CORAL else roomStatusTone(task.status))
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
        )

        groupedChecks.forEach { (category, items) ->
            Text(
                category.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
            items.forEach { item ->
                val isFailed = item.passedInspection == false
                val isPassed = item.passedInspection == true
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        isPassed -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isFailed) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = item.isCompleted,
                                onCheckedChange = { checked -> onToggleChecklistItem(item, checked) },
                                modifier = Modifier.testTag("hk_check_${item.sortOrder}")
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.isCompleted && !isFailed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (isFailed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteChecklistItem(item) }
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove checklist item",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
                        ) {
                            FilterChip(
                                selected = isPassed,
                                onClick = { onSetItemInspection(item, if (isPassed) null else true) },
                                label = { Text("Pass") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = isFailed,
                                onClick = { onSetItemInspection(item, if (isFailed) null else false) },
                                label = { Text("Fail") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Add Custom Checklist Item
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Custom Inspection Item", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Bedroom", "Bathroom", "Amenities", "Minibar", "Safety & QR").forEach { cat ->
                        FilterChip(
                            selected = newCheckCategory == cat,
                            onClick = { newCheckCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCheckLabel,
                        onValueChange = { newCheckLabel = it },
                        placeholder = { Text("e.g., Check iron & steamer cord") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("hk_new_check_input")
                    )
                    Button(
                        onClick = {
                            onAddChecklistItem(newCheckCategory, newCheckLabel)
                            newCheckLabel = ""
                        },
                        enabled = newCheckLabel.trim().length >= 3,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hk_add_check_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add check", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        HorizontalDivider()

        // Supervisor Inspection Sign-Off
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Supervisor Inspection Sign-Off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = inspectorName,
                    onValueChange = { inspectorName = it },
                    label = { Text("Inspector Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = inspectionNotes,
                    onValueChange = { inspectionNotes = it },
                    label = { Text("Inspection remarks / rework notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onCompleteInspection(inspectorName, inspectionNotes, false) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hk_flag_rework_button")
                    ) {
                        Text("Flag Rework")
                    }
                    Button(
                        onClick = { onCompleteInspection(inspectorName, inspectionNotes, true) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hk_approve_inspect_button")
                    ) {
                        Text("Approve & Ready")
                    }
                }
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).heightIn(min = 48.dp)
        ) {
            Text("Done")
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Housekeeping Task?") },
            text = { Text("Remove the ${task.taskType} schedule and inspection checklist for Room ${task.roomNumber}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTask()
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
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
