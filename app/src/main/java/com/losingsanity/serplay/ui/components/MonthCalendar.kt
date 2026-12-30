package com.losingsanity.serplay.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.ui.theme.EmptyCell
import com.losingsanity.serplay.ui.theme.Ink
import com.losingsanity.serplay.ui.theme.inkOn
import com.losingsanity.serplay.ui.theme.isDark
import com.losingsanity.serplay.ui.theme.visibleOn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/** Scrolling months of one year; every day is a separate, described element for screen readers. */
@Composable
fun MonthCalendar(
    year: Int,
    colors: Map<LocalDate, List<Color>>,
    today: LocalDate,
    describe: (LocalDate) -> String,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val empty = EmptyCell
    val outline = Ink
    val dark = isDark
    val locale = LocalConfiguration.current.locales[0]
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val weekdays = remember(firstDay) { (0L..6L).map { firstDay.plus(it) } }
    val monthFormat = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }

    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).clearAndSetSemantics { }) {
            weekdays.forEach {
                Text(
                    it.getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 96.dp)) {
            items(12) { index ->
                val month = YearMonth.of(year, index + 1)
                Text(
                    month.format(monthFormat).replaceFirstChar { it.titlecase(locale) },
                    Modifier.padding(top = 12.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
                val weeks = (lead + month.lengthOfMonth() + 6) / 7
                for (week in 0 until weeks) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                        for (column in 0..6) {
                            val day = week * 7 + column - lead + 1
                            val slot = Modifier.weight(1f).padding(vertical = 2.dp).aspectRatio(1f)
                            if (day !in 1..month.lengthOfMonth()) {
                                Box(slot)
                            } else {
                                val date = month.atDay(day)
                                val fill = colors[date].orEmpty()
                                val pop = remember { Animatable(1f) }
                                val shown by popOnChange(fill, pop)
                                val label = "${date.format(dateFormat)}, ${describe(date)}"
                                Box(
                                    slot
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = date <= today) { onDay(date) }
                                        .drawBehind {
                                            val side = size.width * pop.value
                                            drawDayCell(shown, Offset((size.width - side) / 2, (size.width - side) / 2), side, empty, outline.takeIf { date == today }, dark)
                                        }
                                        .semantics { contentDescription = label },
                                    Alignment.Center,
                                ) {
                                    Text(
                                        day.toString(),
                                        Modifier.clearAndSetSemantics { },
                                        color = inkOn(fill.firstOrNull()?.visibleOn(dark) ?: empty),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Colours to draw: a new [value] is shown once [pop] has shrunk, then the cell hops back. */
@Composable
private fun popOnChange(value: List<Color>, pop: Animatable<Float, AnimationVector1D>): State<List<Color>> {
    val last = remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (last.value != value) {
            pop.snapTo(0.4f)
            last.value = value
            pop.animateTo(1f, bouncy())
        }
    }
    return last
}
