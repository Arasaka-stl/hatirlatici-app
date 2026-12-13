package org.hatirlatici.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import org.hatirlatici.ui.MainActivity
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Owns every AlarmManager alarm: one fire per reminder slot, one follow-up / downgrade per open dose. */
class AlarmScheduler(private val context: Context, private val clock: Clock) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun minuteOf(t: LocalTime) = t.hour * 60 + t.minute

    private fun pending(action: String, requestCode: Int, reminderId: Long, minute: Int, day: Long?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(action)
            .putExtra(DoseActions.EXTRA_REMINDER_ID, reminderId)
            .putExtra(DoseActions.EXTRA_MINUTE, minute)
        if (day != null) intent.putExtra(DoseActions.EXTRA_EPOCH_DAY, day)
        return PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun millis(at: LocalDateTime) = at.atZone(clock.zone).toInstant().toEpochMilli()

    private fun setExact(atMillis: Long, operation: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            val show = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    /** Schedules the next fire of every slot of [r]; cancels slots of [previous] that no longer exist. */
    fun scheduleReminder(r: Reminder, previous: Reminder? = null) {
        previous?.times?.filter { it !in r.times }?.forEach { cancelSlot(previous.id, minuteOf(it)) }
        val now = LocalDateTime.now(clock)
        for (slot in r.times) scheduleNextFire(r, slot, now)
    }

    fun scheduleNextFire(r: Reminder, slot: LocalTime, after: LocalDateTime) {
        val m = minuteOf(slot)
        val next = RecurrenceRules.nextFire(r, slot, after)
        val op = pending(DoseActions.ACTION_FIRE, RequestCodes.fire(r.id, m), r.id, m, next?.toLocalDate()?.toEpochDay())
        if (next == null) alarmManager.cancel(op) else setExact(millis(next), op)
    }

    fun cancelReminder(r: Reminder) = r.times.forEach { cancelSlot(r.id, minuteOf(it)) }

    private fun cancelSlot(reminderId: Long, minute: Int) {
        alarmManager.cancel(pending(DoseActions.ACTION_FIRE, RequestCodes.fire(reminderId, minute), reminderId, minute, null))
        val today = LocalDate.now(clock)
        for (d in listOf(today, today.minusDays(1), today.minusDays(2))) {
            cancelFollowUp(reminderId, minute, d)
            cancelDowngrade(reminderId, minute, d)
            // A deleted reminder or removed time must not leave its notification (or alarm) behind.
            val id = RequestCodes.notificationId(reminderId, minute, d)
            AlarmService.stop(id)
            context.getSystemService(android.app.NotificationManager::class.java)?.cancel(id)
        }
    }

    fun scheduleFollowUp(reminderId: Long, minute: Int, date: LocalDate, at: LocalDateTime) =
        scheduleFollowUpAt(reminderId, minute, date, millis(at))

    fun scheduleFollowUpAt(reminderId: Long, minute: Int, date: LocalDate, atMillis: Long) = setExact(
        atMillis,
        pending(DoseActions.ACTION_FOLLOW_UP, RequestCodes.followUp(reminderId, minute, date), reminderId, minute, date.toEpochDay()),
    )

    fun cancelFollowUp(reminderId: Long, minute: Int, date: LocalDate) = alarmManager.cancel(
        pending(DoseActions.ACTION_FOLLOW_UP, RequestCodes.followUp(reminderId, minute, date), reminderId, minute, null),
    )

    fun scheduleDowngrade(reminderId: Long, minute: Int, date: LocalDate, at: LocalDateTime) {
        val op = pending(DoseActions.ACTION_DOWNGRADE, RequestCodes.downgrade(reminderId, minute, date), reminderId, minute, date.toEpochDay())
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(at), op)
    }

    fun cancelDowngrade(reminderId: Long, minute: Int, date: LocalDate) = alarmManager.cancel(
        pending(DoseActions.ACTION_DOWNGRADE, RequestCodes.downgrade(reminderId, minute, date), reminderId, minute, null),
    )

    /** Settings "try it": a test notification or alarm in [seconds], through the same alarm path as a real dose. */
    fun scheduleTest(alarm: Boolean, seconds: Long = 10) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(DoseActions.ACTION_TEST)
            .putExtra(DoseActions.EXTRA_TEST_ALARM, alarm)
        val op = PendingIntent.getBroadcast(
            context, RequestCodes.TEST, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(clock.millis() + seconds * 1000, op)
    }

    /**
     * Daily 00:01 refresh of the widgets. Not a wake-up alarm: it is delivered the next time the phone is awake
     * anyway (screen on), so it never wakes the phone in the night just to redraw a widget nobody is looking at.
     */
    fun scheduleDayRollover() {
        val next = LocalDate.now(clock).plusDays(1).atTime(0, 1)
        val intent = Intent(context, ReminderReceiver::class.java).setAction(DoseActions.ACTION_DAY_ROLLOVER)
        val op = PendingIntent.getBroadcast(
            context, RequestCodes.DAY_ROLLOVER, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.set(AlarmManager.RTC, millis(next), op)
    }
}
