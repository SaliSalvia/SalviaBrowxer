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
        if (downloadId <= 0L || action !in setOf(ACTION_PAUSE, ACTION_CANCEL, ACTION_STOP_SAVE)) return

        val pendingResult = goAsync()
        DownloadRuntime.launchMaintenance {
            try {
                val repository = DownloadRuntime.repository(context)
                val download = repository.getDownloadById(downloadId) ?: return@launchMaintenance
                val coordinator = DownloadRuntime.coordinator(context)
                when (action) {
                    ACTION_PAUSE -> coordinator.pause(download)
                    ACTION_STOP_SAVE -> coordinator.stopAndSave(download)
                    ACTION_CANCEL -> coordinator.cancel(download)
                }
            } catch (_: Exception) {
                // A deleted row or a transient scheduler failure must never crash the process
                // from a notification action; the durable row keeps its last known state.
            } finally {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.cancel(DownloadNotificationHelper.notificationId(downloadId))
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.salisalvia.salviabrowxer.action.PAUSE_DOWNLOAD"
        const val ACTION_CANCEL = "com.salisalvia.salviabrowxer.action.CANCEL_DOWNLOAD"
        const val ACTION_STOP_SAVE = "com.salisalvia.salviabrowxer.action.STOP_SAVE_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "download_id"
    }
}
