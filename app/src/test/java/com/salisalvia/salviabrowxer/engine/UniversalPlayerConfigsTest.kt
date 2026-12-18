package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit tests for the universal player-config / hydration-JSON parser. All inputs are
 * realistic page fragments modeled on the shapes jwplayer, Video.js, Flowplayer,
 * Kaltura and Next.js/Pinterest-style hydration payloads actually serve.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UniversalPlayerConfigsTest {
    @Test
    fun `quoted key value scan collects labelled media urls`() {
        val html =
            """
            <script>var player = { "src": "https://cdn.example.com/720.mp4", "type": "video/mp4" };</script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertEquals(listOf("https://cdn.example.com/720.mp4"), sources.map { it.url })
        assertFalse(sources.first().isHls)
        assertFalse(sources.first().isDash)
    }

    @Test
    fun `jwplayer setup sources and playlist are parsed with labels`() {
        val html =
            """
            <script>
            jwplayer("botr_abc").setup({
                "playlist": [{
                    "sources": [
                        { "file": "https://cdn.example.com/master.m3u8", "type": "application/vnd.apple.mpegurl" },
                        { "file": "https://cdn.example.com/720p.mp4", "label": "720p", "type": "video/mp4" },
                        { "file": "https://cdn.example.com/360p.mp4", "height": 360, "type": "video/mp4" }
                    ]
                }]
            });
            </script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)
        val urls = sources.map { it.url }

        assertTrue(urls.contains("https://cdn.example.com/master.m3u8"))
        assertTrue(urls.contains("https://cdn.example.com/720p.mp4"))
        assertTrue(urls.contains("https://cdn.example.com/360p.mp4"))
        assertEquals(720, sources.first { it.url.endsWith("720p.mp4") }.height)
        assertEquals(360, sources.first { it.url.endsWith("360p.mp4") }.height)
        assertTrue(sources.first { it.url.endsWith("master.m3u8") }.isHls)
    }

    @Test
    fun `videojs data-setup sources are parsed`() {
        val html =
            """
            <video class="video-js" data-setup='{"controls":true,"sources":[
                {"src":"https://media.example.com/1080.mp4","type":"video/mp4"},
                {"src":"https://media.example.com/index.m3u8","type":"application/x-mpegURL"}
            ]}'></video>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.any { it.url == "https://media.example.com/1080.mp4" })
        assertTrue(sources.any { it.url == "https://media.example.com/index.m3u8" && it.isHls })
    }

    @Test
    fun `flowplayer clip sources are parsed`() {
        val html =
            """
            <script>
            flowplayer("#player", {
                "clip": { "sources": [
                    { "src": "https://vod.example.com/480.mp4", "type": "video/mp4" }
                ] }
            });
            </script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.any { it.url == "https://vod.example.com/480.mp4" })
    }

    @Test
    fun `kaltura kwidget embed builds a public playmanifest url`() {
        val html =
            """
            <script>
            kWidget.embed({"wid": "_243342", "entry_id": "1_abc123xy", "uiconf_id": "12905712"});
            </script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertEquals(1, sources.size)
        assertEquals(
            "https://www.kaltura.com/p/243342/sp/24334200/playManifest/entryId/1_abc123xy/protocol/https/format/url/a.mp4",
            sources.first().url,
        )
    }

    @Test
    fun `kaltura video tag with partner id also builds the playmanifest url`() {
        val html =
            """
            <div id="kaltura_player"></div>
            <script>kWidget.embed({"targetId":"kaltura_player","wid":"_987654","entry_id":"0_xyz987"})</script>
            <video data-entry-id="1_direct_tag" data-partner-id="111222"></video>
            """.trimIndent()

        val urls = UniversalPlayerConfigs.extractSources(html).map { it.url }

        assertTrue(urls.any { it.endsWith("/entryId/1_direct_tag/protocol/https/format/url/a.mp4") })
        assertTrue(urls.any { it.endsWith("/entryId/0_xyz987/protocol/https/format/url/a.mp4") })
    }

    @Test
    fun `next data hydration json is walked for media urls with height hints`() {
        val nextData =
            """
            <script id="__NEXT_DATA__" type="application/json">
            {
              "props": {
                "pageProps": {
                  "video": {
                    "title": "Big Buck Bunny",
                    "sources": [
                      { "url": "https://video.example.com/bbb_1080.mp4", "height": 1080 },
                      { "url": "https://video.example.com/bbb_720.mp4", "height": 720 }
                    ],
                    "hlsUrl": "https://video.example.com/master.m3u8"
                  }
                }
              }
            }
            </script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(nextData)

        assertTrue(sources.any { it.url == "https://video.example.com/bbb_1080.mp4" && it.height == 1080 })
        assertTrue(sources.any { it.url == "https://video.example.com/bbb_720.mp4" && it.height == 720 })
        assertTrue(sources.any { it.url == "https://video.example.com/master.m3u8" && it.isHls })
    }

    @Test
    fun `relative urls are resolved against the page base url`() {
        val html = """<script>var cfg = {"file": "/stream/episode-04/master.m3u8"}</script>"""

        val sources = UniversalPlayerConfigs.extractSources(html, baseUrl = "https://www.example-shows.tv/watch/ep4")

        assertEquals(1, sources.size)
        assertEquals("https://www.example-shows.tv/stream/episode-04/master.m3u8", sources.first().url)
        assertTrue(sources.first().isHls)
    }

    @Test
    fun `protocol relative urls become https`() {
        val html = """{"src":"//cdn.example.com/clip.mp4"}"""

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertEquals(listOf("https://cdn.example.com/clip.mp4"), sources.map { it.url })
    }

    @Test
    fun `blob data and credential urls are rejected`() {
        assertNull(UniversalPlayerConfigs.sanitize("blob:https://example.com/1"))
        assertNull(UniversalPlayerConfigs.sanitize("data:video/mp4;base64,AAAA"))
        assertNull(UniversalPlayerConfigs.sanitize("https://user:pass@example.com/v.mp4"))
        assertNull(UniversalPlayerConfigs.sanitize("ftp://example.com/v.mp4"))
        assertNull(UniversalPlayerConfigs.sanitize(null))
        assertEquals("https://example.com/v.mp4", UniversalPlayerConfigs.sanitize(" https://example.com/v.mp4 "))

        val html = """{"src":"blob:https://example.com/x", "file":"https://ok.example.com/v.mp4"}"""
        val sources = UniversalPlayerConfigs.extractSources(html)
        assertEquals(listOf("https://ok.example.com/v.mp4"), sources.map { it.url })
    }

    @Test
    fun `non media urls are not promoted by the key scan`() {
        val html = """{"url":"https://example.com/page/about", "src":"https://example.com/track.js"}"""

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.isEmpty())
    }

    @Test
    fun `output is deduplicated and capped`() {
        val entries =
            (1..40).joinToString(", ") { index ->
                """"url": "https://cdn.example.com/clip_$index.mp4""""
            }
        val html = "<script>{$entries}</script>"

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.size <= 24)
        assertEquals(sources.size, sources.map { it.url }.distinct().size)
    }

    @Test
    fun `ad urls are not filtered here because verification happens downstream`() {
        // The universal layer is a discovery layer only; MIME/manifest probing downstream
        // stays the single verification gate. Nothing ad-like is promoted as "verified".
        val html = """{"src":"https://ads.example.com/vast/preroll.mp4"}"""

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.isNotEmpty())
        assertEquals("Inline page source", sources.first().kind)
    }

    @Test
    fun `json arrays at hydration root are walked too`() {
        val html =
            """
            <script id="initial-state" type="application/json">
            [{"media": {"url": "https://serial.example.com/ep1.mp4"}}, {"media": {"url": "https://serial.example.com/ep2.m3u8"}}]
            </script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.any { it.url == "https://serial.example.com/ep1.mp4" })
        assertTrue(sources.any { it.url == "https://serial.example.com/ep2.m3u8" && it.isHls })
    }

    @Test
    fun `malformed player configs fail closed`() {
        val html =
            """
            <script>jwplayer("x").setup({ file: 'oops-this-is-not-json' });</script>
            <script id="__NEXT_DATA__">{not json}</script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertTrue(sources.isEmpty())
    }

    @Test
    fun `single quoted js object values are accepted by android json`() {
        // jwplayer pages frequently use single quotes; Android's org.json accepts them,
        // so the balanced extractor still promotes a clean, verifiable URL.
        val html =
            """
            <script>jwplayer("botr").setup({ file: 'https://cdn.example.com/quoted.mp4' });</script>
            """.trimIndent()

        val sources = UniversalPlayerConfigs.extractSources(html)

        assertEquals(1, sources.size)
        assertEquals("https://cdn.example.com/quoted.mp4", sources.first().url)
        assertEquals("Player config", sources.first().kind)
    }

    @Test
    fun `generic page integration exposes player config sources`() {
        val html =
            """
            <html><head><title>Night News</title>
            <meta property="og:title" content="Night News" />
            </head><body>
            <script>jwplayer("player").setup({"file":"https://news.example.com/stream/master.m3u8"});</script>
            </body></html>
            """.trimIndent()

        val extraction = PlatformMediaExtractors.parseGenericPage(html, "https://news.example.tv/watch/42")

        assertNotNull(extraction)
        assertTrue(extraction!!.qualities.any { it.url == "https://news.example.com/stream/master.m3u8" && it.isHls })
        assertEquals("Night News", extraction.title)
    }
}
