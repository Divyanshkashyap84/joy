package com.aistudio.aihotelos.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.DarkStatusAmberBg
import com.aistudio.aihotelos.ui.theme.DarkStatusAmberText
import com.aistudio.aihotelos.ui.theme.DarkStatusCoralBg
import com.aistudio.aihotelos.ui.theme.DarkStatusCoralText
import com.aistudio.aihotelos.ui.theme.DarkStatusEmeraldBg
import com.aistudio.aihotelos.ui.theme.DarkStatusEmeraldText
import com.aistudio.aihotelos.ui.theme.StatusAmberBg
import com.aistudio.aihotelos.ui.theme.StatusAmberText
import com.aistudio.aihotelos.ui.theme.StatusCoralBg
import com.aistudio.aihotelos.ui.theme.StatusCoralText
import com.aistudio.aihotelos.ui.theme.StatusEmeraldBg
import com.aistudio.aihotelos.ui.theme.StatusEmeraldText
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.ui.theme.StatusSlateBg
import com.aistudio.aihotelos.ui.theme.StatusSlateText
import kotlin.math.abs

enum class PillTone { EMERALD, AMBER, CORAL, NEUTRAL, GOLD }

@Composable
fun BrandWordmark(onDark: Boolean = true, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = "AI Hotel OS emblem",
            tint = ChampagneGold,
            modifier = Modifier.size(24.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "AI Hotel ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (onDark) Color(0xFFFFFCF4) else MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "OS",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal,
                color = ChampagneGold
            )
        }
    }
}

@Composable
fun EditorialSectionHeader(
    kicker: String? = null,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!kicker.isNullOrBlank()) {
                Text(
                    text = kicker.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    tone: PillTone = PillTone.NEUTRAL,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val dark = LocalIsDarkTheme.current
    val (bg, fg) = when (tone) {
        PillTone.EMERALD -> if (dark) DarkStatusEmeraldBg to DarkStatusEmeraldText else StatusEmeraldBg to StatusEmeraldText
        PillTone.AMBER -> if (dark) DarkStatusAmberBg to DarkStatusAmberText else StatusAmberBg to StatusAmberText
        PillTone.CORAL -> if (dark) DarkStatusCoralBg to DarkStatusCoralText else StatusCoralBg to StatusCoralText
        PillTone.GOLD -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PillTone.NEUTRAL -> if (dark) MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant else StatusSlateBg to StatusSlateText
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GuestLoyaltyBadge(tier: String) {
    val (label, tone) = when (tier.lowercase()) {
        "platinum" -> "Platinum" to PillTone.EMERALD
        "gold" -> "Gold" to PillTone.GOLD
        "silver" -> "Silver" to PillTone.NEUTRAL
        else -> "Standard" to PillTone.NEUTRAL
    }
    StatusPill(text = label, tone = tone)
}

@Composable
fun GuestFlagsRow(vip: Boolean, blacklisted: Boolean, corporate: Boolean) {
    if (!vip && !blacklisted && !corporate) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (vip) StatusPill("VIP", PillTone.GOLD, Icons.Rounded.WorkspacePremium)
        if (corporate) StatusPill("Corporate", PillTone.NEUTRAL, Icons.Rounded.Business)
        if (blacklisted) StatusPill("Blocked", PillTone.CORAL, Icons.Rounded.Block)
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentDotColor: Color? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (accentDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(accentDotColor, CircleShape)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RevenueTrendChart(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val goldDot = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val fillTop = lineColor.copy(alpha = 0.22f)
    val fillBottom = lineColor.copy(alpha = 0.0f)

    Canvas(modifier = modifier.fillMaxWidth().height(136.dp)) {
        if (values.size < 2) return@Canvas
        val minVal = (values.minOrNull() ?: 0f) * 0.85f
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(minVal + 1f) * 1.08f
        val padH = 10.dp.toPx()
        val padV = 14.dp.toPx()
        val chartW = size.width - padH * 2
        val chartH = size.height - padV * 2

        // Subtle horizontal baseline guides
        for (i in 0..2) {
            val y = padV + chartH * (i / 2f)
            drawLine(
                color = gridColor,
                start = Offset(padH, y),
                end = Offset(size.width - padH, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val stepX = chartW / (values.size - 1)
        val linePath = Path()
        val areaPath = Path()

        values.forEachIndexed { idx, v ->
            val x = padH + idx * stepX
            val normalized = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
            val y = padV + chartH * (1f - normalized)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, size.height - padV)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
        }
        areaPath.lineTo(padH + (values.size - 1) * stepX, size.height - padV)
        areaPath.close()

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(colors = listOf(fillTop, fillBottom))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Highlight latest reading point
        val lastIdx = values.lastIndex
        val lastX = padH + lastIdx * stepX
        val lastNorm = ((values[lastIdx] - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
        val lastY = padV + chartH * (1f - lastNorm)
        drawCircle(color = goldDot, radius = 5.5.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = Color.White, radius = 2.4.dp.toPx(), center = Offset(lastX, lastY))
    }
}

/** Deterministic stylized QR matrix generated from a room's cryptographic qrToken. */
@Composable
fun DeterministicQrCode(
    token: String,
    size: Dp = 176.dp,
    foreground: Color = Color(0xFF102625),
    background: Color = Color(0xFFFFFEFA)
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val grid = 21
            val cell = this.size.width / grid
            val hashBytes = token.toByteArray()

            fun drawFinder(startCol: Int, startRow: Int) {
                drawRoundRect(
                    color = foreground,
                    topLeft = Offset(startCol * cell, startRow * cell),
                    size = Size(cell * 7, cell * 7),
                    cornerRadius = CornerRadius(cell * 0.8f, cell * 0.8f)
                )
                drawRoundRect(
                    color = background,
                    topLeft = Offset((startCol + 1) * cell, (startRow + 1) * cell),
                    size = Size(cell * 5, cell * 5),
                    cornerRadius = CornerRadius(cell * 0.4f, cell * 0.4f)
                )
                drawRoundRect(
                    color = foreground,
                    topLeft = Offset((startCol + 2) * cell, (startRow + 2) * cell),
                    size = Size(cell * 3, cell * 3),
                    cornerRadius = CornerRadius(cell * 0.3f, cell * 0.3f)
                )
            }

            drawFinder(0, 0)
            drawFinder(grid - 7, 0)
            drawFinder(0, grid - 7)

            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val inTopLeft = r < 8 && c < 8
                    val inTopRight = r < 8 && c >= grid - 8
                    val inBottomLeft = r >= grid - 8 && c < 8
                    if (inTopLeft || inTopRight || inBottomLeft) continue

                    val idx = (r * grid + c)
                    val b = hashBytes[idx % hashBytes.size].toInt()
                    val bit = abs((b * 31 + r * 17 + c * 13)) % 10
                    if (bit < 5 || (r == 6 && c % 2 == 0) || (c == 6 && r % 2 == 0)) {
                        drawRoundRect(
                            color = foreground,
                            topLeft = Offset(c * cell + cell * 0.08f, r * cell + cell * 0.08f),
                            size = Size(cell * 0.84f, cell * 0.84f),
                            cornerRadius = CornerRadius(cell * 0.2f, cell * 0.2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun roomStatusTone(status: String): PillTone = when (status.lowercase()) {
    "available", "inspected", "clean", "paid", "served", "resolved", "checked_out", "approved" -> PillTone.EMERALD
    "occupied", "checked_in", "confirmed", "preparing", "in_progress", "in progress", "ready" -> PillTone.GOLD
    "cleaning", "dirty", "pending", "new", "open", "high", "moderate", "refunded" -> PillTone.AMBER
    "maintenance", "out_of_service", "cancelled", "no_show", "urgent", "extreme", "critical", "dismissed" -> PillTone.CORAL
    else -> PillTone.NEUTRAL
}

@Composable
fun RoomInventoryBar(
    available: Int,
    occupied: Int,
    cleaning: Int,
    maintenance: Int,
    modifier: Modifier = Modifier
) {
    val total = (available + occupied + cleaning + maintenance).coerceAtLeast(1)
    val dark = LocalIsDarkTheme.current
    val availColor = if (dark) Color(0xFF4CA888) else Color(0xFF1F6E57)
    val occColor = if (dark) Color(0xFFE2C996) else Color(0xFFBE9648)
    val cleanColor = if (dark) Color(0xFFD69F4E) else Color(0xFFC98B2E)
    val maintColor = if (dark) Color(0xFFD97264) else Color(0xFFB54534)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(999.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (occupied > 0) Box(
                Modifier.weight(occupied.toFloat() / total).height(10.dp).background(occColor, RoundedCornerShape(999.dp))
            )
            if (available > 0) Box(
                Modifier.weight(available.toFloat() / total).height(10.dp).background(availColor, RoundedCornerShape(999.dp))
            )
            if (cleaning > 0) Box(
                Modifier.weight(cleaning.toFloat() / total).height(10.dp).background(cleanColor, RoundedCornerShape(999.dp))
            )
            if (maintenance > 0) Box(
                Modifier.weight(maintenance.toFloat() / total).height(10.dp).background(maintColor, RoundedCornerShape(999.dp))
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            InventoryLegendDot("Occupied", occupied, occColor)
            InventoryLegendDot("Open", available, availColor)
            InventoryLegendDot("Cleaning", cleaning, cleanColor)
            InventoryLegendDot("Maint", maintenance, maintColor)
        }
    }
}

@Composable
private fun InventoryLegendDot(label: String, count: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text = "$label ($count)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
