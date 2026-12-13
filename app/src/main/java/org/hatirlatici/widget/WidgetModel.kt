package org.hatirlatici.widget

import android.content.Context
import org.hatirlatici.container
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.today.TodayItem
import org.hatirlatici.domain.today.TodayPlan
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.time.LocalTime

/** How a dose is drawn on the widget timeline. */
enum class Node { DONE, NOW, LATER, MISSED }

/** Everything the four widgets show, loaded once per update. */
data class WidgetData(
    val date: LocalDate,
    val items: List<TodayItem>,
    val done: Int,
    val total: Int,
    val next: TodayItem?,
    val colors: Map<Long, Long>,
) {
    fun color(item: TodayItem): Long = colors[item.reminder.categoryId] ?: 0xFF9E9E9EL
}

object WidgetModel {
    /** The dose to act on: one already ringing, else the first one still ahead today, else any open one left. */
    fun next(items: List<TodayItem>, now: LocalTime): TodayItem? =
        items.firstOrNull { it.status == DoseStatus.PENDING || it.status == DoseStatus.SNOOZED }
            ?: items.firstOrNull { it.status == null && !it.time.isBefore(now) }
            ?: items.firstOrNull { it.status == null }

    fun node(item: TodayItem, next: TodayItem?): Node = when (item.status) {
        DoseStatus.DONE -> Node.DONE
        DoseStatus.MISSED -> Node.MISSED
        DoseStatus.PENDING, DoseStatus.SNOOZED -> Node.NOW
        null -> if (item == next) Node.NOW else Node.LATER
    }

    fun progress(done: Int, total: Int): Float = if (total == 0) 0f else done.toFloat() / total
}

/** Every placed widget redraws on each change; they share one load made within the last few seconds. */
private object WidgetDataCache {
    @Volatile var data: WidgetData? = null
    @Volatile var at: Long = 0L
    const val MAX_AGE_MS = 3_000L
}

/** Drop the shared copy: the next widget redraw reads fresh data. */
fun invalidateWidgetData() { WidgetDataCache.data = null }

suspend fun loadWidgetData(context: Context): WidgetData {
    val cached = WidgetDataCache.data
    val nowMs = android.os.SystemClock.elapsedRealtime()
    if (cached != null && nowMs - WidgetDataCache.at < WidgetDataCache.MAX_AGE_MS) return cached
    return loadWidgetDataFresh(context).also { WidgetDataCache.data = it; WidgetDataCache.at = nowMs }
}

private suspend fun loadWidgetDataFresh(context: Context): WidgetData {
    val (date, items) = loadToday(context)
    val (done, total) = TodayPlan.summary(items)
    val now = LocalTime.now(context.container.clock)
    val colors = context.container.repository.categories().associate { it.id to it.colorArgb }
    return WidgetData(date, items, done, total, WidgetModel.next(items, now), colors)
}

/** Up to [n] doses to list: starting one before the next dose, so the last finished one stays in view. */
fun WidgetModel.window(items: List<TodayItem>, next: TodayItem?, n: Int): List<TodayItem> {
    if (items.size <= n) return items
    val at = next?.let { items.indexOf(it) } ?: return items.takeLast(n)
    val start = (at - 1).coerceIn(0, items.size - n)
    return items.subList(start, start + n)
}

/** [WidgetData] that follows the database: a new value after every dose or reminder change. */
fun widgetDataFlow(context: Context): kotlinx.coroutines.flow.Flow<WidgetData> {
    val c = context.container
    val date = LocalDate.now(c.clock)
    return kotlinx.coroutines.flow.combine(
        c.repository.observeReminders(), c.repository.observeCategories(), c.repository.observeLogs(date, date),
    ) { reminders, categories, logs ->
        val items = TodayPlan.build(reminders, logs, date)
        val (done, total) = TodayPlan.summary(items)
        WidgetData(
            date, items, done, total, WidgetModel.next(items, LocalTime.now(c.clock)),
            categories.associate { it.id to it.colorArgb },
        )
    }.onEach { WidgetDataCache.data = it; WidgetDataCache.at = android.os.SystemClock.elapsedRealtime() }
}
