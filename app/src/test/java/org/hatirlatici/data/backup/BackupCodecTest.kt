package org.hatirlatici.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.DoseLog
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.settings.SettingsViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class BackupCodecTest {
    @get:Rule val tmp = TemporaryFolder()

    private val sample = BackupData(
        categories = listOf(Category(1, "İlaç", 0xFFE53935L, "medication", "medication"), Category(4, "Su", 0xFF1E88E5L, "label")),
        reminders = listOf(
            Reminder(
                id = 7, title = "Kalsiyum", categoryId = 1, recurrence = Recurrence.Weekly(setOf(DayOfWeek.MONDAY)),
                times = listOf(LocalTime.of(9, 0), LocalTime.of(21, 30)), startDate = LocalDate.of(2026, 12, 1),
                endDate = LocalDate.of(2026, 12, 31), pausedUntil = LocalDate.of(2026, 12, 10), persistentAlarm = true,
                dose = "1 tablet", note = "tok karnına", stockCount = 12, unitsPerDose = 2, pausedFrom = LocalDate.of(2026, 12, 9),
            ),
        ),
        logs = listOf(DoseLog(7, LocalDate.of(2026, 12, 7), LocalTime.of(9, 0), DoseStatus.DONE, 1, Instant.ofEpochMilli(123_000))),
    )

    @Test fun roundTrip_preservesEverything() {
        assertEquals(sample, BackupCodec.decode(BackupCodec.encode(sample)).getOrThrow())
    }

    @Test fun decode_rejectsGarbage() {
        val e = BackupCodec.decode("not json").exceptionOrNull()
        assertTrue(e is BackupFormatException && !e.newerVersion)
        assertTrue(BackupCodec.decode("""{"foo":1}""").isFailure)
    }

    @Test fun decode_rejectsNewerVersion() {
        val text = BackupCodec.encode(sample).replace("\"version\": 1", "\"version\": 99")
        val e = BackupCodec.decode(text).exceptionOrNull()
        assertTrue(e is BackupFormatException && e.newerVersion)
    }

    @Test fun restore_replacesData_andReschedulesAlarms() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = SettingsViewModel(d.settings, d.repo, d.scheduler, d.engine)
        val old = d.reminder(LocalTime.of(7, 0))
        d.scheduler.scheduleReminder(old.copy(id = d.repo.upsert(old)))
        val restored = sample.copy(reminders = sample.reminders.map { it.copy(pausedFrom = null, pausedUntil = null, endDate = null) })
        vm.restore(BackupCodec.encode(restored)).getOrThrow()
        assertEquals(listOf(7L), d.repo.allReminders().map { it.id })
        assertEquals(2, d.fireAlarmCount())
        d.close()
    }

    @Test fun changeQuietHours_persists() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        d.settings.update { it.copy(quietStart = LocalTime.of(22, 30), quietEnd = LocalTime.of(6, 30)) }
        assertEquals(LocalTime.of(22, 30), d.settings.current().quietStart)
        d.close()
    }
}
