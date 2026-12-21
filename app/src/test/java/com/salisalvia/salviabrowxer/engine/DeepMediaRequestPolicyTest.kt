package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Eligibility rules for the deep media MIME probe: only GET subresources whose path carries
 * a media-shaped token are worth a metadata-only network probe, and only conclusive media
 * Content-Types count as evidence.
 */
@RunWith(RobolectricTestRunner::class)
class DeepMediaRequestPolicyTest {
    @Test
    fun `main frame requests are never probed`() {
        assertFalse(
            DeepMediaRequestPolicy.isEligibleForDeepProbe(
                "https://cdn.example.com/stream/abc123",
                method = "GET",
                isMainFrame = true,
            ),
        )
    }

    @Test
    fun `non GET requests are never probed`() {
        assertFalse(
            DeepMediaRequestPolicy.isEligibleForDeepProbe(
                "https://cdn.example.com/stream/abc123",
                method = "POST",
                isMainFrame = false,
            ),
        )
    }

    @Test
    fun `opaque schemes are rejected`() {
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("blob:https://x/1", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("data:text/html,hi", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("file:///tmp/a.mp4", "GET", false))
    }

    @Test
    fun `static assets are skipped without a probe`() {
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/app.js", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/style.css", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/logo.png", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/data.json", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/font.woff2", "GET", false))
    }

    @Test
    fun `extensionless media endpoints are eligible`() {
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://cdn.example.com/stream/abc123", "GET", false))
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/manifest?id=9", "GET", false))
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/media/12345/master", "GET", false))
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/hls/segment-index", "GET", false))
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/videoplayback?id=1", "GET", false))
        assertTrue(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/get_file/clip", "GET", false))
    }

    @Test
    fun `plain content paths without media tokens are not eligible`() {
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/users/42", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/api/comments", "GET", false))
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/search?q=cats", "GET", false))
    }

    @Test
    fun `analytics query parameters alone never make a url eligible`() {
        assertFalse(DeepMediaRequestPolicy.isEligibleForDeepProbe("https://x.com/page?utm_video=1", "GET", false))
    }

    @Test
    fun `media content types are recognized`() {
        assertTrue(DeepMediaRequestPolicy.isMediaContentType("video/mp4"))
        assertTrue(DeepMediaRequestPolicy.isMediaContentType("audio/mpeg"))
        assertTrue(DeepMediaRequestPolicy.isMediaContentType("application/vnd.apple.mpegurl"))
        assertTrue(DeepMediaRequestPolicy.isMediaContentType("application/x-mpegURL; charset=utf-8"))
        assertTrue(DeepMediaRequestPolicy.isMediaContentType("application/dash+xml"))
    }

    @Test
    fun `non media content types are rejected`() {
        assertFalse(DeepMediaRequestPolicy.isMediaContentType("text/html"))
        assertFalse(DeepMediaRequestPolicy.isMediaContentType("application/json"))
        assertFalse(DeepMediaRequestPolicy.isMediaContentType("image/png"))
        assertFalse(DeepMediaRequestPolicy.isMediaContentType(""))
        assertFalse(DeepMediaRequestPolicy.isMediaContentType("application/octet-stream"))
    }

    @Test
    fun `budget limits deep probes per page and re-arms on navigation`() {
        val budget = DeepProbeBudget(maxProbesPerPage = 2)
        assertTrue(budget.tryAcquire("t1"))
        assertTrue(budget.tryAcquire("t1"))
        assertFalse(budget.tryAcquire("t1"))

        budget.onPageStarted("t1")
        assertTrue(budget.tryAcquire("t1"))

        // Tabs are budgeted independently.
        assertTrue(budget.tryAcquire("t2"))

        budget.clearTab("t1")
        budget.clearTab("t2")
        assertTrue(budget.tryAcquire("t1"))
    }
}
