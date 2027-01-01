package com.salisalvia.salviabrowxer.engine

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Notification actions are processed outside the UI lifecycle so they still
 * work when BrowserActivity is not visible.
 */
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val action = intent?.action ?: return
        val downloadId = intent.getLongExtra(EXTRA_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L ||
            action !in setOf(ACTION_PAUSE, ACTION_RESUME, ACTION_CANCEL, ACTION_STOP_SAVE)
        ) {
            return
        }

        val pendingResult = goAsync()
        DownloadRuntime.launchMaintenance {
            try {
                val repository = DownloadRuntime.repository(context)
                val download = repository.getDownloadById(downloadId) ?: return@launchMaintenance
                val coordinator = DownloadRuntime.coordinator(context)
                when (action) {
                    ACTION_PAUSE -> coordinator.pause(download)
                    ACTION_RESUME -> coordinator.resume(download)
                    ACTION_STOP_SAVE -> coordinator.stopAndSave(download)
                    ACTION_CANCEL -> coordinator.cancel(download)
                }
            } catch (e: Exception) {
                // A deleted row or a transient scheduler failure must never crash the process
                // from a notification action; the durable row keeps its last known state.
                android.util.Log.w(
                    "SalviaDownloads",
                    "Notification action $action failed: ${e.javaClass.simpleName}: ${e.message?.take(200)}",
                )
            } finally {
                val notifications =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                when (action) {
                    // The coordinator has just posted the paused notification on its own id;
                    // the foreground notification is removed by the job-end policy.
                    ACTION_PAUSE -> {
                        Unit
                    }

                    // Resume re-arms the platform scheduler, which posts its own foreground
                    // notification; cancelling the running id here could race that fresh one.
                    ACTION_RESUME -> {
                        notifications?.cancel(DownloadNotificationHelper.pausedNotificationId(downloadId))
                    }

                    else -> {
                        notifications?.cancel(DownloadNotificationHelper.notificationId(downloadId))
                        notifications?.cancel(DownloadNotificationHelper.pausedNotificationId(downloadId))
                    }
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.salisalvia.salviabrowxer.action.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.salisalvia.salviabrowxer.action.RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "com.salisalvia.salviabrowxer.action.CANCEL_DOWNLOAD"
        const val ACTION_STOP_SAVE = "com.salisalvia.salviabrowxer.action.STOP_SAVE_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "download_id"
    }
}
