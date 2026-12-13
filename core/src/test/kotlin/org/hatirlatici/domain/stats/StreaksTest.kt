package org.hatirlatici.domain.stats

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

class StreaksTest {
    private val nine = LocalTime.of(9, 0)
    private val nineteen = LocalTime.of(19, 0)
    private val today = LocalDate.of(2026, 12, 8) // Tuesday
    private val now: LocalDateTime = today.atTime(20, 0)

    private fun r(
        rec: Recurrence = Recurrence.Daily,
        times: List<LocalTime> = listOf(nine),
        start: LocalDate = LocalDate.of(2026, 11, 1),
        pausedUntil: LocalDate? = null,
    ) = Reminder(
        id = 1, title = "x", categoryId = 1, recurrence = rec, times = times, startDate = start,
        endDate = null, pausedUntil = pausedUntil, persistentAlarm = false, dose = null, note = null, stockCount = null,
    )

    private fun log(date: LocalDate, time: LocalTime = nine, status: DoseStatus = DoseStatus.DONE) =
        DoseLog(1, date, time, status, 0, Instant.EPOCH)

    private fun doneDays(vararg daysAgo: Long, time: LocalTime = nine) = daysAgo.map { log(today.minusDays(it), time) }

    @Test fun dayStatus_allSlotsDone_isDone() {
        val rem = r(times = listOf(nine, nineteen))
        val logs = listOf(log(today.minusDays(1)), log(today.minusDays(1), nineteen))
        assertEquals(DayStatus.DONE, Streaks.dayStatus(rem, today.minusDays(1), logs, now))
    }

    @Test fun dayStatus_oneOfTwoDone_isPartial() {
        val rem = r(times = listOf(nine, nineteen))
        assertEquals(DayStatus.PARTIAL, Streaks.dayStatus(rem, today.minusDays(1), listOf(log(today.minusDays(1))), now))
    }

    @Test fun dayStatus_noLogsPastDay_isMissed() {
        assertEquals(DayStatus.MISSED, Streaks.dayStatus(r(), today.minusDays(1), emptyList(), now))
    }

    @Test fun dayStatus_paused() {
        assertEquals(DayStatus.PAUSED, Streaks.dayStatus(r(pausedUntil = today), today.minusDays(1), emptyList(), now))
    }

    @Test fun dayStatus_notScheduled() {
        val rem = r(Recurrence.Weekly(setOf(DayOfWeek.MONDAY)))
        assertEquals(DayStatus.NOT_SCHEDULED, Streaks.dayStatus(rem, today, emptyList(), now))
    }

    @Test fun dayStatus_futureSlotToday_isUpcoming() {
        assertEquals(DayStatus.UPCOMING, Streaks.dayStatus(r(times = listOf(nine)), today, emptyList(), today.atTime(8, 0)))
        // one slot done, the other still ahead → still upcoming (not partial yet)
        val two = r(times = listOf(nine, nineteen))
        assertEquals(DayStatus.UPCOMING, Streaks.dayStatus(two, today, listOf(log(today)), today.atTime(10, 0)))
    }

    @Test fun dayStatus_openDoseToday_isUpcoming() {
        val logs = listOf(log(today, status = DoseStatus.PENDING))
        assertEquals(DayStatus.UPCOMING, Streaks.dayStatus(r(), today, logs, today.atTime(9, 10)))
    }

    @Test fun streak_dailyConsecutive() {
        assertEquals(4, Streaks.current(r(), doneDays(0, 1, 2, 3), now))
    }

    @Test fun streak_weeklyCountsScheduledDaysOnly() {
        val rem = r(Recurrence.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)))
        // Mon 12-07, Wed 12-02, Mon 11-30, Wed 11-25, Mon 11-23 done; Wed 11-18 not done → 5
        val logs = listOf(7, 2).map { log(LocalDate.of(2026, 12, it)) } +
            listOf(30, 25, 23).map { log(LocalDate.of(2026, 11, it)) }
        assertEquals(5, Streaks.current(rem, logs, now))
    }

    @Test fun streak_pausedDaysDoNotBreak() {
        val rem = r().copy(pausedFrom = today.minusDays(3), pausedUntil = today.minusDays(1))
        assertEquals(2, Streaks.current(rem, doneDays(0, 4), now))
    }

    @Test fun streak_todayNotYetDone_doesNotBreak() {
        assertEquals(5, Streaks.current(r(), doneDays(1, 2, 3, 4, 5), today.atTime(8, 0)))
    }

    @Test fun streak_partialPastDayBreaks() {
        val rem = r(times = listOf(nine, nineteen))
        val logs = doneDays(1, 2) + doneDays(1, 2, time = nineteen) + doneDays(3)
        assertEquals(2, Streaks.current(rem, logs, today.atTime(8, 0)))
    }

    @Test fun streak_stopsAtStartDate() {
        assertEquals(3, Streaks.current(r(start = today.minusDays(2)), doneDays(0, 1, 2), now))
    }

    @Test fun monthPercent() {
        val rem = r(start = LocalDate.of(2026, 12, 1))
        // now = Dec 11 20:00 → Dec 1..11 all count (today's 09:00 slot has passed), 8 of 11 done → 73 (rounded)
        val n = LocalDateTime.of(2026, 12, 11, 20, 0)
        val logs = (1..8).map { log(LocalDate.of(2026, 12, it)) }
        assertEquals(73, Streaks.monthPercent(rem, YearMonth.of(2026, 12), logs, n))
        val rem2 = r(start = LocalDate.of(2027, 1, 1))
        assertNull(Streaks.monthPercent(rem2, YearMonth.of(2026, 12), logs, n))
    }

    @Test fun editedTimes_keepPastDoneDays() {
        // done at 09:00 for 3 days, then the user moved the reminder to 09:30
        val moved = r(times = listOf(LocalTime.of(9, 30)))
        val logs = doneDays(1, 2, 3)
        assertEquals(DayStatus.DONE, Streaks.dayStatus(moved, today.minusDays(1), logs, now))
        assertEquals(3, Streaks.current(moved, logs, today.atTime(8, 0)))
    }

    @Test fun pastPauseWindows_doNotBreak() {
        val rem = r().copy(pastPauses = listOf(today.minusDays(3)..today.minusDays(2)))
        assertEquals(DayStatus.PAUSED, Streaks.dayStatus(rem, today.minusDays(2), emptyList(), now))
        assertEquals(3, Streaks.current(rem, doneDays(0, 1, 4), now))
    }

    @Test fun current_threeYearsOfHistory_staysFast() {
        val start = today.minusDays(3 * 365L)
        val rem = r(times = listOf(nine, nineteen), start = start)
        val logs = (0..3 * 365L).flatMap { listOf(log(today.minusDays(it)), log(today.minusDays(it), nineteen)) } +
            (0..3 * 365L).map { DoseLog(2, today.minusDays(it), nine, DoseStatus.DONE, 0, Instant.EPOCH) }
        val t0 = System.nanoTime()
        val streak = Streaks.current(rem, logs, now)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(3 * 365 + 1, streak)
        assert(ms < 500) { "took $ms ms" }
    }
}
