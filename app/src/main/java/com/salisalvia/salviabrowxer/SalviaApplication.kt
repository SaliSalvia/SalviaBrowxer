package com.salisalvia.salviabrowxer

import android.app.Application
import android.os.Build
import android.os.StrictMode
import com.salisalvia.salviabrowxer.engine.CrashLogStore
import com.salisalvia.salviabrowxer.engine.DownloadLifecycle
import java.io.File

/**
 * Owns work that must run once per process, independently of any Activity or ViewModel:
 * download recovery, stale private-download cleanup, expired request-context pruning, and the
 * local crash record.
 */
class SalviaApplication : Application() {
    override fun onCreate() {
        val processStartedAt = System.currentTimeMillis()
        super.onCreate()
        installCrashLogger()
        if (BuildConfig.DEBUG) enableStrictMode()
        DownloadLifecycle.bootstrap(this, processStartedAt)
    }

    /**
     * Writes uncaught exceptions to a private local file before the default handler kills the
     * process. Local only: entries are never sent anywhere, and a logging failure never replaces
     * the original crash.
     */
    private fun installCrashLogger() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        val crashDirectory = File(filesDir, "crash-logs")
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { CrashLogStore.write(crashDirectory, thread.name, throwable) }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    /** Debug-only diagnostics: disk, network and leaked-closeable warnings in logcat. */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy
                .Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .detectCustomSlowCalls()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy
                .Builder()
                .detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects()
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) detectUntaggedSockets()
                }.penaltyLog()
                .build(),
        )
    }
}
