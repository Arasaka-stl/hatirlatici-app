package org.hatirlatici.alarm

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class AlarmServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun startIntent(id: Int, maxMinutes: Int = 5): Intent {
        Notifier(app).createChannels()
        val n = NotificationCompat.Builder(app, Notifier.CH_ALARM).setSmallIcon(R.drawable.ic_stat_reminder).setContentTitle("Kalsiyum").build()
        return Intent(app, AlarmService::class.java).setAction(AlarmService.ACTION_START)
            .putExtra(AlarmService.EXTRA_NOTIFICATION_ID, id)
            .putExtra(AlarmService.EXTRA_NOTIFICATION, n)
            .putExtra(AlarmService.EXTRA_MAX_MINUTES, maxMinutes)
    }

    @Test fun start_goesForeground_andStopsOnlyForItsOwnDose() {
        val service = Robolectric.buildService(AlarmService::class.java, startIntent(42)).create().startCommand(0, 1).get()
        val s = shadowOf(service)
        assertEquals(42, s.lastForegroundNotificationId)
        AlarmService.stop(41)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(s.isStoppedBySelf)
        AlarmService.stop(42)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(s.isStoppedBySelf)
    }

    @Test fun stopsItselfAfterMaxMinutes() {
        val service = Robolectric.buildService(AlarmService::class.java, startIntent(7, maxMinutes = 1)).create().startCommand(0, 1).get()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(59))
        assertFalse(shadowOf(service).isStoppedBySelf)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test fun withOverlayPermission_opensTheAlarmScreen() {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        val screen = Notifier(app).alarmScreen(
            org.hatirlatici.domain.model.Reminder(
                id = 3, title = "Kalsiyum", categoryId = 1, recurrence = org.hatirlatici.domain.model.Recurrence.Daily,
                times = listOf(java.time.LocalTime.of(9, 0)), startDate = java.time.LocalDate.of(2026, 12, 1), endDate = null,
                pausedUntil = null, persistentAlarm = true, dose = null, note = null, stockCount = null,
            ),
            540, java.time.LocalDate.of(2026, 12, 8),
        )
        Robolectric.buildService(AlarmService::class.java, startIntent(9).putExtra(AlarmService.EXTRA_ACTIVITY, screen)).create().startCommand(0, 1)
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(org.hatirlatici.ui.alarm.AlarmActivity::class.java.name, opened.component!!.className)
        assertEquals(screen.component, AlarmService.ringingScreen()!!.component)
        AlarmService.stopAll()
        org.junit.Assert.assertNull(AlarmService.ringingScreen())
    }

    @Test fun silenceBroadcast_stopsRinging() {
        val service = Robolectric.buildService(AlarmService::class.java, startIntent(RequestCodes.notificationId(5, 540, java.time.LocalDate.of(2026, 12, 8)))).create().startCommand(0, 1).get()
        ReminderReceiver().onReceive(
            app,
            Intent(app, ReminderReceiver::class.java).setAction(DoseActions.ACTION_SILENCE)
                .putExtra(DoseActions.EXTRA_REMINDER_ID, 5L).putExtra(DoseActions.EXTRA_MINUTE, 540)
                .putExtra(DoseActions.EXTRA_EPOCH_DAY, java.time.LocalDate.of(2026, 12, 8).toEpochDay()),
        )
        assertTrue(shadowOf(service).isStoppedBySelf)
    }
}
