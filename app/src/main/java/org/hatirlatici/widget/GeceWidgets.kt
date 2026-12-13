package org.hatirlatici.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import org.hatirlatici.R
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.domain.today.TodayItem
import org.hatirlatici.ui.MainActivity
import org.hatirlatici.ui.reminders.RecurrenceText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Gece palette, as in ui/theme (widgets can't read the Compose theme).
private val Orange = Color(0xFFFF8A1F)
private val Ink = Color(0xFF0B0B0C)
private val TextC = Color(0xFFF4F4F5)
private val Muted = Color(0xFFA1A1AA)
private val Line = Color(0xFF2A2A30)

private fun style(size: TextUnit, color: Color = TextC, bold: Boolean = false, medium: Boolean = false, strike: Boolean = false) = TextStyle(
    color = ColorProvider(color), fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else if (medium) FontWeight.Medium else FontWeight.Normal,
    textDecoration = if (strike) TextDecoration.LineThrough else null,
)

/** The progress ring as a bitmap: Glance has no determinate circular indicator. */
fun ringBitmap(context: Context, size: Dp, stroke: Dp, fraction: Float): Bitmap {
    val d = context.resources.displayMetrics.density
    val px = (size.value * d).toInt().coerceAtLeast(1)
    val sw = stroke.value * d
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
    val r = RectF(sw / 2, sw / 2, px - sw / 2, px - sw / 2)
    p.color = 0xFF3A3A42.toInt()
    c.drawArc(r, 0f, 360f, false, p)
    if (fraction > 0f) {
        p.color = 0xFFFF8A1F.toInt()
        c.drawArc(r, -90f, 360f * fraction.coerceAtMost(1f), false, p)
    }
    return bmp
}

private fun openApp(): Action = actionStartActivity<MainActivity>()

private fun openAdd(context: Context): Action = actionStartActivity(
    Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_ADD, true).setAction("open_add"),
)

private fun doneAction(item: TodayItem, date: LocalDate): Action = actionRunCallback<MarkDoneAction>(
    actionParametersOf(
        WidgetKeys.reminderId to item.reminder.id,
        WidgetKeys.minute to item.minuteOfDay,
        WidgetKeys.epochDay to date.toEpochDay(),
    ),
)

private fun undoAction(item: TodayItem, date: LocalDate): Action = actionRunCallback<UndoDoneAction>(
    actionParametersOf(
        WidgetKeys.reminderId to item.reminder.id,
        WidgetKeys.minute to item.minuteOfDay,
        WidgetKeys.epochDay to date.toEpochDay(),
    ),
)

@Composable
private fun UndoButton(action: Action, size: Dp = 28.dp) {
    Image(ImageProvider(R.drawable.widget_undo), null, GlanceModifier.size(size).clickable(action))
}

/**
 * Today's data, kept live while the widget is on screen. A tap on Yaptım / Geri al runs while the widget's
 * session is still open; Glance then only recomposes (it doesn't call provideGlance again), so data read once
 * up front would stay stale. Following the database keeps the buttons in step.
 */
@Composable
private fun liveWidgetData(context: Context, first: WidgetData): WidgetData {
    val flow = remember { widgetDataFlow(context) }
    val d by flow.collectAsState(first)
    return d
}

@Composable
private fun Ring(bitmap: Bitmap, size: Dp, label: String, textSize: TextUnit) {
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(ImageProvider(bitmap), null, GlanceModifier.fillMaxSize())
        Text(label, style = style(textSize, bold = true))
    }
}

@Composable
private fun Dot(argb: Long, size: Dp = 8.dp) {
    Image(ImageProvider(R.drawable.widget_dot), null, GlanceModifier.size(size), colorFilter = ColorFilter.tint(ColorProvider(Color(argb))))
}

@Composable
private fun NodeIcon(node: Node, size: Dp) {
    val res = when (node) {
        Node.DONE -> R.drawable.widget_node_done
        Node.NOW -> R.drawable.widget_node_now
        Node.LATER -> R.drawable.widget_node_later
        Node.MISSED -> R.drawable.widget_node_missed
    }
    Image(ImageProvider(res), null, GlanceModifier.size(size))
}

@Composable
private fun DoneButton(context: Context, action: Action) {
    Box(
        GlanceModifier.height(32.dp).background(ImageProvider(R.drawable.widget_pill)).padding(horizontal = 12.dp).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.widget_check_dark), null, GlanceModifier.size(14.dp))
            Spacer(GlanceModifier.width(4.dp))
            Text(context.getString(R.string.action_done), style = style(13.sp, Ink, bold = true))
        }
    }
}

@Composable
private fun TickButton(action: Action, size: Dp = 28.dp) {
    Image(ImageProvider(R.drawable.widget_tick), null, GlanceModifier.size(size).clickable(action))
}

private fun frame() = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg))

/** Line under the ring/heading when nothing is left: "all done" or "nothing today". */
private fun restText(context: Context, d: WidgetData) =
    context.getString(if (d.total == 0) R.string.widget_empty else R.string.widget_all_done)

// ---- 1 · Halka (2×2) ----

class RingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetData(context)
        provideContent {
            val d = liveWidgetData(context, first)
            val ring = remember(d.done, d.total) { ringBitmap(context, 88.dp, 10.dp, WidgetModel.progress(d.done, d.total)) }
            RingContent(context, d, ring)
        }
    }
}

@Composable
private fun RingContent(context: Context, d: WidgetData, ring: Bitmap) {
    Box(frame().padding(10.dp).clickable(openApp()), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Ring(ring, 88.dp, "${d.done}/${d.total}", 26.sp)
            Spacer(GlanceModifier.height(8.dp))
            val n = d.next
            if (n == null) {
                Text(restText(context, d), style = style(12.sp, Muted), maxLines = 1)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(d.color(n))
                    Spacer(GlanceModifier.width(6.dp))
                    Text(RecurrenceText.time(n.time), style = style(13.sp, bold = true))
                    Spacer(GlanceModifier.width(4.dp))
                    Text(n.reminder.title, style = style(13.sp, Muted), maxLines = 1)
                }
            }
        }
    }
}

// ---- 2 · Sıradaki (4×1) ----

class NextWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetData(context)
        provideContent {
            val d = liveWidgetData(context, first)
            val ring = remember(d.done, d.total) { ringBitmap(context, 44.dp, 5.dp, WidgetModel.progress(d.done, d.total)) }
            NextContent(context, d, ring)
        }
    }
}

@Composable
private fun NextContent(context: Context, d: WidgetData, ring: Bitmap) {
    Row(frame().padding(horizontal = 12.dp).clickable(openApp()), verticalAlignment = Alignment.CenterVertically) {
        Ring(ring, 44.dp, "${d.done}/${d.total}", 12.sp)
        Spacer(GlanceModifier.width(12.dp))
        val n = d.next
        Column(GlanceModifier.defaultWeight()) {
            if (n == null) {
                Text(restText(context, d), style = style(15.sp, medium = true), maxLines = 1)
            } else {
                Text(context.getString(R.string.widget_next, RecurrenceText.time(n.time)), style = style(12.sp, Muted), maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(d.color(n))
                    Spacer(GlanceModifier.width(6.dp))
                    Text(n.reminder.title, style = style(16.sp, medium = true), maxLines = 1)
                }
            }
        }
        if (n != null) {
            Spacer(GlanceModifier.width(8.dp))
            DoneButton(context, doneAction(n, d.date))
        }
    }
}

// ---- 3 · Çizelge (4×2) — keeps the original widget's class, so widgets already placed get the new look ----

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetData(context)
        provideContent { TimelineContent(context, liveWidgetData(context, first)) }
    }
}

@Composable
private fun TimelineContent(context: Context, d: WidgetData) {
    Column(frame().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(GlanceModifier.fillMaxWidth().clickable(openApp()), verticalAlignment = Alignment.CenterVertically) {
            Text(context.getString(R.string.widget_today), style = style(18.sp, bold = true), modifier = GlanceModifier.defaultWeight())
            Text("${d.done}/${d.total}", style = style(18.sp, Orange, bold = true))
        }
        Spacer(GlanceModifier.height(4.dp))
        if (d.items.isEmpty()) Text(restText(context, d), style = style(13.sp, Muted))
        WidgetModel.window(d.items, d.next, 3).forEach { item ->
            val node = WidgetModel.node(item, d.next)
            val done = item.status == DoseStatus.DONE
            Row(GlanceModifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    RecurrenceText.time(item.time), style = style(14.sp, if (node == Node.NOW) TextC else Muted, bold = true),
                    modifier = GlanceModifier.width(46.dp),
                )
                NodeIcon(node, 14.dp)
                Spacer(GlanceModifier.width(8.dp))
                Dot(d.color(item))
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    item.reminder.title, maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                    style = style(14.sp, if (done) Muted else TextC, medium = node == Node.NOW, strike = done),
                )
                if (done) UndoButton(undoAction(item, d.date), 26.dp) else TickButton(doneAction(item, d.date), 26.dp)
            }
        }
    }
}

// ---- 4 · Tam gün (4×4) ----

class DayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetData(context)
        provideContent {
            val d = liveWidgetData(context, first)
            val ring = remember(d.done, d.total) { ringBitmap(context, 56.dp, 7.dp, WidgetModel.progress(d.done, d.total)) }
            DayContent(context, d, ring)
        }
    }
}


@Composable
private fun DayContent(context: Context, d: WidgetData, ring: Bitmap) {
    Column(frame().padding(16.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.clickable(openApp())) { Ring(ring, 56.dp, "${d.done}/${d.total}", 16.sp) }
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight().clickable(openApp())) {
                Text(context.getString(R.string.widget_today), style = style(22.sp, bold = true))
                Text(
                    d.date.format(DateTimeFormatter.ofPattern(context.getString(R.string.date_weekday_day_month), context.resources.configuration.locales[0]))
                        .replaceFirstChar { it.titlecase(context.resources.configuration.locales[0]) },
                    style = style(13.sp, Muted), maxLines = 1,
                )
            }
            Box(
                GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.widget_add)).clickable(openAdd(context)),
                contentAlignment = Alignment.Center,
            ) { Text("+", style = style(24.sp, Ink, bold = true)) }
        }
        Spacer(GlanceModifier.height(12.dp))
        if (d.items.isEmpty()) Text(restText(context, d), style = style(14.sp, Muted))
        val shown = WidgetModel.window(d.items, d.next, 6)
        shown.forEachIndexed { i, item ->
            val node = WidgetModel.node(item, d.next)
            val done = item.status == DoseStatus.DONE
            Row(GlanceModifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.Top) {
                Text(
                    RecurrenceText.time(item.time), style = style(14.sp, if (node == Node.NOW) TextC else Muted, bold = true),
                    modifier = GlanceModifier.width(46.dp),
                )
                Column(GlanceModifier.width(18.dp).height(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NodeIcon(node, 18.dp)
                    if (i < shown.lastIndex) {
                        Box(GlanceModifier.width(2.dp).height(28.dp).background(if (done) Orange else Line)) {}
                    }
                }
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(d.color(item))
                        Spacer(GlanceModifier.width(6.dp))
                        Text(item.reminder.title, maxLines = 1, style = style(15.sp, if (done) Muted else TextC, medium = true))
                    }
                    detailLine(context, item)?.let { Text(it, style = style(12.sp, Muted), maxLines = 1) }
                }
                when {
                    done -> UndoButton(undoAction(item, d.date))
                    node == Node.NOW -> DoneButton(context, doneAction(item, d.date))
                    else -> TickButton(doneAction(item, d.date))
                }
            }
        }
    }
}

/** "1 tablet · Kalan: 23 adet" for medicine and vitamins; null when there is nothing to add. */
private fun detailLine(context: Context, item: TodayItem): String? {
    val parts = listOfNotNull(
        item.reminder.dose?.takeIf { it.isNotBlank() },
        item.reminder.stockCount?.let { context.resources.getQuantityString(R.plurals.stock_left, it, it) },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

// ---- 5 · Sütun (2×4 and 2×3): ring on top, the day's list below ----

/** Narrow "today" widget: [rows] doses under a ring of [ringSize]. */
abstract class ColumnWidgetBase(private val rows: Int, private val ringSize: Dp) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = loadWidgetData(context)
        provideContent {
            val d = liveWidgetData(context, first)
            val ring = remember(d.done, d.total) { ringBitmap(context, ringSize, 9.dp, WidgetModel.progress(d.done, d.total)) }
            ColumnContent(context, d, ring, ringSize, rows)
        }
    }
}

class ColumnWidget : ColumnWidgetBase(rows = 5, ringSize = 78.dp)
class ColumnWidgetSmall : ColumnWidgetBase(rows = 3, ringSize = 64.dp)

@Composable
private fun ColumnContent(context: Context, d: WidgetData, ring: Bitmap, ringSize: Dp, rows: Int) {
    Column(frame().padding(12.dp)) {
        Column(GlanceModifier.fillMaxWidth().clickable(openApp()), horizontalAlignment = Alignment.CenterHorizontally) {
            Ring(ring, ringSize, "${d.done}/${d.total}", if (ringSize > 70.dp) 22.sp else 19.sp)
            Spacer(GlanceModifier.height(4.dp))
            Text(context.getString(R.string.widget_today), style = style(15.sp, bold = true))
        }
        Spacer(GlanceModifier.height(6.dp))
        if (d.items.isEmpty()) Text(restText(context, d), style = style(13.sp, Muted))
        Column(GlanceModifier.fillMaxWidth()) {
            val shown = WidgetModel.window(d.items, d.next, rows)
            shown.forEachIndexed { i, item ->
                if (i > 0) Box(GlanceModifier.fillMaxWidth().height(1.dp).background(Line)) {}
                val node = WidgetModel.node(item, d.next)
                val done = item.status == DoseStatus.DONE
                Row(GlanceModifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text(
                            RecurrenceText.time(item.time),
                            style = style(13.sp, if (node == Node.NOW) Orange else Muted, bold = true),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Dot(d.color(item), 6.dp)
                            Spacer(GlanceModifier.width(5.dp))
                            Text(
                                item.reminder.title, maxLines = 1,
                                style = style(13.sp, if (done) Muted else TextC, medium = node == Node.NOW, strike = done),
                            )
                        }
                    }
                    if (done) UndoButton(undoAction(item, d.date), 24.dp) else TickButton(doneAction(item, d.date), 24.dp)
                }
            }
        }
    }
}
