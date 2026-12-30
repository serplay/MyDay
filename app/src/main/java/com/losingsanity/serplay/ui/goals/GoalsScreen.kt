package com.losingsanity.serplay.ui.goals

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.Category
import com.losingsanity.serplay.data.Goal
import com.losingsanity.serplay.data.TrackerRow
import com.losingsanity.serplay.domain.GoalProgress
import com.losingsanity.serplay.domain.LoggedDay
import com.losingsanity.serplay.ui.components.AppIcon
import com.losingsanity.serplay.ui.components.Confetti
import com.losingsanity.serplay.ui.components.ConfirmDialog
import com.losingsanity.serplay.ui.components.EmptyState
import com.losingsanity.serplay.ui.components.Glide
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.SoftCard
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.bouncy
import com.losingsanity.serplay.ui.components.composeColor
import com.losingsanity.serplay.ui.components.firstEmoji
import com.losingsanity.serplay.ui.components.popIn
import com.losingsanity.serplay.ui.theme.EmptyCell
import com.losingsanity.serplay.ui.theme.GoalPink
import com.losingsanity.serplay.ui.theme.Leaf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GoalItem(val goal: Goal, val progress: GoalProgress, val category: Category?)
data class GoalsState(val row: TrackerRow, val goals: List<GoalItem>)

class GoalsViewModel(private val container: AppContainer, private val trackerId: Long, val year: Int) : ViewModel() {
    private val repo = container.repository

    val state = combine(repo.tracker(trackerId), repo.goals(trackerId, year), repo.entries(trackerId, year)) { row, goals, entries ->
        val logged = entries.map { LoggedDay(it.date, it.categoryId) }
        row?.let {
            GoalsState(
                row,
                goals.map { g ->
                    GoalItem(g, GoalProgress.of(logged, g.categoryId, g.year, g.target), row.categories.firstOrNull { it.id == g.categoryId })
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun save(existing: Goal?, title: String, emoji: String, categoryId: Long, target: Int) {
        val goal = (existing ?: Goal(trackerId = trackerId, categoryId = categoryId, title = title, emoji = emoji, target = target, year = year))
            .copy(categoryId = categoryId, title = title, emoji = emoji, target = target)
        // A goal that has become harder or different may be celebrated again.
        val changed = existing != null && (existing.target != target || existing.categoryId != categoryId)
        container.scope.launch { repo.saveGoal(if (changed) goal.copy(celebrated = false) else goal) }
    }

    fun delete(id: Long) { container.scope.launch { repo.deleteGoal(id) } }

    fun celebrated(ids: List<Long>) { container.scope.launch { ids.forEach { repo.markCelebrated(it) } } }
}

@Composable
fun GoalsScreen(model: GoalsViewModel, onBack: () -> Unit) {
    val state = model.state.collectAsStateWithLifecycle().value
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confetti by rememberSaveable { mutableStateOf(false) }

    val fresh = state?.goals.orEmpty().filter { it.progress.reached && !it.goal.celebrated }.map { it.goal.id }
    LaunchedEffect(fresh) {
        if (fresh.isNotEmpty()) {
            confetti = true
            model.celebrated(fresh)
        }
    }

    Box {
        Scaffold(
            topBar = {
                ScreenBar("${stringResource(R.string.goals)} ${model.year}", onBack) {
                    IconAction(R.drawable.ic_add, R.string.new_goal) { adding = true }
                }
            },
        ) { padding ->
            if (state == null) return@Scaffold
            if (state.goals.isEmpty()) {
                EmptyState(stringResource(R.string.goals_empty), Modifier.padding(padding)) {
                    TextButton({ adding = true }) { Text(stringResource(R.string.new_goal)) }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(state.goals, key = { _, it -> it.goal.id }) { i, item ->
                        GoalCard(item, i, Modifier.animateItem().popIn(i)) { editingId = item.goal.id }
                    }
                }
            }
        }
        if (confetti) Confetti { confetti = false }
    }

    if (state == null) return
    if (adding) {
        GoalDialog(null, state.row, { adding = false }, null) { title, emoji, category, target ->
            model.save(null, title, emoji, category, target)
        }
    }
    state.goals.firstOrNull { it.goal.id == editingId }?.goal?.let { goal ->
        GoalDialog(goal, state.row, { editingId = null }, { deletingId = goal.id }) { title, emoji, category, target ->
            model.save(goal, title, emoji, category, target)
        }
    }
    deletingId?.let { id ->
        ConfirmDialog(
            stringResource(R.string.delete_goal_title),
            state.goals.firstOrNull { it.goal.id == id }?.goal?.title.orEmpty(),
            stringResource(R.string.delete),
            { deletingId = null },
        ) { model.delete(id) }
    }
}

@Composable
private fun GoalCard(item: GoalItem, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(item.progress.fraction) {
        fill.animateTo(item.progress.fraction, tween(900, delayMillis = 150 + index.coerceAtMost(7) * 80, easing = Glide))
    }
    // The tick lands once the bar is full.
    val tick by animateFloatAsState(if (item.progress.reached && fill.value > 0.98f) 1f else 0f, bouncy(), label = "tick")
    SoftCard(modifier, onClick) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(item.goal.emoji, style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                    Text(item.goal.title, style = MaterialTheme.typography.titleSmall)
                    item.category?.let { Swatch(it.composeColor, 13.dp) }
                }
                Text(
                    stringResource(R.string.goal_progress, item.progress.done, item.progress.target),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.progress.reached) {
                    AppIcon(R.drawable.ic_check, stringResource(R.string.goal_reached), Modifier.size(32.dp).graphicsLayer { scaleX = tick; scaleY = tick; rotationZ = (1 - tick) * -45f }, Leaf)
                }
            }
            LinearProgressIndicator(
                { fill.value },
                Modifier.fillMaxWidth().height(7.dp),
                color = if (item.progress.reached) Leaf else GoalPink,
                trackColor = EmptyCell,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun GoalDialog(
    goal: Goal?,
    row: TrackerRow,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (String, String, Long, Int) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(goal?.title.orEmpty()) }
    var emoji by rememberSaveable { mutableStateOf(goal?.emoji ?: row.tracker.emoji) }
    var categoryId by rememberSaveable { mutableLongStateOf(goal?.categoryId ?: row.categories.first().id) }
    var target by rememberSaveable { mutableStateOf(goal?.target?.toString() ?: "52") }
    val number = target.toIntOrNull()?.takeIf { it in 1..366 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (goal == null) R.string.new_goal else R.string.edit_goal)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        emoji, { emoji = it.take(24) }, Modifier.width(76.dp),
                        label = { Text(stringResource(R.string.emoji), maxLines = 1) }, singleLine = true,
                    )
                    OutlinedTextField(
                        title, { title = it.take(60) }, Modifier.weight(1f),
                        label = { Text(stringResource(R.string.goal_title)) }, singleLine = true,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.categories.forEach { c ->
                        FilterChip(c.id == categoryId, { categoryId = c.id }, { Text(c.name) }, leadingIcon = { Swatch(c.composeColor, 14.dp) })
                    }
                }
                OutlinedTextField(
                    target, { input -> target = input.filter { it.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.goal_target)) },
                    isError = number == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SuggestionChip({ target = "52" }, { Text(stringResource(R.string.goal_weekly)) })
                    SuggestionChip({ target = "12" }, { Text(stringResource(R.string.goal_monthly)) })
                }
            }
        },
        confirmButton = {
            TextButton(
                { onSave(title.trim(), firstEmoji(emoji), categoryId, number ?: return@TextButton); onDismiss() },
                enabled = title.isNotBlank() && number != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton({ onDismiss(); onDelete() }) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}
