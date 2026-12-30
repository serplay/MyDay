package com.losingsanity.serplay.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.R
import com.losingsanity.serplay.domain.GridGeometry
import com.losingsanity.serplay.domain.YearGrid
import com.losingsanity.serplay.ui.theme.EmptyCell
import com.losingsanity.serplay.ui.theme.Ink
import com.losingsanity.serplay.ui.theme.isDark
import com.losingsanity.serplay.ui.theme.visibleOn
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

val GRID_LABEL_WIDTH = 22.dp
val GRID_HEADER_HEIGHT = 20.dp

/** The whole year in a single canvas: the home screen shows many of these at once. */
@Composable
fun YearGridCanvas(
    year: Int,
    colors: Map<LocalDate, List<Color>>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    labels: Boolean = false,
    intro: Boolean = labels,
    onDay: ((LocalDate) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val locale = LocalConfiguration.current.locales[0]
    val description = stringResource(R.string.grid_description, year, colors.size)
    val click by rememberUpdatedState(onDay)
    val style = MaterialTheme.typography.labelSmall.copy(color = Ink)

    // The large grid fills in as a diagonal wave per year; a day edited afterwards pops on its own.
    val wave = remember(year) { Animatable(if (intro) 0f else 1f) }
    LaunchedEffect(year) { wave.animateTo(1f, tween(900, easing = Glide)) }
    val pop = remember { Animatable(1f) }
    val shown = remember(year) { mutableStateOf(colors) }
    var changed by remember(year) { mutableStateOf(emptySet<LocalDate>()) }
    LaunchedEffect(year, colors) {
        val before = shown.value
        val edited = (before.keys + colors.keys).filterTo(mutableSetOf()) { before[it] != colors[it] }
        // Shrink first and only then swap the colours, or the new cell would flash at full size.
        if (labels && edited.isNotEmpty()) pop.snapTo(0.3f)
        changed = edited
        shown.value = colors
        if (labels && edited.isNotEmpty()) pop.animateTo(1f, bouncy())
    }

    val empty = EmptyCell
    val outline = Ink
    val dark = isDark
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val geometry = remember(maxWidth, density, labels) {
            with(density) {
                GridGeometry(maxWidth.toPx(), if (labels) GRID_LABEL_WIDTH.toPx() else 0f, if (labels) GRID_HEADER_HEIGHT.toPx() else 0f)
            }
        }
        val tap = if (onDay == null) Modifier else Modifier.pointerInput(geometry, year) {
            detectTapGestures { pos -> geometry.dateAt(pos.x, pos.y, year)?.let { click?.invoke(it) } }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { geometry.height.toDp() })
                // Kept as a texture, so scrolling does not redraw hundreds of cells per frame.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .semantics { contentDescription = description }
                .then(tap),
        ) {
            if (labels) {
                val text = style.copy(fontSize = (geometry.pitch * 0.5f).toSp())
                val centre = geometry.cell / 2
                for (m in 1..YearGrid.MONTHS) {
                    val label = measurer.measure(monthLetter(m, locale), text)
                    drawText(label, topLeft = Offset(geometry.left(m) + centre - label.size.width / 2f, 0f))
                }
                for (d in 1..YearGrid.DAYS) {
                    val label = measurer.measure(d.toString(), text)
                    drawText(
                        label,
                        topLeft = Offset(
                            geometry.labelWidth - 4.dp.toPx() - label.size.width,
                            geometry.top(d) + centre - label.size.height / 2f,
                        ),
                    )
                }
            }
            for (m in 1..YearGrid.MONTHS) for (d in 1..YearGrid.DAYS) {
                val date = YearGrid.dateAt(year, m, d) ?: continue
                val delay = (m + d) / (YearGrid.MONTHS + YearGrid.DAYS).toFloat() * 0.7f
                val scale = ((wave.value - delay) / 0.3f).coerceIn(0f, 1f) * (if (date in changed) pop.value else 1f)
                if (scale <= 0f) continue
                val size = geometry.cell * scale
                val inset = (geometry.cell - size) / 2
                drawDayCell(shown.value[date].orEmpty(), Offset(geometry.left(m) + inset, geometry.top(d) + inset), size, empty, outline.takeIf { labels && date == today }, dark)
            }
        }
    }
}

fun monthLetter(month: Int, locale: Locale): String =
    Month.of(month).getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale)

/** One rounded day square, split into vertical stripes when it has several colours. */
fun DrawScope.drawDayCell(colors: List<Color>, topLeft: Offset, size: Float, empty: Color, outline: Color?, dark: Boolean) {
    val radius = CornerRadius(size * 0.25f)
    val square = Size(size, size)
    if (colors.size <= 1) {
        drawRoundRect(colors.firstOrNull()?.visibleOn(dark) ?: empty, topLeft, square, radius)
    } else {
        val shape = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + size, topLeft.y + size, radius)) }
        clipPath(shape) {
            val stripe = size / colors.size
            colors.forEachIndexed { i, c -> drawRect(c.visibleOn(dark), topLeft + Offset(i * stripe, 0f), Size(stripe + 0.5f, size)) }
        }
    }
    if (outline != null) drawRoundRect(outline, topLeft, square, radius, Stroke(1.5.dp.toPx()))
}
