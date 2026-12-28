package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Platform-specific extraction of publicly available media for Instagram, TikTok, X, Aparat,
 * Dailymotion, and Reddit posts. The Aparat, Dailymotion, and Reddit parsers follow the public
 * data paths documented by yt-dlp's extractors (page player options, the public player
 * metadata endpoint, and the post's public .json view respectively).
 *
 * Design constraints, consistent with the rest of the media pipeline:
 * - Only public content the browser could already render is parsed. There is no login-wall
 *   bypass, no authenticated/private API call, no credential capture, and no DRM handling.
 * - Parsers are pure functions of fetched text; all network fetching stays in
 *   [MediaSnifferEngine.probePlatformPage] so the browser's existing redirect, origin,
 *   header-context, and cookie policies always apply.
 * - Extraction is strictly additive and fails closed: any parse failure returns null and the
 *   established generic discovery pipeline (DOM sniffing, network hooks, MSE attribution)
 *   remains the sole source of truth.
 */
object PlatformMediaExtractors {
    data class PlatformExtraction(
        val title: String,
        val primaryUrl: String,
        val thumbnailUrl: String = "",
        val durationSeconds: Double = 0.0,
        val width: Int = 0,
        val height: Int = 0,
        val isAudioOnly: Boolean = false,
        val confidenceScore: Int,
        val qualities: List<MediaQualityOption>,
        /** Master HLS playlist the probe should expand into per-resolution qualities. */
        val hlsManifestUrl: String = "",
        /** DASH manifest the probe should expand into per-representation qualities. */
        val dashManifestUrl: String = "",
    )

    private const val MAX_PROCESSED_HTML_CHARS = 3_000_000

    /** Caps generic fallback output so a page full of unrelated media links cannot explode the quality list. */
    private const val MAX_GENERIC_QUALITIES = 24
    private const val MAX_HYDRATION_SCAN_CHARS = 2_000_000
    private const val X_SYNDICATION_PREFIX = "https://cdn.syndication.twimg.com/tweet-result?id="
    private const val X_SYNDICATION_SUFFIX = "&token=x&lang=en"

    private const val MAX_REMOTE_DEFINITIONS = 2
    private const val BILIBILI_PLAYURL_PREFIX = "https://api.bilibili.tv/intl/gateway/web/playurl?"
    private const val FC2_ORIGIN = "https://video.fc2.com"
    private const val FC2_PLAYLIST_PREFIX = "$FC2_ORIGIN/api/v3/videoplaylist/"

    private val pornhubEmbedRegex = Regex("""https://www\.pornhub\.com/embed/[A-Za-z0-9]+""")
    private val bilibiliPlayRegex = Regex("/play/(\\d+)(?:/(\\d+))?")
    private val bilibiliVideoRegex = Regex("/video/(\\d+)")
    private val fc2ContentRegex = Regex("/content/([A-Za-z0-9]+)")

    private const val DAILYMOTION_METADATA_PREFIX = "https://www.dailymotion.com/player/metadata/video/"
    private const val DAILYMOTION_METADATA_SUFFIX = "?app=com.dailymotion.neon"
    private const val APARAT_EMBED_PREFIX =
        "https://www.aparat.com/video/video/embed/vt/frame/showvideo/yes/videohash/"

    private val aparatPathRegex = Regex("^/(?:v/|video/video/embed/(?:vt/frame/showvideo/yes/)?videohash/)([A-Za-z0-9]+)(?:[/?#].*)?$")
    private val dailymotionPathRegex = Regex("^/(?:embed/)?video/([A-Za-z0-9]+)(?:_[^/]*)?/?$")
    private val dailymotionIdRegex = Regex("^[A-Za-z0-9]{5,}$")
    private val redditPostRegex = Regex("^/(?:(?:r|user|u)/[^/]+/)?comments/([A-Za-z0-9]+)(?:/[^?#]*)?$")
    private val dailymotionSizeRegex = Regex("/H264-(\\d+)x(\\d+)")
    private val heightLabelRegex = Regex("(\\d{3,4})\\s*[pP]")

    private val instagramPostRegex = Regex("^/(?:p|reel|reels|tv)/[A-Za-z0-9_-]+/?$")

    // Matches both /<user>/status/<id> and the /i/web/status/<id> permalink form.
    private val xStatusRegex = Regex("^/(?:i/web/)?(?:[^/?]+/)?status/(\\d+)/?$")

    private val vimeoIdRegex = Regex("^/(?:video/)?(\\d+)(?:[/?#].*)?$")
    private val vimeoPlayerRegex = Regex("^/video/(\\d+)(?:[/?#].*)?$")

    // --- New platform URL shapes (Pinterest / Twitch / Imgur / Streamable / VK / OK.ru) ---

    private val pinterestPinRegex = Regex("^/pin/(\\d+)(?:[/?#].*)?$")

    private val twitchVodRegex = Regex("^/videos/(\\d+)(?:[/?#].*)?$")
    private val twitchClipRegex = Regex("^/(?:[^/]+/)?clip/([A-Za-z0-9_-]+)(?:[/?#].*)?$")
    private val twitchClipSlugRegex = Regex("^/([A-Za-z0-9_-]+)(?:[/?#].*)?$")

    private val imgurGifvRegex = Regex("^/([A-Za-z0-9]{4,10})\\.gifv/?$")
    private val imgurGalleryRegex = Regex("^/(?:gallery|a)/([A-Za-z0-9]{4,10})(?:[/?#].*)?$")
    private val imgurDirectRegex = Regex("^/([A-Za-z0-9]{4,10})\\.(mp4|webm|gif|gifv)$", RegexOption.IGNORE_CASE)

    private val streamablePathRegex = Regex("^/([A-Za-z0-9]{3,12})(?:[/?#].*)?$")

    private val vkVideoPathRegex = Regex("^/video(-?\\d+_\\d+)(?:[/?#].*)?$")
    private val vkClipZParamRegex = Regex("(?:^|&)(?:z|q)=(?:clip-?)?(-?\\d+_\\d+)")

    private val okRuVideoPathRegex = Regex("^/(?:video|live)/(\\d+)(?:[/?#].*)?$")

    // --- Music sites ---

    private val bandcampPathRegex = Regex("^/(?:track|album)/[^/]+/?$")
    private val soundCloudAssetRegex = Regex("src=\"(https://a-v2\\.sndcdn\\.com/assets/[^\"]+\\.js)\"")
    private val soundCloudClientIdRegex = Regex("client_id\\s*[:=]\\s*\"?([A-Za-z0-9]{32})")
    private const val MAX_SOUNDCLOUD_ASSETS = 3

    // Watch pages whose players expose setVideoUrl*/playerConfig/mediaDefinitions inline.
    private val inlinePlayerHosts =
        setOf(
            "xvideos.com",
            "xvideos.es",
            "xnxx.com",
            "xhamster.com",
            "xhamster.desi",
            "redtube.com",
            "spankbang.com",
            "thumbzilla.com",
            "thumbzilla.org",
        )

    // --- URL matching (pure, host/suffix based, mirrors MediaPlatformDetector) ---

    fun isSupported(url: String): Boolean =
        matchInstagramPost(url) != null || matchTikTokVideo(url) != null || matchXStatus(url) != null ||
            matchAparatVideo(url) != null || matchDailymotionVideo(url) != null || matchRedditPost(url) != null ||
            matchVimeoVideo(url) != null || matchFacebookVideo(url) != null || matchSoundCloudTrack(url) != null ||
            matchPinterestPin(url) != null || matchTwitchPage(url) != null || matchImgurUrl(url) != null ||
            matchStreamable(url) != null || matchVkVideo(url) != null || matchOkRuVideo(url) != null ||
            matchEporner(url) || matchPornhub(url) || bilibiliTvApiUrl(url) != null || matchFc2(url) != null ||
            matchInlinePlayerPage(url) || matchBandcamp(url) != null

    /** Returns the Aparat video hash of a watch or embed page, or null. */
    internal fun matchAparatVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "aparat.com" && !host.endsWith(".aparat.com")) return null
        return aparatPathRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    /** Returns the Dailymotion xid of a watch, embed, short (dai.ly), or player page, or null. */
    internal fun matchDailymotionVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.rawPath.orEmpty()
        return when {
            host == "dai.ly" || host == "www.dai.ly" -> {
                path.trim('/').takeIf { dailymotionIdRegex.matches(it) }
            }

            host == "geo.dailymotion.com" -> {
                queryParam(uri, "video")?.takeIf { dailymotionIdRegex.matches(it) }
            }

            host == "dailymotion.com" || host.endsWith(".dailymotion.com") -> {
                dailymotionPathRegex
                    .matchEntire(path)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.takeIf { dailymotionIdRegex.matches(it) }
            }

            else -> {
                null
            }
        }
    }

    /** Returns the Reddit post id of a comments permalink, or null. */
    internal fun matchRedditPost(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "reddit.com" && !host.endsWith(".reddit.com")) return null
        return redditPostRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    internal fun matchInstagramPost(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "instagram.com") && !hostMatches(host, "instagr.am")) return null
        return instagramPostRegex.matchEntire(uri.rawPath.orEmpty())?.value
    }

    internal fun matchTikTokVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "tiktok.com")) return null
        val path = uri.rawPath.orEmpty()
        if (host.startsWith("vm.") || host.startsWith("vt.")) return path
        return if (path.contains("/video/")) path else null
    }

    /** Returns the numeric status id of a public tweet/post URL, or null. */
    internal fun matchXStatus(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "twitter.com") && !hostMatches(host, "x.com")) return null
        return xStatusRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    /**
     * Extracts downloadable candidates for a supported platform page. Returns null when the
     * page cannot be fetched or no verified public media can be found.
     */
    suspend fun extract(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        return runCatching {
            if (matchInstagramPost(pageUrl) != null) return@runCatching extractInstagram(pageUrl, fetchText)
            if (matchTikTokVideo(pageUrl) != null) return@runCatching extractTikTok(pageUrl, fetchText)
            val tweetId = matchXStatus(pageUrl)
            if (tweetId != null) return@runCatching extractX(pageUrl, tweetId, fetchText)
            val aparatId = matchAparatVideo(pageUrl)
            if (aparatId != null) return@runCatching extractAparat(pageUrl, aparatId, fetchText)
            val dailymotionId = matchDailymotionVideo(pageUrl)
            if (dailymotionId != null) return@runCatching extractDailymotion(dailymotionId, fetchText)
            if (matchRedditPost(pageUrl) != null) return@runCatching extractReddit(pageUrl, fetchText)
            matchVimeoVideo(pageUrl)?.let { return@runCatching extractVimeo(pageUrl, it, fetchText) }
            matchFacebookVideo(pageUrl)?.let { return@runCatching extractFacebook(pageUrl, fetchText) }
            matchSoundCloudTrack(pageUrl)?.let { return@runCatching extractSoundCloud(pageUrl, fetchText) }
            matchBandcamp(pageUrl)?.let { return@runCatching extractBandcamp(pageUrl, fetchText) }
            matchPinterestPin(pageUrl)?.let { return@runCatching extractPinterest(pageUrl, fetchText) }
            matchTwitchPage(pageUrl)?.let { return@runCatching extractTwitch(pageUrl, fetchText) }
            matchImgurUrl(pageUrl)?.let { return@runCatching extractImgur(pageUrl, fetchText) }
            matchStreamable(pageUrl)?.let { return@runCatching extractStreamable(it, fetchText) }
            matchVkVideo(pageUrl)?.let { return@runCatching extractVk(pageUrl, fetchText) }
            matchOkRuVideo(pageUrl)?.let { return@runCatching extractOkRu(pageUrl, fetchText) }
            if (matchEporner(pageUrl)) return@runCatching extractEporner(pageUrl, fetchText)
            if (matchPornhub(pageUrl)) return@runCatching extractPornhub(pageUrl, fetchText)
            bilibiliTvApiUrl(pageUrl)?.let { return@runCatching extractBilibiliTv(pageUrl, it, fetchText) }
            matchFc2(pageUrl)?.let { return@runCatching extractFc2(it, fetchText) }
            // Generic, fail-closed fallback for any other page: OpenGraph / JSON-LD /
            // server-rendered <video>/<source> / inline HLS/DASH URLs. Keeps the established
            // platform-specific parsers authoritative when they apply.
            extractGeneric(pageUrl, fetchText)
        }.getOrNull()
    }

    // --- Instagram ---

    private suspend fun extractInstagram(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        val qualities = LinkedHashMap<String, MediaQualityOption>()

        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "og:video:url")
                    ?: metaContent(html, "og:video"),
            )
        ogVideo?.let {
            qualities.putIfAbsent(it, videoQuality("Original (MP4)", height = 0, url = it))
        }

        // Embedded page JSON carries video_versions with explicit heights for public posts.
        extractJsonArray(html, "video_versions")?.let { versions ->
            for (i in 0 until versions.length()) {
                val version = versions.optJSONObject(i) ?: continue
                val url = sanitizeMediaUrl(version.optString("url")) ?: continue
                val type =
                    version
                        .optString("type")
                        .substringBefore(';')
                        .trim()
                        .lowercase()
                val height = version.optInt("height", 0)
                val option =
                    when {
                        type.contains("mpegurl") -> {
                            MediaQualityOption(
                                label = "Auto Quality (HLS -> MP4)",
                                resolutionHeight = height,
                                url = url,
                                format = "HLS",
                                mimeType = "application/vnd.apple.mpegurl",
                                isHls = true,
                            )
                        }

                        type.isNotEmpty() && !type.startsWith("video/") -> {
                            continue
                        }

                        else -> {
                            videoQuality(labelForHeight(height), height, url)
                        }
                    }
                qualities.putIfAbsent(url, option)
            }
        }

        if (qualities.isEmpty()) return null
        val best = qualities.values.maxBy { it.resolutionHeight }
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Instagram Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            height = best.resolutionHeight,
            confidenceScore = if (ogVideo != null) 88 else 78,
            qualities = qualities.values.sortedByDescending { it.resolutionHeight },
        )
    }

    // --- TikTok ---

    private suspend fun extractTikTok(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null

        // Primary evidence: the hydration payload of the official web player.
        scriptJson(html, "__UNIVERSAL_DATA_FOR_REHYDRATION__")
            ?.let { json -> runCatching { JSONObject(json) }.getOrNull() }
            ?.optJSONObject("__DEFAULT_SCOPE__")
            ?.optJSONObject("webapp.video-detail")
            ?.optJSONObject("itemInfo")
            ?.optJSONObject("itemStruct")
            ?.let { item -> parseTikTokItem(item)?.let { return it } }

        // Fallback: OpenGraph metadata.
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "og:video:url")
                    ?: metaContent(html, "og:video"),
            ) ?: return null
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "TikTok Video" },
            primaryUrl = ogVideo,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            confidenceScore = 76,
            qualities = listOf(videoQuality("Original (MP4)", height = 0, url = ogVideo)),
        )
    }

    private fun parseTikTokItem(item: JSONObject): PlatformExtraction? {
        val video = item.optJSONObject("video") ?: return null
        val qualities = LinkedHashMap<String, MediaQualityOption>()

        video.optJSONArray("bitrateInfo")?.let { bitrateInfo ->
            for (i in 0 until bitrateInfo.length()) {
                val entry = bitrateInfo.optJSONObject(i) ?: continue
                val playAddr = entry.optJSONObject("PlayAddr") ?: continue
                val url = sanitizeMediaUrl(playAddr.optJSONArray("UrlList")?.optString(0)) ?: continue
                val height = playAddr.optInt("Height", 0)
                val width = playAddr.optInt("Width", 0)
                val sizeBytes = playAddr.optLong("DataSize", -1L)
                qualities.putIfAbsent(
                    url,
                    videoQuality(labelForHeight(height), height, url).copy(
                        resolutionWidth = width,
                        sizeBytes = if (sizeBytes > 0L) sizeBytes else -1L,
                    ),
                )
            }
        }
        sanitizeMediaUrl(video.optString("playAddr"))?.let {
            qualities.putIfAbsent(it, videoQuality("Original (MP4)", video.optInt("height", 0), it))
        }
        sanitizeMediaUrl(video.optString("downloadAddr"))?.let {
            qualities.putIfAbsent(it, videoQuality("Watermarked (MP4)", video.optInt("height", 0), it))
        }
        if (qualities.isEmpty()) return null

        val allQualities = qualities.values.toMutableList()
        sanitizeMediaUrl(item.optJSONObject("music")?.optString("playUrl"))?.let { audioUrl ->
            allQualities.add(
                MediaQualityOption(
                    label = "Audio Only (MP3)",
                    resolutionHeight = 0,
                    url = audioUrl,
                    format = "MP3",
                    mimeType = "audio/mpeg",
                ),
            )
        }

        val best = qualities.values.maxBy { it.resolutionHeight }
        return PlatformExtraction(
            title = item.optString("desc").trim().ifBlank { "TikTok Video" },
            primaryUrl = best.url,
            thumbnailUrl = video.optString("cover"),
            durationSeconds = video.optDouble("duration", 0.0),
            width = best.resolutionWidth,
            height = best.resolutionHeight,
            confidenceScore = 86,
            qualities = allQualities,
        )
    }

    // --- X (Twitter) ---

    private suspend fun extractX(
        pageUrl: String,
        tweetId: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        // The syndication endpoint serves the same public payload the official web embed uses.
        fetchText("$X_SYNDICATION_PREFIX$tweetId$X_SYNDICATION_SUFFIX")?.let { json ->
            parseTweetResult(json)?.let { return it }
        }

        // Fallback: server-rendered OpenGraph metadata on the post page.
        val html = fetchText(pageUrl)?.capped() ?: return null
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "twitter:player:stream")
                    ?: metaContent(html, "og:video"),
            ) ?: return null
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "X Video" },
            primaryUrl = ogVideo,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            confidenceScore = 74,
            qualities = listOf(videoQuality("Original (MP4)", height = 0, url = ogVideo)),
        )
    }

    private fun parseTweetResult(json: String): PlatformExtraction? {
        val tweet = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val mediaDetails = tweet.optJSONArray("mediaDetails") ?: return null

        val qualities = LinkedHashMap<String, MediaQualityOption>()
        var durationSeconds = 0.0
        var thumbnailUrl = ""
        var hasVideo = false

        for (i in 0 until mediaDetails.length()) {
            val media = mediaDetails.optJSONObject(i) ?: continue
            if (thumbnailUrl.isBlank()) thumbnailUrl = media.optString("media_url_https")
            if (media.optString("type") != "video") continue
            val videoInfo = media.optJSONObject("video_info") ?: continue
            // The syndication payload normally nests duration_millis inside video_info, but some
            // responses expose it on the media object itself; accept either location.
            val durationMillis =
                videoInfo.optLong(
                    "duration_millis",
                    media.optLong("duration_millis", 0L),
                )
            durationSeconds = maxOf(durationSeconds, durationMillis / 1000.0)
            val variants = videoInfo.optJSONArray("variants") ?: continue
            hasVideo = true

            for (j in 0 until variants.length()) {
                val variant = variants.optJSONObject(j) ?: continue
                val url = sanitizeMediaUrl(variant.optString("url")) ?: continue
                val contentType =
                    variant
                        .optString("content_type")
                        .substringBefore(';')
                        .trim()
                        .lowercase()
                val bitrate = variant.optLong("bitrate", 0L)
                val option =
                    when (contentType) {
                        "application/x-mpegurl" -> {
                            MediaQualityOption(
                                label = "Auto Quality (HLS -> MP4)",
                                resolutionHeight = 0,
                                url = url,
                                format = "HLS",
                                mimeType = "application/vnd.apple.mpegurl",
                                bandwidthBps = bitrate,
                                isHls = true,
                            )
                        }

                        "video/mp4" -> {
                            videoQuality(labelForBitrate(bitrate), height = 0, url = url)
                                .copy(bandwidthBps = bitrate)
                        }

                        else -> {
                            continue
                        }
                    }
                qualities.putIfAbsent(url, option)
            }
        }
        if (!hasVideo || qualities.isEmpty()) return null

        // Prefer the highest-bitrate progressive MP4 as the primary source; keep HLS as an
        // additional quality option when the payload exposes one.
        val videoOnly = qualities.values.filter { !it.isHls }
        val best = videoOnly.maxByOrNull { it.bandwidthBps } ?: qualities.values.first()
        return PlatformExtraction(
            title =
                tweet
                    .optString("text")
                    .trim()
                    .lineSequence()
                    .firstOrNull()
                    .orEmpty()
                    .ifBlank { "X Video" },
            primaryUrl = best.url,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = durationSeconds,
            confidenceScore = 85,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { it.isHls.not() }
                        .thenByDescending { it.bandwidthBps },
                ),
        )
    }

    // --- Aparat ---

    private suspend fun extractAparat(
        pageUrl: String,
        videoHash: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val pageHtml = fetchText(pageUrl)?.capped()
        pageHtml?.let { html -> parseAparatPage(html)?.let { return it } }
        // The watch page may be a client-rendered shell; the embed player always inlines options.
        val embedHtml = fetchText(APARAT_EMBED_PREFIX + videoHash)?.capped() ?: return null
        return parseAparatPage(embedHtml, titleFallbackHtml = pageHtml)
    }

    internal fun parseAparatPage(
        html: String,
        titleFallbackHtml: String? = null,
    ): PlatformExtraction? {
        val options =
            extractJsObjectAfter(html, Regex("options\\s*=\\s*(?=\\{)"))
                ?.let { runCatching { JSONObject(it) }.getOrNull() }
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        var hlsUrl = ""

        options?.optJSONArray("multiSRC")?.let { groups ->
            for (g in 0 until groups.length()) {
                val group = groups.optJSONArray(g) ?: groups.optJSONObject(g)?.let { JSONArray().put(it) } ?: continue
                for (i in 0 until group.length()) {
                    val item = group.optJSONObject(i) ?: continue
                    val url = sanitizeMediaUrl(item.optString("src")) ?: continue
                    val type = item.optString("type").lowercase()
                    val label = item.optString("label")
                    if (type.contains("mpegurl") || url.contains(".m3u8")) {
                        if (hlsUrl.isBlank()) hlsUrl = url
                        qualities.putIfAbsent(url, hlsQuality(url, height = 0))
                    } else {
                        val height =
                            heightLabelRegex
                                .find(label)
                                ?.groupValues
                                ?.getOrNull(1)
                                ?.toIntOrNull() ?: 0
                        qualities.putIfAbsent(url, videoQuality(labelForHeight(height), height, url))
                    }
                }
            }
        }

        // Fallbacks used by some page variants: JSON-LD contentUrl and OpenGraph video.
        if (qualities.isEmpty()) {
            val candidates =
                listOfNotNull(
                    jsonLdString(html, "contentUrl"),
                    metaContent(html, "og:video:secure_url"),
                    metaContent(html, "og:video"),
                )
            candidates.mapNotNull(::sanitizeMediaUrl).forEach { url ->
                if (url.contains(".m3u8")) {
                    if (hlsUrl.isBlank()) hlsUrl = url
                    qualities.putIfAbsent(url, hlsQuality(url, 0))
                } else {
                    qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
                }
            }
        }
        if (qualities.isEmpty()) return null

        val progressive = qualities.values.filter { !it.isHls }
        val best = progressive.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()
        val title =
            jsonLdString(html, "name")
                ?: metaContent(html, "og:title")
                ?: titleFallbackHtml?.let { metaContent(it, "og:title") ?: jsonLdString(it, "name") }
                ?: htmlTitle(html)
        return PlatformExtraction(
            title = title.orEmpty().ifBlank { "Aparat Video" },
            primaryUrl = best.url,
            thumbnailUrl =
                sanitizeMediaUrl(options?.optString("poster"))
                    .orEmpty()
                    .ifBlank { metaContent(html, "og:image").orEmpty() },
            durationSeconds = options?.optDouble("duration", 0.0)?.takeIf { !it.isNaN() } ?: 0.0,
            height = best.resolutionHeight,
            confidenceScore = if (options != null) 87 else 75,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
            hlsManifestUrl = hlsUrl,
        )
    }

    // --- Dailymotion ---

    private suspend fun extractDailymotion(
        xid: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val json = fetchText(DAILYMOTION_METADATA_PREFIX + xid + DAILYMOTION_METADATA_SUFFIX) ?: return null
        return parseDailymotionMetadata(json)
    }

    internal fun parseDailymotionMetadata(json: String): PlatformExtraction? {
        val metadata = runCatching { JSONObject(json) }.getOrNull() ?: return null
        // Geo-blocked, private, password-protected, or removed videos expose an error object.
        if (metadata.optJSONObject("error") != null) return null
        val qualitiesJson = metadata.optJSONObject("qualities") ?: return null

        val qualities = LinkedHashMap<String, MediaQualityOption>()
        var hlsUrl = ""
        val keys = qualitiesJson.keys()
        while (keys.hasNext()) {
            val qualityKey = keys.next()
            val entries = qualitiesJson.optJSONArray(qualityKey) ?: continue
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val type = entry.optString("type").lowercase()
                if (type == "application/vnd.lumberjack.manifest") continue
                val url = sanitizeMediaUrl(entry.optString("url").substringBefore('#')) ?: continue
                if (type.contains("mpegurl")) {
                    if (hlsUrl.isBlank() || qualityKey == "auto") hlsUrl = url
                    qualities.putIfAbsent(url, hlsQuality(url, qualityKey.toIntOrNull() ?: 0))
                } else if (type.startsWith("video/") || type.isBlank()) {
                    val size = dailymotionSizeRegex.find(url)
                    val width = size?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    val height = size?.groupValues?.getOrNull(2)?.toIntOrNull() ?: qualityKey.toIntOrNull() ?: 0
                    qualities.putIfAbsent(
                        url,
                        videoQuality(labelForHeight(height), height, url).copy(resolutionWidth = width),
                    )
                }
            }
        }
        if (qualities.isEmpty()) return null

        val thumbnails = metadata.optJSONObject("thumbnails")
        var thumbnail = ""
        var thumbHeight = -1
        if (thumbnails != null) {
            val thumbKeys = thumbnails.keys()
            while (thumbKeys.hasNext()) {
                val key = thumbKeys.next()
                val h = key.toIntOrNull() ?: continue
                val url = sanitizeMediaUrl(thumbnails.optString(key)) ?: continue
                if (h > thumbHeight) {
                    thumbHeight = h
                    thumbnail = url
                }
            }
        }
        val progressive = qualities.values.filter { !it.isHls }
        val best = progressive.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()
        return PlatformExtraction(
            title = metadata.optString("title").trim().ifBlank { "Dailymotion Video" },
            primaryUrl = best.url,
            thumbnailUrl = thumbnail,
            durationSeconds = metadata.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            width = best.resolutionWidth,
            height = best.resolutionHeight,
            confidenceScore = 88,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
            hlsManifestUrl = hlsUrl,
        )
    }

    // --- Reddit ---

    private suspend fun extractReddit(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val json = fetchText(redditJsonUrl(pageUrl) ?: return null) ?: return null
        return parseRedditPost(json)
    }

    /** The public .json view of the same post on the page's own host. */
    internal fun redditJsonUrl(pageUrl: String): String? {
        val uri = safeUri(pageUrl) ?: return null
        val host = uri.host?.lowercase() ?: return null
        val apiHost = if (host == "old.reddit.com" || host == "www.reddit.com" || host == "new.reddit.com") host else "www.reddit.com"
        val path = uri.rawPath.orEmpty().trimEnd('/')
        if (redditPostRegex.matchEntire(path) == null) return null
        return "https://$apiHost$path/.json?raw_json=1"
    }

    internal fun parseRedditPost(json: String): PlatformExtraction? {
        val root = runCatching { JSONArray(json) }.getOrNull() ?: return null
        val post =
            root
                .optJSONObject(0)
                ?.optJSONObject("data")
                ?.optJSONArray("children")
                ?.optJSONObject(0)
                ?.optJSONObject("data") ?: return null

        val candidates = mutableListOf(post)
        post.optJSONArray("crosspost_parent_list")?.let { list ->
            for (i in 0 until list.length()) list.optJSONObject(i)?.let(candidates::add)
        }
        val video: JSONObject =
            candidates.firstNotNullOfOrNull { candidate ->
                candidate.optJSONObject("secure_media")?.optJSONObject("reddit_video")
                    ?: candidate.optJSONObject("media")?.optJSONObject("reddit_video")
                    ?: candidate.optJSONObject("preview")?.optJSONObject("reddit_video_preview")
            } ?: return null

        val height = video.optInt("height", 0)
        val width = video.optInt("width", 0)
        val isGif = video.optBoolean("is_gif", false)
        val hlsUrl = sanitizeMediaUrl(decodeHtmlEntities(video.optString("hls_url")))
        val dashUrl = sanitizeMediaUrl(decodeHtmlEntities(video.optString("dash_url")))
        val fallbackUrl = sanitizeMediaUrl(decodeHtmlEntities(video.optString("fallback_url")))

        val qualities = mutableListOf<MediaQualityOption>()
        // HLS carries muxed audio, so it is the primary, complete source.
        hlsUrl?.let { qualities.add(hlsQuality(it, height).copy(resolutionWidth = width)) }
        fallbackUrl?.let { url ->
            val label = if (isGif) labelForHeight(height) else "${labelForHeight(height).removeSuffix(" (MP4)")} (MP4, no audio)"
            qualities.add(
                videoQuality(label, height, url).copy(
                    resolutionWidth = width,
                    bandwidthBps = video.optLong("bitrate_kbps", 0L) * 1000L,
                ),
            )
        }
        if (qualities.isEmpty()) return null

        val thumbnail =
            sanitizeMediaUrl(
                decodeHtmlEntities(
                    post
                        .optJSONObject("preview")
                        ?.optJSONArray("images")
                        ?.optJSONObject(0)
                        ?.optJSONObject("source")
                        ?.optString("url")
                        .orEmpty(),
                ),
            ) ?: sanitizeMediaUrl(post.optString("thumbnail")).orEmpty()
        return PlatformExtraction(
            title = decodeHtmlEntities(post.optString("title")).trim().ifBlank { "Reddit Video" },
            primaryUrl = qualities.first().url,
            thumbnailUrl = thumbnail,
            durationSeconds = video.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            width = width,
            height = height,
            confidenceScore = 86,
            qualities = qualities,
            hlsManifestUrl = hlsUrl.orEmpty(),
            dashManifestUrl = dashUrl.orEmpty(),
        )
    }

    // --- Shared helpers ---

    private fun hlsQuality(
        url: String,
        height: Int,
    ): MediaQualityOption =
        MediaQualityOption(
            label = if (height > 0) "${height}p (HLS -> MP4)" else "Auto Quality (HLS -> MP4)",
            resolutionHeight = height,
            url = url,
            format = "HLS",
            mimeType = "application/vnd.apple.mpegurl",
            isHls = true,
        )

    private fun audioQuality(
        label: String,
        url: String,
        mimeTypeOverride: String = "",
    ): MediaQualityOption {
        val format =
            audioFormatForUrl(url).ifBlank {
                if (mimeTypeOverride.contains("mp4")) "M4A" else "MP3"
            }
        return MediaQualityOption(
            label = label,
            resolutionHeight = 0,
            url = url,
            format = format,
            mimeType = mimeTypeOverride.ifBlank { audioMimeTypeForFormat(format) },
        )
    }

    /** Audio container per URL path extension; empty when the URL does not name an audio file. */
    internal fun audioFormatForUrl(url: String): String {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".mp3") -> "MP3"
            path.endsWith(".m4a") || path.endsWith(".m4b") -> "M4A"
            path.endsWith(".aac") -> "AAC"
            path.endsWith(".ogg") || path.endsWith(".oga") -> "OGG"
            path.endsWith(".opus") -> "OPUS"
            path.endsWith(".wav") -> "WAV"
            path.endsWith(".flac") -> "FLAC"
            path.endsWith(".weba") -> "WEBA"
            else -> ""
        }
    }

    internal fun audioMimeTypeForFormat(format: String): String =
        when (format.uppercase()) {
            "M4A", "MP4" -> "audio/mp4"
            "AAC" -> "audio/aac"
            "OGG", "OPUS" -> "audio/ogg"
            "WAV" -> "audio/wav"
            "FLAC" -> "audio/flac"
            "WEBA" -> "audio/webm"
            else -> "audio/mpeg"
        }

    private fun normalizeProtocolRelative(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.isNotEmpty() -> trimmed
            else -> null
        }
    }

    /** Adds a generic candidate, classifying audio containers separately from video. */
    private fun addGenericQuality(
        qualities: LinkedHashMap<String, MediaQualityOption>,
        url: String,
    ) {
        if (qualities.size >= MAX_GENERIC_QUALITIES) return
        val lower = url.lowercase()
        val audioFormat = audioFormatForUrl(url)
        when {
            lower.contains(".m3u8") -> {
                val option = hlsQuality(url, 0)
                val audioHint = lower.contains("audio")
                qualities.putIfAbsent(
                    url,
                    if (audioHint) option.copy(label = "Audio (HLS -> M4A)", mimeType = "audio/mp4") else option,
                )
            }

            lower.contains(".mpd") -> {
                qualities.putIfAbsent(url, videoQuality("DASH", 0, url))
            }

            audioFormat.isNotBlank() -> {
                qualities.putIfAbsent(url, audioQuality("Audio ($audioFormat)", url))
            }

            else -> {
                qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
            }
        }
    }

    private fun queryParam(
        uri: URI,
        name: String,
    ): String? =
        uri.rawQuery
            ?.split('&')
            ?.firstOrNull { it.substringBefore('=') == name }
            ?.substringAfter('=', "")
            ?.takeIf { it.isNotBlank() }

    private fun htmlTitle(html: String): String? =
        Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.let(::decodeHtmlEntities)
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    /** Reads a top-level string field from the first JSON-LD block that has it. */
    private fun jsonLdString(
        html: String,
        key: String,
    ): String? {
        val blocks =
            Regex(
                "<script[^>]+type=\"application/ld\\+json\"[^>]*>(.*?)</script>",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
            ).findAll(html)
        for (block in blocks) {
            val text = block.groupValues[1].trim()
            val obj =
                runCatching { JSONObject(text) }.getOrNull()
                    ?: runCatching { JSONArray(text).optJSONObject(0) }.getOrNull()
                    ?: continue
            val value = obj.optString(key).trim()
            if (value.isNotBlank()) return decodeHtmlEntities(value)
        }
        return null
    }

    /**
     * Extracts the balanced JavaScript object literal that starts right after [anchor], with
     * string-aware brace counting. Returns null when no complete object is found.
     */
    internal fun extractJsObjectAfter(
        html: String,
        anchor: Regex,
    ): String? {
        val match = anchor.find(html) ?: return null
        val open = html.indexOf('{', match.range.last + 1).takeIf { it >= 0 } ?: return null
        var depth = 0
        var quote: Char? = null
        var escaped = false
        for (i in open until minOf(html.length, open + 400_000)) {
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

    private fun videoQuality(
        label: String,
        height: Int,
        url: String,
    ): MediaQualityOption =
        MediaQualityOption(
            label = label,
            resolutionHeight = height,
            url = url,
            format = "MP4",
            mimeType = "video/mp4",
        )

    private fun labelForHeight(height: Int): String =
        when {
            height >= 2160 -> "2160p 4K (MP4)"
            height >= 1440 -> "1440p 2K (MP4)"
            height >= 1080 -> "1080p Full HD (MP4)"
            height >= 720 -> "720p HD (MP4)"
            height >= 480 -> "480p SD (MP4)"
            height > 0 -> "${height}p (MP4)"
            else -> "Original (MP4)"
        }

    private fun labelForBitrate(bitrate: Long): String = if (bitrate > 0) "${bitrate / 1000} kbps (MP4)" else "Original (MP4)"

    /**
     * Accepts only plain http(s) URLs without embedded credentials. Opaque browser references
     * (blob:, data:) and anything with user info are rejected, mirroring
     * MseNetworkAttributionPolicy's fail-closed posture.
     */
    internal fun sanitizeMediaUrl(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed.length > 8192) return null
        if (trimmed.startsWith("blob:", ignoreCase = true) || trimmed.startsWith("data:", ignoreCase = true)) {
            return null
        }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank() || uri.rawUserInfo != null) return null
        return uri.toASCIIString()
    }

    /** Exact host or a subdomain of [domain]; "box.com" must never match "x.com". */
    private fun hostMatches(
        host: String,
        domain: String,
    ): Boolean = host == domain || host.endsWith(".$domain")

    private fun safeUri(url: String): URI? = runCatching { URI(url.trim()) }.getOrNull()

    private fun String.capped(): String = if (length > MAX_PROCESSED_HTML_CHARS) substring(0, MAX_PROCESSED_HTML_CHARS) else this

    /** Reads the content attribute of an OpenGraph/meta tag in either attribute order. */
    internal fun metaContent(
        html: String,
        key: String,
    ): String? {
        val escapedKey = Regex.escape(key)
        val propertyFirst =
            Regex(
                "<meta[^>]+(?:property|name)=\"$escapedKey\"[^>]*?content=\"([^\"]*)\"",
                RegexOption.IGNORE_CASE,
            )
        val contentFirst =
            Regex(
                "<meta[^>]+content=\"([^\"]*)\"[^>]*?(?:property|name)=\"$escapedKey\"",
                RegexOption.IGNORE_CASE,
            )
        val raw =
            propertyFirst.find(html)?.groupValues?.getOrNull(1)
                ?: contentFirst.find(html)?.groupValues?.getOrNull(1)
                ?: return null
        return decodeHtmlEntities(raw).trim().takeIf { it.isNotBlank() }
    }

    private fun decodeHtmlEntities(value: String): String =
        value
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

    internal fun scriptJson(
        html: String,
        scriptId: String,
    ): String? {
        val regex =
            Regex(
                "<script[^>]+id=\"$scriptId\"[^>]*>(.*?)</script>",
                RegexOption.DOT_MATCHES_ALL,
            )
        return regex
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    /** Extracts the first top-level JSON array bound to [key] using bracket-depth scanning. */
    internal fun extractJsonArray(
        html: String,
        key: String,
    ): JSONArray? {
        val keyIndex = html.indexOf("\"$key\"")
        if (keyIndex < 0) return null
        val open = html.indexOf('[', keyIndex)
        if (open < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in open until minOf(html.length, open + 400_000)) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            when {
                inString && c == '\\' -> {
                    escaped = true
                }

                c == '"' -> {
                    inString = !inString
                }

                !inString && c == '[' -> {
                    depth++
                }

                !inString && c == ']' -> {
                    depth--
                    if (depth == 0) {
                        return runCatching { JSONArray(html.substring(open, i + 1)) }.getOrNull()
                    }
                }
            }
        }
        return null
    }

    // --- Vimeo ---

    /** Returns the Vimeo video id of a watch or player page, or null. */
    internal fun matchVimeoVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.rawPath.orEmpty()
        return when {
            host == "vimeo.com" || host == "www.vimeo.com" -> vimeoIdRegex.matchEntire(path)?.groupValues?.getOrNull(1)
            host == "player.vimeo.com" -> vimeoPlayerRegex.matchEntire(path)?.groupValues?.getOrNull(1)
            else -> null
        }
    }

    internal fun matchVimeo(url: String): String? = matchVimeoVideo(url)

    private suspend fun extractVimeo(
        pageUrl: String,
        videoId: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        // The player config endpoint is the documented public source of progressive files.
        val configUrl = "https://player.vimeo.com/video/$videoId/config"
        val json = fetchText(configUrl)?.capped() ?: fetchText(pageUrl)?.capped()
        if (json.isNullOrBlank()) return null
        return parseVimeoConfig(json, videoId)
    }

    internal fun parseVimeoConfig(
        json: String,
        videoId: String = "",
    ): PlatformExtraction? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val video = root.optJSONObject("video") ?: root.optJSONObject("request")?.optJSONObject("files") ?: root
        val requestFiles = root.optJSONObject("request")?.optJSONObject("files")
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        var hlsUrl = ""

        // Progressive (direct) files.
        val progressive =
            requestFiles?.optJSONArray("progressive")
                ?: video.optJSONArray("progressive")
        if (progressive != null) {
            for (i in 0 until progressive.length()) {
                val entry = progressive.optJSONObject(i) ?: continue
                val url = sanitizeMediaUrl(entry.optString("url")) ?: continue
                val height = entry.optInt("height", 0)
                val width = entry.optInt("width", 0)
                qualities.putIfAbsent(url, videoQuality(labelForHeight(height), height, url).copy(resolutionWidth = width))
            }
        }

        // HLS master.
        val hls =
            requestFiles?.optJSONObject("hls")
                ?: root.optJSONObject("request")?.optJSONObject("files")?.optJSONObject("hls")
        val hlsCdns = hls?.optJSONObject("cdns")
        if (hlsCdns != null) {
            val keys = hlsCdns.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val cdn = hlsCdns.optJSONObject(key) ?: continue
                val url = sanitizeMediaUrl(cdn.optString("url")) ?: continue
                if (url.contains(".m3u8")) {
                    if (hlsUrl.isBlank()) hlsUrl = url
                    qualities.putIfAbsent(url, hlsQuality(url, 0))
                }
            }
        }
        // Fallback: any hls url field.
        if (hlsUrl.isBlank()) {
            val fallbackHls = sanitizeMediaUrl(hls?.optString("url"))
            if (fallbackHls != null && fallbackHls.contains(".m3u8")) {
                hlsUrl = fallbackHls
                qualities.putIfAbsent(fallbackHls, hlsQuality(fallbackHls, 0))
            }
        }

        if (qualities.isEmpty()) return null
        val title =
            root.optJSONObject("video")?.optString("title")
                ?: video.optString("title").ifBlank { "Vimeo Video" }
        val thumb =
            sanitizeMediaUrl(
                root.optJSONObject("video")?.optString("thumbnail")
                    ?: root.optString("thumbnail_url"),
            ).orEmpty()
        val duration =
            root.optJSONObject("video")?.optDouble("duration", 0.0)
                ?: root.optDouble("duration", 0.0)
        val height = qualities.values.maxByOrNull { it.resolutionHeight }?.resolutionHeight ?: 0

        return PlatformExtraction(
            title = title.ifBlank { "Vimeo Video" },
            primaryUrl = (qualities.values.filter { !it.isHls }.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()).url,
            thumbnailUrl = thumb,
            durationSeconds = if (duration.isNaN()) 0.0 else duration,
            height = height,
            confidenceScore = 86,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
            hlsManifestUrl = hlsUrl,
        )
    }

    // --- Facebook ---

    /** Returns a stable marker when the URL is a Facebook watch/video page. */
    internal fun matchFacebookVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "facebook.com") && host != "fb.watch" && !host.endsWith(".fb.watch")) return null
        val path = uri.rawPath.orEmpty()
        if (host == "fb.watch" || host.endsWith(".fb.watch")) return path.trim('/').ifBlank { null }
        if (path.contains("/videos/") || path.contains("/watch") || path.contains("/reel") || path.contains("/video")) return path
        val v = queryParam(uri, "v")
        if (!v.isNullOrBlank()) return v
        return null
    }

    internal fun matchFacebook(url: String): String? = matchFacebookVideo(url)

    private suspend fun extractFacebook(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseFacebookPage(html, pageUrl)
    }

    internal fun parseFacebookPage(
        html: String,
        pageUrl: String = "",
    ): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        // Common embedded JSON fields.
        val hd = Regex("\"hd_src\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
        val sd = Regex("\"sd_src\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
        sanitizeMediaUrl(hd?.replace("\\/", "/"))?.let { qualities.putIfAbsent(it, videoQuality("HD (MP4)", 0, it)) }
        sanitizeMediaUrl(sd?.replace("\\/", "/"))?.let { qualities.putIfAbsent(it, videoQuality("SD (MP4)", 0, it)) }
        // Generic fallbacks.
        val ogVideo =
            sanitizeMediaUrl(metaContent(html, "og:video:secure_url") ?: metaContent(html, "og:video:url") ?: metaContent(html, "og:video"))
        ogVideo?.let { qualities.putIfAbsent(it, videoQuality("Original (MP4)", 0, it)) }
        val ogImage = metaContent(html, "og:image")

        // Inline HLS/DASH.
        val hlsUrl = Regex("https?://[^\"'<>\\s]+\\.m3u8[^\"'<>\\s]*").find(html)?.value
        val dashUrl = Regex("https?://[^\"'<>\\s]+\\.mpd[^\"'<>\\s]*").find(html)?.value
        sanitizeMediaUrl(hlsUrl)?.let { url ->
            if (url.contains(".m3u8")) {
                qualities.putIfAbsent(url, hlsQuality(url, 0))
            }
        }
        sanitizeMediaUrl(dashUrl)?.let { url ->
            if (url.contains(".mpd")) {
                qualities.putIfAbsent(url, videoQuality("DASH", 0, url))
            }
        }

        if (qualities.isEmpty()) return null
        val primary = qualities.values.filter { !it.isHls }.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Facebook Video" },
            primaryUrl = primary.url,
            thumbnailUrl = ogImage.orEmpty(),
            confidenceScore = 80,
            qualities = qualities.values.toList(),
            hlsManifestUrl = hlsUrl.orEmpty(),
            dashManifestUrl = dashUrl.orEmpty(),
        )
    }

    // --- SoundCloud ---

    /** Returns a stable marker when the URL is a SoundCloud track page. */
    internal fun matchSoundCloudTrack(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "soundcloud.com")) return null
        val segments =
            uri.rawPath
                .orEmpty()
                .trim('/')
                .split('/')
                .filter { it.isNotBlank() }
        if (segments.size < 2) return null
        if (segments[0].equals("sets", ignoreCase = true) || segments[0].equals("you", ignoreCase = true)) return null
        return segments.take(2).joinToString("/")
    }

    internal fun matchSoundCloud(url: String): String? = matchSoundCloudTrack(url)

    /** Returns the numeric pin id of a Pinterest pin page, or the token of a pin.it short link, or null. */
    internal fun matchPinterestPin(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (hostMatches(host, "pin.it")) {
            // Short links redirect to the real pin page; the token only gates the probe.
            return uri.rawPath.trim('/').takeIf { it.isNotBlank() }
        }
        if (!hostMatches(host, "pinterest.com")) return null
        return pinterestPinRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    /** Returns a clip slug or "v<id>" VOD marker for a Twitch clip/VOD page, or null. */
    internal fun matchTwitchPage(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "twitch.tv")) return null
        val path = uri.rawPath.orEmpty()
        // Legacy short form: clips.twitch.tv/{slug}.
        if (host.startsWith("clips.")) {
            return twitchClipSlugRegex.matchEntire(path)?.groupValues?.getOrNull(1)
        }
        twitchVodRegex
            .matchEntire(path)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { return "v$it" }
        twitchClipRegex
            .matchEntire(path)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { return it }
        return null
    }

    /**
     * Returns an Imgur marker: "gifv:{id}", "direct:{url}", "gallery:{id}" or
     * "simple:{id}"; null for non-Imgur URLs.
     */
    internal fun matchImgurUrl(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.rawPath.orEmpty()
        val direct = imgurDirectRegex.matchEntire(path)
        return when {
            host == "i.imgur.com" || host.endsWith(".i.imgur.com") -> {
                direct?.let { "direct:${uri.toASCIIString()}" }
            }

            hostMatches(host, "imgur.com") -> {
                val gifv = imgurGifvRegex.matchEntire(path)
                val gallery = imgurGalleryRegex.matchEntire(path)
                when {
                    gifv != null -> "gifv:" + gifv.groupValues[1]
                    gallery != null -> "gallery:" + gallery.groupValues[1]
                    else -> direct?.let { "direct:${uri.toASCIIString()}" }
                }
            }

            else -> {
                null
            }
        }
    }

    /** Returns the shortcode of a Streamable video page, or null. */
    internal fun matchStreamable(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "streamable.com" && !host.endsWith(".streamable.com")) return null
        return streamablePathRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    /** Returns the owner_id-video_id marker of a VK video/clip/embed page, or null. */
    internal fun matchVkVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "vk.com") && !hostMatches(host, "vkvideo.ru") && !hostMatches(host, "vk.ru")) return null
        val path = uri.rawPath.orEmpty()
        if (path.startsWith("/video_ext.php")) {
            val oid = queryParam(uri, "oid")
            val id = queryParam(uri, "id")
            if (oid.isNullOrBlank() || id.isNullOrBlank()) return null
            return "${oid}_$id"
        }
        vkVideoPathRegex
            .matchEntire(path)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { return it }
        val query = uri.rawQuery.orEmpty()
        vkClipZParamRegex
            .find(query)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { return it }
        return null
    }

    /** Returns the numeric video/live id of an OK.ru (Odnoklassniki) page, or null. */
    internal fun matchOkRuVideo(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "ok.ru") && !hostMatches(host, "odnoklassniki.ru")) return null
        return okRuVideoPathRegex.matchEntire(uri.rawPath.orEmpty())?.groupValues?.getOrNull(1)
    }

    private suspend fun extractSoundCloud(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        val base = parseSoundCloudPage(html)
        val resolvedStreams = resolveSoundCloudStreams(html, fetchText)
        return if (resolvedStreams.isEmpty()) {
            base
        } else {
            buildSoundCloudExtraction(html, base, resolvedStreams)
        }
    }

    private fun buildSoundCloudExtraction(
        html: String,
        base: PlatformExtraction?,
        resolvedStreams: List<String>,
    ): PlatformExtraction {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        resolvedStreams.forEach { url ->
            val format = audioFormatForUrl(url).ifBlank { "MP3" }
            qualities.putIfAbsent(url, audioQuality("Audio Stream ($format)", url))
        }
        base?.qualities?.forEach { option -> qualities.putIfAbsent(option.url, option) }
        val first = qualities.values.first()
        return PlatformExtraction(
            title = soundCloudTitle(html, base),
            primaryUrl = first.url,
            thumbnailUrl = base?.thumbnailUrl.orEmpty().ifBlank { metaContent(html, "og:image").orEmpty() },
            durationSeconds = base?.durationSeconds ?: 0.0,
            isAudioOnly = true,
            confidenceScore = 90,
            qualities = qualities.values.toList(),
        )
    }

    private fun soundCloudTitle(
        html: String,
        base: PlatformExtraction?,
    ): String =
        base?.title?.takeIf { it.isNotBlank() && it != "SoundCloud Track" }
            ?: soundCloudHydrationSound(html)?.optString("title")?.takeIf { it.isNotBlank() }
            ?: metaContent(html, "og:title").orEmpty().ifBlank { "SoundCloud Track" }

    /**
     * Resolves public SoundCloud progressive streams from the page's `__sc_hydration` payload:
     * the sound's progressive transcoding URL is called with the site's public client_id and
     * answers with the signed stream location. Fails closed (empty list) when any step is
     * missing; the page-level parser remains the fallback.
     */
    private suspend fun resolveSoundCloudStreams(
        html: String,
        fetchText: suspend (String) -> String?,
    ): List<String> {
        val track = soundCloudHydrationSound(html)
        val progressiveUrls = track?.let(::soundCloudProgressiveUrls).orEmpty()
        val clientId = if (progressiveUrls.isEmpty()) null else soundCloudClientId(html, fetchText)
        return if (clientId == null) {
            emptyList()
        } else {
            resolveSoundCloudUrls(progressiveUrls, clientId, fetchText)
        }
    }

    private fun soundCloudProgressiveUrls(track: JSONObject): List<String> {
        val transcodings = track.optJSONObject("media")?.optJSONArray("transcodings") ?: return emptyList()
        val urls = mutableListOf<String>()
        for (i in 0 until transcodings.length()) {
            val entry = transcodings.optJSONObject(i) ?: continue
            val format = entry.optJSONObject("format") ?: continue
            if (!format.optString("protocol").equals("progressive", ignoreCase = true)) continue
            sanitizeMediaUrl(entry.optString("url"))?.let(urls::add)
        }
        return urls
    }

    private suspend fun resolveSoundCloudUrls(
        progressiveUrls: List<String>,
        clientId: String,
        fetchText: suspend (String) -> String?,
    ): List<String> {
        val streams = mutableListOf<String>()
        progressiveUrls.take(2).forEach { url ->
            val separator = if (url.contains("?")) "&" else "?"
            val payload = fetchText("$url${separator}client_id=$clientId") ?: return@forEach
            val json = runCatching { JSONObject(payload) }.getOrNull() ?: return@forEach
            sanitizeMediaUrl(json.optString("url"))?.let(streams::add)
        }
        return streams
    }

    private fun soundCloudHydrationSound(html: String): JSONObject? {
        val anchor = html.indexOf("__sc_hydration")
        val open = if (anchor < 0) -1 else html.indexOf('[', anchor)
        val array = if (open < 0) null else parseJsonArrayAt(html, open)
        val entries =
            array
                ?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } }
                .orEmpty()
        val sound = entries.firstOrNull { it.optString("hydratable").equals("sound", ignoreCase = true) }
        return sound?.optJSONObject("data") ?: entries.firstOrNull()?.optJSONObject("data")
    }

    private fun parseJsonArrayAt(
        html: String,
        open: Int,
    ): JSONArray? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in open until minOf(html.length, open + MAX_HYDRATION_SCAN_CHARS)) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            when {
                inString && c == '\\' -> {
                    escaped = true
                }

                c == '"' -> {
                    inString = !inString
                }

                !inString && c == '[' -> {
                    depth++
                }

                !inString && c == ']' -> {
                    depth--
                    if (depth == 0) return runCatching { JSONArray(html.substring(open, i + 1)) }.getOrNull()
                }
            }
        }
        return null
    }

    private suspend fun soundCloudClientId(
        html: String,
        fetchText: suspend (String) -> String?,
    ): String? {
        val direct = soundCloudClientIdRegex.find(html)?.groupValues?.getOrNull(1)
        if (direct != null) return direct
        val assets =
            soundCloudAssetRegex
                .findAll(html)
                .map { it.groupValues[1] }
                .distinct()
                .take(MAX_SOUNDCLOUD_ASSETS)
                .toList()
        return assets.firstNotNullOfOrNull { asset ->
            fetchText(asset)?.let { script ->
                soundCloudClientIdRegex.find(script)?.groupValues?.getOrNull(1)
            }
        }
    }

    internal fun parseSoundCloudPage(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        // Progressive download / stream URLs embedded in the page.
        val streamUrls = Regex("https?://[^\"'<>\\s]+\\.(?:mp3|m4a|ogg|wav|flac|aac)[^\"'<>\\s]*").findAll(html)
        streamUrls.forEach { m ->
            sanitizeMediaUrl(m.value)?.let { url ->
                qualities.putIfAbsent(url, audioQuality("Audio (${audioFormatForUrl(url).ifBlank { "MP3" }})", url))
            }
        }
        // OpenGraph audio.
        val ogAudio = sanitizeMediaUrl(metaContent(html, "og:audio") ?: metaContent(html, "og:audio:secure_url"))
        ogAudio?.let {
            qualities.putIfAbsent(
                it,
                MediaQualityOption(label = "Audio (M4A)", resolutionHeight = 0, url = it, format = "M4A", mimeType = "audio/mp4"),
            )
        }
        val ogImage = metaContent(html, "og:image")
        if (qualities.isEmpty()) return null
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "SoundCloud Track" },
            primaryUrl = qualities.values.first().url,
            thumbnailUrl = ogImage.orEmpty(),
            isAudioOnly = true,
            confidenceScore = 78,
            qualities = qualities.values.toList(),
        )
    }

    // --- Bandcamp ---

    private fun addBandcampTracks(
        tracks: JSONArray?,
        qualities: MutableMap<String, MediaQualityOption>,
    ) {
        if (tracks == null) return
        for (i in 0 until tracks.length()) {
            if (qualities.size >= MAX_GENERIC_QUALITIES) break
            val track = tracks.optJSONObject(i) ?: continue
            val file = track.optJSONObject("file") ?: continue
            addBandcampTrackFiles(file, track.optString("title").trim(), qualities)
        }
    }

    private fun addBandcampTrackFiles(
        file: JSONObject,
        trackTitle: String,
        qualities: MutableMap<String, MediaQualityOption>,
    ) {
        val keys = file.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!key.startsWith("mp3")) continue
            val url = sanitizeMediaUrl(normalizeProtocolRelative(file.optString(key))) ?: continue
            val label = if (trackTitle.isNotBlank()) "$trackTitle (MP3)" else "Audio (MP3)"
            qualities.putIfAbsent(url, audioQuality(label, url, "audio/mpeg"))
        }
    }

    /** Returns the page path marker when the URL is a Bandcamp track or album page. */
    internal fun matchBandcamp(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase().orEmpty()
        return if (hostMatches(host, "bandcamp.com")) {
            uri.rawPath.orEmpty().takeIf { bandcampPathRegex.matches(it) }
        } else {
            null
        }
    }

    private suspend fun extractBandcamp(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseBandcampPage(html)
    }

    /**
     * Parses a public Bandcamp track or album page. The `data-tralbum` JSON names each track's
     * streaming rendition (`mp3-128`), which is the same stream the page player uses.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod", "ReturnCount")
    internal fun parseBandcampPage(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        val rawTralbum =
            Regex("data-tralbum=\"([^\"]+)\"")
                .find(html)
                ?.groupValues
                ?.getOrNull(1)
                ?.let(::decodeHtmlEntities)
        val tracks = rawTralbum?.let { runCatching { JSONObject(it) }.getOrNull() }?.optJSONArray("trackinfo")
        addBandcampTracks(tracks, qualities)
        if (qualities.isEmpty()) {
            Regex("\"mp3-128\"\\s*:\\s*\"([^\"]+)\"").findAll(html).forEach { m ->
                if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
                sanitizeMediaUrl(normalizeProtocolRelative(m.groupValues[1].replace("\\/", "/")))?.let { url ->
                    qualities.putIfAbsent(url, audioQuality("Audio (MP3)", url, "audio/mpeg"))
                }
            }
        }
        sanitizeMediaUrl(metaContent(html, "og:audio") ?: metaContent(html, "og:audio:secure_url"))?.let { url ->
            if (qualities.size < MAX_GENERIC_QUALITIES) qualities.putIfAbsent(url, audioQuality("Audio", url))
        }
        if (qualities.isEmpty()) return null
        val values = qualities.values.toList()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Bandcamp Track" },
            primaryUrl = values.first().url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            isAudioOnly = true,
            confidenceScore = 86,
            qualities = values,
        )
    }

    // --- Pinterest ---

    private suspend fun extractPinterest(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parsePinterestPage(html)
    }

    internal fun parsePinterestPage(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        // Video pins inline their delivery URLs under v1.pinimg.com/videos/... in the
        // hydration payload: /mc/720p/ (progressive), /mc/expMp4/ (expanded), iht/h265 (HLS),
        // iht/hevcMp4V2 (HEVC variants kept as clearly-labelled alternates, never primary).
        Regex("""https://v1\.pinimg\.com/videos/[^"'\\\s<>]+""").findAll(html).forEach { match ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            val url = sanitizeMediaUrl(decodeHtmlEntities(match.value)) ?: return@forEach
            val lower = url.lowercase()
            when {
                lower.contains(".m3u8") -> qualities.putIfAbsent(url, hlsQuality(url, 0))
                lower.contains("/mc/720p/") -> qualities.putIfAbsent(url, videoQuality("720p HD (MP4)", 720, url))
                lower.contains("/mc/480p/") -> qualities.putIfAbsent(url, videoQuality("480p SD (MP4)", 480, url))
                lower.contains("/mc/") -> qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
                lower.endsWith(".mp4") -> qualities.putIfAbsent(url, videoQuality("Alternate HEVC (MP4)", 0, url))
            }
        }
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "og:video:url")
                    ?: metaContent(html, "og:video"),
            )
        ogVideo?.let { url ->
            if (!url.lowercase().contains(".m3u8")) {
                qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
            }
        }
        if (qualities.isEmpty()) return null
        val progressive = qualities.values.filter { !it.isHls }
        val best =
            progressive.maxWithOrNull(
                compareBy({ !it.label.contains("HEVC") }, { it.resolutionHeight }),
            ) ?: qualities.values.first()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Pinterest Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            height = best.resolutionHeight,
            confidenceScore = 86,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
        )
    }

    // --- Twitch ---

    private suspend fun extractTwitch(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseTwitchPage(html)
    }

    /**
     * Twitch renders playback client-side and gates stream tokens behind authenticated
     * GraphQL, so this parser only promotes evidence the page itself serves (og:video
     * previews, inline CDN MP4/HLS URLs). It never forges tokened requests; when the
     * page serves no direct evidence the result is null and the live network-hook layer
     * remains the detection path while the user plays the video.
     */
    internal fun parseTwitchPage(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "og:video:url")
                    ?: metaContent(html, "og:video"),
            )
        ogVideo?.let { url ->
            if (url.lowercase().contains(".m3u8")) {
                qualities.putIfAbsent(url, hlsQuality(url, 0))
            } else {
                qualities.putIfAbsent(url, videoQuality("Preview (MP4)", 0, url))
            }
        }
        Regex("""https?://[^"'<>\s]+\.m3u8[^"'<>\s]*""").findAll(html).forEach { match ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(match.value)?.let { url ->
                qualities.putIfAbsent(url, hlsQuality(url, 0))
            }
        }
        if (qualities.isEmpty()) return null
        val best = qualities.values.firstOrNull { !it.isHls } ?: qualities.values.first()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Twitch Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            confidenceScore = 76,
            qualities = qualities.values.toList(),
        )
    }

    // --- Imgur ---

    private suspend fun extractImgur(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val marker = matchImgurUrl(pageUrl) ?: return null
        // .gifv/.gif links have a deterministic MP4 twin that needs no page fetch at all.
        when {
            marker.startsWith("gifv:") -> {
                val id = marker.removePrefix("gifv:")
                val direct = sanitizeMediaUrl("https://i.imgur.com/$id.mp4") ?: return null
                return PlatformExtraction(
                    title = "Imgur $id",
                    primaryUrl = direct,
                    confidenceScore = 90,
                    qualities = listOf(videoQuality("Original (MP4)", 0, direct)),
                )
            }

            marker.startsWith("direct:") -> {
                val directUrl = marker.removePrefix("direct:")
                val mp4Twin =
                    if (directUrl.lowercase().endsWith(".gif")) {
                        sanitizeMediaUrl(directUrl.substringBeforeLast('.') + ".mp4")
                    } else {
                        sanitizeMediaUrl(directUrl)
                    } ?: return null
                return PlatformExtraction(
                    title = "Imgur Video",
                    primaryUrl = mp4Twin,
                    confidenceScore = 90,
                    qualities = listOf(videoQuality("Original (MP4)", 0, mp4Twin)),
                )
            }
        }
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseImgurGallery(html)
    }

    internal fun parseImgurGallery(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        Regex(""""mp4"\s*:\s*"(https?://[^"]+)"""").findAll(html).forEach { match ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(match.groupValues[1].replace("\\/", "/"))?.let { url ->
                qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
            }
        }
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url")
                    ?: metaContent(html, "og:video:url")
                    ?: metaContent(html, "og:video"),
            )
        ogVideo?.let { url ->
            if (!url.lowercase().contains(".m3u8")) {
                qualities.putIfAbsent(url, videoQuality("Original (MP4)", 0, url))
            }
        }
        if (qualities.isEmpty()) return null
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Imgur Video" },
            primaryUrl = qualities.values.first().url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            confidenceScore = 82,
            qualities = qualities.values.toList(),
        )
    }

    // --- Streamable ---

    private suspend fun extractStreamable(
        shortcode: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val json = fetchText("https://api.streamable.com/videos/$shortcode") ?: return null
        return parseStreamableApi(json)
    }

    internal fun parseStreamableApi(json: String): PlatformExtraction? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val files = root.optJSONObject("files") ?: return null
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        for (key in listOf("mp4", "mp4-mobile")) {
            val file = files.optJSONObject(key) ?: continue
            val rawUrl = file.optString("url")
            if (rawUrl.isBlank()) continue
            val url =
                sanitizeMediaUrl(
                    if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl,
                ) ?: continue
            val height = file.optInt("height", 0)
            qualities.putIfAbsent(
                url,
                videoQuality(labelForHeight(height), height, url).copy(
                    resolutionWidth = file.optInt("width", 0),
                    sizeBytes = file.optLong("size", -1L).takeIf { it > 0L } ?: -1L,
                ),
            )
        }
        if (qualities.isEmpty()) return null
        val best = qualities.values.maxByOrNull { it.resolutionHeight } ?: return null
        return PlatformExtraction(
            title = root.optString("title").trim().ifBlank { "Streamable Video" },
            primaryUrl = best.url,
            thumbnailUrl = sanitizeMediaUrl(root.optString("thumbnail_url")).orEmpty(),
            durationSeconds = root.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            width = best.resolutionWidth,
            height = best.resolutionHeight,
            confidenceScore = 90,
            qualities = qualities.values.sortedByDescending { it.resolutionHeight },
        )
    }

    // --- VK ---

    private suspend fun extractVk(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseVkPage(html)
    }

    /** Bounded node budget for the initial-state walk; fail-closed guard against deep payloads. */
    private const val MAX_VK_JSON_NODES = 6_000

    private val vkFormatHeights =
        mapOf(
            "tiny" to 144,
            "lowest" to 240,
            "low" to 360,
            "medium" to 480,
            "high" to 720,
            "full_hd" to 1080,
            "quad_hd" to 1440,
        )

    internal fun parseVkPage(html: String): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        // vkvideo.ru / vk.com hydration payload: <script id="initial-state"> JSON with
        // data[].playerUrls entries of { type: "hls"|"mp4-name", url }.
        scriptJson(html, "initial-state")?.let { json ->
            runCatching { JSONObject(json) }.getOrNull()?.let { root ->
                collectVkPlayerUrls(root, qualities, visited = 0)
            }
        }
        // Older embeds carry explicit "url240"/"url360"… fields or userapi.com links.
        Regex(""""url(\d{3,4})"\s*:\s*"(https?://[^"]+)"""").findAll(html).forEach { match ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            val height = match.groupValues[1].toIntOrNull() ?: return@forEach
            val url = sanitizeMediaUrl(match.groupValues[2].replace("\\/", "/")) ?: return@forEach
            qualities.putIfAbsent(url, videoQuality(labelForHeight(height), height, url))
        }
        Regex("""https?://[^"'<>\s]+\.m3u8[^"'<>\s]*""").findAll(html).forEach { match ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(match.value)?.let { url ->
                qualities.putIfAbsent(url, hlsQuality(url, 0))
            }
        }
        if (qualities.isEmpty()) return null
        val progressive = qualities.values.filter { !it.isHls }
        val best = progressive.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "VK Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            height = best.resolutionHeight,
            confidenceScore = 84,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
        )
    }

    private fun collectVkPlayerUrls(
        node: Any,
        qualities: LinkedHashMap<String, MediaQualityOption>,
        visited: Int,
    ) {
        if (visited > MAX_VK_JSON_NODES || qualities.size >= MAX_GENERIC_QUALITIES) return
        when (node) {
            is JSONObject -> {
                node.optJSONArray("playerUrls")?.let { entries ->
                    for (i in 0 until entries.length()) {
                        val entry = entries.optJSONObject(i) ?: continue
                        val url = sanitizeMediaUrl(entry.optString("url")) ?: continue
                        val type = entry.optString("type").lowercase()
                        when {
                            type.contains("hls") || url.contains(".m3u8") -> {
                                qualities.putIfAbsent(url, hlsQuality(url, 0))
                            }

                            url.contains(".mpd") -> {
                                qualities.putIfAbsent(url, videoQuality("DASH", 0, url))
                            }

                            else -> {
                                val height = vkFormatHeights[type] ?: 0
                                qualities.putIfAbsent(url, videoQuality(labelForHeight(height), height, url))
                            }
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && qualities.size < MAX_GENERIC_QUALITIES) {
                    val value = node.opt(keys.next()) ?: continue
                    if (value is JSONObject || value is JSONArray) {
                        collectVkPlayerUrls(value, qualities, visited + 1)
                    }
                }
            }

            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (qualities.size >= MAX_GENERIC_QUALITIES) break
                    val value = node.opt(i) ?: continue
                    if (value is JSONObject || value is JSONArray) {
                        collectVkPlayerUrls(value, qualities, visited + 1)
                    }
                }
            }
        }
    }

    // --- OK.ru (Odnoklassniki) ---

    private suspend fun extractOkRu(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseOkRuPage(html)
    }

    private val okRuHeights =
        mapOf(
            "mobile" to 144,
            "lowest" to 240,
            "low" to 360,
            "main" to 480,
            "full" to 720,
            "hd" to 1080,
            "quad_hd" to 1440,
        )

    internal fun parseOkRuPage(html: String): PlatformExtraction? {
        val attr =
            Regex("""data-options\s*=\s*"([^"]+)"""")
                .find(html)
                ?.groupValues
                ?.getOrNull(1) ?: return null
        val json = decodeHtmlEntities(attr)
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val metadata = root.optJSONObject("flashvars")?.optJSONObject("metadata") ?: return null
        val movie = metadata.optJSONObject("movie")
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        metadata.optJSONArray("videos")?.let { videos ->
            for (i in 0 until videos.length()) {
                val entry = videos.optJSONObject(i) ?: continue
                if (entry.optBoolean("disallowed", false)) continue
                val url = sanitizeMediaUrl(entry.optString("url")) ?: continue
                val height = okRuHeights[entry.optString("name")] ?: 0
                qualities.putIfAbsent(url, videoQuality(labelForHeight(height), height, url))
            }
        }
        var hlsUrl = ""
        sanitizeMediaUrl(metadata.optString("hlsManifestUrl"))
            ?.takeIf { it.lowercase().contains(".m3u8") }
            ?.let { url ->
                hlsUrl = url
                qualities.putIfAbsent(url, hlsQuality(url, 0))
            }
        if (qualities.isEmpty()) return null
        val progressive = qualities.values.filter { !it.isHls }
        val best = progressive.maxByOrNull { it.resolutionHeight } ?: qualities.values.first()
        val width = movie?.optInt("width", 0) ?: 0
        val height = movie?.optInt("height", 0) ?: 0
        return PlatformExtraction(
            title =
                movie
                    ?.optString("title")
                    ?.trim()
                    .orEmpty()
                    .ifBlank { metaContent(html, "og:title").orEmpty() }
                    .ifBlank { "OK.ru Video" },
            primaryUrl = best.url,
            thumbnailUrl = sanitizeMediaUrl(movie?.optString("poster")).orEmpty(),
            durationSeconds = movie?.optDouble("duration", 0.0)?.takeIf { !it.isNaN() } ?: 0.0,
            width = width,
            height = maxOf(height, best.resolutionHeight),
            confidenceScore = 88,
            qualities =
                qualities.values.sortedWith(
                    compareByDescending<MediaQualityOption> { !it.isHls }.thenByDescending { it.resolutionHeight },
                ),
            hlsManifestUrl = hlsUrl,
        )
    }

    // --- Reference-engine platform extractors: Eporner / Pornhub / Bilibili TV / FC2 ---

    /** True for Eporner watch or embed pages whose player variables feed the xhr API. */
    @Suppress("ReturnCount")
    internal fun matchEporner(url: String): Boolean {
        val uri = safeUri(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.rawPath.orEmpty()
        return hostMatches(host, "eporner.com") && (path.startsWith("/video-") || path.startsWith("/embed/"))
    }

    /** True for Pornhub watch and embed pages (the embed page carries the media JSON). */
    @Suppress("ReturnCount")
    internal fun matchPornhub(url: String): Boolean {
        val uri = safeUri(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.rawPath.orEmpty()
        return hostMatches(host, "pornhub.com") && (path.startsWith("/view_video") || path.startsWith("/embed/"))
    }

    /**
     * Builds the public Bilibili TV playurl endpoint for a /play/<epId> or /video/<aid> page,
     * mirroring the reference engine's platform URL construction.
     */
    @Suppress("ReturnCount")
    internal fun bilibiliTvApiUrl(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "bilibili.tv")) return null
        val path = uri.rawPath.orEmpty()
        val play = bilibiliPlayRegex.find(path)
        if (play != null) {
            val epId = play.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() } ?: play.groupValues[1]
            return BILIBILI_PLAYURL_PREFIX + "platform=html5_a&ep_id=" + epId
        }
        val video = bilibiliVideoRegex.find(path) ?: return null
        return BILIBILI_PLAYURL_PREFIX + "platform=web&aid=" + video.groupValues[1]
    }

    /** True for inline-player sites that the generic extractor handles with InShot-style parsers. */
    @Suppress("ReturnCount")
    internal fun matchInlinePlayerPage(url: String): Boolean {
        val uri = safeUri(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        return inlinePlayerHosts.any { domain -> hostMatches(host, domain) }
    }

    /** Returns the FC2 content id of a /content/<id> page, or null. */
    @Suppress("ReturnCount")
    internal fun matchFc2(url: String): String? {
        val uri = safeUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!hostMatches(host, "fc2.com")) return null
        val match = fc2ContentRegex.find(uri.rawPath.orEmpty()) ?: return null
        return match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() && it != "content" }
    }

    private fun addPlayableSources(
        qualities: LinkedHashMap<String, MediaQualityOption>,
        sources: List<PlatformPageParsers.PlayableSource>,
    ) {
        sources.forEach { source ->
            val option =
                if (source.isHls) {
                    hlsQuality(source.url, source.height)
                } else {
                    videoQuality(labelForHeight(source.height), source.height, source.url)
                }
            qualities.putIfAbsent(source.url, option)
        }
    }

    @Suppress("ReturnCount")
    private suspend fun extractEporner(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        val vars = PlatformPageParsers.parseEpornerVars(html) ?: return null
        val apiUrl = PlatformPageParsers.epornerApiUrl(vars) ?: return null
        val json = fetchText(apiUrl)?.capped() ?: return null
        val sources = PlatformPageParsers.parseEpornerResponse(json)
        if (sources.isEmpty()) return null
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        addPlayableSources(qualities, sources)
        val values = qualities.values.toList()
        val best = values.maxByOrNull { it.resolutionHeight } ?: return null
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Eporner Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            height = best.resolutionHeight,
            confidenceScore = 86,
            qualities = values.sortedByDescending { it.resolutionHeight },
        )
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod", "ReturnCount")
    private suspend fun extractPornhub(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        val embedUrl = pornhubEmbedRegex.find(html)?.value
        val embedHtml = embedUrl?.let { fetchText(it)?.capped() } ?: html
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        addPlayableSources(qualities, PlatformPageParsers.parseSetVideoVars(embedHtml))
        val definitions = PlatformPageParsers.parseMediaDefinitions(embedHtml, embedUrl ?: pageUrl)
        var remoteFetches = 0
        var hlsFallback: PlatformPageParsers.MediaDefinition? = null
        for (definition in definitions) {
            when {
                definition.format == "mp4" && definition.remote -> {
                    if (remoteFetches >= MAX_REMOTE_DEFINITIONS) continue
                    remoteFetches++
                    val json = fetchText(definition.url)?.capped() ?: continue
                    addPlayableSources(qualities, PlatformPageParsers.parseVideoUrlArray(json, definition.url))
                }

                definition.format == "mp4" -> {
                    val option =
                        videoQuality(labelForHeight(definition.height), definition.height, definition.url)
                    qualities.putIfAbsent(definition.url, option)
                }

                definition.format == "hls" -> {
                    if (hlsFallback == null) hlsFallback = definition
                }
            }
        }
        if (qualities.isEmpty()) hlsFallback?.let { hls -> qualities[hls.url] = hlsQuality(hls.url, hls.height) }
        if (qualities.isEmpty()) return null
        val values = qualities.values.toList()
        val best = values.filter { !it.isHls }.maxByOrNull { it.resolutionHeight } ?: values.first()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { "Pornhub Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(html, "og:image").orEmpty(),
            height = best.resolutionHeight,
            confidenceScore = 86,
            qualities = values.sortedByDescending { it.resolutionHeight },
            hlsManifestUrl = values.firstOrNull { it.isHls }?.url.orEmpty(),
        )
    }

    @Suppress("ReturnCount")
    private suspend fun extractBilibiliTv(
        pageUrl: String,
        apiUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val pageHtml = fetchText(pageUrl)?.capped().orEmpty()
        val json = fetchText(apiUrl)?.capped() ?: return null
        val info = PlatformPageParsers.parseBilibiliPlayUrl(json) ?: return null
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        addPlayableSources(qualities, info.videos)
        if (info.audioUrl.isNotBlank()) {
            qualities.putIfAbsent(
                info.audioUrl,
                MediaQualityOption(
                    label = "Audio Only (M4A)",
                    resolutionHeight = 0,
                    url = info.audioUrl,
                    format = "M4A",
                    mimeType = "audio/mp4",
                ),
            )
        }
        if (qualities.isEmpty()) return null
        val values = qualities.values.toList()
        val best = values.filter { it.resolutionHeight > 0 }.maxByOrNull { it.resolutionHeight } ?: values.first()
        return PlatformExtraction(
            title = metaContent(pageHtml, "og:title").orEmpty().ifBlank { "Bilibili TV Video" },
            primaryUrl = best.url,
            thumbnailUrl = metaContent(pageHtml, "og:image").orEmpty(),
            durationSeconds = info.durationSeconds.toDouble(),
            height = best.resolutionHeight,
            isAudioOnly = info.videos.isEmpty(),
            confidenceScore = 86,
            qualities = values.sortedByDescending { it.resolutionHeight },
        )
    }

    @Suppress("ReturnCount")
    private suspend fun extractFc2(
        contentId: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val apiUrl = FC2_PLAYLIST_PREFIX + contentId
        val body = fetchText(apiUrl)?.capped() ?: return null
        val rawManifest = body.trim().startsWith("#EXTM3U")
        val sources = PlatformPageParsers.parseFc2Playlist(body, FC2_ORIGIN)
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        addPlayableSources(qualities, sources)
        if (qualities.isEmpty() && rawManifest) qualities[apiUrl] = hlsQuality(apiUrl, 0)
        if (qualities.isEmpty()) return null
        val values = qualities.values.toList()
        val best = values.filter { !it.isHls }.maxByOrNull { it.resolutionHeight } ?: values.first()
        return PlatformExtraction(
            title = "FC2 Video",
            primaryUrl = best.url,
            height = best.resolutionHeight,
            confidenceScore = 84,
            qualities = values.sortedByDescending { it.resolutionHeight },
            hlsManifestUrl = if (rawManifest) apiUrl else sources.firstOrNull { it.isHls }?.url.orEmpty(),
        )
    }

    // --- Generic fallback for any page ---

    private suspend fun extractGeneric(
        pageUrl: String,
        fetchText: suspend (String) -> String?,
    ): PlatformExtraction? {
        val html = fetchText(pageUrl)?.capped() ?: return null
        return parseGenericPage(html, pageUrl)
    }

    internal fun parseGenericPage(
        html: String,
        pageUrl: String = "",
    ): PlatformExtraction? {
        val qualities = LinkedHashMap<String, MediaQualityOption>()
        // JSON-LD VideoObject or AudioObject.
        val contentUrl = jsonLdString(html, "contentUrl")
        sanitizeMediaUrl(contentUrl)?.let { url ->
            val isStream = url.contains(".m3u8") || url.contains(".mpd")
            if (isStream || MediaSnifferEngine().isCandidateMediaUrl(url)) addGenericQuality(qualities, url)
        }
        // Universal player-config and hydration-JSON scan (jwplayer / Video.js / Flowplayer /
        // Kaltura / __NEXT_DATA__ / initial-state families) — the "almost every website"
        // layer. Everything it returns is a plain, already-sanitized http(s) URL that still
        // has to pass the engine's normal probe/manifest verification downstream.
        UniversalPlayerConfigs.extractSources(html, pageUrl).forEach { source ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            qualities.putIfAbsent(
                source.url,
                when {
                    source.isHls -> hlsQuality(source.url, source.height)
                    source.isDash -> videoQuality("DASH", source.height, source.url)
                    else -> videoQuality(labelForHeight(source.height), source.height, source.url)
                },
            )
        }
        // OpenGraph / Twitter.
        val ogVideo =
            sanitizeMediaUrl(
                metaContent(html, "og:video:secure_url") ?: metaContent(html, "og:video:url") ?: metaContent(html, "og:video")
                    ?: metaContent(html, "twitter:player:stream"),
            )
        ogVideo?.let { url ->
            val isStream = url.contains(".m3u8") || url.contains(".mpd")
            if (isStream || MediaSnifferEngine().isCandidateMediaUrl(url)) addGenericQuality(qualities, url)
        }
        // OpenGraph / Twitter audio, for music pages without a video element.
        val twitterAudio = metaContent(html, "twitter:player:stream")?.takeIf { audioFormatForUrl(it).isNotBlank() }
        val ogAudio =
            sanitizeMediaUrl(
                metaContent(html, "og:audio:secure_url") ?: metaContent(html, "og:audio") ?: twitterAudio,
            )
        ogAudio?.let { url -> addGenericQuality(qualities, url) }
        // Inline <video>/<audio>/<source> src via regex (server-rendered only).
        Regex("<(?:video|audio|source)[^>]+src\\s*=\\s*\"([^\"]+)\"").findAll(html).forEach { m ->
            val url = sanitizeMediaUrl(normalizeProtocolRelative(m.groupValues.getOrNull(1))) ?: return@forEach
            val isStream = url.contains(".m3u8") || url.contains(".mpd")
            if (isStream || MediaSnifferEngine().isCandidateMediaUrl(url)) addGenericQuality(qualities, url)
        }
        // Inline audio file URLs anywhere in the HTML (track listings, player configs).
        Regex(
            "https?://[^\"'<>\\s]+?\\.(?:mp3|m4a|aac|ogg|opus|flac|wav)(?:\\?[^\"'<>\\s]*)?",
            RegexOption.IGNORE_CASE,
        ).findAll(html).forEach { m ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(m.value)?.let { url -> addGenericQuality(qualities, url) }
        }
        // Inline HLS/DASH URLs anywhere in the HTML.
        Regex("https?://[^\"'<>\\s]+\\.m3u8[^\"'<>\\s]*").findAll(html).forEach { m ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(m.value)?.let { url ->
                if (qualities.size < MAX_GENERIC_QUALITIES) qualities.putIfAbsent(url, hlsQuality(url, 0))
            }
        }
        Regex("https?://[^\"'<>\\s]+\\.mpd[^\"'<>\\s]*").findAll(html).forEach { m ->
            if (qualities.size >= MAX_GENERIC_QUALITIES) return@forEach
            sanitizeMediaUrl(m.value)?.let { url ->
                if (qualities.size < MAX_GENERIC_QUALITIES) qualities.putIfAbsent(url, videoQuality("DASH", 0, url))
            }
        }

        if (qualities.isEmpty()) return null

        val ogImage = metaContent(html, "og:image")
        val values = qualities.values.toList()
        val isAudioOnly = values.all { it.mimeType.startsWith("audio/") }
        val primary =
            if (isAudioOnly) {
                values.first()
            } else {
                values.filter { !it.isHls }.maxByOrNull { it.resolutionHeight } ?: values.first()
            }
        val hlsUrl = qualities.keys.firstOrNull { it.contains(".m3u8") }.orEmpty()
        val dashUrl = qualities.keys.firstOrNull { it.contains(".mpd") }.orEmpty()
        return PlatformExtraction(
            title = metaContent(html, "og:title").orEmpty().ifBlank { if (isAudioOnly) "Page Audio" else "Page Video" },
            primaryUrl = primary.url,
            thumbnailUrl = ogImage.orEmpty(),
            isAudioOnly = isAudioOnly,
            confidenceScore = if (isAudioOnly) 76 else 70,
            qualities = values,
            hlsManifestUrl = hlsUrl,
            dashManifestUrl = dashUrl,
        )
    }
}
