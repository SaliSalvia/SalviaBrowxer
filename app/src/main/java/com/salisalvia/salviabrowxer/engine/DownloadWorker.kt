package com.salisalvia.salviabrowxer.engine

import android.content.pm.ServiceInfo
import android.os.Build
import android.webkit.CookieManager
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compatibility executor for API 24–33. API 34+ user-initiated transfers are
 * scheduled by DownloadUidtJobService instead, avoiding Android 16 job quotas
 * applied to long-running foreground workers.
 */
class DownloadWorker(
    appContext: android.content.Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1L)
        if (downloadId <= 0L) return Result.failure()

        val repository = DownloadRuntime.repository(applicationContext)
        val manager = DownloadRuntime.manager(applicationContext)
        val download = repository.getDownloadById(downloadId) ?: return Result.failure()

        if (download.isIncognito) {
            // Private transfers are intentionally never persisted in WorkManager.
            return Result.failure()
        }

        when (download.status) {
            "COMPLETED" -> return Result.success()
            "CANCELLED", "FAILED", "PAUSED" -> return Result.success()
        }

        try {
            setForeground(createForegroundInfo(download))
            val userAgent =
                WebViewConfigurator.resolveUserAgent(
                    applicationContext,
                    desktopMode = download.isDesktopMode,
                )
            // A supervisor child: a notification/collector failure (for example a rejected
            // foreground update) must never cancel the download itself.
            val progressJob =
                CoroutineScope(SupervisorJob(currentCoroutineContext()[Job]) + Dispatchers.Default).launch {
                    // Throttled: Room emits on every progress write, but the notification is only
                    // refreshed when the visible state changes, at most once per second.
                    var lastUpdateAt = 0L
                    var lastStatus = ""
                    var lastPercent = -1L
                    repository.downloads.collect { rows ->
                        rows.firstOrNull { it.id == downloadId }?.let { latest ->
                            val now = System.currentTimeMillis()
                            val percent = if (latest.totalBytes > 0L) latest.downloadedBytes * 100L / latest.totalBytes else -1L
                            val statusChanged = latest.status != lastStatus
                            if (statusChanged || (percent != lastPercent && now - lastUpdateAt >= 1_000L)) {
                                lastUpdateAt = now
                                lastStatus = latest.status
                                lastPercent = percent
                                runCatching { setForeground(createForegroundInfo(latest)) }
                            }
                        }
                    }
                }
            try {
                val result =
                    manager.executePersistedDownload(
                        downloadId = download.id,
                        userAgent = userAgent,
                        sessionCookieManager = CookieManager.getInstance(),
                        allowGlobalCookieFallback = true,
                        cancelTransferWhenCallerCancelled = false,
                    )
                return when (result?.status) {
                    "COMPLETED" -> Result.success()
                    "FAILED", "CANCELLED" -> Result.failure()
                    "PAUSED" -> Result.success()
                    else -> Result.retry()
                }
            } finally {
                progressJob.cancelAndJoin()
            }
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) {
                manager.stopForSystemRetry(downloadId)
            }
            throw cancelled
        } catch (_: Exception) {
            val latest = repository.getDownloadById(downloadId)
            return if (latest?.status in setOf("COMPLETED", "FAILED", "CANCELLED", "PAUSED")) {
                if (latest?.status == "COMPLETED") Result.success() else Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    private fun createForegroundInfo(download: DownloadEntity): ForegroundInfo {
        val notification = DownloadNotificationHelper.build(applicationContext, download)
        val id = DownloadNotificationHelper.notificationId(download.id)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    companion object {
        const val KEY_DOWNLOAD_ID = "salvia_download_id"

        fun uniqueWorkName(downloadId: Long) = "salvia-download-$downloadId"
    }
}
