package org.hatirlatici

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import org.hatirlatici.alarm.AlarmScheduler
import org.hatirlatici.alarm.DoseEngine
import org.hatirlatici.alarm.Notifier
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.data.db.AppDatabase
import org.hatirlatici.domain.time.LiveZoneClock
import java.time.Clock

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class AppContainer(
    context: Context,
    val clock: Clock = LiveZoneClock(),
    inMemoryDb: Boolean = false,
    dataStore: DataStore<Preferences>? = null,
) {
    private val appContext = context.applicationContext
    val db: AppDatabase by lazy { AppDatabase.build(appContext, inMemoryDb) }
    val repository: ReminderRepository by lazy { ReminderRepository(db, clock) }
    val settings: SettingsStore by lazy { SettingsStore(dataStore ?: appContext.settingsDataStore) }
    val scheduler: AlarmScheduler by lazy { AlarmScheduler(appContext, clock) }
    val notifier: Notifier by lazy { Notifier(appContext) }
    val engine: DoseEngine by lazy { DoseEngine(repository, settings, scheduler, notifier, clock) }

    /** Set once the app has re-armed every alarm in this process (the screen opening needn't do it again). */
    @Volatile var alarmsHealed: Boolean = false
}
