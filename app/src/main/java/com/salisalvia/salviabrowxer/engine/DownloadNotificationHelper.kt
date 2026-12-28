package com.salisalvia.salviabrowxer.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.salisalvia.salviabrowxer.MainActivity
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.DownloadEntity

object DownloadNotificationHelper {
    const val CHANNEL_ID = "salvia_downloads"
    private const val REQUEST_CODE_PAUSE = 1
    private const val REQUEST_CODE_CANCEL = 2
    private const val REQUEST_CODE_STOP_SAVE = 3
    private const val REQUEST_CODE_RESUME = 4
    private const val PERCENT_SCALE = 100
    private const val PERCENT_FACTOR = 100.0

    private data class NotificationState(
        val downloadId: Long,
        val fileName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val isLiveStream: Boolean,
    )

    fun notificationId(downloadId: Long): Int = 10_000 + (downloadId % 1_000_000L).toInt()

    /**
     * Separate id for the paused-state notification: the scheduler removes its own
     * foreground notification on job end, and a shared id would let that removal race
     * away the paused notification posted right after a pause.
     */
    fun pausedNotificationId(downloadId: Long): Int = 20_000 + (downloadId % 1_000_000L).toInt()

    /**
     * Dismissible paused-state notification with a Resume action (plus Stop & Save for
     * live captures). Not ongoing, so the user can swipe it away; the row stays PAUSED
     * in Room either way.
     */
    fun buildPaused(
        context: Context,
        download: DownloadEntity,
    ): Notification {
        ensureChannel(context)
        val state =
            NotificationState(
                downloadId = download.id,
                fileName = download.fileName,
                downloadedBytes = download.downloadedBytes,
                totalBytes = download.totalBytes,
                isLiveStream = download.isLiveStream,
            )
        val hasKnownTotal = state.totalBytes > 0L
        val percent = if (hasKnownTotal) percentOf(state) else 0
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(context.getString(R.string.download_notification_title))
                .setContentText(context.getString(R.string.download_notification_paused_text, state.fileName))
                .setContentIntent(contentIntent(context, state.downloadId))
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(false)
                .setOnlyAlertOnce(true)
                .setProgress(if (hasKnownTotal) PERCENT_SCALE else 0, percent, !hasKnownTotal)
                .addAction(
                    action(
                        context = context,
                        iconRes = android.R.drawable.ic_media_play,
                        labelRes = R.string.download_notification_resume,
                        downloadId = state.downloadId,
                        action = DownloadActionReceiver.ACTION_RESUME,
                    ),
                )
        if (state.isLiveStream) {
            builder.addAction(
                action(
                    context = context,
                    iconRes = android.R.drawable.ic_menu_save,
                    labelRes = R.string.download_notification_stop_and_save,
                    downloadId = state.downloadId,
                    action = DownloadActionReceiver.ACTION_STOP_SAVE,
                ),
            )
        }
        return builder
            .addAction(
                action(
                    context = context,
                    iconRes = android.R.drawable.ic_menu_close_clear_cancel,
                    labelRes = R.string.download_notification_cancel,
                    downloadId = state.downloadId,
                    action = DownloadActionReceiver.ACTION_CANCEL,
                ),
            ).build()
    }

    fun build(
        context: Context,
        downloadId: Long,
        fileName: String,
        isLiveStream: Boolean = false,
    ): Notification = build(context, NotificationState(downloadId, fileName, 0L, -1L, isLiveStream))

    fun build(
        context: Context,
        download: DownloadEntity,
    ): Notification =
        build(
            context,
            NotificationState(
                downloadId = download.id,
                fileName = download.fileName,
                downloadedBytes = download.downloadedBytes,
                totalBytes = download.totalBytes,
                isLiveStream = download.isLiveStream,
            ),
        )

    private fun build(
        context: Context,
        state: NotificationState,
    ): Notification {
        ensureChannel(context)
        val contentIntent = contentIntent(context, state.downloadId)
        val hasKnownTotal = state.totalBytes > 0L
        val percent = if (hasKnownTotal) percentOf(state) else 0
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(context.getString(R.string.download_notification_title))
                .setContentText(textFor(context, state, hasKnownTotal, percent))
                .setContentIntent(contentIntent)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(if (hasKnownTotal) PERCENT_SCALE else 0, percent, !hasKnownTotal)
                .addAction(
                    action(
                        context = context,
                        iconRes = android.R.drawable.ic_media_pause,
                        labelRes = R.string.download_notification_pause,
                        downloadId = state.downloadId,
                        action = DownloadActionReceiver.ACTION_PAUSE,
                    ),
                )
        if (state.isLiveStream) {
            builder.addAction(
                action(
                    context = context,
                    iconRes = android.R.drawable.ic_menu_save,
                    labelRes = R.string.download_notification_stop_and_save,
                    downloadId = state.downloadId,
                    action = DownloadActionReceiver.ACTION_STOP_SAVE,
                ),
            )
        }
        return builder
            .addAction(
                action(
                    context = context,
                    iconRes = android.R.drawable.ic_menu_close_clear_cancel,
                    labelRes = R.string.download_notification_cancel,
                    downloadId = state.downloadId,
                    action = DownloadActionReceiver.ACTION_CANCEL,
                ),
            ).build()
    }

    private fun contentIntent(
        context: Context,
        downloadId: Long,
    ): PendingIntent {
        val openApp =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        return PendingIntent.getActivity(
            context,
            notificationId(downloadId),
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun percentOf(state: NotificationState): Int =
        (
            state.downloadedBytes.coerceAtLeast(0L).toDouble() /
                state.totalBytes.toDouble() * PERCENT_FACTOR
        ).toInt().coerceIn(0, PERCENT_SCALE)

    private fun textFor(
        context: Context,
        state: NotificationState,
        hasKnownTotal: Boolean,
        percent: Int,
    ): String =
        if (hasKnownTotal) {
            context.getString(R.string.download_notification_progress, state.fileName, percent)
        } else {
            context.getString(R.string.download_notification_text, state.fileName)
        }

    private fun action(
        context: Context,
        iconRes: Int,
        labelRes: Int,
        downloadId: Long,
        action: String,
    ): NotificationCompat.Action =
        NotificationCompat.Action
            .Builder(
                iconRes,
                context.getString(labelRes),
                actionPendingIntent(context, downloadId, action),
            ).build()

    private fun actionPendingIntent(
        context: Context,
        downloadId: Long,
        action: String,
    ): PendingIntent {
        val offset =
            when (action) {
                DownloadActionReceiver.ACTION_PAUSE -> REQUEST_CODE_PAUSE
                DownloadActionReceiver.ACTION_STOP_SAVE -> REQUEST_CODE_STOP_SAVE
                DownloadActionReceiver.ACTION_RESUME -> REQUEST_CODE_RESUME
                else -> REQUEST_CODE_CANCEL
            }
        val intent =
            Intent(context, DownloadActionReceiver::class.java).apply {
                this.action = action
                putExtra(DownloadActionReceiver.EXTRA_DOWNLOAD_ID, downloadId)
            }
        return PendingIntent.getBroadcast(
            context,
            notificationId(downloadId) + offset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.download_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.download_notification_channel)
                setShowBadge(false)
            },
        )
    }
}
