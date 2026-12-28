package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.MediaSourceUrlPolicy

/**
 * Pure decisions for the transparent manifest proxy that runs inside
 * `WebViewClient#shouldInterceptRequest`.
 *
 * Only manifest requests (`.m3u8` / `.mpd`) are re-fetched. The re-fetch copies the page's
 * own request headers (minus hop-by-hop and encoding headers) so signed URLs and platform
 * tokens keep working, while the response body is handed back to the WebView unchanged so
 * playback never stops.
 */
object MediaProxyPolicy {
    private const val MAX_HEADER_VALUE_LENGTH = 2048
    private const val CONTROL_CHAR_LIMIT = 0x20
    private const val DELETE_CODE = 0x7f

    private val manifestPattern = Regex("\\.(m3u8|mpd)(?:[?#&/]|$)", RegexOption.IGNORE_CASE)
    private val segmentPattern =
        Regex("\\.(ts|m4s|cmfv|cmfa|aac|vtt|key)(?:[?#&]|$)", RegexOption.IGNORE_CASE)
    private val hopByHopHeaders =
        setOf(
            "host",
            "cookie",
            "connection",
            "content-length",
            "keep-alive",
            "proxy-connection",
            "transfer-encoding",
            "upgrade",
            "accept-encoding",
            "range",
            "if-range",
        )

    /** Response headers that are safe and useful to pass back to the WebView. */
    val passthroughResponseHeaders =
        setOf(
            "access-control-allow-origin",
            "access-control-allow-credentials",
            "access-control-allow-headers",
            "access-control-allow-methods",
            "access-control-expose-headers",
            "cache-control",
            "last-modified",
        )

    /** Returns "hls" for `.m3u8` and "dash" for `.mpd`, otherwise null. */
    fun manifestKind(url: String): String? {
        val withoutFragment = url.trim().substringBefore('#')
        return manifestPattern
            .find(withoutFragment)
            ?.groupValues
            ?.getOrNull(1)
            ?.lowercase()
            ?.let { extension -> if (extension == "m3u8") "hls" else "dash" }
    }

    fun isProxyCandidate(
        url: String,
        method: String,
        isMainFrame: Boolean,
        isBlocked: Boolean,
    ): Boolean =
        !isBlocked &&
            !isMainFrame &&
            method.equals("GET", ignoreCase = true) &&
            isVerifiedManifest(url)

    private fun isVerifiedManifest(url: String): Boolean =
        manifestKind(url) != null &&
            MediaSourceUrlPolicy.isVerifiedHttpUrl(url) &&
            !AdBlockerEngine.isAdOrPreRollMediaUrl(url)

    /** True for HLS/DASH segment requests, which are evidence but never proxied. */
    fun isMediaSegmentUrl(url: String): Boolean =
        segmentPattern.containsMatchIn(url.trim().substringBefore('#'))

    /**
     * Copies the request headers that can be replayed to the same URL. Host, length,
     * connection and encoding headers are dropped; OkHttp adds its own correct values.
     * `Cookie` is intentionally not part of WebView's request headers and is supplied per
     * profile by the caller.
     */
    fun copiedHeaders(headers: Map<String, String>): Map<String, String> =
        buildMap {
            headers.forEach { (name, value) ->
                val trimmedName = name.trim()
                val normalizedName = trimmedName.lowercase()
                val normalizedValue = value.trim()
                if (normalizedName.isEmpty() || normalizedName in hopByHopHeaders) return@forEach
                if (normalizedValue.isEmpty() || normalizedValue.length > MAX_HEADER_VALUE_LENGTH) return@forEach
                if (normalizedValue.any { it.code < CONTROL_CHAR_LIMIT || it.code == DELETE_CODE }) return@forEach
                put(trimmedName, normalizedValue)
            }
        }

    fun mimeTypeFor(
        kind: String,
        upstreamContentType: String,
    ): String {
        val upstream = upstreamContentType.substringBefore(';').trim().lowercase()
        return when {
            kind == "dash" -> upstream.ifEmpty { "application/dash+xml" }
            upstream.isEmpty() || upstream.contains("mpegurl") -> "application/vnd.apple.mpegurl"
            else -> upstream
        }
    }
}
