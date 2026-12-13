package org.hatirlatici.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hatirlatici.R
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import org.hatirlatici.domain.today.TodayItem
import kotlinx.coroutines.launch
import org.hatirlatici.domain.model.DoseStatus
import org.hatirlatici.ui.common.CategoryDot
import org.hatirlatici.ui.common.ScreenHeader
import org.hatirlatici.ui.common.geceCard
import org.hatirlatici.ui.reminders.RecurrenceText
import org.hatirlatici.ui.theme.Gece
import org.hatirlatici.ui.theme.SpaceGrotesk
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun statusLabel(s: DoseStatus?): String = stringResource(
    when (s) {
        DoseStatus.DONE -> R.string.status_done
        DoseStatus.PENDING -> R.string.status_pending
        DoseStatus.SNOOZED -> R.string.status_snoozed
        DoseStatus.MISSED -> R.string.status_missed
        null -> R.string.status_upcoming
    },
)


/** Today, Gece style: a big done/total counter and the day's doses on a timeline. */
@Composable
fun TodayScreen(
    vm: TodayViewModel,
    showPermissionBanner: Boolean,
    onFixPermissions: () -> Unit,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)? = null,
) {
    val ui by vm.ui.collectAsState()
    val next = ui.rows.firstOrNull { it.item.status != DoseStatus.DONE && it.item.status != DoseStatus.MISSED }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    // "Yaptım" pressed by mistake: a short "Geri al" bar right after, and every done dose keeps its own Geri al.
    val markDone: (TodayItem) -> Unit = { item ->
        vm.markDone(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(
                ctx.getString(R.string.done_snackbar, item.reminder.title), ctx.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) vm.undoDone(item)
        }
    }
    Box(modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            val header = ui.date.format(DateTimeFormatter.ofPattern(stringResource(R.string.date_weekday_day_month), locale))
            ScreenHeader(header.replaceFirstChar { it.titlecase(locale) }, stringResource(R.string.tab_today), onSettings)
        }
        if (showPermissionBanner) item {
            Text(
                stringResource(R.string.permissions_banner),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp))
                    .clickable(onClick = onFixPermissions).padding(16.dp).testTag("permission_banner"),
            )
        }
        item {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ui.done}/${ui.total}", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 56.sp,
                    color = MaterialTheme.colorScheme.primary, letterSpacing = (-2).sp, modifier = Modifier.testTag("today_header"),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(R.string.today_done_label), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    next?.let {
                        Text(
                            stringResource(R.string.today_next, RecurrenceText.time(it.item.time), it.item.reminder.title),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        if (ui.rows.isEmpty()) item {
            Text(stringResource(R.string.today_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
        }
        itemsIndexed(ui.rows, key = { _, r -> "${r.item.reminder.id}-${r.item.minuteOfDay}" }) { i, row ->
            TimelineRow(row, last = i == ui.rows.lastIndex, onDone = { markDone(row.item) }, onUndo = { vm.undoDone(row.item) })
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(12.dp).testTag("undo_bar")) {
        Snackbar(it, containerColor = Gece.SurfaceHigh, contentColor = Gece.Text, actionColor = Gece.Orange, shape = RoundedCornerShape(14.dp))
    }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TimelineRow(row: TodayRow, last: Boolean, onDone: () -> Unit, onUndo: () -> Unit) {
    val item = row.item
    val status = item.status
    val open = status == DoseStatus.PENDING || status == DoseStatus.SNOOZED
    val done = status == DoseStatus.DONE
    val missed = status == DoseStatus.MISSED
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 24.dp)) {
        Text(
            RecurrenceText.time(item.time), fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(52.dp).padding(top = 14.dp),
        )
        Column(Modifier.width(22.dp).fillMaxHeight().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ring = when {
                done || open -> Gece.Orange
                missed -> Gece.Danger
                else -> Gece.Line2
            }
            Box(
                Modifier.size(22.dp).background(if (done) Gece.Orange else Gece.Black, CircleShape).border(2.dp, ring, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (done) Icon(Icons.Filled.Check, null, tint = Gece.OnOrange, modifier = Modifier.size(14.dp)) }
            if (!last) Box(Modifier.width(2.dp).weight(1f).background(Gece.Line))
        }
        Spacer(Modifier.width(14.dp))
        Column(
            Modifier.weight(1f).padding(bottom = 10.dp).geceCard(highlight = open).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryDot(row.category?.colorArgb)
                Text(item.reminder.title, style = MaterialTheme.typography.titleMedium)
            }
            item.reminder.note?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), modifier = Modifier.testTag("description_${item.reminder.id}"))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                item.reminder.dose?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) }
                if (item.reminder.dose != null && item.reminder.stockCount != null) Text("·", color = muted)
                item.reminder.stockCount?.let {
                    Text(
                        androidx.compose.ui.res.pluralStringResource(R.plurals.stock_left, it, it), style = MaterialTheme.typography.bodyMedium,
                        color = if (row.stockDaysLeft != null) Gece.Orange else muted,
                        modifier = Modifier.testTag("stock_${item.reminder.id}"),
                    )
                }
            }
            row.stockDaysLeft?.let {
                Text(androidx.compose.ui.res.pluralStringResource(R.plurals.stock_low_chip, it, it), style = MaterialTheme.typography.labelMedium, color = Gece.Orange)
            }
            Text(
                statusLabel(status), style = MaterialTheme.typography.labelMedium,
                color = when {
                    missed -> MaterialTheme.colorScheme.error
                    open -> Gece.Orange
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (done) {
                TextButton(
                    onClick = onUndo, contentPadding = PaddingValues(horizontal = 0.dp),
                    modifier = Modifier.height(36.dp).testTag("undo_${item.reminder.id}_${item.minuteOfDay}"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_undo), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!done) {
                val tag = Modifier.padding(top = 8.dp).height(40.dp).testTag("done_${item.reminder.id}_${item.minuteOfDay}")
                if (open || missed) {
                    Button(onClick = onDone, modifier = tag) { Text(stringResource(R.string.action_done)) }
                } else {
                    OutlinedButton(onClick = onDone, modifier = tag, border = BorderStroke(1.dp, Gece.Line2)) {
                        Text(stringResource(R.string.action_done), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
