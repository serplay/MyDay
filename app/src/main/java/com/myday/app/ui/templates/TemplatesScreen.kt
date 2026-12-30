package com.myday.app.ui.templates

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.myday.app.R
import com.myday.app.domain.Templates
import com.myday.app.ui.components.ScreenBar
import com.myday.app.ui.components.Swatch

@Composable
fun TemplatesScreen(onBack: () -> Unit, onPick: (String?) -> Unit) =
    Scaffold(topBar = { ScreenBar(stringResource(R.string.templates_title), onBack) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TemplateCard("✏️", stringResource(R.string.blank_tracker), stringResource(R.string.blank_tracker_text), emptyList()) { onPick(null) }
            }
            items(Templates.all, key = { it.id }) { template ->
                val names = template.categories.map { stringResource(it.name) }.joinToString()
                TemplateCard(template.emoji, stringResource(template.name), names, template.categories.map { it.color }) {
                    onPick(template.id)
                }
            }
        }
    }

@Composable
private fun TemplateCard(emoji: String, name: String, text: String, colors: List<Long>, onClick: () -> Unit) =
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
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
