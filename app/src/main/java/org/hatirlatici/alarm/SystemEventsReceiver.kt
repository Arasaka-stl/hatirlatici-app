package org.hatirlatici.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.hatirlatici.container
import kotlinx.coroutines.launch

/**
 * Boot (also the "quick boot" some makers send instead), time or time-zone change, app update, and the exact
 * alarm permission being granted again (Android 12) → restore all alarms.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        ReminderReceiver.scope.launch {
            // Boot and app update can swallow an alarm (phone off at dose time): catch up on those.
            val catchUp = intent.action in setOf(
                Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                "android.intent.action.QUICKBOOT_POWERON", "com.htc.intent.action.QUICKBOOT_POWERON",
            )
            try { context.container.engine.rescheduleAll(catchUp) } finally { pending.finish() }
        }
    }
}
