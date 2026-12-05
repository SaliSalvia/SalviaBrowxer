package com.salisalvia.salviabrowxer.engine

import java.util.concurrent.atomic.AtomicLong

/**
 * Batches blocked-ad and blocked-tracker counts before they are persisted.
 *
 * Request interception runs on WebView callback threads, while persistence goes through
 * DataStore on a background dispatcher. Counting into two atomics and draining them in one
 * write keeps the hot path lock-free; draining atomically means a flush that races with a new
 * block neither loses nor double-counts it.
 */
internal class BlockedStatsAccumulator {
    data class Delta(
        val ads: Long,
        val trackers: Long,
    ) {
        val isEmpty: Boolean get() = ads <= 0L && trackers <= 0L
        val total: Long get() = ads + trackers
    }

    private val pendingAds = AtomicLong(0L)
    private val pendingTrackers = AtomicLong(0L)

    fun recordAd() {
        pendingAds.incrementAndGet()
    }

    fun recordTracker() {
        pendingTrackers.incrementAndGet()
    }

    fun record(isTracker: Boolean) {
        if (isTracker) recordTracker() else recordAd()
    }

    /** Reads and zeroes both counters, so the caller owns exactly these counts. */
    fun drain(): Delta = Delta(ads = pendingAds.getAndSet(0L), trackers = pendingTrackers.getAndSet(0L))
}
