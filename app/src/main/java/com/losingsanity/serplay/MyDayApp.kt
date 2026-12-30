package com.losingsanity.serplay

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.losingsanity.serplay.data.BackupManager
import com.losingsanity.serplay.data.MyDayDatabase
import com.losingsanity.serplay.data.PhotoStore
import com.losingsanity.serplay.data.SettingsStore
import com.losingsanity.serplay.data.TrackerRepository
import com.losingsanity.serplay.reminder.ReminderScheduler
import com.losingsanity.serplay.widget.updateTrackerWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MyDayApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.scope.launch {
            container.reminders.restoreIfMissing(container.settings.reminder.first())
            container.repository.cleanUpPhotos()
        }
    }
}

/** Hand-written dependency graph, shared by screens, widgets and broadcast receivers. */
class AppContainer(context: Context) {
    /** Outlives screens, so a save is never cancelled by navigating away. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val db = Room.databaseBuilder(context, MyDayDatabase::class.java, "myday.db").build()
    private val refreshWidgets: suspend () -> Unit = { updateTrackerWidgets(context) }

    val photos = PhotoStore(context)
    val settings = SettingsStore(context)

    suspend fun setDarkTheme(on: Boolean) {
        settings.setDarkTheme(on)
        refreshWidgets()
    }

    val repository = TrackerRepository(db, photos, refreshWidgets)
    val backup = BackupManager(context, db, photos, refreshWidgets)
    val reminders = ReminderScheduler(context)
}

val Context.container: AppContainer get() = (applicationContext as MyDayApp).container

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: (AppContainer) -> VM,
): VM = viewModel(
    key = key,
    factory = viewModelFactory { initializer { create((this[APPLICATION_KEY] as MyDayApp).container) } },
)
