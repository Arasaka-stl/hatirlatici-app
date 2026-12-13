package org.hatirlatici.alarm

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.Manifest
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.data.db.AppDatabase
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.testing.MutableClock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class AlarmFlowTest {
    @get:Rule val tmp = TemporaryFolder()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 8)
    private val clock = MutableClock(today.atTime(8, 0))
    private lateinit var db: AppDatabase
    private lateinit var repo: ReminderRepository
    private lateinit var scheduler: AlarmScheduler
    private lateinit var notifier: Notifier
    private val am get() = app.getSystemService(AlarmManager::class.java)
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        db = AppDatabase.build(app, inMemory = true)
        repo = ReminderRepository(db, clock)
        scheduler = AlarmScheduler(app, clock)
        notifier = Notifier(app).also { it.createChannels() }
    }

    @After fun tearDown() = db.close()

    private suspend fun TestScope.engine(configure: suspend SettingsStore.() -> Unit = {}): DoseEngine {
        val settings = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { java.io.File(tmp.root, "s${counter++}.preferences_pb") })
        settings.configure()
        return DoseEngine(repo, settings, scheduler, notifier, clock)
    }
    private var counter = 0

    private fun reminder(vararg times: LocalTime, alarm: Boolean = false) = Reminder(
        title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Daily, times = times.toList(),
        startDate = today.minusDays(30), endDate = null, pausedUntil = null, persistentAlarm = alarm,
        dose = "1 tablet", note = "tok karnına", stockCount = null,
    )

    private val nine = LocalTime.of(9, 0)
    private fun min(t: LocalTime) = t.hour * 60 + t.minute
    private fun millis(at: LocalDateTime) = at.atZone(clock.zone).toInstant().toEpochMilli()

    /** (action, triggerMillis) of every scheduled alarm. */
    private fun alarms(): List<Pair<String?, Long>> = shadowOf(am).scheduledAlarms.map {
        shadowOf(it.operation).savedIntent.action to it.triggerAtMs
    }
    private fun alarmsOf(action: String) = alarms().filter { it.first == action }.map { it.second }.sorted()

    private suspend fun add(r: Reminder): Reminder = r.copy(id = repo.upsert(r)).also { scheduler.scheduleReminder(it) }

    @Test fun scheduleReminder_setsOneAlarmClockPerSlot() = runTest {
        add(reminder(nine, LocalTime.of(21, 0)))
        assertEquals(
            listOf(millis(today.atTime(9, 0)), millis(today.atTime(21, 0))),
            alarmsOf(DoseActions.ACTION_FIRE),
        )
    }

    @Test fun fire_postsNotification_schedulesFollowUpAndNextFire() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        val n = shadowOf(nm).allNotifications.single()
        assertEquals(2, n.actions.size)
        assertEquals(Notifier.CH_REMINDERS, n.channelId)
        assertEquals(listOf(millis(today.atTime(9, 15))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
        assertEquals(listOf(millis(today.plusDays(1).atTime(9, 0))), alarmsOf(DoseActions.ACTION_FIRE))
        assertEquals(DoseStatus.PENDING, repo.log(r.id, today, nine)!!.status)
    }

    @Test fun done_cancelsFollowUp_andNotification() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        e.done(r.id, min(nine), today.toEpochDay())
        assertEquals(DoseStatus.DONE, repo.log(r.id, today, nine)!!.status)
        assertTrue(alarmsOf(DoseActions.ACTION_FOLLOW_UP).isEmpty())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun snooze_reschedulesIn10Minutes() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        clock.now = today.atTime(9, 2)
        e.snooze(r.id, min(nine), today.toEpochDay())
        assertEquals(listOf(millis(today.atTime(9, 12))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
        assertEquals(DoseStatus.SNOOZED, repo.log(r.id, today, nine)!!.status)
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun followUp_afterThreeReminds_marksMissed_noMoreAlarms() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        repeat(4) {
            clock.now = clock.now.plusMinutes(15)
            e.followUpDue(r.id, min(nine), today.toEpochDay())
        }
        assertEquals(DoseStatus.MISSED, repo.log(r.id, today, nine)!!.status)
        assertTrue(alarmsOf(DoseActions.ACTION_FOLLOW_UP).isEmpty())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun fire_inQuietHours_postsSilentNotification() = runTest {
        val e = engine { update { it.copy(quietStart = LocalTime.of(23, 0), quietEnd = LocalTime.of(7, 0)) } }
        val early = LocalTime.of(6, 45)
        val r = add(reminder(early, alarm = true))
        clock.now = today.plusDays(1).atTime(6, 45)
        e.fire(r.id, min(early), today.plusDays(1).toEpochDay())
        val n = shadowOf(nm).allNotifications.single()
        assertEquals(Notifier.CH_SILENT, n.channelId)
        assertNull(n.fullScreenIntent)
    }

    @Test fun fire_persistentAlarm_usesFullScreenIntent() = runTest {
        val e = engine()
        val r = add(reminder(nine, alarm = true))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        val n = shadowOf(nm).allNotifications.single()
        assertEquals(Notifier.CH_ALARM, n.channelId)
        assertNotNull(n.fullScreenIntent)
        assertEquals(listOf(millis(today.atTime(9, 5))), alarmsOf(DoseActions.ACTION_DOWNGRADE))
        clock.now = today.atTime(9, 5)
        e.downgrade(r.id, min(nine), today.toEpochDay())
        val after = shadowOf(nm).allNotifications.single()
        assertEquals(Notifier.CH_REMINDERS, after.channelId)
    }

    @Test fun followUps_forTwoSlots_doNotCollide() = runTest {
        val e = engine()
        val t2 = LocalTime.of(9, 20)
        val r = add(reminder(nine, t2))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        clock.now = today.atTime(9, 20)
        e.fire(r.id, min(t2), today.toEpochDay())
        e.done(r.id, min(t2), today.toEpochDay())
        assertEquals(listOf(millis(today.atTime(9, 15))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
        assertEquals(DoseStatus.PENDING, repo.log(r.id, today, nine)!!.status)
        assertEquals(1, shadowOf(nm).allNotifications.size)
    }

    @Test fun dismissNotification_keepsDoseOpen() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        nm.cancelAll()
        assertEquals(DoseStatus.PENDING, repo.log(r.id, today, nine)!!.status)
        assertEquals(1, alarmsOf(DoseActions.ACTION_FOLLOW_UP).size)
    }

    @Test fun rescheduleAll_restoresEveryActiveSlot() = runTest {
        val e = engine()
        val a = add(reminder(nine, LocalTime.of(21, 0)))
        add(reminder(LocalTime.of(18, 0)))
        add(reminder(LocalTime.of(10, 0)).copy(endDate = today.minusDays(1)))
        clock.now = today.atTime(9, 0)
        e.fire(a.id, min(nine), today.toEpochDay())
        shadowOf(am).scheduledAlarms.toList().forEach { a -> a.operation?.let { am.cancel(it) } }
        assertTrue(alarms().isEmpty())
        e.rescheduleAll()
        assertEquals(3, alarmsOf(DoseActions.ACTION_FIRE).size)
        assertEquals(listOf(millis(today.atTime(9, 15))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
        assertEquals(1, alarmsOf(DoseActions.ACTION_DAY_ROLLOVER).size)
    }

    @Test fun pausedReminder_nextFireAfterPause() = runTest {
        add(reminder(nine).copy(pausedFrom = today, pausedUntil = today.plusDays(2)))
        assertEquals(listOf(millis(today.plusDays(3).atTime(9, 0))), alarmsOf(DoseActions.ACTION_FIRE))
    }

    @Test fun fire_whenAlreadyDoneEarly_postsNothing_schedulesNext() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        e.done(r.id, min(nine), today.toEpochDay())
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
        assertTrue(alarmsOf(DoseActions.ACTION_FOLLOW_UP).isEmpty())
        assertEquals(listOf(millis(today.plusDays(1).atTime(9, 0))), alarmsOf(DoseActions.ACTION_FIRE))
        assertEquals(DoseStatus.DONE, repo.log(r.id, today, nine)!!.status)
    }

    @Test fun done_lowStock_warnsOncePerDay() = runTest {
        val e = engine()
        val r = add(reminder(nine).copy(stockCount = 6))
        clock.now = today.atTime(9, 0)
        e.done(r.id, min(nine), today.toEpochDay())
        assertEquals(1, shadowOf(nm).allNotifications.count { it.channelId == Notifier.CH_STOCK })
        assertEquals(5, repo.get(r.id)!!.stockCount)
    }

    @Test fun lateDoneForAnEarlierDay_keepsTodaysOpenDose() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        for (back in listOf(2L, 1L)) {
            val d = today.minusDays(back)
            clock.now = d.atTime(9, 0)
            e.fire(r.id, min(nine), d.toEpochDay())
            repeat(4) { clock.now = clock.now.plusMinutes(15); e.followUpDue(r.id, min(nine), d.toEpochDay()) }
        }
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        e.done(r.id, min(nine), today.minusDays(2).toEpochDay())
        e.done(r.id, min(nine), today.minusDays(1).toEpochDay())
        assertEquals(listOf(millis(today.atTime(9, 15))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
        assertEquals(1, shadowOf(nm).allNotifications.size)
        assertEquals(DoseStatus.PENDING, repo.log(r.id, today, nine)!!.status)
    }

    @Test fun rescheduleAll_catchUp_firesASlotMissedWhilePhoneWasOff() = runTest {
        val e = engine()
        val r = add(reminder(nine, LocalTime.of(6, 0), LocalTime.of(21, 0)))
        clock.now = today.atTime(9, 20)
        e.rescheduleAll(catchUp = true)
        assertEquals(DoseStatus.PENDING, repo.log(r.id, today, nine)!!.status)
        assertNull(repo.log(r.id, today, LocalTime.of(6, 0)))
        assertNull(repo.log(r.id, today, LocalTime.of(21, 0)))
        assertEquals(1, shadowOf(nm).allNotifications.size)
        assertEquals(listOf(millis(today.atTime(9, 35))), alarmsOf(DoseActions.ACTION_FOLLOW_UP))
    }

    @Test fun rescheduleAll_withoutCatchUp_firesNothing() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 20)
        e.rescheduleAll()
        assertNull(repo.log(r.id, today, nine))
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun fire_persistentAlarm_startsTheRingingService() = runTest {
        val e = engine()
        val r = add(reminder(nine, alarm = true))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        val started = shadowOf(app).nextStartedService
        assertEquals(AlarmService::class.java.name, started.component!!.className)
        assertEquals(AlarmService.ACTION_START, started.action)
        assertEquals(RequestCodes.notificationId(r.id, min(nine), today), started.getIntExtra(AlarmService.EXTRA_NOTIFICATION_ID, 0))
        assertEquals(5, started.getIntExtra(AlarmService.EXTRA_MAX_MINUTES, 0))
    }

    @Test fun alarmNotification_tapOpensAlarmScreen_swipeSilences() = runTest {
        val e = engine()
        val r = add(reminder(nine, alarm = true))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        val n = shadowOf(nm).allNotifications.single()
        assertEquals(org.hatirlatici.ui.alarm.AlarmActivity::class.java.name, shadowOf(n.contentIntent).savedIntent.component!!.className)
        assertEquals(DoseActions.ACTION_SILENCE, shadowOf(n.deleteIntent).savedIntent.action)
    }

    @Test fun fire_normalReminder_doesNotStartTheRingingService() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test fun channels_v2_haveSoundAndVibration_oldOnesDeleted() {
        nm.createNotificationChannel(android.app.NotificationChannel("reminders", "old", NotificationManager.IMPORTANCE_HIGH))
        notifier.createChannels()
        val ch = nm.getNotificationChannel(Notifier.CH_REMINDERS)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, ch.importance)
        assertNotNull(ch.sound)
        assertTrue(ch.shouldVibrate())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, nm.getNotificationChannel(Notifier.CH_ALARM).importance)
        assertNull(nm.getNotificationChannel("reminders"))
    }

    @Test fun testNotification_doneClearsIt() = runTest {
        val e = engine()
        clock.now = today.atTime(9, 0)
        e.test(alarm = false)
        val n = shadowOf(nm).allNotifications.single()
        assertEquals(Notifier.CH_REMINDERS, n.channelId)
        e.done(0, min(nine), today.toEpochDay())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun doneOnADeletedReminder_clearsItsNotification() = runTest {
        val e = engine()
        val r = add(reminder(nine))
        clock.now = today.atTime(9, 0)
        e.fire(r.id, min(nine), today.toEpochDay())
        repo.delete(r.id)
        e.snooze(r.id, min(nine), today.toEpochDay())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test fun scheduleTest_setsAnAlarmClockIn10Seconds() {
        scheduler.scheduleTest(alarm = true)
        assertEquals(listOf(clock.millis() + 10_000), alarmsOf(DoseActions.ACTION_TEST))
    }

    @Test fun undoDone_afterItsTime_reopens_givesStockBack_andRemindsAgain() = runTest {
        val e = engine()
        val id = repo.upsert(reminder(nine).copy(stockCount = 10))
        clock.now = today.atTime(9, 0)
        e.fire(id, min(nine), today.toEpochDay())
        clock.now = today.atTime(9, 5)
        e.done(id, min(nine), today.toEpochDay())
        assertEquals(9, repo.get(id)!!.stockCount)
        clock.now = today.atTime(9, 6)
        e.undoDone(id, min(nine), today.toEpochDay())
        assertEquals(DoseStatus.PENDING, repo.log(id, today, nine)!!.status)
        assertEquals(10, repo.get(id)!!.stockCount)
        assertTrue(alarmsOf(DoseActions.ACTION_FOLLOW_UP).contains(millis(today.atTime(9, 21))))
        // A second undo changes nothing.
        e.undoDone(id, min(nine), today.toEpochDay())
        assertEquals(10, repo.get(id)!!.stockCount)
    }

    @Test fun undoDone_beforeItsTime_clearsIt_soItStillRings() = runTest {
        val e = engine()
        val id = repo.upsert(reminder(nine).copy(stockCount = 10))
        clock.now = today.atTime(8, 0)
        e.done(id, min(nine), today.toEpochDay())
        e.undoDone(id, min(nine), today.toEpochDay())
        assertNull(repo.log(id, today, nine))
        assertEquals(10, repo.get(id)!!.stockCount)
        clock.now = today.atTime(9, 0)
        e.fire(id, min(nine), today.toEpochDay())
        assertEquals(DoseStatus.PENDING, repo.log(id, today, nine)!!.status)
    }

    @Test fun reschedule_closesDosesLongPastTheirWindow_withoutReminding() = runTest {
        val e = engine()
        val id = repo.upsert(reminder(nine))
        clock.now = today.minusDays(3).atTime(9, 0)
        e.fire(id, min(nine), today.minusDays(3).toEpochDay())
        assertEquals(DoseStatus.PENDING, repo.log(id, today.minusDays(3), nine)!!.status)
        // Phone was off / app stopped for days; now the app comes back.
        clock.now = today.atTime(8, 0)
        e.rescheduleAll()
        assertEquals(DoseStatus.MISSED, repo.log(id, today.minusDays(3), nine)!!.status)
        assertTrue(alarmsOf(DoseActions.ACTION_FOLLOW_UP).none { it > millis(today.atTime(7, 0)) })
    }

    @Test fun dayRollover_doesNotWakeThePhone() = runTest {
        val e = engine()
        e.dayRollover()
        val rollover = shadowOf(am).scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == DoseActions.ACTION_DAY_ROLLOVER }
        assertEquals(AlarmManager.RTC, rollover.type)
    }
}
