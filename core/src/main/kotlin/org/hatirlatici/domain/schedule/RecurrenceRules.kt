package org.hatirlatici.domain.schedule

import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

object RecurrenceRules {
    private const val MAX_LOOKAHEAD_DAYS = 400L

    /** Whether [date] is a planned day for [r], ignoring pauses. */
    fun isScheduledOn(r: Reminder, date: LocalDate): Boolean {
        if (date.isBefore(r.startDate)) return false
        if (r.endDate != null && date.isAfter(r.endDate)) return false
        return when (val rec = r.recurrence) {
            Recurrence.Daily -> true
            Recurrence.Once -> date == r.startDate
            is Recurrence.Weekly -> date.dayOfWeek in rec.days
            is Recurrence.EveryNDays -> ChronoUnit.DAYS.between(r.startDate, date) % rec.n == 0L
        }
    }

    fun isPausedOn(r: Reminder, date: LocalDate): Boolean =
        (r.pausedUntil != null && !date.isAfter(r.pausedUntil) && (r.pausedFrom == null || !date.isBefore(r.pausedFrom))) ||
            r.pastPauses.any { date in it }

    fun isFinished(r: Reminder, today: LocalDate): Boolean =
        r.archived || (r.endDate != null && today.isAfter(r.endDate)) ||
            (r.recurrence == Recurrence.Once && today.isAfter(r.startDate))

    /** First fire time of [slot] strictly after [after], skipping paused days; null if none. */
    fun nextFire(r: Reminder, slot: LocalTime, after: LocalDateTime): LocalDateTime? {
        if (r.archived) return null
        var date = maxOf(after.toLocalDate(), r.startDate)
        val last = after.toLocalDate().plusDays(MAX_LOOKAHEAD_DAYS)
        while (!date.isAfter(last)) {
            if (r.endDate != null && date.isAfter(r.endDate)) return null
            if (r.recurrence == Recurrence.Once && date.isAfter(r.startDate)) return null
            val candidate = date.atTime(slot)
            if (candidate.isAfter(after) && isScheduledOn(r, date) && !isPausedOn(r, date)) return candidate
            date = date.plusDays(1)
        }
        return null
    }
}
