package org.hatirlatici.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.hatirlatici.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val engine = context.container.engine
        val id = intent.getLongExtra(DoseActions.EXTRA_REMINDER_ID, -1)
        val minute = intent.getIntExtra(DoseActions.EXTRA_MINUTE, -1)
        val day = if (intent.hasExtra(DoseActions.EXTRA_EPOCH_DAY)) intent.getLongExtra(DoseActions.EXTRA_EPOCH_DAY, 0) else null
        // Silence first, right here on the main thread: a tap must stop the sound even if the work below fails.
        if (day != null && intent.action in setOf(DoseActions.ACTION_DONE, DoseActions.ACTION_SNOOZE, DoseActions.ACTION_SILENCE)) {
            AlarmService.stop(RequestCodes.notificationId(id, minute, LocalDate.ofEpochDay(day)))
        }
        if (intent.action == DoseActions.ACTION_SILENCE) return
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    DoseActions.ACTION_FIRE -> engine.fire(id, minute, day)
                    DoseActions.ACTION_FOLLOW_UP -> day?.let { engine.followUpDue(id, minute, it) }
                    DoseActions.ACTION_SNOOZE -> day?.let { engine.snooze(id, minute, it) }
                    DoseActions.ACTION_DONE -> day?.let { engine.done(id, minute, it) }
                    DoseActions.ACTION_DOWNGRADE -> day?.let { engine.downgrade(id, minute, it) }
                    DoseActions.ACTION_DAY_ROLLOVER -> engine.dayRollover()
                    DoseActions.ACTION_TEST -> engine.test(intent.getBooleanExtra(DoseActions.EXTRA_TEST_ALARM, false))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
