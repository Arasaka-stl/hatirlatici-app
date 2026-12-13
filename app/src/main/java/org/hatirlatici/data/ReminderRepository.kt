package org.hatirlatici.data

import androidx.room.withTransaction
import org.hatirlatici.data.backup.BackupData
import org.hatirlatici.data.db.AppDatabase
import org.hatirlatici.data.db.toDomain
import org.hatirlatici.data.db.toEntity
import org.hatirlatici.domain.dose.DoseTransition
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

class ReminderRepository(private val db: AppDatabase, private val clock: Clock) {
    fun observeReminders(): Flow<List<Reminder>> = db.reminders().observeAll().map { l -> l.map { it.toDomain() } }
    fun observeCategories(): Flow<List<Category>> = db.categories().observeAll().map { l -> l.map { it.toDomain() } }
    suspend fun categories(): List<Category> = db.categories().all().map { it.toDomain() }

    suspend fun get(id: Long): Reminder? = db.reminders().get(id)?.toDomain()
    suspend fun allReminders(): List<Reminder> = db.reminders().all().map { it.toDomain() }

    /** Reminders that may still fire: not archived and not past their end date. */
    suspend fun activeReminders(): List<Reminder> {
        val today = LocalDate.now(clock)
        return allReminders().filter { !RecurrenceRules.isFinished(it, today) }
    }

    suspend fun upsert(r: Reminder): Long {
        val id = db.reminders().upsert(r.toEntity())
        return if (r.id != 0L) r.id else id
    }

    suspend fun delete(id: Long) = db.withTransaction {
        db.logs().deleteFor(id)
        db.reminders().delete(id)
    }

    suspend fun upsertCategory(c: Category): Long {
        val id = db.categories().upsert(c.toEntity())
        return if (c.id != 0L) c.id else id
    }

    fun observeLogs(from: LocalDate, to: LocalDate): Flow<List<DoseLog>> =
        db.logs().observeRange(from.toEpochDay(), to.toEpochDay()).map { l -> l.map { it.toDomain() } }

    fun observeLogsFor(reminderId: Long): Flow<List<DoseLog>> =
        db.logs().observeForReminder(reminderId).map { l -> l.map { it.toDomain() } }

    suspend fun logsFor(reminderId: Long): List<DoseLog> = db.logs().forReminder(reminderId).map { it.toDomain() }

    suspend fun log(reminderId: Long, date: LocalDate, time: LocalTime): DoseLog? =
        db.logs().get(reminderId, date.toEpochDay(), time.hour * 60 + time.minute)?.toDomain()

    suspend fun openLogs(): List<DoseLog> = db.logs().open().map { it.toDomain() }

    suspend fun saveTransition(t: DoseTransition) = db.withTransaction {
        if (t.clear) db.logs().delete(t.log.reminderId, t.log.date.toEpochDay(), t.log.time.hour * 60 + t.log.time.minute)
        else db.logs().upsert(t.log.toEntity())
        if (t.stockDelta != 0) db.reminders().addStock(t.log.reminderId, t.stockDelta)
    }

    suspend fun exportAll(): BackupData = BackupData(
        categories = db.categories().all().map { it.toDomain() },
        reminders = db.reminders().all().map { it.toDomain() },
        logs = db.logs().all().map { it.toDomain() },
    )

    suspend fun replaceAll(b: BackupData) = db.withTransaction {
        db.logs().deleteAll()
        db.reminders().deleteAll()
        db.categories().deleteAll()
        db.categories().insertAll(b.categories.map { it.toEntity() })
        db.reminders().insertAll(b.reminders.map { it.toEntity() })
        db.logs().insertAll(b.logs.map { it.toEntity() })
    }
}
