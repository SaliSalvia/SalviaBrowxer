package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.engine.DownloadRecoveryPolicy.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRecoveryPolicyTest {

    private fun action(
        status: String,
        apiLevel: Int = 33,
        isExecuting: Boolean = false,
        hasPlatformWork: Boolean = false,
    ) = DownloadRecoveryPolicy.actionFor(status, apiLevel, isExecuting, hasPlatformWork)

    @Test
    fun `queued work is re-enqueued only where the platform allows it silently`() {
        assertEquals(Action.RESCHEDULE_WORK, action("QUEUED", apiLevel = 24))
        assertEquals(Action.RESCHEDULE_WORK, action("QUEUED", apiLevel = 33))
        // API 34+ user-initiated jobs must be recreated from a user-visible action.
        assertEquals(Action.PAUSE_FOR_USER_RESUME, action("QUEUED", apiLevel = 34))
        assertEquals(Action.PAUSE_FOR_USER_RESUME, action("QUEUED", apiLevel = 36))
    }

    @Test
    fun `a live owner always wins`() {
        assertEquals(Action.KEEP_ACTIVE, action("DOWNLOADING", isExecuting = true))
        assertEquals(Action.KEEP_ACTIVE, action("DOWNLOADING", hasPlatformWork = true))
        assertEquals(Action.KEEP_ACTIVE, action("QUEUED", apiLevel = 34, hasPlatformWork = true))
        assertEquals(Action.KEEP_ACTIVE, action("QUEUED", apiLevel = 33, isExecuting = true))
    }

    @Test
    fun `interrupted transfers are parked but never discarded`() {
        assertEquals(Action.PAUSE_FOR_USER_RESUME, action("DOWNLOADING", apiLevel = 24))
        assertEquals(Action.PAUSE_FOR_USER_RESUME, action("DOWNLOADING", apiLevel = 34))
    }

    @Test
    fun `terminal and unknown statuses are skipped`() {
        listOf("COMPLETED", "FAILED", "CANCELLED", "PAUSED", "", "SOMETHING_ELSE").forEach { status ->
            assertEquals(status, Action.SKIP, action(status))
            assertEquals(
                status,
                Action.SKIP,
                action(status, apiLevel = 34, isExecuting = true, hasPlatformWork = true),
            )
        }
    }

    @Test
    fun `stored status casing does not change the decision`() {
        assertEquals(action("QUEUED", apiLevel = 33), action("queued", apiLevel = 33))
        assertEquals(action("DOWNLOADING"), action("Downloading"))
    }

    @Test
    fun `startup grace is only needed when a transfer may still be starting`() {
        assertTrue(DownloadRecoveryPolicy.needsStartupGrace(listOf("QUEUED", "DOWNLOADING")))
        assertTrue(DownloadRecoveryPolicy.needsStartupGrace(listOf("downloading")))
        assertFalse(DownloadRecoveryPolicy.needsStartupGrace(listOf("QUEUED", "PAUSED")))
        assertFalse(DownloadRecoveryPolicy.needsStartupGrace(emptyList()))
        assertTrue(DownloadRecoveryPolicy.STARTUP_GRACE_MS in 1L..5_000L)
    }

    @Test
    fun `private leftovers are only rows from a previous process`() {
        val processStart = 1_000_000L
        assertTrue(DownloadRecoveryPolicy.isStalePrivateRecord(processStart - 1L, processStart))
        assertFalse(DownloadRecoveryPolicy.isStalePrivateRecord(processStart, processStart))
        assertFalse(DownloadRecoveryPolicy.isStalePrivateRecord(processStart + 1L, processStart))
    }
}
