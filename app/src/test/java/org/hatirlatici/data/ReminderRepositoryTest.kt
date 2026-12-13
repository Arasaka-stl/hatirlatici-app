package org.hatirlatici.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.data.db.AppDatabase
import org.hatirlatici.domain.dose.DoseAction
import org.hatirlatici.domain.dose.DoseTransition
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ReminderRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ReminderRepository
    private val clock = Clock.fixed(Instant.parse("2026-12-08T06:00:00Z"), ZoneId.of("Europe/Istanbul"))
    private val today = LocalDate.of(2026, 12, 8)

    @Before fun setUp() {
        db = AppDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        repo = ReminderRepository(db, clock)
    }

    @After fun tearDown() = db.close()

    private fun reminder() = Reminder(
        title = "Kalsiyum", categoryId = 1,
        recurrence = Recurrence.Weekly(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
        times = listOf(LocalTime.of(9, 0), LocalTime.of(21, 30)),
        startDate = today, endDate = null, pausedUntil = null, persistentAlarm = true,
        dose = "1 tablet", note = null, stockCount = 1, unitsPerDose = 2,
    )

    @Test fun seed_createsFourCategories_withOrangeVitamin() = runTest {
        val cats = repo.categories()
        assertEquals(listOf("medication", "vitamin", "sport", "other"), cats.map { it.key })
        assertEquals("İlaç", cats[0].name)
        assertEquals("Vitamin", cats[1].name)
        assertEquals(0xFFFB8C00L, cats[1].colorArgb)
    }

    @Test fun migration2to3_adoptsTheUsersVitaminCategory() = runTest {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("DELETE FROM categories WHERE `key` = 'vitamin'")
        sql.execSQL("INSERT INTO categories (name, colorArgb, icon, `key`) VALUES ('Vitamin', 4278190335, 'x', NULL)")
        val userId = repo.categories().single { it.name == "Vitamin" }.id
        AppDatabase.MIGRATION_2_3.migrate(sql)
        val vit = repo.categories().filter { it.name.equals("vitamin", true) }
        assertEquals(1, vit.size)
        assertEquals(userId, vit[0].id)
        assertEquals("vitamin", vit[0].key)
        assertEquals(0xFFFB8C00L, vit[0].colorArgb)
    }

    @Test fun migration2to3_insertsVitaminWhenMissing() = runTest {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("DELETE FROM categories WHERE `key` = 'vitamin'")
        AppDatabase.MIGRATION_2_3.migrate(sql)
        AppDatabase.MIGRATION_2_3.migrate(sql) // running twice adds nothing
        assertEquals(1, repo.categories().count { it.key == "vitamin" })
    }

    @Test fun upsertThenObserve_roundTripsAllFields() = runTest {
        val id = repo.upsert(reminder())
        assertEquals(reminder().copy(id = id), repo.observeReminders().first().single())
        val withEnd = reminder().copy(id = id, recurrence = Recurrence.EveryNDays(3), endDate = today.plusDays(6),
            pausedFrom = today, pausedUntil = LocalDate.MAX, note = "tok karnına", stockCount = null)
        assertEquals(id, repo.upsert(withEnd))
        assertEquals(withEnd, repo.get(id))
    }

    @Test fun delete_removesLogs() = runTest {
        val id = repo.upsert(reminder())
        repo.saveTransition(DoseTransition(log(id, DoseStatus.DONE), DoseAction.None, 0))
        repo.delete(id)
        assertNull(repo.get(id))
        assertEquals(emptyList<DoseLog>(), repo.logsFor(id))
    }

    @Test fun saveTransition_decrementsStock_notBelowZero() = runTest {
        val id = repo.upsert(reminder())
        repo.saveTransition(DoseTransition(log(id, DoseStatus.DONE), DoseAction.None, -2))
        assertEquals(0, repo.get(id)!!.stockCount)
        assertEquals(DoseStatus.DONE, repo.log(id, today, LocalTime.of(9, 0))!!.status)
    }

    @Test fun openLogs_returnsPendingAndSnoozedOnly() = runTest {
        val id = repo.upsert(reminder())
        repo.saveTransition(DoseTransition(log(id, DoseStatus.PENDING), DoseAction.None, 0))
        repo.saveTransition(DoseTransition(log(id, DoseStatus.SNOOZED, today.minusDays(1)), DoseAction.None, 0))
        repo.saveTransition(DoseTransition(log(id, DoseStatus.DONE, today.minusDays(2)), DoseAction.None, 0))
        repo.saveTransition(DoseTransition(log(id, DoseStatus.MISSED, today.minusDays(3)), DoseAction.None, 0))
        assertEquals(setOf(DoseStatus.PENDING, DoseStatus.SNOOZED), repo.openLogs().map { it.status }.toSet())
    }

    @Test fun activeReminders_excludesArchivedAndFinished() = runTest {
        repo.upsert(reminder())
        repo.upsert(reminder().copy(archived = true))
        repo.upsert(reminder().copy(startDate = today.minusDays(10), endDate = today.minusDays(1)))
        assertEquals(1, repo.activeReminders().size)
    }

    @Test fun exportThenReplaceAll_roundTrips() = runTest {
        val id = repo.upsert(reminder())
        repo.saveTransition(DoseTransition(log(id, DoseStatus.DONE), DoseAction.None, 0))
        val backup = repo.exportAll()
        repo.delete(id)
        repo.replaceAll(backup)
        assertEquals(backup, repo.exportAll())
    }

    private fun log(id: Long, status: DoseStatus, date: LocalDate = today) =
        DoseLog(id, date, LocalTime.of(9, 0), status, 0, Instant.ofEpochMilli(1_000))
}
