package com.salisalvia.salviabrowxer.engine

import android.net.Uri

/**
 * Eligibility rules for the deep media MIME probe, the network-sniffing layer used by
 * dedicated downloader apps.
 *
 * Extension-based detection misses the many video endpoints whose URLs carry no file
 * extension at all (signed CDN links, `/stream/<id>`, `/manifest?token=…`). When a
 * subresource request *looks* like it could be media, the browser performs a
 * metadata-only `Range: bytes=0-0` request, inspects the response Content-Type, and
 * promotes a server-confirmed media endpoint into the regular verified probe pipeline
 * (which already handles manifests, quality expansion, cookies and header replay).
 *
 * This object is pure and unit-testable: it never performs I/O.
 */
internal object DeepMediaRequestPolicy {
    /** Subresource URL paths that are almost never media; probing them wastes battery. */
    private val staticAssetExtensions =
        listOf(
            ".js",
            ".mjs",
            ".css",
            ".scss",
            ".less",
            ".json",
            ".xml",
            ".html",
            ".htm",
            ".png",
            ".jpg",
            ".jpeg",
            ".gif",
            ".webp",
            ".svg",
            ".ico",
            ".avif",
            ".bmp",
            ".woff",
            ".woff2",
            ".ttf",
            ".otf",
            ".eot",
            ".wasm",
            ".map",
            ".txt",
            ".vtt",
            ".srt",
            ".csv",
            ".pdf",
        )

    /**
     * Path fragments that commonly appear in extensionless media endpoints. Matched against
     * the URL path only (never the query) so analytics or token parameters cannot trigger
     * probes, and only as whole path/separator-delimited tokens to keep precision high.
     */
    private val mediaPathTokens =
        setOf(
            "video",
            "videos",
            "media",
            "stream",
            "streams",
            "streaming",
            "hls",
            "dash",
            "manifest",
            "playlist",
            "playback",
            "videoplayback",
            "chunklist",
            "progressive",
            "clip",
            "clips",
            "watch",
            "embed",
            "play",
            "getfile",
            "get_file",
            "download",
            "file",
            "content",
            "mp4",
            "m3u8",
            "mpd",
            "webm",
            "movie",
            "episode",
        )

    /**
     * True when a subresource request is worth a metadata-only MIME probe. Only plain GET
     * subresources with a media-shaped path are eligible; everything else — main frames,
     * static assets, opaque schemes — is rejected before any network cost is paid.
     */
    fun isEligibleForDeepProbe(
        url: String,
        method: String,
        isMainFrame: Boolean,
    ): Boolean {
        if (isMainFrame) return false
        if (!method.equals("GET", ignoreCase = true)) return false
        val isHttpUrl =
            url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true)
        if (!isHttpUrl) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.host.isNullOrBlank()) return false
        val path = uri.path?.lowercase().orEmpty()
        if (path.isBlank()) return false
        if (staticAssetExtensions.any { path.endsWith(it) }) return false
        val tokens = path.split('/', '_', '-', '.').filterTo(HashSet()) { it.isNotBlank() }
        return tokens.any { it in mediaPathTokens }
    }

    /** True when a response Content-Type is conclusive media evidence. */
    fun isMediaContentType(contentType: String): Boolean {
        val mime = contentType.substringBefore(';').trim().lowercase()
        return mime.startsWith("video/") ||
            mime.startsWith("audio/") ||
            mime.contains("mpegurl") ||
            mime.contains("dash+xml")
    }
}

/**
 * Per-tab budget for deep probes so a hostile or extremely busy page cannot turn the
 * browser into a link checker. [tryAcquire] is called from WebView binder threads, so the
 * state is synchronized.
 */
private const val DEFAULT_MAX_PROBES_PER_PAGE = 24

internal class DeepProbeBudget(
    private val maxProbesPerPage: Int = DEFAULT_MAX_PROBES_PER_PAGE,
) {
    private val lock = Any()
    private val remaining = mutableMapOf<String, Int>()

    fun tryAcquire(tabId: String): Boolean =
        synchronized(lock) {
            val left = remaining.getOrPut(tabId) { maxProbesPerPage }
            if (left <= 0) {
                false
            } else {
                remaining[tabId] = left - 1
                true
            }
        }

    /** A new navigation re-arms the budget for that tab. */
    fun onPageStarted(tabId: String) {
        synchronized(lock) {
            remaining[tabId] = maxProbesPerPage
        }
    }

    fun clearTab(tabId: String) {
        synchronized(lock) {
            remaining.remove(tabId)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            remaining.clear()
        }
    }
}
