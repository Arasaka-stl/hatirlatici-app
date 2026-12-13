package org.hatirlatici.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.hatirlatici.R
import org.hatirlatici.ui.common.displayName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import org.hatirlatici.domain.model.Category
import org.hatirlatici.ui.common.SectionLabel
import org.hatirlatici.ui.common.geceCard
import org.hatirlatici.ui.theme.Gece
import org.hatirlatici.ui.theme.SpaceGrotesk
import org.hatirlatici.domain.Templates
import org.hatirlatici.ui.reminders.RecurrenceText
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

val CATEGORY_COLORS = listOf(
    0xFFE53935L, 0xFF43A047L, 0xFF1E88E5L, 0xFFFB8C00L, 0xFF8E24AAL, 0xFF00897BL, 0xFF6D4C41L, 0xFF546E7AL,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditReminderScreen(vm: EditReminderViewModel, id: Long, templateIndex: Int, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val form by vm.form.collectAsState()
    val categories by vm.categories.collectAsState(emptyList())
    var error by remember { mutableStateOf<String?>(null) }
    var showTime by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(id, templateIndex) {
        if (id != 0L) vm.load(id)
        else Templates.all.getOrNull(templateIndex)?.let { vm.applyTemplate(it, ctx.getString(it.nameRes)) }
        vm.ensureCategory()
        loaded = true
    }
    val medication = categories.firstOrNull { it.id == form.categoryId }?.tracksStock == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDone) { Icon(Icons.Filled.Close, stringResource(R.string.back)) }
                Text(
                    stringResource(if (id == 0L) R.string.edit_title_new else R.string.edit_title_edit),
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                if (id != 0L) IconButton(onClick = { showDelete = true }, modifier = Modifier.testTag("edit_delete")) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().imePadding().padding(16.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
                Button(
                    onClick = {
                        scope.launch {
                            vm.save().onSuccess { onDone() }.onFailure { e ->
                                error = (e as? ValidationError)?.let { ctx.getString(it.messageRes) } ?: e.message
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp).testTag("edit_save"),
                ) { Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                form.title, { v -> vm.update { it.copy(title = v) } },
                label = { Text(stringResource(R.string.field_title)) }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("edit_title"),
            )
            // Shown under the title in the app (Bugün, Hatırlatmalar), not on the widgets.
            OutlinedTextField(
                form.note, { v -> vm.update { it.copy(note = v) } },
                label = { Text(stringResource(R.string.field_description)) }, maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("edit_description"),
            )
            SectionLabel(stringResource(R.string.field_category))
            // Big phone text: fewer boxes per row, so words aren't broken in the middle.
            val bigText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
            val catCols = if (bigText) 1 else 2
            val cells = categories.map { it as Any? } + listOf(NEW_CATEGORY)
            cells.chunked(catCols).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { c ->
                        if (c is Category) {
                            ChoiceBox(c.displayName(ctx.resources), c.id == form.categoryId, "category_${c.id}", dot = c.colorArgb, alignStart = true) {
                                vm.update { it.copy(categoryId = c.id) }
                            }
                        } else {
                            ChoiceBox("+ " + stringResource(R.string.new_category), false, "category_new", alignStart = true, muted = true) {
                                showNewCat = true
                            }
                        }
                    }
                    repeat(catCols - pair.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            SectionLabel(stringResource(R.string.field_repeat))
            listOf(
                RepeatKind.DAILY to R.string.repeat_daily, RepeatKind.WEEKLY to R.string.repeat_weekly,
                RepeatKind.EVERY_N to R.string.repeat_every_n, RepeatKind.ONCE to R.string.repeat_once,
            ).chunked(if (bigText) 2 else 4).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (k, label) ->
                        ChoiceBox(stringResource(label), form.repeat == k, "repeat_${k.name.lowercase()}") { vm.update { it.copy(repeat = k) } }
                    }
                }
            }
            if (form.repeat == RepeatKind.WEEKLY) {
                val names = stringArrayResource(R.array.day_short)
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        ChoiceBox(names[d.value - 1], d in form.days, "day_${d.value}", height = 44, oneLine = true) {
                            vm.update { it.copy(days = if (d in it.days) it.days - d else it.days + d) }
                        }
                    }
                }
            }
            if (form.repeat == RepeatKind.EVERY_N) {
                OutlinedTextField(
                    form.everyN, { v -> vm.update { it.copy(everyN = v.filter(Char::isDigit)) } },
                    label = { Text(stringResource(R.string.field_every_n)) }, singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }

            SectionLabel(stringResource(R.string.field_times))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                form.times.sorted().forEach { t ->
                    Surface(shape = RoundedCornerShape(12.dp), color = Gece.Surface, border = BorderStroke(1.dp, Gece.Line)) {
                        Row(Modifier.height(48.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(RecurrenceText.time(t), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            IconButton(onClick = { vm.update { it.copy(times = it.times - t) } }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Surface(
                    onClick = { showTime = true }, shape = RoundedCornerShape(12.dp), color = Color.Transparent,
                    border = BorderStroke(1.dp, Gece.Line2),
                ) {
                    Box(Modifier.height(48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text("+ " + stringResource(R.string.add_time), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            val once = form.repeat == RepeatKind.ONCE
            SectionLabel(stringResource(if (once) R.string.field_date else R.string.field_start))
            OutlinedButton(
                onClick = { showDate = true },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Gece.Line2),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            ) {
                Text(
                    form.startDate.format(java.time.format.DateTimeFormatter.ofPattern(stringResource(R.string.date_full), androidx.compose.ui.platform.LocalConfiguration.current.locales[0])),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!once) OutlinedTextField(
                form.endDays, { v -> vm.update { it.copy(endDays = v.filter(Char::isDigit)) } },
                label = { Text(stringResource(R.string.field_end_days)) }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth().geceCard().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.field_persistent), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(form.persistentAlarm, { v -> vm.update { it.copy(persistentAlarm = v) } }, Modifier.testTag("edit_alarm"))
            }
            if (medication) {
                SectionLabel(stringResource(R.string.field_dose))
                OutlinedTextField(form.dose, { v -> vm.update { it.copy(dose = v) } }, label = { Text(stringResource(R.string.field_dose)) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        form.stock, { v -> vm.update { it.copy(stock = v.filter(Char::isDigit)) } },
                        label = { Text(stringResource(R.string.field_stock)) }, singleLine = true, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        form.unitsPerDose, { v -> vm.update { it.copy(unitsPerDose = v.filter(Char::isDigit)) } },
                        label = { Text(stringResource(R.string.field_units)) }, singleLine = true, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }

            if (vm.isExisting) {
                if (vm.isPaused) OutlinedButton(onClick = { scope.launch { vm.resume(); onDone() } }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.resume)) }
                else OutlinedButton(onClick = { showPause = true }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.pause)) }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showTime) {
        val suggested = remember { LocalTime.now().plusHours(1) }
        val state = rememberTimePickerState(suggested.hour, 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.update { it.copy(times = (it.times + LocalTime.of(state.hour, state.minute)).distinct().sorted()) }
                    showTime = false
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state) },
        )
    }
    if (showDate) {
        val state = rememberDatePickerState(form.startDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.update { it.copy(startDate = d) }
                    }
                    showDate = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (showNewCat) {
        var name by remember { mutableStateOf("") }
        var color by remember { mutableStateOf(CATEGORY_COLORS[3]) }
        AlertDialog(
            onDismissRequest = { showNewCat = false },
            title = { Text(stringResource(R.string.new_category)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_category_name)) }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CATEGORY_COLORS.forEach { c ->
                            Box(
                                Modifier.size(if (c == color) 36.dp else 28.dp).background(Color(c), CircleShape).clickable { color = c },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { scope.launch { vm.addCategory(name, color) }; showNewCat = false }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton(onClick = { showNewCat = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = { TextButton(onClick = { scope.launch { vm.delete(); showDelete = false; onDone() } }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (showPause) {
        var days by remember { mutableStateOf("7") }
        AlertDialog(
            onDismissRequest = { showPause = false },
            title = { Text(stringResource(R.string.pause)) },
            text = {
                OutlinedTextField(
                    days, { days = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.pause_days)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(enabled = (days.toIntOrNull() ?: 0) > 0, onClick = {
                    scope.launch { vm.pause(days.toInt()); showPause = false; onDone() }
                }) { Text(stringResource(R.string.pause)) }
            },
            dismissButton = { TextButton(onClick = { showPause = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Suppress("unused")
private fun LocalDate.label() = toString()

private val NEW_CATEGORY = Any()

/** One of a row of equally sized options: same width (weight) and height, whatever the label length. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.ChoiceBox(
    text: String, selected: Boolean, tag: String,
    dot: Long? = null, alignStart: Boolean = false, muted: Boolean = false, height: Int = 56, oneLine: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        // At least [height] tall, taller (and all the same) when big phone text needs more lines.
        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = height.dp).testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Gece.Orange else Gece.Surface,
        contentColor = if (selected) Gece.OnOrange else if (muted) Gece.Muted else Gece.Text,
        border = if (selected) null else BorderStroke(1.dp, if (muted) Gece.Line2 else Gece.Line),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = if (alignStart) 14.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (alignStart) Arrangement.spacedBy(10.dp) else Arrangement.Center,
        ) {
            if (dot != null) Box(
                Modifier.size(10.dp).background(if (selected) Gece.OnOrange else Color(dot), CircleShape),
            )
            if (oneLine) {
                // Seven day names in one row: shrink the letters rather than break "Pzt" over two lines.
                androidx.compose.foundation.text.BasicText(
                    text, maxLines = 1, modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelLarge.copy(color = androidx.compose.material3.LocalContentColor.current, textAlign = TextAlign.Center),
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                )
            } else {
                Text(
                    text, style = MaterialTheme.typography.labelLarge, maxLines = 3,
                    textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
                    // Weighted: the row's height is worked out for the wrapped text, not for one long line.
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 6.dp),
                )
            }
        }
    }
}
