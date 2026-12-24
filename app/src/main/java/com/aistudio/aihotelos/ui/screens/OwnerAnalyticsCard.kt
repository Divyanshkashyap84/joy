package com.aistudio.aihotelos.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.aihotelos.R
import com.aistudio.aihotelos.data.AnalyticsWindow
import com.aistudio.aihotelos.data.DailyAnalyticsPoint
import com.aistudio.aihotelos.data.InvoiceEntity
import com.aistudio.aihotelos.data.OwnerAnalyticsCalculator
import com.aistudio.aihotelos.data.ReservationEntity
import com.aistudio.aihotelos.data.RoomEntity
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.EmeraldPrimary
import com.aistudio.aihotelos.ui.theme.GoldHighlight
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.util.formatInr
import kotlin.math.roundToInt

private enum class OwnerChartFocus(val label: String) {
    BOTH("Both"),
    REVENUE("Revenue"),
    OCCUPANCY("Occupancy")
}

@Composable
fun OwnerAnalyticsCard(
    rooms: List<RoomEntity>,
    reservations: List<ReservationEntity>,
    invoices: List<InvoiceEntity>,
    todayIso: String,
    modifier: Modifier = Modifier
) {
    var selectedWindow by remember { mutableStateOf(AnalyticsWindow.SEVEN_DAYS) }
    var chartFocus by remember { mutableStateOf(OwnerChartFocus.BOTH) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val snapshot = remember(selectedWindow, rooms, reservations, invoices, todayIso) {
        OwnerAnalyticsCalculator.compute(
            window = selectedWindow,
            rooms = rooms,
            reservations = reservations,
            invoices = invoices,
            todayIso = todayIso
        )
    }

    val safeSelectedIdx = selectedIndex?.coerceIn(0, (snapshot.points.size - 1).coerceAtLeast(0))
    val inspectedPoint: DailyAnalyticsPoint? = safeSelectedIdx?.let { snapshot.points.getOrNull(it) }
    val latestPoint = snapshot.points.lastOrNull()

    val dark = LocalIsDarkTheme.current
    val paidColor = if (dark) Color(0xFF5EC29E) else EmeraldPrimary
    val openColor = if (dark) ChampagneGold else GoldHighlight
    val occupancyColor = if (dark) ChampagneGold else Color(0xFF1F6E57)

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "owner_analytics_progress"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.78f)),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_analytics_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title row + timeframe selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.owner_analytics_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.owner_analytics_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = "${selectedWindow.days}d ledger",
                    tone = PillTone.GOLD,
                    icon = Icons.AutoMirrored.Rounded.TrendingUp
                )
            }

            // Timeframe pills (7D / 14D / 30D) + Focus pills (Both / Revenue / Occupancy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(10.dp)
                    ).padding(3.dp)
                ) {
                    AnalyticsWindow.entries.forEach { window ->
                        AnalyticsSegmentChip(
                            label = window.label,
                            selected = selectedWindow == window,
                            onClick = {
                                selectedWindow = window
                                selectedIndex = null
                            },
                            testTag = "analytics_window_${window.label.lowercase()}"
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OwnerChartFocus.entries.forEach { focus ->
                        AnalyticsFocusChip(
                            label = focus.label,
                            selected = chartFocus == focus,
                            onClick = { chartFocus = focus },
                            testTag = "analytics_focus_${focus.label.lowercase()}"
                        )
                    }
                }
            }

            // Compact Owner KPI summary strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OwnerMiniMetric(
                    label = "Collected",
                    value = OwnerAnalyticsCalculator.formatCompactInr(snapshot.totalCollectedInr),
                    accent = paidColor,
                    modifier = Modifier.weight(1f)
                )
                OwnerMiniMetric(
                    label = "Open Folio",
                    value = OwnerAnalyticsCalculator.formatCompactInr(snapshot.totalOpenInr),
                    accent = openColor,
                    modifier = Modifier.weight(1f)
                )
                OwnerMiniMetric(
                    label = "Avg Occ",
                    value = "${snapshot.avgOccupancyPct}%",
                    accent = occupancyColor,
                    modifier = Modifier.weight(1f)
                )
                OwnerMiniMetric(
                    label = "Avg RevPAR",
                    value = OwnerAnalyticsCalculator.formatCompactInr(snapshot.avgRevParInr),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Interactive scrub tooltip readout banner
            val displayPoint = inspectedPoint ?: latestPoint
            if (displayPoint != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (inspectedPoint != null) "Selected · ${displayPoint.shortLabel}" else "Latest · ${displayPoint.shortLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${formatInr(displayPoint.totalRevenueInr)} (${formatInr(displayPoint.revenuePaidInr)} paid)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${displayPoint.occupancyPct.roundToInt()}% occupied",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = occupancyColor
                            )
                            Text(
                                text = "${displayPoint.occupiedRooms}/${displayPoint.totalRooms} rooms · RevPAR ${OwnerAnalyticsCalculator.formatCompactInr(displayPoint.revParInr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 1. Historical Revenue Trend Canvas Bar Chart
            if (chartFocus == OwnerChartFocus.BOTH || chartFocus == OwnerChartFocus.REVENUE) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = paidColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.owner_analytics_revenue_chart),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            ChartLegendDot("Paid", paidColor)
                            ChartLegendDot("Open", openColor)
                        }
                    }

                    HistoricalRevenueCanvasChart(
                        points = snapshot.points,
                        paidColor = paidColor,
                        openColor = openColor,
                        selectedIndex = safeSelectedIdx,
                        animationProgress = animProgress,
                        onSelectIndex = { selectedIndex = it }
                    )

                    snapshot.peakRevenueDate?.let { peakDate ->
                        Text(
                            text = "Peak day: $peakDate (${formatInr(snapshot.peakRevenueInr)}) · Tap or drag chart to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (chartFocus == OwnerChartFocus.BOTH) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }

            // 2. Historical Occupancy Rate Smooth Line Canvas Chart
            if (chartFocus == OwnerChartFocus.BOTH || chartFocus == OwnerChartFocus.OCCUPANCY) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hotel,
                                contentDescription = null,
                                tint = occupancyColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.owner_analytics_occupancy_chart),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        ChartLegendDot("75% target", MaterialTheme.colorScheme.secondary)
                    }

                    HistoricalOccupancyCanvasChart(
                        points = snapshot.points,
                        lineColor = occupancyColor,
                        targetColor = MaterialTheme.colorScheme.secondary,
                        selectedIndex = safeSelectedIdx,
                        animationProgress = animProgress,
                        onSelectIndex = { selectedIndex = it }
                    )

                    snapshot.peakOccupancyDate?.let { peakDate ->
                        Text(
                            text = "Peak occupancy: ${snapshot.peakOccupancyPct}% on $peakDate · Computed from stay-night reservations",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Honest ledger note
            Text(
                text = stringResource(
                    R.string.owner_analytics_footer_note,
                    snapshot.activeRevenueDays,
                    snapshot.window.days
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun HistoricalRevenueCanvasChart(
    points: List<DailyAnalyticsPoint>,
    paidColor: Color,
    openColor: Color,
    selectedIndex: Int?,
    animationProgress: Float,
    onSelectIndex: (Int) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val labelStyle = remember(axisColor) {
        TextStyle(color = axisColor, fontSize = 10.sp, fontWeight = FontWeight.Normal)
    }

    val maxVal = remember(points) {
        (points.maxOfOrNull { it.totalRevenueInr } ?: 0.0).coerceAtLeast(1000.0) * 1.15
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .testTag("owner_revenue_canvas_chart")
                .pointerInput(points.size) {
                    if (points.isEmpty()) return@pointerInput
                    fun pickIndex(x: Float): Int {
                        val leftPad = 48.dp.toPx()
                        val rightPad = 8.dp.toPx()
                        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val rel = ((x - leftPad) / chartW).coerceIn(0f, 0.9999f)
                        return (rel * points.size).toInt().coerceIn(0, points.lastIndex)
                    }
                    detectTapGestures { offset -> onSelectIndex(pickIndex(offset.x)) }
                }
                .pointerInput(points.size) {
                    if (points.isEmpty()) return@pointerInput
                    fun pickIndex(x: Float): Int {
                        val leftPad = 48.dp.toPx()
                        val rightPad = 8.dp.toPx()
                        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val rel = ((x - leftPad) / chartW).coerceIn(0f, 0.9999f)
                        return (rel * points.size).toInt().coerceIn(0, points.lastIndex)
                    }
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSelectIndex(pickIndex(change.position.x))
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val leftPad = 48.dp.toPx()
            val rightPad = 8.dp.toPx()
            val topPad = 10.dp.toPx()
            val bottomPad = 18.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            // Horizontal INR gridlines + labels
            for (step in 0..2) {
                val frac = step / 2f
                val y = topPad + chartH * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step == 0) null else dashEffect
                )
                val tickText = OwnerAnalyticsCalculator.formatCompactInr(maxVal * frac)
                val measured = textMeasurer.measure(tickText, style = labelStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = y - measured.size.height / 2f
                    )
                )
            }

            val slotW = chartW / points.size
            val barW = (slotW * 0.62f).coerceIn(4.dp.toPx(), 26.dp.toPx())
            val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val centerX = leftPad + slotW * (idx + 0.5f)
                val barLeft = centerX - barW / 2f
                val isSelected = selectedIndex == idx

                // Highlight selected day column
                if (isSelected) {
                    drawRoundRect(
                        color = paidColor.copy(alpha = 0.12f),
                        topLeft = Offset(leftPad + slotW * idx, topPad),
                        size = Size(slotW, chartH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }

                val paidH = ((pt.revenuePaidInr / maxVal) * chartH).toFloat() * animationProgress
                val openH = ((pt.revenueOpenInr / maxVal) * chartH).toFloat() * animationProgress
                val totalH = paidH + openH

                if (totalH <= 0.5f) {
                    // Subtle zero-ledger tick so empty days remain legible without inventing values
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(barLeft, topPad + chartH - 3.dp.toPx()),
                        size = Size(barW, 3.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                } else {
                    if (paidH > 0f) {
                        drawRoundRect(
                            color = if (isSelected) paidColor else paidColor.copy(alpha = 0.9f),
                            topLeft = Offset(barLeft, topPad + chartH - paidH),
                            size = Size(barW, paidH),
                            cornerRadius = if (openH > 0f) CornerRadius(2.dp.toPx(), 2.dp.toPx()) else corner
                        )
                    }
                    if (openH > 0f) {
                        drawRoundRect(
                            color = if (isSelected) openColor else openColor.copy(alpha = 0.88f),
                            topLeft = Offset(barLeft, topPad + chartH - paidH - openH),
                            size = Size(barW, openH),
                            cornerRadius = corner
                        )
                    }
                }
            }

            // Start, middle, end X-axis date labels
            val labelIndices = listOf(0, points.lastIndex / 2, points.lastIndex).distinct()
            labelIndices.forEach { idx ->
                val measured = textMeasurer.measure(points[idx].shortLabel, style = labelStyle)
                val centerX = leftPad + slotW * (idx + 0.5f)
                val clampedX = (centerX - measured.size.width / 2f).coerceIn(leftPad, size.width - rightPad - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(clampedX, topPad + chartH + 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun HistoricalOccupancyCanvasChart(
    points: List<DailyAnalyticsPoint>,
    lineColor: Color,
    targetColor: Color,
    selectedIndex: Int?,
    animationProgress: Float,
    onSelectIndex: (Int) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val labelStyle = remember(axisColor) {
        TextStyle(color = axisColor, fontSize = 10.sp, fontWeight = FontWeight.Normal)
    }
    val targetLabelStyle = remember(targetColor) {
        TextStyle(color = targetColor, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .testTag("owner_occupancy_canvas_chart")
            .pointerInput(points.size) {
                if (points.isEmpty()) return@pointerInput
                fun pickIndex(x: Float): Int {
                    val leftPad = 42.dp.toPx()
                    val rightPad = 10.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val rel = ((x - leftPad) / chartW).coerceIn(0f, 1f)
                    return if (points.size == 1) 0 else (rel * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                }
                detectTapGestures { offset -> onSelectIndex(pickIndex(offset.x)) }
            }
            .pointerInput(points.size) {
                if (points.isEmpty()) return@pointerInput
                fun pickIndex(x: Float): Int {
                    val leftPad = 42.dp.toPx()
                    val rightPad = 10.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val rel = ((x - leftPad) / chartW).coerceIn(0f, 1f)
                    return if (points.size == 1) 0 else (rel * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                }
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSelectIndex(pickIndex(change.position.x))
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas
        val leftPad = 42.dp.toPx()
        val rightPad = 10.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = 18.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

        // Y-axis ticks (0%, 50%, 100%)
        listOf(0, 50, 100).forEach { pct ->
            val y = topPad + chartH * (1f - pct / 100f)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (pct == 0) null else dashEffect
            )
            val measured = textMeasurer.measure("$pct%", style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = y - measured.size.height / 2f
                )
            )
        }

        // 75% owner benchmark line
        val targetY = topPad + chartH * 0.25f
        drawLine(
            color = targetColor.copy(alpha = 0.65f),
            start = Offset(leftPad, targetY),
            end = Offset(size.width - rightPad, targetY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
        val targetText = textMeasurer.measure("75%", style = targetLabelStyle)
        drawText(
            textLayoutResult = targetText,
            topLeft = Offset(size.width - rightPad - targetText.size.width, targetY - targetText.size.height - 2.dp.toPx())
        )

        val stepX = if (points.size > 1) chartW / (points.size - 1) else 0f
        val coords = points.mapIndexed { idx, pt ->
            val x = if (points.size > 1) leftPad + idx * stepX else leftPad + chartW / 2f
            val frac = (pt.occupancyPct / 100f).coerceIn(0f, 1f) * animationProgress
            val y = topPad + chartH * (1f - frac)
            Offset(x, y)
        }

        if (coords.size >= 2) {
            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, topPad + chartH)
                lineTo(coords.first().x, topPad + chartH)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.0f)),
                    startY = topPad,
                    endY = topPad + chartH
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Crosshair line + data point dots
        val activeIdx = selectedIndex ?: coords.lastIndex
        val activeCoord = coords[activeIdx]
        drawLine(
            color = lineColor.copy(alpha = 0.35f),
            start = Offset(activeCoord.x, topPad),
            end = Offset(activeCoord.x, topPad + chartH),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )

        if (coords.size <= 14) {
            coords.forEachIndexed { idx, pt ->
                val isActive = idx == activeIdx
                drawCircle(
                    color = if (isActive) targetColor else lineColor,
                    radius = if (isActive) 5.5.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
                if (isActive) {
                    drawCircle(color = Color.White, radius = 2.3.dp.toPx(), center = pt)
                }
            }
        } else {
            drawCircle(color = targetColor, radius = 5.5.dp.toPx(), center = activeCoord)
            drawCircle(color = Color.White, radius = 2.3.dp.toPx(), center = activeCoord)
        }

        // Start, middle, end X-axis date labels
        val labelIndices = listOf(0, points.lastIndex / 2, points.lastIndex).distinct()
        labelIndices.forEach { idx ->
            val measured = textMeasurer.measure(points[idx].shortLabel, style = labelStyle)
            val clampedX = (coords[idx].x - measured.size.width / 2f)
                .coerceIn(leftPad, size.width - rightPad - measured.size.width)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(clampedX, topPad + chartH + 4.dp.toPx())
            )
        }
    }
}

@Composable
private fun AnalyticsSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnalyticsFocusChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OwnerMiniMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(6.dp).background(accent, CircleShape))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
