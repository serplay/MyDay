package com.losingsanity.serplay.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.losingsanity.serplay.AppTheme
import com.losingsanity.serplay.R
import com.losingsanity.serplay.container
import com.losingsanity.serplay.ui.components.EmptyState
import com.losingsanity.serplay.ui.components.ScreenBar
import kotlinx.coroutines.launch

/** Lets the user pick which tracker a widget shows. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        if (container.settings.darkTheme.value) setTheme(R.style.Theme_MyDay_Dark)
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without a choice means the widget is not added.
        setResult(RESULT_CANCELED, result)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        fun choose(trackerId: Long) = lifecycleScope.launch {
            val id = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(widgetId)
            updateAppWidgetState(this@WidgetConfigActivity, id) { it[TRACKER_KEY] = trackerId }
            setResult(RESULT_OK, result)
            updateTrackerWidgets(applicationContext)
            finish()
        }

        setContent {
            AppTheme {
                val trackers = remember { container.repository.trackers() }.collectAsStateWithLifecycle(null).value
                Scaffold(topBar = { ScreenBar(stringResource(R.string.widget_choose), ::finish) }) { padding ->
                    if (trackers != null && trackers.isEmpty()) {
                        EmptyState(stringResource(R.string.widget_no_trackers), Modifier.padding(padding))
                    }
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(trackers.orEmpty(), key = { it.tracker.id }) { row ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Text(
                                    "${row.tracker.emoji}  ${row.tracker.name}",
                                    Modifier.fillMaxWidth().clickable { choose(row.tracker.id) }.padding(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
