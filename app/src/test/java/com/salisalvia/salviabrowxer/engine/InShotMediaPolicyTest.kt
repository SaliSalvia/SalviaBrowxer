package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.DetectedMedia
import com.salisalvia.salviabrowxer.ui.MediaCaptureStatus
import com.salisalvia.salviabrowxer.ui.MediaDetectionSource
import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InShotMediaPolicyTest {
    private val sniffer = MediaSnifferEngine()

    @Test
    fun `audio detection is strictly limited to SoundCloud Spotify and Suno`() {
        assertTrue(MediaPlatformDetector.isAudioDetectionAllowed("https://soundcloud.com/artist/track"))
        assertTrue(MediaPlatformDetector.isAudioDetectionAllowed("https://open.spotify.com/track/123"))
        assertTrue(MediaPlatformDetector.isAudioDetectionAllowed("https://suno.com/song/abc"))
        assertTrue(MediaPlatformDetector.isAudioDetectionAllowed("https://suno.ai/song/abc"))

        assertFalse(MediaPlatformDetector.isAudioDetectionAllowed("https://www.youtube.com/watch?v=123"))
        assertFalse(MediaPlatformDetector.isAudioDetectionAllowed("https://x.com/home"))
        assertFalse(MediaPlatformDetector.isAudioDetectionAllowed("https://www.reddit.com/r/all"))
        assertFalse(MediaPlatformDetector.isAudioDetectionAllowed("https://example.com/audio.mp3"))
        assertFalse(MediaPlatformDetector.isAudioDetectionAllowed("https://spotify.com.attacker.example/track"))
    }

    @Test
    fun `DOM parser drops standalone audio outside allowed music platforms`() {
        val payload =
            """
            [
              {
                "src": "https://cdn.example.com/bg.mp3",
                "sources": [{"url": "https://cdn.example.com/bg.mp3", "height": 0}],
                "source": "HTML5_ELEMENT",
                "visible": true,
                "isAudio": true,
                "title": "Background Sound"
              }
            ]
            """.trimIndent()

        assertTrue(sniffer.parseDomMediaPayload(payload, "https://example.com/post", "Post").isEmpty())
        val allowed = sniffer.parseDomMediaPayload(payload, "https://suno.com/song/xyz", "My Suno Track")
        assertEquals(1, allowed.size)
        assertTrue(allowed.single().isAudioOnly)
    }

    @Test
    fun `scrolling from video A to video B drops video A completely from sheet selection`() {
        val videoA =
            DetectedMedia(
                id = "a",
                title = "First X Video",
                sourcePageUrl = "https://x.com/home",
                primaryUrl = "https://video.twimg.com/a.mp4",
                isPlaying = true,
                viewportIntersectionRatio = 0.9,
                viewportCenterOffsetPx = 20L,
                detectionSource = MediaDetectionSource.HTML5_ELEMENT,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = "720p (MP4)",
                            resolutionHeight = 720,
                            url = "https://video.twimg.com/a.mp4",
                            format = "MP4",
                            mimeType = "video/mp4",
                        ),
                    ),
            )
        val videoB =
            DetectedMedia(
                id = "b",
                title = "Second X Video",
                sourcePageUrl = "https://x.com/home",
                primaryUrl = "https://video.twimg.com/b.mp4",
                isPlaying = true,
                viewportIntersectionRatio = 0.95,
                viewportCenterOffsetPx = 10L,
                detectionSource = MediaDetectionSource.HTML5_ELEMENT,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = "1080p (MP4)",
                            resolutionHeight = 1080,
                            url = "https://video.twimg.com/b.mp4",
                            format = "MP4",
                            mimeType = "video/mp4",
                        ),
                    ),
            )

        // Initially video A is visible.
        val state1 = sniffer.reconcileDomViewportSnapshot(emptyList(), listOf(videoA), "https://x.com/home")
        assertEquals("a", sniffer.selectVisibleMediaForSheet(state1, "https://x.com/home").primary?.id)

        // User scrolls down to video B (video A no longer appears in DOM viewport scan).
        val state2 = sniffer.reconcileDomViewportSnapshot(state1, listOf(videoB), "https://x.com/home")
        val afterScrollSelection = sniffer.selectVisibleMediaForSheet(state2, "https://x.com/home")
        assertEquals("b", afterScrollSelection.primary?.id)
        assertFalse(state2.first { it.id == "a" }.isPlaying)
        assertEquals(0.0, state2.first { it.id == "a" }.viewportIntersectionRatio, 0.0001)

        // User scrolls into text gap with no visible media.
        val state3 = sniffer.reconcileDomViewportSnapshot(state2, emptyList(), "https://x.com/home")
        assertNull(sniffer.selectVisibleMediaForSheet(state3, "https://x.com/home").primary)
    }

    @Test
    fun `video sheet selection strips separate audio-only qualities`() {
        val video =
            DetectedMedia(
                id = "v1",
                title = "Tech Review",
                sourcePageUrl = "https://example.com/watch",
                primaryUrl = "https://cdn.example.com/master.m3u8",
                detectionSource = MediaDetectionSource.NETWORK_HOOK,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = "1080p Full HD (MP4)",
                            resolutionHeight = 1080,
                            url = "https://cdn.example.com/1080.m3u8",
                            format = "HLS",
                            mimeType = "video/mp4",
                            isHls = true,
                        ),
                        MediaQualityOption(
                            label = "Audio Only (M4A)",
                            resolutionHeight = 0,
                            url = "https://cdn.example.com/audio.m3u8",
                            format = "M4A",
                            mimeType = "audio/mp4",
                            isHls = true,
                        ),
                    ),
            )
        val selection = sniffer.selectVisibleMediaForSheet(listOf(video), "https://example.com/watch")
        val primary = requireNotNull(selection.primary)
        assertEquals(1, primary.qualities.size)
        assertEquals(1080, primary.qualities.single().resolutionHeight)
    }

    @Test
    fun `carousel post shows only active slide as primary while exposing Download All`() {
        val slide1 =
            DetectedMedia(
                id = "s1",
                title = "Sunset Gallery",
                sourcePageUrl = "https://www.instagram.com/p/abc/",
                primaryUrl = "https://cdninstagram.com/1.jpg",
                carouselGroupId = "post_0_Sunset",
                isActiveSlide = false,
                isImage = true,
                slideIndex = 0,
                viewportIntersectionRatio = 0.0,
                detectionSource = MediaDetectionSource.HTML5_ELEMENT,
                captureStatus = MediaCaptureStatus.DOWNLOADABLE,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = "Original Photo (JPG)",
                            resolutionHeight = 1080,
                            url = "https://cdninstagram.com/1.jpg",
                            format = "JPG",
                            mimeType = "image/jpeg",
                        ),
                    ),
            )
        val slide2 =
            slide1.copy(
                id = "s2",
                primaryUrl = "https://cdninstagram.com/2.jpg",
                isActiveSlide = true,
                slideIndex = 1,
                viewportIntersectionRatio = 0.95,
                qualities =
                    listOf(
                        MediaQualityOption(
                            label = "Original Photo (JPG)",
                            resolutionHeight = 1080,
                            url = "https://cdninstagram.com/2.jpg",
                            format = "JPG",
                            mimeType = "image/jpeg",
                        ),
                    ),
            )

        val selection = sniffer.selectVisibleMediaForSheet(listOf(slide1, slide2), "https://www.instagram.com/p/abc/")
        assertEquals("s2", selection.primary?.id)
        assertTrue(selection.hasDownloadAll)
        assertEquals(listOf("s1", "s2"), selection.carouselItems.map { it.id })
    }

    @Test
    fun `buildTitleWithQuality produces clean original title plus quality without duplicates`() {
        assertEquals(
            "My Awesome Video_1080p",
            DownloadFilePolicy.buildTitleWithQuality(
                rawTitle = "My Awesome Video",
                qualityLabel = "1080p Full HD (MP4)",
                resolutionHeight = 1080,
                format = "MP4",
            ),
        )
        assertEquals(
            "ویدیوی اصلی_720p",
            DownloadFilePolicy.buildTitleWithQuality(
                rawTitle = "ویدیوی اصلی",
                qualityLabel = "720p HD",
                resolutionHeight = 720,
                format = "MP4",
            ),
        )
        assertEquals(
            "Concert 1080p",
            DownloadFilePolicy.buildTitleWithQuality(
                rawTitle = "Concert 1080p",
                qualityLabel = "1080p Full HD",
                resolutionHeight = 1080,
                format = "MP4",
            ),
        )
        assertEquals(
            "Gallery Post_2_1080p",
            DownloadFilePolicy.buildTitleWithQuality(
                rawTitle = "Gallery Post",
                qualityLabel = "Original Photo (JPG)",
                resolutionHeight = 1080,
                format = "JPG",
                isImage = true,
                slideNumber = 2,
            ),
        )
        assertEquals(
            "Synth Song_MP3",
            DownloadFilePolicy.buildTitleWithQuality(
                rawTitle = "Synth Song",
                qualityLabel = "Audio (MP3)",
                resolutionHeight = 0,
                format = "MP3",
                isAudio = true,
            ),
        )
    }
}
