package org.hatirlatici.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
    val icon: String,
    val key: String?,
)

@Entity(tableName = "reminders", indices = [Index("categoryId")])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val categoryId: Long,
    /** DAILY, WEEKLY or EVERY_N. */
    val recType: String,
    /** Bit (dayOfWeek.value - 1) set for each weekly day. */
    val recDays: Int,
    val recN: Int,
    /** Comma-joined HH:mm, sorted. */
    val times: String,
    val startEpochDay: Long,
    val endEpochDay: Long?,
    val pausedFromEpochDay: Long?,
    val pausedUntilEpochDay: Long?,
    val persistentAlarm: Boolean,
    val dose: String?,
    val note: String?,
    val stockCount: Int?,
    val unitsPerDose: Int,
    val archived: Boolean,
    /** Ended pause windows "fromEpochDay:untilEpochDay;..." (DB v2). */
    @androidx.room.ColumnInfo(defaultValue = "''") val pastPauses: String = "",
)

@Entity(tableName = "dose_logs", primaryKeys = ["reminderId", "epochDay", "minuteOfDay"])
data class DoseLogEntity(
    val reminderId: Long,
    val epochDay: Long,
    val minuteOfDay: Int,
    val status: String,
    val reminds: Int,
    val updatedAtMillis: Long,
)
