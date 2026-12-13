package org.hatirlatici.ui.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.hatirlatici.R
import org.hatirlatici.ui.common.displayName
import org.hatirlatici.ui.common.ScreenHeader
import org.hatirlatici.ui.common.SectionLabel
import androidx.compose.material3.HorizontalDivider

@Composable
fun RemindersScreen(
    vm: RemindersViewModel,
    onOpen: (Long) -> Unit,
    onTemplate: (Int) -> Unit,
    onBlank: () -> Unit,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)? = null,
) {
    val ui by vm.ui.collectAsState()
    val res = LocalContext.current.resources
    if (!ui.loaded) return
    val count = ui.active.values.sumOf { it.size } + ui.paused.size + ui.finished.size
    val title = stringResource(R.string.tab_reminders)
    if (ui.isEmpty) {
        // No reminders yet: the "+" choices right on the screen.
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("reminders_empty")) {
            ScreenHeader(null, title, onSettings)
            org.hatirlatici.ui.TemplateSheet(onTemplate, onBlank)
        }
        return
    }
    LazyColumn(modifier.fillMaxSize()) {
        item { ScreenHeader(androidx.compose.ui.res.pluralStringResource(R.plurals.reminders_count, count, count), title, onSettings) }
        ui.active.forEach { (cat, rows) ->
            item { Section(cat?.displayName(androidx.compose.ui.platform.LocalContext.current.resources) ?: "", cat?.colorArgb) }
            items(rows, key = { it.reminder.id }) { row -> Row(row, res, onOpen) { vm.setEnabled(row.reminder, it) } }
        }
        if (ui.paused.isNotEmpty()) {
            item { Section(stringResource(R.string.section_paused), null) }
            items(ui.paused, key = { it.reminder.id }) { row -> Row(row, res, onOpen) { vm.setEnabled(row.reminder, it) } }
        }
        if (ui.finished.isNotEmpty()) {
            item { Section(stringResource(R.string.section_finished), null) }
            items(ui.finished, key = { it.reminder.id }) { row -> Row(row, res, onOpen, null) }
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.padding(12.dp)) }
    }
}

@Composable
private fun Section(text: String, argb: Long?) {
    Column(Modifier.padding(horizontal = 24.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(top = 8.dp))
        SectionLabel(text, argb)
    }
}

@Composable
private fun Row(row: ReminderRow, res: android.content.res.Resources, onOpen: (Long) -> Unit, onToggle: ((Boolean) -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(row.reminder.id) }.padding(horizontal = 24.dp, vertical = 12.dp)
            .testTag("reminder_${row.reminder.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.reminder.title, style = MaterialTheme.typography.titleMedium)
            row.reminder.note?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), maxLines = 2)
            }
            Text(RecurrenceText.summary(res, row.reminder), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val details = listOfNotNull(
                row.reminder.dose,
                row.reminder.stockCount?.let { androidx.compose.ui.res.pluralStringResource(R.plurals.stock_left, it, it) },
                row.streak.takeIf { it > 0 }?.let { androidx.compose.ui.res.pluralStringResource(R.plurals.streak_days, it, it) },
            )
            if (details.isNotEmpty()) {
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onToggle != null) Switch(checked = !row.paused, onCheckedChange = onToggle)
    }
}
