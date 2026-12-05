package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.MediaQualityOption

/**
 * Derives a download request from a WebView download hand-off (link press, context-menu
 * download, or `DownloadListener` callback).
 *
 * This is engine policy, not UI policy: the browser only supplies the raw URL, MIME type
 * and guessed file name, so the same classification is used no matter which screen asked
 * for the download and can be verified without an instrumented UI test.
 */
internal object DirectDownloadRequestPolicy {
    private val streamingMimeMarkers = listOf("mpegurl", "dash+xml")

    /**
     * True when the response itself is media. A media MIME type wins; otherwise the URL
     * path must end in a known audio/video container. Query strings and fragments never
     * promote an unrelated navigation to a media download.
     */
    fun isMediaResponse(
        mimeType: String,
        url: String,
    ): Boolean {
        val normalizedMime = mimeType.substringBefore(';').trim().lowercase()
        if (normalizedMime.startsWith("video/") || normalizedMime.startsWith("audio/")) return true
        if (streamingMimeMarkers.any(normalizedMime::contains)) return true

        val path = pathOf(url)
        if (path.isEmpty()) return false
        return MediaSnifferEngine.videoExtensions.any(path::endsWith) ||
            MediaSnifferEngine.audioExtensions.any(path::endsWith)
    }

    /** Builds the single "Direct Download" quality entry for a hand-off. */
    fun qualityOption(
        url: String,
        fileName: String,
        mimeType: String,
        label: String,
    ): MediaQualityOption {
        val lower = url.lowercase()
        return MediaQualityOption(
            label = label,
            resolutionHeight = 0,
            url = url,
            format = fileName.substringAfterLast('.', "BIN").uppercase(),
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            isHls = lower.contains(".m3u8"),
            isDash = lower.contains(".mpd"),
        )
    }

    /**
     * Lower-cased path component without fragment or query. Uses `java.net.URI` so this
     * stays a pure JVM function, with a plain string fallback for URLs the parser rejects
     * (for example an unencoded space in the path).
     */
    private fun pathOf(url: String): String {
        val trimmed = url.trim().lowercase()
        if (trimmed.isEmpty()) return ""
        val withoutFragment = trimmed.substringBefore('#')
        val withoutQuery = withoutFragment.substringBefore('?')
        return runCatching { java.net.URI(withoutQuery).path }
            .getOrNull()
            ?.lowercase()
            ?: withoutQuery
    }
}
