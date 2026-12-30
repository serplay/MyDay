package com.losingsanity.serplay.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.domain.StatsCalculator
import com.losingsanity.serplay.domain.sliceAt
import com.losingsanity.serplay.ui.theme.EmptyCell
import com.losingsanity.serplay.ui.theme.FaintLine
import com.losingsanity.serplay.ui.theme.Ink
import com.losingsanity.serplay.ui.theme.MutedInk
import com.losingsanity.serplay.ui.theme.isDark
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

data class ChartItem(val label: String, val color: Color, val value: Int)

fun percentText(percent: Double, locale: Locale): String =
    NumberFormat.getPercentInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(percent / 100)

private fun describe(items: List<ChartItem>) = items.joinToString { "${it.label}: ${it.value}" }

/**
 * Donut that unrolls clockwise. Tapping a slice lifts it and shows its count in the middle.
 * Labels on each side are spread out so they never overlap.
 */
@Composable
fun PieChart(items: List<ChartItem>, locale: Locale, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    val style = MaterialTheme.typography.labelMedium.copy(color = Ink)
    val numberStyle = MaterialTheme.typography.headlineSmall.copy(color = Ink, fontWeight = FontWeight.Bold)
    val nameStyle = MaterialTheme.typography.labelSmall.copy(color = MutedInk, textAlign = TextAlign.Center)
    val leader = FaintLine
    val slices = items.filter { it.value > 0 }
    val total = slices.sumOf { it.value }

    var selected by remember(slices) { mutableStateOf<Int?>(null) }
    val unroll = remember { Animatable(0f) }
    LaunchedEffect(Unit) { unroll.animateTo(1f, tween(1000, easing = Glide)) }
    val lifts = slices.indices.map { animateFloatAsState(if (it == selected) 1f else 0f, bouncy(), label = "lift") }

    val tap = Modifier.pointerInput(slices) {
        detectTapGestures { pos ->
            val radius = pieRadius(Size(size.width.toFloat(), size.height.toFloat()))
            val hit = sliceAt(pos.x - size.width / 2f, pos.y - size.height / 2f, radius * 0.4f, radius * 1.12f, slices.map { it.value })
            selected = if (hit == selected) null else hit
            if (hit != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    Canvas(modifier.then(tap).semantics { contentDescription = describe(items) }) {
        if (total == 0) return@Canvas
        val radius = pieRadius(size)
        val ring = radius * 0.5f
        // The gap shows the card between slices; a lone slice stays a closed ring.
        val gap = if (slices.size > 1) Math.toDegrees(2.dp.toPx() / (radius - ring / 2.0)).toFloat() else 0f
        var start = -90f
        var finalStart = -90f
        val labels = slices.mapIndexed { i, slice ->
            val full = 360f * slice.value / total
            val sweep = full * unroll.value
            val lift = lifts[i].value
            val width = ring * (1 + 0.16f * lift)
            val middleRadius = radius - ring / 2 + ring * 0.08f * lift
            val box = Rect(center, middleRadius)
            val drawn = (sweep - gap).coerceAtLeast(minOf(sweep, 0.6f))
            drawArc(slice.color, start + (sweep - drawn) / 2, drawn, false, box.topLeft, box.size, style = Stroke(width))
            start += sweep
            // Labels aim at the finished slice, so they never switch sides while the donut unrolls.
            val middle = Math.toRadians((finalStart + full / 2).toDouble())
            finalStart += full
            val direction = Offset(cos(middle).toFloat(), sin(middle).toFloat())
            direction to measurer.measure(percentText(slice.value * 100.0 / total, locale), style)
        }

        val focus = selected?.let(slices::getOrNull)
        val number = measurer.measure((focus?.value ?: (total * unroll.value).roundToInt()).toString(), numberStyle)
        drawText(number, topLeft = center - Offset(number.size.width / 2f, number.size.height * (if (focus == null) 0.5f else 0.72f)))
        if (focus != null) {
            val name = measurer.measure(
                focus.label, nameStyle, TextOverflow.Ellipsis,
                maxLines = 1, constraints = Constraints(maxWidth = (radius * 0.84f).toInt()),
            )
            drawText(name, topLeft = center + Offset(-name.size.width / 2f, number.size.height * 0.22f))
        }

        val labelAlpha = ((unroll.value - 0.9f) / 0.1f).coerceIn(0f, 1f)
        if (labelAlpha == 0f) return@Canvas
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
                val edge = center + dir * (radius + 3.dp.toPx())
                val x = if (right) size.width - text.size.width else 0f
                val lineEnd = if (right) x - 4.dp.toPx() else text.size.width + 4.dp.toPx()
                val elbow = Offset(center.x + (if (right) 1 else -1) * (radius + 14.dp.toPx()), ys[i])
                drawLine(leader, edge, elbow, 1.dp.toPx(), alpha = labelAlpha)
                drawLine(leader, elbow, Offset(lineEnd, ys[i]), 1.dp.toPx(), alpha = labelAlpha)
                drawText(text, topLeft = Offset(x, ys[i] - text.size.height / 2f), alpha = labelAlpha)
            }
        }
    }
}

private fun pieRadius(size: Size) = minOf(size.width * 0.28f, size.height * 0.4f)

/** Plot area inside the axes, after drawing the scale and grid lines. */
private fun DrawScope.drawAxes(ticks: List<Int>, measurer: TextMeasurer, style: TextStyle, grid: Color, axis: Color): Rect {
    val scale = ticks.map { measurer.measure(it.toString(), style) }
    val left = scale.maxOf { it.size.width } + 8.dp.toPx()
    val line = scale.first().size.height.toFloat()
    val plot = Rect(left, line * 2f, size.width, size.height - line * 1.6f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
    ticks.forEachIndexed { i, _ ->
        val y = plot.bottom - plot.height * i / (ticks.size - 1)
        if (i > 0) drawLine(grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx(), pathEffect = dash)
        drawText(scale[i], topLeft = Offset(left - 8.dp.toPx() - scale[i].size.width, y - line / 2))
    }
    drawLine(axis, plot.bottomLeft, plot.bottomRight, 1.dp.toPx())
    return plot
}

/** Heights as fractions of the axis, springing from their previous value to the new one, left to right. */
@Composable
private fun animatedFractions(values: List<Int>, axisMax: Int, stepMillis: Int, damping: Float, intro: Boolean = true): List<Animatable<Float, AnimationVector1D>> {
    val fractions = remember(values.size) { List(values.size) { Animatable(if (intro) 0f else values[it].toFloat() / axisMax) } }
    LaunchedEffect(values, axisMax) {
        // The stagger lives in one clock instead of delay(), so the system animation scale applies to it.
        val clock = Animatable(0f)
        var next = 0
        fun launchDue(now: Float) {
            while (next < values.size && next * stepMillis <= now) {
                val i = next++
                launch { fractions[i].animateTo(values[i].toFloat() / axisMax, spring(damping, Spring.StiffnessLow)) }
            }
        }
        val end = values.size * stepMillis
        clock.animateTo(end.toFloat(), tween(end, easing = { it })) { launchDue(value) }
        launchDue(end.toFloat())
    }
    return fractions
}

/**
 * Bars grow out of the baseline. Tapping one brings it forward and fades the rest.
 * Inside a pager, [max] keeps one scale for all pages, [intro] is off for pages that are swiped in,
 * and [rise] lets the bars grow with the finger.
 */
@Composable
fun BarChart(
    items: List<ChartItem>,
    modifier: Modifier = Modifier,
    max: Int = items.maxOfOrNull { it.value } ?: 0,
    intro: Boolean = true,
    rise: () -> Float = { 1f },
) {
    val grid = EmptyCell
    val axis = FaintLine
    val measurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    val style = MaterialTheme.typography.labelSmall.copy(color = MutedInk, textAlign = TextAlign.Center)
    val valueStyle = MaterialTheme.typography.labelMedium.copy(color = Ink, fontWeight = FontWeight.SemiBold)
    val ticks = StatsCalculator.axisTicks(max)
    val fractions = animatedFractions(items.map { it.value }, ticks.last(), 45, 0.62f, intro)
    var selected by remember(items.size) { mutableStateOf<Int?>(null) }
    val focus = items.indices.map { animateFloatAsState(if (it == selected) 1f else 0f, bouncy(), label = "focus") }
    val dim by animateFloatAsState(if (selected == null) 0f else 1f, tween(200), label = "dim")
    var plotLeft by remember { mutableStateOf(0f) }

    val tap = Modifier.pointerInput(items.size) {
        detectTapGestures { pos ->
            val hit = ((pos.x - plotLeft) / (size.width - plotLeft) * items.size).toInt().takeIf { pos.x >= plotLeft && it in items.indices }
            selected = if (hit == selected) null else hit
            if (hit != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    Canvas(modifier.then(tap).semantics { contentDescription = describe(items) }) {
        if (items.isEmpty()) return@Canvas
        val plot = drawAxes(ticks, measurer, style, grid, axis)
        plotLeft = plot.left
        val slot = plot.width / items.size
        val bar = minOf(slot * 0.62f, 40.dp.toPx())
        items.forEachIndexed { i, item ->
            val x = plot.left + slot * (i + 0.5f)
            val height = (plot.height * fractions[i].value * rise()).coerceAtLeast(0f)
            val top = plot.bottom - height
            val lifted = focus[i].value
            val alpha = 1f - 0.6f * dim * (1f - lifted.coerceIn(0f, 1f))
            if (height > 0.5f) {
                val width = bar * (1 + 0.14f * lifted)
                val corner = CornerRadius(minOf(6.dp.toPx(), height))
                val shape = Path().apply {
                    addRoundRect(RoundRect(Rect(x - width / 2, top, x + width / 2, plot.bottom), topLeft = corner, topRight = corner))
                }
                drawPath(shape, item.color, alpha)
            }
            val value = measurer.measure(item.value.toString(), valueStyle)
            drawText(value, topLeft = Offset(x - value.size.width / 2f, top - value.size.height - 2.dp.toPx() - 3.dp.toPx() * lifted), alpha = alpha)
            val name = measurer.measure(
                item.label, style, TextOverflow.Ellipsis,
                maxLines = 1, constraints = Constraints(maxWidth = (slot - 2.dp.toPx()).toInt().coerceAtLeast(1)),
            )
            drawText(name, topLeft = Offset(x - name.size.width / 2f, plot.bottom + 4.dp.toPx()), alpha = alpha)
        }
    }
}

/** Year line drawn from left to right. Tap or drag across it to read a single month. */
@Composable
fun AreaChart(values: List<Int>, labels: List<String>, color: Color, modifier: Modifier = Modifier) {
    val grid = EmptyCell
    val axis = FaintLine
    val surface = MaterialTheme.colorScheme.surface
    val dark = isDark
    val tipFill = MaterialTheme.colorScheme.inverseSurface
    val measurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    val style = MaterialTheme.typography.labelSmall.copy(color = MutedInk)
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface, fontWeight = FontWeight.SemiBold)
    val ticks = StatsCalculator.axisTicks(values.maxOrNull() ?: 0)
    // Overshoot would dip the line below zero, so this one lands without a bounce.
    val fractions = animatedFractions(values, ticks.last(), 0, 1f)
    val tint by animateColorAsState(color, tween(350), label = "tint")
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1000, easing = Glide)) }
    var selected by remember { mutableStateOf<Int?>(null) }
    val marker by animateFloatAsState(if (selected == null) 0f else 1f, bouncy(), label = "marker")
    var plotLeft by remember { mutableStateOf(0f) }
    val summary = labels.zip(values).joinToString { (l, v) -> "$l: $v" }
    val count by rememberUpdatedState(values.size)

    fun pick(x: Float, width: Int, toggle: Boolean) {
        val hit = ((x - plotLeft) / (width - plotLeft) * count).toInt().coerceIn(0, count - 1)
        if (hit != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        selected = if (toggle && hit == selected) null else hit
    }
    val touch = Modifier
        .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width, toggle = true) } }
        .pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                pick(change.position.x, size.width, toggle = false)
            }
        }
    Canvas(modifier.then(touch).semantics { contentDescription = summary }) {
        val plot = drawAxes(ticks, measurer, style, grid, axis)
        plotLeft = plot.left
        val slot = plot.width / values.size
        val points = fractions.mapIndexed { i, f ->
            Offset(plot.left + slot * (i + 0.5f), plot.bottom - plot.height * f.value.coerceAtLeast(0f))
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
        // Pale category colours need a darker edge on white, and a lighter one on dark.
        val edge = if (dark) lerp(tint, Color.White, 0.2f) else lerp(tint, Color.Black, 0.28f)
        clipRect(right = plot.left + plot.width * reveal.value) {
            drawPath(area, tint, alpha = if (dark) 0.3f else 0.55f)
            drawPath(line, edge, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        labels.forEachIndexed { i, label ->
            val text = measurer.measure(label, style, maxLines = 1)
            val width = text.size.width
            if (width > slot && i % 2 == 1) return@forEachIndexed
            drawText(text, topLeft = Offset(points[i].x - width / 2f, plot.bottom + 4.dp.toPx()))
        }
        selected?.let { i ->
            val p = points[i]
            drawLine(axis, Offset(p.x, plot.top), Offset(p.x, plot.bottom), 1.dp.toPx())
            drawCircle(surface, 7.dp.toPx() * marker, p)
            drawCircle(edge, 5.dp.toPx() * marker, p)
            val tip = measurer.measure("${labels[i]}: ${values[i]}", tipStyle)
            val pad = 8.dp.toPx()
            val box = Size(tip.size.width + 2 * pad, tip.size.height + pad)
            val x = (p.x - box.width / 2).coerceIn(plot.left, (plot.right - box.width).coerceAtLeast(plot.left))
            drawRoundRect(tipFill, Offset(x, 0f), box, CornerRadius(8.dp.toPx()))
            drawText(tip, topLeft = Offset(x + pad, pad / 2))
        }
    }
}
