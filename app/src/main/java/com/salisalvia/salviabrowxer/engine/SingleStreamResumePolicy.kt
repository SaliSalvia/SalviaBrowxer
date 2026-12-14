package com.salisalvia.salviabrowxer.engine

/**
 * Pure validation and arithmetic for single-stream (direct) download responses.
 *
 * Extracted verbatim from MediaDownloadManager so the resume semantics — a 206 that does not
 * continue exactly where the staged file ends is rejected, and the expected total is derived
 * from the known total, the Content-Length and whether the response is appended — can be pinned
 * by unit tests without a database, a Context or an Android runtime.
 */
internal object SingleStreamResumePolicy {
    /** The only partial-content code a resumed single-stream download may return. */
    private const val HTTP_PARTIAL_CONTENT = 206

    /**
     * Validates one non-manifest response and returns true when it continues the staged bytes.
     * A 206 that does not resume exactly where the file ends is rejected instead of appended.
     */
    fun isAppendableResponse(
        response: okhttp3.Response,
        existingBytes: Long,
        knownTotalBytes: Long,
    ): Boolean {
        val append = existingBytes > 0L && response.code == HTTP_PARTIAL_CONTENT
        if (append) {
            val resumes =
                RangeResponseParser.resumesFrom(
                    response.header("Content-Range"),
                    existingBytes,
                    knownTotalBytes,
                )
            if (!resumes) throw NonRetryableDownloadException("Unexpected resume Content-Range")
        } else if (!response.isSuccessful) {
            throw HttpStatusException(response.code)
        }
        return append
    }

    fun expectedTotal(
        knownTotalBytes: Long,
        responseLength: Long,
        append: Boolean,
        existingBytes: Long,
    ): Long =
        when {
            knownTotalBytes > 0L -> knownTotalBytes
            responseLength > 0L -> (if (append) existingBytes else 0L) + responseLength
            else -> -1L
        }
}
