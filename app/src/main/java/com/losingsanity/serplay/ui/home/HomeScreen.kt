package com.losingsanity.serplay.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.TrackerRow
import com.losingsanity.serplay.ui.components.AppIcon
import com.losingsanity.serplay.ui.components.CategoryChip
import com.losingsanity.serplay.ui.components.EmptyState
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.MIN_YEAR
import com.losingsanity.serplay.ui.components.SoftCard
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.YearGridCanvas
import com.losingsanity.serplay.ui.components.YearSwitcher
import com.losingsanity.serplay.ui.components.composeColor
import com.losingsanity.serplay.ui.components.dayColors
import com.losingsanity.serplay.ui.components.popIn
import com.losingsanity.serplay.ui.components.pressScale
import com.losingsanity.serplay.ui.components.rememberIntro
import com.losingsanity.serplay.ui.components.rememberToday
import com.losingsanity.serplay.ui.components.rememberYearPager
import com.losingsanity.serplay.ui.components.showYear
import com.losingsanity.serplay.ui.components.year
import com.losingsanity.serplay.ui.theme.Leaf
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [days] holds the colours of every loaded year. */
data class TrackerTile(val row: TrackerRow, val days: Map<Int, Map<LocalDate, List<Color>>>, val logged: Map<LocalDate, Set<Long>>)

data class HomeState(val year: Int, val tiles: List<TrackerTile>)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val year = MutableStateFlow(LocalDate.now().year)

    /**
     * Null until the first load, so the empty state never flashes.
     * Neighbouring years are loaded too, ready to be swiped in.
     */
    val state = year.flatMapLatest { y -> repo.entries(y - 1..y + 1).map { y to it } }
        .combine(repo.trackers()) { (y, entries), rows ->
            val byTracker = entries.groupBy { it.trackerId }
            HomeState(
                y,
                rows.map { row ->
                    val own = byTracker[row.tracker.id].orEmpty()
                    TrackerTile(
                        row,
                        own.groupBy { it.date.year }.mapValues { (_, inYear) -> dayColors(inYear, row.categories) },
                        own.groupBy({ it.date }, { it.categoryId }).mapValues { it.value.toSet() },
                    )
                },
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun showYear(value: Int) { year.value = value }

    fun toggle(trackerId: Long, date: LocalDate, categoryId: Long) {
        container.scope.launch { repo.toggle(trackerId, date, categoryId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(model: HomeViewModel, onTracker: (Long, Int) -> Unit, onTemplates: () -> Unit) {
    val state = model.state.collectAsStateWithLifecycle().value
    val today = rememberToday()
    var menu by remember { mutableStateOf(false) }
    var quickLog by rememberSaveable { mutableStateOf(false) }
    val pager = rememberYearPager(today.year, today.year)
    val intro = rememberIntro(pager)
    LaunchedEffect(pager) { snapshotFlow { pager.year }.collect(model::showYear) }
    // First visible item and its offset, so a swiped-in year continues at the same height.
    var top by rememberSaveable { mutableStateOf(0 to 0) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_logo), null, Modifier.size(26.dp), Color.Unspecified)
                        Text(
                            stringResource(R.string.app_name),
                            Modifier.padding(start = 6.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                title = { YearSwitcher(pager) },
                actions = {
                    IconAction(R.drawable.ic_more, R.string.more) { menu = true }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(stringResource(R.string.new_tracker)) }, { menu = false; onTemplates() })
                    }
                },
                // The bar animates its own colour with a lag, which shows when the theme changes.
                modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                colors = TopAppBarDefaults.topAppBarColors(Color.Transparent, Color.Transparent),
            )
        },
        floatingActionButton = {
            if (!state?.tiles.isNullOrEmpty()) {
                val press = remember { MutableInteractionSource() }
                FloatingActionButton(
                    { quickLog = true },
                    Modifier.pressScale(press, 0.85f),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    interactionSource = press,
                ) {
                    AppIcon(R.drawable.ic_bolt, stringResource(R.string.quick_log), Modifier.size(30.dp), Leaf)
                }
            }
        },
    ) { padding ->
        when {
            state == null -> Unit
            state.tiles.isEmpty() -> EmptyState(
                stringResource(R.string.empty_text),
                Modifier.padding(padding),
                title = stringResource(R.string.empty_title),
            ) { Button(onTemplates) { Text(stringResource(R.string.browse_templates)) } }
            else -> HorizontalPager(pager, Modifier.fillMaxSize().padding(padding), key = { it }) { page ->
                val year = page + MIN_YEAR
                val first = remember { intro(page) }
                val grid = remember { LazyGridState(top.first, top.second) }
                val current = pager.currentPage == page
                LaunchedEffect(current) {
                    if (current) snapshotFlow { grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset }.collect { top = it }
                    else snapshotFlow { top }.collect { grid.scrollToItem(it.first, it.second) }
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(160.dp),
                    Modifier.fillMaxSize(),
                    grid,
                    contentPadding = PaddingValues(10.dp, 10.dp, 10.dp, 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(state.tiles, key = { _, it -> it.row.tracker.id }) { i, tile ->
                        Tile(tile, year, today, if (first) Modifier.animateItem().popIn(i) else Modifier.animateItem()) { onTracker(tile.row.tracker.id, year) }
                    }
                }
            }
        }
    }

    if (quickLog && state != null) {
        // Today's entries are only loaded around the current year, and the result should be visible.
        LaunchedEffect(Unit) { pager.showYear(today.year) }
        QuickLogSheet(state.tiles, today, { quickLog = false }, model::toggle)
    }
}

@Composable
private fun Tile(tile: TrackerTile, year: Int, today: LocalDate, modifier: Modifier, onClick: () -> Unit) =
    SoftCard(modifier, onClick) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(6.dp)) {
            Text(
                "${tile.row.tracker.name}${tile.row.tracker.emoji}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                YearGridCanvas(year, tile.days[year].orEmpty(), today, Modifier.weight(1f))
                Column(Modifier.padding(end = 6.dp), Arrangement.spacedBy(7.dp)) {
                    tile.row.categories.take(12).forEach { Swatch(it.composeColor, 11.dp) }
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickLogSheet(
    tiles: List<TrackerTile>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onToggle: (Long, LocalDate, Long) -> Unit,
) = ModalBottomSheet(
    onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) {
    LazyColumn(contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Text(stringResource(R.string.quick_log_title), style = MaterialTheme.typography.titleLarge) }
        items(tiles, key = { it.row.tracker.id }) { tile ->
            Column {
                Text("${tile.row.tracker.name} ${tile.row.tracker.emoji}", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tile.row.categories.forEach { category ->
                        CategoryChip(category, category.id in tile.logged[today].orEmpty()) {
                            onToggle(tile.row.tracker.id, today, category.id)
                        }
                    }
                }
            }
        }
    }
}
