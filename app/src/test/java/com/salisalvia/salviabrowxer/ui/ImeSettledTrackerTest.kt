package com.salisalvia.salviabrowxer.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The start page is only removed from the composition once the soft keyboard has settled,
 * because detaching inset-consuming subtrees while the IME animates is one of the ways
 * Compose ends up measuring a detached LayoutNode.
 */
class ImeSettledTrackerTest {
    @Test
    fun `requires two consecutive hidden frames`() {
        val tracker = ImeSettledTracker()

        assertFalse("one hidden frame is not a settle signal", tracker.onFrame(imeVisible = false))
        assertTrue(tracker.onFrame(imeVisible = false))
    }

    @Test
    fun `an animating keyboard keeps the gate closed`() {
        val tracker = ImeSettledTracker()

        assertFalse(tracker.onFrame(imeVisible = true))
        assertFalse(tracker.onFrame(imeVisible = false))
        assertFalse("the streak restarts when the IME is visible again", tracker.onFrame(imeVisible = true))
        assertFalse(tracker.onFrame(imeVisible = false))
        assertTrue(tracker.onFrame(imeVisible = false))
    }

    @Test
    fun `a keyboard that was never shown settles at once`() {
        val tracker = ImeSettledTracker(requiredHiddenFrames = 1)

        assertTrue(tracker.onFrame(imeVisible = false))
    }
}
