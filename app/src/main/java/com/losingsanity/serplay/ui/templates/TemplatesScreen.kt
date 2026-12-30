package com.losingsanity.serplay.ui.templates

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.R
import com.losingsanity.serplay.domain.Templates
import com.losingsanity.serplay.ui.components.ScreenBar
import com.losingsanity.serplay.ui.components.SoftCard
import com.losingsanity.serplay.ui.components.Swatch
import com.losingsanity.serplay.ui.components.popIn

@Composable
fun TemplatesScreen(onBack: () -> Unit, onPick: (String?) -> Unit) =
    Scaffold(topBar = { ScreenBar(stringResource(R.string.templates_title), onBack) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TemplateCard("✏️", stringResource(R.string.blank_tracker), stringResource(R.string.blank_tracker_text), emptyList(), 0) { onPick(null) }
            }
            itemsIndexed(Templates.all, key = { _, it -> it.id }) { i, template ->
                val names = template.categories.map { stringResource(it.name) }.joinToString()
                TemplateCard(template.emoji, stringResource(template.name), names, template.categories.map { it.color }, i + 1) {
                    onPick(template.id)
                }
            }
        }
    }

@Composable
private fun TemplateCard(emoji: String, name: String, text: String, colors: List<Long>, index: Int, onClick: () -> Unit) =
    SoftCard(Modifier.popIn(index), onClick) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            Text(emoji, style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (colors.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { colors.forEach { Swatch(Color(it), 18.dp) } }
                }
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
