package com.salisalvia.salviabrowxer.engine

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Pins the resume semantics of single-stream (direct) downloads, extracted verbatim from
 * MediaDownloadManager: a 206 that does not continue exactly where the staged file ends must
 * be rejected instead of appended, and the expected total follows the known total first.
 */
class SingleStreamResumePolicyTest {
    private fun response(
        code: Int,
        contentRange: String? = null,
    ): Response =
        Response
            .Builder()
            .request(Request.Builder().url("https://cdn.example.com/file").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("OK")
            .apply { contentRange?.let { header("Content-Range", it) } }
            .build()

    // --- isAppendableResponse ---

    @Test
    fun `206 continuing the staged bytes appends`() {
        val append =
            SingleStreamResumePolicy.isAppendableResponse(
                response(206, "bytes 100-199/200"),
                existingBytes = 100L,
                knownTotalBytes = 200L,
            )
        assertTrue(append)
    }

    @Test
    fun `206 not resuming where the file ends is non-retryable`() {
        try {
            SingleStreamResumePolicy.isAppendableResponse(
                response(206, "bytes 50-199/200"),
                existingBytes = 100L,
                knownTotalBytes = 200L,
            )
            fail("expected NonRetryableDownloadException")
        } catch (expected: NonRetryableDownloadException) {
            // rejected instead of appending misaligned bytes
        }
    }

    @Test
    fun `206 without any staged bytes restarts instead of appending`() {
        val append =
            SingleStreamResumePolicy.isAppendableResponse(
                response(206, "bytes 0-199/200"),
                existingBytes = 0L,
                knownTotalBytes = 200L,
            )
        assertFalse(append)
    }

    @Test
    fun `error status is an http failure`() {
        try {
            SingleStreamResumePolicy.isAppendableResponse(response(404), existingBytes = 0L, knownTotalBytes = 0L)
            fail("expected HttpStatusException")
        } catch (expected: HttpStatusException) {
            assertEquals(404, expected.code)
        }
    }

    @Test
    fun `200 with staged bytes restarts from scratch`() {
        val append =
            SingleStreamResumePolicy.isAppendableResponse(
                response(200),
                existingBytes = 100L,
                knownTotalBytes = 0L,
            )
        assertFalse(append)
    }

    // --- expectedTotal ---

    @Test
    fun `known total wins over the response length`() {
        assertEquals(
            500L,
            SingleStreamResumePolicy.expectedTotal(
                knownTotalBytes = 500L,
                responseLength = 700L,
                append = false,
                existingBytes = 0L,
            ),
        )
    }

    @Test
    fun `appended response length adds to the staged bytes`() {
        assertEquals(
            300L,
            SingleStreamResumePolicy.expectedTotal(
                knownTotalBytes = 0L,
                responseLength = 200L,
                append = true,
                existingBytes = 100L,
            ),
        )
    }

    @Test
    fun `fresh response length is the whole total`() {
        assertEquals(
            200L,
            SingleStreamResumePolicy.expectedTotal(
                knownTotalBytes = 0L,
                responseLength = 200L,
                append = false,
                existingBytes = 100L,
            ),
        )
    }

    @Test
    fun `unknown total stays unknown`() {
        assertEquals(
            -1L,
            SingleStreamResumePolicy.expectedTotal(
                knownTotalBytes = 0L,
                responseLength = -1L,
                append = true,
                existingBytes = 100L,
            ),
        )
    }
}
