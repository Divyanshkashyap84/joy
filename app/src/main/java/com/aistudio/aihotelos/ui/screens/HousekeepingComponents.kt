package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.HousekeepingChecklistItemEntity
import com.aistudio.aihotelos.data.HousekeepingShift
import com.aistudio.aihotelos.data.HousekeepingSummary
import com.aistudio.aihotelos.data.HousekeepingTaskEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffWorkloadSummary
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.DarkStatusAmberBg
import com.aistudio.aihotelos.ui.theme.DarkStatusAmberText
import com.aistudio.aihotelos.ui.theme.DarkStatusCoralBg
import com.aistudio.aihotelos.ui.theme.DarkStatusCoralText
import com.aistudio.aihotelos.ui.theme.DarkStatusEmeraldBg
import com.aistudio.aihotelos.ui.theme.DarkStatusEmeraldText
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.ui.theme.StatusAmberBg
import com.aistudio.aihotelos.ui.theme.StatusAmberText
import com.aistudio.aihotelos.ui.theme.StatusCoralBg
import com.aistudio.aihotelos.ui.theme.StatusCoralText
import com.aistudio.aihotelos.ui.theme.StatusEmeraldBg
import com.aistudio.aihotelos.ui.theme.StatusEmeraldText
import com.aistudio.aihotelos.util.shortDate

@Composable
internal fun HousekeepingSummaryStrip(
    summary: HousekeepingSummary,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HkMiniTile(
                label = stringResource(R.string.hk_status_dirty),
                count = summary.dirtyRooms,
                bg = if (dark) DarkStatusCoralBg else StatusCoralBg,
                fg = if (dark) DarkStatusCoralText else StatusCoralText,
                modifier = Modifier.weight(1f).testTag("hk_summary_dirty")
            )
            HkMiniTile(
                label = stringResource(R.string.hk_status_in_progress),
                count = summary.inProgressRooms,
                bg = if (dark) DarkStatusAmberBg else StatusAmberBg,
                fg = if (dark) DarkStatusAmberText else StatusAmberText,
                modifier = Modifier.weight(1f).testTag("hk_summary_in_progress")
            )
            HkMiniTile(
                label = stringResource(R.string.hk_status_clean),
                count = summary.cleanRooms,
                bg = if (dark) DarkStatusEmeraldBg else StatusEmeraldBg,
                fg = if (dark) DarkStatusEmeraldText else StatusEmeraldText,
                modifier = Modifier.weight(1f).testTag("hk_summary_clean")
            )
            HkMiniTile(
                label = stringResource(R.string.hk_status_inspected),
                count = summary.inspectedRooms,
                bg = MaterialTheme.colorScheme.secondaryContainer,
                fg = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f).testTag("hk_summary_inspected")
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            StatusPill(
                text = "${summary.totalScheduledMinutes}m queued",
                tone = PillTone.NEUTRAL,
                icon = Icons.Rounded.Schedule
            )
            if (summary.unassignedTasks > 0) {
                StatusPill(
                    text = "${summary.unassignedTasks} unassigned",
                    tone = PillTone.AMBER,
                    icon = Icons.Rounded.Person
                )
            }
            if (summary.failedChecks > 0) {
                StatusPill(
                    text = "${summary.failedChecks} failed check(s)",
                    tone = PillTone.CORAL,
                    icon = Icons.Rounded.Warning
                )
            }
        }
    }
}

@Composable
private fun HkMiniTile(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HousekeepingShiftHeader(
    shift: HousekeepingShift,
    taskCount: Int,
    totalMinutes: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = shift.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = shift.hoursLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatusPill("$taskCount task(s) · ${totalMinutes}m", PillTone.NEUTRAL)
    }
}

@Composable
internal fun HousekeepingScheduleCard(
    task: HousekeepingTaskEntity,
    room: RoomEntity?,
    checklistItems: List<HousekeepingChecklistItemEntity>,
    todayIso: String,
    onOpenDetail: () -> Unit,
    onAdvance: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val doneCount = if (checklistItems.isNotEmpty()) checklistItems.count { it.isCompleted } else task.checklistCompleted
    val totalCount = if (checklistItems.isNotEmpty()) checklistItems.size else task.checklistTotal.coerceAtLeast(1)
    val failedCount = checklistItems.count { it.passedInspection == false }
    val progress = (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    val isUnassigned = task.assignee.isBlank() || task.assignee.equals("Unassigned", ignoreCase = true)
    val dateLabel = when (val d = task.scheduledDate.ifBlank { todayIso }) {
        todayIso -> "Today"
        else -> shortDate(d)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (failedCount > 0 || task.priority == "Urgent") 1.5.dp else 1.dp,
            color = if (failedCount > 0) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hk_task_card_${task.roomNumber}")
            .clickable(onClick = onOpenDetail)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (task.status == "Inspected") Icons.Rounded.Verified else Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text("Room ${task.roomNumber} · ${task.taskType}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$dateLabel · ${task.scheduledTime} · ${task.estimatedMinutes}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(task.priority, roomStatusTone(task.priority))
                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.testTag("hk_delete_${task.roomNumber}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove task",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                StatusPill(
                    text = if (isUnassigned) "Unassigned" else task.assignee,
                    tone = if (isUnassigned) PillTone.AMBER else PillTone.NEUTRAL,
                    icon = Icons.Rounded.Person
                )
                StatusPill(task.status, roomStatusTone(task.status))
                if (room != null) {
                    StatusPill(
                        "Rm ${room.cleanliness.replace('_', ' ').replaceFirstChar { it.uppercase() }}",
                        roomStatusTone(room.cleanliness)
                    )
                }
                if (failedCount > 0) {
                    StatusPill("$failedCount Rework", PillTone.CORAL, Icons.Rounded.Warning)
                }
            }

            if (task.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    task.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenDetail,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hk_open_checklist_${task.roomNumber}")
                ) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Checklist $doneCount/$totalCount")
                }
                if (task.status != "Inspected") {
                    Button(
                        onClick = onAdvance,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hk_advance_${task.roomNumber}")
                    ) {
                        Text(
                            when (task.status) {
                                "Pending" -> "Start"
                                "In Progress" -> "Mark Clean"
                                else -> "Inspect"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HousekeepingRoomStatusCard(
    room: RoomEntity,
    activeTask: HousekeepingTaskEntity?,
    onSetCleanliness: (String, String) -> Unit,
    onOpenTask: (HousekeepingTaskEntity) -> Unit,
    onScheduleTask: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth().testTag("hk_room_status_card_${room.number}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(room.number, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(room.roomType, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        room.activeGuestName?.let { "In-House: $it" } ?: "Floor ${room.floor} · Vacant",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(room.status.replace('_', ' ').replaceFirstChar { it.uppercase() }, roomStatusTone(room.status))
                    StatusPill(room.cleanliness.replace('_', ' ').replaceFirstChar { it.uppercase() }, roomStatusTone(room.cleanliness))
                }
            }

            if (activeTask != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTask(activeTask) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${activeTask.taskType} · ${activeTask.shift} ${activeTask.scheduledTime}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Staff: ${activeTask.assignee} · ${activeTask.checklistCompleted}/${activeTask.checklistTotal} done",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(activeTask.status, roomStatusTone(activeTask.status))
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = room.cleanliness == "dirty",
                    onClick = {
                        val nextStatus = if (room.status == "available") "cleaning" else room.status
                        onSetCleanliness(nextStatus, "dirty")
                    },
                    label = { Text("Dirty") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = room.cleanliness == "clean",
                    onClick = {
                        val nextStatus = if (room.status == "cleaning") "available" else room.status
                        onSetCleanliness(nextStatus, "clean")
                    },
                    label = { Text("Clean") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = room.cleanliness == "inspected",
                    onClick = {
                        val nextStatus = if (room.status == "cleaning") "available" else room.status
                        onSetCleanliness(nextStatus, "inspected")
                    },
                    label = { Text("Inspected") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                OutlinedButton(
                    onClick = onScheduleTask,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (activeTask != null) "Add Task" else "Schedule")
                }
            }
        }
    }
}

@Composable
internal fun HousekeepingStaffCard(
    workload: StaffWorkloadSummary,
    isFiltered: Boolean,
    onSelect: () -> Unit
) {
    val isUnassigned = workload.staffName.equals("Unassigned", ignoreCase = true)
    val initial = workload.staffName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isFiltered) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isFiltered) 1.5.dp else 1.dp,
            color = if (isFiltered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hk_staff_card_${workload.staffName.replace(' ', '_')}")
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isUnassigned) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isUnassigned) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(workload.staffName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    StatusPill("${workload.totalMinutes}m left", if (isUnassigned) PillTone.AMBER else PillTone.NEUTRAL)
                }
                Text(
                    "${workload.activeCount} active · ${workload.completedCount} clean · ${workload.inspectedCount} inspected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (workload.activeRoomNumbers.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        workload.activeRoomNumbers.forEach { rmNum ->
                            StatusPill("Rm $rmNum", if (isUnassigned) PillTone.AMBER else PillTone.GOLD)
                        }
                    }
                }
            }
        }
    }
}
