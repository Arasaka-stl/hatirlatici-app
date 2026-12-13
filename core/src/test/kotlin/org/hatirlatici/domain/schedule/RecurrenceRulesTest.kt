package org.hatirlatici.domain.schedule

import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RecurrenceRulesTest {
    private fun reminder(
        recurrence: Recurrence = Recurrence.Daily,
        start: LocalDate = LocalDate.of(2026, 12, 1),
        end: LocalDate? = null,
        pausedUntil: LocalDate? = null,
        times: List<LocalTime> = listOf(LocalTime.of(9, 0)),
    ) = Reminder(
        title = "Test", categoryId = 1, recurrence = recurrence, times = times,
        startDate = start, endDate = end, pausedUntil = pausedUntil,
        persistentAlarm = false, dose = null, note = null, stockCount = null,
    )

    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)
    private val nine = LocalTime.of(9, 0)

    @Test fun daily_scheduledEveryDayFromStart() {
        val r = reminder()
        assertFalse(RecurrenceRules.isScheduledOn(r, d(11, 30)))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 1)))
    }

    @Test fun weekly_monWed() {
        val r = reminder(Recurrence.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 7)))
        assertFalse(RecurrenceRules.isScheduledOn(r, d(12, 8)))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 9)))
    }

    @Test fun everyNDays_countsFromStart() {
        val r = reminder(Recurrence.EveryNDays(2))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 3)))
        assertFalse(RecurrenceRules.isScheduledOn(r, d(12, 4)))
        val old = reminder(Recurrence.EveryNDays(3), start = d(1, 1, 2025))
        val days = java.time.temporal.ChronoUnit.DAYS.between(d(1, 1, 2025), d(12, 8))
        assertEquals(days % 3 == 0L, RecurrenceRules.isScheduledOn(old, d(12, 8)))
        assertTrue(RecurrenceRules.isScheduledOn(old, d(1, 1, 2025).plusDays(3 * 200)))
        assertFalse(RecurrenceRules.isScheduledOn(old, d(1, 1, 2025).plusDays(3 * 200 + 1)))
    }

    @Test fun endDate_inclusive() {
        val r = reminder(end = d(12, 10))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 10)))
        assertFalse(RecurrenceRules.isScheduledOn(r, d(12, 11)))
        assertTrue(RecurrenceRules.isFinished(r, d(12, 11)))
        assertFalse(RecurrenceRules.isFinished(r, d(12, 10)))
    }

    @Test fun nextFire_sameDayLaterSlot() {
        val r = reminder(times = listOf(nine, LocalTime.of(21, 0)))
        assertEquals(
            LocalDateTime.of(2026, 12, 8, 21, 0),
            RecurrenceRules.nextFire(r, LocalTime.of(21, 0), LocalDateTime.of(2026, 12, 8, 9, 0)),
        )
    }

    @Test fun nextFire_slotAlreadyPassedToday() {
        assertEquals(
            LocalDateTime.of(2026, 12, 9, 9, 0),
            RecurrenceRules.nextFire(reminder(), nine, LocalDateTime.of(2026, 12, 8, 9, 0)),
        )
    }

    @Test fun nextFire_skipsPausedDays() {
        val r = reminder(pausedUntil = d(12, 10))
        assertTrue(RecurrenceRules.isPausedOn(r, d(12, 10)))
        assertFalse(RecurrenceRules.isPausedOn(r, d(12, 11)))
        assertEquals(
            LocalDateTime.of(2026, 12, 11, 9, 0),
            RecurrenceRules.nextFire(r, nine, LocalDateTime.of(2026, 12, 8, 8, 0)),
        )
    }

    @Test fun pause_windowHasStart() {
        val r = reminder().copy(pausedFrom = d(12, 5), pausedUntil = d(12, 10))
        assertFalse(RecurrenceRules.isPausedOn(r, d(12, 4)))
        assertTrue(RecurrenceRules.isPausedOn(r, d(12, 5)))
        assertTrue(RecurrenceRules.isPausedOn(r, d(12, 10)))
        assertFalse(RecurrenceRules.isPausedOn(r, d(12, 11)))
    }

    @Test fun nextFire_nullAfterEnd() {
        assertNull(RecurrenceRules.nextFire(reminder(end = d(12, 8)), nine, LocalDateTime.of(2026, 12, 8, 10, 0)))
    }

    @Test fun nextFire_nullWhenArchived() {
        assertNull(RecurrenceRules.nextFire(reminder().copy(archived = true), nine, LocalDateTime.of(2026, 12, 8, 8, 0)))
    }

    @Test fun nextFire_beforeStartWaitsForStart() {
        assertEquals(
            LocalDateTime.of(2026, 12, 1, 9, 0),
            RecurrenceRules.nextFire(reminder(), nine, LocalDateTime.of(2026, 11, 20, 10, 0)),
        )
    }

    @Test fun nextFire_weeklyThursday() {
        val r = reminder(Recurrence.Weekly(setOf(DayOfWeek.THURSDAY)))
        assertEquals(
            LocalDateTime.of(2026, 12, 10, 9, 0),
            RecurrenceRules.nextFire(r, nine, LocalDateTime.of(2026, 12, 7, 10, 0)),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun weekly_requiresDays() { Recurrence.Weekly(emptySet()) }

    @Test(expected = IllegalArgumentException::class)
    fun everyN_requiresAtLeastTwo() { Recurrence.EveryNDays(1) }

    @Test fun endPause_movesPastDaysToHistory() {
        val r = reminder().copy(pausedFrom = d(12, 1), pausedUntil = d(12, 31))
        val resumed = r.endPause(d(12, 8))
        assertNull(resumed.pausedUntil)
        assertTrue(RecurrenceRules.isPausedOn(resumed, d(12, 7)))
        assertFalse(RecurrenceRules.isPausedOn(resumed, d(12, 8)))
        val repaused = resumed.startPause(d(12, 20), d(12, 22))
        assertTrue(RecurrenceRules.isPausedOn(repaused, d(12, 3)))
        assertTrue(RecurrenceRules.isPausedOn(repaused, d(12, 21)))
        assertFalse(RecurrenceRules.isPausedOn(repaused, d(12, 15)))
        // a pause that starts today and is resumed today leaves no history
        assertEquals(emptyList<Any>(), reminder().copy(pausedFrom = d(12, 8), pausedUntil = d(12, 9)).endPause(d(12, 8)).pastPauses)
    }

    @Test fun once_isOnlyOnItsDay_andFiresOnlyThen() {
        val r = reminder(Recurrence.Once, start = d(12, 9), times = listOf(nine, LocalTime.of(21, 0)))
        assertTrue(RecurrenceRules.isScheduledOn(r, d(12, 9)))
        assertFalse(RecurrenceRules.isScheduledOn(r, d(12, 10)))
        assertFalse(RecurrenceRules.isScheduledOn(r, d(12, 8)))
        assertEquals(d(12, 9).atTime(nine), RecurrenceRules.nextFire(r, nine, d(12, 8).atTime(10, 0)))
        assertNull(RecurrenceRules.nextFire(r, nine, d(12, 9).atTime(9, 0)))
        assertEquals(d(12, 9).atTime(21, 0), RecurrenceRules.nextFire(r, LocalTime.of(21, 0), d(12, 9).atTime(9, 0)))
    }

    @Test fun once_isFinishedTheDayAfter() {
        val r = reminder(Recurrence.Once, start = d(12, 9))
        assertFalse(RecurrenceRules.isFinished(r, d(12, 9)))
        assertTrue(RecurrenceRules.isFinished(r, d(12, 10)))
    }
}
