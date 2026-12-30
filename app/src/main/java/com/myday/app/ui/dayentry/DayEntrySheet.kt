package com.myday.app.ui.dayentry

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.myday.app.AppContainer
import com.myday.app.R
import com.myday.app.container
import com.myday.app.data.TrackerRow
import com.myday.app.ui.components.AppIcon
import com.myday.app.ui.components.Swatch
import com.myday.app.ui.components.composeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Edits one day: categories, note and photos. Nothing is stored until Save is pressed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayEntrySheet(
    row: TrackerRow,
    date: LocalDate,
    onDismiss: () -> Unit,
    onSaveDay: (Set<Long>) -> Unit,
) {
    val container: AppContainer = LocalContext.current.container
    val locale = LocalConfiguration.current.locales[0]
    val trackerId = row.tracker.id

    var loaded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(ArrayList<Long>()) }
    var text by rememberSaveable { mutableStateOf("") }
    var photos by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    /** Files copied during this edit; removed again if the edit does not keep them. */
    var added by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var photoFailed by rememberSaveable { mutableStateOf(false) }
    var openPhoto by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (loaded) return@LaunchedEffect
        selected = ArrayList(container.repository.day(trackerId, date))
        container.repository.note(trackerId, date)?.let { note ->
            text = note.note.text
            photos = ArrayList(note.photos.map { it.fileName })
        }
        loaded = true
    }

    fun discardFiles(names: List<String>) {
        container.scope.launch(Dispatchers.IO) { container.photos.delete(names) }
    }

    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(10)) { uris ->
        photoFailed = false
        container.scope.launch {
            uris.forEach { uri ->
                runCatching { container.photos.import(uri) }
                    .onSuccess {
                        added = ArrayList(added + it)
                        photos = ArrayList(photos + it)
                    }
                    .onFailure { photoFailed = true }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            discardFiles(added)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text("${row.tracker.name} ${row.tracker.emoji}", style = MaterialTheme.typography.titleLarge)
                Text(
                    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.categories.forEach { category ->
                    val on = category.id in selected
                    FilterChip(
                        selected = on,
                        enabled = loaded,
                        onClick = { selected = ArrayList(if (on) selected - category.id else selected + category.id) },
                        label = { Text(category.name) },
                        leadingIcon = { Swatch(category.composeColor) },
                        trailingIcon = if (on) ({ AppIcon(R.drawable.ic_check, null, Modifier.size(18.dp)) }) else null,
                    )
                }
            }
            if (selected.isNotEmpty()) {
                TextButton({ selected = ArrayList() }) { Text(stringResource(R.string.clear_selection)) }
            }
            OutlinedTextField(
                text,
                { text = it },
                Modifier.fillMaxWidth(),
                enabled = loaded,
                label = { Text(stringResource(R.string.note_hint)) },
                minLines = 2,
                maxLines = 6,
            )
            if (photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos, key = { it }) { name ->
                        Box {
                            PhotoThumbnail(container.photos.file(name), 88) { openPhoto = name }
                            FilledIconButton(
                                { photos = ArrayList(photos - name) },
                                Modifier.align(Alignment.TopEnd).size(32.dp).padding(4.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.6f)),
                            ) {
                                AppIcon(R.drawable.ic_close, stringResource(R.string.remove_photo), Modifier.size(14.dp), Color.White)
                            }
                        }
                    }
                }
            }
            if (photoFailed) Text(stringResource(R.string.photo_failed), color = MaterialTheme.colorScheme.error)
            OutlinedButton({ picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, enabled = loaded) {
                AppIcon(R.drawable.ic_photo, null, Modifier.padding(end = 8.dp).size(18.dp))
                Text(stringResource(R.string.add_photos))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                TextButton({ discardFiles(added); onDismiss() }) { Text(stringResource(R.string.cancel)) }
                Button(
                    {
                        onSaveDay(selected.toSet())
                        val kept = photos.toList()
                        container.scope.launch { container.repository.saveNote(trackerId, date, text, kept) }
                        discardFiles(added - kept.toSet())
                        onDismiss()
                    },
                    enabled = loaded,
                ) { Text(stringResource(R.string.save)) }
            }
        }
    }
    openPhoto?.let { PhotoViewer(container.photos.file(it)) { openPhoto = null } }
}

@Composable
fun PhotoThumbnail(file: File, size: Int, onClick: () -> Unit) = AsyncImage(
    file,
    stringResource(R.string.open_photo),
    Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
    contentScale = ContentScale.Crop,
)

@Composable
fun PhotoViewer(file: File, onClose: () -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        AsyncImage(
            file,
            stringResource(R.string.close),
            Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClose),
        )
    }
