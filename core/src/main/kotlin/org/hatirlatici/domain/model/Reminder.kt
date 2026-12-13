package org.hatirlatici.domain.model

import java.time.LocalDate
import java.time.LocalTime

data class Reminder(
    val id: Long = 0,
    val title: String,
    val categoryId: Long,
    val recurrence: Recurrence,
    /** Sorted, distinct, at least one. */
    val times: List<LocalTime>,
    val startDate: LocalDate,
    /** Inclusive. */
    val endDate: LocalDate?,
    /** Inclusive. Pause window is [pausedFrom, pausedUntil]; null pausedUntil = not paused. */
    val pausedUntil: LocalDate?,
    val persistentAlarm: Boolean,
    val dose: String?,
    val note: String?,
    val stockCount: Int?,
    val unitsPerDose: Int = 1,
    val archived: Boolean = false,
    /** Inclusive start of the pause window; null = paused from the beginning (only until pausedUntil). */
    val pausedFrom: LocalDate? = null,
    /** Earlier, already-ended pause windows (inclusive); kept so history and streaks stay right. */
    val pastPauses: List<ClosedRange<LocalDate>> = emptyList(),
) {
    /** Ends the current pause as of [today]: past paused days move to [pastPauses]. */
    fun endPause(today: LocalDate): Reminder {
        val from = pausedFrom ?: return copy(pausedFrom = null, pausedUntil = null)
        val until = pausedUntil ?: return copy(pausedFrom = null)
        val lastPast = minOf(until, today.minusDays(1))
        val kept = if (lastPast.isBefore(from)) pastPauses else pastPauses + (from..lastPast)
        return copy(pausedFrom = null, pausedUntil = null, pastPauses = kept)
    }

    /** Starts a new pause [from]..[until], keeping any earlier window in history. */
    fun startPause(from: LocalDate, until: LocalDate): Reminder = endPause(from).copy(pausedFrom = from, pausedUntil = until)
}
