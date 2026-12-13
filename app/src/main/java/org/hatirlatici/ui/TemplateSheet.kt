package org.hatirlatici.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.hatirlatici.R
import org.hatirlatici.domain.Templates
import org.hatirlatici.ui.reminders.RecurrenceText

private data class SheetItem(val tag: String, val icon: ImageVector, val accent: Color, val title: String, val subtitle: String, val onClick: () -> Unit)

/** "+" sheet: a 2×2 grid of equally sized cards, three ready templates and a blank reminder. */
@Composable
fun TemplateSheet(onTemplate: (Int) -> Unit, onBlank: () -> Unit) {
    val res = LocalContext.current.resources
    val alarm = stringResource(R.string.template_alarm_suffix)
    val items = Templates.all.mapIndexed { i, t ->
        val (icon, accent) = when (t.categoryKey) {
            "medication" -> Icons.Filled.Medication to Color(0xFFE5484D)
            "vitamin" -> Icons.Filled.Spa to Color(0xFFFB8C00)
            "sport" -> Icons.AutoMirrored.Filled.DirectionsRun to Color(0xFF30A46C)
            else -> Icons.Filled.WaterDrop to Color(0xFF3E8BF0)
        }
        // Many times a day read better as a count ("Her gün · günde 4 kez") than as a cut-off list.
        val base = if (t.times.size > 2) {
            RecurrenceText.summary(res, t.recurrence, emptyList()).trim() + " · " + res.getQuantityString(R.plurals.times_a_day, t.times.size, t.times.size)
        } else RecurrenceText.summary(res, t.recurrence, t.times)
        val summary = base + if (t.persistentAlarm) " · $alarm" else ""
        SheetItem("template_$i", icon, accent, stringResource(t.nameRes), summary) { onTemplate(i) }
    } + SheetItem(
        "template_blank", Icons.Filled.Add, MaterialTheme.colorScheme.primary,
        stringResource(R.string.template_blank), stringResource(R.string.template_blank_desc), onBlank,
    )

    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        Text(stringResource(R.string.sheet_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.sheet_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        // Templates two by two (same size); a leftover single one and "Boş hatırlatma" take the full width.
        val templates = items.dropLast(1)
        templates.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { item -> TemplateCard(item, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        TemplateCard(items.last(), Modifier.fillMaxWidth(), compact = true)
    }
}

@Composable
private fun TemplateCard(item: SheetItem, modifier: Modifier, compact: Boolean = false) {
    Surface(
        onClick = item.onClick,
        // Grows with big phone text; the two cards of a row stay the same height.
        modifier = modifier.then(if (compact) Modifier else Modifier.fillMaxHeight())
            .heightIn(min = if (compact) 76.dp else 148.dp).testTag(item.tag),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        if (compact) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = item.accent.copy(alpha = 0.16f), modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(item.icon, null, tint = item.accent, modifier = Modifier.size(22.dp)) }
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return@Surface
        }
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(40.dp).padding(0.dp), contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = item.accent.copy(alpha = 0.16f), modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(item.icon, null, tint = item.accent, modifier = Modifier.size(22.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
