package org.hatirlatici.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CategoryEntity::class, ReminderEntity::class, DoseLogEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categories(): CategoryDao
    abstract fun reminders(): ReminderDao
    abstract fun logs(): DoseLogDao

    companion object {
        const val VITAMIN_COLOR = 0xFFFB8C00L

        /** Seeded categories: (key, name, ARGB colour, material icon name). */
        val SEED = listOf(
            listOf("medication", "İlaç", 0xFFE53935L, "medication"),
            listOf("vitamin", "Vitamin", VITAMIN_COLOR, "pill"),
            listOf("sport", "Spor", 0xFF43A047L, "fitness_center"),
            listOf("other", "Diğer", 0xFF1E88E5L, "notifications"),
        )

        private val seedCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                SEED.forEach { (key, name, color, icon) ->
                    db.execSQL(
                        "INSERT INTO categories (name, colorArgb, icon, `key`) VALUES (?, ?, ?, ?)",
                        arrayOf(name, color, icon, key),
                    )
                }
            }
        }

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN pastPauses TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Adds the seeded orange "Vitamin" category. If the user already made one named Vitamin (or "Vitamen"),
         * that one becomes the seeded category (keeps its reminders) instead of getting a duplicate.
         */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE categories SET `key` = 'vitamin', colorArgb = ? WHERE id = (SELECT MIN(id) FROM categories " +
                        "WHERE `key` IS NULL AND LOWER(TRIM(name)) IN ('vitamin', 'vitamen', 'vitaminler'))",
                    arrayOf(VITAMIN_COLOR),
                )
                db.execSQL(
                    "INSERT INTO categories (name, colorArgb, icon, `key`) SELECT 'Vitamin', ?, 'pill', 'vitamin' " +
                        "WHERE NOT EXISTS (SELECT 1 FROM categories WHERE `key` = 'vitamin')",
                    arrayOf(VITAMIN_COLOR),
                )
            }
        }

        fun build(context: Context, inMemory: Boolean = false): AppDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries()
            } else {
                Room.databaseBuilder(context, AppDatabase::class.java, "hatirlatici.db")
            }
            return builder.addCallback(seedCallback).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        }
    }
}
