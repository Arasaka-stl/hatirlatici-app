package org.hatirlatici.ui.onboarding

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.hatirlatici.R

private fun Context.tryStart(intent: Intent?) {
    if (intent == null) return
    tryStartFirst(listOf(intent))
}

/** Opens the first screen that exists; app details if none does (OEM screens may be missing or not exported). */
private fun Context.tryStartFirst(intents: List<Intent>) {
    for (i in intents + PermissionIntents.appDetails(this) + Intent(android.provider.Settings.ACTION_SETTINGS)) {
        // Any failure (screen missing, not exported, blocked by the maker) just tries the next one.
        try { startActivity(Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        } catch (_: RuntimeException) {
        }
    }
}

@Composable
fun PermissionCards(state: PermissionState, oem: Oem?, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Denied twice, Android stops showing the question and answers "no" at once: open the settings page.
        if (!granted) ctx.tryStart(PermissionIntents.notifications(ctx))
        onChanged()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermissionCard(R.string.perm_notifications, R.string.perm_notifications_why, state.notifications, "perm_notifications") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else ctx.tryStart(PermissionIntents.notifications(ctx))
        }
        PermissionCard(R.string.perm_exact, R.string.perm_exact_why, state.exactAlarms, "perm_exact") {
            ctx.tryStart(PermissionIntents.exactAlarms(ctx))
        }
        PermissionCard(R.string.perm_fullscreen, R.string.perm_fullscreen_why, state.fullScreen, "perm_fullscreen") {
            ctx.tryStart(PermissionIntents.fullScreen(ctx))
        }
        PermissionCard(R.string.perm_overlay, R.string.perm_overlay_why, state.overlay, "perm_overlay") {
            ctx.tryStart(PermissionIntents.overlay(ctx))
        }
        PermissionCard(R.string.perm_battery, R.string.perm_battery_why, state.batteryExempt, "perm_battery") {
            ctx.tryStartFirst(PermissionIntents.batteryAll(ctx))
        }
        if (oem != null) OemCard(oem)
    }
}

@Composable
private fun PermissionCard(title: Int, why: Int, granted: Boolean, tag: String, onGrant: () -> Unit) {
    // Big phone text or a narrow screen: the button goes under the text instead of squeezing it.
    val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f ||
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 340
    val status: @Composable () -> Unit = {
        if (granted) Text(stringResource(R.string.perm_granted), color = MaterialTheme.colorScheme.primary)
        else Button(onClick = onGrant) { Text(stringResource(R.string.perm_grant)) }
    }
    Card(Modifier.fillMaxWidth().testTag(tag)) {
        if (stacked) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(why), style = MaterialTheme.typography.bodyMedium)
                status()
            }
        } else {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(why), style = MaterialTheme.typography.bodyMedium)
                }
                status()
            }
        }
    }
}

private fun Oem.titleRes() = when (this) {
    Oem.HONOR -> R.string.oem_title_honor
    Oem.XIAOMI -> R.string.oem_title_xiaomi
    Oem.SAMSUNG -> R.string.oem_title_samsung
    Oem.OPPO -> R.string.oem_title_oppo
    Oem.VIVO -> R.string.oem_title_vivo
    Oem.OTHER -> R.string.oem_title_other
}

private fun Oem.stepsRes() = when (this) {
    Oem.HONOR -> R.string.honor_steps
    Oem.XIAOMI -> R.string.oem_steps_xiaomi
    Oem.SAMSUNG -> R.string.oem_steps_samsung
    Oem.OPPO -> R.string.oem_steps_oppo
    Oem.VIVO -> R.string.oem_steps_vivo
    Oem.OTHER -> R.string.oem_steps_other
}

/** Step-by-step guide for the phone's maker, with buttons to the screens it mentions. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun OemCard(oem: Oem) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth().testTag(if (oem == Oem.HONOR) "honor_card" else "oem_card")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(oem.titleRes()), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(oem.stepsRes()), style = MaterialTheme.typography.bodyMedium)
            // Buttons wrap onto the next line on narrow screens or with big text.
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val autoStart = PermissionIntents.autoStart(oem)
                if (autoStart.isNotEmpty()) OutlinedButton(onClick = { ctx.tryStartFirst(autoStart) }) {
                    Text(stringResource(if (oem == Oem.SAMSUNG) R.string.oem_open_battery else R.string.honor_open_launch))
                }
                if (oem == Oem.XIAOMI) OutlinedButton(onClick = { ctx.tryStartFirst(PermissionIntents.xiaomiOtherPermissions(ctx)) }) {
                    Text(stringResource(R.string.oem_open_other_permissions))
                }
                OutlinedButton(onClick = { ctx.tryStart(PermissionIntents.notifications(ctx)) }) {
                    Text(stringResource(R.string.honor_open_notifications))
                }
                OutlinedButton(onClick = { ctx.tryStart(PermissionIntents.appDetails(ctx)) }) {
                    Text(stringResource(R.string.open_app_settings))
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(state: PermissionState, oem: Oem?, onChanged: () -> Unit, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineSmall)
        PermissionCards(state, oem, onChanged)
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().testTag("onboarding_continue")) {
            Text(stringResource(R.string.onboarding_continue))
        }
    }
}
