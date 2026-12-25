package com.salisalvia.salviabrowxer.engine

/**
 * Smart pre-download size estimate for segmented streams, mirroring the reference engine:
 * one segment's full size (learned with a metadata-only `Range: bytes=0-0` request) is
 * multiplied by the segment count. When the result is below 3 GB and the playlist has more
 * than 10 segments, a 20% safety margin is added because segments often vary in size.
 */
object SizeEstimatePolicy {
    const val MARGIN_LIMIT_BYTES = 3L * 1024L * 1024L * 1024L
    const val MARGIN_SEGMENT_THRESHOLD = 10
    const val MARGIN_DIVISOR = 5

    fun estimateFromSegment(
        segmentBytes: Long,
        segmentCount: Int,
    ): Long {
        if (segmentBytes <= 0L || segmentCount <= 0) return -1L
        val total = segmentBytes * segmentCount
        return if (total in 1 until MARGIN_LIMIT_BYTES && segmentCount > MARGIN_SEGMENT_THRESHOLD) {
            total + total / MARGIN_DIVISOR
        } else {
            total
        }
    }
}
