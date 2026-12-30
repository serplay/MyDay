package com.losingsanity.serplay.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.losingsanity.serplay.data.ReminderSettings
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Next occurrence of [time] strictly after [now], in the same time zone. */
fun nextOccurrence(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

/** Daily alarm within ten minutes of the chosen time, which needs no exact-alarm permission. */
class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun apply(settings: ReminderSettings) {
        val intent = checkNotNull(alarmIntent(PendingIntent.FLAG_UPDATE_CURRENT))
        if (!settings.enabled) {
            alarms.cancel(intent)
            intent.cancel()
            return
        }
        val next = nextOccurrence(ZonedDateTime.now(ZoneId.systemDefault()), settings.time)
        alarms.setWindow(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), WINDOW_MILLIS, intent)
    }

    /** Force-stopping the app drops its alarms; this puts a missing one back without moving a pending one. */
    fun restoreIfMissing(settings: ReminderSettings) {
        if (settings.enabled && alarmIntent(PendingIntent.FLAG_NO_CREATE) == null) apply(settings)
    }

    private fun alarmIntent(flag: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java), flag or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        /** The shortest window Android honours. */
        const val WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
