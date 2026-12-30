package com.losingsanity.serplay.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.losingsanity.serplay.MainActivity
import com.losingsanity.serplay.R
import com.losingsanity.serplay.container
import com.losingsanity.serplay.domain.YearGrid
import com.losingsanity.serplay.reminder.goAsync
import com.losingsanity.serplay.ui.components.dayColors
import com.losingsanity.serplay.ui.components.monthLetter
import com.losingsanity.serplay.ui.theme.DarkColors
import com.losingsanity.serplay.ui.theme.LightColors
import com.losingsanity.serplay.ui.theme.visibleOn
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.combine

val TRACKER_KEY = longPreferencesKey("tracker")
private val TODAY_KEY = longPreferencesKey("today")

private data class WidgetData(val title: String, val days: Map<LocalDate, List<Color>>)

/** Five day rows ending today. [months] is 6 for the small and 12 for the wide widget. */
abstract class TrackerWidget(private val months: Int) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        val state = currentState<Preferences>()
        val trackerId = state[TRACKER_KEY] ?: 0L
        val today = state[TODAY_KEY]?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
        val repo = context.container.repository
        val data by remember(trackerId, today.year) {
            combine(repo.tracker(trackerId), repo.entries(trackerId, today.year)) { row, entries ->
                row?.let { WidgetData(it.tracker.name + it.tracker.emoji, dayColors(entries, it.categories)) }
            }
        }.collectAsState(null)

        val dark by context.container.settings.darkTheme.collectAsState()
        val scheme = if (dark) DarkColors else LightColors
        val shown = data
        val size = LocalSize.current
        Column(
            GlanceModifier.fillMaxSize()
                .background(scheme.surface)
                .cornerRadius(22.dp)
                .padding(12.dp)
                .clickable(actionStartActivity(MainActivity.open(context, if (shown == null) 0 else trackerId))),
        ) {
            val style = TextStyle(color = ColorProvider(scheme.onSurface), fontSize = 14.sp)
            if (shown == null) {
                Text(context.getString(R.string.widget_missing), style = style)
            } else {
                Text(shown.title, style = style, maxLines = 1)
                val scale = context.resources.displayMetrics.density
                val bitmap = drawGrid(
                    context, shown.days, today, scheme, dark,
                    width = ((size.width.value - 24) * scale).toInt().coerceAtLeast(1),
                    height = ((size.height.value - 24 - 22) * scale).toInt().coerceAtLeast(1),
                )
                val description = context.resources.getString(R.string.grid_description, today.year, shown.days.size)
                Image(ImageProvider(bitmap), description, GlanceModifier.fillMaxSize(), ContentScale.Fit)
            }
        }
    }

    /** Drawn as one image: RemoteViews has no split or outlined cells and limits children per row. */
    private fun drawGrid(context: Context, days: Map<LocalDate, List<Color>>, today: LocalDate, scheme: ColorScheme, dark: Boolean, width: Int, height: Int): Bitmap {
        val columns = YearGrid.widgetMonths(today, months)
        val rows = YearGrid.widgetDays(today)
        val locale = context.resources.configuration.locales[0]
        // One extra column and row for labels.
        val pitch = minOf(width / (columns.count() + 1f), height / (rows.count() + 1f))
        val cell = pitch * 0.84f
        val left = (width - pitch * (columns.count() + 1)) / 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = cell * 0.07f
            color = scheme.onSurface.toArgb()
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = scheme.onSurface.toArgb()
            textSize = pitch * 0.5f
            textAlign = Paint.Align.CENTER
        }
        val baseline = -(text.ascent() + text.descent()) / 2

        columns.forEachIndexed { c, month ->
            canvas.drawText(monthLetter(month, locale), left + pitch * (c + 1.5f), pitch / 2 + baseline, text)
        }
        rows.forEachIndexed { r, day ->
            canvas.drawText(day.toString(), left + pitch / 2, pitch * (r + 1.5f) + baseline, text)
            columns.forEachIndexed { c, month ->
                val date = YearGrid.dateAt(today.year, month, day) ?: return@forEachIndexed
                val x = left + pitch * (c + 1) + (pitch - cell) / 2
                val y = pitch * (r + 1) + (pitch - cell) / 2
                val box = RectF(x, y, x + cell, y + cell)
                val radius = cell * 0.25f
                val colors = days[date]?.map { it.visibleOn(dark) } ?: listOf(scheme.outlineVariant)
                canvas.save()
                canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
                val stripe = cell / colors.size
                colors.forEachIndexed { i, color ->
                    fill.color = color.toArgb()
                    canvas.drawRect(x + i * stripe, y, x + (i + 1) * stripe, y + cell, fill)
                }
                canvas.restore()
                if (date == today) canvas.drawRoundRect(box, radius, radius, outline)
            }
        }
        return bitmap
    }
}

class SmallTrackerWidget : TrackerWidget(6)
class WideTrackerWidget : TrackerWidget(12)

abstract class TrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleMidnightRefresh(context)
    }
}

class SmallTrackerWidgetReceiver : TrackerWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallTrackerWidget()
}

class WideTrackerWidgetReceiver : TrackerWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideTrackerWidget()
}

/** Moves the widgets on to the new day. */
class MidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = goAsync(context) { updateTrackerWidgets(context) }
}

/** Redraws every placed widget and, while there are any, plans the refresh for the next midnight. */
suspend fun updateTrackerWidgets(context: Context) {
    val manager = GlanceAppWidgetManager(context)
    var any = false
    for (widget in listOf(SmallTrackerWidget(), WideTrackerWidget())) {
        for (id in manager.getGlanceIds(widget.javaClass)) {
            any = true
            updateAppWidgetState(context, id) { it[TODAY_KEY] = LocalDate.now().toEpochDay() }
            widget.update(context, id)
        }
    }
    if (any) scheduleMidnightRefresh(context)
}

private fun scheduleMidnightRefresh(context: Context) {
    val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).plusSeconds(5)
    val intent = PendingIntent.getBroadcast(
        context, 0, Intent(context, MidnightReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    // Not a wake-up alarm: nobody sees the widget while the screen is off.
    context.getSystemService(AlarmManager::class.java)
        .setWindow(AlarmManager.RTC, midnight.toInstant().toEpochMilli(), 10 * 60 * 1000L, intent)
}
