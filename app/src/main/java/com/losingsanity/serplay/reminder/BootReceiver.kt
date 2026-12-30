package com.losingsanity.serplay.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.losingsanity.serplay.container
import com.losingsanity.serplay.widget.updateTrackerWidgets
import kotlinx.coroutines.flow.first

/** Alarms are lost on reboot and wrong after a clock or time zone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        goAsync(context) {
            context.container.reminders.apply(context.container.settings.reminder.first())
            updateTrackerWidgets(context)
        }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}
