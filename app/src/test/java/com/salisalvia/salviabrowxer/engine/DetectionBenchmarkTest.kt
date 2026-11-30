package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression benchmark for media detection.
 *
 * The upgrade plan requires detection quality never to regress: recall and precision on the
 * labelled corpus below must stay at or above 95%. The corpus intentionally contains the
 * negative cases that matter in the field (HLS/DASH segments, blob: and data: references,
 * ad/preroll URLs, non-media assets), because a sniffer that offers a segment or an advert as a
 * download is worse than one that misses an edge case.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DetectionBenchmarkTest {

    private val engine = MediaSnifferEngine()

    private data class Case(val url: String, val expected: Boolean)

    private val candidates = listOf(
        Case("https://cdn.example.com/videos/movie.mp4", true),
        Case("https://cdn.example.com/videos/movie.mp4?token=abc123", true),
        Case("https://example.com/live/master.m3u8", true),
        Case("https://example.com/live/playlist.m3u8?x=1", true),
        Case("https://example.com/stream/manifest.mpd", true),
        Case("https://example.com/audio/song.mp3", true),
        Case("https://example.com/audio/song.m4a", true),
        Case("https://example.com/clip.webm", true),
        Case("https://example.com/movie.mov", true),
        Case("https://example.com/x/stream.ism/manifest", true),
        Case("https://example.com/media?type=video%2Fmp4", true),
        Case("https://example.com/media?mime=video/mp4", true),
        Case("https://rr3---sn-abc.googlevideo.com/videoplayback?id=1", false),
        Case("https://example.com/index.html", false),
        Case("https://example.com/style.css", false),
        Case("https://example.com/app.js", false),
        Case("https://example.com/logo.png", false),
        Case("https://example.com/photo.jpg", false),
        Case("https://example.com/doc.pdf", false),
        Case("https://example.com/segments/00001.ts", false),
        Case("https://example.com/segments/00002.m4s", false),
        Case("blob:https://example.com/1234-5678", false),
        Case("data:video/mp4;base64,AAAA", false),
        Case("javascript:alert(1)", false),
        Case("https://example.com/download?id=42", false),
        Case("https://ads.doubleclick.net/video/ad.mp4", false),
        Case("https://example.com/preroll/intro.mp4", false),
        Case("ftp://example.com/file.mp4", false),
        Case("", false),
    )

    private data class PlatformCase(val page: String, val media: String, val expected: String)

    private val platforms = listOf(
        PlatformCase("https://www.youtube.com/watch?v=abc", "https://rr1.googlevideo.com/videoplayback", "youtube"),
        PlatformCase("https://youtu.be/abc", "https://example.com/a.mp4", "youtube"),
        PlatformCase("https://www.aparat.com/v/xyz", "https://example.com/a.mp4", "aparat"),
        PlatformCase("https://m.aparat.com/v/xyz", "https://example.com/a.mp4", "aparat"),
        PlatformCase("https://vimeo.com/123", "https://example.com/a.mp4", "vimeo"),
        PlatformCase("https://www.dailymotion.com/video/x1", "https://example.com/a.mp4", "dailymotion"),
        PlatformCase("https://www.reddit.com/r/a", "https://example.com/a.mp4", "reddit"),
        PlatformCase("https://www.twitch.tv/a", "https://example.com/a.mp4", "twitch"),
        PlatformCase("https://www.instagram.com/p/1", "https://example.com/a.mp4", "instagram"),
        PlatformCase("https://www.tiktok.com/@a/video/1", "https://example.com/a.mp4", "tiktok"),
        PlatformCase("https://x.com/a/status/1", "https://example.com/a.mp4", "twitter"),
        PlatformCase("https://example.com/page", "https://example.com/a.mp4", "web"),
        // Look-alike hosts must not be attributed to a platform.
        PlatformCase("https://evil-aparat.com/v/1", "https://example.com/a.mp4", "web"),
        PlatformCase("https://notyoutube.com/watch", "https://example.com/a.mp4", "web"),
    )

    @Test
    fun `candidate recall stays at or above 95 percent`() {
        val positives = candidates.filter { it.expected }
        val hits = positives.count { engine.isCandidateMediaUrl(it.url) }
        val recall = hits.toDouble() / positives.size
        println("detection recall: $hits/${positives.size} = ${"%.3f".format(recall)}")
        assertTrue("recall regressed: $recall", recall >= 0.95)
    }

    @Test
    fun `candidate precision stays at or above 95 percent`() {
        val negatives = candidates.filterNot { it.expected }
        val falsePositives = negatives.filter { engine.isCandidateMediaUrl(it.url) }
        val precision = (negatives.size - falsePositives.size).toDouble() / negatives.size
        println("detection precision: ${negatives.size - falsePositives.size}/${negatives.size} = ${"%.3f".format(precision)}")
        assertTrue(
            "false positives: ${falsePositives.map { it.url }}",
            precision >= 0.95,
        )
    }

    @Test
    fun `platform attribution is at or above 95 percent`() {
        val wrong = platforms.filter {
            MediaPlatformDetector.detect(it.page, it.media).id != it.expected
        }
        val accuracy = (platforms.size - wrong.size).toDouble() / platforms.size
        println("platform accuracy: ${platforms.size - wrong.size}/${platforms.size} = ${"%.3f".format(accuracy)}")
        assertTrue("misattributed: ${wrong.map { it.page }}", accuracy >= 0.95)
    }

    @Test
    fun `corpus evaluation stays fast enough for per-request use`() {
        // Warm up once so the measurement is not dominated by class loading.
        candidates.forEach { engine.isCandidateMediaUrl(it.url) }

        val iterations = 200
        val startedAt = System.nanoTime()
        repeat(iterations) { candidates.forEach { engine.isCandidateMediaUrl(it.url) } }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000.0
        val perUrlMicros = elapsedMs * 1000.0 / (iterations * candidates.size)
        println("candidate check: ${"%.1f".format(perUrlMicros)} µs/url ($elapsedMs ms total)")
        assertTrue("candidate check too slow: $perUrlMicros µs/url", perUrlMicros < 2_000.0)
    }

    @Test
    fun `every corpus entry is evaluated deterministically`() {
        val first = candidates.map { engine.isCandidateMediaUrl(it.url) }
        val second = candidates.map { engine.isCandidateMediaUrl(it.url) }
        assertEquals(first, second)
    }
}
