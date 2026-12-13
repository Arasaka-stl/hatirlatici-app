package org.hatirlatici.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class DoseStatus { PENDING, SNOOZED, DONE, MISSED }

data class DoseLog(
    val reminderId: Long,
    val date: LocalDate,
    val time: LocalTime,
    val status: DoseStatus,
    /** Follow-up reminders already sent for this dose. */
    val reminds: Int,
    val updatedAt: Instant,
)
