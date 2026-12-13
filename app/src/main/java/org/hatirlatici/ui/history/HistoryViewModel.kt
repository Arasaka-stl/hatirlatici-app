package org.hatirlatici.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.hatirlatici.alarm.DoseEngine
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.domain.stats.DayStatus
import org.hatirlatici.domain.stats.Streaks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

data class HistoryUi(
    val reminders: List<Reminder> = emptyList(),
    val selected: Reminder? = null,
    val month: YearMonth,
    val days: Map<LocalDate, DayStatus> = emptyMap(),
    val streak: Int = 0,
    val monthPercent: Int? = null,
)

fun lateDoneAllowed(date: LocalDate, today: LocalDate): Boolean =
    !date.isAfter(today) && !date.isBefore(today.minusDays(2))

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repo: ReminderRepository,
    private val engine: DoseEngine,
    private val clock: Clock,
) : ViewModel() {
    val selectedId = MutableStateFlow<Long?>(null)
    val month = MutableStateFlow(YearMonth.now(clock))

    val ui: StateFlow<HistoryUi> = combine(repo.observeReminders(), selectedId, month) { rs, id, m -> Triple(rs, id, m) }
        .flatMapLatest { (rs, id, m) ->
            val sel = rs.firstOrNull { it.id == id } ?: rs.firstOrNull()
            if (sel == null) flowOf(HistoryUi(rs, null, m))
            else combine(repo.observeLogsFor(sel.id), flowOf(Unit)) { logs, _ ->
                val now = LocalDateTime.now(clock)
                val days = (1..m.lengthOfMonth()).map { m.atDay(it) }.associateWith { Streaks.dayStatus(sel, it, logs, now) }
                HistoryUi(rs, sel, m, days, Streaks.current(sel, logs, now), Streaks.monthPercent(sel, m, logs, now))
            }
        }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi(month = YearMonth.now(clock)))

    fun select(id: Long) { selectedId.value = id }
    fun shiftMonth(delta: Long) { month.value = month.value.plusMonths(delta) }

    /** Marks every not-yet-done slot of [date] as done (only within the last 2 days). */
    suspend fun markLateDone(r: Reminder, date: LocalDate) {
        val today = LocalDate.now(clock)
        if (!lateDoneAllowed(date, today)) return
        for (slot in r.times) {
            val log = repo.log(r.id, date, slot)
            if (log?.status != DoseStatus.DONE) engine.done(r.id, slot.hour * 60 + slot.minute, date.toEpochDay())
        }
    }
}
