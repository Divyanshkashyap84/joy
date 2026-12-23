package com.aistudio.aihotelos.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.aistudio.aihotelos.data.RoleAuthManager
import com.aistudio.aihotelos.data.RoleAuthStoreState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AuditLogEntity
import com.aistudio.aihotelos.data.CityEventEntity
import com.aistudio.aihotelos.data.DiningOrderEntity
import com.aistudio.aihotelos.data.MenuItemEntity
import com.aistudio.aihotelos.data.NearbyAttractionEntity
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.RevenueRecommendationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.data.StaffRole
import com.aistudio.aihotelos.data.ThemeMode
import com.aistudio.aihotelos.ui.components.EmptyStateCard
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.calculateDiningGst
import com.aistudio.aihotelos.util.dayOffsetIso
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.relativeTimeAgo
import com.aistudio.aihotelos.util.shortDate
import java.util.UUID
import kotlin.math.roundToInt

@Composable
internal fun SubPageHeader(
    kicker: String,
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(kicker.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                }
            }
            if (trailing != null) {
                Box(modifier = Modifier.padding(end = 8.dp)) { trailing() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiningKdsView(
    rooms: List<RoomEntity>,
    menuItems: List<MenuItemEntity>,
    orders: List<DiningOrderEntity>,
    onPlaceOrder: (String, String, String, Double) -> Unit,
    onAdvanceOrder: (DiningOrderEntity) -> Unit,
    onToggleMenuAvailability: (MenuItemEntity) -> Unit,
    onSaveMenuItem: (MenuItemEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableStateOf("All") }
    var dietaryFilter by remember { mutableStateOf("All") }
    var kotFilter by remember { mutableStateOf("Active") }
    var targetRoomId by remember { mutableStateOf<String?>(null) }
    val cart = remember { mutableStateMapOf<String, Int>() }
    var showAddDishSheet by remember { mutableStateOf(false) }

    val orderableRooms = rooms.filter { it.status == "occupied" }.ifEmpty { rooms }
    val effectiveRoom = orderableRooms.firstOrNull { it.id == targetRoomId } ?: orderableRooms.firstOrNull()

    val cartEntries = menuItems.mapNotNull { item ->
        val qty = cart[item.id] ?: 0
        if (qty > 0) item to qty else null
    }
    val cartSubtotal = cartEntries.sumOf { (item, qty) -> item.price * qty }
    val cartGst = calculateDiningGst(cartSubtotal)

    val shownOrders = when (kotFilter) {
        "Active" -> orders.filter { it.status != "Served" }
        "All" -> orders
        else -> orders.filter { it.status == kotFilter }
    }

    val shownMenu = menuItems.filter { m ->
        val catOk = category == "All" || m.category == category
        val dietOk = dietaryFilter == "All" || m.dietaryTag == dietaryFilter
        catOk && dietOk
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader(
            kicker = "F&B Operations",
            title = "Dining & KDS",
            onBack = onBack,
            trailing = {
                Button(onClick = { showAddDishSheet = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Dish")
                }
            }
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(144.dp)) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dining_preview),
                            contentDescription = "Curated in-room dining tray",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF0E2522).copy(alpha = 0.86f)))
                            )
                        )
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Text("KITCHEN DISPLAY QUEUE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            Text("${orders.count { it.status != "Served" }} Active KOT Tickets", style = MaterialTheme.typography.titleLarge, color = Color(0xFFFCFBF4))
                        }
                    }
                }
            }

            item {
                Text("Kitchen Order Queue", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Active", "New", "Preparing", "Ready", "Served", "All").forEach { f ->
                        FilterChip(selected = kotFilter == f, onClick = { kotFilter = f }, label = { Text(f) })
                    }
                }
            }

            if (shownOrders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ShoppingBag,
                        title = "No $kotFilter kitchen tickets",
                        subtitle = "Add dishes to a room cart below to send a new KOT."
                    )
                }
            } else {
                items(shownOrders, key = { it.id }) { order ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Room ${order.roomNumber} · ${order.guestName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                StatusPill(order.status, roomStatusTone(order.status))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${formatInr(order.totalAmount)} · ${relativeTimeAgo(order.createdAt)}", style = MaterialTheme.typography.titleSmall)
                                if (order.status != "Served") {
                                    OutlinedButton(onClick = { onAdvanceOrder(order) }) {
                                        Text(
                                            when (order.status) {
                                                "New" -> "Start Prep"
                                                "Preparing" -> "Mark Ready"
                                                else -> "Mark Served"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Build Room Charge Cart", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    orderableRooms.forEach { r ->
                        FilterChip(
                            selected = effectiveRoom?.id == r.id,
                            onClick = { targetRoomId = r.id },
                            label = { Text("Rm ${r.number}") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("All", "Signature", "Mains", "Breakfast", "Beverages").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("All", "Veg", "Jain", "Vegan", "Non-Veg").forEach { d ->
                        FilterChip(selected = dietaryFilter == d, onClick = { dietaryFilter = d }, label = { Text(d) })
                    }
                }
            }

            items(shownMenu, key = { it.id }) { item ->
                val qty = cart[item.id] ?: 0
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (qty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    StatusPill(item.dietaryTag, if (item.dietaryTag == "Vegan" || item.dietaryTag == "Jain") PillTone.EMERALD else PillTone.NEUTRAL)
                                }
                                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${formatInr(item.price)} · ${item.prepMinutes}m", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                TextButton(onClick = { onToggleMenuAvailability(item) }) {
                                    Text(
                                        if (item.isAvailable) "86 Item" else "Restore",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (!item.isAvailable) {
                                StatusPill("Out of Stock", PillTone.CORAL)
                            } else if (qty == 0) {
                                Button(
                                    onClick = { cart[item.id] = 1 },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Add")
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        if (qty <= 1) cart.remove(item.id) else cart[item.id] = qty - 1
                                    }) { Icon(Icons.Rounded.Remove, contentDescription = "Remove one") }
                                    Text("$qty", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { cart[item.id] = qty + 1 }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Add one")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Sticky Order Cart Summary Bar
        if (cartEntries.isNotEmpty() && effectiveRoom != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Room ${effectiveRoom.number} · ${cartEntries.sumOf { it.second }} item(s)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Total ${formatInrExact(cartGst.totalWithTax)} incl. 5% GST",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { cart.clear() }) { Text("Clear") }
                        Button(onClick = {
                            val summary = cartEntries.joinToString { "${it.second}× ${it.first.name}" }
                            onPlaceOrder(effectiveRoom.number, effectiveRoom.activeGuestName ?: "Walk-in Guest", summary, cartSubtotal)
                            cart.clear()
                        }) { Text("Send KOT") }
                    }
                }
            }
        }
    }

    if (showAddDishSheet) {
        ModalBottomSheet(onDismissRequest = { showAddDishSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            AddDishSheet(
                onCancel = { showAddDishSheet = false },
                onSave = { item ->
                    onSaveMenuItem(item)
                    showAddDishSheet = false
                }
            )
        }
    }
}

@Composable
private fun AddDishSheet(onCancel: () -> Unit, onSave: (MenuItemEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Signature") }
    var dietary by remember { mutableStateOf("Veg") }
    var priceText by remember { mutableStateOf("650") }
    var prepText by remember { mutableStateOf("18") }
    var desc by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Add Menu Dish", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Dish Name *") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                label = { Text("Price (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = prepText,
                onValueChange = { prepText = it.filter { c -> c.isDigit() } },
                label = { Text("Prep Min") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Signature", "Mains", "Breakfast", "Beverages").forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Veg", "Jain", "Vegan", "Non-Veg").forEach { d ->
                FilterChip(selected = dietary == d, onClick = { dietary = d }, label = { Text(d) })
            }
        }
        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    onSave(
                        MenuItemEntity(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            category = category,
                            dietaryTag = dietary,
                            price = (priceText.toDoubleOrNull() ?: 500.0).coerceAtLeast(50.0),
                            prepMinutes = (prepText.toIntOrNull() ?: 15).coerceAtLeast(1),
                            description = desc.trim()
                        )
                    )
                },
                enabled = name.trim().length >= 2,
                modifier = Modifier.weight(1f)
            ) { Text("Save Dish") }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PropertyConfigView(
    config: PropertyConfigEntity?,
    attractions: List<NearbyAttractionEntity>,
    onSave: (PropertyConfigEntity) -> Unit,
    onSaveAttraction: (NearbyAttractionEntity) -> Unit,
    onDeleteAttraction: (NearbyAttractionEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(config) { mutableStateOf(config?.propertyName ?: "Horizon Grand Heritage Hotel") }
    var city by remember(config) { mutableStateOf(config?.city ?: "Ahmedabad") }
    var state by remember(config) { mutableStateOf(config?.state ?: "Gujarat") }
    var address by remember(config) { mutableStateOf(config?.address ?: "") }
    var phone by remember(config) { mutableStateOf(config?.phone ?: "") }
    var welcomeTitle by remember(config) { mutableStateOf(config?.welcomeTitle ?: "Welcome to your heritage sanctuary") }
    var wifiSsid by remember(config) { mutableStateOf(config?.wifiSsid ?: "HorizonGrand-Guest-5G") }
    var wifiSecurity by remember(config) { mutableStateOf(config?.wifiSecurity ?: "WPA3") }
    var wifiPassword by remember(config) { mutableStateOf(config?.wifiPassword ?: "HGH-Stay-2026!") }
    var wifiSpeed by remember(config) { mutableStateOf((config?.wifiBandwidthMbps ?: 500).toString()) }
    var checkInTime by remember(config) { mutableStateOf(config?.checkInTime ?: "14:00") }
    var checkOutTime by remember(config) { mutableStateOf(config?.checkOutTime ?: "11:00") }
    var gstNumber by remember(config) { mutableStateOf(config?.gstNumber ?: "") }
    var showAddPlace by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Concierge Config", "Property & Wi-Fi", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Identity, Address & Branding", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Property Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = welcomeTitle, onValueChange = { welcomeTitle = it }, label = { Text("Guest Welcome Greeting") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Street Address") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Front Desk Phone") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = checkInTime, onValueChange = { checkInTime = it }, label = { Text("Check-In") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = checkOutTime, onValueChange = { checkOutTime = it }, label = { Text("Check-Out") }, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = gstNumber, onValueChange = { gstNumber = it }, label = { Text("GSTIN Number") }, modifier = Modifier.fillMaxWidth())

                        HorizontalDivider()
                        Text("Stay-Verified Guest Wi-Fi", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = wifiSsid, onValueChange = { wifiSsid = it }, label = { Text("Wi-Fi SSID") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = wifiPassword, onValueChange = { wifiPassword = it }, label = { Text("Wi-Fi Password") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = wifiSecurity, onValueChange = { wifiSecurity = it }, label = { Text("Security (WPA3)") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = wifiSpeed,
                                onValueChange = { wifiSpeed = it.filter { c -> c.isDigit() } },
                                label = { Text("Mbps") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = {
                                onSave(
                                    PropertyConfigEntity(
                                        id = 1,
                                        propertyName = name.trim().ifBlank { "Horizon Grand Heritage Hotel" },
                                        city = city.trim(),
                                        state = state.trim(),
                                        address = address.trim(),
                                        phone = phone.trim(),
                                        checkInTime = checkInTime.trim(),
                                        checkOutTime = checkOutTime.trim(),
                                        wifiSsid = wifiSsid.trim(),
                                        wifiSecurity = wifiSecurity.trim().ifBlank { "WPA3" },
                                        wifiPassword = wifiPassword.trim(),
                                        wifiBandwidthMbps = wifiSpeed.toIntOrNull() ?: 500,
                                        welcomeTitle = welcomeTitle.trim(),
                                        gstNumber = gstNumber.trim()
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Configuration") }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Curated Nearby Places (${attractions.size})", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { showAddPlace = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Place")
                    }
                }
            }
            items(attractions, key = { it.id }) { place ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("${place.name} · ${place.distanceKm} km (${place.driveMinutes} min)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${place.category} · ${place.openingHours}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(place.conciergeTip, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { onDeleteAttraction(place) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove place", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddPlace) {
        ModalBottomSheet(onDismissRequest = { showAddPlace = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            AddAttractionSheet(
                onCancel = { showAddPlace = false },
                onSave = { item ->
                    onSaveAttraction(item)
                    showAddPlace = false
                }
            )
        }
    }
}

@Composable
private fun AddAttractionSheet(onCancel: () -> Unit, onSave: (NearbyAttractionEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("CULTURE") }
    var distanceText by remember { mutableStateOf("2.5") }
    var driveText by remember { mutableStateOf("10") }
    var hours by remember { mutableStateOf("09:00 – 19:00") }
    var tip by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Add Nearby Gem", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Place Name *") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("CULTURE", "LANDMARK", "DINING", "NATURE", "SHOPPING").forEach { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = distanceText, onValueChange = { distanceText = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Distance (km)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = driveText, onValueChange = { driveText = it.filter { c -> c.isDigit() } }, label = { Text("Drive (min)") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Opening Hours") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = tip, onValueChange = { tip = it }, label = { Text("Concierge Tip") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(
                onClick = {
                    onSave(
                        NearbyAttractionEntity(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            category = category,
                            distanceKm = distanceText.toDoubleOrNull() ?: 2.0,
                            driveMinutes = driveText.toIntOrNull() ?: 10,
                            openingHours = hours.trim(),
                            conciergeTip = tip.trim()
                        )
                    )
                },
                enabled = name.trim().length >= 2,
                modifier = Modifier.weight(1f)
            ) { Text("Save Place") }
        }
    }
}

@Composable
internal fun AuditLogsView(
    logs: List<AuditLogEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }

    val entityTypes = remember(logs) { listOf("All") + logs.map { it.entityType }.distinct().sorted() }
    val filtered = logs.filter { log ->
        val typeOk = filter == "All" || log.entityType == filter
        val q = search.trim().lowercase()
        val searchOk = q.isEmpty() || log.summary.lowercase().contains(q) || log.action.lowercase().contains(q) || log.actorRole.lowercase().contains(q)
        typeOk && searchOk
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader(
            kicker = "Security & Compliance",
            title = "Audit Trail",
            onBack = onBack,
            trailing = {
                IconButton(onClick = {
                    val report = buildString {
                        appendLine("AI Hotel OS — Audit Trail Export (${filtered.size} entries)")
                        filtered.forEach { l ->
                            appendLine("[${relativeTimeAgo(l.createdAt)}] ${l.entityType} | ${l.actorRole} | ${l.action} — ${l.summary}")
                        }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export Audit Log"))
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Export audit log")
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search action, summary, or role…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    entityTypes.forEach { type ->
                        FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(type) })
                    }
                }
            }
            items(filtered, key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(log.entityType, PillTone.NEUTRAL)
                            Text("${log.actorRole} · ${relativeTimeAgo(log.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(log.action, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
internal fun RoleAndThemeView(
    activeRole: StaffRole,
    roleAuthState: RoleAuthStoreState,
    isDemoMode: Boolean,
    themeMode: ThemeMode,
    onSelectRole: (StaffRole) -> Unit,
    onOpenLogin: (String) -> Unit,
    onSignOut: () -> Unit,
    onAdminResetPassword: (targetEmail: String, newPassword: String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onResetDemoData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmReset by remember { mutableStateOf(false) }
    var resetPasswordRole by remember { mutableStateOf<StaffRole?>(null) }
    var newStaffPassword by remember { mutableStateOf("") }
    val isPrivilegedAdmin = (roleAuthState.signedInRole == StaffRole.SUPER_ADMIN || roleAuthState.signedInRole == StaffRole.HOTEL_OWNER)

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubPageHeader("Access & Style", "Role, Login & Appearance", onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Session & Sign-In Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Account Session", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = if (roleAuthState.signedInEmail != null) "Signed In" else "Not Locked",
                                tone = if (roleAuthState.signedInEmail != null) PillTone.EMERALD else PillTone.AMBER
                            )
                        }
                        Text(
                            text = if (roleAuthState.signedInEmail != null) {
                                "${roleAuthState.signedInEmail} · ${activeRole.displayLabel} (L${activeRole.rank})"
                            } else {
                                "No account password claimed yet. Tap Sign In to set up salted PBKDF2 protection for your role accounts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onOpenLogin(activeRole.directoryEmail) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (roleAuthState.signedInEmail != null) "Switch Account" else "Sign In / Setup")
                            }
                            if (roleAuthState.signedInEmail != null) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lock")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { m ->
                                FilterChip(selected = themeMode == m, onClick = { onSelectTheme(m) }, label = { Text(m.label) })
                            }
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("View-Only Demo Mode", style = MaterialTheme.typography.titleSmall)
                                Text("Block saves & edits while showcasing the workspace", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = isDemoMode, onCheckedChange = onToggleDemoMode)
                        }
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { confirmReset = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Demo Property Data")
                        }
                    }
                }
            }

            item { Text("Active Staff Roles (${StaffRole.entries.size} Levels · Current L${activeRole.rank}/8)", style = MaterialTheme.typography.titleMedium) }
            items(StaffRole.entries) { role ->
                val selected = activeRole == role
                val hasPw = roleAuthState.hasPassword(role.directoryEmail)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${role.displayLabel} (L${role.rank} · ${role.accessLevel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(role.directoryEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(role.permissionsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                StatusPill("Active", PillTone.EMERALD)
                            } else {
                                TextButton(
                                    onClick = {
                                        if (isPrivilegedAdmin && role.rank <= (roleAuthState.signedInRole.rank)) {
                                            onSelectRole(role)
                                        } else {
                                            onOpenLogin(role.directoryEmail)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (hasPw && !isPrivilegedAdmin) "Sign In" else "Switch")
                                }
                            }
                        }
                        if (isPrivilegedAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(if (hasPw) "Password Set" else "Password Unclaimed", if (hasPw) PillTone.EMERALD else PillTone.NEUTRAL)
                                TextButton(
                                    onClick = {
                                        newStaffPassword = ""
                                        resetPasswordRole = role
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (hasPw) "Reset Password" else "Set Password")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset Property Snapshot?") },
            text = { Text("This clears local changes and restores the default Horizon Grand Heritage Hotel seed records.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmReset = false; onResetDemoData() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset Data") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }

    resetPasswordRole?.let { target ->
        val pwValidation = RoleAuthManager.validateNewPassword(newStaffPassword)
        AlertDialog(
            onDismissRequest = { resetPasswordRole = null },
            title = { Text("Set Password · ${target.displayLabel}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.directoryEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = newStaffPassword,
                        onValueChange = { newStaffPassword = it },
                        label = { Text("New Password (min 8 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        supportingText = {
                            if (newStaffPassword.isNotEmpty() && pwValidation != null) {
                                Text(pwValidation, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAdminResetPassword(target.directoryEmail, newStaffPassword)
                        resetPasswordRole = null
                        newStaffPassword = ""
                    },
                    enabled = pwValidation == null
                ) { Text("Save Password") }
            },
            dismissButton = { TextButton(onClick = { resetPasswordRole = null }) { Text("Cancel") } }
        )
    }
}
