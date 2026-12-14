package com.salisalvia.salviabrowxer.ui.components

import android.content.Context
import android.widget.FrameLayout
import androidx.core.view.children
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Pins the child-order contract of SwipeRefreshLayout that broke the first navigation away
 * from the start page on real devices (PR #52): the constructor inserts the progress
 * spinner as child 0, so the content frame must be resolved by type, never positionally.
 */
@RunWith(RobolectricTestRunner::class)
class SwipeRefreshContentFrameTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `progress spinner is the first child so positional lookup cannot find the frame`() {
        val swipe = SwipeRefreshLayout(context)
        val frame = FrameLayout(context)

        swipe.addView(frame)

        // The library behavior that caused the release ClassCastException
        // ("zs cannot be cast to android.widget.FrameLayout"): child 0 is the spinner,
        // not the content frame added by our factory.
        assertEquals(2, swipe.childCount)
        assertFalse(swipe.getChildAt(0) is FrameLayout)
        assertNotSame(frame, swipe.getChildAt(0))
    }

    @Test
    fun `content frame resolves by type regardless of the spinner`() {
        val swipe = SwipeRefreshLayout(context)
        val frame = FrameLayout(context)
        swipe.addView(frame)

        assertSame(frame, swipe.contentFrame())
        // Resolution is stable across repeated update-block invocations.
        assertSame(frame, swipe.contentFrame())
    }

    @Test
    fun `missing content frame self-heals instead of crashing the update block`() {
        val swipe = SwipeRefreshLayout(context)

        val healed = swipe.contentFrame()

        // Exactly one FrameLayout child exists afterwards and it stays stable.
        assertSame(healed, swipe.children.filterIsInstance<FrameLayout>().single())
        assertSame(healed, swipe.contentFrame())
    }
}
