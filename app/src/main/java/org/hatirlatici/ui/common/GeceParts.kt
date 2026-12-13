package org.hatirlatici.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hatirlatici.R
import org.hatirlatici.ui.theme.Gece
import org.hatirlatici.ui.theme.ScreenTitle

/** Small muted line over a big Space Grotesk title, settings on the right (Gece design). */
@Composable
fun ScreenHeader(small: String?, title: String, onSettings: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!small.isNullOrBlank()) Text(small, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = ScreenTitle, color = MaterialTheme.colorScheme.onSurface)
        }
        if (onSettings != null) {
            IconButton(onClick = onSettings, modifier = Modifier.testTag("open_settings")) {
                Icon(Icons.Outlined.Settings, stringResource(R.string.settings), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun CategoryDot(argb: Long?, size: Int = 8) {
    Box(Modifier.size(size.dp).background(Color(argb ?: 0xFF9E9E9EL), CircleShape))
}

/** Uppercase category header with its colour dot. */
@Composable
fun SectionLabel(text: String, argb: Long? = null, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (argb != null) CategoryDot(argb)
        Text(
            text.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
        )
    }
}

data class NavTab(val route: String, val label: Int)

/** Bottom bar: the orange + on the far left, then three tabs with a bar indicator. */
@Composable
fun GeceNavBar(tabs: List<NavTab>, selected: String?, onSelect: (String) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Gece.NavBg).navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AddButton(onAdd)
            tabs.forEach { tab ->
                NavItem(stringResource(tab.label), tab.route == selected, Modifier.weight(1f).testTag("tab_${tab.route}")) { onSelect(tab.route) }
            }
        }
    }
}

@Composable
private fun AddButton(onAdd: () -> Unit) {
    Surface(
        onClick = onAdd, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(56.dp).testTag("fab_add"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, stringResource(R.string.new_from_template), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(12.dp), modifier = modifier.height(56.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier.width(40.dp).height(4.dp)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                label, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Rounded dark card with a thin line; [highlight] draws the orange border (the dose that's due now). */
fun Modifier.geceCard(highlight: Boolean = false) = this
    .border(if (highlight) 2.dp else 1.dp, if (highlight) Gece.Orange else Gece.Line, RoundedCornerShape(16.dp))
    .background(Gece.Surface, RoundedCornerShape(16.dp))
