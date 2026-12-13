package org.hatirlatici.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Glance redraws widgets through WorkManager. When WorkManager runs out of queued work it switches one of its
 * receivers off, Android reports that as a package change, launchers answer with "update your widgets", and the
 * redraw queues new work: a loop that keeps the phone busy. One idle job parked ten years ahead keeps WorkManager
 * from ever running dry, so the loop can't start. It never runs and costs nothing.
 */
object WidgetKeepAlive {
    private const val NAME = "widget_keep_alive"

    fun ensure(context: Context) {
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME, ExistingWorkPolicy.KEEP,
                OneTimeWorkRequest.Builder(IdleWorker::class.java).setInitialDelay(3650, TimeUnit.DAYS).build(),
            )
        }
    }
}

class IdleWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = Result.success()
}
