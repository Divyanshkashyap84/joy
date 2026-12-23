package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.ChannelManagerState
import com.aistudio.aihotelos.data.ConnectorHealth
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold

private data class EngineStatusItem(
    val number: String,
    val name: String,
    val status: String,
    val tone: PillTone,
    val note: String
)

@Composable
internal fun ChannelReadinessTab(
    rooms: List<RoomEntity>,
    propertyConfig: PropertyConfigEntity?,
    attractions: List<NearbyAttractionEntity>,
    state: ChannelManagerState
) {
    val contentChecks = listOf(
        "Property Name & Branding" to !propertyConfig?.propertyName.isNullOrBlank(),
        "Full Street Address & City" to (propertyConfig != null && propertyConfig.address.isNotBlank() && propertyConfig.city.isNotBlank()),
        "Front Desk Phone" to (propertyConfig != null && propertyConfig.phone.isNotBlank()),
        "GSTIN Tax Registration" to (propertyConfig != null && propertyConfig.gstNumber.isNotBlank()),
        "Guest Wi-Fi Credentials" to (propertyConfig != null && propertyConfig.wifiSsid.isNotBlank()),
        "Check-In / Out Policies" to (propertyConfig != null && propertyConfig.checkInTime.isNotBlank() && propertyConfig.checkOutTime.isNotBlank()),
        "Room Inventory Loaded (${rooms.size})" to rooms.isNotEmpty(),
        "Nearby Attractions Guide (${attractions.size})" to attractions.isNotEmpty()
    )
    val contentScorePct = (contentChecks.count { it.second } * 100) / contentChecks.size

    val engineMatrix = listOf(
        EngineStatusItem("01", "Universal OTA Adapter Architecture", "Sandbox", PillTone.AMBER, "18 connectors modeled; live APIs require partner approval"),
        EngineStatusItem("02", "Centralized Inventory Ledger", "Live Local", PillTone.EMERALD, "Room DB atomic reservations + sellable calculation"),
        EngineStatusItem("03", "Real-Time ARI Synchronization", "Sandbox", PillTone.AMBER, "Local outbox + idempotency & version guards active"),
        EngineStatusItem("04", "Reservation Lifecycle Mgmt", "Live Local", PillTone.EMERALD, "Check-in/out/cancel/move triggers outbox ARI events"),
        EngineStatusItem("05", "Overbooking Risk Protection", "Live Local", PillTone.EMERALD, "Buffer slider + emergency stop-sell broadcast"),
        EngineStatusItem("06", "Room & Rate-Plan Mapping", "AI Live", PillTone.EMERALD, "Gemini mapping audit + conflict blocks connector"),
        EngineStatusItem("07", "Pricing & Restrictions Calendar", "Live Local", PillTone.EMERALD, "7-day grid, bulk edits, CTA/CTD, min-stay & Undo"),
        EngineStatusItem("08", "Durable Queue & Auto Retries", "Live Local", PillTone.EMERALD, "Idempotency dedupe + stale version rejection"),
        EngineStatusItem("09", "Reservation & Inventory Recon", "Partial", PillTone.AMBER, "Local Room ledger synced; external OTA pull pending"),
        EngineStatusItem("10", "Self-Healing Connectivity", "Live Local", PillTone.EMERALD, "Retries transient 429; escalates 401 & mapping faults"),
        EngineStatusItem("11", "Live Channel Health Monitor", "Sandbox", PillTone.AMBER, "Latency, queue depth & Gemini SRE diagnostics"),
        EngineStatusItem("12", "AI Revenue Management", "AI Live", PillTone.EMERALD, "Gemini Market Intel forecasts + per-event pricing"),
        EngineStatusItem("13", "Channel Profitability Engine", "Live Local", PillTone.EMERALD, "Net RevPAR calculator & channel ranking active"),
        EngineStatusItem("14", "Financial Settlement Recon", "Partial", PillTone.AMBER, "Local ledger & mark-reconciled; bank/OTA feed pending"),
        EngineStatusItem("15", "Rate Parity Monitoring", "Sandbox", PillTone.AMBER, "Sample parity checks; live metasearch scrape pending"),
        EngineStatusItem("16", "Promotion Management", "Live Local", PillTone.EMERALD, "Promo CRUD + active discount-stacking detector"),
        EngineStatusItem("17", "Property Content Distribution", "Live Local", PillTone.EMERALD, "$contentScorePct% ready; push requires live OTA APIs"),
        EngineStatusItem("18", "PMS & Direct Booking Flow", "Live Local", PillTone.EMERALD, "Built-in Room PMS & direct booking desk active"),
        EngineStatusItem("19", "Multi-Property Enterprise", "Planned", PillTone.NEUTRAL, "Single property active; cloud tenancy backend required"),
        EngineStatusItem("20", "Multilingual AI Operations", "AI Live", PillTone.EMERALD, "English / Hindi / Gujarati preview-and-confirm tools")
    )

    val deadLetters = state.syncQueue.count { it.status == "Dead Letter" }
    val healed = state.syncQueue.count { it.status == "Healed" }
    val blockedChannels = state.connectors.count {
        it.health == ConnectorHealth.AUTH_EXPIRED || it.health == ConnectorHealth.MAPPING_CONFLICT
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Honest Release Gate Banner
        item {
            Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF2B2014), Color(0xFF47311B))))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("DSCYBER RELEASE GATE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            StatusPill("NOT PROD-READY", PillTone.CORAL)
                        }
                        Text(
                            "Local distribution, inventory guards, rate undo, Room audit logging, and Gemini AI engines are live on-device. Commercial production release requires authorized OTA partner approvals (Booking.com / Expedia), server-side credential vaults, and multi-tenant backend APIs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF7F2E8)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            GateStat("Content Ready", "$contentScorePct%")
                            GateStat("Blocked OTA", "$blockedChannels")
                            GateStat("Dead Letters", "$deadLetters")
                            GateStat("Self-Healed", "$healed")
                        }
                    }
                }
            }
        }

        // Active Property / Multi-Property Status
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Portfolio & Content Readiness", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Active Property: ${propertyConfig?.propertyName ?: "Horizon Grand Heritage Hotel"} (${propertyConfig?.city ?: "Ahmedabad"}) · Single-property local DB. Chain tenancy requires cloud backend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    contentChecks.forEach { (label, ok) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("20-Engine Development Register", style = MaterialTheme.typography.titleMedium)
            }
        }

        items(engineMatrix, key = { it.number }) { e ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${e.number}. ${e.name}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(e.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(e.status, e.tone)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun GateStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChampagneGold.copy(alpha = 0.85f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFCFBF4))
    }
}
