package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.ReservationFilter
import com.aistudio.aihotelos.data.ReservationTracker
import com.aistudio.aihotelos.data.ReservationTrackingSummary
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

/**
 * Interactive front-desk status strip showing Arrivals, Due Out, In-House, and Overdue counts.
 * Tapping a tile toggles the matching filter directly.
 */
@Composable
internal fun ReservationStatusTrackerStrip(
    summary: ReservationTrackingSummary,
    selectedFilter: ReservationFilter,
    onSelectFilter: (ReservationFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrackerTile(
            label = stringResource(R.string.res_tracker_arrivals),
            count = summary.arrivalsToday,
            icon = Icons.Rounded.Login,
            selected = selectedFilter == ReservationFilter.ARRIVALS,
            accentBg = if (dark) DarkStatusEmeraldBg else StatusEmeraldBg,
            accentFg = if (dark) DarkStatusEmeraldText else StatusEmeraldText,
            onClick = {
                onSelectFilter(if (selectedFilter == ReservationFilter.ARRIVALS) ReservationFilter.ALL else ReservationFilter.ARRIVALS)
            },
            modifier = Modifier.weight(1f).testTag("tracker_tile_arrivals")
        )
        TrackerTile(
            label = stringResource(R.string.res_tracker_due_out),
            count = summary.dueOutToday,
            icon = Icons.Rounded.Logout,
            selected = selectedFilter == ReservationFilter.DUE_OUT,
            accentBg = if (dark) DarkStatusAmberBg else StatusAmberBg,
            accentFg = if (dark) DarkStatusAmberText else StatusAmberText,
            onClick = {
                onSelectFilter(if (selectedFilter == ReservationFilter.DUE_OUT) ReservationFilter.ALL else ReservationFilter.DUE_OUT)
            },
            modifier = Modifier.weight(1f).testTag("tracker_tile_due_out")
        )
        TrackerTile(
            label = stringResource(R.string.res_tracker_in_house),
            count = summary.inHouse,
            icon = Icons.Rounded.Hotel,
            selected = selectedFilter == ReservationFilter.IN_HOUSE,
            accentBg = MaterialTheme.colorScheme.secondaryContainer,
            accentFg = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = {
                onSelectFilter(if (selectedFilter == ReservationFilter.IN_HOUSE) ReservationFilter.ALL else ReservationFilter.IN_HOUSE)
            },
            modifier = Modifier.weight(1f).testTag("tracker_tile_in_house")
        )
        TrackerTile(
            label = stringResource(R.string.res_tracker_overdue),
            count = summary.totalOverdue,
            icon = Icons.Rounded.Warning,
            selected = selectedFilter == ReservationFilter.OVERDUE,
            accentBg = if (summary.totalOverdue > 0) {
                if (dark) DarkStatusCoralBg else StatusCoralBg
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            accentFg = if (summary.totalOverdue > 0) {
                if (dark) DarkStatusCoralText else StatusCoralText
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            onClick = {
                onSelectFilter(if (selectedFilter == ReservationFilter.OVERDUE) ReservationFilter.ALL else ReservationFilter.OVERDUE)
            },
            modifier = Modifier.weight(1f).testTag("tracker_tile_overdue")
        )
    }
}

@Composable
private fun TrackerTile(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    accentBg: androidx.compose.ui.graphics.Color,
    accentFg: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentBg else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentFg else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accentFg else MaterialTheme.colorScheme.onSurface
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentBg)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentFg,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) accentFg else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 4-stage visual progress bar for reservation status tracking:
 * Pending -> Confirmed -> Checked In -> Checked Out.
 */
@Composable
internal fun ReservationProgressStepper(
    status: String,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val activeStep = ReservationTracker.progressStep(status)
    val dark = LocalIsDarkTheme.current

    if (activeStep < 0) {
        val bg = if (dark) DarkStatusCoralBg else StatusCoralBg
        val fg = if (dark) DarkStatusCoralText else StatusCoralText
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bg,
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Block, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                Text(
                    text = if (status == "no_show") "Marked No-Show · Open folio voided" else "Reservation Cancelled · Open folio voided",
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    val steps = listOf("Pending", "Confirmed", "Checked In", "Checked Out")
    val completeColor = if (dark) DarkStatusEmeraldText else StatusEmeraldText
    val activeColor = MaterialTheme.colorScheme.primary
    val idleTrack = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    if (compact) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            steps.forEachIndexed { idx, _ ->
                val filled = idx <= activeStep
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            when {
                                idx < activeStep -> completeColor
                                idx == activeStep -> activeColor
                                else -> idleTrack
                            }
                        )
                )
            }
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = "Step ${activeStep + 1}/4",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "STAY LIFECYCLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.forEachIndexed { idx, label ->
                        val isDone = idx < activeStep
                        val isCurrent = idx == activeStep
                        val circleColor = when {
                            isDone -> completeColor
                            isCurrent -> activeColor
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val contentColor = when {
                            isDone || isCurrent -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(circleColor)
                            ) {
                                if (isDone || (isCurrent && idx == steps.lastIndex)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent || isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < steps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .weight(0.45f)
                                    .height(2.dp)
                                    .background(if (idx < activeStep) completeColor else idleTrack)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Confirmation dialog guarding destructive reservation transitions (Cancel / No-Show).
 */
@Composable
internal fun ReservationStatusActionDialog(
    reservation: ReservationEntity,
    targetStatus: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isNoShow = targetStatus == "no_show"
    val title = if (isNoShow) "Mark Reservation No-Show?" else "Cancel Reservation?"
    val body = buildString {
        append(reservation.guestName)
        append(" (${reservation.reference}")
        reservation.roomNumber?.let { append(" · Room $it") }
        append(") will be marked ")
        append(ReservationTracker.statusDisplayLabel(targetStatus))
        append(". ")
        if (reservation.status == "checked_in") {
            append("The occupied room will be moved to Cleaning and any open linked invoice will be voided.")
        } else {
            append("Any open linked invoice will be voided and the room dates will reopen immediately.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_status_change_button")
            ) {
                Text(if (isNoShow) "Mark No-Show" else "Cancel Booking")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Keep Booking")
            }
        }
    )
}
