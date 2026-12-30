package com.losingsanity.serplay.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.R
import com.losingsanity.serplay.ui.theme.Ink
import com.losingsanity.serplay.ui.theme.Palette
import com.losingsanity.serplay.ui.theme.isDark
import com.losingsanity.serplay.ui.theme.visibleOn

/** Adds a category, or edits one when [name] is not null. */
@Composable
fun CategoryDialog(
    name: String?,
    color: Long,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (String, Long) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(name.orEmpty()) }
    var selected by rememberSaveable { mutableLongStateOf(color) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (name == null) R.string.add_category else R.string.edit_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    text,
                    { text = it.take(40) },
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                )
                Text(stringResource(R.string.colour), style = MaterialTheme.typography.labelLarge)
                FlowRow {
                    val colors = if (color in Palette) Palette else listOf(color) + Palette
                    colors.forEachIndexed { i, c ->
                        val label = stringResource(R.string.colour_n, i + 1)
                        Box(
                            Modifier
                                .size(44.dp)
                                .selectable(c == selected, role = Role.RadioButton) { selected = c }
                                .semantics { contentDescription = label }
                                .padding(5.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(c).visibleOn(isDark))
                                .then(
                                    if (c == selected) Modifier.border(BorderStroke(2.5.dp, if (c == 0xFF1B0A24 && !isDark) Color.Gray else Ink), RoundedCornerShape(9.dp))
                                    else Modifier,
                                ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ onSave(text.trim(), selected); onDismiss() }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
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
