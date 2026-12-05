package com.salisalvia.salviabrowxer.engine

import android.content.Context
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-level owner of the download lifecycle.
 *
 * Called once from [com.salisalvia.salviabrowxer.SalviaApplication.onCreate], so queued
 * transfers are re-attached to JobScheduler/WorkManager and abandoned private rows are
 * cleaned up even when the browser UI is never opened. It runs on the process-wide
 * [DownloadRuntime] scope, never on a ViewModel scope, and is idempotent.
 */
object DownloadLifecycle {
    private val bootstrapped = AtomicBoolean(false)

    /**
     * @param processStartedAt wall-clock time captured at process start; private rows
     * created before it belong to a previous process and are discarded.
     */
    fun bootstrap(
        context: Context,
        processStartedAt: Long,
    ) {
        if (!bootstrapped.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        DownloadRuntime.launchMaintenance {
            // Startup maintenance must never take the app down: a failure here only means
            // the user's explicit Resume action is needed.
            runCatching {
                val repository = DownloadRuntime.repository(appContext)
                repository.cleanupExpiredMediaRequestContexts()
                DownloadRuntime
                    .manager(appContext)
                    .clearIncognitoDownloads(staleBefore = processStartedAt)
                DownloadRuntime.coordinator(appContext).recoverPendingDownloads()
            }
        }
    }
}
