package com.myday.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.myday.app.data.ReminderSettings
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Next occurrence of [time] strictly after [now], in the same time zone. */
fun nextOccurrence(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

/** Inexact daily alarm: no special permission, the system may shift it by a few minutes. */
class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun apply(settings: ReminderSettings) {
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!settings.enabled) {
            alarms.cancel(intent)
            return
        }
        val next = nextOccurrence(ZonedDateTime.now(ZoneId.systemDefault()), settings.time)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), intent)
    }
}
