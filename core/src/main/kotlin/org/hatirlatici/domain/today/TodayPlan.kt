package org.hatirlatici.domain.today

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import java.time.LocalDate
import java.time.LocalTime

/** One dose on a given day; [status] null = no log yet (upcoming). */
data class TodayItem(val reminder: Reminder, val time: LocalTime, val status: DoseStatus?) {
    val minuteOfDay: Int get() = time.hour * 60 + time.minute
}

object TodayPlan {
    fun build(reminders: List<Reminder>, logs: List<DoseLog>, date: LocalDate): List<TodayItem> {
        val byKey = logs.filter { it.date == date }.associateBy { it.reminderId to it.time }
        return reminders
            .filter { !it.archived && RecurrenceRules.isScheduledOn(it, date) && !RecurrenceRules.isPausedOn(it, date) }
            .flatMap { r -> r.times.map { t -> TodayItem(r, t, byKey[r.id to t]?.status) } }
            .sortedWith(compareBy({ it.time }, { it.reminder.id }))
    }

    /** (done, total). */
    fun summary(items: List<TodayItem>): Pair<Int, Int> = items.count { it.status == DoseStatus.DONE } to items.size
}
