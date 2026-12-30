package com.myday.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.myday.app.domain.StatsCalculator
import com.myday.app.ui.theme.Ink
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

data class ChartItem(val label: String, val color: Color, val value: Int)

private val GridLine = Color(0xFFDDDDDD)
private val Leader = Color(0xFFA8A8A8)

fun percentText(percent: Double, locale: Locale): String =
    NumberFormat.getPercentInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(percent / 100)

private fun describe(items: List<ChartItem>) = items.joinToString { "${it.label}: ${it.value}" }

/** Donut with percentage labels; labels on each side are spread out so they never overlap. */
@Composable
fun PieChart(items: List<ChartItem>, locale: Locale, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = Ink)
    val slices = items.filter { it.value > 0 }
    val total = slices.sumOf { it.value }
    Canvas(modifier.semantics { contentDescription = describe(items) }) {
        if (total == 0) return@Canvas
        val radius = minOf(size.width * 0.28f, size.height * 0.4f)
        val ring = radius * 0.6f
        val box = Rect(center, radius - ring / 2)
        var start = -90f
        val labels = slices.map { slice ->
            val sweep = 360f * slice.value / total
            drawArc(slice.color, start, sweep, false, box.topLeft, box.size, style = Stroke(ring))
            val middle = Math.toRadians((start + sweep / 2).toDouble())
            start += sweep
            val direction = Offset(cos(middle).toFloat(), sin(middle).toFloat())
            direction to measurer.measure(percentText(slice.value * 100.0 / total, locale), style)
        }
        for (right in listOf(false, true)) {
            val side = labels.filter { (it.first.x >= 0) == right }.sortedBy { it.first.y }
            if (side.isEmpty()) continue
            val line = side.first().second.size.height.toFloat()
            val ys = FloatArray(side.size)
            side.forEachIndexed { i, (dir, _) ->
                val wanted = center.y + dir.y * (radius + 18.dp.toPx())
                ys[i] = if (i == 0) maxOf(wanted, line / 2) else maxOf(wanted, ys[i - 1] + line)
            }
            var limit = size.height - line / 2
            for (i in ys.indices.reversed()) {
                ys[i] = minOf(ys[i], limit)
                limit = ys[i] - line
            }
            side.forEachIndexed { i, (dir, text) ->
                val edge = center + dir * (radius * 0.96f)
                val x = if (right) size.width - text.size.width else 0f
                val lineEnd = if (right) x - 4.dp.toPx() else text.size.width + 4.dp.toPx()
                val elbow = Offset(center.x + (if (right) 1 else -1) * (radius + 14.dp.toPx()), ys[i])
                drawLine(Leader, edge, elbow, 1.dp.toPx())
                drawLine(Leader, elbow, Offset(lineEnd, ys[i]), 1.dp.toPx())
                drawText(text, topLeft = Offset(x, ys[i] - text.size.height / 2f))
            }
        }
    }
}

/** Plot area inside the axes, after drawing the scale and grid lines. */
private fun DrawScope.drawAxes(ticks: List<Int>, measurer: TextMeasurer, style: TextStyle): Rect {
    val scale = ticks.map { measurer.measure(it.toString(), style) }
    val left = scale.maxOf { it.size.width } + 8.dp.toPx()
    val line = scale.first().size.height.toFloat()
    val plot = Rect(left, line * 1.5f, size.width, size.height - line * 1.6f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
    ticks.forEachIndexed { i, _ ->
        val y = plot.bottom - plot.height * i / (ticks.size - 1)
        if (i > 0) drawLine(GridLine, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx(), pathEffect = dash)
        drawText(scale[i], topLeft = Offset(left - 8.dp.toPx() - scale[i].size.width, y - line / 2))
    }
    drawLine(Ink, plot.topLeft, plot.bottomLeft, 1.dp.toPx())
    drawLine(Ink, plot.bottomLeft, plot.bottomRight, 1.dp.toPx())
    return plot
}

@Composable
fun BarChart(items: List<ChartItem>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = Ink, textAlign = TextAlign.Center)
    val ticks = StatsCalculator.axisTicks(items.maxOfOrNull { it.value } ?: 0)
    Canvas(modifier.semantics { contentDescription = describe(items) }) {
        if (items.isEmpty()) return@Canvas
        val plot = drawAxes(ticks, measurer, style)
        val slot = plot.width / items.size
        val bar = minOf(slot * 0.7f, 48.dp.toPx())
        items.forEachIndexed { i, item ->
            val x = plot.left + slot * (i + 0.5f)
            val height = plot.height * item.value / ticks.last()
            val top = plot.bottom - height
            if (item.value > 0) {
                drawRoundRect(item.color, Offset(x - bar / 2, top), Size(bar, height), CornerRadius(3.dp.toPx()))
            }
            val value = measurer.measure(item.value.toString(), style)
            drawText(value, topLeft = Offset(x - value.size.width / 2f, top - value.size.height))
            val name = measurer.measure(
                item.label, style, TextOverflow.Ellipsis,
                maxLines = 1, constraints = Constraints(maxWidth = (slot - 2.dp.toPx()).toInt().coerceAtLeast(1)),
            )
            drawText(name, topLeft = Offset(x - name.size.width / 2f, plot.bottom + 4.dp.toPx()))
        }
    }
}

@Composable
fun AreaChart(values: List<Int>, labels: List<String>, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = Ink)
    val ticks = StatsCalculator.axisTicks(values.maxOrNull() ?: 0)
    val summary = labels.zip(values).joinToString { (l, v) -> "$l: $v" }
    Canvas(modifier.semantics { contentDescription = summary }) {
        val plot = drawAxes(ticks, measurer, style)
        val slot = plot.width / values.size
        val points = values.mapIndexed { i, v ->
            Offset(plot.left + slot * (i + 0.5f), plot.bottom - plot.height * v / ticks.last())
        }
        val line = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, plot.bottom)
            lineTo(points.first().x, plot.bottom)
            close()
        }
        drawPath(area, color)
        // A darker edge keeps pale category colours readable on white.
        drawPath(line, lerp(color, Color.Black, 0.25f), style = Stroke(1.5.dp.toPx()))
        labels.forEachIndexed { i, label ->
            val text = measurer.measure(label, style, maxLines = 1)
            val width = text.size.width
            if (width > slot && i % 2 == 1) return@forEachIndexed
            drawText(text, topLeft = Offset(points[i].x - width / 2f, plot.bottom + 4.dp.toPx()))
        }
    }
}
