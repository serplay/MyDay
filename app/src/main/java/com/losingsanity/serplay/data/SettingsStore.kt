package com.losingsanity.serplay.data

import android.content.Context
import androidx.core.content.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalTime

private val Context.dataStore by preferencesDataStore("settings")

data class ReminderSettings(val enabled: Boolean, val time: LocalTime)

class SettingsStore(private val context: Context) {
    val reminder: Flow<ReminderSettings> = context.dataStore.data.map {
        ReminderSettings(
            enabled = it[REMINDER_ON] ?: false,
            time = LocalTime.ofSecondOfDay((it[REMINDER_MINUTE] ?: DEFAULT_MINUTE) * 60L),
        )
    }

    suspend fun setReminder(settings: ReminderSettings) {
        context.dataStore.edit {
            it[REMINDER_ON] = settings.enabled
            it[REMINDER_MINUTE] = settings.time.toSecondOfDay() / 60
        }
    }

    // Needed before the first frame, so it lives where a plain synchronous read is safe.
    private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    private val dark = MutableStateFlow(prefs.getBoolean(DARK_THEME, false))
    val darkTheme: StateFlow<Boolean> = dark

    fun setDarkTheme(on: Boolean) {
        prefs.edit { putBoolean(DARK_THEME, on) }
        dark.value = on
    }

    private companion object {
        const val DARK_THEME = "dark_theme"
        val REMINDER_ON = booleanPreferencesKey("reminder_on")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        const val DEFAULT_MINUTE = 20 * 60
    }
}
