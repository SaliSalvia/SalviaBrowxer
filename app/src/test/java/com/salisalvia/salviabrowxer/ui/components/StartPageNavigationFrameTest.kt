package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartPageNavigationFrameTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `navigation callback waits for the next compose frame`() =
        runTest {
            val frameClock = ManualFrameClock()
            var navigated = false

            val navigation =
                launch(frameClock) {
                    runAfterNextComposeFrame { navigated = true }
                }

            runCurrent()
            assertFalse("Navigation must not run in the input callback frame", navigated)

            frameClock.sendFrame()
            navigation.join()

            assertTrue("Navigation should run after the next Compose frame", navigated)
        }

    private class ManualFrameClock : MonotonicFrameClock {
        private val nextFrame = CompletableDeferred<Long>()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = onFrame(nextFrame.await())

        fun sendFrame() {
            check(nextFrame.complete(1L)) { "The frame has already been delivered" }
        }
    }
}
