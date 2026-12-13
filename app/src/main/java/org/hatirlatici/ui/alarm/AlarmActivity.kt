package org.hatirlatici.ui.alarm

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.hatirlatici.R
import org.hatirlatici.alarm.AlarmService
import org.hatirlatici.alarm.DoseActions
import org.hatirlatici.alarm.ReminderReceiver
import org.hatirlatici.container
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.ui.theme.HatirlaticiTheme

/** Full-screen alarm shown over the lock screen. Back does nothing to the dose: it stays open. */
class AlarmActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(org.hatirlatici.locale.AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        show()
    }

    /**
     * The manifest's showWhenLocked / turnScreenOn only exist from Android 8.1; Android 8.0 needs the window
     * flags. Some phone makers also ignore the manifest attributes, so both are set in code as well.
     */
    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
    }

    /** A second alarm while this one is open (singleInstance) must show the new dose, not the old one. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show()
    }

    private fun show() {
        val title = intent.getStringExtra(org.hatirlatici.alarm.Notifier.EXTRA_TITLE)
        val id = intent.getLongExtra(DoseActions.EXTRA_REMINDER_ID, -1)
        val minute = intent.getIntExtra(DoseActions.EXTRA_MINUTE, -1)
        val day = intent.getLongExtra(DoseActions.EXTRA_EPOCH_DAY, 0)
        setContent {
            HatirlaticiTheme {
                var reminder by remember { mutableStateOf<Reminder?>(null) }
                LaunchedEffect(id, minute, day) { reminder = container.repository.get(id) }
                AlarmScreen(
                    reminder = reminder,
                    fallbackTitle = title,
                    time = String.format(java.util.Locale.ROOT, "%02d:%02d", minute / 60, minute % 60),
                    onDone = { send(DoseActions.ACTION_DONE, id, minute, day) },
                    onSnooze = { send(DoseActions.ACTION_SNOOZE, id, minute, day) },
                )
            }
        }
    }

    private fun send(action: String, id: Long, minute: Int, day: Long) {
        AlarmService.stopAll()
        sendBroadcast(
            Intent(this, ReminderReceiver::class.java).setAction(action)
                .putExtra(DoseActions.EXTRA_REMINDER_ID, id)
                .putExtra(DoseActions.EXTRA_MINUTE, minute)
                .putExtra(DoseActions.EXTRA_EPOCH_DAY, day),
        )
        finish()
    }
}

@Composable
fun AlarmScreen(reminder: Reminder?, time: String, onDone: () -> Unit, onSnooze: () -> Unit, fallbackTitle: String? = null) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Centered on the screen, but scrolls when big text (phone font size) doesn't fit, and stays clear
        // of the status bar, notch and gesture bar.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(time, fontSize = 56.sp, style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(16.dp))
            Text(reminder?.title ?: fallbackTitle.orEmpty(), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            reminder?.dose?.let { Text(it, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) }
            reminder?.note?.let { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(48.dp))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag("alarm_done")) {
                Text(stringResource(R.string.action_done), fontSize = 24.sp)
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("alarm_snooze")) {
                Text(stringResource(R.string.action_snooze), fontSize = 20.sp)
            }
        }
        }
    }
}
