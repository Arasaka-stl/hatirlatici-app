package org.hatirlatici.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.hatirlatici.R
import org.hatirlatici.domain.model.Reminder
import org.hatirlatici.ui.MainActivity
import org.hatirlatici.ui.alarm.AlarmActivity
import java.time.LocalDate
import java.time.LocalTime

enum class NotifyMode { NORMAL, ALARM, SILENT }

class Notifier(private val context: Context) {
    companion object {
        // v2: channels can't be changed once created, and the first ones came out silent on Honor/MagicOS.
        const val CH_REMINDERS = "reminders_v2"
        const val CH_ALARM = "alarm_v2"
        const val CH_SILENT = "silent"
        const val CH_STOCK = "stock"
        private val OLD_CHANNELS = listOf("reminders", "alarm")
        const val EXTRA_TITLE = "title"
    }

    private val nm = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        OLD_CHANNELS.forEach { runCatching { nm.deleteNotificationChannel(it) } }
        val pattern = longArrayOf(0, 500, 250, 500)
        val reminders = NotificationChannel(CH_REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            enableVibration(true)
            vibrationPattern = pattern
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // The alarm's sound and vibration come from AlarmService (alarm volume), so the channel itself is quiet.
        val alarm = NotificationChannel(CH_ALARM, context.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(
            listOf(
                reminders,
                alarm,
                NotificationChannel(CH_SILENT, context.getString(R.string.channel_silent), NotificationManager.IMPORTANCE_LOW).apply {
                    setSound(null, null); enableVibration(false)
                },
                NotificationChannel(CH_STOCK, context.getString(R.string.channel_stock), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    private fun action(action: String, r: Reminder, minute: Int, date: LocalDate, request: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, request,
            Intent(context, ReminderReceiver::class.java).setAction(action)
                .putExtra(DoseActions.EXTRA_REMINDER_ID, r.id)
                .putExtra(DoseActions.EXTRA_MINUTE, minute)
                .putExtra(DoseActions.EXTRA_EPOCH_DAY, date.toEpochDay()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun showDose(r: Reminder, date: LocalDate, slot: LocalTime, mode: NotifyMode, alarmMaxMinutes: Int = 5) {
        // Notifications switched off: a plain reminder can't show, but a persistent alarm still rings (its
        // service may run without a visible notification) and opens its screen when allowed.
        if (mode != NotifyMode.ALARM && !NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val minute = slot.hour * 60 + slot.minute
        val id = RequestCodes.notificationId(r.id, minute, date)
        if (mode != NotifyMode.ALARM) AlarmService.stop(id)
        val n = buildDose(r, date, minute, id, mode, if (mode == NotifyMode.ALARM) CH_ALARM else null)
        runCatching { nm.notify(id, n) }
        if (mode == NotifyMode.ALARM && !AlarmService.start(context, id, n, alarmMaxMinutes, alarmScreen(r, minute, date))) {
            // The system refused the ringing service: fall back to a notification that rings on its own.
            runCatching { nm.notify(id, buildDose(r, date, minute, id, mode, CH_REMINDERS)) }
        }
    }

    private fun buildDose(r: Reminder, date: LocalDate, minute: Int, id: Int, mode: NotifyMode, channelOverride: String?): Notification {
        val text = listOfNotNull(r.dose, r.note).joinToString(" · ").ifBlank { context.getString(R.string.notif_default_text) }
        val open = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val channel = channelOverride ?: when (mode) { NotifyMode.ALARM -> CH_ALARM; NotifyMode.SILENT -> CH_SILENT; NotifyMode.NORMAL -> CH_REMINDERS }
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(r.title)
            .setContentText(text)
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(if (mode == NotifyMode.ALARM) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (mode == NotifyMode.SILENT) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
            .setOnlyAlertOnce(false)
            .addAction(0, context.getString(R.string.action_done), action(DoseActions.ACTION_DONE, r, minute, date, id * 2 + 1))
            .addAction(0, context.getString(R.string.action_snooze), action(DoseActions.ACTION_SNOOZE, r, minute, date, id * 2 + 2))
        if (mode == NotifyMode.ALARM) {
            val full = PendingIntent.getActivity(
                context, id, alarmScreen(r, minute, date),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            // Tapping opens the alarm screen; swiping it away silences the alarm (the dose stays open).
            b.setFullScreenIntent(full, true).setContentIntent(full).setOngoing(true)
                .setDeleteIntent(action(DoseActions.ACTION_SILENCE, r, minute, date, id * 2 + 3))
        }
        return b.build()
    }

    fun alarmScreen(r: Reminder, minute: Int, date: LocalDate): Intent =
        Intent(context, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            .putExtra(DoseActions.EXTRA_REMINDER_ID, r.id)
            .putExtra(DoseActions.EXTRA_MINUTE, minute)
            .putExtra(DoseActions.EXTRA_EPOCH_DAY, date.toEpochDay())
            .putExtra(EXTRA_TITLE, r.title)

    fun cancelDose(reminderId: Long, minute: Int, date: LocalDate) {
        val id = RequestCodes.notificationId(reminderId, minute, date)
        AlarmService.stop(id)
        nm.cancel(id)
    }

    /** Settings "try it" button: a dose-like notification (or alarm) for a reminder that doesn't exist. */
    fun showTest(alarm: Boolean, now: java.time.LocalDateTime) {
        val r = Reminder(
            id = 0, title = context.getString(R.string.test_title), categoryId = 0,
            recurrence = org.hatirlatici.domain.model.Recurrence.Daily, times = listOf(now.toLocalTime().withSecond(0).withNano(0)),
            startDate = now.toLocalDate(), endDate = null, pausedUntil = null, persistentAlarm = alarm,
            dose = null, note = context.getString(R.string.test_text), stockCount = null,
        )
        showDose(r, now.toLocalDate(), r.times.single(), if (alarm) NotifyMode.ALARM else NotifyMode.NORMAL, alarmMaxMinutes = 1)
    }

    fun showStockWarning(r: Reminder, daysLeft: Int) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(context, CH_STOCK)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(context.getString(R.string.stock_warning_title, r.title))
            .setContentText(context.resources.getQuantityString(R.plurals.stock_warning_text, r.stockCount ?: 0, r.stockCount ?: 0, daysLeft))
            .setAutoCancel(true)
            .build()
        nm.notify(RequestCodes.stockNotificationId(r.id), n)
    }
}
