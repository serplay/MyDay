package com.losingsanity.serplay.ui.profile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.losingsanity.serplay.AppContainer
import com.losingsanity.serplay.R
import com.losingsanity.serplay.data.ReminderSettings
import com.losingsanity.serplay.data.StagedBackup
import com.losingsanity.serplay.ui.components.ConfirmDialog
import com.losingsanity.serplay.ui.components.ScreenBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class ProfileViewModel(private val container: AppContainer) : ViewModel() {
    val reminder = container.settings.reminder.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val darkTheme = container.settings.darkTheme
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<Int?>(null)
    val staged = MutableStateFlow<StagedBackup?>(null)

    fun setDarkTheme(on: Boolean) { container.scope.launch { container.setDarkTheme(on) } }

    fun setReminder(enabled: Boolean, time: LocalTime) {
        container.scope.launch {
            container.settings.setReminder(ReminderSettings(enabled, time))
            container.reminders.apply(ReminderSettings(enabled, time))
        }
    }

    fun export(resolver: ContentResolver, uri: Uri) = run(R.string.export_failed) {
        val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("Cannot write")
        output.use { container.backup.export(it) }
        message.value = R.string.export_done
    }

    fun openBackup(resolver: ContentResolver, uri: Uri) = run(R.string.import_failed) {
        val input = resolver.openInputStream(uri) ?: throw IOException("Cannot read")
        staged.value = input.use { container.backup.stage(it) }
    }

    fun restore() {
        val backup = staged.value ?: return
        staged.value = null
        run(R.string.import_failed) {
            container.backup.restore(backup)
            message.value = R.string.import_done
        }
    }

    fun cancelRestore() {
        staged.value?.discard()
        staged.value = null
    }

    override fun onCleared() = cancelRestore()

    private fun run(@StringRes failure: Int, block: suspend () -> Unit) {
        if (busy.value) return
        busy.value = true
        container.scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = failure
            } finally {
                busy.value = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(model: ProfileViewModel) {
    val context = LocalContext.current
    val reminder = model.reminder.collectAsStateWithLifecycle().value
    val busy by model.busy.collectAsStateWithLifecycle()
    val staged by model.staged.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pickTime by rememberSaveable { mutableStateOf(false) }

    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            model.message.value = null
        }
    }

    fun enableReminder() {
        val time = reminder?.time ?: return
        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) model.setReminder(true, time)
        else model.message.value = R.string.reminder_denied
    }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { enableReminder() }
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        if (uri != null) model.export(context.contentResolver, uri)
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) model.openBackup(context.contentResolver, uri)
    }

    Scaffold(
        topBar = { ScreenBar(stringResource(R.string.nav_profile), null) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(14.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Section {
                val dark by model.darkTheme.collectAsStateWithLifecycle()
                SettingRow(
                    Modifier.toggleable(dark, role = Role.Switch, onValueChange = model::setDarkTheme),
                    stringResource(R.string.dark_theme),
                ) { Switch(dark, null) }
            }
            Section {
                val on = reminder?.enabled == true
                SettingRow(
                    Modifier.toggleable(on, enabled = reminder != null, role = Role.Switch) { enable ->
                        when {
                            !enable -> model.setReminder(false, reminder!!.time)
                            Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else -> enableReminder()
                        }
                    },
                    stringResource(R.string.reminder),
                ) { Switch(on, null) }
                if (reminder != null) {
                    val locale = LocalConfiguration.current.locales[0]
                    val pattern = DateFormat.getBestDateTimePattern(locale, if (DateFormat.is24HourFormat(context)) "Hm" else "hma")
                    SettingRow(Modifier.clickable { pickTime = true }, stringResource(R.string.reminder_time)) {
                        Text(reminder.time.format(DateTimeFormatter.ofPattern(pattern, locale)), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                Section {
                    val locale = LocalConfiguration.current.locales[0]
                    SettingRow(
                        Modifier.clickable {
                            try {
                                context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, "package:${context.packageName}".toUri()))
                            } catch (_: ActivityNotFoundException) {
                                // Some vendor builds leave this settings page out; the system language still applies.
                            }
                        },
                        stringResource(R.string.language),
                    ) {
                        Text(
                            locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) },
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Section {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.backup), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.backup_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton({ exporter.launch("myday-${LocalDate.now()}.zip") }, Modifier.fillMaxWidth(), enabled = !busy) {
                        Text(stringResource(R.string.export_data))
                    }
                    OutlinedButton({ importer.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth(), enabled = !busy) {
                        Text(stringResource(R.string.import_data))
                    }
                }
            }
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
            Text(
                stringResource(R.string.version, version),
                Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (pickTime && reminder != null) {
        val picker = rememberTimePickerState(reminder.time.hour, reminder.time.minute, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(stringResource(R.string.reminder_time)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(picker) } },
            confirmButton = {
                TextButton({
                    model.setReminder(reminder.enabled, LocalTime.of(picker.hour, picker.minute))
                    pickTime = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    staged?.let {
        ConfirmDialog(
            stringResource(R.string.import_title),
            pluralStringResource(R.plurals.import_text, it.trackerCount, it.trackerCount),
            stringResource(R.string.import_replace),
            model::cancelRestore,
            model::restore,
        )
    }
}

@Composable
private fun Section(content: @Composable ColumnScope.() -> Unit) =
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), content = content)

@Composable
private fun SettingRow(modifier: Modifier, label: String, value: @Composable () -> Unit) =
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        value()
    }
