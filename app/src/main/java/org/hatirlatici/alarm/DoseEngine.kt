package org.hatirlatici.alarm

import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.domain.dose.DoseAction
import org.hatirlatici.domain.dose.DoseFlow
import org.hatirlatici.domain.dose.DoseTransition
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.model.Settings
import org.hatirlatici.domain.schedule.QuietHours
import org.hatirlatici.domain.schedule.RecurrenceRules
import org.hatirlatici.domain.stock.StockRules
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The single path every dose event goes through (alarm, notification button, alarm screen, Today, widget),
 * so storage, stock, alarms and notifications always stay consistent.
 */
class DoseEngine(
    private val repo: ReminderRepository,
    private val settings: SettingsStore,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
    private val clock: Clock,
) {
    /** Called after any change to doses or reminders (widget refresh hook). */
    var onChange: suspend () -> Unit = {}

    private fun minuteToTime(m: Int) = LocalTime.of(m / 60, m % 60)
    private fun now() = LocalDateTime.now(clock)

    private fun mode(r: Reminder, s: Settings, at: LocalTime) = when {
        QuietHours.isQuiet(s, at) -> NotifyMode.SILENT
        r.persistentAlarm -> NotifyMode.ALARM
        else -> NotifyMode.NORMAL
    }

    private fun notify(r: Reminder, date: LocalDate, slot: LocalTime, s: Settings) {
        val now = now()
        val mode = mode(r, s, now.toLocalTime())
        notifier.showDose(r, date, slot, mode, s.alarmMaxMinutes)
        val m = slot.hour * 60 + slot.minute
        if (mode == NotifyMode.ALARM) scheduler.scheduleDowngrade(r.id, m, date, now.plusMinutes(s.alarmMaxMinutes.toLong()))
    }

    private suspend fun apply(t: DoseTransition, m: Int) {
        repo.saveTransition(t)
        when (val a = t.action) {
            is DoseAction.ScheduleFollowUp -> scheduler.scheduleFollowUp(t.log.reminderId, m, t.log.date, a.at)
            DoseAction.None -> scheduler.cancelFollowUp(t.log.reminderId, m, t.log.date)
        }
    }

    suspend fun fire(reminderId: Long, minute: Int, epochDay: Long?) {
        val r = repo.get(reminderId) ?: return
        val slot = minuteToTime(minute)
        if (slot !in r.times) return
        val date = epochDay?.let(LocalDate::ofEpochDay) ?: now().toLocalDate()
        val s = settings.current()
        if (RecurrenceRules.isScheduledOn(r, date) && !RecurrenceRules.isPausedOn(r, date) && !r.archived &&
            repo.log(r.id, date, slot) == null
        ) {
            apply(DoseFlow.onFire(r, date, slot, now(), s, clock.zone), minute)
            notify(r, date, slot, s)
        }
        scheduler.scheduleNextFire(r, slot, maxOf(now(), date.atTime(slot)))
        onChange()
    }

    suspend fun followUpDue(reminderId: Long, minute: Int, epochDay: Long) {
        val r = repo.get(reminderId) ?: return
        val date = LocalDate.ofEpochDay(epochDay)
        val slot = minuteToTime(minute)
        val log = repo.log(reminderId, date, slot) ?: return
        val s = settings.current()
        val t = DoseFlow.onFollowUpDue(log, now(), s, clock.zone)
        if (t.log == log) return
        apply(t, minute)
        if (t.log.status == DoseStatus.MISSED) {
            notifier.cancelDose(reminderId, minute, date)
            scheduler.cancelDowngrade(reminderId, minute, date)
        } else {
            notify(r, date, slot, s)
        }
        onChange()
    }

    suspend fun snooze(reminderId: Long, minute: Int, epochDay: Long) {
        val date = LocalDate.ofEpochDay(epochDay)
        val log = repo.log(reminderId, date, minuteToTime(minute))
            ?: return notifier.cancelDose(reminderId, minute, date) // deleted reminder or a test: just clear it
        apply(DoseFlow.onSnooze(log, now(), settings.current(), clock.zone), minute)
        notifier.cancelDose(reminderId, minute, date)
        scheduler.cancelDowngrade(reminderId, minute, date)
        onChange()
    }

    /** Marks a dose done; works for an open dose and for one whose time hasn't come yet (Today, widget). */
    suspend fun done(reminderId: Long, minute: Int, epochDay: Long) {
        val date = LocalDate.ofEpochDay(epochDay)
        val r = repo.get(reminderId) ?: return notifier.cancelDose(reminderId, minute, date) // deleted or a test
        val slot = minuteToTime(minute)
        val log = repo.log(reminderId, date, slot)
            ?: DoseFlow.onFire(r, date, slot, now(), settings.current(), clock.zone).log
        apply(DoseFlow.onDone(log, r, now(), clock.zone), minute)
        notifier.cancelDose(reminderId, minute, date)
        scheduler.cancelDowngrade(reminderId, minute, date)
        val updated = repo.get(reminderId) ?: r
        val s = settings.current()
        val left = StockRules.daysLeft(updated)
        if (left != null && StockRules.shouldWarn(updated, s) && settings.claimStockWarning(r.id, now().toLocalDate().toString())) {
            notifier.showStockWarning(updated, left)
        }
        onChange()
    }

    /** Undo "Yaptım" pressed by mistake (Today screen, widget). Stock comes back; streak and history follow the log. */
    suspend fun undoDone(reminderId: Long, minute: Int, epochDay: Long) {
        val date = LocalDate.ofEpochDay(epochDay)
        val r = repo.get(reminderId) ?: return
        val log = repo.log(reminderId, date, minuteToTime(minute)) ?: return
        val t = DoseFlow.onUndo(log, r, now(), settings.current(), clock.zone)
        if (t.log == log && !t.clear) return
        apply(t, minute)
        onChange()
    }

    /** Persistent alarm rang long enough: re-post the same dose as a normal notification (stops the sound). */
    suspend fun downgrade(reminderId: Long, minute: Int, epochDay: Long) {
        val r = repo.get(reminderId) ?: return
        val date = LocalDate.ofEpochDay(epochDay)
        val slot = minuteToTime(minute)
        val log = repo.log(reminderId, date, slot) ?: return
        if (log.status != DoseStatus.PENDING) return
        notifier.showDose(r, date, slot, NotifyMode.NORMAL)
    }

    /**
     * After boot, time/zone change or app update: restore every alarm. With [catchUp] (boot, app update) a dose
     * whose time passed while no alarm could ring, and that would still be within its reminding window, fires now.
     */
    suspend fun rescheduleAll(catchUp: Boolean = false) {
        val active = repo.activeReminders()
        active.forEach { scheduler.scheduleReminder(it) }
        val s = settings.current()
        if (catchUp) {
            val now = now()
            val window = s.remindEveryMinutes.toLong() * (s.maxReminds + 1)
            for (r in active) for (slot in r.times) for (date in listOf(now.toLocalDate().minusDays(1), now.toLocalDate())) {
                val at = date.atTime(slot)
                if (at.isAfter(now) || at.plusMinutes(window).isBefore(now)) continue
                if (repo.log(r.id, date, slot) != null) continue
                fire(r.id, slot.hour * 60 + slot.minute, date.toEpochDay())
            }
        }
        val activeIds = active.map { it.id }.toSet()
        val nowMillis = clock.millis()
        val now = now()
        val window = s.remindEveryMinutes.toLong() * (s.maxReminds + 1) + s.snoozeMinutes
        for (log in repo.openLogs()) {
            if (log.reminderId !in activeIds) continue
            val m0 = log.time.hour * 60 + log.time.minute
            // Long past its reminding window (phone off, app force-stopped): it was missed. Close it quietly
            // instead of waking the phone to remind about a dose from days ago.
            if (log.date.atTime(log.time).plusMinutes(window).isBefore(now)) {
                repo.saveTransition(DoseTransition(log.copy(status = DoseStatus.MISSED, updatedAt = now.atZone(clock.zone).toInstant()), DoseAction.None, 0))
                scheduler.cancelFollowUp(log.reminderId, m0, log.date)
                notifier.cancelDose(log.reminderId, m0, log.date)
                continue
            }
            val minutes = if (log.status == DoseStatus.SNOOZED) s.snoozeMinutes else s.remindEveryMinutes
            val due = log.updatedAt.plusSeconds(minutes * 60L).toEpochMilli()
            val m = log.time.hour * 60 + log.time.minute
            scheduler.scheduleFollowUpAt(log.reminderId, m, log.date, maxOf(due, nowMillis + 5_000))
        }
        scheduler.scheduleDayRollover()
        onChange()
    }

    /** Settings "try it" button fired: show a test notification or ring a test alarm. */
    fun test(alarm: Boolean) {
        notifier.showTest(alarm, now())
    }

    suspend fun dayRollover() {
        scheduler.scheduleDayRollover()
        onChange()
    }
}
