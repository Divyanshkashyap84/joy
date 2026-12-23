package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DeepSidebarForest

enum class GuideDestination {
    SMART_SCAN,
    ROOMS,
    DESK,
    CHANNELS,
    AI_MANAGER
}

private data class GuideStep(
    val number: String,
    val title: String,
    val whereLabel: String,
    val description: String,
    val tip: String,
    val icon: ImageVector,
    val destination: GuideDestination,
    val actionLabel: String
)

private val DAILY_GUIDE_STEPS = listOf(
    GuideStep(
        number = "01",
        title = "Check In Guests Fast",
        whereLabel = "Home → Scan ID",
        description = "Tap Scan ID to read Passport, Aadhaar (masked), DL, PAN, or Voter ID offline and auto-fill the guest profile.",
        tip = "Fields below 95% confidence ask for a quick checkbox review before check-in.",
        icon = Icons.Rounded.DocumentScanner,
        destination = GuideDestination.SMART_SCAN,
        actionLabel = "Scan an ID"
    ),
    GuideStep(
        number = "02",
        title = "Track Rooms & Turnover",
        whereLabel = "Rooms tab",
        description = "Update rooms between Available, Occupied, Cleaning, and Maintenance, and assign housekeeping or repair tickets.",
        tip = "Use the Dashboard flow bar to jump straight into pending rooms.",
        icon = Icons.Rounded.CleaningServices,
        destination = GuideDestination.ROOMS,
        actionLabel = "Open Rooms"
    ),
    GuideStep(
        number = "03",
        title = "Manage Bookings & GST Bills",
        whereLabel = "Desk tab",
        description = "Create walk-in or advance bookings, manage guest profiles, collect payments, and issue GST invoices.",
        tip = "Search guests cleanly or reassign rooms right from the booking card.",
        icon = Icons.Rounded.CalendarMonth,
        destination = GuideDestination.DESK,
        actionLabel = "Open Desk"
    ),
    GuideStep(
        number = "04",
        title = "Sync OTAs, Market & WhatsApp",
        whereLabel = "Suite tab",
        description = "Everything for growth lives together in Suite — grouped cleanly into Guests, Revenue, and Setup.",
        tip = "Send booking confirmations or check live alerts from one hub.",
        icon = Icons.Rounded.Sync,
        destination = GuideDestination.CHANNELS,
        actionLabel = "Open Channels"
    ),
    GuideStep(
        number = "05",
        title = "Ask AI Manager Anytime",
        whereLabel = "AI Manager tab",
        description = "Ask about occupancy, room pricing, or guest operations in plain English — works offline too with zero API key needed.",
        tip = "Switch between Hybrid, On-Device Gemma, or Cloud AI at the top of the chat.",
        icon = Icons.Rounded.AutoAwesome,
        destination = GuideDestination.AI_MANAGER,
        actionLabel = "Try AI Manager"
    )
)

@Composable
fun AppGuideDialog(
    activeRole: StaffRole,
    onJumpTo: (GuideDestination) -> Unit,
    onFinish: () -> Unit
) {
    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Editorial Top Header
                Surface(
                    color = DeepSidebarForest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF0E2623), DeepSidebarForest)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill("QUICK START GUIDE", PillTone.GOLD)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = onFinish, modifier = Modifier.testTag("app_guide_skip_button")) {
                                        Text("Skip", color = ChampagneGold)
                                    }
                                    IconButton(onClick = onFinish) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Close guide",
                                            tint = Color(0xFFFCFBF4)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Run Your Hotel in 5 Clear Steps",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFCFBF4)
                            )
                            Text(
                                text = "You're signed in as ${activeRole.displayLabel}. Follow this daily order — every advanced tool stays neatly tucked away until you need it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5DED4)
                            )
                        }
                    }
                }

                // Sequence Cards
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(DAILY_GUIDE_STEPS, key = { _, s -> s.number }) { _, step ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpTo(step.destination) }
                                .testTag("guide_step_${step.number}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = step.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "STEP ${step.number} · ${step.whereLabel.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = step.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = step.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tip: ${step.tip}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(
                                        onClick = { onJumpTo(step.destination) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(step.actionLabel)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Reopen this guide anytime by tapping the ? icon on Home or in Suite → How to Use.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                }

                // Bottom CTA
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .heightIn(min = 48.dp)
                            .testTag("app_guide_done_button")
                    ) {
                        Text("Got It · Start Using AI Hotel OS")
                    }
                }
            }
        }
    }
}
