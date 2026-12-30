package com.losingsanity.serplay.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

const val MIN_YEAR = 2000

/** One page per year, up to the current one. The pager is the only owner of the visible year. */
@Composable
fun rememberYearPager(startYear: Int, today: Int): PagerState {
    val last by rememberUpdatedState(today)
    return rememberPagerState((startYear.coerceIn(MIN_YEAR, today)) - MIN_YEAR) { last - MIN_YEAR + 1 }
}

val PagerState.year: Int get() = currentPage + MIN_YEAR

suspend fun PagerState.showYear(year: Int) = animateScrollToPage(year - MIN_YEAR)

@Composable
fun YearSwitcher(pager: PagerState) =
    PagerSwitcher(pager, R.string.previous_year, R.string.next_year) { (it + MIN_YEAR).toString() }

/** Arrows around a label. The label follows the finger, together with the pages. */
@Composable
fun PagerSwitcher(
    pager: PagerState,
    @StringRes previous: Int,
    @StringRes next: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    label: (Int) -> String,
) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    val scope = rememberCoroutineScope()
    // Steps from the page being scrolled to, so quick taps add up.
    fun step(by: Int) {
        val target = (pager.targetPage + by).coerceIn(0, pager.pageCount - 1)
        scope.launch { pager.animateScrollToPage(target) }
    }
    IconAction(R.drawable.ic_chevron_left, previous, enabled = pager.currentPage > 0) { step(-1) }
    Text(
        label(pager.currentPage),
        (if (modifier == Modifier) Modifier else Modifier.weight(1f).fillMaxWidth()).graphicsLayer {
            // The text changes halfway between pages, exactly when it is invisible.
            val offset = pager.currentPageOffsetFraction
            translationX = -offset * 56.dp.toPx()
            alpha = 1f - 2f * abs(offset).coerceAtMost(0.5f)
        },
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
    IconAction(R.drawable.ic_chevron_right, next, enabled = pager.currentPage < pager.pageCount - 1) { step(1) }
}

/** True for a page that is on screen before any swipe. Only such a page plays its entry animation. */
@Composable
fun rememberIntro(pager: PagerState): (Int) -> Boolean {
    val first = remember { pager.currentPage }
    var moved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { pager.isScrollInProgress }.first { it }
        moved = true
    }
    return { page -> page == first && !moved }
}
