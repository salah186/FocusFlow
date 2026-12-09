package com.example.focusflow.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.focusflow.ui.theme.LocalFocusPalette
import kotlin.math.roundToInt

@Composable
fun SmoothLineChart(
    points: List<DailyChartPoint>,
    fixedMaxValue: Float?,
    yAxisLabels: (Float) -> List<String>,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    val maxVal = remember(points, fixedMaxValue) {
        fixedMaxValue ?: (points.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 3600f)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Selected point callout pill
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.accent)
                ) {
                    Text(
                        text = "${activePoint.label} • ${activePoint.formattedValue}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            } else {
                Text(
                    text = "Tap chart to inspect a day",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            val labels = yAxisLabels(maxVal)
            Text(
                text = "Max: ${labels.firstOrNull() ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        val gridLabels = yAxisLabels(maxVal)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-axis labels
            Column(
                modifier = Modifier
                    .height(170.dp)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                gridLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = palette.textSecondary
                    )
                }
            }

            // Canvas chart
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(170.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val stepX = if (points.size > 1) size.width / (points.size - 1).toFloat() else 0f
                                val idx = if (stepX > 0f) {
                                    (offset.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                                } else 0
                                selectedIndex = idx
                            }
                        }
                    }
                    .pointerInput(points) {
                        detectDragGestures { change, _ ->
                            if (points.isNotEmpty()) {
                                val stepX = if (points.size > 1) size.width / (points.size - 1).toFloat() else 0f
                                val idx = if (stepX > 0f) {
                                    (change.position.x / stepX).roundToInt().coerceIn(0, points.lastIndex)
                                } else 0
                                selectedIndex = idx
                            }
                        }
                    }
            ) {
                val width = size.width
                val height = size.height
                val topPad = 10.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartHeight = (height - topPad - bottomPad).coerceAtLeast(1f)

                // Horizontal dashed grid lines (top, middle, bottom)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                listOf(0f, 0.5f, 1f).forEach { fraction ->
                    val y = topPad + chartHeight * fraction
                    drawLine(
                        color = palette.cardBorder,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                if (points.isEmpty()) return@Canvas

                val stepX = if (points.size > 1) width / (points.size - 1).toFloat() else width / 2f
                val coords = points.mapIndexed { index, point ->
                    val x = if (points.size > 1) index * stepX else width / 2f
                    val ratio = (point.value / maxVal).coerceIn(0f, 1f)
                    val y = topPad + chartHeight * (1f - ratio)
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, topPad + chartHeight)
                    lineTo(coords.first().x, topPad + chartHeight)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0.36f),
                            palette.accent.copy(alpha = 0.02f)
                        ),
                        startY = topPad,
                        endY = topPad + chartHeight
                    )
                )

                drawPath(
                    path = linePath,
                    color = palette.accent,
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Draw subtle dots for small ranges (1W) or selected point highlight
                if (points.size <= 10) {
                    coords.forEach { pt ->
                        drawCircle(
                            color = Color.White,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = palette.accent,
                            radius = 2.8.dp.toPx(),
                            center = pt
                        )
                    }
                }

                val selIdx = selectedIndex
                if (selIdx != null && selIdx in coords.indices) {
                    val pt = coords[selIdx]
                    drawLine(
                        color = palette.accent.copy(alpha = 0.6f),
                        start = Offset(pt.x, topPad),
                        end = Offset(pt.x, topPad + chartHeight),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6.5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = palette.accent,
                        radius = 4.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        // X-axis labels
        if (points.isNotEmpty()) {
            val firstLabel = points.first().label
            val midLabel = points[points.size / 2].label
            val lastLabel = points.last().label
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                if (points.size >= 5) {
                    Text(midLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
                Text(lastLabel, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
        }
    }
}

@Composable
fun ActivityHeatmapGrid(
    cells: List<HeatmapDayCell>,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    var selectedCell by remember(cells) { mutableStateOf<HeatmapDayCell?>(null) }
    val weeks = remember(cells) { cells.chunked(7) }
    val scrollState = rememberScrollState()

    LaunchedEffect(weeks.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Activity Heatmap",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            val inspected = selectedCell
            Text(
                text = if (inspected != null) {
                    "${inspected.dateLabel}: ${StatsViewModel.formatXhYmZs(inspected.durationSeconds)}"
                } else {
                    "Tap a day"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("M", "", "W", "", "F", "", "S").forEach { dayLbl ->
                    Box(
                        modifier = Modifier.height(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dayLbl,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (rowIndex in 0 until 7) {
                            val cell = week.getOrNull(rowIndex)
                            if (cell == null || !cell.isInRange) {
                                Box(modifier = Modifier.size(14.dp))
                            } else {
                                val cellColor = heatmapColor(cell.durationSeconds, palette.accent, palette.cardBorder)
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(cellColor)
                                        .clickable { selectedCell = cell }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Spacer(modifier = Modifier.width(6.dp))
            listOf(0L, 1800L, 3600L, 7200L, 14400L).forEach { sampleSec ->
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(heatmapColor(sampleSec, palette.accent, palette.cardBorder))
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Spacer(modifier = Modifier.width(3.dp))
            Text("More", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

private fun heatmapColor(durationSeconds: Long, accent: Color, borderFallback: Color): Color {
    return when {
        durationSeconds <= 0L -> borderFallback.copy(alpha = 0.08f)
        durationSeconds < 1800L -> accent.copy(alpha = 0.28f)
        durationSeconds < 3600L -> accent.copy(alpha = 0.48f)
        durationSeconds < 7200L -> accent.copy(alpha = 0.72f)
        else -> accent
    }
}
