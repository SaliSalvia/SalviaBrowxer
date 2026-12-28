package com.salisalvia.salviabrowxer.engine

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Unit tests for music-site extraction and audio detection. Network fetching is mocked by the callback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicExtractionTest {
    private companion object {
        const val PROGRESSIVE_URL =
            "https://api-v2.soundcloud.com/media/soundcloud:tracks:1/abc/stream/progressive" +
                "?client_id=abcdefabcdefabcdefabcdefabcdef12"
    }

    @Test
    fun `bandcamp track page yields an audio-only mp3 stream`() =
        runTest {
            val html =
                """
                <html><head>
                <meta property="og:title" content="Track One by Artist" />
                <meta property="og:image" content="https://f4.bcbits.com/img/a.jpg" />
                </head><body>
                <script type="text/javascript" data-tralbum="{&quot;trackinfo&quot;:[{&quot;title&quot;:&quot;Track One&quot;,&quot;file&quot;:{&quot;mp3-128&quot;:&quot;https://p4.bcbits.com/download/track?enc=abc&quot;}}]}"></script>
                </body></html>
                """.trimIndent()

            val extraction = PlatformMediaExtractors.extract("https://artist.bandcamp.com/track/track-one") { html }

            assertNotNull(extraction)
            assertEquals("https://p4.bcbits.com/download/track?enc=abc", extraction!!.primaryUrl)
            assertTrue(extraction.isAudioOnly)
            assertEquals("audio/mpeg", extraction.qualities.first().mimeType)
            assertEquals("Track One (MP3)", extraction.qualities.first().label)
            assertTrue(PlatformMediaExtractors.isSupported("https://artist.bandcamp.com/album/demo"))
        }

    @Test
    fun `soundcloud hydration resolves a progressive stream with the public client id`() =
        runTest {
            val html =
                """
                <html><head>
                <meta property="og:title" content="Deep Track" />
                <meta property="og:image" content="https://i1.sndcdn.com/artworks.jpg" />
                </head><body>
                <script src="https://a-v2.sndcdn.com/assets/0-abc.js"></script>
                <script>window.__sc_hydration = [{"hydratable":"sound","data":{"title":"Deep Track","duration":125000,"media":{"transcodings":[{"url":"https://api-v2.soundcloud.com/media/soundcloud:tracks:1/abc/stream/progressive","format":{"protocol":"progressive","mime_type":"audio/mpeg"}}]}}}];</script>
                </body></html>
                """.trimIndent()
            val responses =
                mapOf(
                    "https://a-v2.sndcdn.com/assets/0-abc.js" to "client_id:\"abcdefabcdefabcdefabcdefabcdef12\"",
                    PROGRESSIVE_URL to
                        "{\"url\":\"https://cf-media.sndcdn.com/xyz.mp3?Policy=1\"}",
                )

            val extraction =
                PlatformMediaExtractors.extract("https://soundcloud.com/artist/deep-track") { url ->
                    responses[url] ?: html
                }

            assertNotNull(extraction)
            assertEquals("https://cf-media.sndcdn.com/xyz.mp3?Policy=1", extraction!!.primaryUrl)
            assertTrue(extraction.isAudioOnly)
            assertEquals("Deep Track", extraction.title)
        }

    @Test
    fun `generic page detects music from open graph and inline audio links`() =
        runTest {
            val html =
                """
                <html><head>
                <meta property="og:title" content="Lofi Mix" />
                <meta property="og:audio" content="https://cdn.example.com/mix.mp3" />
                </head><body>
                <a href="https://cdn.example.com/loop.flac">flac</a>
                </body></html>
                """.trimIndent()

            val extraction = PlatformMediaExtractors.parseGenericPage(html, "https://example.com/music")

            assertNotNull(extraction)
            val urls = extraction!!.qualities.map { it.url }
            assertTrue(urls.contains("https://cdn.example.com/mix.mp3"))
            assertTrue(urls.contains("https://cdn.example.com/loop.flac"))
            assertTrue(extraction.isAudioOnly)
            assertEquals("Lofi Mix", extraction.title)
            assertEquals("audio/flac", extraction.qualities.first { it.url.endsWith(".flac") }.mimeType)
        }

    @Test
    fun `extended audio containers are candidates and map to honest mime types`() {
        val engine = MediaSnifferEngine()
        assertTrue(engine.isCandidateMediaUrl("https://cdn.example.com/song.mka"))
        assertTrue(engine.isCandidateMediaUrl("https://cdn.example.com/song.opus"))
        assertTrue(engine.isCandidateMediaUrl("https://cdn.example.com/song.m4b"))
        assertEquals("audio/ogg", MediaSnifferEngine.audioMimeTypeForUrl("https://cdn.example.com/song.opus"))
        assertEquals("audio/mp4", MediaSnifferEngine.audioMimeTypeForUrl("https://cdn.example.com/song.m4a"))
    }
}
