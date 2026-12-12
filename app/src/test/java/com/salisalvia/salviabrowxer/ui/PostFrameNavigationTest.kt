package com.salisalvia.salviabrowxer.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the fix for "IllegalStateException: LayoutNode should be attached to an owner":
 * a page transition must never run inside the frame that commits the omnibox focus loss.
 */
class PostFrameNavigationTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `navigation waits for the scheduled main-loop turn`() =
        runTest {
            val queue = ArrayDeque<() -> Unit>()
            var navigated = false

            val job =
                launch {
                    awaitPostFrameTurn { action -> queue.addLast(action) }
                    navigated = true
                }

            runCurrent()
            assertFalse("navigation must not run inside the input callback frame", navigated)
            assertEquals(1, queue.size)

            queue.removeFirst().invoke()
            job.join()
            assertTrue("navigation should run once the frame is over", navigated)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a cancelled transition never resumes`() =
        runTest {
            val queue = ArrayDeque<() -> Unit>()
            var navigated = false

            val job =
                launch {
                    awaitPostFrameTurn { action -> queue.addLast(action) }
                    navigated = true
                }

            runCurrent()
            job.cancel()
            runCurrent()
            // The queued main-loop turn still runs, but must not revive a cancelled transition.
            queue.removeFirst().invoke()
            runCurrent()
            assertFalse(navigated)
        }
}
