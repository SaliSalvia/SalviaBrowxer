package com.salisalvia.salviabrowxer.ui

import java.util.UUID

internal object MediaSourceUrlPolicy {
    fun isVerifiedHttpUrl(value: String): Boolean {
        val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return false
        return uri.scheme?.lowercase() in setOf("http", "https") &&
            !uri.host.isNullOrBlank()
    }
}

data class MediaQualityOption(
    val id: String = UUID.randomUUID().toString(),
    val label: String, // e.g. "1080p Full HD", "720p HD", "480p", "Audio Only (M4A)"
    val resolutionHeight: Int, // 1080, 720, 480, 360, 0 for audio
    val resolutionWidth: Int = 0, // Source frame width when the extractor reports it
    val url: String,
    val audioUrl: String = "", // Optional separate audio stream URL (HLS/DASH) for muxing into MP4
    val format: String, // "MP4", "HLS", "DASH", "WEBM", "M4A", "MP3"
    val mimeType: String,
    val sizeBytes: Long = -1L,
    val bandwidthBps: Long = 0L,
    val isHls: Boolean = false,
    val isDash: Boolean = false,
    val manifestRepresentationId: String = "",
    val manifestAudioRepresentationId: String = "",
) {
    val isVerifiedDownloadSource: Boolean
        get() =
            MediaSourceUrlPolicy.isVerifiedHttpUrl(url) &&
                (audioUrl.isBlank() || MediaSourceUrlPolicy.isVerifiedHttpUrl(audioUrl))
}

enum class MediaDetectionSource {
    NETWORK_HOOK,
    HTML5_ELEMENT,
    JSON_LD,
    OPEN_GRAPH,
    MSE_REFERENCE,
    PLATFORM_EXTRACTOR,
    UNKNOWN,
}

enum class MediaCaptureStatus {
    DOWNLOADABLE,
    BLOB_OR_MSE_REFERENCE_ONLY,
    LIVE_MEDIA_STREAM_REFERENCE_ONLY,
}

data class DetectedMedia(
    val id: String,
    val title: String,
    val sourcePageUrl: String,
    val primaryUrl: String,
    val thumbnailUrl: String = "",
    val durationSeconds: Double = 0.0,
    val width: Int = 0,
    val height: Int = 0,
    val domAreaPx: Long = 0L,
    val priorityScore: Int = 0,
    val isMainVideo: Boolean = false,
    val isAudioOnly: Boolean = false,
    val qualities: List<MediaQualityOption> = emptyList(),
    val detectionSource: MediaDetectionSource = MediaDetectionSource.UNKNOWN,
    val captureStatus: MediaCaptureStatus = MediaCaptureStatus.DOWNLOADABLE,
    val confidenceScore: Int = 50,
    val platformLabel: String = "Web",
    val mimeType: String = "",
    val detectedAt: Long = System.currentTimeMillis(),
    /**
     * InShot-parity playback evidence (see [DomSnifferScriptV2] in the engine package).
     * The element the user is actively watching outranks every static size/quality signal,
     * which is how the reference engine picks the page's main video.
     */
    val isPlaying: Boolean = false,
    /** Total seconds of this element the user has actually watched so far. */
    val playedSeconds: Double = 0.0,
    /** A muted playing element is usually an autoplay preview, not the main video. */
    val isMuted: Boolean = false,
    /** Fraction (0..1) of the element currently visible inside the viewport. */
    val viewportIntersectionRatio: Double = 0.0,
    /** Distance in px from the element center to the viewport center (0 = dead center). */
    val viewportCenterOffsetPx: Long = 0L,
    /** Shared identifier for slides belonging to the same visible multi-media post/carousel. */
    val carouselGroupId: String = "",
    /** True for the currently active carousel slide or any standalone media item. */
    val isActiveSlide: Boolean = true,
    /** True for multi-photo carousel images offered via the visible post sheet. */
    val isImage: Boolean = false,
    /** 0-based slide position within a carousel post for clean Download-All naming. */
    val slideIndex: Int = 0,
) {
    val downloadableQualities: List<MediaQualityOption>
        get() =
            if (captureStatus != MediaCaptureStatus.DOWNLOADABLE) {
                emptyList()
            } else {
                qualities.filter { quality -> quality.isVerifiedDownloadSource }
            }

    val isDownloadable: Boolean
        get() = downloadableQualities.isNotEmpty()

    /** Strong "the user is watching THIS one" evidence: unmuted, playing, in the viewport. */
    val isActivelyWatched: Boolean
        get() =
            isPlaying &&
                !isMuted &&
                !isAudioOnly &&
                !isImage &&
                viewportIntersectionRatio > 0.0
}

/**
 * InShot-style viewport selection displayed inside the Media Quality & Download sheet:
 * shows ONLY [primary] (the single visible/active video or carousel slide), while exposing
 * [carouselItems] (> 1 item) exclusively to power the "Download All" button for that post.
 */
data class VisibleMediaSelection(
    val primary: DetectedMedia? = null,
    val carouselItems: List<DetectedMedia> = emptyList(),
) {
    val hasDownloadAll: Boolean
        get() = carouselItems.size > 1 && carouselItems.all { it.isDownloadable }
}

data class ConsoleLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val level: String, // "LOG", "WARN", "ERROR", "INFO", "EVAL"
    val message: String,
    val source: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class NetworkRequestEntry(
    val id: String = UUID.randomUUID().toString(),
    val method: String,
    val url: String,
    val resourceType: String, // "DOC", "XHR", "SCRIPT", "MEDIA", "IMG", "CSS", "OTHER"
    val isBlocked: Boolean = false,
    val blockReason: String = "",
    val isMediaDetected: Boolean = false,
    val headersSummary: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class DomInspectionSnapshot(
    val url: String = "",
    val title: String = "",
    val htmlSource: String = "",
    val metaTags: List<Pair<String, String>> = emptyList(),
    val cookies: String = "",
    val localStorageJson: String = "{}",
    val sessionStorageJson: String = "{}",
    val userAgent: String = "",
    val viewport: String = "",
)

data class PageLoadError(
    val url: String,
    val description: String,
    val isRendererCrash: Boolean = false,
)

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = "",
    val isStartPage: Boolean = true,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecureHttps: Boolean = true,
    val isHibernated: Boolean = false,
    val isPinned: Boolean = false,
    val tabGroupId: String? = null,
    val blockedAdsCount: Int = 0,
    val blockedTrackersCount: Int = 0,
    val detectedMedia: List<DetectedMedia> = emptyList(),
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val networkRequests: List<NetworkRequestEntry> = emptyList(),
    val domSnapshot: DomInspectionSnapshot = DomInspectionSnapshot(),
    /** Main-frame load failure or renderer crash shown as a browser error page. */
    val loadError: PageLoadError? = null,
    val isReaderMode: Boolean = false,
) {
    val hasMainMedia: Boolean
        get() = detectedMedia.isNotEmpty()

    /** Private tabs never write bookmarks; the ViewModel refuses the action. */
    val canBookmark: Boolean
        get() = !isIncognito

    /** Private tabs never record history; page loads in incognito are not persisted. */
    val canRecordHistory: Boolean
        get() = !isIncognito

    val totalBlockedOnTab: Int
        get() = blockedAdsCount + blockedTrackersCount
}

enum class DevToolsTab(
    val label: String,
) {
    CONSOLE("Console"),
    NETWORK("Network"),
    DOM("DOM & HTML"),
    STORAGE("Storage"),
}

enum class ActiveSheet {
    NONE,
    TABS,
    MEDIA_DOWNLOADER,
    EXTENSIONS,
    DEVTOOLS,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SETTINGS,
    SITE_INFO,
    FIND_IN_PAGE,
    PASSWORDS,
    READING_LIST,
}

data class FindInPageState(
    val query: String = "",
    val activeMatchOrdinal: Int = 0,
    val totalMatches: Int = 0,
    val caseSensitive: Boolean = false,
)

data class SslCertSummary(
    val issuedTo: String = "",
    val issuedBy: String = "",
    val validFrom: String = "",
    val validTo: String = "",
    val isTrusted: Boolean = false,
)

