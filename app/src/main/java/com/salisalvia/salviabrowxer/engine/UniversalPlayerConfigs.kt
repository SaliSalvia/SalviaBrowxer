package com.salisalvia.salviabrowxer.engine

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Universal player-config and hydration-JSON parser for generic pages.
 *
 * This is the "almost every website" layer of the media detection engine: besides
 * OpenGraph/JSON-LD metadata (handled by PlatformMediaExtractors.parseGenericPage) many
 * sites embed their real media URLs inside a JavaScript player configuration or a
 * server-rendered hydration payload. This parser recognizes the common families:
 *
 * - jwplayer: `jwplayer("el").setup({ file, sources[], playlist[] })`
 * - Video.js: `<video ... data-setup='{"sources":[{"src","type"}]}'>`
 * - Flowplayer: `flowplayer(el, { clip: { sources[] } })`
 * - Kaltura: `kWidget.embed({ wid: "_<partnerId>", entry_id })` plus `<video data-entry-id>`
 *   attributes; a direct playManifest URL is constructed from the public fields.
 * - Hydration payloads: `<script id="__NEXT_DATA__">`, `id="initial-state"`,
 *   `id="__PWS_DATA__"` and friends (pure JSON) are walked recursively for media URLs
 *   with nearby height labels.
 * - Key/value scan: quoted `"src"|"file"|"url"|"hls"|"playbackUrl"|"contentUrl"|...`
 *   keys bound to absolute HTTP(S) media URLs anywhere in the markup.
 *
 * The parser is pure (no network) and fail-closed: only plain absolute http(s) URLs
 * survive [sanitize]. Verification (MIME probing, manifest expansion) happens downstream
 * in MediaSnifferEngine exactly like every other detection source.
 */
internal object UniversalPlayerConfigs {
    /** Bounded scan window; oversized inline payloads are truncated, not dropped. */
    private const val MAX_SCAN_CHARS = 3_000_000

    /** Caps the returned sources so a media-heavy page cannot flood the quality picker. */
    private const val MAX_RETURNED_SOURCES = 24

    /** Bounds the recursive hydration-JSON walk (depth and visited-node budget). */
    private const val MAX_JSON_DEPTH = 12
    private const val MAX_JSON_NODES = 20_000

    /** Bounded window around a quoted-key hit where a nearby height label may appear. */
    private const val HEIGHT_HINT_BACK_CHARS = 220
    private const val HEIGHT_HINT_FORWARD_CHARS = 60

    /** Upper bound for the balanced object-literal extractor and sanitized URL lengths. */
    private const val MAX_BALANCED_OBJECT_CHARS = 400_000
    private const val MAX_URL_LENGTH = 8192

    internal data class FoundSource(
        val url: String,
        val height: Int,
        val isHls: Boolean,
        val isDash: Boolean,
        val kind: String,
    )

    private val quotedKeyUrlRegex =
        Regex(
            """["'](src|file|url|hls|hlsUrl|manifestUrl|playbackUrl|contentUrl|videoUrl|streamUrl|mediaUrl|mp4|mp4Url)["']\s*:\s*["']((?:https?:)?//[^"']+|/[^"']+)["']""",
            RegexOption.IGNORE_CASE,
        )

    private val jwSetupAnchor = Regex("""jwplayer\s*\([^)]*\)\s*\.\s*setup\s*\(?(?=\{)""", RegexOption.IGNORE_CASE)

    private val flowplayerAnchor = Regex("""flowplayer\s*\([^,]+,\s*(?=\{)""", RegexOption.IGNORE_CASE)

    private val kWidgetAnchor = Regex("""kWidget\.embed\s*\(\s*(?=\{)""", RegexOption.IGNORE_CASE)

    private val nextDataScriptRegex =
        Regex(
            """<script[^>]+id=["'](?:__NEXT_DATA__|initial-state|__PWS_DATA__|__APOLLO_STATE__|__INITIAL_STATE__)["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )

    private val videoDataSetupRegex =
        Regex("""<(?:video|audio)[^>]+data-setup\s*=\s*(["'])(\{.*?\})\1""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    private val kalturaVideoTagRegex =
        Regex("""<video[^>]+data-entry-id\s*=\s*["']([A-Za-z0-9_]+)["'][^>]*>""", RegexOption.IGNORE_CASE)

    private val kalturaPartnerRegex = Regex("""["']?wid["']?\s*:\s*["']_?(\d+)["']""", RegexOption.IGNORE_CASE)

    private val heightKeyRegex =
        Regex("""["']?(?:height|resolution|quality|label)["']?\s*:\s*["']?(\d{3,4})p?["']?""", RegexOption.IGNORE_CASE)

    private val heightLabelRegex = Regex("""(\d{3,4})\s*[pP]""")

    /** Extracts every universal player/hydration source found in [html]. Pure and never networked. */
    fun extractSources(
        html: String,
        baseUrl: String = "",
    ): List<FoundSource> {
        val bounded = if (html.length > MAX_SCAN_CHARS) html.substring(0, MAX_SCAN_CHARS) else html
        val found = LinkedHashMap<String, FoundSource>()

        // Precise parsers run first so their explicit labels/heights win; the heuristic
        // quoted-key scan only ever fills URLs the structured parsers did not cover.
        jwSetupAnchor.findAll(bounded).forEach { anchorMatch ->
            val body = extractBalancedObject(bounded, anchorMatch.range.last + 1) ?: return@forEach
            runCatching { JSONObject(body) }.getOrNull()?.let { config ->
                collectPlayerJsonSources(config, found)
            }
        }

        flowplayerAnchor.findAll(bounded).forEach { anchorMatch ->
            val body = extractBalancedObject(bounded, anchorMatch.range.last + 1) ?: return@forEach
            runCatching { JSONObject(body) }.getOrNull()?.let { config ->
                collectPlayerJsonSources(config, found)
            }
        }

        videoDataSetupRegex.findAll(bounded).forEach { match ->
            runCatching { JSONObject(match.groupValues[2]) }.getOrNull()?.let { config ->
                collectPlayerJsonSources(config, found)
            }
        }

        kalturaSources(bounded).forEach { url ->
            addFound(found, url, 0, kind = "Kaltura playManifest")
        }

        // Inline player JS: html5player.setVideoUrlHigh/Low/HLS('...') and window.playerConfig
        // hydration objects (Xvideos/Xnxx/Redtube-style players and similar templates).
        val inlineSources =
            PlatformPageParsers.parseSetVideoVars(bounded) +
                PlatformPageParsers.parsePlayerConfig(bounded, baseUrl)
        inlineSources.forEach { source ->
            if (found.size < MAX_RETURNED_SOURCES && !found.containsKey(source.url)) {
                found[source.url] =
                    FoundSource(
                        url = source.url,
                        height = source.height,
                        isHls = source.isHls,
                        isDash = false,
                        kind = if (source.isHls) "Inline player HLS" else "Inline player JS",
                    )
            }
        }

        mediaDefinitionSources(bounded, baseUrl).forEach { source ->
            if (found.size < MAX_RETURNED_SOURCES && !found.containsKey(source.url)) {
                found[source.url] = source
            }
        }

        nextDataScriptRegex.findAll(bounded).forEach { match ->
            val text = match.groupValues[1].trim()
            val root =
                runCatching { JSONObject(text) }.getOrNull()
                    ?: runCatching { JSONArray(text) }.getOrNull()
                    ?: return@forEach
            walkJsonForMedia(root, found, depth = 0)
        }

        quotedKeyUrlRegex.findAll(bounded).forEach { match ->
            val url = sanitize(resolve(match.groupValues[2], baseUrl)) ?: return@forEach
            if (!urlLooksLikeMedia(url)) return@forEach
            // The structured parsers above are more precise: never let the noisy key scan
            // overwrite a height a player config already reported.
            if (found.containsKey(url)) return@forEach
            addFound(found, url, heightNear(bounded, match.range.first))
        }

        return found.values.toList()
    }

    /**
     * `"mediaDefinitions": [...]` JSON blobs (Pornhub networks, Thumbzilla and other
     * templates). Remote pointer entries are skipped here: only the page-specific
     * Pornhub extractor fetches them, under the browser's request policy.
     */
    private fun mediaDefinitionSources(
        html: String,
        baseUrl: String,
    ): List<FoundSource> =
        PlatformPageParsers
            .parseMediaDefinitions(html, baseUrl)
            .asSequence()
            .filterNot { it.remote }
            .map { definition ->
                val isHls = definition.format == "hls" || definition.url.contains(".m3u8", ignoreCase = true)
                val isDash = definition.format == "dash" || definition.url.contains(".mpd", ignoreCase = true)
                FoundSource(
                    url = definition.url,
                    height = definition.height,
                    isHls = isHls,
                    isDash = isDash,
                    kind = "Inline media definitions",
                )
            }.toList()

    // --- Player-config JSON handling (jwplayer / videojs / flowplayer shapes) ---

    private fun collectPlayerJsonSources(
        config: JSONObject,
        found: LinkedHashMap<String, FoundSource>,
    ) {
        // Direct "file": "...", plus "sources": [{ "file", "label", "type" }]
        collectSourceObject(config, found)
        config.optJSONArray("sources")?.let { sources ->
            for (i in 0 until sources.length()) {
                sources.optJSONObject(i)?.let { collectSourceObject(it, found) }
            }
        }
        // jwplayer "playlist": [{ "sources": [...] }] / flowplayer "clip": { "sources": [...] }
        for (playlistKey in listOf("playlist", "clip")) {
            val entry = config.opt(playlistKey) ?: continue
            when (entry) {
                is JSONObject -> {
                    collectPlayerJsonSources(entry, found)
                }

                is JSONArray -> {
                    for (i in 0 until entry.length()) {
                        entry.optJSONObject(i)?.let { collectPlayerJsonSources(it, found) }
                    }
                }
            }
        }
    }

    private fun collectSourceObject(
        entry: JSONObject,
        found: LinkedHashMap<String, FoundSource>,
    ) {
        val urlValue =
            listOf("file", "src", "url").firstNotNullOfOrNull { key ->
                entry.optString(key).takeIf { it.isNotBlank() }
            } ?: return
        val url = sanitize(urlValue) ?: return
        val height = heightFromEntry(entry)
        val type =
            entry
                .optString("type")
                .substringBefore(';')
                .trim()
                .lowercase()
        val isHls = type.contains("mpegurl") || url.contains(".m3u8", ignoreCase = true)
        val isDash = type.contains("dash+xml") || url.contains(".mpd", ignoreCase = true)
        found.putIfAbsent(url, FoundSource(url, height, isHls, isDash, "Player config"))
    }

    private fun heightFromEntry(entry: JSONObject): Int {
        entry
            .optInt("height", 0)
            .takeIf { it > 0 }
            ?.let { return it }
        val label = entry.optString("label")
        return heightLabelRegex
            .find(label)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull() ?: 0
    }

    // --- Kaltura ---

    private fun kalturaSources(html: String): List<String> {
        val sources = mutableListOf<String>()
        kalturaVideoTagRegex.findAll(html).forEach { tagMatch ->
            val entryId = tagMatch.groupValues[1]
            val partnerId = kalturaPartnerRegex.find(html)?.groupValues?.getOrNull(1) ?: return@forEach
            val manifest =
                "https://www.kaltura.com/p/$partnerId/sp/${partnerId}00/playManifest" +
                    "/entryId/$entryId/protocol/https/format/url/a.mp4"
            sources += manifest
        }
        kWidgetAnchor.findAll(html).forEach { anchorMatch ->
            val body = extractBalancedObject(html, anchorMatch.range.last + 1) ?: return@forEach
            val config = runCatching { JSONObject(body) }.getOrNull() ?: return@forEach
            val entryId = config.optString("entry_id").takeIf { it.isNotBlank() } ?: return@forEach
            val partnerId = config.optString("wid").removePrefix("_").takeIf { it.isNotBlank() } ?: return@forEach
            val manifest =
                "https://www.kaltura.com/p/$partnerId/sp/${partnerId}00/playManifest" +
                    "/entryId/$entryId/protocol/https/format/url/a.mp4"
            sources += manifest
        }
        return sources.distinct()
    }

    // --- Hydration JSON deep walk ---

    private fun walkJsonForMedia(
        node: Any,
        found: LinkedHashMap<String, FoundSource>,
        depth: Int,
    ) {
        if (depth > MAX_JSON_DEPTH || found.size >= MAX_RETURNED_SOURCES) return
        when (node) {
            is JSONObject -> {
                // Height labels frequently sit beside the URL entry (e.g. video_versions).
                val localHeight =
                    node.optInt("height", 0).takeIf { it > 0 }
                        ?: heightKeyRegex
                            .find(node.toString())
                            ?.groupValues
                            ?.getOrNull(1)
                            ?.toIntOrNull()
                        ?: 0
                val keys = node.keys()
                while (keys.hasNext() && found.size < MAX_RETURNED_SOURCES) {
                    val key = keys.next()
                    val value = node.opt(key) ?: continue
                    if (value is String) {
                        if (isMediaLikeKey(key)) {
                            val url = sanitize(value) ?: continue
                            if (urlLooksLikeMedia(url)) addFound(found, url, localHeight, "Hydration JSON")
                        }
                    } else {
                        walkJsonForMedia(value, found, depth + 1)
                    }
                }
            }

            is JSONArray -> {
                val length = minOf(node.length(), MAX_JSON_NODES)
                for (i in 0 until length) {
                    if (found.size >= MAX_RETURNED_SOURCES) break
                    node.opt(i)?.let { walkJsonForMedia(it, found, depth + 1) }
                }
            }
        }
    }

    /**
     * Extracts the balanced, string-aware `{...}` object literal starting at or after
     * [fromIndex]; mirrors PlatformMediaExtractors.extractJsObjectAfter but starts from an
     * already-known anchor position so every setup call on a page can be visited.
     */
    private fun extractBalancedObject(
        html: String,
        fromIndex: Int,
    ): String? {
        val open = html.indexOf('{', fromIndex.coerceAtLeast(0)).takeIf { it >= 0 } ?: return null
        var depth = 0
        var quote: Char? = null
        var escaped = false
        for (i in open until minOf(html.length, open + MAX_BALANCED_OBJECT_CHARS)) {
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

                '{' -> {
                    depth++
                }

                '}' -> {
                    depth--
                    if (depth == 0) return html.substring(open, i + 1)
                }
            }
        }
        return null
    }

    private fun isMediaLikeKey(key: String): Boolean =
        key.equals("url", true) ||
            key.equals("src", true) ||
            key.equals("file", true) ||
            key.equals("hls", true) ||
            key.equals("hlsUrl", true) ||
            key.equals("manifestUrl", true) ||
            key.equals("playbackUrl", true) ||
            key.equals("contentUrl", true) ||
            key.equals("videoUrl", true) ||
            key.equals("streamUrl", true) ||
            key.equals("mediaUrl", true)

    private fun urlLooksLikeMedia(url: String): Boolean {
        val lower = url.substringBefore('?').lowercase()
        return lower.endsWith(".mp4") || lower.endsWith(".m4v") || lower.endsWith(".webm") ||
            lower.endsWith(".mov") || lower.endsWith(".m3u8") || lower.endsWith(".mpd")
    }

    // --- Shared helpers ---

    private fun addFound(
        found: LinkedHashMap<String, FoundSource>,
        url: String,
        heightHint: Int,
        kind: String = "Inline page source",
    ) {
        if (found.size >= MAX_RETURNED_SOURCES) return
        val isHls = url.substringBefore('?').endsWith(".m3u8", ignoreCase = true) || url.contains(".m3u8?", ignoreCase = true)
        val isDash = url.substringBefore('?').endsWith(".mpd", ignoreCase = true) || url.contains(".mpd?", ignoreCase = true)
        val existing = found[url]
        if (existing == null) {
            found[url] = FoundSource(url, heightHint, isHls, isDash, kind)
        } else if (existing.height < heightHint) {
            found[url] = existing.copy(height = heightHint)
        }
    }

    private fun heightNear(
        html: String,
        fromIndex: Int,
    ): Int {
        val windowStart = (fromIndex - HEIGHT_HINT_BACK_CHARS).coerceAtLeast(0)
        val window = html.substring(windowStart, (fromIndex + HEIGHT_HINT_FORWARD_CHARS).coerceAtMost(html.length))
        return heightLabelRegex
            .findAll(window)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .firstOrNull() ?: 0
    }

    private fun resolve(
        raw: String,
        baseUrl: String,
    ): String {
        val trimmed = raw.trim()
        // Protocol-relative values are unambiguous regardless of the page base URL.
        if (trimmed.startsWith("//")) return "https:$trimmed"
        if (baseUrl.isBlank()) return trimmed
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) return trimmed
        if (!trimmed.startsWith("/")) return trimmed
        val base = runCatching { URI(baseUrl) }.getOrNull() ?: return trimmed
        val scheme = base.scheme ?: return trimmed
        val port = if (base.port > 0) ":${base.port}" else ""
        return "$scheme://${base.host ?: return trimmed}$port$trimmed"
    }

    /**
     * Accepts only plain http(s) URLs without embedded credentials, opaque references
     * (blob:, data:) and oversized strings, mirroring PlatformMediaExtractors.sanitizeMediaUrl.
     */
    internal fun sanitize(value: String?): String? {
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
