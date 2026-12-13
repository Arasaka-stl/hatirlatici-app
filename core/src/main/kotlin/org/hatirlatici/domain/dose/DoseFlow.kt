package org.hatirlatici.domain.dose

import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.model.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

sealed interface DoseAction {
    data class ScheduleFollowUp(val at: LocalDateTime) : DoseAction
    data object None : DoseAction
}

/** [clear]: remove the dose's log instead of saving it (an undone dose whose time hasn't come yet). */
data class DoseTransition(val log: DoseLog, val action: DoseAction, val stockDelta: Int, val clear: Boolean = false)

/** Pure state machine for one dose (reminder × date × slot). [zone] converts local times to updatedAt instants. */
object DoseFlow {
    private fun DoseLog.isOpen() = status == DoseStatus.PENDING || status == DoseStatus.SNOOZED

    fun onFire(r: Reminder, date: LocalDate, slot: LocalTime, now: LocalDateTime, s: Settings, zone: ZoneId = ZoneId.systemDefault()): DoseTransition =
        DoseTransition(
            DoseLog(r.id, date, slot, DoseStatus.PENDING, reminds = 0, updatedAt = now.atZone(zone).toInstant()),
            DoseAction.ScheduleFollowUp(now.plusMinutes(s.remindEveryMinutes.toLong())),
            stockDelta = 0,
        )

    fun onFollowUpDue(log: DoseLog, now: LocalDateTime, s: Settings, zone: ZoneId = ZoneId.systemDefault()): DoseTransition {
        if (!log.isOpen()) return DoseTransition(log, DoseAction.None, 0)
        if (log.reminds >= s.maxReminds) {
            return DoseTransition(log.copy(status = DoseStatus.MISSED, updatedAt = now.atZone(zone).toInstant()), DoseAction.None, 0)
        }
        return DoseTransition(
            log.copy(status = DoseStatus.PENDING, reminds = log.reminds + 1, updatedAt = now.atZone(zone).toInstant()),
            DoseAction.ScheduleFollowUp(now.plusMinutes(s.remindEveryMinutes.toLong())),
            0,
        )
    }

    fun onSnooze(log: DoseLog, now: LocalDateTime, s: Settings, zone: ZoneId = ZoneId.systemDefault()): DoseTransition {
        if (!log.isOpen()) return DoseTransition(log, DoseAction.None, 0)
        return DoseTransition(
            log.copy(status = DoseStatus.SNOOZED, updatedAt = now.atZone(zone).toInstant()),
            DoseAction.ScheduleFollowUp(now.plusMinutes(s.snoozeMinutes.toLong())),
            0,
        )
    }

    fun onDone(log: DoseLog, r: Reminder, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): DoseTransition {
        if (log.status == DoseStatus.DONE) return DoseTransition(log, DoseAction.None, 0)
        val delta = if (r.stockCount != null) -r.unitsPerDose else 0
        return DoseTransition(log.copy(status = DoseStatus.DONE, updatedAt = now.atZone(zone).toInstant()), DoseAction.None, delta)
    }

    /**
     * Undo "Yaptım" pressed by mistake: the pill count comes back. A dose whose time has passed is open again and
     * reminds after the usual interval; one marked early is cleared, so it still rings at its time.
     */
    fun onUndo(log: DoseLog, r: Reminder, now: LocalDateTime, s: Settings, zone: ZoneId = ZoneId.systemDefault()): DoseTransition {
        if (log.status != DoseStatus.DONE) return DoseTransition(log, DoseAction.None, 0)
        val delta = if (r.stockCount != null) r.unitsPerDose else 0
        if (now.isBefore(log.date.atTime(log.time))) return DoseTransition(log, DoseAction.None, delta, clear = true)
        return DoseTransition(
            log.copy(status = DoseStatus.PENDING, updatedAt = now.atZone(zone).toInstant()),
            DoseAction.ScheduleFollowUp(now.plusMinutes(s.remindEveryMinutes.toLong())),
            delta,
        )
    }
}
