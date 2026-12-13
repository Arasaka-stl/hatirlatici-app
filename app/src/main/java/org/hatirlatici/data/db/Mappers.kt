package org.hatirlatici.data.db

import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

fun CategoryEntity.toDomain() = Category(id, name, colorArgb, icon, key)
fun Category.toEntity() = CategoryEntity(id, name, colorArgb, icon, key)

private fun LocalTime.minuteOfDay() = hour * 60 + minute
private fun minuteToTime(m: Int): LocalTime = LocalTime.of(m / 60, m % 60)

fun ReminderEntity.toDomain(): Reminder {
    val recurrence = when (recType) {
        "WEEKLY" -> Recurrence.Weekly(DayOfWeek.entries.filter { recDays and (1 shl (it.value - 1)) != 0 }.toSet())
        "EVERY_N" -> Recurrence.EveryNDays(recN)
        "ONCE" -> Recurrence.Once
        else -> Recurrence.Daily
    }
    return Reminder(
        id = id, title = title, categoryId = categoryId, recurrence = recurrence,
        times = times.split(',').filter { it.isNotBlank() }.map { LocalTime.parse(it) },
        startDate = LocalDate.ofEpochDay(startEpochDay),
        endDate = endEpochDay?.let(LocalDate::ofEpochDay),
        pausedUntil = pausedUntilEpochDay?.let(LocalDate::ofEpochDay),
        persistentAlarm = persistentAlarm, dose = dose, note = note, stockCount = stockCount,
        unitsPerDose = unitsPerDose, archived = archived,
        pausedFrom = pausedFromEpochDay?.let(LocalDate::ofEpochDay),
        pastPauses = pastPauses.split(';').filter { it.contains(':') }.map {
            val (a, b) = it.split(':')
            LocalDate.ofEpochDay(a.toLong())..LocalDate.ofEpochDay(b.toLong())
        },
    )
}

fun Reminder.toEntity(): ReminderEntity {
    val (type, days, n) = when (val r = recurrence) {
        Recurrence.Daily -> Triple("DAILY", 0, 0)
        Recurrence.Once -> Triple("ONCE", 0, 0)
        is Recurrence.Weekly -> Triple("WEEKLY", r.days.fold(0) { acc, d -> acc or (1 shl (d.value - 1)) }, 0)
        is Recurrence.EveryNDays -> Triple("EVERY_N", 0, r.n)
    }
    return ReminderEntity(
        id = id, title = title, categoryId = categoryId, recType = type, recDays = days, recN = n,
        times = times.distinct().sorted().joinToString(",") { "%02d:%02d".format(it.hour, it.minute) },
        startEpochDay = startDate.toEpochDay(), endEpochDay = endDate?.toEpochDay(),
        pausedFromEpochDay = pausedFrom?.toEpochDay(), pausedUntilEpochDay = pausedUntil?.toEpochDay(),
        persistentAlarm = persistentAlarm, dose = dose, note = note, stockCount = stockCount,
        unitsPerDose = unitsPerDose, archived = archived,
        pastPauses = pastPauses.joinToString(";") { "${it.start.toEpochDay()}:${it.endInclusive.toEpochDay()}" },
    )
}

fun DoseLogEntity.toDomain() = DoseLog(
    reminderId, LocalDate.ofEpochDay(epochDay), minuteToTime(minuteOfDay), DoseStatus.valueOf(status),
    reminds, Instant.ofEpochMilli(updatedAtMillis),
)

fun DoseLog.toEntity() = DoseLogEntity(
    reminderId, date.toEpochDay(), time.minuteOfDay(), status.name, reminds, updatedAt.toEpochMilli(),
)
