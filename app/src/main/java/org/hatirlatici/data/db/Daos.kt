package org.hatirlatici.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY id") fun observeAll(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories ORDER BY id") suspend fun all(): List<CategoryEntity>
    @Upsert suspend fun upsert(c: CategoryEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(c: List<CategoryEntity>)
    @Query("DELETE FROM categories") suspend fun deleteAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY id") fun observeAll(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders ORDER BY id") suspend fun all(): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun get(id: Long): ReminderEntity?
    @Upsert suspend fun upsert(r: ReminderEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(r: List<ReminderEntity>)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM reminders") suspend fun deleteAll()
    @Query("UPDATE reminders SET stockCount = MAX(0, stockCount + :delta) WHERE id = :id AND stockCount IS NOT NULL")
    suspend fun addStock(id: Long, delta: Int)
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs WHERE epochDay BETWEEN :from AND :to")
    fun observeRange(from: Long, to: Long): Flow<List<DoseLogEntity>>
    @Query("SELECT * FROM dose_logs WHERE reminderId = :id") suspend fun forReminder(id: Long): List<DoseLogEntity>
    @Query("SELECT * FROM dose_logs WHERE reminderId = :id") fun observeForReminder(id: Long): Flow<List<DoseLogEntity>>
    @Query("SELECT * FROM dose_logs WHERE reminderId = :id AND epochDay = :day AND minuteOfDay = :minute")
    suspend fun get(id: Long, day: Long, minute: Int): DoseLogEntity?
    @Query("SELECT * FROM dose_logs WHERE status IN ('PENDING', 'SNOOZED')") suspend fun open(): List<DoseLogEntity>
    @Query("SELECT * FROM dose_logs") suspend fun all(): List<DoseLogEntity>
    @Upsert suspend fun upsert(l: DoseLogEntity)
    @Query("DELETE FROM dose_logs WHERE reminderId = :id AND epochDay = :day AND minuteOfDay = :minute")
    suspend fun delete(id: Long, day: Long, minute: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(l: List<DoseLogEntity>)
    @Query("DELETE FROM dose_logs WHERE reminderId = :id") suspend fun deleteFor(id: Long)
    @Query("DELETE FROM dose_logs") suspend fun deleteAll()
}
