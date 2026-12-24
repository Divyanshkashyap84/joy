package com.aistudio.aihotelos.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.FolioLineCategory
import com.aistudio.aihotelos.data.GuestEntity
import com.aistudio.aihotelos.data.GuestFolioHelper
import com.aistudio.aihotelos.data.GuestFolioSummary
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.PaymentMethodOption
import com.aistudio.aihotelos.data.PropertyConfigEntity
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.util.formatInr
import com.aistudio.aihotelos.util.formatInrExact
import com.aistudio.aihotelos.util.shortDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestFolioSheet(
    propertyConfig: PropertyConfigEntity?,
    rooms: List<RoomEntity>,
    guests: List<GuestEntity>,
    invoices: List<InvoiceEntity>,
    reservations: List<ReservationEntity>,
    preselectedRoom: RoomEntity? = null,
    preselectedGuest: GuestEntity? = null,
    onMarkInvoicePaid: ((InvoiceEntity, String) -> Unit)? = null,
    onSettleFolio: ((invoiceIds: List<String>, paymentMethod: String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allActiveFolios = remember(rooms, guests, invoices, reservations) {
        GuestFolioHelper.resolveAllActiveFolios(rooms, guests, invoices, reservations)
    }

    var selectedRoomNumber by remember(preselectedRoom, allActiveFolios) {
        mutableStateOf(
            preselectedRoom?.number
                ?: allActiveFolios.firstOrNull()?.roomNumber
                ?: rooms.firstOrNull()?.number
        )
    }
    var selectedCategory by remember { mutableStateOf<FolioLineCategory?>(null) }
    var settlementTarget by remember { mutableStateOf<List<InvoiceEntity>?>(null) }

    val selectedRoom = remember(selectedRoomNumber, rooms) {
        rooms.firstOrNull { it.number == selectedRoomNumber } ?: preselectedRoom
    }
    val selectedGuest = remember(selectedRoom, guests, preselectedGuest) {
        selectedRoom?.activeGuestName?.let { name ->
            guests.firstOrNull { it.fullName.equals(name, ignoreCase = true) }
        } ?: preselectedGuest
    }

    val folio = remember(selectedRoom, selectedGuest, invoices, reservations) {
        GuestFolioHelper.buildGuestFolio(
            room = selectedRoom,
            guest = selectedGuest,
            invoices = invoices,
            reservations = reservations
        )
    }

    val shownLines = remember(folio.lines, selectedCategory) {
        if (selectedCategory == null) folio.lines
        else folio.lines.filter { it.category == selectedCategory }
    }

    val canSettle = onSettleFolio != null || onMarkInvoicePaid != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.folio_sheet_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.folio_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        val receipt = GuestFolioHelper.buildShareableReceiptText(folio, propertyConfig) { amt ->
                            formatInrExact(amt)
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, receipt)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Guest Folio"))
                    },
                    modifier = Modifier.testTag("folio_share_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share digital receipt")
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("folio_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            // Room / Folio Switcher
            if (allActiveFolios.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    allActiveFolios.forEach { f ->
                        val rm = f.roomNumber ?: return@forEach
                        val label = "Rm $rm · ${f.guestName.substringBefore(' ')}" +
                            if (f.balanceDue > 0) " (${formatInr(f.balanceDue)})" else ""
                        FilterChip(
                            selected = selectedRoomNumber == rm,
                            onClick = { selectedRoomNumber = rm },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("folio_room_chip_$rm")
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Editorial Balance Hero Card
                item {
                    FolioHeroSummaryCard(folio = folio)
                }

                // Category Filters
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${folio.lines.size})") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("folio_cat_all")
                        )
                        FolioLineCategory.entries.forEach { cat ->
                            val count = folio.lines.count { it.category == cat }
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text("${cat.label.substringBefore(' ')} ($count)") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("folio_cat_${cat.id}")
                            )
                        }
                    }
                }

                if (shownLines.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                ) {
                                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                }
                                Text("No charges posted yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Room stays and restaurant orders appear here in real time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(shownLines, key = { it.invoice.id }) { line ->
                        val inv = line.invoice
                        val isOpen = inv.status.equals("open", ignoreCase = true)
                        val icon = when (line.category) {
                            FolioLineCategory.ROOM -> Icons.Rounded.Hotel
                            FolioLineCategory.DINING -> Icons.Rounded.Restaurant
                            FolioLineCategory.OTHER -> Icons.Rounded.ReceiptLong
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                1.dp,
                                if (isOpen) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("folio_line_${inv.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(inv.invoiceNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            StatusPill(
                                                if (isOpen) "Due" else "Paid",
                                                if (isOpen) PillTone.AMBER else PillTone.EMERALD
                                            )
                                        }
                                        Text(
                                            text = "${line.category.label} · ${shortDate(inv.createdDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(inv.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Base ${formatInrExact(inv.baseAmount)} + ${inv.gstPercent}% GST (${formatInrExact(inv.gstAmount)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatInrExact(inv.totalAmount),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (isOpen && canSettle) {
                                        OutlinedButton(
                                            onClick = { settlementTarget = listOf(inv) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("folio_pay_line_${inv.id}")
                                        ) {
                                            Text("Pay Bill")
                                        }
                                    } else if (!isOpen) {
                                        Text(
                                            text = GuestFolioHelper.paymentMethodLabel(inv.paymentMethod),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
            }

            // Sticky Settlement Footer
            if (folio.balanceDue > 0.0 && canSettle) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("folio_settle_footer")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Balance Due (${folio.openInvoiceCount} bill${if (folio.openInvoiceCount == 1) "" else "s"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = formatInrExact(folio.balanceDue),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Button(
                            onClick = { settlementTarget = folio.openInvoices },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("folio_settle_full_button")
                        ) {
                            Text("Settle Full Bill")
                        }
                    }
                }
            }
        }
    }

    settlementTarget?.let { targetInvoices ->
        if (targetInvoices.isNotEmpty()) {
            SettleFolioDialog(
                guestName = folio.guestName,
                roomNumber = folio.roomNumber,
                invoicesToSettle = targetInvoices,
                onConfirm = { method ->
                    if (onSettleFolio != null) {
                        onSettleFolio(targetInvoices.map { it.id }, method)
                    } else if (onMarkInvoicePaid != null) {
                        targetInvoices.forEach { onMarkInvoicePaid(it, method) }
                    }
                    settlementTarget = null
                },
                onDismiss = { settlementTarget = null }
            )
        }
    }
}

@Composable
private fun FolioHeroSummaryCard(folio: GuestFolioSummary) {
    val isSettled = folio.balanceDue <= 0.0
    Surface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0E3A30),
                            Color(0xFF175544),
                            Color(0xFF1F6E57)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSettled) "ALL CHARGES SETTLED" else "REAL-TIME BALANCE DUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Text(
                            text = formatInrExact(folio.balanceDue),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCFBF4)
                        )
                    }
                    if (isSettled) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "All settled",
                            tint = ChampagneGold,
                            modifier = Modifier.size(30.dp)
                        )
                    } else if (!folio.roomNumber.isNullOrBlank()) {
                        StatusPill("Rm ${folio.roomNumber}", PillTone.GOLD)
                    }
                }

                Text(
                    text = buildString {
                        append(folio.guestName)
                        if (!folio.roomType.isNullOrBlank()) append(" · ${folio.roomType}")
                        if (!folio.checkIn.isNullOrBlank() && !folio.checkOut.isNullOrBlank()) {
                            append(" · ${shortDate(folio.checkIn)} – ${shortDate(folio.checkOut)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFCFBF4).copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FolioMiniStat("Room", formatInr(folio.roomChargesTotal), Modifier.weight(1f))
                    FolioMiniStat("Dining", formatInr(folio.diningChargesTotal), Modifier.weight(1f))
                    FolioMiniStat("GST", formatInr(folio.totalGst), Modifier.weight(1f))
                    FolioMiniStat("Paid", formatInr(folio.paidTotal), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FolioMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChampagneGold.copy(alpha = 0.9f),
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFFCFBF4),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettleFolioDialog(
    guestName: String,
    roomNumber: String?,
    invoicesToSettle: List<InvoiceEntity>,
    onConfirm: (paymentMethod: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethodOption.UPI) }
    val totalAmount = remember(invoicesToSettle) { invoicesToSettle.sumOf { it.totalAmount } }
    val totalGst = remember(invoicesToSettle) { invoicesToSettle.sumOf { it.gstAmount } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (invoicesToSettle.size == 1) "Settle ${invoicesToSettle.first().invoiceNumber}"
                else "Settle ${invoicesToSettle.size} Folio Bills"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$guestName${roomNumber?.let { " · Room $it" }.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Payable Now", style = MaterialTheme.typography.labelSmall)
                            Text("Incl. GST ${formatInrExact(totalGst)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = formatInrExact(totalAmount),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text("Select Payment Method", style = MaterialTheme.typography.labelLarge)
                PaymentMethodOption.entries.forEach { method ->
                    val icon = when (method) {
                        PaymentMethodOption.UPI -> Icons.Rounded.AccountBalanceWallet
                        PaymentMethodOption.CARD -> Icons.Rounded.CreditCard
                        PaymentMethodOption.BANK -> Icons.Rounded.AccountBalance
                        PaymentMethodOption.CASH -> Icons.Rounded.Payments
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedMethod = method }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("folio_payment_method_${method.id}")
                    ) {
                        RadioButton(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method }
                        )
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(method.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(method.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMethod.id) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("folio_confirm_payment_button")
            ) {
                Text("Confirm Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
