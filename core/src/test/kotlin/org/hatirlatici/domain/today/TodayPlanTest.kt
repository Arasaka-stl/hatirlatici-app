package org.hatirlatici.domain.today

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class TodayPlanTest {
    private val today = LocalDate.of(2026, 12, 8) // Tuesday
    private fun r(id: Long, rec: Recurrence, vararg times: Int, pausedUntil: LocalDate? = null, archived: Boolean = false) = Reminder(
        id = id, title = "r$id", categoryId = 1, recurrence = rec, times = times.map { LocalTime.of(it, 0) },
        startDate = today.minusDays(10), endDate = null, pausedUntil = pausedUntil, persistentAlarm = false,
        dose = null, note = null, stockCount = null, archived = archived,
    )

    @Test fun items_onlyScheduledNonPausedSlots_sorted() {
        val reminders = listOf(
            r(1, Recurrence.Daily, 21, 9),
            r(2, Recurrence.Weekly(setOf(DayOfWeek.TUESDAY)), 18),
            r(3, Recurrence.Weekly(setOf(DayOfWeek.MONDAY)), 8),
            r(4, Recurrence.Daily, 7, pausedUntil = today),
            r(5, Recurrence.Daily, 6, archived = true),
        )
        val items = TodayPlan.build(reminders, emptyList(), today)
        assertEquals(listOf(1L to 9, 2L to 18, 1L to 21), items.map { it.reminder.id to it.time.hour })
    }

    @Test fun items_carryLogStatus_andSummaryCountsDone() {
        val logs = listOf(
            DoseLog(1, today, LocalTime.of(9, 0), DoseStatus.DONE, 0, Instant.EPOCH),
            DoseLog(1, today.minusDays(1), LocalTime.of(21, 0), DoseStatus.DONE, 0, Instant.EPOCH),
        )
        val items = TodayPlan.build(listOf(r(1, Recurrence.Daily, 9, 21)), logs, today)
        assertEquals(listOf(DoseStatus.DONE, null), items.map { it.status })
        assertEquals(1 to 2, TodayPlan.summary(items))
    }
}
