package org.hatirlatici.domain.stats

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.math.roundToInt

enum class DayStatus { DONE, PARTIAL, MISSED, PAUSED, NOT_SCHEDULED, UPCOMING }

object Streaks {
    fun dayStatus(r: Reminder, date: LocalDate, logs: List<DoseLog>, now: LocalDateTime): DayStatus =
        dayStatusOf(r, date, logs.filter { it.reminderId == r.id && it.date == date }, now)

    /** [r]'s logs grouped by day, so walking many days doesn't rescan every log each day. */
    private fun byDay(r: Reminder, logs: List<DoseLog>): Map<LocalDate, List<DoseLog>> =
        logs.filter { it.reminderId == r.id }.groupBy { it.date }

    /** [dayLogs]: only [r]'s logs of [date]. */
    private fun dayStatusOf(r: Reminder, date: LocalDate, dayLogs: List<DoseLog>, now: LocalDateTime): DayStatus {
        if (!RecurrenceRules.isScheduledOn(r, date)) return DayStatus.NOT_SCHEDULED
        if (RecurrenceRules.isPausedOn(r, date)) return DayStatus.PAUSED
        if (date.isAfter(now.toLocalDate())) return DayStatus.UPCOMING
        val byTime = dayLogs.associateBy { it.time }
        // Count DONE logs of the day, not only at the current times: editing times must not rewrite history.
        val done = dayLogs.count { it.status == DoseStatus.DONE }.coerceAtMost(r.times.size)
        if (done >= r.times.size) return DayStatus.DONE
        if (date == now.toLocalDate()) {
            val stillOpen = r.times.any { slot ->
                val s = byTime[slot]?.status
                s != DoseStatus.DONE && s != DoseStatus.MISSED &&
                    (date.atTime(slot).isAfter(now) || s == DoseStatus.PENDING || s == DoseStatus.SNOOZED)
            }
            if (stillOpen) return DayStatus.UPCOMING
        }
        return if (done > 0) DayStatus.PARTIAL else DayStatus.MISSED
    }

    fun current(r: Reminder, logs: List<DoseLog>, now: LocalDateTime): Int {
        var count = 0
        var date = now.toLocalDate()
        val days = byDay(r, logs)
        while (!date.isBefore(r.startDate)) {
            when (dayStatusOf(r, date, days[date].orEmpty(), now)) {
                DayStatus.DONE -> count++
                DayStatus.PAUSED, DayStatus.NOT_SCHEDULED, DayStatus.UPCOMING -> Unit
                DayStatus.PARTIAL, DayStatus.MISSED -> return count
            }
            date = date.minusDays(1)
        }
        return count
    }

    /** Percent of counted days (done/partial/missed) in [month] up to now that were fully done; null if none. */
    fun monthPercent(r: Reminder, month: YearMonth, logs: List<DoseLog>, now: LocalDateTime): Int? {
        var total = 0
        var done = 0
        var date = month.atDay(1)
        val last = minOf(month.atEndOfMonth(), now.toLocalDate())
        val days = byDay(r, logs)
        while (!date.isAfter(last)) {
            when (dayStatusOf(r, date, days[date].orEmpty(), now)) {
                DayStatus.DONE -> { total++; done++ }
                DayStatus.PARTIAL, DayStatus.MISSED -> total++
                else -> Unit
            }
            date = date.plusDays(1)
        }
        return if (total == 0) null else (done * 100.0 / total).roundToInt()
    }
}
