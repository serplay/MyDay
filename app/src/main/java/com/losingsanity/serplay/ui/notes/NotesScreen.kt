package com.losingsanity.serplay.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.NoteWithPhotos
import com.losingsanity.serplay.data.TrackerRow
import com.losingsanity.serplay.ui.components.EmptyState
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.SoftCard
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.dayColors
import com.losingsanity.serplay.ui.components.popIn
import com.losingsanity.serplay.ui.dayentry.DayEntrySheet
import com.losingsanity.serplay.ui.dayentry.PhotoThumbnail
import com.losingsanity.serplay.ui.dayentry.PhotoViewer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

data class NotesState(val row: TrackerRow, val notes: List<NoteWithPhotos>, val days: Map<LocalDate, List<Color>>)

class NotesViewModel(private val container: AppContainer, private val trackerId: Long) : ViewModel() {
    private val repo = container.repository

    val state = combine(repo.tracker(trackerId), repo.notes(trackerId), repo.allEntries(trackerId)) { row, notes, entries ->
        row?.let { NotesState(it, notes, dayColors(entries, it.categories)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun photo(name: String): File = container.photos.file(name)

    fun setDay(date: LocalDate, categories: Set<Long>) {
        container.scope.launch { repo.setDay(trackerId, date, categories) }
    }
}

@Composable
fun NotesScreen(model: NotesViewModel, onBack: () -> Unit) {
    val state = model.state.collectAsStateWithLifecycle().value
    val locale = LocalConfiguration.current.locales[0]
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    var newestFirst by rememberSaveable { mutableStateOf(true) }
    var openDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var openPhoto by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            ScreenBar(stringResource(R.string.notes_and_images), onBack) {
                IconAction(R.drawable.ic_sort, if (newestFirst) R.string.sort_newest else R.string.sort_oldest) {
                    newestFirst = !newestFirst
                }
            }
        },
    ) { padding ->
        if (state == null) return@Scaffold
        if (state.notes.isEmpty()) {
            EmptyState(stringResource(R.string.notes_empty), Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(if (newestFirst) state.notes else state.notes.asReversed(), key = { _, it -> it.note.id }) { i, item ->
                SoftCard(Modifier.animateItem().popIn(i), { openDay = item.note.date }) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(14.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(item.note.date.format(format), style = MaterialTheme.typography.titleSmall)
                                state.days[item.note.date].orEmpty().forEach { Swatch(it, 12.dp) }
                            }
                            if (item.note.text.isNotEmpty()) {
                                Text(
                                    item.note.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 6,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        item.photos.firstOrNull()?.let { first ->
                            Column(Modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                                PhotoThumbnail(model.photo(first.fileName), 56) { openPhoto = first.fileName }
                                if (item.photos.size > 1) {
                                    Text("+${item.photos.size - 1}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (state != null) {
        openDay?.let { date -> DayEntrySheet(state.row, date, { openDay = null }) { model.setDay(date, it) } }
    }
    openPhoto?.let { PhotoViewer(model.photo(it)) { openPhoto = null } }
}
