package com.aistudio.aihotelos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.aihotelos.data.CompSetBenchmark
import com.aistudio.aihotelos.data.DemandForecastDay
import com.aistudio.aihotelos.ui.components.PillTone
import com.aistudio.aihotelos.ui.components.StatusPill
import com.aistudio.aihotelos.ui.components.roomStatusTone
import com.aistudio.aihotelos.ui.theme.ChampagneGold
import com.aistudio.aihotelos.ui.theme.EmeraldPrimary
import com.aistudio.aihotelos.ui.theme.GoldHighlight
import com.aistudio.aihotelos.ui.theme.LocalIsDarkTheme
import com.aistudio.aihotelos.ui.theme.StatusCoralText
import com.aistudio.aihotelos.ui.theme.StatusEmeraldText
import com.aistudio.aihotelos.util.formatInr
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun MarketIndexGaugeRow(
    mpi: Int,
    ari: Int,
    rgi: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IndexBadgeCard(
            code = "MPI",
            label = "Occupancy Share",
            value = mpi,
            modifier = Modifier.weight(1f)
        )
        IndexBadgeCard(
            code = "ARI",
            label = "Rate Index",
            value = ari,
            modifier = Modifier.weight(1f)
        )
        IndexBadgeCard(
            code = "RGI",
            label = "RevPAR Power",
            value = rgi,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun IndexBadgeCard(
    code: String,
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = when {
        value >= 105 -> if (isDark) Color(0xFFA7E3C6) else StatusEmeraldText
        value >= 95 -> if (isDark) ChampagneGold else GoldHighlight
        else -> if (isDark) Color(0xFFF8B3A6) else StatusCoralText
    }
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val fillFraction = ((value - 60) / 80f).coerceIn(0.08f, 1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$value",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(5.dp)) {
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    size = size
                )
                drawRoundRect(
                    color = accent,
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width * fillFraction, size.height)
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DemandForecastChartCard(
    days: List<DemandForecastDay>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (days.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val safeIndex = selectedIndex.coerceIn(0, days.lastIndex)
    val selected = days[safeIndex]

    val barBaseColor = if (isDark) Color(0xFF3E6A5F) else EmeraldPrimary.copy(alpha = 0.28f)
    val barSelectedColor = if (isDark) Color(0xFFA7E3C6) else EmeraldPrimary
    val lineColor = if (isDark) ChampagneGold else GoldHighlight
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val dotCenterColor = MaterialTheme.colorScheme.surface

    val maxRevPar = max(days.maxOf { it.revParInr }, 1.0)
    val minRevPar = days.minOf { it.revParInr } * 0.78
    val revRange = max(maxRevPar - minRevPar, 1.0)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Demand & RevPAR Forecast", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap a day pill below to inspect rate & driver",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(barSelectedColor, "Occ %")
                    LegendDot(lineColor, "RevPAR")
                }
            }

            Canvas(modifier = Modifier.fillMaxWidth().height(168.dp).padding(vertical = 4.dp)) {
                val n = days.size
                val slotWidth = size.width / n
                val barWidth = (slotWidth * 0.56f).coerceAtMost(28.dp.toPx())
                val chartTop = 10.dp.toPx()
                val chartBottom = size.height - 8.dp.toPx()
                val chartHeight = chartBottom - chartTop

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartBottom - chartHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                // Occupancy bars
                days.forEachIndexed { i, d ->
                    val cx = slotWidth * i + slotWidth / 2f
                    val barH = (d.occupancyPct / 100f).coerceIn(0.08f, 1f) * chartHeight
                    val top = chartBottom - barH
                    val color = if (i == safeIndex) {
                        barSelectedColor
                    } else if (d.demandLevel == "extreme") {
                        barSelectedColor.copy(alpha = 0.65f)
                    } else {
                        barBaseColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(cx - barWidth / 2f, top),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                // RevPAR line + soft glow fill
                val revPoints = days.mapIndexed { i, d ->
                    val cx = slotWidth * i + slotWidth / 2f
                    val norm = ((d.revParInr - minRevPar) / revRange).toFloat().coerceIn(0.05f, 0.98f)
                    Offset(cx, chartBottom - norm * chartHeight)
                }

                if (revPoints.size > 1) {
                    val linePath = Path().apply {
                        moveTo(revPoints.first().x, revPoints.first().y)
                        for (i in 1 until revPoints.size) {
                            val prev = revPoints[i - 1]
                            val curr = revPoints[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(revPoints.last().x, chartBottom)
                        lineTo(revPoints.first().x, chartBottom)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                            startY = chartTop,
                            endY = chartBottom
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                revPoints.forEachIndexed { i, pt ->
                    val isSel = i == safeIndex
                    drawCircle(
                        color = lineColor,
                        radius = if (isSel) 6.dp.toPx() else 3.5.dp.toPx(),
                        center = pt
                    )
                    if (isSel) {
                        drawCircle(
                            color = dotCenterColor,
                            radius = 2.8.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            // Interactive day selector strip
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                days.forEachIndexed { idx, d ->
                    FilterChip(
                        selected = idx == safeIndex,
                        onClick = { onSelectIndex(idx) },
                        label = { Text(d.dayLabel, maxLines = 1) }
                    )
                }
            }

            // Selected day detail panel
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${selected.dayLabel}" + if (selected.isoDate.isNotBlank()) " · ${selected.isoDate}" else "",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill(selected.demandLevel.replaceFirstChar { it.uppercase() }, roomStatusTone(selected.demandLevel))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ForecastMetricColumn("Occupancy", "${selected.occupancyPct}%")
                        ForecastMetricColumn("Forecast ADR", formatInr(selected.forecastAdrInr))
                        ForecastMetricColumn("RevPAR", formatInr(selected.revParInr), highlight = true)
                    }
                    if (selected.driverNote.isNotBlank()) {
                        Text(
                            "Driver: ${selected.driverNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastMetricColumn(label: String, value: String, highlight: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun CompSetComparisonCard(
    propertyName: String,
    yourAvgBar: Double,
    yourOccPct: Int,
    compSet: List<CompSetBenchmark>,
    modifier: Modifier = Modifier
) {
    if (compSet.isEmpty()) return
    val isDark = LocalIsDarkTheme.current
    val compAvg = compSet.map { it.avgRateInr }.average()
    val maxBar = max(max(yourAvgBar, compSet.maxOf { it.avgRateInr }), 1.0)
    val gapPct = if (compAvg > 0) (((yourAvgBar - compAvg) / compAvg) * 100.0).roundToInt() else 0

    val yourBarColor = if (isDark) ChampagneGold else EmeraldPrimary
    val peerBarColor = if (isDark) Color(0xFF4F7A70) else EmeraldPrimary.copy(alpha = 0.25f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Comp-Set Rate-Gap Matrix", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Comp-set avg ${formatInr(compAvg)} vs Your BAR ${formatInr(yourAvgBar)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val gapLabel = when {
                    gapPct <= -5 -> "${gapPct}% Under"
                    gapPct >= 5 -> "+${gapPct}% Prem."
                    else -> "Aligned"
                }
                val gapTone = when {
                    gapPct <= -5 -> PillTone.GOLD
                    gapPct >= 5 -> PillTone.EMERALD
                    else -> PillTone.NEUTRAL
                }
                StatusPill(gapLabel, gapTone)
            }

            // Your Property highlight row
            CompBarRow(
                name = "$propertyName (You)",
                subtitle = "Live inventory · $yourOccPct% occupied",
                rate = yourAvgBar,
                fraction = (yourAvgBar / maxBar).toFloat().coerceIn(0.08f, 1f),
                barColor = yourBarColor,
                emphasized = true
            )

            compSet.sortedByDescending { it.avgRateInr }.forEach { peer ->
                val diff = if (yourAvgBar > 0) (((peer.avgRateInr - yourAvgBar) / yourAvgBar) * 100.0).roundToInt() else 0
                val diffTag = if (diff >= 0) "+$diff% vs you" else "$diff% vs you"
                CompBarRow(
                    name = peer.hotelName,
                    subtitle = "${peer.tier} · ${peer.rating}★ · ${peer.occupancyPct}% occ · ${peer.distanceKm} km · $diffTag",
                    rate = peer.avgRateInr,
                    fraction = (peer.avgRateInr / maxBar).toFloat().coerceIn(0.08f, 1f),
                    barColor = peerBarColor,
                    emphasized = false,
                    note = peer.positioningNote
                )
            }
        }
    }
}

@Composable
private fun CompBarRow(
    name: String,
    subtitle: String,
    rate: Double,
    fraction: Float,
    barColor: Color,
    emphasized: Boolean,
    note: String = ""
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                formatInr(rate),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(if (emphasized) 11.dp else 8.dp)) {
            val r = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            drawRoundRect(color = trackColor, cornerRadius = r, size = size)
            drawRoundRect(color = barColor, cornerRadius = r, size = Size(size.width * fraction, size.height))
        }
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (note.isNotBlank()) {
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
