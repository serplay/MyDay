package com.myday.app.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.myday.app.R
import com.myday.app.data.Category
import com.myday.app.data.Entry
import com.myday.app.ui.theme.IconGrey
import java.time.LocalDate

@Composable
fun AppIcon(@DrawableRes icon: Int, description: String?, modifier: Modifier = Modifier, tint: Color = IconGrey) =
    Icon(painterResource(icon), description, modifier, tint)

@Composable
fun IconAction(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) {
        AppIcon(icon, stringResource(label), tint = if (enabled) IconGrey else IconGrey.copy(alpha = 0.35f))
    }

@Composable
fun Swatch(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) =
    Box(modifier.size(size).background(color, RoundedCornerShape(size * 0.25f)))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenBar(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) =
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { if (onBack != null) IconAction(R.drawable.ic_chevron_left, R.string.back, onClick = onBack) },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )

@Composable
fun YearSwitcher(year: Int, maxYear: Int, onYear: (Int) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconAction(R.drawable.ic_chevron_left, R.string.previous_year, enabled = year > MIN_YEAR) { onYear(year - 1) }
        Text(year.toString(), style = MaterialTheme.typography.titleMedium)
        IconAction(R.drawable.ic_chevron_right, R.string.next_year, enabled = year < maxYear) { onYear(year + 1) }
    }

const val MIN_YEAR = 2000

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, title: String? = null, action: @Composable () -> Unit = {}) =
    Column(
        modifier.fillMaxSize().padding(32.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        val beat by rememberInfiniteTransition(label = "heart").animateFloat(
            1f, 1f,
            infiniteRepeatable(keyframes {
                durationMillis = 2200
                1f at 0 using Glide
                1.12f at 180 using Glide
                1f at 380 using Glide
                1.08f at 560 using Glide
                1f at 800
            }),
            label = "beat",
        )
        Icon(
            painterResource(R.drawable.ic_logo), null,
            Modifier.size(80.dp).graphicsLayer { scaleX = beat; scaleY = beat },
            Color.Unspecified,
        )
        if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action()
    }

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton({ onConfirm(); onDismiss() }) { Text(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )

/** Today's date, refreshed whenever the screen is resumed. */
@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose { }
    }
    return today
}

val Category.composeColor: Color get() = Color(color)

/** Colours of every logged day, in legend order. */
fun dayColors(entries: List<Entry>, categories: List<Category>): Map<LocalDate, List<Color>> {
    val byId = categories.associateBy { it.id }
    val order = categories.withIndex().associate { (i, c) -> c.id to i }
    return entries.filter { it.categoryId in byId }
        .groupBy { it.date }
        .mapValues { (_, day) -> day.sortedBy { order[it.categoryId] }.map { byId.getValue(it.categoryId).composeColor } }
}

/** Keeps the first visible character of [text], so an emoji made of several code points stays whole. */
fun firstEmoji(text: String): String {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return ""
    val breaks = android.icu.text.BreakIterator.getCharacterInstance().apply { setText(trimmed) }
    return trimmed.substring(0, breaks.next())
}
