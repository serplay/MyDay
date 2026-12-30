package com.myday.app.ui.tracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.myday.app.R
import com.myday.app.ui.components.EmptyState
import com.myday.app.ui.components.IconAction
import com.myday.app.ui.components.ScreenBar
import com.myday.app.ui.components.Swatch
import com.myday.app.ui.components.composeColor
import com.myday.app.ui.home.HomeViewModel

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
                items(state.tiles, key = { it.row.tracker.id }) { tile ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { onTracker(tile.row.tracker.id, state.year) }.padding(16.dp),
                            Arrangement.spacedBy(14.dp),
                            Alignment.CenterVertically,
                        ) {
                            Text(tile.row.tracker.emoji, style = MaterialTheme.typography.headlineSmall)
                            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                                Text(tile.row.tracker.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    pluralStringResource(R.plurals.days_logged, tile.days.size, tile.days.size),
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
