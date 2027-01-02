package com.hubmoney.app.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.domain.model.CategorySpending
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Formats an IDR Long concisely for chart axes (e.g., 1_500_000 -> "1,5jt", 500_000 -> "500rb").
 */
fun formatCompactIdr(amountMinor: Long): String {
    val absVal = abs(amountMinor)
    val sign = if (amountMinor < 0L) "-" else ""
    return when {
        absVal >= 1_000_000_000L -> "${sign}${formatOneDecimal(absVal / 1_000_000_000.0)}M"
        absVal >= 1_000_000L -> "${sign}${formatOneDecimal(absVal / 1_000_000.0)}jt"
        absVal >= 1_000L -> "${sign}${absVal / 1_000L}rb"
        else -> "${sign}${absVal}"
    }
}

private fun formatOneDecimal(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    val whole = rounded.toLong()
    val frac = ((rounded - whole) * 10.0).roundToInt()
    return if (frac == 0) "$whole" else "$whole,$frac"
}

/**
 * Large editorial donut ring with a customizable centered slot (e.g., total amount + delta %).
 */
@Composable
fun HeroDonutRing(
    items: List<CategorySpending>,
    modifier: Modifier = Modifier,
    size: Dp = 212.dp,
    strokeWidth: Dp = 20.dp,
    centerContent: @Composable () -> Unit
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val totalPercentage = items.sumOf { it.percentage.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    val gapDegrees = if (items.size > 1) 2.8f else 0f
    val totalSweep = 360f - (gapDegrees * items.size)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Base ring track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )

            if (items.isNotEmpty()) {
                var startAngle = -90f
                items.forEach { item ->
                    val share = (item.percentage / totalPercentage).coerceIn(0f, 1f)
                    val sweep = (totalSweep * share).coerceAtLeast(2f)
                    drawArc(
                        color = IconCatalog.parseColor(item.colorHex),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep + gapDegrees
                }
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = strokeWidth + 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            centerContent()
        }
    }
}

/**
 * Reusable pure-Canvas line + gradient area chart supporting tap and horizontal drag scrubbing.
 * Used by both Batch 3 (6-month category trend) and Batch 4 (account asset growth).
 */
@Composable
fun TrendLineAreaChart(
    labels: List<String>,
    values: List<Long>,
    lineColor: Color,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 176.dp,
    forceZeroBaseline: Boolean = true,
    labelStep: Int = 1,
    hideValues: Boolean = false
) {
    if (values.isEmpty()) return

    val semantic = HubMoneyTheme.semantic
    val gridColor = semantic.borderSubtle
    val mutedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dotSurface = MaterialTheme.colorScheme.surface

    val rawMin = values.minOrNull() ?: 0L
    val rawMax = values.maxOrNull() ?: 0L
    val minValue = if (forceZeroBaseline && rawMin >= 0L) 0L else rawMin
    val maxValue = if (rawMax == minValue) minValue + 100_000L else rawMax
    val range = (maxValue - minValue).toFloat().coerceAtLeast(1f)
    val midValue = minValue + ((maxValue - minValue) / 2L)

    var chartWidthPx by remember { mutableStateOf(0f) }

    fun indexForX(x: Float): Int {
        if (values.size <= 1 || chartWidthPx <= 0f) return 0
        val step = chartWidthPx / (values.size - 1).toFloat()
        return (x / step).roundToInt().coerceIn(0, values.lastIndex)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact Y-axis labels
            Column(
                modifier = Modifier.height(chartHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (hideValues) "•••" else formatCompactIdr(maxValue),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = mutedTextColor
                )
                Text(
                    text = if (hideValues) "•••" else formatCompactIdr(midValue),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = mutedTextColor
                )
                Text(
                    text = if (hideValues) "•••" else formatCompactIdr(minValue),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = mutedTextColor
                )
            }

            Spacer(Modifier.size(10.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(chartHeight)
                    .onSizeChanged { chartWidthPx = it.width.toFloat() }
                    .pointerInput(values.size) {
                        detectTapGestures { offset -> onSelectIndex(indexForX(offset.x)) }
                    }
                    .pointerInput(values.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            onSelectIndex(indexForX(change.position.x))
                        }
                    }
            ) {
                val verticalPad = 12.dp.toPx()
                val usableHeight = (size.height - verticalPad * 2f).coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                // Horizontal dashed gridlines (top, mid, bottom)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = verticalPad + (usableHeight * frac)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (frac == 1f) null else dashEffect
                    )
                }

                val coords = values.mapIndexed { idx, value ->
                    val x = if (values.size <= 1) {
                        size.width / 2f
                    } else {
                        (idx.toFloat() / (values.size - 1).toFloat()) * size.width
                    }
                    val norm = ((value - minValue).toFloat() / range).coerceIn(0f, 1f)
                    val y = verticalPad + usableHeight * (1f - norm)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            lineTo(coords[i].x, coords[i].y)
                        }
                    }
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, verticalPad + usableHeight)
                        lineTo(coords.first().x, verticalPad + usableHeight)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.18f), Color.Transparent),
                            startY = verticalPad,
                            endY = verticalPad + usableHeight
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val activeIdx = (selectedIndex ?: coords.lastIndex).coerceIn(0, coords.lastIndex)
                val activePoint = coords[activeIdx]

                // Vertical hairline indicator for active point
                drawLine(
                    color = lineColor.copy(alpha = 0.35f),
                    start = Offset(activePoint.x, verticalPad),
                    end = Offset(activePoint.x, verticalPad + usableHeight),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )

                // Small nodes for all points, emphasized ring for active point
                coords.forEachIndexed { idx, point ->
                    if (idx == activeIdx) {
                        drawCircle(
                            color = lineColor.copy(alpha = 0.22f),
                            radius = 9.dp.toPx(),
                            center = point
                        )
                        drawCircle(
                            color = dotSurface,
                            radius = 5.dp.toPx(),
                            center = point
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 3.5.dp.toPx(),
                            center = point
                        )
                    } else if (coords.size <= 12) {
                        drawCircle(
                            color = dotSurface,
                            radius = 3.dp.toPx(),
                            center = point
                        )
                        drawCircle(
                            color = lineColor.copy(alpha = 0.7f),
                            radius = 2.dp.toPx(),
                            center = point
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-axis labels aligned below plot area
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.size(width = 46.dp, height = 1.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEachIndexed { idx, lbl ->
                    val show = idx == 0 || idx == labels.lastIndex || (labelStep > 0 && idx % labelStep == 0)
                    val isSelected = idx == (selectedIndex ?: labels.lastIndex)
                    Text(
                        text = if (show) lbl else "",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else mutedTextColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
