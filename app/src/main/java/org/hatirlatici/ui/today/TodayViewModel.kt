package org.hatirlatici.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.hatirlatici.alarm.DoseEngine
import org.hatirlatici.data.ReminderRepository
import org.hatirlatici.data.SettingsStore
import org.hatirlatici.domain.model.Category
import org.hatirlatici.domain.stock.StockRules
import org.hatirlatici.domain.today.TodayItem
import org.hatirlatici.domain.today.TodayPlan
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class TodayRow(val item: TodayItem, val category: Category?, val stockDaysLeft: Int?)

data class TodayUi(val date: LocalDate, val rows: List<TodayRow> = emptyList(), val done: Int = 0, val total: Int = 0)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val repo: ReminderRepository,
    private val settings: SettingsStore,
    private val engine: DoseEngine,
    private val clock: Clock,
) : ViewModel() {
    private val date = MutableStateFlow(LocalDate.now(clock))

    val ui: StateFlow<TodayUi> = date.flatMapLatest { d ->
        combine(repo.observeReminders(), repo.observeCategories(), repo.observeLogs(d, d), settings.settings) { rs, cats, logs, s ->
            val items = TodayPlan.build(rs, logs, d)
            val catById = cats.associateBy { it.id }
            val rows = items.map { i ->
                TodayRow(i, catById[i.reminder.categoryId], StockRules.daysLeft(i.reminder)?.takeIf { StockRules.shouldWarn(i.reminder, s) })
            }
            val (done, total) = TodayPlan.summary(items)
            TodayUi(d, rows, done, total)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUi(LocalDate.now(clock)))

    /** Call when the screen resumes, so the list follows the calendar day. */
    fun refreshDate() { date.value = LocalDate.now(clock) }

    fun markDone(item: TodayItem) = viewModelScope.launch {
        engine.done(item.reminder.id, item.minuteOfDay, date.value.toEpochDay())
    }

    fun undoDone(item: TodayItem) = viewModelScope.launch {
        engine.undoDone(item.reminder.id, item.minuteOfDay, date.value.toEpochDay())
    }

    suspend fun markDoneNow(item: TodayItem) = engine.done(item.reminder.id, item.minuteOfDay, date.value.toEpochDay())
}
