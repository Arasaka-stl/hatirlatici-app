package org.hatirlatici.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.hatirlatici.R
import org.hatirlatici.domain.stats.DayStatus
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

fun dayColor(s: DayStatus?): Color? = when (s) {
    DayStatus.DONE -> org.hatirlatici.ui.theme.Gece.Orange
    DayStatus.PARTIAL -> Color(0xFF8A4A10)
    DayStatus.MISSED -> Color(0xFF7A2626)
    DayStatus.PAUSED -> org.hatirlatici.ui.theme.Gece.Pill
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(vm: HistoryViewModel, today: LocalDate, modifier: Modifier = Modifier, onSettings: (() -> Unit)? = null) {
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    var lateDay by remember { mutableStateOf<LocalDate?>(null) }
    val sel = ui.selected
    if (sel == null) {
        Column(modifier.fillMaxSize()) {
            org.hatirlatici.ui.common.ScreenHeader(null, stringResource(R.string.tab_history), onSettings)
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    org.hatirlatici.ui.common.ScreenHeader(null, stringResource(R.string.tab_history), onSettings)
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.reminders.forEach { r -> FilterChip(selected = r.id == sel.id, onClick = { vm.select(r.id) }, label = { Text(r.title) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.history_streak, ui.streak), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            ui.monthPercent?.let { Text(stringResource(R.string.history_month_percent, it), style = MaterialTheme.typography.titleMedium) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.shiftMonth(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
            Text(
                ui.month.month.getDisplayName(TextStyle.FULL_STANDALONE, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).replaceFirstChar { it.titlecase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]) } + " " + ui.month.year,
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.shiftMonth(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
        }
        val names = stringArrayResource(R.array.day_short)
        Row { names.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium) } }
        val first = ui.month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        val cells: List<LocalDate?> = List(lead) { null } + (1..ui.month.lengthOfMonth()).map { ui.month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val d = week.getOrNull(i)
                    val status = d?.let { ui.days[it] }
                    val bg = dayColor(status)
                    val canFix = d != null && (status == DayStatus.MISSED || status == DayStatus.PARTIAL) && lateDoneAllowed(d, today)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(bg ?: Color.Transparent, RoundedCornerShape(8.dp))
                            .then(if (canFix) Modifier.clickable { lateDay = d } else Modifier)
                            .testTag(d?.let { "day_$it" } ?: "blank"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (d != null) Text(
                            d.dayOfMonth.toString(),
                            color = if (status == DayStatus.DONE) org.hatirlatici.ui.theme.Gece.OnOrange else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
    }
    lateDay?.let { d ->
        AlertDialog(
            onDismissRequest = { lateDay = null },
            text = { Text(stringResource(R.string.history_late_done) + " (" + d + ")") },
            confirmButton = { TextButton(onClick = { scope.launch { vm.markLateDone(sel, d) }; lateDay = null }) { Text(stringResource(R.string.action_done)) } },
            dismissButton = { TextButton(onClick = { lateDay = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
