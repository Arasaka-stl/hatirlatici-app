package org.hatirlatici.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.hatirlatici.alarm.AlarmScheduler
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.schedule.RecurrenceRules
import org.hatirlatici.domain.stats.Streaks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

data class ReminderRow(val reminder: Reminder, val category: Category?, val streak: Int, val paused: Boolean)

data class RemindersUi(
    val active: Map<Category?, List<ReminderRow>> = emptyMap(),
    val paused: List<ReminderRow> = emptyList(),
    val finished: List<ReminderRow> = emptyList(),
    /** False until the database answered (so an empty screen isn't shown for a moment). */
    val loaded: Boolean = false,
) {
    val isEmpty: Boolean get() = active.isEmpty() && paused.isEmpty() && finished.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class RemindersViewModel(
    private val repo: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
    private val onChange: suspend () -> Unit = {},
) : ViewModel() {
    val ui: StateFlow<RemindersUi> = combine(
        repo.observeReminders(), repo.observeCategories(), repo.observeLogs(LocalDate.MIN.plusDays(1), LocalDate.MAX.minusDays(1)),
    ) { reminders, categories, logs ->
        val now = LocalDateTime.now(clock)
        val today = now.toLocalDate()
        val catById = categories.associateBy { it.id }
        val logsById = logs.groupBy { it.reminderId }
        val rows = reminders.map { r ->
            ReminderRow(r, catById[r.categoryId], Streaks.current(r, logsById[r.id].orEmpty(), now),
                RecurrenceRules.isPausedOn(r, today))
        }
        val finished = rows.filter { RecurrenceRules.isFinished(it.reminder, today) }
        val paused = rows.filter { it.paused && it !in finished }
        val active = (rows - finished.toSet() - paused.toSet())
        RemindersUi(active.groupBy { it.category }, paused, finished, loaded = true)
    }.flowOn(kotlinx.coroutines.Dispatchers.Default) // streaks walk the whole history: keep it off the UI thread
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemindersUi())

    /** Switch off = pause from today indefinitely; switch on = resume. */
    fun setEnabled(r: Reminder, enabled: Boolean) = viewModelScope.launch {
        val today = LocalDate.now(clock)
        val updated = if (enabled) r.endPause(today) else r.startPause(today, LocalDate.MAX)
        repo.upsert(updated)
        scheduler.scheduleReminder(updated, r)
        onChange()
    }
}
