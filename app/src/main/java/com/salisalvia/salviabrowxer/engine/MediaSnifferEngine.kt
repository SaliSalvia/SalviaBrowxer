package com.salisalvia.salviabrowxer.engine

import android.net.Uri
import android.util.Xml
import android.webkit.CookieManager
import com.salisalvia.salviabrowxer.ui.DetectedMedia
import com.salisalvia.salviabrowxer.ui.MediaCaptureStatus
import com.salisalvia.salviabrowxer.ui.MediaDetectionSource
import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import com.salisalvia.salviabrowxer.ui.MediaSourceUrlPolicy
import com.salisalvia.salviabrowxer.ui.VisibleMediaSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

/**
 * Evidence-based browser media discovery.
 *
 * Direct HTTP(S) resources and supported HLS/DASH manifests can be offered as downloads.
 * Browser-managed blob/MSE and live MediaStream references are retained as non-downloadable
 * evidence. A separately observed direct HTTP(S) candidate can still be represented on its own.
 * This engine does not reconstruct MSE buffers, extract DRM-protected content, or bypass access controls.
 */
class MediaSnifferEngine {
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            // Probes are metadata-only: bound the whole call so a stalled server never pins a thread.
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

    companion object {
        private const val MAX_TEXT_BODY_BYTES = 8L * 1024L * 1024L
        private const val MIN_VIDEO_DURATION_SECONDS = 12.0
        private const val MIN_VIDEO_SIZE_BYTES = 850_000L
        private const val MIN_AUDIO_SIZE_BYTES = 120_000L
        private const val HLS_CONFIDENCE_BASE = 86
        private const val DASH_CONFIDENCE_BASE = 84
        private const val HLS_PRIORITY_BASE = 100
        private const val DASH_PRIORITY_BASE = 98
        private const val PRIORITY_HEIGHT_DIVISOR = 100
        private const val MAX_CONFIDENCE = 100
        private const val DEFAULT_AUTO_HLS_HEIGHT = 720
        private const val SCORE_PLAYING_BONUS = 120
        private const val WATCHED_MIN_SECONDS = 30.0
        private const val SCORE_WATCHED_BONUS = 20
        internal const val VIEWPORT_VISIBLE_THRESHOLD = 0.25

        // / Shared with [DirectDownloadRequestPolicy] so a hand-off is classified by exactly
        // / the same container list as network/DOM detection.
        internal val videoExtensions =
            listOf(
                ".mp4",
                ".m4v",
                ".webm",
                ".mov",
                ".m3u8",
                ".mpd",
                ".mkv",
                ".flv",
                ".3gp",
                ".ogv",
                ".avi",
                ".wmv",
                ".mpg",
                ".mpeg",
                ".m2ts",
                ".mts",
                ".f4v",
                ".asf",
            )
        internal val audioExtensions =
            listOf(
                ".mp3",
                ".m4a",
                ".m4b",
                ".aac",
                ".ogg",
                ".oga",
                ".opus",
                ".wav",
                ".flac",
                ".weba",
                ".mka",
                ".wma",
                ".amr",
                ".aiff",
                ".ape",
                ".mid",
                ".midi",
            )

        /** MIME type that matches the audio file extension in [url]; audio/mpeg otherwise. */
        internal fun audioMimeTypeForUrl(url: String): String =
            when (PlatformMediaExtractors.audioFormatForUrl(url)) {
                "M4A" -> "audio/mp4"
                "AAC" -> "audio/aac"
                "OGG", "OPUS" -> "audio/ogg"
                "WAV" -> "audio/wav"
                "FLAC" -> "audio/flac"
                "WEBA" -> "audio/webm"
                else -> "audio/mpeg"
            }

        private val chunkSegmentExtensions = listOf(".ts", ".m4s", ".cmfv", ".cmfa")
        private val initSegmentFileNames = setOf("init.mp4", "init.m4v", "init.webm", "init.mkv")

        /**
         * Query keys whose value may legitimately name a media file, e.g.
         * `/download?file=movie.mp4`. Deliberately an allowlist: a redirect parameter such as
         * `?url=https://cdn/x.mp4` must not turn an unrelated page request into a candidate.
         */
        private val mediaQueryParameterNames =
            setOf(
                "file",
                "filename",
                "name",
                "media",
                "video",
                "audio",
                "src",
                "download",
            )

        /** Media type / container signalled in the query string, however it is encoded. */
        private val queryMediaHints =
            listOf(
                "mime=video",
                "mime=audio",
                "type=video",
                "type=audio",
                "format=mp4",
                "format=webm",
                "format=m3u8",
                "format=mpd",
                "format=mov",
            )
    }

    fun isCandidateMediaUrl(url: String): Boolean {
        if (url.isBlank() || url.startsWith("blob:", ignoreCase = true) ||
            url.startsWith("data:", ignoreCase = true)
        ) {
            return false
        }
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrBlank()) return false
        if (AdBlockerEngine.isAdOrPreRollMediaUrl(url)) return false

        val path = uri.path?.lowercase().orEmpty()
        if (chunkSegmentExtensions.any { path.endsWith(it) }) return false
        // DASH/fMP4 initialisation segments share the .mp4 extension but are not playable files.
        if (path.substringAfterLast('/') in initSegmentFileNames) return false

        val lower = url.lowercase()
        val hasVideoExt = videoExtensions.any { path.endsWith(it) || lower.contains("$it?") }
        val hasAudioExt = audioExtensions.any { path.endsWith(it) || lower.contains("$it?") }
        val hasStreamingHint =
            lower.contains("playlist.m3u8") ||
                lower.contains("master.m3u8") ||
                lower.contains("manifest.mpd") ||
                lower.contains(".ism/manifest") ||
                queryCarriesMediaHint(uri)

        return hasVideoExt || hasAudioExt || hasStreamingHint
    }

    /**
     * Recognises media signalled in the query string instead of the path.
     *
     * Two conservative shapes are accepted: an explicit type/container hint (`mime=video%2Fmp4`,
     * `format=mp4`) and a media file name behind an allowlisted parameter (`?file=movie.mp4`).
     * Anything else — redirect parameters, cache busters, tokens — is ignored so a page request
     * that merely mentions a media URL is still not offered as a download.
     */
    private fun queryCarriesMediaHint(uri: Uri): Boolean {
        val query =
            uri.query
                ?.lowercase()
                ?.replace("%3d", "=")
                ?.replace("%2f", "/") ?: return false
        if (query.isBlank()) return false
        if (queryMediaHints.any { query.contains(it) }) return true

        return uri.queryParameterNames.any { name ->
            if (name.lowercase() !in mediaQueryParameterNames) return@any false
            val value =
                runCatching { uri.getQueryParameter(name) }
                    .getOrNull()
                    ?.lowercase()
                    ?.substringBefore('#')
                    .orEmpty()
            value.isNotBlank() &&
                (videoExtensions.any { value.endsWith(it) } || audioExtensions.any { value.endsWith(it) })
        }
    }

    /**
     * Converts page-relative media references to absolute HTTP(S) URLs before validation.
     * Opaque browser-managed references are preserved for the DOM parser, never as downloads.
     */
    fun resolveMediaUrl(
        pageUrl: String,
        candidateUrl: String,
    ): String {
        val candidate = candidateUrl.trim()
        if (
            candidate.isBlank() ||
            candidate.startsWith("blob:", ignoreCase = true) ||
            candidate.startsWith("data:", ignoreCase = true) ||
            candidate.startsWith("mediastream:", ignoreCase = true)
        ) {
            return candidate
        }
        if (isHttpMediaUrl(candidate)) return candidate
        if (!isHttpMediaUrl(pageUrl)) return candidate
        return resolveRelativeUrl(Uri.parse(pageUrl), candidate)
    }

    suspend fun probeNetworkMedia(
        mediaUrl: String,
        pageUrl: String,
        pageTitle: String,
        userAgent: String,
        cookieHeader: String? = null,
        contentTypeHint: String = "",
        requestHeadersByOrigin: Map<String, Map<String, String>> = emptyMap(),
    ): DetectedMedia? =
        withContext(Dispatchers.IO) {
            val normalizedUrl = resolveMediaUrl(pageUrl, mediaUrl)
            val hintedType = contentTypeHint.substringBefore(";").trim().lowercase()
            val hintedMedia =
                hintedType.startsWith("video/") || hintedType.startsWith("audio/") ||
                    hintedType.contains("mpegurl") || hintedType.contains("dash+xml")
            if (!isCandidateMediaUrl(normalizedUrl) && !hintedMedia) return@withContext null

            val lower = normalizedUrl.lowercase()
            val isHls = lower.contains(".m3u8") || hintedType.contains("mpegurl")
            val isDash = lower.contains(".mpd") || hintedType.contains("dash+xml")
            val isAudio = audioExtensions.any { lower.contains(it) } || hintedType.startsWith("audio/")
            val allowAudio = MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, normalizedUrl)
            // Strict audio allowlist: standalone audio is auto-detected ONLY on SoundCloud, Spotify, and Suno.
            if (isAudio && !isHls && !isDash && !allowAudio) return@withContext null
            val cleanTitle = sanitizeTitle(pageTitle, normalizedUrl)
            val platform = MediaPlatformDetector.detect(pageUrl, normalizedUrl)
            val cookies = cookieHeader ?: runCatching { CookieManager.getInstance().getCookie(normalizedUrl) }.getOrNull().orEmpty()

            if (isHls) {
                val qualities = parseHlsPlaylist(normalizedUrl, pageUrl, userAgent, cookies, requestHeadersByOrigin)
                if (qualities.isEmpty()) {
                    return@withContext DetectedMedia(
                        id = normalizeMediaKey(normalizedUrl),
                        title = cleanTitle,
                        sourcePageUrl = pageUrl,
                        primaryUrl = normalizedUrl,
                        priorityScore = 88,
                        isMainVideo = true,
                        detectionSource = MediaDetectionSource.NETWORK_HOOK,
                        captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                        confidenceScore = (74 + platform.confidenceBonus).coerceIn(0, 100),
                        platformLabel = platform.label,
                        qualities =
                            listOf(
                                MediaQualityOption(
                                    label = "Auto Quality (HLS -> MP4)",
                                    resolutionHeight = 720,
                                    url = normalizedUrl,
                                    format = "HLS",
                                    mimeType = "video/mp4",
                                    isHls = true,
                                ),
                            ),
                    )
                }
                val topRes = qualities.maxOfOrNull { it.resolutionHeight } ?: 720
                return@withContext DetectedMedia(
                    id = normalizeMediaKey(normalizedUrl),
                    title = cleanTitle,
                    sourcePageUrl = pageUrl,
                    primaryUrl = normalizedUrl,
                    height = topRes,
                    priorityScore = 100 + (topRes / 100),
                    isMainVideo = true,
                    detectionSource = MediaDetectionSource.NETWORK_HOOK,
                    captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                    confidenceScore = (86 + platform.confidenceBonus).coerceIn(0, 100),
                    platformLabel = platform.label,
                    qualities = qualities,
                )
            }

            if (isDash) {
                val qualities = parseDashManifest(normalizedUrl, pageUrl, userAgent, cookies, requestHeadersByOrigin)
                if (qualities.isNotEmpty()) {
                    val topRes = qualities.maxOfOrNull { it.resolutionHeight } ?: 720
                    return@withContext DetectedMedia(
                        id = normalizeMediaKey(normalizedUrl),
                        title = cleanTitle,
                        sourcePageUrl = pageUrl,
                        primaryUrl = normalizedUrl,
                        height = topRes,
                        priorityScore = 98 + (topRes / 100),
                        isMainVideo = true,
                        detectionSource = MediaDetectionSource.NETWORK_HOOK,
                        captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                        confidenceScore = (84 + platform.confidenceBonus).coerceIn(0, 100),
                        platformLabel = platform.label,
                        qualities = qualities,
                    )
                }
            }

            val probe = headProbe(normalizedUrl, pageUrl, userAgent, cookies, requestHeadersByOrigin)
            val contentLength = probe.first
            val contentType = probe.second.ifBlank { hintedType }

            if (!isAudio && contentLength > 0L && contentLength < MIN_VIDEO_SIZE_BYTES) {
                return@withContext null
            }
            if (isAudio && contentLength > 0L && contentLength < MIN_AUDIO_SIZE_BYTES) {
                return@withContext null
            }

            val format = inferFormat(normalizedUrl, contentType)
            val guessedHeight = inferHeightFromUrl(normalizedUrl)
            val qualityLabel =
                when {
                    isAudio -> "Audio ($format)"
                    guessedHeight >= 2160 -> "4K Ultra HD ($format)"
                    guessedHeight >= 1080 -> "1080p Full HD ($format)"
                    guessedHeight >= 720 -> "720p HD ($format)"
                    guessedHeight >= 480 -> "480p SD ($format)"
                    guessedHeight > 0 -> "${guessedHeight}p ($format)"
                    else -> "Original ($format)"
                }

            DetectedMedia(
                id = normalizeMediaKey(normalizedUrl),
                title = cleanTitle,
                sourcePageUrl = pageUrl,
                primaryUrl = normalizedUrl,
                height = guessedHeight,
                priorityScore = if (isAudio) 40 else 85 + (guessedHeight / 100),
                isMainVideo = !isAudio,
                isAudioOnly = isAudio,
                detectionSource = MediaDetectionSource.NETWORK_HOOK,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                confidenceScore =
                    (
                        65 +
                            (if (contentType.startsWith("video/") || contentType.startsWith("audio/")) 12 else 0) +
                            (if (contentLength > 0L) 8 else 0) +
                            platform.confidenceBonus
                    ).coerceIn(0, 100),
                platformLabel = platform.label,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = qualityLabel,
                            resolutionHeight = guessedHeight,
                            url = normalizedUrl,
                            format = format,
                            mimeType = contentType.ifBlank { if (isAudio) "audio/mpeg" else "video/mp4" },
                            sizeBytes = contentLength,
                            isHls = false,
                        ),
                    ),
            )
        }

    /**
     * Platform extraction pass for public Instagram, TikTok, and X post pages.
     *
     * Strictly additive to the generic pipeline: it only runs when the page URL is a
     * recognized post page, reuses the browser's probe client (redirect, origin, header
     * context, and cookie policies included), and returns null when nothing public and
     * verifiable can be extracted.
     */
    suspend fun probePlatformPage(
        pageUrl: String,
        pageTitle: String,
        userAgent: String,
        cookieHeader: String? = null,
        requestHeadersByOrigin: Map<String, Map<String, String>> = emptyMap(),
    ): DetectedMedia? =
        withContext(Dispatchers.IO) {
            // Platform-specific extractors remain authoritative; the generic fail-closed fallback
            // (OpenGraph / JSON-LD / server-rendered media) is attempted for every page so detection
            // works on sites without a dedicated extractor, mirroring a generic browser downloader.
            val cookies = cookieHeader ?: runCatching { CookieManager.getInstance().getCookie(pageUrl) }.getOrNull().orEmpty()
            val pageHost = pageHostOf(pageUrl)
            val extraction =
                PlatformMediaExtractors.extract(pageUrl) { url ->
                    val reqBuilder =
                        Request
                            .Builder()
                            .url(url)
                            .header("User-Agent", userAgent)
                            .header("Referer", pageUrl)
                            .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
                            .header("Accept-Language", DownloadIdentityPolicy.ACCEPT_LANGUAGE)
                    // Session cookies only ever travel to the post page's own site: auxiliary hosts
                    // (for example X's public syndication endpoint) are fetched anonymously so the
                    // extraction pass can never leak credentials cross-origin.
                    if (cookies.isNotBlank() && isSameSiteHost(pageHost, pageHostOf(url))) {
                        reqBuilder.header("Cookie", cookies)
                    }
                    executeProbeRequest(reqBuilder.build(), requestHeadersByOrigin).use { resp ->
                        if (!resp.isSuccessful) null else resp.body?.let(::readBodyCapped)?.takeIf { it.isNotBlank() }
                    }
                } ?: return@withContext null
            // Expand platform master manifests into explicit per-resolution choices (with paired
            // audio for DASH), so platform pages offer the same quality picker as generic HLS/DASH.
            // Page cookies only travel to manifests on the page's own site; third-party CDN
            // manifests are fetched without cookies.
            val expanded = expandPlatformManifests(extraction, pageUrl, userAgent, cookies, requestHeadersByOrigin)
            val allowAudio = MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, extraction.primaryUrl)
            if (extraction.isAudioOnly && !allowAudio) return@withContext null
            val mergedQualities =
                (expanded + extraction.qualities)
                    .distinctBy { it.url + "|" + it.manifestRepresentationId + "|" + it.label }
                    .let { all ->
                        if (extraction.isAudioOnly) {
                            all
                        } else {
                            all.filterNot { isStandaloneAudioQuality(it) }
                        }
                    }
            if (mergedQualities.isEmpty()) return@withContext null
            val platform = MediaPlatformDetector.detect(pageUrl, extraction.primaryUrl)
            DetectedMedia(
                id = normalizeMediaKey(extraction.primaryUrl),
                title = sanitizeTitle(extraction.title.ifBlank { pageTitle }, extraction.primaryUrl),
                sourcePageUrl = pageUrl,
                primaryUrl = extraction.primaryUrl,
                thumbnailUrl = extraction.thumbnailUrl,
                durationSeconds = extraction.durationSeconds,
                width = extraction.width,
                height = extraction.height,
                priorityScore = 96 + (extraction.height / 100),
                isMainVideo = !extraction.isAudioOnly,
                isAudioOnly = extraction.isAudioOnly,
                detectionSource = MediaDetectionSource.PLATFORM_EXTRACTOR,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                confidenceScore = extraction.confidenceScore.coerceIn(0, 100),
                platformLabel = platform.label,
                qualities = mergedQualities,
            )
        }

    private fun expandPlatformManifests(
        extraction: PlatformMediaExtractors.PlatformExtraction,
        pageUrl: String,
        userAgent: String,
        cookies: String,
        requestHeadersByOrigin: Map<String, Map<String, String>>,
    ): List<MediaQualityOption> {
        val pageHost = pageHostOf(pageUrl)
        val manifestCookies = { manifestUrl: String ->
            if (cookies.isNotBlank() && isSameSiteHost(pageHost, pageHostOf(manifestUrl))) cookies else ""
        }
        return buildList {
            if (extraction.hlsManifestUrl.isNotBlank()) {
                addAll(
                    parseHlsPlaylist(
                        extraction.hlsManifestUrl,
                        pageUrl,
                        userAgent,
                        manifestCookies(extraction.hlsManifestUrl),
                        requestHeadersByOrigin,
                    ),
                )
            }
            if (extraction.dashManifestUrl.isNotBlank()) {
                addAll(
                    parseDashManifest(
                        extraction.dashManifestUrl,
                        pageUrl,
                        userAgent,
                        manifestCookies(extraction.dashManifestUrl),
                        requestHeadersByOrigin,
                    ),
                )
            }
        }
    }

    /** Reads a text body with a hard size cap so a hostile/huge response cannot exhaust memory. */
    private fun readBodyCapped(body: okhttp3.ResponseBody): String? {
        val declared = body.contentLength()
        if (declared > MAX_TEXT_BODY_BYTES) return null
        val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        body.byteStream().use { input ->
            val out = java.io.ByteArrayOutputStream(if (declared in 1..MAX_TEXT_BODY_BYTES) declared.toInt() else 16 * 1024)
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_TEXT_BODY_BYTES) return null
                out.write(buffer, 0, n)
            }
            return String(out.toByteArray(), charset)
        }
    }

    private fun pageHostOf(url: String): String = runCatching { Uri.parse(url).host }.getOrNull().orEmpty().lowercase()

    private fun isSameSiteHost(
        pageHost: String,
        requestHost: String,
    ): Boolean =
        pageHost.isNotEmpty() &&
            (requestHost == pageHost || requestHost.endsWith(".$pageHost"))

    fun parseDomMediaPayload(
        jsonPayload: String,
        pageUrl: String,
        pageTitle: String,
    ): List<DetectedMedia> {
        val array = runCatching { JSONArray(jsonPayload) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<DetectedMedia>()

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val rawSrc = obj.optString("src", "").trim()
            if (rawSrc.isBlank() || rawSrc.startsWith("data:", ignoreCase = true)) continue

            val isBlobReference = rawSrc.startsWith("blob:", ignoreCase = true)
            val isLive = obj.optBoolean("isLive", false)
            val isMediaStreamReference = rawSrc.startsWith("mediastream:", ignoreCase = true)
            if (isMediaStreamReference && !isLive) continue
            val src =
                if (isBlobReference || isMediaStreamReference) {
                    rawSrc
                } else {
                    resolveMediaUrl(pageUrl, rawSrc)
                }
            if (!isBlobReference && !isMediaStreamReference && !isHttpMediaUrl(src)) continue
            if (isHttpMediaUrl(src) && AdBlockerEngine.isAdOrPreRollMediaUrl(src)) continue

            val duration = obj.optDouble("duration", 0.0)
            val width = obj.optInt("width", 0)
            val height = obj.optInt("height", 0)
            val domArea = obj.optLong("area", 0L)
            val isVisible = obj.optBoolean("visible", false)
            val isAudio = obj.optBoolean("isAudio", false)
            val isImage = obj.optBoolean("isImage", false)
            val isAdClass = obj.optBoolean("isAdElement", false)
            val isPlaying = obj.optBoolean("isPlaying", false)
            val playedSeconds = obj.optDouble("playedSeconds", 0.0)
            val isMuted = obj.optBoolean("isMuted", false)
            val intersectionRatio = obj.optDouble("intersectionRatio", 0.0)
            val viewportCenterOffset = obj.optLong("viewportCenterOffsetPx", 0L)
            val carouselGroupId = obj.optString("carouselGroupId", "").trim()
            val isActiveSlide = obj.optBoolean("isActiveSlide", true)
            val slideIndex = obj.optInt("slideIndex", 0)
            val poster = obj.optString("poster", "")
            val titleHint = obj.optString("title", "").ifBlank { pageTitle }
            val declaredSource =
                when (obj.optString("source", "").uppercase()) {
                    "HTML5_ELEMENT" -> MediaDetectionSource.HTML5_ELEMENT
                    "JSON_LD" -> MediaDetectionSource.JSON_LD
                    "OPEN_GRAPH" -> MediaDetectionSource.OPEN_GRAPH
                    else -> MediaDetectionSource.UNKNOWN
                }
            val detectionSource =
                if (isBlobReference) {
                    MediaDetectionSource.MSE_REFERENCE
                } else {
                    declaredSource
                }

            if (isAdClass) continue
            if (isAudio && !MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, src)) continue
            if (!isAudio && !isImage && !isLive && duration > 0.0 && duration < MIN_VIDEO_DURATION_SECONDS) continue
            if (!isAudio && !isImage && domArea in 1L..14400L && !isVisible) continue

            val qualityList = mutableListOf<MediaQualityOption>()
            if (!isLive) {
                val sourcesArr = obj.optJSONArray("sources")
                if (sourcesArr != null) {
                    for (j in 0 until sourcesArr.length()) {
                        val sObj = sourcesArr.optJSONObject(j) ?: continue
                        val rawSourceUrl = sObj.optString("url", "").trim()
                        val sUrl = resolveMediaUrl(pageUrl, rawSourceUrl)
                        if (!isHttpMediaUrl(sUrl) || AdBlockerEngine.isAdOrPreRollMediaUrl(sUrl)) continue

                        val res = sObj.optInt("height", height)
                        val sLabel =
                            sObj.optString("label", "").ifBlank {
                                if (res > 0) "${res}p" else "Original"
                            }
                        val isHls = sUrl.lowercase().contains(".m3u8")
                        val isDash = sUrl.lowercase().contains(".mpd")
                        val format =
                            when {
                                isImage -> inferImageFormat(sUrl)
                                isHls -> "HLS"
                                isDash -> "DASH"
                                else -> inferFormat(sUrl, "")
                            }
                        val mime =
                            when {
                                isImage -> imageMimeTypeForFormat(format)
                                isAudio -> audioMimeTypeForUrl(sUrl)
                                else -> "video/mp4"
                            }
                        qualityList.add(
                            MediaQualityOption(
                                label = if (isImage) "$sLabel ($format)" else "$sLabel ($format)",
                                resolutionHeight = res,
                                resolutionWidth = width,
                                url = sUrl,
                                format = format,
                                mimeType = mime,
                                isHls = isHls,
                                isDash = isDash,
                            ),
                        )
                    }
                }

                if (!isBlobReference && !isMediaStreamReference && qualityList.isEmpty()) {
                    val isHls = src.lowercase().contains(".m3u8")
                    val isDash = src.lowercase().contains(".mpd")
                    val format =
                        when {
                            isImage -> inferImageFormat(src)
                            isHls -> "HLS"
                            isDash -> "DASH"
                            else -> inferFormat(src, "")
                        }
                    val resolvedHeight = if (height > 0) height else inferHeightFromUrl(src)
                    val qualityLabel =
                        when {
                            isImage -> if (resolvedHeight >= 1080) "${resolvedHeight}p Photo ($format)" else "Original Photo ($format)"
                            isAudio -> "Audio ($format)"
                            resolvedHeight >= 1080 -> "1080p Full HD ($format)"
                            resolvedHeight >= 720 -> "720p HD ($format)"
                            resolvedHeight > 0 -> "${resolvedHeight}p ($format)"
                            else -> "Original ($format)"
                        }
                    val mime =
                        when {
                            isImage -> imageMimeTypeForFormat(format)
                            isAudio -> audioMimeTypeForUrl(src)
                            else -> "video/mp4"
                        }
                    qualityList.add(
                        MediaQualityOption(
                            label = qualityLabel,
                            resolutionHeight = resolvedHeight,
                            resolutionWidth = width,
                            url = src,
                            format = format,
                            mimeType = mime,
                            isHls = isHls,
                            isDash = isDash,
                        ),
                    )
                }
            }

            var score = 50
            if (isVisible) score += 60
            if (domArea > 40_000L) score += 50
            if (duration >= 60.0) {
                score += 40
            } else if (duration >= 20.0) {
                score += 20
            }
            if (height >= 720) score += 25
            if (isAudio) score -= 40
            if (isPlaying) score += SCORE_PLAYING_BONUS
            if (playedSeconds >= WATCHED_MIN_SECONDS) score += SCORE_WATCHED_BONUS
            if (qualityList.isEmpty()) score = 0

            val platform = MediaPlatformDetector.detect(pageUrl, src)
            val confidence =
                calculateDomConfidence(
                    source = detectionSource,
                    visible = isVisible,
                    domAreaPx = domArea,
                    durationSeconds = duration,
                    width = width,
                    height = height,
                    qualityCount = qualityList.size,
                    platformBonus = platform.confidenceBonus,
                )

            results.add(
                DetectedMedia(
                    id = normalizeMediaKey(src),
                    title = sanitizeTitle(titleHint, src),
                    sourcePageUrl = pageUrl,
                    primaryUrl = src,
                    thumbnailUrl = poster,
                    durationSeconds = duration,
                    width = width,
                    height = height,
                    domAreaPx = domArea,
                    priorityScore = score,
                    isPlaying = isPlaying,
                    playedSeconds = playedSeconds,
                    isMuted = isMuted,
                    viewportIntersectionRatio = intersectionRatio,
                    viewportCenterOffsetPx = viewportCenterOffset,
                    carouselGroupId = carouselGroupId,
                    isActiveSlide = isActiveSlide,
                    isImage = isImage,
                    slideIndex = slideIndex,
                    isAudioOnly = isAudio,
                    qualities = qualityList.distinctBy { it.url }.sortedByDescending { it.resolutionHeight },
                    detectionSource = detectionSource,
                    captureStatus =
                        when {
                            isLive -> {
                                MediaCaptureStatus.LIVE_MEDIA_STREAM_REFERENCE_ONLY
                            }

                            isBlobReference && qualityList.isEmpty() -> {
                                MediaCaptureStatus.BLOB_OR_MSE_REFERENCE_ONLY
                            }

                            else -> {
                                MediaCaptureStatus.DOWNLOADABLE
                            }
                        },
                    confidenceScore = confidence,
                    platformLabel = platform.label,
                ),
            )
        }
        return prioritizeMedia(results)
    }

    fun mergeAndPrioritize(
        existing: List<DetectedMedia>,
        incoming: DetectedMedia,
    ): List<DetectedMedia> {
        val map = LinkedHashMap<String, DetectedMedia>()
        existing.forEach { map[it.id] = it }
        val current = map[incoming.id]
        map[incoming.id] = if (current == null) incoming else mergeCandidate(current, incoming)
        return prioritizeMedia(map.values.toList())
    }

    private fun mergeCandidate(
        current: DetectedMedia,
        incoming: DetectedMedia,
    ): DetectedMedia {
        val strongerEvidence =
            if (evidenceStrength(incoming.detectionSource) > evidenceStrength(current.detectionSource)) {
                incoming
            } else {
                current
            }
        val incomingIsLiveDom =
            incoming.detectionSource == MediaDetectionSource.HTML5_ELEMENT ||
                incoming.detectionSource == MediaDetectionSource.MSE_REFERENCE ||
                incoming.isImage
        return current.copy(
            title =
                when {
                    incomingIsLiveDom && incoming.title.isNotBlank() && !incoming.title.equals("Video", true) -> {
                        incoming.title
                    }

                    incoming.title.length > current.title.length -> {
                        incoming.title
                    }

                    else -> {
                        current.title
                    }
                },
            thumbnailUrl = current.thumbnailUrl.ifBlank { incoming.thumbnailUrl },
            durationSeconds = maxOf(current.durationSeconds, incoming.durationSeconds),
            width = maxOf(current.width, incoming.width),
            height = maxOf(current.height, incoming.height),
            domAreaPx =
                if (incomingIsLiveDom &&
                    incoming.domAreaPx > 0L
                ) {
                    incoming.domAreaPx
                } else {
                    maxOf(current.domAreaPx, incoming.domAreaPx)
                },
            // Live DOM scans reflect what is ACTUALLY playing & visible right now; never latch
            // true or old viewport ratios forever once the user scrolls past a video in a feed.
            isPlaying = if (incomingIsLiveDom) incoming.isPlaying else (current.isPlaying || incoming.isPlaying),
            playedSeconds = maxOf(current.playedSeconds, incoming.playedSeconds),
            isMuted =
                if (incomingIsLiveDom) {
                    incoming.isMuted
                } else if (incoming.isPlaying) {
                    incoming.isMuted
                } else {
                    current.isMuted
                },
            viewportIntersectionRatio =
                if (incomingIsLiveDom) {
                    incoming.viewportIntersectionRatio
                } else {
                    maxOf(current.viewportIntersectionRatio, incoming.viewportIntersectionRatio)
                },
            viewportCenterOffsetPx =
                if (incomingIsLiveDom || incoming.isPlaying) {
                    incoming.viewportCenterOffsetPx
                } else {
                    current.viewportCenterOffsetPx
                },
            carouselGroupId =
                if (incomingIsLiveDom) {
                    incoming.carouselGroupId
                } else {
                    current.carouselGroupId.ifBlank {
                        incoming.carouselGroupId
                    }
                },
            isActiveSlide = if (incomingIsLiveDom) incoming.isActiveSlide else current.isActiveSlide,
            isImage = current.isImage || incoming.isImage,
            slideIndex = if (incomingIsLiveDom) incoming.slideIndex else current.slideIndex,
            priorityScore = maxOf(current.priorityScore, incoming.priorityScore),
            qualities = mergedQualities(current, incoming),
            detectionSource = strongerEvidence.detectionSource,
            captureStatus = mergedCaptureStatus(current, incoming),
            confidenceScore = maxOf(current.confidenceScore, incoming.confidenceScore),
            platformLabel = current.platformLabel.takeIf { it != "Web" } ?: incoming.platformLabel,
        )
    }

    private fun mergedQualities(
        current: DetectedMedia,
        incoming: DetectedMedia,
    ): List<MediaQualityOption> =
        (current.qualities + incoming.qualities)
            .distinctBy { "${it.url}|${it.audioUrl}" }
            .sortedByDescending { it.resolutionHeight }

    private fun mergedCaptureStatus(
        current: DetectedMedia,
        incoming: DetectedMedia,
    ): MediaCaptureStatus {
        val incomingDownloadable =
            incoming.captureStatus == MediaCaptureStatus.DOWNLOADABLE && incoming.qualities.isNotEmpty()
        val currentDownloadable =
            current.captureStatus == MediaCaptureStatus.DOWNLOADABLE && current.qualities.isNotEmpty()
        val isLive = incoming.captureStatus == MediaCaptureStatus.LIVE_MEDIA_STREAM_REFERENCE_ONLY
        val isBlob =
            incoming.captureStatus == MediaCaptureStatus.BLOB_OR_MSE_REFERENCE_ONLY ||
                current.captureStatus == MediaCaptureStatus.BLOB_OR_MSE_REFERENCE_ONLY
        return when {
            incomingDownloadable || currentDownloadable -> MediaCaptureStatus.DOWNLOADABLE
            isLive -> MediaCaptureStatus.LIVE_MEDIA_STREAM_REFERENCE_ONLY
            isBlob -> MediaCaptureStatus.BLOB_OR_MSE_REFERENCE_ONLY
            else -> MediaCaptureStatus.DOWNLOADABLE
        }
    }

    fun prioritizeMedia(items: List<DetectedMedia>): List<DetectedMedia> = MediaCandidateRanker.prioritize(items)

    /**
     * Builds a downloadable [DetectedMedia] from a manifest body that was already fetched
     * (for example by the transparent proxy inside shouldInterceptRequest) without a
     * second request. HLS media playlists without variants become one Auto choice.
     */
    fun detectFromManifestBody(
        url: String,
        pageUrl: String,
        pageTitle: String,
        body: String,
        isDash: Boolean,
    ): DetectedMedia? {
        val allowAudio = MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, url)
        val parsed =
            if (isDash) {
                parseDashManifestBody(body, url, allowAudioOnly = allowAudio)
            } else {
                parseHlsManifestBody(body, url, allowAudioOnly = allowAudio)
            }
        val qualities =
            if (parsed.isNotEmpty()) {
                parsed
            } else if (!isDash && body.contains("#EXTM3U")) {
                listOf(
                    MediaQualityOption(
                        label = "Auto Quality (HLS -> MP4)",
                        resolutionHeight = DEFAULT_AUTO_HLS_HEIGHT,
                        url = url,
                        format = "HLS",
                        mimeType = "video/mp4",
                        isHls = true,
                    ),
                )
            } else {
                return null
            }
        val topRes = qualities.maxOfOrNull { it.resolutionHeight } ?: 0
        val platform = MediaPlatformDetector.detect(pageUrl, url)
        return DetectedMedia(
            id = normalizeMediaKey(url),
            title = sanitizeTitle(pageTitle, url),
            sourcePageUrl = pageUrl,
            primaryUrl = url,
            height = topRes,
            priorityScore =
                (if (isDash) DASH_PRIORITY_BASE else HLS_PRIORITY_BASE) +
                    (topRes / PRIORITY_HEIGHT_DIVISOR),
            isMainVideo = true,
            detectionSource = MediaDetectionSource.NETWORK_HOOK,
            captureStatus = MediaCaptureStatus.DOWNLOADABLE,
            confidenceScore =
                ((if (isDash) DASH_CONFIDENCE_BASE else HLS_CONFIDENCE_BASE) + platform.confidenceBonus)
                    .coerceIn(0, MAX_CONFIDENCE),
            platformLabel = platform.label,
            qualities = qualities,
        )
    }

    private fun parseHlsPlaylist(
        masterUrl: String,
        referer: String,
        userAgent: String,
        cookies: String,
        requestHeadersByOrigin: Map<String, Map<String, String>>,
    ): List<MediaQualityOption> {
        return runCatching {
            val reqBuilder =
                Request
                    .Builder()
                    .url(masterUrl)
                    .header("User-Agent", userAgent)
                    .header("Referer", referer)
            if (cookies.isNotBlank()) reqBuilder.header("Cookie", cookies)

            val body =
                executeProbeRequest(reqBuilder.build(), requestHeadersByOrigin).use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    resp.body?.let(::readBodyCapped).orEmpty()
                }
            parseHlsManifestBody(body, masterUrl, allowAudioOnly = MediaPlatformDetector.isAudioDetectionAllowed(referer, masterUrl))
        }.getOrDefault(emptyList())
    }

    /**
     * Parses a master playlist body into quality choices. Variant height follows
     * [HlsVariantPolicy]: NAME="<n>" (>= 120), then the RESOLUTION height, then 720.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun parseHlsManifestBody(
        body: String,
        masterUrl: String,
        allowAudioOnly: Boolean = false,
    ): List<MediaQualityOption> =
        runCatching {
            if (!body.contains("#EXT-X-STREAM-INF")) return@runCatching emptyList()

            val baseUri = Uri.parse(masterUrl)
            val lines = body.lines().map { it.trim() }

            // Parse separate audio tracks (#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="...",URI="...")
            val audioGroups = mutableMapOf<String, String>()
            for (line in lines) {
                if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO", ignoreCase = true)) {
                    val groupId = Regex("GROUP-ID=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                    if (!groupId.isNullOrBlank() && !uri.isNullOrBlank()) {
                        audioGroups.putIfAbsent(groupId, resolveRelativeUrl(baseUri, uri))
                    }
                }
            }

            val variants = mutableListOf<MediaQualityOption>()
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val attrs = line.removePrefix("#EXT-X-STREAM-INF:")
                    val height = HlsVariantPolicy.heightForAttributes(attrs)
                    val bandwidth = HlsVariantPolicy.bandwidthFor(attrs)
                    val audioGroup = Regex("AUDIO=\"([^\"]+)\"").find(attrs)?.groupValues?.getOrNull(1)
                    val pairedAudioUrl = audioGroup?.let { audioGroups[it] }.orEmpty()

                    var j = i + 1
                    while (j < lines.size && (lines[j].isBlank() || lines[j].startsWith("#"))) {
                        j++
                    }
                    if (j < lines.size) {
                        val variantUrl = resolveRelativeUrl(baseUri, lines[j])
                        val label = HlsVariantPolicy.qualityLabel(height, bandwidth, "MP4")
                        variants.add(
                            MediaQualityOption(
                                label = label,
                                resolutionHeight = height,
                                url = variantUrl,
                                audioUrl = pairedAudioUrl,
                                format = "HLS",
                                mimeType = "video/mp4",
                                bandwidthBps = bandwidth,
                                isHls = true,
                            ),
                        )
                    }
                    i = j
                } else {
                    i++
                }
            }

            val sorted =
                variants
                    .distinctBy { "${it.resolutionHeight}_${it.url}" }
                    .sortedByDescending { if (it.resolutionHeight > 0) it.resolutionHeight.toLong() else it.bandwidthBps }
                    .toMutableList()

            if (allowAudioOnly) {
                val firstAudio = audioGroups.values.firstOrNull()
                if (!firstAudio.isNullOrBlank()) {
                    sorted.add(
                        MediaQualityOption(
                            label = "Audio Only (M4A)",
                            resolutionHeight = 0,
                            url = firstAudio,
                            format = "M4A",
                            mimeType = "audio/mp4",
                            isHls = true,
                        ),
                    )
                }
            }
            sorted
        }.getOrDefault(emptyList())

    /**
     * Parses MPEG-DASH (.mpd) manifests extracting BaseURL video & audio representations.
     */
    private fun parseDashManifest(
        mpdUrl: String,
        referer: String,
        userAgent: String,
        cookies: String,
        requestHeadersByOrigin: Map<String, Map<String, String>>,
    ): List<MediaQualityOption> {
        return runCatching {
            val reqBuilder =
                Request
                    .Builder()
                    .url(mpdUrl)
                    .header("User-Agent", userAgent)
                    .header("Referer", referer)
            if (cookies.isNotBlank()) reqBuilder.header("Cookie", cookies)

            val xml =
                executeProbeRequest(reqBuilder.build(), requestHeadersByOrigin).use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    resp.body?.let(::readBodyCapped).orEmpty()
                }
            parseDashManifestBody(xml, mpdUrl, allowAudioOnly = MediaPlatformDetector.isAudioDetectionAllowed(referer, mpdUrl))
        }.getOrDefault(emptyList())
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun parseDashManifestBody(
        xml: String,
        mpdUrl: String,
        allowAudioOnly: Boolean = false,
    ): List<MediaQualityOption> =
        runCatching {
            if (!xml.contains("<MPD", ignoreCase = true)) return@runCatching emptyList()
            // Never hand a DTD-bearing document to either XML parser (XXE / billion laughs).
            if (DashManifestParser.containsDtd(xml)) return@runCatching emptyList()
            // Parse finite DASH manifests with SegmentTemplate, SegmentTimeline, SegmentList,
            // and SegmentBase metadata. DRM/live manifests are rejected before the legacy path.
            val parsedDash = runCatching { DashManifestParser.parse(xml, mpdUrl) }.getOrNull()
            if (parsedDash?.unsupported != null) {
                // DRM and LIVE (dynamic) MPDs are both unsupported downstream; offering them
                // would queue a download that always fails. Drop them here instead.
                return@runCatching emptyList()
            }
            if (parsedDash != null && parsedDash.unsupported == null) {
                val video =
                    parsedDash.representations
                        .filter { it.isVideo }
                        .sortedWith(
                            compareByDescending<com.salisalvia.salviabrowxer.engine.DashRepresentation> { it.height }
                                .thenByDescending { it.bandwidth },
                        )
                val audio = parsedDash.pickAudio(null)
                if (video.isNotEmpty()) {
                    return@runCatching video.map { rep ->
                        val label =
                            when {
                                rep.height >= 2160 -> "2160p 4K (DASH)"
                                rep.height >= 1440 -> "1440p 2K (DASH)"
                                rep.height >= 1080 -> "1080p Full HD (DASH)"
                                rep.height >= 720 -> "720p HD (DASH)"
                                rep.height >= 480 -> "480p SD (DASH)"
                                rep.height > 0 -> rep.height.toString() + "p (DASH)"
                                else -> (rep.bandwidth / 1000).toString() + " kbps (DASH)"
                            }
                        MediaQualityOption(
                            label = label,
                            resolutionHeight = rep.height,
                            url = mpdUrl,
                            format = "DASH",
                            mimeType = "video/mp4",
                            bandwidthBps = rep.bandwidth,
                            isDash = true,
                            manifestRepresentationId = rep.id,
                            manifestAudioRepresentationId = audio?.id.orEmpty(),
                        )
                    } +
                        if (allowAudioOnly) {
                            listOfNotNull(
                                audio?.let { rep ->
                                    MediaQualityOption(
                                        label = "Audio Only (DASH)",
                                        resolutionHeight = 0,
                                        url = mpdUrl,
                                        format = "DASH",
                                        mimeType = "audio/mp4",
                                        bandwidthBps = rep.bandwidth,
                                        isDash = true,
                                        manifestRepresentationId = rep.id,
                                    )
                                },
                            )
                        } else {
                            emptyList()
                        }
                }
            }

            val baseUri = Uri.parse(mpdUrl)
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))

            data class DashRep(
                val mimeType: String,
                val height: Int,
                val bandwidth: Long,
                var baseUrl: String = "",
            )

            var currentAdaptMime = ""
            var currentRep: DashRep? = null
            var mpdBaseUrl = ""
            val videoReps = mutableListOf<DashRep>()
            val audioReps = mutableListOf<DashRep>()

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "AdaptationSet" -> {
                                currentAdaptMime = parser.getAttributeValue(null, "mimeType").orEmpty()
                            }

                            "Representation" -> {
                                val repMime = parser.getAttributeValue(null, "mimeType").orEmpty().ifBlank { currentAdaptMime }
                                val h = parser.getAttributeValue(null, "height")?.toIntOrNull() ?: 0
                                val bw = parser.getAttributeValue(null, "bandwidth")?.toLongOrNull() ?: 0L
                                currentRep = DashRep(repMime, h, bw)
                            }

                            "BaseURL" -> {
                                val text = parser.nextText().trim()
                                if (text.isNotBlank()) {
                                    val resolved = resolveRelativeUrl(baseUri, text)
                                    val rep = currentRep
                                    if (rep != null) {
                                        rep.baseUrl = resolved
                                    } else if (mpdBaseUrl.isBlank()) {
                                        mpdBaseUrl = resolved
                                    }
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name == "Representation") {
                            currentRep?.let { rep ->
                                if (rep.baseUrl.isNotBlank()) {
                                    if (rep.mimeType.contains("audio", ignoreCase = true)) {
                                        audioReps.add(rep)
                                    } else if (rep.mimeType.contains("video", ignoreCase = true) || rep.height > 0) {
                                        videoReps.add(rep)
                                    }
                                }
                            }
                            currentRep = null
                        } else if (parser.name == "AdaptationSet") {
                            currentAdaptMime = ""
                        }
                    }
                }
                eventType = parser.next()
            }

            val bestAudioUrl = audioReps.maxByOrNull { it.bandwidth }?.baseUrl.orEmpty()
            val results =
                videoReps
                    .sortedByDescending { if (it.height > 0) it.height.toLong() else it.bandwidth }
                    .distinctBy { "${it.height}_${it.baseUrl}" }
                    .map { rep ->
                        val label =
                            when {
                                rep.height >= 2160 -> "2160p 4K (DASH)"
                                rep.height >= 1080 -> "1080p Full HD (DASH)"
                                rep.height >= 720 -> "720p HD (DASH)"
                                rep.height >= 480 -> "480p SD (DASH)"
                                rep.height > 0 -> "${rep.height}p (DASH)"
                                else -> "${rep.bandwidth / 1000} kbps (DASH)"
                            }
                        MediaQualityOption(
                            label = label,
                            resolutionHeight = rep.height,
                            url = rep.baseUrl,
                            audioUrl = bestAudioUrl,
                            format = "DASH",
                            mimeType = "video/mp4",
                            bandwidthBps = rep.bandwidth,
                            isDash = true,
                        )
                    }.toMutableList()

            if (allowAudioOnly && bestAudioUrl.isNotBlank()) {
                results.add(
                    MediaQualityOption(
                        label = "Audio Only (M4A)",
                        resolutionHeight = 0,
                        url = bestAudioUrl,
                        format = "M4A",
                        mimeType = "audio/mp4",
                    ),
                )
            }
            results
        }.getOrDefault(emptyList())

    private fun headProbe(
        url: String,
        referer: String,
        userAgent: String,
        cookies: String,
        requestHeadersByOrigin: Map<String, Map<String, String>>,
    ): Pair<Long, String> =
        runCatching {
            val reqBuilder =
                Request
                    .Builder()
                    .url(url)
                    .head()
                    .header("User-Agent", userAgent)
                    .header("Referer", referer)
            if (cookies.isNotBlank()) reqBuilder.header("Cookie", cookies)

            executeProbeRequest(reqBuilder.build(), requestHeadersByOrigin).use { resp ->
                val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val type =
                    resp
                        .header("Content-Type")
                        .orEmpty()
                        .substringBefore(";")
                        .trim()
                len to type
            }
        }.getOrDefault(-1L to "")

    /**
     * Optional request metadata must not weaken the established probe path.
     * Each redirect hop is origin-checked, and selected header-related failures
     * retry once without helper fields before the response is accepted.
     */
    private fun executeProbeRequest(
        initialRequest: Request,
        contextsByOrigin: Map<String, Map<String, String>>,
    ): okhttp3.Response {
        var request = initialRequest
        val redirectCodes = setOf(300, 301, 302, 303, 307, 308)

        var previouslyInjectedHeaderNames = emptySet<String>()
        repeat(10) { redirectCount ->
            val execution =
                MediaRequestHeaderExecution.execute(
                    client = client,
                    baseRequest = request,
                    contextsByOrigin = contextsByOrigin,
                    previouslyInjectedHeaderNames = previouslyInjectedHeaderNames,
                )
            val response = execution.response
            val location = response.header("Location")
            if (response.code !in redirectCodes || location.isNullOrBlank()) return response

            val target = response.request.url.resolve(location) ?: return response
            val next =
                MediaRequestRedirectPolicy.nextRequest(
                    response = response,
                    target = target,
                    resolveCookiePerHop = false,
                    resetRefererOnCrossOrigin = false,
                ) ?: return response

            if (redirectCount == 9) {
                response.close()
                throw java.net.ProtocolException("Too many media probe redirects")
            }

            val sameOrigin =
                MediaRequestHeaderPolicy.originForUrl(response.request.url.toString()) ==
                    MediaRequestHeaderPolicy.originForUrl(target.toString())
            previouslyInjectedHeaderNames = if (sameOrigin) execution.injectedHeaderNames else emptySet()
            response.close()
            request = next
        }

        throw java.net.ProtocolException("Media probe redirect limit exceeded")
    }

    private fun resolveRelativeUrl(
        base: Uri,
        relative: String,
    ): String {
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return runCatching {
            val resolved =
                java.net
                    .URI(base.toString())
                    .resolve(java.net.URI(relative))
                    .normalize()
            val authority = resolved.rawAuthority ?: return@runCatching resolved.toString()
            // java.net.URI.normalize() intentionally preserves leading parent segments on
            // absolute paths (for example /../video.mp4). Clamp those at the origin root.
            val normalizedPath =
                resolved.rawPath
                    .orEmpty()
                    .replace(Regex("^/(?:\\.\\./)+"), "/")
            buildString {
                append(resolved.scheme)
                append("://")
                append(authority)
                append(normalizedPath)
                resolved.rawQuery?.let { append('?').append(it) }
                resolved.rawFragment?.let { append('#').append(it) }
            }
        }.getOrDefault(relative)
    }

    private fun normalizeMediaKey(url: String): String {
        if (
            url.startsWith("blob:", ignoreCase = true) ||
            url.startsWith("mediastream:", ignoreCase = true)
        ) {
            // Opaque references do not have a conventional host/path pair. Keep the full
            // synthetic/browser reference so distinct player elements cannot collapse to "".
            return url
        }
        return runCatching {
            val uri = Uri.parse(url)
            "${uri.host.orEmpty()}${uri.path.orEmpty()}"
        }.getOrDefault(url)
    }

    private fun inferFormat(
        url: String,
        contentType: String,
    ): String {
        val lower = url.lowercase()
        val audioFormat = PlatformMediaExtractors.audioFormatForUrl(lower)
        return inferManifestOrAudioFormat(lower, contentType, audioFormat)
            ?: inferFallbackFormat(lower, contentType)
    }

    private fun inferManifestOrAudioFormat(
        lowerUrl: String,
        contentType: String,
        audioFormat: String,
    ): String? =
        when {
            lowerUrl.contains(".m3u8") || contentType.contains("mpegurl") -> "HLS"
            lowerUrl.contains(".mpd") || contentType.contains("dash+xml") -> "DASH"
            audioFormat.isNotBlank() -> audioFormat
            else -> null
        }

    private fun inferFallbackFormat(
        lowerUrl: String,
        contentType: String,
    ): String =
        when {
            lowerUrl.contains(".mp4") || contentType.contains("mp4") -> "MP4"
            lowerUrl.contains(".webm") || contentType.contains("webm") -> "WEBM"
            contentType.contains("mpeg") -> "MP3"
            contentType.contains("ogg") -> "OGG"
            contentType.contains("flac") -> "FLAC"
            contentType.contains("wav") -> "WAV"
            else -> "MP4"
        }

    private fun inferHeightFromUrl(url: String): Int {
        val match = Regex("(2160|1440|1080|720|480|360|240)p?").find(url.lowercase())
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun inferImageFormat(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            clean.endsWith(".png") -> "PNG"
            clean.endsWith(".webp") -> "WEBP"
            clean.endsWith(".gif") -> "GIF"
            else -> "JPG"
        }
    }

    private fun imageMimeTypeForFormat(format: String): String =
        when (format.uppercase()) {
            "PNG" -> "image/png"
            "WEBP" -> "image/webp"
            "GIF" -> "image/gif"
            else -> "image/jpeg"
        }

    fun isStandaloneAudioQuality(quality: MediaQualityOption): Boolean =
        quality.mimeType.startsWith("audio/", ignoreCase = true) ||
            (quality.resolutionHeight == 0 && quality.label.contains("audio only", ignoreCase = true))

    /**
     * Reconciles a live DOM viewport snapshot into [existing]:
     * - Updates DOM items with their EXACT current `isPlaying`, `viewportIntersectionRatio`,
     *   and carousel slide state.
     * - Any previously seen DOM item that scrolled offscreen (missing from [incomingDomItems])
     *   is reset to `isPlaying = false`, `viewportIntersectionRatio = 0.0`, `isActiveSlide = false`.
     * - Filters out standalone audio outside SoundCloud, Spotify, and Suno.
     */
    fun reconcileDomViewportSnapshot(
        existing: List<DetectedMedia>,
        incomingDomItems: List<DetectedMedia>,
        pageUrl: String,
    ): List<DetectedMedia> {
        val incomingIds = incomingDomItems.map { it.id }.toSet()
        val resetExisting =
            existing
                .filterNot { it.isAudioOnly && !MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, it.primaryUrl) }
                .map { item ->
                    val isDomTracked =
                        item.detectionSource == MediaDetectionSource.HTML5_ELEMENT ||
                            item.detectionSource == MediaDetectionSource.MSE_REFERENCE ||
                            item.isImage
                    if (isDomTracked && item.id !in incomingIds) {
                        item.copy(
                            isPlaying = false,
                            viewportIntersectionRatio = 0.0,
                            isActiveSlide = false,
                            carouselGroupId = "",
                        )
                    } else {
                        item
                    }
                }
        var merged = resetExisting
        for (incoming in incomingDomItems) {
            merged = mergeAndPrioritize(merged, incoming)
        }
        return prioritizeMedia(merged)
    }

    /**
     * InShot-style selection for the floating download sheet:
     * - Strips standalone audio on all sites except SoundCloud, Spotify, and Suno.
     * - Strips separate "Audio Only" quality rows from video items.
     * - On social feeds (X, Reddit, Instagram, etc.), strictly keeps only media currently
     *   inside the viewport or actively playing, so scrolled-past videos disappear immediately.
     * - Returns ONLY the single primary video/slide to display, plus [VisibleMediaSelection.carouselItems]
     *   (> 1 item) exclusively to power the "Download All" button for multi-media posts.
     */
    fun selectVisibleMediaForSheet(
        items: List<DetectedMedia>,
        pageUrl: String,
    ): VisibleMediaSelection {
        val allowAudio = MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, "")
        val sanitized =
            items
                .filter { item ->
                    !item.isAudioOnly || MediaPlatformDetector.isAudioDetectionAllowed(pageUrl, item.primaryUrl)
                }.map { item ->
                    if (item.isAudioOnly) {
                        item
                    } else {
                        val videoOnlyQualities = item.qualities.filterNot(::isStandaloneAudioQuality)
                        item.copy(qualities = videoOnlyQualities)
                    }
                }
        if (sanitized.isEmpty()) return VisibleMediaSelection()

        val isFeed = MediaPlatformDetector.isSocialFeedHost(pageUrl)
        val hasDomSignals =
            sanitized.any {
                it.detectionSource == MediaDetectionSource.HTML5_ELEMENT ||
                    it.detectionSource == MediaDetectionSource.MSE_REFERENCE ||
                    it.isImage
            }

        val viewportCandidates =
            if (isFeed && hasDomSignals) {
                sanitized.filter { it.isPlaying || it.viewportIntersectionRatio >= VIEWPORT_VISIBLE_THRESHOLD }
            } else if (isFeed) {
                // Direct post pages (before DOM attaches) may only have a verified extractor hit.
                sanitized.filter { it.detectionSource == MediaDetectionSource.PLATFORM_EXTRACTOR || it.isDownloadable }
            } else {
                sanitized
            }

        if (viewportCandidates.isEmpty()) {
            return VisibleMediaSelection()
        }

        val ranked = prioritizeMedia(viewportCandidates)
        val downloadable = ranked.filter { it.isDownloadable }
        val pool = if (downloadable.isNotEmpty()) downloadable else ranked

        // Check for an active multi-media carousel post first (X / Instagram / Reddit).
        val activeCarouselGroup =
            pool
                .filter { it.carouselGroupId.isNotBlank() && it.isActiveSlide }
                .maxByOrNull {
                    (if (it.isPlaying) 2.0 else 0.0) + it.viewportIntersectionRatio - (it.viewportCenterOffsetPx / 10_000.0)
                }?.carouselGroupId

        if (!activeCarouselGroup.isNullOrBlank()) {
            val groupItems =
                sanitized
                    .filter { it.carouselGroupId == activeCarouselGroup && it.isDownloadable }
                    .sortedBy { it.slideIndex }
            if (groupItems.size > 1) {
                val activeSlide =
                    groupItems.firstOrNull { it.isActiveSlide }
                        ?: groupItems.maxByOrNull { it.viewportIntersectionRatio }
                        ?: groupItems.first()
                return VisibleMediaSelection(
                    primary = activeSlide,
                    carouselItems = groupItems,
                )
            }
        }

        // Single-item rule: prioritize non-audio video on regular sites, audio ONLY on the 3 allowed platforms.
        val primary =
            pool
                .filterNot { !allowAudio && it.isAudioOnly }
                .let { filtered ->
                    if (isFeed && hasDomSignals) {
                        filtered.sortedWith(
                            compareByDescending<DetectedMedia> { it.isPlaying && !it.isMuted }
                                .thenByDescending { it.isPlaying }
                                .thenByDescending { it.isActiveSlide }
                                .thenByDescending { it.viewportIntersectionRatio }
                                .thenBy { it.viewportCenterOffsetPx }
                                .thenByDescending { it.priorityScore },
                        )
                    } else {
                        filtered
                    }
                }.firstOrNull()

        return VisibleMediaSelection(primary = primary, carouselItems = emptyList())
    }

    private fun isHttpMediaUrl(value: String): Boolean = MediaSourceUrlPolicy.isVerifiedHttpUrl(value)

    private fun calculateDomConfidence(
        source: MediaDetectionSource,
        visible: Boolean,
        domAreaPx: Long,
        durationSeconds: Double,
        width: Int,
        height: Int,
        qualityCount: Int,
        platformBonus: Int,
    ): Int {
        var confidence =
            when (source) {
                MediaDetectionSource.HTML5_ELEMENT -> 70
                MediaDetectionSource.NETWORK_HOOK -> 68
                MediaDetectionSource.PLATFORM_EXTRACTOR -> 68
                MediaDetectionSource.JSON_LD -> 60
                MediaDetectionSource.OPEN_GRAPH -> 48
                MediaDetectionSource.MSE_REFERENCE -> 40
                MediaDetectionSource.UNKNOWN -> 45
            }
        if (visible) confidence += 10
        if (domAreaPx >= 40_000L) confidence += 8
        if (durationSeconds >= 20.0) confidence += 6
        if (width >= 640 && height >= 360) confidence += 6
        if (qualityCount > 1) confidence += 4
        return (confidence + platformBonus).coerceIn(0, 100)
    }

    private fun evidenceStrength(source: MediaDetectionSource): Int =
        when (source) {
            MediaDetectionSource.HTML5_ELEMENT -> 5
            MediaDetectionSource.NETWORK_HOOK -> 4
            MediaDetectionSource.PLATFORM_EXTRACTOR -> 4
            MediaDetectionSource.JSON_LD -> 3
            MediaDetectionSource.OPEN_GRAPH -> 2
            MediaDetectionSource.MSE_REFERENCE -> 1
            MediaDetectionSource.UNKNOWN -> 0
        }

    private fun sanitizeTitle(
        pageTitle: String,
        fallbackUrl: String,
    ): String {
        val cleaned = pageTitle.trim()
        if (cleaned.isNotBlank() && cleaned != "about:blank") return cleaned.take(72)
        val segment = runCatching { Uri.parse(fallbackUrl).lastPathSegment }.getOrNull().orEmpty()
        return segment.ifBlank { "Page Video" }.take(60)
    }

    /**
     * Early hook that reports direct URLs seen in fetch/XHR requests and response text.
     * It cannot expose browser-managed blob/MSE buffers or reconstruct MediaSource segments.
     */
    fun earlyMediaHookScript(): String =
        """
        (function() {
            if (window.__salviaEarlyMediaHook) return;
            window.__salviaEarlyMediaHook = true;

            // The bridge is injected under both names (ADR 0002); never assume only one.
            function mediaBridge() { return window.SalviaMediaBridge || window.NavaMediaBridge; }

            var urlRegex = /https?:\/\/[^\s"'<>\\]+\.(m3u8|mpd|mp4|m4v|webm|m4a|mov|mkv|flv|3gp|ogv|mp3|aac|ogg|opus|wav|flac|weba)(\?[^\s"'<>\\]*)?/gi;
            var adFilter = /(doubleclick|googlesyndication|imasdk|vast|vmap|preroll|midroll|bumper|tapsell|sabavision)/i;

            // Provenance is associated with the exact returned buffer object, never by timing,
            // page origin, or URL proximity. WeakMaps do not retain media payloads.
            var networkBufferSources = new WeakMap();
            var networkBlobSources = new WeakMap();

            function safeNetworkSource(url) {
                try {
                    var rawUrl = String(url || '').trim();
                    if (!/^https?:\/\//i.test(rawUrl)) return '';
                    var parsed = new URL(rawUrl);
                    if ((parsed.protocol !== 'https:' && parsed.protocol !== 'http:') || adFilter.test(parsed.href)) return '';
                    return parsed.href;
                } catch (e) { return ''; }
            }

            function rememberBuffer(buffer, url, contentType, status, contentRange) {
                try {
                    if (!(buffer instanceof ArrayBuffer)) return;
                    var safeUrl = safeNetworkSource(url);
                    if (!safeUrl) return;
                    networkBufferSources.set(buffer, {
                        url: safeUrl,
                        contentType: String(contentType || '').split(';')[0].trim().toLowerCase(),
                        status: Number(status || 0),
                        contentRange: String(contentRange || '')
                    });
                } catch (e) {}
            }

            function rememberBlob(blob, url, contentType, status, contentRange) {
                try {
                    if (!(blob instanceof Blob)) return;
                    var safeUrl = safeNetworkSource(url);
                    if (!safeUrl) return;
                    networkBlobSources.set(blob, {
                        url: safeUrl,
                        contentType: String(contentType || '').split(';')[0].trim().toLowerCase(),
                        status: Number(status || 0),
                        contentRange: String(contentRange || '')
                    });
                } catch (e) {}
            }

            // Response.arrayBuffer() preserves the exact ArrayBuffer delivered to the player.
            if (window.Response && Response.prototype.arrayBuffer && !window.__salviaResponseArrayBufferHook) {
                window.__salviaResponseArrayBufferHook = true;
                var originalResponseArrayBuffer = Response.prototype.arrayBuffer;
                Response.prototype.arrayBuffer = function() {
                    var response = this;
                    return originalResponseArrayBuffer.apply(this, arguments).then(function(buffer) {
                        rememberBuffer(
                            buffer,
                            response.url,
                            response.headers && response.headers.get ? response.headers.get('content-type') : '',
                            response.status,
                            response.headers && response.headers.get ? response.headers.get('content-range') : ''
                        );
                        return buffer;
                    });
                };
            }

            if (window.Response && Response.prototype.blob && !window.__salviaResponseBlobHook) {
                window.__salviaResponseBlobHook = true;
                var originalResponseBlob = Response.prototype.blob;
                Response.prototype.blob = function() {
                    var response = this;
                    return originalResponseBlob.apply(this, arguments).then(function(blob) {
                        rememberBlob(
                            blob,
                            response.url,
                            response.headers && response.headers.get ? response.headers.get('content-type') : '',
                            response.status,
                            response.headers && response.headers.get ? response.headers.get('content-range') : ''
                        );
                        return blob;
                    });
                };
            }

            if (window.Blob && Blob.prototype.arrayBuffer && !window.__salviaBlobArrayBufferHook) {
                window.__salviaBlobArrayBufferHook = true;
                var originalBlobArrayBuffer = Blob.prototype.arrayBuffer;
                Blob.prototype.arrayBuffer = function() {
                    var blob = this;
                    return originalBlobArrayBuffer.apply(this, arguments).then(function(buffer) {
                        var source = networkBlobSources.get(blob);
                        if (source) rememberBuffer(buffer, source.url, source.contentType, source.status, source.contentRange);
                        return buffer;
                    });
                };
            }

            function reportTextUrls(text) {
                try {
                    if (!text || text.length > 500000 || !mediaBridge()) return;
                    var matches = text.match(urlRegex);
                    if (matches && matches.length > 0) {
                        var seen = {};
                        matches.slice(0, 12).forEach(function(u) {
                            var clean = u.replace(/\\u002F/g, '/').replace(/\\\//g, '/');
                            if (!seen[clean] && !adFilter.test(clean)) {
                                seen[clean] = true;
                                mediaBridge().onHookedUrl(clean, document.title || '');
                            }
                        });
                    }
                } catch(e) {}
            }

            if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function() {
                    var reqUrl = (typeof arguments[0] === 'string') ? arguments[0] : (arguments[0] && arguments[0].url) || '';
                    if (reqUrl && /\.(m3u8|mpd|mp4|m4v|webm|m4a|mov|mkv|flv|3gp|ogv|mp3|aac|ogg|opus|wav|flac|weba)/i.test(reqUrl) && !adFilter.test(reqUrl) && mediaBridge()) {
                        mediaBridge().onHookedUrl(reqUrl, document.title || '');
                    }
                    return origFetch.apply(this, arguments).then(function(resp) {
                        try {
                            var ct = resp.headers && resp.headers.get ? (resp.headers.get('content-type') || '') : '';
                            var finalUrl = resp.url || '';
                            if ((/^video\//i.test(ct) || /^audio\//i.test(ct) || /mpegurl|dash\+xml/i.test(ct)) && mediaBridge() && finalUrl) {
                                mediaBridge().onHookedResource(finalUrl, document.title || '', ct);
                            }
                            if (ct.includes('json') || ct.includes('mpegurl') || ct.includes('dash')) {
                                resp.clone().text().then(reportTextUrls).catch(function(){});
                            }
                        } catch(e) {}
                        return resp;
                    });
                };
            }

            var origOpen = XMLHttpRequest.prototype.open;
            var origSend = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.open = function(method, url) {
                this.__salviaUrl = url;
                return origOpen.apply(this, arguments);
            };
            XMLHttpRequest.prototype.send = function() {
                var xhr = this;
                xhr.addEventListener('load', function() {
                    try {
                        var xhrType = xhr.getResponseHeader('content-type') || '';
                        var responseXhrUrl = xhr.responseURL || '';
                        var finalXhrUrl = responseXhrUrl || xhr.__salviaUrl || '';
                        if (xhr.responseType === 'arraybuffer' && xhr.response instanceof ArrayBuffer) {
                            rememberBuffer(xhr.response, responseXhrUrl, xhrType, xhr.status, xhr.getResponseHeader('content-range') || '');
                        } else if (xhr.responseType === 'blob' && xhr.response instanceof Blob) {
                            rememberBlob(xhr.response, responseXhrUrl, xhrType, xhr.status, xhr.getResponseHeader('content-range') || '');
                        }
                        if (finalXhrUrl && (/^video\//i.test(xhrType) || /^audio\//i.test(xhrType) || /mpegurl|dash\+xml/i.test(xhrType)) && !adFilter.test(finalXhrUrl) && mediaBridge()) {
                            mediaBridge().onHookedResource(finalXhrUrl, document.title || '', xhrType);
                        }
                        if (xhr.__salviaUrl && /\.(m3u8|mpd|mp4|m4v|webm|m4a|mov|mkv|flv|3gp|ogv|mp3|aac|ogg|opus|wav|flac|weba)/i.test(xhr.__salviaUrl) && !adFilter.test(xhr.__salviaUrl) && mediaBridge()) {
                            mediaBridge().onHookedUrl(xhr.__salviaUrl, document.title || '');
                        }
                        if (typeof xhr.responseText === 'string') {
                            reportTextUrls(xhr.responseText);
                        }
                    } catch(e) {}
                });
                return origSend.apply(this, arguments);
            };

            // Observe MSE metadata and attribute only the exact network-backed buffer object.
            // No bytes are inspected, copied, exported, or reconstructed. If the player transforms
            // data into a new allocation, provenance is intentionally lost rather than guessed.
            if (window.MediaSource && window.SourceBuffer && !window.__salviaMseHook) {
                window.__salviaMseHook = true;
                var originalAddSourceBuffer = MediaSource.prototype.addSourceBuffer;
                MediaSource.prototype.addSourceBuffer = function(mimeType) {
                    var buffer = originalAddSourceBuffer.apply(this, arguments);
                    try {
                        var originalAppend = buffer.appendBuffer;
                        buffer.appendBuffer = function(data) {
                            try {
                                var backingBuffer = data instanceof ArrayBuffer
                                    ? data
                                    : (ArrayBuffer.isView(data) ? data.buffer : null);
                                var source = backingBuffer ? networkBufferSources.get(backingBuffer) : null;
                                if (mediaBridge()) {
                                    mediaBridge().onMseBufferObserved(
                                        String(mimeType || ''),
                                        data && data.byteLength || 0,
                                        source ? source.url : '',
                                        source ? source.contentType : '',
                                        source ? source.status : 0,
                                        source ? source.contentRange : ''
                                    );
                                }
                            } catch (e) {}
                            return originalAppend.apply(this, arguments);
                        };
                    } catch (e) {}
                    return buffer;
                };
            }
        })();
        """.trimIndent()

    fun domSnifferScript(): String = DomSnifferScriptV2.script()
}
