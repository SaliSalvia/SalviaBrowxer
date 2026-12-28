package com.salisalvia.salviabrowxer.engine

import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.webkit.CookieManager
import androidx.annotation.RequiresApi
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.salisalvia.salviabrowxer.data.local.BrowserRepository
import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import com.salisalvia.salviabrowxer.data.local.MediaDownloadRequestContextEntity
import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Durable facade between the existing Download UI and the platform schedulers.
 *
 * Room is the source of truth. Normal downloads are executed by UIDT jobs on
 * API 34+ and WorkManager foreground workers on API 24–33. Private downloads
 * stay inside the live private WebView profile and are intentionally ephemeral.
 */
class DownloadCoordinator(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val repository: BrowserRepository = DownloadRuntime.repository(appContext)
    private val manager: MediaDownloadManager = DownloadRuntime.manager(appContext)
    private val workManager: WorkManager = WorkManager.getInstance(appContext)
    private val jobScheduler: JobScheduler? =
        appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler

    suspend fun enqueue(
        fileName: String,
        quality: MediaQualityOption,
        sourcePageUrl: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        isIncognito: Boolean,
        isDesktopMode: Boolean,
        requestHeadersByOrigin: Map<String, Map<String, String>> = emptyMap(),
    ): Long =
        withContext(Dispatchers.IO) {
            require(quality.isVerifiedDownloadSource) {
                "Download sources must use absolute HTTP(S) URLs"
            }
            val id =
                manager.createDownloadRecord(
                    fileName = fileName,
                    quality = quality,
                    sourcePageUrl = sourcePageUrl,
                    isIncognito = isIncognito,
                    isDesktopMode = isDesktopMode,
                )

            try {
                val encodedHeaders = MediaRequestHeaderPolicy.encodeContext(requestHeadersByOrigin)
                if (isIncognito) {
                    // Private request metadata stays in this call's memory only; never in Room.
                    manager.executePersistedDownloadAsync(
                        downloadId = id,
                        userAgent = userAgent,
                        sessionCookieManager = sessionCookieManager,
                        allowGlobalCookieFallback = false,
                        requestHeaderContextOverride = MediaRequestHeaderPolicy.decodeContext(encodedHeaders),
                    )
                } else {
                    if (encodedHeaders.isNotBlank()) {
                        repository.cleanupExpiredMediaRequestContexts()
                        repository.saveMediaRequestContext(
                            MediaDownloadRequestContextEntity(
                                downloadId = id,
                                contextData = encodedHeaders,
                                expiresAt = System.currentTimeMillis() + 30L * 60L * 1000L,
                            ),
                        )
                    }
                    scheduleNormalDownload(id, replaceExisting = false)
                }
            } catch (error: Exception) {
                repository.deleteMediaRequestContext(id)
                repository.updateDownloadStatus(id, "FAILED")
                throw error
            }
            id
        }

    suspend fun pause(download: DownloadEntity) =
        withContext(Dispatchers.IO) {
            manager.pauseDownloadAndWait(download)
            cancelScheduledWork(download.id)
            // Keep a dismissible Resume affordance in the shade after the foreground
            // notification is torn down with the job.
            notifyPaused(download)
        }

    suspend fun resume(
        download: DownloadEntity,
        privateCookieManager: CookieManager? = null,
        privateUserAgent: String? = null,
        privateRequestHeadersByOrigin: Map<String, Map<String, String>> = emptyMap(),
    ) = withContext(Dispatchers.IO) {
        cancelPausedNotification(download.id)
        manager.markDownloadQueued(download.id)
        if (download.isIncognito) {
            if (privateCookieManager == null || privateUserAgent.isNullOrBlank()) {
                repository.updateDownloadStatus(download.id, "PAUSED")
                return@withContext
            }
            manager.resumeDownload(
                download = download,
                userAgent = privateUserAgent,
                sessionCookieManager = privateCookieManager,
                allowGlobalCookieFallback = false,
                requestHeaderContextOverride = privateRequestHeadersByOrigin,
            )
        } else {
            // WorkManager may still be completing a cancelled generation; replace it.
            // UIDT uses the stable JobScheduler ID and must not replace a live transfer.
            scheduleNormalDownload(
                download.id,
                replaceExisting = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            )
        }
    }

    suspend fun cancel(download: DownloadEntity) =
        withContext(Dispatchers.IO) {
            manager.cancelDownloadAndWait(download)
            cancelScheduledWork(download.id)
            cancelPausedNotification(download.id)
        }

    /** Stops a live recording, publishes the captured segments, and clears retry work. */
    suspend fun stopAndSave(download: DownloadEntity) =
        withContext(Dispatchers.IO) {
            manager.stopAndSaveLiveRecording(download.id)
            cancelScheduledWork(download.id)
            cancelPausedNotification(download.id)
        }

    /**
     * Removes a download record. Any running transfer and its staging data are always
     * discarded; the published file is deleted too when [deleteFile] is true, so "delete"
     * never leaves orphaned files behind in Downloads.
     */
    suspend fun delete(
        download: DownloadEntity,
        deleteFile: Boolean,
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (download.status != "COMPLETED") {
                manager.cancelDownloadAndWait(download)
                cancelScheduledWork(download.id)
            }
            val fileRemoved =
                !deleteFile ||
                    DownloadFileAccess.deletePublishedFile(appContext, download.localUri, download.fileName)
            repository.deleteMediaRequestContext(download.id)
            repository.deleteDownload(download.id)
            fileRemoved
        }

    suspend fun clearIncognitoDownloads() {
        manager.clearIncognitoDownloads()
    }

    /**
     * Reattaches durable Room rows to the platform scheduler after process start.
     *
     * Runs from [DownloadLifecycle] on the process scope, not from a ViewModel, so a
     * pending transfer is recovered even when the browser UI is never opened. A row owned
     * by a live executor or a pending platform job is left alone; a DOWNLOADING row with
     * no owner is parked in PAUSED rather than silently restarted, so the user's explicit
     * stop survives process death. Staged part files are always retained, so Resume
     * continues from the stored offset.
     */
    suspend fun recoverPendingDownloads() =
        withContext(Dispatchers.IO) {
            val pending = repository.getPendingNormalDownloads()
            if (pending.isEmpty()) return@withContext
            if (DownloadRecoveryPolicy.needsStartupGrace(pending.map { it.status })) {
                // One bounded wait for the whole batch, so recovery cost does not grow with
                // the number of queued rows.
                delay(DownloadRecoveryPolicy.STARTUP_GRACE_MS)
            }
            pending.forEach { download ->
                // A live capture whose stop-and-save intent outlived the process must be
                // finalized from its persisted session, never re-recorded from the live edge.
                if (download.isLiveStream && manager.hasPersistedFinalizeRequest(download.id)) {
                    manager.finalizePersistedLiveCapture(download.id)
                    return@forEach
                }
                when (
                    DownloadRecoveryPolicy.actionFor(
                        status = download.status,
                        apiLevel = Build.VERSION.SDK_INT,
                        isExecuting = manager.isDownloadExecuting(download.id),
                        hasPlatformWork = hasPlatformWork(download.id),
                    )
                ) {
                    DownloadRecoveryPolicy.Action.RESCHEDULE_WORK -> {
                        scheduleNormalDownload(download.id, replaceExisting = false)
                    }

                    DownloadRecoveryPolicy.Action.PAUSE_FOR_USER_RESUME -> {
                        // Non-terminal only: a transfer that finished during the grace window
                        // must never be rewritten to PAUSED.
                        repository.updateDownloadStatusIfNonTerminal(download.id, "PAUSED")
                    }

                    DownloadRecoveryPolicy.Action.KEEP_ACTIVE,
                    DownloadRecoveryPolicy.Action.SKIP,
                    -> {
                        Unit
                    }
                }
            }
        }

    private suspend fun scheduleNormalDownload(
        downloadId: Long,
        replaceExisting: Boolean,
    ) {
        val download = repository.getDownloadById(downloadId) ?: return
        if (download.isIncognito) return

        when (DownloadSchedulerPolicy.backendForSdk(Build.VERSION.SDK_INT)) {
            DownloadSchedulerBackend.USER_INITIATED_JOB -> {
                // JobInfo#setUserInitiated and JobService#setNotification(int, Notification, int)
                // only exist on API 34+. backendForSdk already guarantees that, but the explicit
                // guard keeps the call sites verifiable (and lint-clean) for minSdk 24.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    scheduleUserInitiatedTransfer(download, replaceExisting)
                } else {
                    scheduleWorkManager(download, replaceExisting)
                }
            }

            DownloadSchedulerBackend.WORK_MANAGER -> {
                scheduleWorkManager(download, replaceExisting)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun scheduleUserInitiatedTransfer(
        download: DownloadEntity,
        replaceExisting: Boolean,
    ) {
        val scheduler = jobScheduler ?: throw IllegalStateException("JobScheduler is unavailable")
        val jobId = jobIdFor(download.id)
        if (!replaceExisting && scheduler.getPendingJob(jobId) != null) return
        if (replaceExisting) scheduler.cancel(jobId)

        val extras =
            PersistableBundle().apply {
                putLong(DownloadUidtJobService.EXTRA_DOWNLOAD_ID, download.id)
                putString(DownloadUidtJobService.EXTRA_FILE_NAME, download.fileName)
                putBoolean(DownloadUidtJobService.EXTRA_IS_LIVE, download.isLiveStream)
            }
        val builder =
            JobInfo
                .Builder(
                    jobId,
                    ComponentName(appContext, DownloadUidtJobService::class.java),
                ).setUserInitiated(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExtras(extras)

        if (download.totalBytes > 0L) {
            builder.setEstimatedNetworkBytes(download.totalBytes, 0L)
        }

        val result = scheduler.schedule(builder.build())
        if (result != JobScheduler.RESULT_SUCCESS) {
            throw IllegalStateException("Android did not accept the user-initiated download job")
        }
    }

    private fun scheduleWorkManager(
        download: DownloadEntity,
        replaceExisting: Boolean,
    ) {
        val request =
            OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(workDataOf(DownloadWorker.KEY_DOWNLOAD_ID to download.id))
                .setConstraints(
                    Constraints
                        .Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10L, TimeUnit.SECONDS)
                .build()

        workManager.enqueueUniqueWork(
            DownloadSchedulerPolicy.uniqueWorkName(download.id),
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    private fun hasPlatformWork(downloadId: Long): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            jobScheduler?.getPendingJob(jobIdFor(downloadId)) != null
        } else {
            runCatching {
                workManager
                    .getWorkInfosForUniqueWork(DownloadSchedulerPolicy.uniqueWorkName(downloadId))
                    .get(5, TimeUnit.SECONDS)
                    .any { !it.state.isFinished }
            }.getOrDefault(false)
        }

    private fun cancelScheduledWork(downloadId: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            jobScheduler?.cancel(jobIdFor(downloadId))
        } else {
            workManager.cancelUniqueWork(DownloadSchedulerPolicy.uniqueWorkName(downloadId))
        }
    }

    private fun jobIdFor(downloadId: Long): Int = DownloadSchedulerPolicy.jobIdFor(downloadId)

    /** Posts the dismissible paused notification on its dedicated id. */
    private fun notifyPaused(download: DownloadEntity) {
        runCatching {
            val manager =
                appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            manager.notify(
                DownloadNotificationHelper.pausedNotificationId(download.id),
                DownloadNotificationHelper.buildPaused(appContext, download),
            )
        }
    }

    private fun cancelPausedNotification(downloadId: Long) {
        runCatching {
            val manager =
                appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            manager.cancel(DownloadNotificationHelper.pausedNotificationId(downloadId))
        }
    }
}
