package org.hatirlatici.domain.dose

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DoseFlowTest {
    private val s = Settings()
    private val date = LocalDate.of(2026, 12, 8)
    private val slot = LocalTime.of(9, 0)
    private val now = date.atTime(slot)
    private fun reminder(stock: Int? = 10, units: Int = 2) = Reminder(
        id = 7, title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Daily, times = listOf(slot),
        startDate = date, endDate = null, pausedUntil = null, persistentAlarm = false,
        dose = null, note = null, stockCount = stock, unitsPerDose = units,
    )

    @Test fun onFire_createsPending_andFollowUpIn15() {
        val t = DoseFlow.onFire(reminder(), date, slot, now, s)
        assertEquals(DoseStatus.PENDING, t.log.status)
        assertEquals(0, t.log.reminds)
        assertEquals(7L, t.log.reminderId)
        assertEquals(date, t.log.date)
        assertEquals(slot, t.log.time)
        assertEquals(DoseAction.ScheduleFollowUp(now.plusMinutes(15)), t.action)
        assertEquals(0, t.stockDelta)
    }

    @Test fun followUp_incrementsUntilMax_thenMissed() {
        var log = DoseFlow.onFire(reminder(), date, slot, now, s).log
        var at: LocalDateTime = now
        for (expected in 1..3) {
            at = at.plusMinutes(15)
            val t = DoseFlow.onFollowUpDue(log, at, s)
            assertEquals(expected, t.log.reminds)
            assertEquals(DoseStatus.PENDING, t.log.status)
            assertEquals(DoseAction.ScheduleFollowUp(at.plusMinutes(15)), t.action)
            log = t.log
        }
        val last = DoseFlow.onFollowUpDue(log, at.plusMinutes(15), s)
        assertEquals(DoseStatus.MISSED, last.log.status)
        assertEquals(DoseAction.None, last.action)
    }

    @Test fun followUp_onDoneLog_isNoOp() {
        val done = DoseFlow.onDone(DoseFlow.onFire(reminder(), date, slot, now, s).log, reminder(), now).log
        val t = DoseFlow.onFollowUpDue(done, now.plusMinutes(15), s)
        assertEquals(done, t.log)
        assertEquals(DoseAction.None, t.action)
    }

    @Test fun snooze_setsSnoozed_followUpAtSnoozeMinutes_doesNotCountAsRemind() {
        val log = DoseFlow.onFire(reminder(), date, slot, now, s).log
        val t = DoseFlow.onSnooze(log, now.plusMinutes(1), s)
        assertEquals(DoseStatus.SNOOZED, t.log.status)
        assertEquals(0, t.log.reminds)
        assertEquals(DoseAction.ScheduleFollowUp(now.plusMinutes(11)), t.action)
    }

    @Test fun followUp_afterSnooze_returnsToPending() {
        val snoozed = DoseFlow.onSnooze(DoseFlow.onFire(reminder(), date, slot, now, s).log, now, s).log
        val t = DoseFlow.onFollowUpDue(snoozed, now.plusMinutes(10), s)
        assertEquals(DoseStatus.PENDING, t.log.status)
        assertEquals(1, t.log.reminds)
    }

    @Test fun done_setsDone_cancelsFollowUp_decrementsStock() {
        val log = DoseFlow.onFire(reminder(), date, slot, now, s).log
        val t = DoseFlow.onDone(log, reminder(), now.plusMinutes(2))
        assertEquals(DoseStatus.DONE, t.log.status)
        assertEquals(DoseAction.None, t.action)
        assertEquals(-2, t.stockDelta)
        assertEquals(0, DoseFlow.onDone(log, reminder(stock = null), now).stockDelta)
    }

    @Test fun done_twice_doesNotDecrementAgain() {
        val done = DoseFlow.onDone(DoseFlow.onFire(reminder(), date, slot, now, s).log, reminder(), now).log
        assertEquals(0, DoseFlow.onDone(done, reminder(), now).stockDelta)
    }

    // ---- undo "Yaptım" ----

    private fun doneLog(reminds: Int = 1) =
        DoseFlow.onDone(DoseFlow.onFire(reminder(), date, slot, now, s).log.copy(reminds = reminds), reminder(), now)

    @Test fun undo_afterItsTime_reopensAndRemindsAgain_andGivesTheStockBack() {
        val done = doneLog().log
        val at = now.plusMinutes(5)
        val t = DoseFlow.onUndo(done, reminder(stock = 8, units = 2), at, s)
        assertEquals(DoseStatus.PENDING, t.log.status)
        assertEquals(1, t.log.reminds)
        assertEquals(false, t.clear)
        assertEquals(DoseAction.ScheduleFollowUp(at.plusMinutes(15)), t.action)
        assertEquals(2, t.stockDelta)
    }

    @Test fun undo_beforeItsTime_clearsTheDose_soItStillRingsOnTime() {
        val early = DoseFlow.onDone(DoseFlow.onFire(reminder(), date, slot, now, s).log, reminder(), now.minusHours(2)).log
        val t = DoseFlow.onUndo(early, reminder(), now.minusHours(1), s)
        assertEquals(true, t.clear)
        assertEquals(DoseAction.None, t.action)
        assertEquals(2, t.stockDelta)
    }

    @Test fun undo_withoutStock_changesNoStock() {
        val t = DoseFlow.onUndo(doneLog().log, reminder(stock = null), now.plusMinutes(1), s)
        assertEquals(0, t.stockDelta)
    }

    @Test fun undo_ofADoseThatIsNotDone_doesNothing() {
        val pending = DoseFlow.onFire(reminder(), date, slot, now, s).log
        val t = DoseFlow.onUndo(pending, reminder(), now.plusMinutes(1), s)
        assertEquals(pending, t.log)
        assertEquals(false, t.clear)
        assertEquals(0, t.stockDelta)
    }
}
