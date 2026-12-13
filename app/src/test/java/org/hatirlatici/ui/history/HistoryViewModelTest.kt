package org.hatirlatici.ui.history

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.stats.Streaks
import org.hatirlatici.testing.TestDeps
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class HistoryViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun lateDone_allowedForLastTwoDaysOnly() {
        val today = LocalDate.of(2026, 12, 8)
        assertTrue(lateDoneAllowed(today, today))
        assertTrue(lateDoneAllowed(today.minusDays(2), today))
        assertFalse(lateDoneAllowed(today.minusDays(3), today))
        assertFalse(lateDoneAllowed(today.plusDays(1), today))
    }

    @Test fun markLateDone_marksSlots_andUpdatesStreak() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val r0 = d.reminder(LocalTime.of(9, 0), LocalTime.of(21, 0))
        val r = r0.copy(id = d.repo.upsert(r0))
        val vm = HistoryViewModel(d.repo, d.engine, d.clock)
        val yesterday = d.today.minusDays(1)
        vm.markLateDone(r, yesterday)
        assertEquals(DoseStatus.DONE, d.repo.log(r.id, yesterday, LocalTime.of(9, 0))!!.status)
        assertEquals(DoseStatus.DONE, d.repo.log(r.id, yesterday, LocalTime.of(21, 0))!!.status)
        assertEquals(1, Streaks.current(r, d.repo.logsFor(r.id), d.clock.now))
        vm.markLateDone(r, d.today.minusDays(5))
        assertEquals(null, d.repo.log(r.id, d.today.minusDays(5), LocalTime.of(9, 0)))
        d.close()
    }
}
