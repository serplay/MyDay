package com.losingsanity.serplay.ui.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.Category
import com.losingsanity.serplay.data.Entry
import com.losingsanity.serplay.data.TrackerRow
import com.losingsanity.serplay.domain.YearGrid
import com.losingsanity.serplay.ui.components.AppIcon
import com.losingsanity.serplay.ui.components.CategoryDialog
import com.losingsanity.serplay.ui.components.ConfirmDialog
import com.losingsanity.serplay.ui.components.GRID_HEADER_HEIGHT
import com.losingsanity.serplay.ui.components.GRID_LABEL_WIDTH
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.MIN_YEAR
import com.losingsanity.serplay.ui.components.MonthCalendar
import com.losingsanity.serplay.ui.components.SlideSwap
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
import com.losingsanity.serplay.ui.dayentry.DayEntrySheet
import com.losingsanity.serplay.ui.theme.Palette
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [row] is null once the tracker no longer exists. Both maps are keyed by year. */
data class TrackerState(
    val row: TrackerRow?,
    val entries: Map<Int, List<Entry>>,
    val days: Map<Int, Map<LocalDate, List<Color>>>,
)

class TrackerViewModel(private val container: AppContainer, private val trackerId: Long, val startYear: Int) : ViewModel() {
    private val repo = container.repository
    private val undoStack = MutableStateFlow<List<Pair<LocalDate, Set<Long>>>>(emptyList())

    /** All years at once, so swiping between them never waits for data. */
    val state: StateFlow<TrackerState?> = repo.allEntries(trackerId)
        .combine(repo.tracker(trackerId)) { all, row ->
            val entries = all.groupBy { it.date.year }
            TrackerState(row, entries, entries.mapValues { (_, inYear) -> dayColors(inYear, row?.categories.orEmpty()) })
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val canUndo: StateFlow<Boolean> = undoStack.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setDay(date: LocalDate, categories: Set<Long>) {
        container.scope.launch {
            val before = repo.setDay(trackerId, date, categories)
            if (before != categories) undoStack.value = (undoStack.value + (date to before)).takeLast(50)
        }
    }

    /** Reverts the latest day change and returns the year it belongs to. */
    fun undo(): Int? {
        val (date, categories) = undoStack.value.lastOrNull() ?: return null
        undoStack.value = undoStack.value.dropLast(1)
        container.scope.launch { repo.setDay(trackerId, date, categories) }
        return date.year
    }

    fun saveCategory(existing: Category?, name: String, color: Long) {
        container.scope.launch {
            if (existing == null) repo.addCategory(trackerId, name, color)
            else repo.updateCategory(existing.copy(name = name, color = color))
        }
    }

    suspend fun entryCount(categoryId: Long): Int = repo.entryCount(categoryId)
    fun deleteCategory(id: Long) { container.scope.launch { repo.deleteCategory(id) } }
    fun deleteTracker() { container.scope.launch { repo.deleteTracker(trackerId) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerScreen(
    model: TrackerViewModel,
    onBack: () -> Unit,
    onStats: (Int) -> Unit,
    onNotes: () -> Unit,
    onGoals: (Int) -> Unit,
    onEdit: () -> Unit,
) {
    val state = model.state.collectAsStateWithLifecycle().value
    val canUndo by model.canUndo.collectAsStateWithLifecycle()
    val today = rememberToday()
    val scope = rememberCoroutineScope()
    val pager = rememberYearPager(model.startYear, today.year)
    val intro = rememberIntro(pager)
    val yearScroll = rememberScrollState()
    // Month shown in the calendar; swiping to another year stays on it.
    var topMonth by rememberSaveable { mutableStateOf(today.monthValue - 1 to 0) }

    var calendar by rememberSaveable { mutableStateOf(false) }
    var openDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var menu by remember { mutableStateOf(false) }
    var addCategory by rememberSaveable { mutableStateOf(false) }
    var editCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var categoryToDelete by remember { mutableStateOf<Pair<Long, Int>?>(null) }

    val deleted = state != null && state.row == null
    LaunchedEffect(deleted) { if (deleted) onBack() }
    val row = state?.row

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        row?.tracker?.let { it.name + it.emoji }.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { IconAction(R.drawable.ic_chevron_left, R.string.back, onClick = onBack) },
                actions = {
                    IconAction(R.drawable.ic_undo, R.string.undo, enabled = canUndo) {
                        model.undo()?.let { scope.launch { pager.showYear(it) } }
                    }
                    if (calendar) IconAction(R.drawable.ic_grid, R.string.show_year) { calendar = false }
                    else IconAction(R.drawable.ic_calendar, R.string.show_calendar) { calendar = true }
                    IconAction(R.drawable.ic_chart, R.string.statistics) { onStats(pager.year) }
                    IconAction(R.drawable.ic_more, R.string.more) { menu = true }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(stringResource(R.string.notes_and_images)) }, { menu = false; onNotes() })
                        DropdownMenuItem({ Text(stringResource(R.string.goals)) }, { menu = false; onGoals(pager.year) })
                        DropdownMenuItem({ Text(stringResource(R.string.edit_tracker)) }, { menu = false; onEdit() })
                        DropdownMenuItem(
                            { Text(stringResource(R.string.delete_tracker), color = MaterialTheme.colorScheme.error) },
                            { menu = false; confirmDelete = true },
                        )
                    }
                },
                // The bar animates its own colour with a lag, which shows when the theme changes.
                modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                colors = TopAppBarDefaults.topAppBarColors(Color.Transparent, Color.Transparent),
            )
        },
        floatingActionButton = {
            if (row != null) {
                val press = remember { MutableInteractionSource() }
                FloatingActionButton(
                    { openDay = today },
                    Modifier.pressScale(press, 0.85f),
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    interactionSource = press,
                ) {
                    AppIcon(R.drawable.ic_add, stringResource(R.string.log_today))
                }
            }
        },
    ) { padding ->
        if (state == null || row == null) return@Scaffold
        Surface(
            Modifier.fillMaxSize().padding(padding).padding(8.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(start = 6.dp, end = 4.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally)) {
                    YearSwitcher(pager)
                }
                Row(Modifier.weight(1f)) {
                    HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 12.dp, key = { it }) { page ->
                        val year = page + MIN_YEAR
                        val days = state.days[year].orEmpty()
                        val first = remember { intro(page) }
                        SlideSwap(calendar, forward = calendar) { month ->
                            if (month) {
                                val names = remember(state) {
                                    val byId = row.categories.associate { it.id to it.name }
                                    state.entries[year].orEmpty().groupBy({ it.date }, { byId[it.categoryId] })
                                        .mapValues { (_, v) -> v.filterNotNull().joinToString() }
                                }
                                val empty = stringResource(R.string.not_logged)
                                val list = remember { LazyListState(topMonth.first, topMonth.second) }
                                val current = pager.currentPage == page
                                LaunchedEffect(current) {
                                    if (current) snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { topMonth = it }
                                    else snapshotFlow { topMonth }.collect { list.scrollToItem(it.first, it.second) }
                                }
                                MonthCalendar(
                                    year, days, today,
                                    { names[it].orEmpty().ifEmpty { empty } },
                                    { openDay = it },
                                    Modifier.padding(start = 6.dp),
                                    list,
                                )
                            } else {
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                    // Shrink the grid to show the whole year at once, unless cells would get too small to tap.
                                    val fitted = GRID_LABEL_WIDTH + (maxHeight - GRID_HEADER_HEIGHT - 4.dp) / YearGrid.DAYS * YearGrid.MONTHS
                                    val gridWidth = minOf(fitted, maxWidth)
                                    val fits = fitted >= GRID_LABEL_WIDTH + 17.dp * YearGrid.MONTHS
                                    Box(Modifier.fillMaxSize().verticalScroll(yearScroll), Alignment.TopCenter) {
                                        YearGridCanvas(
                                            year, days, today,
                                            if (fits) Modifier.width(gridWidth) else Modifier,
                                            labels = true,
                                            intro = first,
                                        ) { if (it <= today) openDay = it }
                                    }
                                }
                            }
                        }
                    }
                    Legend(row.categories, { editCategoryId = it.id }, { addCategory = true })
                }
            }
        }
    }

    if (row == null) return
    openDay?.let { date -> DayEntrySheet(row, date, { openDay = null }) { model.setDay(date, it) } }
    if (addCategory) {
        val unused = Palette.firstOrNull { c -> row.categories.none { it.color == c } } ?: Palette.first()
        CategoryDialog(null, unused, { addCategory = false }) { name, color -> model.saveCategory(null, name, color) }
    }
    row.categories.firstOrNull { it.id == editCategoryId }?.let { category ->
        val delete = { scope.launch { categoryToDelete = category.id to model.entryCount(category.id) }; Unit }
        CategoryDialog(
            category.name, category.color, { editCategoryId = null },
            onDelete = if (row.categories.size > 1) delete else null,
        ) { name, color -> model.saveCategory(category, name, color) }
    }
    categoryToDelete?.let { (id, count) ->
        ConfirmDialog(
            stringResource(R.string.delete_category_title),
            pluralStringResource(R.plurals.delete_category_text, count, count),
            stringResource(R.string.delete),
            { categoryToDelete = null },
        ) { model.deleteCategory(id) }
    }
    if (confirmDelete) {
        ConfirmDialog(
            stringResource(R.string.delete_tracker_title),
            stringResource(R.string.delete_tracker_text),
            stringResource(R.string.delete),
            { confirmDelete = false },
            model::deleteTracker,
        )
    }
}

@Composable
private fun Legend(categories: List<Category>, onCategory: (Category) -> Unit, onAdd: () -> Unit) =
    Column(
        Modifier.width(84.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val editLabel = stringResource(R.string.edit_category)
        categories.forEachIndexed { i, category ->
            Column(
                Modifier.popIn(i).clickable(onClickLabel = editLabel) { onCategory(category) }.padding(vertical = 6.dp).width(80.dp),
                Arrangement.spacedBy(5.dp),
                Alignment.CenterHorizontally,
            ) {
                Text(
                    category.name,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Swatch(category.composeColor, 22.dp)
            }
        }
        IconAction(R.drawable.ic_add, R.string.add_category, onClick = onAdd)
    }
