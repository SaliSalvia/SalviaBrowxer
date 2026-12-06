package com.salisalvia.salviabrowxer.engine

/**
 * Parses satisfied HTTP `Content-Range` response headers used by the
 * resumable download paths of [MediaDownloadManager] (range probe + multi-part).
 *
 * Only satisfied byte ranges of the form `bytes <start>-<end>/<total>`
 * (case-insensitive) are accepted. Unsatisfied ranges (a wildcard start) and
 * open-ended totals (a wildcard total) are rejected so callers fall back to
 * the non-resumable single-stream path instead of mislabeling partial data.
 *
 * Extracted as a pure object so the regex behavior is covered by unit tests
 * (Regression First contract of the architecture baseline).
 */
object RangeResponseParser {
    private val satisfiedRangeRegex =
        Regex(
            "^bytes\\s+(\\d+)-(\\d+)/(\\d+)$",
            RegexOption.IGNORE_CASE,
        )

    data class SatisfiedByteRange(
        val start: Long,
        val end: Long,
        val totalBytes: Long,
    )

    /**
     * Returns the parsed (start, end, totalBytes) for a satisfied byte range
     * header, or null when the header is missing, malformed, unsatisfied, or
     * open-ended. Range-completeness validation stays with the caller.
     */
    fun parse(header: String?): SatisfiedByteRange? {
        if (header.isNullOrBlank()) return null
        val match = satisfiedRangeRegex.matchEntire(header.trim()) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: return null
        return SatisfiedByteRange(start, end, total)
    }

    /** True when [header] covers exactly the inclusive span [start]..[end]. */
    fun isExactRange(
        header: String?,
        start: Long,
        end: Long,
    ): Boolean {
        val range = parse(header) ?: return false
        return range.start == start && range.end == end && range.totalBytes > end
    }

    /**
     * True when [header] resumes exactly at [existingBytes]: the satisfied range starts
     * there and, when [knownTotalBytes] is positive, agrees with it. Anything else is a
     * misaligned or partial response and must not be appended to the staged file.
     */
    fun resumesFrom(
        header: String?,
        existingBytes: Long,
        knownTotalBytes: Long = 0L,
    ): Boolean {
        val range = parse(header) ?: return false
        return range.start == existingBytes &&
            range.end >= range.start &&
            range.totalBytes > range.end &&
            (knownTotalBytes <= 0L || range.totalBytes == knownTotalBytes)
    }
}
