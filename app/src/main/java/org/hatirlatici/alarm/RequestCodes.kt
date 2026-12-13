package org.hatirlatici.alarm

import java.time.LocalDate

/**
 * Stable, distinct PendingIntent request codes / notification ids.
 * Fire alarms are one per (reminder, slot minute). Everything about an open dose (follow-up, downgrade,
 * notification) also carries the dose's day modulo 3, so a late "done" for yesterday or the day before (the
 * history screen allows two days back) never cancels today's dose of the same slot.
 */
object RequestCodes {
    private const val KINDS = 4
    private const val DAYS = 3
    private fun code(reminderId: Long, minuteOfDay: Int, kind: Int, dayParity: Int): Int =
        ((reminderId % 50_000L) * 1440L * KINDS * DAYS + dayParity * 1440L * KINDS + minuteOfDay * KINDS + kind).toInt()

    private fun parity(date: LocalDate) = Math.floorMod(date.toEpochDay(), DAYS.toLong()).toInt()

    fun fire(reminderId: Long, minuteOfDay: Int) = code(reminderId, minuteOfDay, 0, 0)
    fun followUp(reminderId: Long, minuteOfDay: Int, date: LocalDate) = code(reminderId, minuteOfDay, 1, parity(date))
    fun downgrade(reminderId: Long, minuteOfDay: Int, date: LocalDate) = code(reminderId, minuteOfDay, 2, parity(date))
    fun notificationId(reminderId: Long, minuteOfDay: Int, date: LocalDate) = code(reminderId, minuteOfDay, 3, parity(date))
    fun stockNotificationId(reminderId: Long) = -(reminderId % 100_000L).toInt() - 1
    const val DAY_ROLLOVER = Int.MAX_VALUE - 1
    const val TEST = Int.MAX_VALUE - 2
}
