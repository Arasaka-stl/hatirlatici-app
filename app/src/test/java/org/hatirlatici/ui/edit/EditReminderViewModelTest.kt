package org.hatirlatici.ui.edit

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hatirlatici.R
import org.hatirlatici.domain.Templates
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.testing.TestDeps
import org.hatirlatici.ui.reminders.RecurrenceText
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class EditReminderViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun err(block: () -> Unit): Int = try { block(); -1 } catch (e: ValidationError) { e.messageRes }

    @Test fun validation() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        assertEquals(R.string.err_title, err { vm.toReminder(vm.form.value.copy(title = " ")) })
        assertEquals(R.string.err_days, err { vm.toReminder(vm.form.value.copy(title = "x", repeat = RepeatKind.WEEKLY, times = listOf(LocalTime.of(9, 0)))) })
        assertEquals(R.string.err_times, err { vm.toReminder(vm.form.value.copy(title = "x", times = emptyList())) })
        assertEquals(R.string.err_every_n, err { vm.toReminder(vm.form.value.copy(title = "x", repeat = RepeatKind.EVERY_N, everyN = "1", times = listOf(LocalTime.of(9, 0)))) })
        d.close()
    }

    @Test fun save_deduplicatesSortsTimes_andSchedulesAlarms() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Spor", times = listOf(LocalTime.of(21, 0), LocalTime.of(9, 0), LocalTime.of(21, 0))) }
        val id = vm.save().getOrThrow()
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), d.repo.get(id)!!.times)
        assertEquals(2, d.fireAlarmCount())
        d.close()
    }

    @Test fun endDateInDays_7_setsStartPlus6() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        val r = vm.toReminder(vm.form.value.copy(title = "Kür ilacı", endDays = "7", times = listOf(LocalTime.of(9, 0))))
        assertEquals(d.today.plusDays(6), r.endDate)
        assertNull(vm.toReminder(vm.form.value.copy(title = "x", endDays = "", times = listOf(LocalTime.of(9, 0)))).endDate)
        d.close()
    }

    @Test fun fromTemplate_prefillsFields() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.applyTemplate(Templates.all.first { it.categoryKey == "sport" }, "Spor")
        val f = vm.form.value
        assertEquals(RepeatKind.WEEKLY, f.repeat)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), f.days)
        assertEquals(listOf(LocalTime.of(18, 0)), f.times)
        assertEquals(d.repo.categories().first { it.key == "sport" }.id, f.categoryId)
        d.close()
    }

    @Test fun vitaminTemplate_picksTheOrangeVitaminCategory() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.applyTemplate(Templates.all.first { it.categoryKey == "vitamin" }, "Vitamin")
        assertEquals(d.repo.categories().first { it.key == "vitamin" }.id, vm.form.value.categoryId)
        d.close()
    }

    @Test fun pause_cancelsAndReschedulesAfter_resumeRestores() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Kalsiyum", times = listOf(LocalTime.of(9, 0))) }
        val id = vm.save().getOrThrow()
        vm.pause(3)
        val r = d.repo.get(id)!!
        assertEquals(d.today, r.pausedFrom)
        assertEquals(d.today.plusDays(2), r.pausedUntil)
        assertTrue(vm.isPaused)
        vm.resume()
        assertNull(d.repo.get(id)!!.pausedUntil)
        d.close()
    }

    @Test fun resume_keepsPastPausedDaysPaused() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Kalsiyum", times = listOf(LocalTime.of(9, 0))) }
        val id = vm.save().getOrThrow()
        vm.pause(5)
        d.clock.now = d.today.plusDays(3).atTime(8, 0)
        vm.resume()
        val r = d.repo.get(id)!!
        assertNull(r.pausedUntil)
        assertEquals(listOf(d.today..d.today.plusDays(2)), r.pastPauses)
        assertTrue(org.hatirlatici.domain.schedule.RecurrenceRules.isPausedOn(r, d.today.plusDays(1)))
        assertTrue(!org.hatirlatici.domain.schedule.RecurrenceRules.isPausedOn(r, d.today.plusDays(3)))
        d.close()
    }

    @Test fun delete_removesReminderAndAlarms() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Kalsiyum", times = listOf(LocalTime.of(9, 0))) }
        val id = vm.save().getOrThrow()
        vm.delete()
        assertNull(d.repo.get(id))
        assertEquals(0, d.fireAlarmCount())
        d.close()
    }

    @Test fun summary_turkishStrings() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val res = ApplicationProvider.getApplicationContext<Application>().resources
        val base = d.reminder(LocalTime.of(9, 0), LocalTime.of(21, 0))
        assertEquals("Her gün 09:00, 21:00", RecurrenceText.summary(res, base))
        assertEquals("Pzt, Çrş 18:00", RecurrenceText.summary(res, base.copy(
            recurrence = Recurrence.Weekly(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY)), times = listOf(LocalTime.of(18, 0)))))
        assertEquals("3 günde bir 09:00", RecurrenceText.summary(res, base.copy(recurrence = Recurrence.EveryNDays(3), times = listOf(LocalTime.of(9, 0)))))
        d.close()
    }

    @Test fun newReminder_hasNoPrefilledTime() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        assertTrue(vm.form.value.times.isEmpty())
        d.close()
    }

    @Test fun once_savesOneTimeReminder_andRefusesATimeAlreadyPast() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        val now = java.time.LocalDateTime.now(d.clock)
        val past = vm.form.value.copy(title = "Fatura", repeat = RepeatKind.ONCE, times = listOf(now.toLocalTime().minusMinutes(1).withSecond(0).withNano(0)))
        if (now.toLocalTime() > LocalTime.of(0, 1)) assertEquals(R.string.err_once_past, err { vm.toReminder(past) })
        val tomorrow = vm.form.value.copy(
            title = "Fatura", repeat = RepeatKind.ONCE, startDate = d.today.plusDays(1), times = listOf(LocalTime.of(10, 0)), endDays = "5",
        )
        val r = vm.toReminder(tomorrow)
        assertEquals(Recurrence.Once, r.recurrence)
        assertNull(r.endDate)
        val res = ApplicationProvider.getApplicationContext<Application>().resources
        assertTrue(RecurrenceText.summary(res, r).startsWith("Bir kez · "))
        d.close()
    }

    @Test fun once_roundTripsThroughStorage() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Fatura", repeat = RepeatKind.ONCE, startDate = d.today.plusDays(1), times = listOf(LocalTime.of(10, 0)), note = "Elektrik") }
        val id = vm.save().getOrThrow()
        val r = d.repo.get(id)!!
        assertEquals(Recurrence.Once, r.recurrence)
        assertEquals("Elektrik", r.note)
        val vm2 = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm2.load(id)
        assertEquals(RepeatKind.ONCE, vm2.form.value.repeat)
        d.close()
    }

    @Test fun once_isKeptAfterItPasses_andCanBeReusedWithANewDate() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm.ensureCategory()
        vm.update { it.copy(title = "Fatura", repeat = RepeatKind.ONCE, startDate = d.today.plusDays(1), times = listOf(LocalTime.of(10, 0))) }
        val id = vm.save().getOrThrow()
        assertEquals(1, d.fireAlarmCount())
        // Two days later it has passed: still there, just finished.
        d.clock.now = d.today.plusDays(3).atTime(8, 0)
        val passed = d.repo.get(id)!!
        assertTrue(org.hatirlatici.domain.schedule.RecurrenceRules.isFinished(passed, d.today.plusDays(3)))
        val vm2 = EditReminderViewModel(d.repo, d.scheduler, d.clock)
        vm2.load(id)
        // Moving it to a day that is also past is refused; a new future date reuses it.
        vm2.update { it.copy(startDate = d.today.plusDays(2)) }
        assertEquals(R.string.err_once_past, (vm2.save().exceptionOrNull() as ValidationError).messageRes)
        vm2.update { it.copy(startDate = d.today.plusDays(5)) }
        vm2.save().getOrThrow()
        val reused = d.repo.get(id)!!
        assertEquals(d.today.plusDays(5), reused.startDate)
        assertTrue(!org.hatirlatici.domain.schedule.RecurrenceRules.isFinished(reused, d.today.plusDays(3)))
        assertEquals(1, d.fireAlarmCount())
        d.close()
    }

    @Test fun saveAndDelete_tellTheWidgetsToRedraw() = runTest {
        val d = TestDeps(backgroundScope, tmp.root)
        var changes = 0
        val vm = EditReminderViewModel(d.repo, d.scheduler, d.clock) { changes++ }
        vm.ensureCategory()
        vm.update { it.copy(title = "Kalsiyum", times = listOf(LocalTime.of(9, 0))) }
        vm.save().getOrThrow()
        assertEquals(1, changes)
        vm.pause(2); vm.resume(); vm.delete()
        assertEquals(4, changes)
        d.close()
    }
}
