@file:Suppress("LoopWithTooManyJumpStatements", "ReturnCount")

package com.salisalvia.salviabrowxer.engine

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Pure, unit-testable parsers for the platform page formats extracted by the reference
 * engine (InShot/XDownloader). Every function here is a pure function of fetched text:
 * no network, no Android APIs. The suspend extractor methods in [PlatformMediaExtractors]
 * own all fetching, so the browser's redirect, cookie, header-context and sanitization
 * policies still apply to every request.
 *
 * Supported families:
 * - `html5player.setVideoUrlHigh/Low` + `setVideoHLS` inline player variables (Xvideos,
 *   Xnxx and other players built on the same template).
 * - `"mediaDefinitions": [...]` JSON blobs (Pornhub, Thumbzilla and their networks),
 *   including `remote` entries that point at a JSON array of `{videoUrl, quality}`.
 * - `window.playerConfig = {...}` hydration objects with progressive/HLS CDN entries.
 * - Eporner's `EP.video.player.hash` / `.vid` token derivation and `/xhr/video/` JSON.
 * - Bilibili TV's `/intl/gateway/web/playurl` JSON (video + audio resources).
 * - FC2's `/api/v3/videoplaylist/<id>` JSON (generic bounded media-URL walk).
 */
@Suppress("CyclomaticComplexMethod", "TooManyFunctions")
internal object PlatformPageParsers {
    internal data class PlayableSource(
        val url: String,
        val height: Int,
        val isHls: Boolean = false,
    )

    internal data class MediaDefinition(
        val url: String,
        val format: String,
        val height: Int,
        val remote: Boolean,
    )

    internal data class EpornerVars(
        val hash: String,
        val videoId: String,
    )

    internal data class BilibiliPlayInfo(
        val videos: List<PlayableSource>,
        val audioUrl: String,
        val durationSeconds: Int,
    )

    private const val MAX_SCAN_CHARS = 3_000_000
    private const val MAX_BALANCED_CHARS = 800_000
    private const val MAX_FC2_SOURCES = 24
    private const val MAX_JSON_DEPTH = 10
    private const val MAX_JSON_NODES = 8_000
    private const val MAX_URL_LENGTH = 8192
    private const val HEIGHT_4K = 2160
    private const val HEIGHT_2K = 1440
    private const val HEIGHT_HD = 720
    private const val HEIGHT_HQ = 540
    private const val HEIGHT_SD = 480
    private const val HEIGHT_LQ = 360
    private const val HEIGHT_LOW = 250
    private const val EPORNER_HASH_BLOCK = 8
    private const val EPORNER_HASH_BLOCKS = 4
    private const val EPORNER_HASH_LENGTH = EPORNER_HASH_BLOCK * EPORNER_HASH_BLOCKS
    private const val RADIX_HEX = 16
    private const val RADIX_BASE36 = 36
    private const val EPORNER_API_PREFIX = "https://www.eporner.com/xhr/video/"
    private const val EPORNER_API_SUFFIX =
        "&domain=www.eporner.com&pixelRatio=1.5&playerWidth=0&playerHeight=0" +
            "&fallback=false&embed=false&supportedFormats=hls,dash,mp4"

    private val setVideoHighRegex =
        Regex("""setVideoUrlHigh\s*\(\s*['"]([^'"]+)['"]\s*\)""")
    private val setVideoLowRegex =
        Regex("""setVideoUrlLow\s*\(\s*['"]([^'"]+)['"]\s*\)""")
    private val setVideoHlsRegex =
        Regex("""setVideoHLS\s*\(\s*['"]([^'"]+)['"]\s*\)""")
    private val mediaDefinitionsAnchor = Regex(""""mediaDefinitions"\s*:\s*\[""")
    private val playerConfigAnchor = Regex("""window\.playerConfig\s*=\s*""")
    private val epornerHashRegex = Regex("""EP\.video\.player\.hash\s*=\s*['"]([^'"]+)['"]""")
    private val epornerVidRegex = Regex("""EP\.video\.player\.vid\s*=\s*['"]([^'"]+)['"]""")
    private val heightDigitsRegex = Regex("""(\d{3,4})""")

    // --- Inline `setVideoUrlHigh` / `setVideoUrlLow` / `setVideoHLS` variables ---

    fun parseSetVideoVars(html: String): List<PlayableSource> {
        val bounded = bounded(html)
        val sources = LinkedHashMap<String, PlayableSource>()
        setVideoHighRegex.find(bounded)?.groupValues?.getOrNull(1)?.let { raw ->
            sanitize(raw)?.let { sources.putIfAbsent(it, PlayableSource(it, HEIGHT_LQ)) }
        }
        setVideoLowRegex.find(bounded)?.groupValues?.getOrNull(1)?.let { raw ->
            sanitize(raw)?.let { sources.putIfAbsent(it, PlayableSource(it, HEIGHT_LOW)) }
        }
        setVideoHlsRegex.find(bounded)?.groupValues?.getOrNull(1)?.let { raw ->
            sanitize(raw)?.let { sources.putIfAbsent(it, PlayableSource(it, 0, isHls = true)) }
        }
        return sources.values.toList()
    }

    // --- `"mediaDefinitions": [{ format, videoUrl, quality, remote }]` ---

    fun parseMediaDefinitions(
        html: String,
        baseUrl: String,
    ): List<MediaDefinition> {
        val bounded = bounded(html)
        val match = mediaDefinitionsAnchor.find(bounded) ?: return emptyList()
        val openIndex = match.range.first + match.value.lastIndexOf('[')
        val arrayText = extractBalancedArray(bounded, openIndex) ?: return emptyList()
        val array = runCatching { JSONArray(arrayText) }.getOrNull() ?: return emptyList()
        val definitions = mutableListOf<MediaDefinition>()
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val format = entry.optString("format").trim().lowercase()
            val rawUrl = entry.optString("videoUrl").trim()
            val url = sanitize(resolveUrl(rawUrl, baseUrl)) ?: continue
            definitions +=
                MediaDefinition(
                    url = url,
                    format = format,
                    height = qualityToHeight(entry.optString("quality")),
                    remote = entry.optBoolean("remote", false),
                )
        }
        return definitions
    }

    /** Parses the JSON array returned by a `remote: true` mediaDefinitions endpoint. */
    fun parseVideoUrlArray(
        json: String,
        baseUrl: String,
    ): List<PlayableSource> {
        val array = runCatching { JSONArray(json.trim()) }.getOrNull() ?: return emptyList()
        val sources = LinkedHashMap<String, PlayableSource>()
        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            val url = sanitize(resolveUrl(entry.optString("videoUrl"), baseUrl)) ?: continue
            sources.putIfAbsent(url, PlayableSource(url, qualityToHeight(entry.optString("quality"))))
        }
        return sources.values.toList()
    }

    // --- `window.playerConfig = { request: { files: { progressive, hls } } }` ---

    fun parsePlayerConfig(
        html: String,
        baseUrl: String,
    ): List<PlayableSource> {
        val bounded = bounded(html)
        val objectText = PlatformMediaExtractors.extractJsObjectAfter(bounded, playerConfigAnchor) ?: return emptyList()
        val config = runCatching { JSONObject(objectText) }.getOrNull() ?: return emptyList()
        val files = config.optJSONObject("request")?.optJSONObject("files") ?: return emptyList()
        val sources = LinkedHashMap<String, PlayableSource>()
        files.optJSONArray("progressive")?.let { progressive ->
            for (i in 0 until progressive.length()) {
                val entry = progressive.optJSONObject(i) ?: continue
                val url = sanitize(resolveUrl(entry.optString("url"), baseUrl)) ?: continue
                sources.putIfAbsent(url, PlayableSource(url, qualityToHeight(entry.optString("quality"))))
            }
        }
        files.optJSONObject("hls")?.optJSONObject("cdns")?.let { cdns ->
            val keys = cdns.keys()
            while (keys.hasNext()) {
                val cdn = cdns.optJSONObject(keys.next()) ?: continue
                val url = sanitize(resolveUrl(cdn.optString("url"), baseUrl)) ?: continue
                sources.putIfAbsent(url, PlayableSource(url, 0, isHls = true))
            }
        }
        return sources.values.toList()
    }

    // --- Eporner ---

    fun parseEpornerVars(html: String): EpornerVars? {
        val bounded = bounded(html)
        val hash =
            epornerHashRegex
                .find(bounded)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                .orEmpty()
        val videoId =
            epornerVidRegex
                .find(bounded)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                .orEmpty()
        if (hash.isBlank() || videoId.isBlank()) return null
        return EpornerVars(hash, videoId)
    }

    /** Mirrors the reference engine: four 8-hex-digit blocks, each re-encoded in base 36. */
    fun epornerApiUrl(vars: EpornerVars): String? {
        val hash = vars.hash.trim()
        if (hash.length < EPORNER_HASH_LENGTH) return null
        val hashParam =
            buildString {
                for (block in 0 until EPORNER_HASH_BLOCKS) {
                    val start = block * EPORNER_HASH_BLOCK
                    val blockText = hash.substring(start, start + EPORNER_HASH_BLOCK)
                    val value =
                        runCatching { java.lang.Long.parseLong(blockText, RADIX_HEX) }.getOrNull()
                            ?: return null
                    append(java.lang.Long.toString(value, RADIX_BASE36))
                }
            }
        return EPORNER_API_PREFIX + vars.videoId.trim() + "?hash=" + hashParam + EPORNER_API_SUFFIX
    }

    fun parseEpornerResponse(json: String): List<PlayableSource> {
        val root = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return emptyList()
        val mp4 = root.optJSONObject("sources")?.optJSONObject("mp4") ?: return emptyList()
        val sources = LinkedHashMap<String, PlayableSource>()
        val keys = mp4.keys()
        while (keys.hasNext()) {
            val entry = mp4.optJSONObject(keys.next()) ?: continue
            val url = sanitize(entry.optString("src")) ?: continue
            sources.putIfAbsent(url, PlayableSource(url, qualityToHeight(entry.optString("labelShort"))))
        }
        return sources.values.toList()
    }

    // --- Bilibili TV playurl ---

    fun parseBilibiliPlayUrl(json: String): BilibiliPlayInfo? {
        val root = runCatching { JSONObject(json.trim()) }.getOrNull() ?: return null
        val playurl = root.optJSONObject("data")?.optJSONObject("playurl") ?: return null
        val videos = LinkedHashMap<String, PlayableSource>()
        playurl.optJSONArray("video")?.let { array ->
            for (i in 0 until array.length()) {
                val resource = array.optJSONObject(i)?.optJSONObject("video_resource") ?: continue
                val url = sanitize(resource.optString("url")) ?: continue
                videos.putIfAbsent(url, PlayableSource(url, resource.optInt("height", 0).coerceAtLeast(0)))
            }
        }
        if (videos.isEmpty()) {
            playurl.optJSONArray("durl")?.let { array ->
                for (i in 0 until array.length()) {
                    val url = sanitize(array.optJSONObject(i)?.optString("url")) ?: continue
                    videos.putIfAbsent(url, PlayableSource(url, 0))
                }
            }
        }
        val audioUrl =
            playurl
                .optJSONArray("audio_resource")
                ?.optJSONObject(0)
                ?.optString("url")
                ?.let(::sanitize)
                .orEmpty()
        if (videos.isEmpty() && audioUrl.isBlank()) return null
        return BilibiliPlayInfo(
            videos = videos.values.toList(),
            audioUrl = audioUrl,
            durationSeconds = playurl.optInt("duration", 0).coerceAtLeast(0),
        )
    }

    // --- FC2 playlist (generic bounded JSON media walk) ---

    fun parseFc2Playlist(
        body: String,
        baseUrl: String,
    ): List<PlayableSource> {
        val text = bounded(body).trim()
        if (text.isEmpty() || text.startsWith("#EXTM3U")) return emptyList()
        val root =
            runCatching { JSONObject(text) }.getOrNull()
                ?: runCatching { JSONArray(text) }.getOrNull()
                ?: return emptyList()
        val found = LinkedHashMap<String, PlayableSource>()
        walkFc2Json(root, baseUrl, found, depth = 0)
        return found.values.toList()
    }

    private fun walkFc2Json(
        node: Any,
        baseUrl: String,
        found: LinkedHashMap<String, PlayableSource>,
        depth: Int,
    ) {
        if (depth > MAX_JSON_DEPTH || found.size >= MAX_FC2_SOURCES) return
        when (node) {
            is JSONObject -> {
                val localHeight = fc2HeightOf(node)
                val keys = node.keys()
                while (keys.hasNext() && found.size < MAX_FC2_SOURCES) {
                    val key = keys.next()
                    val value = node.opt(key) ?: continue
                    if (value is String) {
                        val source = fc2SourceFrom(key, value, localHeight, baseUrl) ?: continue
                        found.putIfAbsent(source.url, source)
                    } else {
                        walkFc2Json(value, baseUrl, found, depth + 1)
                    }
                }
            }

            is JSONArray -> {
                val length = minOf(node.length(), MAX_JSON_NODES)
                for (i in 0 until length) {
                    if (found.size >= MAX_FC2_SOURCES) break
                    node.opt(i)?.let { walkFc2Json(it, baseUrl, found, depth + 1) }
                }
            }
        }
    }

    private fun fc2HeightOf(node: JSONObject): Int =
        node.optInt("height", 0).takeIf { it > 0 }
            ?: qualityToHeight(node.optString("quality"))

    private fun fc2SourceFrom(
        key: String,
        rawValue: String,
        height: Int,
        baseUrl: String,
    ): PlayableSource? {
        val normalizedKey = key.lowercase()
        val keyLooksLikeMedia =
            normalizedKey in FC2_MEDIA_KEYS || normalizedKey.contains("hls") || normalizedKey.contains("m3u8")
        if (!keyLooksLikeMedia && !rawValue.contains(".m3u8") && !rawValue.contains(".mp4")) return null
        val url = sanitize(resolveUrl(rawValue, baseUrl)) ?: return null
        val isHls =
            rawValue.contains(".m3u8", ignoreCase = true) || normalizedKey.contains("hls") ||
                normalizedKey.contains("m3u8")
        return PlayableSource(url, height, isHls)
    }

    private val FC2_MEDIA_KEYS =
        setOf("url", "src", "play_url", "playurl", "play", "file", "link", "video_url", "videourl")

    // --- Shared helpers ---

    /** Converts a quality label ("720", "720p", "HD", "SD", "LQ", ...) to a pixel height. */
    fun qualityToHeight(label: String): Int {
        val trimmed = label.trim().uppercase()
        if (trimmed.isEmpty()) return 0
        heightDigitsRegex
            .find(trimmed)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.let { return it }
        return when (trimmed) {
            "4K", "UHD" -> HEIGHT_4K
            "2K", "QHD" -> HEIGHT_2K
            "FHD", "FULLHD", "HD" -> HEIGHT_HD
            "HQ" -> HEIGHT_HQ
            "SD" -> HEIGHT_SD
            "LQ" -> HEIGHT_LQ
            "LOW" -> HEIGHT_LOW
            else -> 0
        }
    }

    private fun bounded(html: String): String = if (html.length > MAX_SCAN_CHARS) html.substring(0, MAX_SCAN_CHARS) else html

    /** Extracts the balanced `[...]` literal starting at [openIndex] (string-aware). */
    private fun extractBalancedArray(
        html: String,
        openIndex: Int,
    ): String? {
        if (openIndex < 0 || openIndex >= html.length || html[openIndex] != '[') return null
        var depth = 0
        var quote: Char? = null
        var escaped = false
        val limit = minOf(html.length, openIndex + MAX_BALANCED_CHARS)
        for (i in openIndex until limit) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (quote != null) {
                when (c) {
                    '\\' -> escaped = true
                    quote -> quote = null
                }
                continue
            }
            when (c) {
                '"', '\'' -> {
                    quote = c
                }

                '[' -> {
                    depth++
                }

                ']' -> {
                    depth--
                    if (depth == 0) return html.substring(openIndex, i + 1)
                }
            }
        }
        return null
    }

    /** Resolves a protocol-relative or root-relative URL against [baseUrl] without throwing. */
    fun resolveUrl(
        raw: String,
        baseUrl: String,
    ): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) return trimmed
        if (trimmed.startsWith("//")) return "https:$trimmed"
        if (!trimmed.startsWith("/") || baseUrl.isBlank()) return trimmed
        val base = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return trimmed
        val scheme = base.scheme ?: return trimmed
        val host = base.host ?: return trimmed
        val port = if (base.port > 0) ":${base.port}" else ""
        return "$scheme://$host$port$trimmed"
    }

    /** Accepts only plain absolute http(s) URLs without embedded credentials. */
    fun sanitize(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed.length > MAX_URL_LENGTH) return null
        if (trimmed.startsWith("blob:", true) || trimmed.startsWith("data:", true)) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        return uri.toASCIIString()
    }
}
