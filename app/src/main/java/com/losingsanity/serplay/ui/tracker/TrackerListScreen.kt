package com.losingsanity.serplay.ui.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.losingsanity.serplay.R
import com.losingsanity.serplay.ui.components.EmptyState
import com.losingsanity.serplay.ui.components.IconAction
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.SoftCard
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.composeColor
import com.losingsanity.serplay.ui.components.popIn
import com.losingsanity.serplay.ui.home.HomeViewModel

@Composable
fun TrackerListScreen(model: HomeViewModel, onTracker: (Long, Int) -> Unit, onTemplates: () -> Unit) {
    val state = model.state.collectAsStateWithLifecycle().value
    Scaffold(
        topBar = {
            ScreenBar(stringResource(R.string.nav_trackers), null) {
                IconAction(R.drawable.ic_add, R.string.new_tracker, onClick = onTemplates)
            }
        },
    ) { padding ->
        when {
            state == null -> Unit
            state.tiles.isEmpty() -> EmptyState(stringResource(R.string.empty_text), Modifier.padding(padding)) {
                Button(onTemplates) { Text(stringResource(R.string.browse_templates)) }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(state.tiles, key = { _, it -> it.row.tracker.id }) { i, tile ->
                    val logged = tile.days[state.year].orEmpty().size
                    SoftCard(Modifier.animateItem().popIn(i), { onTracker(tile.row.tracker.id, state.year) }) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            Arrangement.spacedBy(14.dp),
                            Alignment.CenterVertically,
                        ) {
                            Text(tile.row.tracker.emoji, style = MaterialTheme.typography.headlineSmall)
                            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                                Text(tile.row.tracker.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    pluralStringResource(R.plurals.days_logged, logged, logged),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    tile.row.categories.take(12).forEach { Swatch(it.composeColor, 12.dp) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
