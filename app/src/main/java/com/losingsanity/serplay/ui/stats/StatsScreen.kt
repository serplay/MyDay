package com.losingsanity.serplay.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.Category
import com.losingsanity.serplay.domain.LoggedDay
import com.losingsanity.serplay.domain.StatsCalculator
import com.losingsanity.serplay.ui.components.AreaChart
import com.losingsanity.serplay.ui.components.BarChart
import com.losingsanity.serplay.ui.components.ChartItem
import com.losingsanity.serplay.ui.components.Glide
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.PagerSwitcher
import com.losingsanity.serplay.ui.components.PieChart
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.SlideSwap
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.composeColor
import com.losingsanity.serplay.ui.components.popIn
import com.losingsanity.serplay.ui.components.rememberIntro
import com.losingsanity.serplay.ui.theme.isDark
import com.losingsanity.serplay.ui.theme.visibleOn
import com.losingsanity.serplay.ui.tracker.TrackerViewModel
import java.time.DayOfWeek
import java.time.Month
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun StatsScreen(model: TrackerViewModel, onBack: () -> Unit) {
    val state = model.state.collectAsStateWithLifecycle().value
    val row = state?.row
    val year = model.startYear
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    val tabs = listOf(R.string.tab_overview, R.string.tab_pie, R.string.tab_by_day, R.string.tab_by_month)

    Scaffold(topBar = { ScreenBar(year.toString(), onBack) }) { padding ->
        if (state == null || row == null) return@Scaffold
        val stats = remember(state) { StatsCalculator(state.entries[year].orEmpty().map { LoggedDay(it.date, it.categoryId) }) }
        Surface(Modifier.fillMaxSize().padding(padding).padding(12.dp), shape = MaterialTheme.shapes.medium) {
            Column {
                Text(
                    row.tracker.name + row.tracker.emoji,
                    Modifier.fillMaxWidth().padding(16.dp),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                PrimaryScrollableTabRow(tab, containerColor = MaterialTheme.colorScheme.surface, edgePadding = 0.dp) {
                    tabs.forEachIndexed { i, title -> Tab(i == tab, { forward = i > tab; tab = i }, text = { Text(stringResource(title)) }) }
                }
                SlideSwap(tab, forward) { page -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    Arrangement.spacedBy(20.dp),
                    Alignment.CenterHorizontally,
                ) {
                    if (stats.total == 0) {
                        Text(
                            stringResource(R.string.stats_empty, year),
                            Modifier.padding(top = 48.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        when (page) {
                            0 -> Overview(row.categories, stats)
                            1 -> Pie(row.categories, stats)
                            2 -> ByWeekday(row.categories, stats)
                            else -> ByMonth(row.categories, stats)
                        }
                    }
                } }
            }
        }
    }
}

@Composable
private fun CategoryGrid(categories: List<Category>, value: ((Category) -> Int)?) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Arrangement.spacedBy(20.dp), maxItemsInEachRow = 3) {
        categories.forEachIndexed { i, category ->
            Column(Modifier.popIn(i).width(92.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Text(
                    category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Swatch(category.composeColor, 24.dp)
                if (value != null) CountUp(value(category), i)
            }
        }
    }

@Composable
private fun Overview(categories: List<Category>, stats: StatsCalculator) {
    Text(stringResource(R.string.total_entries, stats.total), color = MaterialTheme.colorScheme.onSurfaceVariant)
    CategoryGrid(categories) { stats.count(it.id) }
}

@Composable
private fun Pie(categories: List<Category>, stats: StatsCalculator) {
    val dark = isDark
    val locale = LocalConfiguration.current.locales[0]
    PieChart(
        categories.map { ChartItem(it.name, it.composeColor.visibleOn(dark), stats.count(it.id)) },
        locale,
        Modifier.fillMaxWidth().height(280.dp),
    )
    CategoryGrid(categories, null)
}

@Composable
private fun Stepper(label: String, onStep: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        var forward by remember { mutableStateOf(true) }
        IconAction(R.drawable.ic_chevron_left, R.string.previous) { forward = false; onStep(-1) }
        SlideSwap(label, forward, Modifier.weight(1f)) {
            Text(it, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconAction(R.drawable.ic_chevron_right, R.string.next) { forward = true; onStep(1) }
    }

/** Number that counts up from zero; digits keep one width so nothing jitters. */
@Composable
private fun CountUp(value: Int, index: Int) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(value) { shown.animateTo(value.toFloat(), tween(800, delayMillis = index.coerceAtMost(7) * 45, easing = Glide)) }
    Text(
        shown.value.roundToInt().toString(),
        Modifier.clearAndSetSemantics { contentDescription = value.toString() },
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
    )
}

/** Enough repeated weeks to swipe on after Sunday in either direction. */
private const val WEEK_PAGES = 7 * 1000

@Composable
private fun ByWeekday(categories: List<Category>, stats: StatsCalculator) {
    val locale = LocalConfiguration.current.locales[0]
    val dark = isDark
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    val pager = rememberPagerState(WEEK_PAGES / 2) { WEEK_PAGES }
    val intro = rememberIntro(pager)
    // One scale for the whole week, so days can be compared while swiping.
    val max = remember(stats, categories) { DayOfWeek.entries.maxOf { day -> categories.maxOf { stats.countOn(day, it.id) } } }
    Text(stringResource(R.string.by_weekday_title), style = MaterialTheme.typography.titleSmall)
    PagerSwitcher(pager, R.string.previous, R.string.next, Modifier.fillMaxWidth(), LocalTextStyle.current) {
        firstDay.plus((it % 7).toLong()).getDisplayName(TextStyle.FULL_STANDALONE, locale)
    }
    HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 16.dp) { page ->
        val day = firstDay.plus((page % 7).toLong())
        BarChart(
            categories.map { ChartItem(it.name, it.composeColor.visibleOn(dark), stats.countOn(day, it.id)) },
            Modifier.fillMaxWidth().height(260.dp),
            max,
            remember { intro(page) },
        ) { 1f - 0.45f * abs(pager.getOffsetDistanceInPages(page)).coerceAtMost(1f) }
    }
}

@Composable
private fun ByMonth(categories: List<Category>, stats: StatsCalculator) {
    val locale = LocalConfiguration.current.locales[0]
    var index by rememberSaveable { mutableIntStateOf(0) }
    val category = categories.getOrElse(index) { categories.first() }
    val months = remember(locale) { Month.entries.map { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) } }
    Text(stringResource(R.string.by_month_title), style = MaterialTheme.typography.titleSmall)
    Stepper(category.name) { index = Math.floorMod(index + it, categories.size) }
    AreaChart(stats.byMonth(category.id), months, category.composeColor.visibleOn(isDark), Modifier.fillMaxWidth().height(260.dp))
}
