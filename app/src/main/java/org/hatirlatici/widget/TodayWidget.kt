package org.hatirlatici.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import org.hatirlatici.container
import org.hatirlatici.domain.today.TodayItem
import org.hatirlatici.domain.today.TodayPlan
import kotlinx.coroutines.flow.first
import java.time.LocalDate

object WidgetKeys {
    val reminderId = ActionParameters.Key<Long>("reminderId")
    val minute = ActionParameters.Key<Int>("minute")
    val epochDay = ActionParameters.Key<Long>("epochDay")
}

/** Loads today's items; also used by tests. */
suspend fun loadToday(context: Context): Pair<LocalDate, List<TodayItem>> {
    val c = context.container
    val date = LocalDate.now(c.clock)
    val logs = c.repository.observeLogs(date, date).first()
    return date to TodayPlan.build(c.repository.allReminders(), logs, date)
}

/** Same path as the notification's "Yaptım" button. Returns false if parameters are missing. */
suspend fun markDoneFromWidget(context: Context, parameters: ActionParameters): Boolean {
    val id = parameters[WidgetKeys.reminderId] ?: return false
    val minute = parameters[WidgetKeys.minute] ?: return false
    val day = parameters[WidgetKeys.epochDay] ?: return false
    context.container.engine.done(id, minute, day)
    return true
}

/** Undo "Yaptım" from the widget. Returns false if parameters are missing. */
suspend fun undoDoneFromWidget(context: Context, parameters: ActionParameters): Boolean {
    val id = parameters[WidgetKeys.reminderId] ?: return false
    val minute = parameters[WidgetKeys.minute] ?: return false
    val day = parameters[WidgetKeys.epochDay] ?: return false
    context.container.engine.undoDone(id, minute, day)
    return true
}

class UndoDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (undoDoneFromWidget(context, parameters)) refreshWidgets(context)
    }
}

class MarkDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (markDoneFromWidget(context, parameters)) refreshWidgets(context)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class RingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RingWidget()
}

class NextWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextWidget()
}

class DayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayWidget()
}

class ColumnWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ColumnWidget()
}

class ColumnWidgetSmallReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ColumnWidgetSmall()
}

/** Redraws every placed widget; called whenever a dose or reminder changes. */
suspend fun refreshWidgets(context: Context) {
    invalidateWidgetData()
    runCatching { RingWidget().updateAll(context) }
    runCatching { NextWidget().updateAll(context) }
    runCatching { TodayWidget().updateAll(context) }
    runCatching { DayWidget().updateAll(context) }
    runCatching { ColumnWidget().updateAll(context) }
    runCatching { ColumnWidgetSmall().updateAll(context) }
}
