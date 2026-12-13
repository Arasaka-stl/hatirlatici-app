package org.hatirlatici.compat

import android.app.Application
import android.content.Intent
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.alarm.AlarmService
import org.hatirlatici.alarm.DoseActions
import org.hatirlatici.alarm.Notifier
import org.hatirlatici.alarm.NotifyMode
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.ui.MainActivity
import org.hatirlatici.ui.alarm.AlarmActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

/** The app starts and rings on old and new Android versions alike (8.0 → 15). */
@RunWith(AndroidJUnit4::class)
class CompatibilityTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private fun reminder(alarm: Boolean) = Reminder(
        id = 7, title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(LocalTime.of(9, 0)),
        startDate = LocalDate.of(2026, 12, 1), endDate = null, pausedUntil = null, persistentAlarm = alarm,
        dose = null, note = null, stockCount = null,
    )

    @Config(sdk = [26, 29, 31, 33, 35])
    @Test fun mainScreen_opens_onEveryAndroidVersion() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            s.onActivity { assertTrue(!it.isFinishing) }
        }
    }

    @Config(sdk = [26, 29, 31, 33, 35])
    @Test fun persistentAlarm_startsItsRingingService_onEveryAndroidVersion() {
        Notifier(app).apply { createChannels() }.showDose(reminder(true), LocalDate.of(2026, 12, 13), LocalTime.of(9, 0), NotifyMode.ALARM, 1)
        val started = shadowOf(app).nextStartedService
        assertNotNull(started)
        assertEquals(AlarmService.ACTION_START, started.action)
    }

    @Config(sdk = [26, 31, 35])
    @Test fun alarmScreen_showsOverTheLockScreen_onEveryAndroidVersion() {
        val intent = Intent(app, AlarmActivity::class.java)
            .putExtra(DoseActions.EXTRA_REMINDER_ID, 7L)
            .putExtra(DoseActions.EXTRA_MINUTE, 540)
            .putExtra(DoseActions.EXTRA_EPOCH_DAY, 20435L)
        ActivityScenario.launch<AlarmActivity>(intent).use { s ->
            s.onActivity { a ->
                val flags = a.window.attributes.flags
                assertTrue(flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0)
                if (android.os.Build.VERSION.SDK_INT < 27) {
                    assertTrue(flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED != 0)
                    assertTrue(flags and WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON != 0)
                }
            }
        }
    }

    @Test fun persistentAlarm_stillRings_whenNotificationsAreOff() {
        shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).setNotificationsEnabled(false)
        Notifier(app).showDose(reminder(true), LocalDate.of(2026, 12, 13), LocalTime.of(9, 0), NotifyMode.ALARM, 1)
        assertEquals(AlarmService.ACTION_START, shadowOf(app).nextStartedService?.action)
    }
}
