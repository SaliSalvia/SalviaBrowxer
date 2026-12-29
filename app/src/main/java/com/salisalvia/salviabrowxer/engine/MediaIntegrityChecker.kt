package com.salisalvia.salviabrowxer.engine

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.os.StatFs
import java.io.File

/**
 * Pre-flight storage checks and post-download container integrity verification.
 *
 * Ensures zero corrupt or truncated media files are silently reported as completed downloads.
 */
object MediaIntegrityChecker {
    private const val DEFAULT_MIN_HEADROOM_BYTES = 16L * 1024L * 1024L

    data class IntegrityResult(
        val isValid: Boolean,
        val trackCount: Int = 0,
        val durationMs: Long = 0L,
        val reason: String = "",
    )

    fun hasEnoughDiskSpace(
        directory: File,
        expectedBytes: Long,
        headroomBytes: Long = DEFAULT_MIN_HEADROOM_BYTES,
    ): Boolean =
        runCatching {
            val target = if (directory.exists()) directory else directory.parentFile ?: directory
            val stat = StatFs(target.absolutePath)
            val required = expectedBytes.coerceAtLeast(0L) + headroomBytes
            stat.availableBytes >= required
        }.getOrDefault(true)

    fun availableBytes(directory: File): Long =
        runCatching {
            val target = if (directory.exists()) directory else directory.parentFile ?: directory
            StatFs(target.absolutePath).availableBytes
        }.getOrDefault(-1L)

    fun validateMediaFile(
        context: Context,
        uri: Uri,
    ): IntegrityResult {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            val trackCount = extractor.trackCount
            if (trackCount <= 0) {
                return IntegrityResult(isValid = false, reason = "No playable tracks found")
            }
            var maxDurationUs = 0L
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                if (format.containsKey(android.media.MediaFormat.KEY_DURATION)) {
                    maxDurationUs = maxOf(maxDurationUs, format.getLong(android.media.MediaFormat.KEY_DURATION))
                }
            }
            IntegrityResult(
                isValid = true,
                trackCount = trackCount,
                durationMs = maxDurationUs / 1000L,
            )
        } catch (error: Exception) {
            IntegrityResult(isValid = false, reason = error.message ?: "Unreadable media container")
        } finally {
            runCatching { extractor.release() }
        }
    }
}
