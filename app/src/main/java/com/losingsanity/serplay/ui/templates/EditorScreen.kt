package com.losingsanity.serplay.ui.templates

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.CategoryDraft
import com.losingsanity.serplay.domain.Templates
import com.losingsanity.serplay.ui.components.CategoryDialog
import com.losingsanity.serplay.ui.components.ConfirmDialog
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.firstEmoji
import com.losingsanity.serplay.ui.theme.Palette
import kotlinx.coroutines.launch

/** Creates a tracker from a template ([trackerId] = 0) or edits an existing one. */
class EditorViewModel(
    private val container: AppContainer,
    val trackerId: Long,
    templateId: String?,
    context: Context,
) : ViewModel() {
    var name by mutableStateOf("")
    var emoji by mutableStateOf("")
    val categories = mutableStateListOf<CategoryDraft>()
    private var saving = false

    init {
        val template = Templates.byId(templateId)
        if (trackerId != 0L) {
            viewModelScope.launch {
                container.repository.trackerNow(trackerId)?.let { row ->
                    name = row.tracker.name
                    emoji = row.tracker.emoji
                    categories += row.categories.map { CategoryDraft(it.id, it.name, it.color) }
                }
            }
        } else if (template != null) {
            name = context.getString(template.name)
            emoji = template.emoji
            categories += template.categories.map { CategoryDraft(name = context.getString(it.name), color = it.color) }
        }
    }

    val canSave: Boolean get() = name.isNotBlank() && categories.isNotEmpty()

    suspend fun entryCount(draft: CategoryDraft): Int =
        if (draft.id == 0L) 0 else container.repository.entryCount(draft.id)

    fun save(onSaved: (Long) -> Unit) {
        if (saving || !canSave) return
        saving = true
        container.scope.launch {
            val id = if (trackerId == 0L) {
                container.repository.createTracker(name.trim(), firstEmoji(emoji), categories.toList())
            } else {
                container.repository.updateTracker(trackerId, name.trim(), firstEmoji(emoji), categories.toList())
                trackerId
            }
            onSaved(id)
        }
    }
}

@Composable
fun EditorScreen(model: EditorViewModel, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    var editing by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Pair<CategoryDraft, Int>?>(null) }
    val scope = rememberCoroutineScope()

    fun remove(draft: CategoryDraft) {
        scope.launch {
            val count = model.entryCount(draft)
            if (count == 0) model.categories.remove(draft) else deleting = draft to count
        }
    }

    Scaffold(
        topBar = { ScreenBar(stringResource(if (model.trackerId == 0L) R.string.new_tracker else R.string.edit_tracker), onBack) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    model.emoji,
                    { model.emoji = it.take(24) },
                    Modifier.width(92.dp),
                    label = { Text(stringResource(R.string.emoji)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    model.name,
                    { model.name = it.take(40) },
                    Modifier.weight(1f),
                    label = { Text(stringResource(R.string.tracker_name)) },
                    singleLine = true,
                )
            }
            Text(stringResource(R.string.categories), style = MaterialTheme.typography.titleMedium)
            if (model.categories.isEmpty()) {
                Text(stringResource(R.string.need_category), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column {
                model.categories.forEachIndexed { i, category ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(onClickLabel = stringResource(R.string.edit_category)) { editing = i }
                            .padding(start = 4.dp),
                        Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically,
                    ) {
                        Swatch(Color(category.color), 26.dp)
                        Text(category.name, Modifier.weight(1f))
                        IconAction(R.drawable.ic_close, R.string.delete) { remove(category) }
                    }
                }
            }
            OutlinedButton({ adding = true }) { Text(stringResource(R.string.add_category)) }
            Button({ model.save(onSaved) }, Modifier.fillMaxWidth(), enabled = model.canSave) {
                Text(stringResource(R.string.save))
            }
        }
    }

    if (adding) {
        val unused = Palette.firstOrNull { c -> model.categories.none { it.color == c } } ?: Palette.first()
        CategoryDialog(null, unused, { adding = false }) { name, color ->
            model.categories += CategoryDraft(name = name, color = color)
        }
    }
    editing?.let { i ->
        val category = model.categories.getOrNull(i) ?: return@let
        CategoryDialog(category.name, category.color, { editing = null }) { name, color ->
            model.categories[i] = category.copy(name = name, color = color)
        }
    }
    deleting?.let { (draft, count) ->
        ConfirmDialog(
            stringResource(R.string.delete_category_title),
            pluralStringResource(R.plurals.delete_category_text, count, count),
            stringResource(R.string.delete),
            { deleting = null },
        ) { model.categories.remove(draft) }
    }
}
