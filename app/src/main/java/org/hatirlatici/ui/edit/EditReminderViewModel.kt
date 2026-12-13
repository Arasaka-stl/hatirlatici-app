package org.hatirlatici.ui.edit

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.hatirlatici.R
import org.hatirlatici.alarm.AlarmScheduler
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.domain.Template
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.Recurrence
import org.hatirlatici.domain.model.Reminder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class RepeatKind { DAILY, WEEKLY, EVERY_N, ONCE }

data class EditForm(
    val id: Long = 0,
    val title: String = "",
    val categoryId: Long = 0,
    val repeat: RepeatKind = RepeatKind.DAILY,
    val days: Set<DayOfWeek> = emptySet(),
    val everyN: String = "2",
    /** Empty until the user adds one: no time is pre-filled. */
    val times: List<LocalTime> = emptyList(),
    val startDate: LocalDate,
    /** Number of days the reminder runs, counting the start day; blank = no end. */
    val endDays: String = "",
    val persistentAlarm: Boolean = false,
    val dose: String = "",
    val note: String = "",
    val stock: String = "",
    val unitsPerDose: String = "1",
)

class ValidationError(@StringRes val messageRes: Int) : Exception()

class EditReminderViewModel(
    private val repo: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
    /** Reminders changed: the home-screen widgets redraw. */
    private val onChange: suspend () -> Unit = {},
) : ViewModel() {
    private val _form = MutableStateFlow(EditForm(startDate = LocalDate.now(clock)))
    val form: StateFlow<EditForm> = _form.asStateFlow()
    val categories = repo.observeCategories()
    private var original: Reminder? = null

    fun update(transform: (EditForm) -> EditForm) = _form.update(transform)

    suspend fun load(id: Long) {
        val r = repo.get(id) ?: return
        original = r
        _form.value = EditForm(
            id = r.id, title = r.title, categoryId = r.categoryId,
            repeat = when (r.recurrence) {
                Recurrence.Daily -> RepeatKind.DAILY
                Recurrence.Once -> RepeatKind.ONCE
                is Recurrence.Weekly -> RepeatKind.WEEKLY
                is Recurrence.EveryNDays -> RepeatKind.EVERY_N
            },
            days = (r.recurrence as? Recurrence.Weekly)?.days ?: emptySet(),
            everyN = ((r.recurrence as? Recurrence.EveryNDays)?.n ?: 2).toString(),
            times = r.times, startDate = r.startDate,
            endDays = r.endDate?.let { (it.toEpochDay() - r.startDate.toEpochDay() + 1).toString() } ?: "",
            persistentAlarm = r.persistentAlarm, dose = r.dose.orEmpty(), note = r.note.orEmpty(),
            stock = r.stockCount?.toString().orEmpty(), unitsPerDose = r.unitsPerDose.toString(),
        )
    }

    suspend fun applyTemplate(t: Template, title: String) {
        val cat = repo.categories().firstOrNull { it.key == t.categoryKey }
        _form.update {
            it.copy(
                title = title, categoryId = cat?.id ?: it.categoryId,
                repeat = when (t.recurrence) {
                    Recurrence.Daily -> RepeatKind.DAILY
                    Recurrence.Once -> RepeatKind.ONCE
                    is Recurrence.Weekly -> RepeatKind.WEEKLY
                    is Recurrence.EveryNDays -> RepeatKind.EVERY_N
                },
                days = (t.recurrence as? Recurrence.Weekly)?.days ?: emptySet(),
                everyN = ((t.recurrence as? Recurrence.EveryNDays)?.n ?: 2).toString(),
                times = t.times, persistentAlarm = t.persistentAlarm,
            )
        }
    }

    suspend fun ensureCategory() {
        if (_form.value.categoryId == 0L) repo.categories().firstOrNull()?.let { c -> _form.update { it.copy(categoryId = c.id) } }
    }

    suspend fun addCategory(name: String, color: Long): Long {
        val id = repo.upsertCategory(Category(name = name.trim(), colorArgb = color, icon = "label"))
        _form.update { it.copy(categoryId = id) }
        return id
    }

    fun toReminder(f: EditForm = _form.value): Reminder {
        if (f.title.isBlank()) throw ValidationError(R.string.err_title)
        val times = f.times.distinct().sorted()
        if (times.isEmpty()) throw ValidationError(R.string.err_times)
        val recurrence = when (f.repeat) {
            RepeatKind.DAILY -> Recurrence.Daily
            RepeatKind.ONCE -> Recurrence.Once
            RepeatKind.WEEKLY -> if (f.days.isEmpty()) throw ValidationError(R.string.err_days) else Recurrence.Weekly(f.days)
            RepeatKind.EVERY_N -> {
                val n = f.everyN.trim().toIntOrNull()
                if (n == null || n < 2) throw ValidationError(R.string.err_every_n)
                Recurrence.EveryNDays(n)
            }
        }
        // A one-time reminder is kept after it passes; picking a new date/time reuses it, so that must lie ahead.
        val base0 = original
        val moved = base0 == null || base0.recurrence != Recurrence.Once || base0.startDate != f.startDate || base0.times != times
        if (recurrence == Recurrence.Once && moved && times.none { f.startDate.atTime(it).isAfter(java.time.LocalDateTime.now(clock)) }) {
            throw ValidationError(R.string.err_once_past)
        }
        val endDays = f.endDays.trim().toIntOrNull()?.takeIf { it > 0 }.takeIf { recurrence != Recurrence.Once }
        val base = original
        return Reminder(
            id = f.id, title = f.title.trim(), categoryId = f.categoryId, recurrence = recurrence, times = times,
            startDate = f.startDate, endDate = endDays?.let { f.startDate.plusDays(it - 1L) },
            pausedUntil = base?.pausedUntil, pausedFrom = base?.pausedFrom, pastPauses = base?.pastPauses ?: emptyList(),
            persistentAlarm = f.persistentAlarm, dose = f.dose.trim().ifBlank { null }, note = f.note.trim().ifBlank { null },
            stockCount = f.stock.trim().toIntOrNull()?.coerceAtLeast(0),
            unitsPerDose = f.unitsPerDose.trim().toIntOrNull()?.coerceAtLeast(1) ?: 1,
            archived = base?.archived ?: false,
        )
    }

    /** Validates, stores and (re)schedules. */
    suspend fun save(): Result<Long> = runCatching {
        val r = toReminder()
        val id = repo.upsert(r)
        val saved = r.copy(id = id)
        scheduler.scheduleReminder(saved, original)
        original = saved
        _form.update { it.copy(id = id) }
        onChange()
        id
    }

    suspend fun pause(days: Int) {
        val r = original ?: return
        val today = LocalDate.now(clock)
        val updated = r.startPause(today, today.plusDays(days - 1L))
        repo.upsert(updated)
        scheduler.scheduleReminder(updated, r)
        original = updated
        onChange()
    }

    suspend fun resume() {
        val r = original ?: return
        val updated = r.endPause(LocalDate.now(clock))
        repo.upsert(updated)
        scheduler.scheduleReminder(updated, r)
        original = updated
        onChange()
    }

    suspend fun delete() {
        val r = original ?: return
        scheduler.cancelReminder(r)
        repo.delete(r.id)
        original = null
        onChange()
    }

    val isPaused: Boolean get() = original?.let { it.pausedUntil != null && !LocalDate.now(clock).isAfter(it.pausedUntil) } ?: false
    val isExisting: Boolean get() = original != null
}
