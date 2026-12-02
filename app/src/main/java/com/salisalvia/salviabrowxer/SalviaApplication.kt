package com.salisalvia.salviabrowxer

import android.app.Application
import com.salisalvia.salviabrowxer.engine.DownloadLifecycle

/**
 * Owns work that must run once per process, independently of any Activity or ViewModel:
 * download recovery, stale private-download cleanup, and expired request-context pruning.
 */
class SalviaApplication : Application() {

    override fun onCreate() {
        val processStartedAt = System.currentTimeMillis()
        super.onCreate()
        DownloadLifecycle.bootstrap(this, processStartedAt)
    }
}
