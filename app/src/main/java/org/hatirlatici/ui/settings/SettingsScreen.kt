package org.hatirlatici.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.hatirlatici.R
import org.hatirlatici.locale.AppLanguage
import androidx.compose.ui.platform.testTag
import org.hatirlatici.data.backup.BackupFormatException
import org.hatirlatici.ui.onboarding.PermissionCards
import org.hatirlatici.ui.onboarding.PermissionState
import org.hatirlatici.ui.reminders.RecurrenceText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, permissions: PermissionState, onPermissionsChanged: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsState()
    var pickQuiet by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    var pendingRestore by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = vm.exportJson()
            withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
            Toast.makeText(ctx, R.string.backup_ok, Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            pendingRestore = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.settings)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LanguageChoice()
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_quiet), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.settings_quiet_desc), style = MaterialTheme.typography.bodySmall)
                }
                Switch(s.quietStart != null, { on ->
                    vm.update { if (on) it.copy(quietStart = LocalTime.of(23, 0), quietEnd = LocalTime.of(7, 0)) else it.copy(quietStart = null, quietEnd = null) }
                })
            }
            if (s.quietStart != null && s.quietEnd != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickQuiet = true }) { Text(RecurrenceText.time(s.quietStart!!)) }
                    Text("–", Modifier.align(Alignment.CenterVertically))
                    OutlinedButton(onClick = { pickQuiet = false }) { Text(RecurrenceText.time(s.quietEnd!!)) }
                }
            }
            HorizontalDivider()
            Choice(R.string.settings_snooze, listOf(5, 10, 30), s.snoozeMinutes) { v -> vm.update { it.copy(snoozeMinutes = v) } }
            Choice(R.string.settings_remind_every, listOf(5, 10, 15, 30), s.remindEveryMinutes) { v -> vm.update { it.copy(remindEveryMinutes = v) } }
            Choice(R.string.settings_max_reminds, listOf(0, 1, 2, 3, 5), s.maxReminds) { v -> vm.update { it.copy(maxReminds = v) } }
            Choice(R.string.settings_alarm_max, listOf(1, 3, 5, 10), s.alarmMaxMinutes) { v -> vm.update { it.copy(alarmMaxMinutes = v) } }
            Choice(R.string.settings_stock_days, listOf(3, 5, 7, 14), s.stockWarnDays) { v -> vm.update { it.copy(stockWarnDays = v) } }
            HorizontalDivider()
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exportLauncher.launch(ctx.getString(R.string.backup_file_name, LocalDate.now().toString())) }) { Text(stringResource(R.string.settings_backup)) }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(stringResource(R.string.settings_restore)) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.settings_test), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_test_desc), style = MaterialTheme.typography.bodySmall)
            // Wraps on narrow screens or with big text instead of breaking the words.
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    vm.scheduleTest(alarm = false)
                    Toast.makeText(ctx, R.string.settings_test_scheduled, Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.settings_test_notification)) }
                OutlinedButton(onClick = {
                    vm.scheduleTest(alarm = true)
                    Toast.makeText(ctx, R.string.settings_test_scheduled, Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.settings_test_alarm)) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.settings_permissions), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_battery_guide), style = MaterialTheme.typography.bodySmall)
            PermissionCards(permissions, oem = org.hatirlatici.ui.onboarding.Oem.of(), onChanged = onPermissionsChanged)
        }
    }

    pickQuiet?.let { start ->
        val initial = (if (start) s.quietStart else s.quietEnd) ?: LocalTime.of(if (start) 23 else 7, 0)
        val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickQuiet = null },
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(state.hour, state.minute)
                    vm.update { if (start) it.copy(quietStart = t) else it.copy(quietEnd = t) }
                    pickQuiet = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { pickQuiet = null }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
    pendingRestore?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            text = { Text(stringResource(R.string.settings_restore_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        vm.restore(json).onSuccess { Toast.makeText(ctx, R.string.restore_ok, Toast.LENGTH_SHORT).show() }
                            .onFailure { e ->
                                val msg = if ((e as? BackupFormatException)?.newerVersion == true) R.string.backup_newer_version else R.string.backup_bad_file
                                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                            }
                    }
                }) { Text(stringResource(R.string.settings_restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** App language: the phone's, Türkçe or English. Each name is written in its own language. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LanguageChoice() {
    val ctx = LocalContext.current
    var current by remember { mutableStateOf(AppLanguage.current(ctx)) }
    Column {
        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.supported.forEach { tag ->
                val label = when (tag) {
                    "tr" -> "Türkçe"
                    "en" -> "English"
                    else -> stringResource(R.string.settings_language_system)
                }
                FilterChip(
                    selected = tag == current,
                    onClick = {
                        if (tag == current) return@FilterChip
                        current = tag
                        AppLanguage.set(ctx, tag)
                        if (android.os.Build.VERSION.SDK_INT < 33) {
                            // Older Android: nothing reloads by itself, so redraw notifications' names, widgets and this screen.
                            (ctx.applicationContext as? org.hatirlatici.HatirlaticiApp)?.onLanguageMaybeChanged()
                            ctx.findActivity()?.recreate()
                        }
                    },
                    label = { Text(label) },
                    modifier = Modifier.testTag("lang_${tag.ifEmpty { "system" }}"),
                )
            }
        }
    }
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Choice(label: Int, options: List<Int>, value: Int, onPick: (Int) -> Unit) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        // Wraps to a second line on narrow phones or with big text instead of running off the screen.
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> FilterChip(selected = o == value, onClick = { onPick(o) }, label = { Text(o.toString()) }) }
        }
    }
}
