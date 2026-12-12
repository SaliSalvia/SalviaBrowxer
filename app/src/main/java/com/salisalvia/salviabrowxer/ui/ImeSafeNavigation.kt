package com.salisalvia.salviabrowxer.ui

import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Navigation helpers that keep page transitions away from the two moments Compose cannot
 * tolerate: the frame that applies a focus/IME change, and the frames in which the IME is
 * still animating its window insets.
 *
 * Background: `LayoutNode.requireOwner()` throws
 * `IllegalStateException: LayoutNode should be attached to an owner` when a layout pass measures
 * a node whose owner has already been detached. Two app-side patterns trigger it on Android:
 *
 *  1. Swapping the whole page subtree (start page -> WebView) synchronously from the
 *     text-field IME callback, i.e. in the same frame that also commits the focus loss.
 *  2. Detaching subtrees that consume window insets (the omnibox `statusBarsPadding()`, the
 *     Scaffold content, the bottom bar) while the IME is still animating, because Compose
 *     notifies `ModifierLocal` consumers of the new insets during the measure pass.
 *
 * Both are avoided here: [awaitPostFrameTurn] resumes only after the current frame has been
 * measured, laid out and drawn, and [awaitImeHidden] holds a subtree in the composition until
 * the soft keyboard has fully gone away.
 */

private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

/**
 * Suspends until the current Compose frame is finished, i.e. until the next main-loop message.
 *
 * `withFrameNanos` is *not* enough for this: it resumes inside the frame callback, before that
 * same frame is measured, so a state change made there still lands in the traversal that is
 * committing the focus change. A main-loop message always runs after `ViewRootImpl` finished
 * its measure/layout/draw for the frame.
 *
 * @param scheduler injection point for tests; defaults to the main `Handler`.
 */
internal suspend fun awaitPostFrameTurn(scheduler: ((() -> Unit) -> Unit)? = null) {
    suspendCancellableCoroutine { continuation ->
        val enqueue: (() -> Unit) -> Unit =
            scheduler ?: { action -> mainHandler.post { action() } }
        enqueue { if (continuation.isActive) continuation.resume(Unit) }
    }
}

/** True while the soft keyboard is visible for [view]'s window. */
internal fun isImeVisible(view: View): Boolean {
    val insets = ViewCompat.getRootWindowInsets(view) ?: return false
    return insets.isVisible(WindowInsetsCompat.Type.ime())
}

/**
 * Counts consecutive frames in which the IME was hidden.
 *
 * The keyboard slides away over several frames, so a single "not visible" reading is not a
 * settle signal; two consecutive frames are.
 */
internal class ImeSettledTracker(
    private val requiredHiddenFrames: Int = DEFAULT_REQUIRED_HIDDEN_FRAMES,
) {
    private var hiddenFrames = 0

    /** Feeds one frame and returns true once the IME has stayed hidden long enough. */
    fun onFrame(imeVisible: Boolean): Boolean {
        hiddenFrames = if (imeVisible) 0 else hiddenFrames + 1
        return hiddenFrames >= requiredHiddenFrames
    }

    companion object {
        const val DEFAULT_REQUIRED_HIDDEN_FRAMES = 2
    }
}

/**
 * Suspends until the soft keyboard is hidden and has stayed hidden for two frames.
 *
 * The wait is bounded: if the view detaches or the budget runs out (for example a device
 * without an IME animation), the caller continues instead of hanging.
 */
internal suspend fun awaitImeHidden(
    view: View,
    frameBudget: Int = DEFAULT_IME_FRAME_BUDGET,
) {
    val tracker = ImeSettledTracker()
    repeat(frameBudget) {
        withFrameNanos { }
        if (!view.isAttachedToWindow) return
        if (tracker.onFrame(isImeVisible(view))) return
    }
}

internal const val DEFAULT_IME_FRAME_BUDGET = 90

/**
 * Keeps the start page of [tabId] in the composition for a short, bounded window after the tab
 * navigates away, so the page switch never detaches the search field and the inset-consuming
 * chrome while the IME is closing (see the file header).
 *
 * @return true while the start page must stay composed for [tabId].
 */
@Composable
fun rememberStartPageRetained(
    tabId: String,
    isStartPage: Boolean,
): Boolean {
    val view = LocalView.current
    val retained = remember(tabId) { mutableStateOf(isStartPage) }

    // Latch immediately when a start page is shown again (home button, new tab, tab switch).
    SideEffect { if (isStartPage) retained.value = true }

    LaunchedEffect(tabId, isStartPage) {
        if (isStartPage || !retained.value) return@LaunchedEffect
        awaitImeHidden(view)
        retained.value = false
    }

    return retained.value
}
