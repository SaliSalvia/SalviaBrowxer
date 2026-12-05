package com.salisalvia.salviabrowxer.engine

/**
 * Pure, process-start decisions for durable download rows.
 *
 * The download lifecycle must not depend on a ViewModel or on the browser UI being
 * composed: after a process death, Room rows are re-examined here and either handed
 * back to the platform scheduler, kept with their live owner, or parked in PAUSED so
 * the user's explicit Resume stays authoritative. Staged part files are never
 * discarded by this policy.
 */
internal object DownloadRecoveryPolicy {
    /**
     * Grace window that lets a scheduler-started executor register itself after process
     * start before a DOWNLOADING row is treated as abandoned.
     */
    const val STARTUP_GRACE_MS = 1_500L

    internal enum class Action {
        /** A live in-process executor or a pending platform job already owns the row. */
        KEEP_ACTIVE,

        /** WorkManager can safely re-enqueue this row without any user interaction. */
        RESCHEDULE_WORK,

        /** Keep the staged bytes and wait for an explicit user Resume. */
        PAUSE_FOR_USER_RESUME,

        /** Terminal (or unknown) row: nothing to recover. */
        SKIP,
    }

    fun actionFor(
        status: String,
        apiLevel: Int,
        isExecuting: Boolean,
        hasPlatformWork: Boolean,
    ): Action =
        when (status.uppercase()) {
            STATUS_QUEUED -> {
                when {
                    isExecuting || hasPlatformWork -> {
                        Action.KEEP_ACTIVE
                    }

                    // A user-initiated job (API 34+) must be created from a user-visible action,
                    // so it is parked for Resume instead of being recreated silently. WorkManager
                    // (API 24–33) has no such rule and is safe to re-enqueue.
                    DownloadSchedulerPolicy.shouldRescheduleQueuedWorkOnAppStart(apiLevel) -> {
                        Action.RESCHEDULE_WORK
                    }

                    else -> {
                        Action.PAUSE_FOR_USER_RESUME
                    }
                }
            }

            STATUS_DOWNLOADING -> {
                if (isExecuting || hasPlatformWork) Action.KEEP_ACTIVE else Action.PAUSE_FOR_USER_RESUME
            }

            else -> {
                Action.SKIP
            }
        }

    /** True when a private row predates this process and is therefore a leftover. */
    fun isStalePrivateRecord(
        createdAt: Long,
        processStartedAt: Long,
    ): Boolean = createdAt < processStartedAt

    /** The grace window is only useful when an interrupted transfer may still be starting. */
    fun needsStartupGrace(statuses: Collection<String>): Boolean = statuses.any { it.equals(STATUS_DOWNLOADING, ignoreCase = true) }

    const val STATUS_QUEUED = "QUEUED"
    const val STATUS_DOWNLOADING = "DOWNLOADING"
}
