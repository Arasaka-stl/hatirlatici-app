package org.hatirlatici.alarm

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat

/**
 * Rings a persistent alarm itself: alarm ringtone on the alarm volume stream, looping vibration and a wake
 * lock, as a foreground service. Phone makers (Honor/MagicOS) often mute or tame a notification channel's
 * sound, so the alarm doesn't rely on it. Stops when every ringing dose is done, snoozed, downgraded or
 * missed, and on its own after [EXTRA_MAX_MINUTES].
 */
class AlarmService : Service() {
    companion object {
        const val ACTION_START = "org.hatirlatici.ALARM_START"
        const val EXTRA_NOTIFICATION = "notification"
        const val EXTRA_NOTIFICATION_ID = "notificationId"
        const val EXTRA_MAX_MINUTES = "maxMinutes"
        const val EXTRA_ACTIVITY = "activity"

        @Volatile private var running: AlarmService? = null
        @Volatile private var currentScreen: Intent? = null
        private val main = Handler(Looper.getMainLooper())

        /** Starts ringing for [notification] (already posted under [id]). False if the system refused. */
        fun start(context: Context, id: Int, notification: Notification, maxMinutes: Int, screen: Intent? = null): Boolean = try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, AlarmService::class.java).setAction(ACTION_START)
                    .putExtra(EXTRA_NOTIFICATION_ID, id)
                    .putExtra(EXTRA_NOTIFICATION, notification)
                    .putExtra(EXTRA_MAX_MINUTES, maxMinutes)
                    .putExtra(EXTRA_ACTIVITY, screen),
            )
            true
        } catch (e: Exception) {
            false
        }

        /** Stops ringing for the dose shown under notification [id]; the notification itself is left alone. */
        fun stop(id: Int) = onMain { running?.stopFor(id) }

        /** Stops every ringing alarm right away (alarm screen buttons). */
        fun stopAll() = onMain { running?.stopAll() }

        /** The alarm screen of the dose ringing now, if any (the app reopens it when launched). */
        fun ringingScreen(): Intent? = if (running?.ringing?.isNotEmpty() == true) currentScreen else null

        private fun onMain(block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
        }
    }

    private val ringing = mutableSetOf<Int>()
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val timeout = Runnable { stopAll() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra(EXTRA_NOTIFICATION_ID, 0) ?: 0
        val n = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_NOTIFICATION, Notification::class.java) }
        if (intent?.action != ACTION_START || n == null) {
            if (ringing.isEmpty()) stopSelf(startId)
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0
        try {
            ServiceCompat.startForeground(this, id, n, type)
        } catch (e: Exception) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        running = this
        ringing += id
        val maxMinutes = intent.getIntExtra(EXTRA_MAX_MINUTES, 5).coerceAtLeast(1)
        startRinging(maxMinutes)
        IntentCompat.getParcelableExtra(intent, EXTRA_ACTIVITY, Intent::class.java)?.let { screen ->
            currentScreen = screen
            // With "display over other apps" the alarm screen may open from the background, also when the
            // phone is unlocked (the full-screen notification alone only shows a banner then).
            if (Settings.canDrawOverlays(this)) {
                runCatching { startActivity(Intent(screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
        main.removeCallbacks(timeout)
        main.postDelayed(timeout, maxMinutes * 60_000L)
        return START_NOT_STICKY
    }

    private fun startRinging(maxMinutes: Int) {
        // One lock, renewed on each new alarm so it lasts as long as the (reset) ring timeout, never longer.
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hatirlatici:alarm")
            ?.apply { setReferenceCounted(false); acquire(maxMinutes * 60_000L + 10_000L) }
        if (player == null) {
            // MediaPlayer plays inside this process, so stop() (and the process dying) always silences it.
            // Ringtone may hand playback to the system, where it can outlive us and never stop.
            val uris = listOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE, RingtoneManager.TYPE_NOTIFICATION)
                .mapNotNull { RingtoneManager.getActualDefaultRingtoneUri(this, it) ?: RingtoneManager.getDefaultUri(it) }
            for (uri in uris) {
                player = runCatching {
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                        )
                        setDataSource(this@AlarmService, uri)
                        isLooping = true
                        prepare()
                        start()
                    }
                }.getOrNull()
                if (player != null) break
            }
        }
        if (vibrator == null) {
            vibrator = runCatching {
                val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java)?.defaultVibrator
                else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
                @Suppress("DEPRECATION")
                v?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 800, 400, 800, 1200), 0),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
                v
            }.getOrNull()
        }
    }

    private fun stopFor(id: Int) {
        ringing -= id
        if (ringing.isEmpty()) stopAll()
    }

    private fun stopAll() {
        ringing.clear()
        currentScreen = null
        main.removeCallbacks(timeout)
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        // DETACH: the dose notification stays; whoever stopped us cancels or re-posts it.
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    override fun onDestroy() {
        if (running === this) running = null
        if (ringing.isNotEmpty()) stopAll()
        super.onDestroy()
    }
}
