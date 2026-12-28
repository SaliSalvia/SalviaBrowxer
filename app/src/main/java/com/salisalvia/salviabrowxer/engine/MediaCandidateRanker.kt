package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.DetectedMedia
import com.salisalvia.salviabrowxer.ui.MediaCaptureStatus
import com.salisalvia.salviabrowxer.ui.MediaDetectionSource

/**
 * Evidence-based ordering for media candidates — InShot/XDownloader parity (v2).
 *
 * v1 ordered candidates by static evidence only (DOM area, duration, resolution, quality
 * count). On real pages the largest static element is frequently a hero banner, an
 * autoplay preview, or a related-video card, so the "main video" was regularly wrong.
 * The reference engine (XDownloader 2.6.8, decompiled) instead anchors on what the user
 * is actually watching: the playing element becomes the primary candidate the moment it
 * starts, then viewport proximity breaks ties.
 *
 * Ordering (Role.order):
 *  1. PLAYING      — a downloadable, non-audio element that is actively playing right now.
 *                    Unmuted playing beats muted (autoplay preview) via the score, and
 *                    watched-seconds plus viewport proximity break remaining ties.
 *  2. MAIN        — the previous strong static evidence (structured metadata, verified
 *                    platform extractor hit, multi-quality manifest, dominant DOM size).
 *  3. SECONDARY / SUGGESTED / AUDIO / REFERENCE_ONLY / AD — unchanged v1 semantics.
 *
 * This remains an additive ranking layer: no URL resolution, no downloads, no claims that
 * blob:/MSE references are capturable. Existing priorityScore and metadata still decide
 * inside each role.
 */
internal object MediaCandidateRanker {
    internal enum class Role(
        val order: Int,
    ) {
        PLAYING(-1),
        MAIN(0),
        SECONDARY(1),
        SUGGESTED(2),
        AUDIO(3),
        REFERENCE_ONLY(4),
        AD(5),
    }

    internal data class RankedCandidate(
        val media: DetectedMedia,
        val role: Role,
        val score: Int,
    )

    private val adMarkers =
        listOf(
            "doubleclick",
            "googlesyndication",
            "imasdk",
            "adserver",
            "vast",
            "vmap",
            "preroll",
            "pre-roll",
            "midroll",
            "mid-roll",
            "bumper",
            "companion",
            "ad-break",
            "ad_break",
            "sponsored",
            "advertisement",
        )

    private val suggestedUrlMarkers =
        listOf(
            "related",
            "recommend",
            "upnext",
            "up-next",
            "sidebar",
            "thumb_video",
            "preview_clip",
            "hover_preview",
        )

    fun rankCandidates(items: List<DetectedMedia>): List<RankedCandidate> =
        items
            .map { media ->
                RankedCandidate(
                    media = media,
                    role = classify(media),
                    score = calculateScore(media),
                )
            }.sortedWith(
                compareBy<RankedCandidate> { it.role.order }
                    .thenByDescending { it.score }
                    .thenByDescending { it.media.domAreaPx }
                    .thenByDescending { it.media.durationSeconds }
                    .thenByDescending { it.media.height }
                    .thenBy { it.media.id },
            )

    fun prioritize(items: List<DetectedMedia>): List<DetectedMedia> =
        rankCandidates(items).mapIndexed { index, ranked ->
            ranked.media.copy(
                isMainVideo =
                    index == 0 &&
                        ranked.media.isDownloadable &&
                        !ranked.media.isAudioOnly &&
                        ranked.role != Role.AD &&
                        ranked.role != Role.REFERENCE_ONLY,
            )
        }

    private fun classify(media: DetectedMedia): Role {
        if (looksLikeAd(media)) return Role.AD
        if (media.captureStatus != MediaCaptureStatus.DOWNLOADABLE) return Role.REFERENCE_ONLY
        // The InShot rule: whatever the user is actively watching IS the main video.
        // Muted autoplay previews still land here but score below unmuted players.
        if (media.isPlaying && !media.isAudioOnly && media.isDownloadable) return Role.PLAYING
        if (media.isAudioOnly) return Role.AUDIO
        if (looksLikeSuggested(media)) return Role.SUGGESTED

        val strongDomEvidence =
            media.detectionSource in
                setOf(
                    MediaDetectionSource.HTML5_ELEMENT,
                    MediaDetectionSource.MSE_REFERENCE,
                ) &&
                media.isDownloadable &&
                (
                    media.domAreaPx >= 40_000L ||
                        media.durationSeconds >= 20.0 ||
                        (media.width >= 640 && media.height >= 360)
                )
        val structuredMetadataEvidence =
            media.detectionSource in
                setOf(
                    MediaDetectionSource.JSON_LD,
                    MediaDetectionSource.OPEN_GRAPH,
                )
        val networkEvidence =
            media.detectionSource == MediaDetectionSource.NETWORK_HOOK &&
                media.priorityScore >= 85
        // Platform extractors only emit verified public media from a supported post page, so a
        // high-confidence hit is first-class main-video evidence (not a secondary candidate).
        val platformEvidence =
            media.detectionSource == MediaDetectionSource.PLATFORM_EXTRACTOR &&
                media.isDownloadable &&
                media.confidenceScore >= 74
        val manifestEvidence =
            media.qualities.size > 1 &&
                media.qualities.any { it.isHls || it.isDash }
        val legacyEvidence =
            media.detectionSource == MediaDetectionSource.UNKNOWN &&
                media.isMainVideo

        return if (
            strongDomEvidence ||
            structuredMetadataEvidence ||
            networkEvidence ||
            platformEvidence ||
            manifestEvidence ||
            legacyEvidence
        ) {
            Role.MAIN
        } else {
            Role.SECONDARY
        }
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod", "MagicNumber")
    private fun calculateScore(media: DetectedMedia): Int {
        val domAreaBonus = (media.domAreaPx / 10_000L).coerceIn(0L, 30L).toInt()
        val durationBonus =
            when {
                media.durationSeconds >= 180.0 -> 24
                media.durationSeconds >= 60.0 -> 18
                media.durationSeconds >= 20.0 -> 10
                media.durationSeconds >= 12.0 -> 4
                else -> 0
            }
        val resolutionBonus = (media.height / 120).coerceIn(0, 18)
        val qualityBonus = (media.qualities.size.coerceAtMost(6) - 1).coerceAtLeast(0) * 4
        val confidenceBonus = (media.confidenceScore.coerceIn(0, 100) / 10)

        // --- Playback evidence (dominates every static signal, like the reference engine) ---
        val playingBonus =
            when {
                media.isPlaying && !media.isMuted -> 120

                media.isPlaying -> 70

                // muted autoplay preview: still relevant, below real playback
                else -> 0
            }
        val watchedBonus =
            when {
                media.playedSeconds >= 120.0 -> 30
                media.playedSeconds >= 30.0 -> 22
                media.playedSeconds >= 5.0 -> 12
                media.playedSeconds > 0.0 -> 5
                else -> 0
            }
        // --- Viewport evidence ---
        val viewportBonus =
            when {
                media.viewportIntersectionRatio >= 0.75 -> 40
                media.viewportIntersectionRatio >= 0.4 -> 26
                media.viewportIntersectionRatio >= 0.15 -> 12
                else -> 0
            }
        // A hero player sits near the viewport center; related cards sit at the edges.
        val centerProximityBonus =
            when {
                media.viewportCenterOffsetPx in 0L..300L -> 14
                media.viewportCenterOffsetPx in 301L..800L -> 6
                else -> 0
            }

        return media.priorityScore + domAreaBonus + durationBonus +
            resolutionBonus + qualityBonus + confidenceBonus +
            playingBonus + watchedBonus + viewportBonus + centerProximityBonus
    }

    private fun looksLikeAd(media: DetectedMedia): Boolean {
        val evidence = "${media.primaryUrl} ${media.title}".lowercase()
        return adMarkers.any(evidence::contains)
    }

    private fun looksLikeSuggested(media: DetectedMedia): Boolean {
        val url = media.primaryUrl.lowercase()
        if (suggestedUrlMarkers.any(url::contains)) return true

        val title = media.title.lowercase()
        return title.contains("related video") ||
            title.contains("recommended video") ||
            title.contains("preview clip") ||
            title.contains("sidebar video")
    }
}
