package org.hatirlatici.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.hatirlatici.alarm.AlarmScheduler
import org.hatirlatici.alarm.DoseEngine
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.data.backup.BackupCodec
import org.hatirlatici.domain.model.Settings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val store: SettingsStore,
    private val repo: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val engine: DoseEngine,
) : ViewModel() {
    val settings: StateFlow<Settings> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    fun update(transform: (Settings) -> Settings) = viewModelScope.launch { store.update(transform) }

    /** Test notification (or alarm) in 10 seconds, so the phone's settings can be checked with the screen off. */
    fun scheduleTest(alarm: Boolean) = scheduler.scheduleTest(alarm)

    suspend fun exportJson(): String = BackupCodec.encode(repo.exportAll())

    /** Replaces all data with the backup and re-creates every alarm. */
    suspend fun restore(json: String): Result<Unit> = BackupCodec.decode(json).mapCatching { data ->
        repo.allReminders().forEach { scheduler.cancelReminder(it) }
        repo.replaceAll(data)
        engine.rescheduleAll()
    }
}
