package org.hatirlatici.testing

import android.app.AlarmManager
import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import org.hatirlatici.alarm.AlarmScheduler
import org.hatirlatici.alarm.DoseEngine
import org.hatirlatici.alarm.Notifier
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.data.db.AppDatabase
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import kotlinx.coroutines.CoroutineScope
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Real components wired together with an in-memory DB and a controllable clock. */
class TestDeps(scope: CoroutineScope, dir: File, val today: LocalDate = LocalDate.of(2026, 12, 8)) {
    val app: Application = ApplicationProvider.getApplicationContext()
    val clock = MutableClock(today.atTime(8, 0))
    val db = AppDatabase.build(app, inMemory = true)
    val repo = ReminderRepository(db, clock)
    val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") })
    val scheduler = AlarmScheduler(app, clock)
    val notifier = Notifier(app).also { it.createChannels() }
    val engine = DoseEngine(repo, settings, scheduler, notifier, clock)

    fun reminder(vararg times: LocalTime = arrayOf(LocalTime.of(9, 0))) = Reminder(
        title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Daily, times = times.toList(),
        startDate = today.minusDays(30), endDate = null, pausedUntil = null, persistentAlarm = false,
        dose = "1 tablet", note = null, stockCount = null,
    )

    fun fireAlarmCount(): Int = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .count { shadowOf(it.operation).savedIntent.action == org.hatirlatici.alarm.DoseActions.ACTION_FIRE }

    fun close() = db.close()
}
