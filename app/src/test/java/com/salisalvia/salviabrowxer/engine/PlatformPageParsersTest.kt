package com.salisalvia.salviabrowxer.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlatformPageParsersTest {
    @Test
    fun `setVideoUrl inline variables produce mp4 and hls sources`() {
        val html =
            """
            <script>
              html5player.setVideoUrlHigh('https://cdn.example.test/video_720.mp4?e=1');
              html5player.setVideoUrlLow('https://cdn.example.test/video_240.mp4?e=2');
              html5player.setVideoHLS('https://cdn.example.test/master.m3u8?e=3');
            </script>
            """.trimIndent()
        val sources = PlatformPageParsers.parseSetVideoVars(html)
        assertEquals(3, sources.size)
        assertEquals(360, sources[0].height)
        assertEquals(250, sources[1].height)
        assertTrue(sources[2].isHls)
        assertEquals("https://cdn.example.test/master.m3u8?e=3", sources[2].url)
    }

    @Test
    fun `mediaDefinitions resolves relative and remote entries`() {
        val html =
            """
            {"mediaDefinitions":[
              {"format":"mp4","videoUrl":"/v/720.mp4","quality":"720"},
              {"format":"mp4","videoUrl":"https://www.pornhub.com/remote?id=1","quality":"1080p","remote":true},
              {"format":"hls","videoUrl":"https://cdn.example.test/master.m3u8","quality":"auto"}
            ],"other":1}
            """.trimIndent()
        val definitions = PlatformPageParsers.parseMediaDefinitions(html, "https://www.pornhub.com/embed/abc")
        assertEquals(3, definitions.size)
        assertEquals("https://www.pornhub.com/v/720.mp4", definitions[0].url)
        assertEquals(720, definitions[0].height)
        assertFalse(definitions[0].remote)
        assertTrue(definitions[1].remote)
        assertEquals(1080, definitions[1].height)
        assertEquals("hls", definitions[2].format)
        assertEquals(0, definitions[2].height)
    }

    @Test
    fun `remote media array and playerConfig are parsed into sources`() {
        val remoteJson =
            """[{"videoUrl":"https://cdn.example.test/a.mp4","quality":"480"},
            {"videoUrl":"https://cdn.example.test/b.mp4","quality":"720p"}]"""
        val remote = PlatformPageParsers.parseVideoUrlArray(remoteJson, "https://www.pornhub.com")
        assertEquals(2, remote.size)
        assertEquals(480, remote[0].height)
        assertEquals(720, remote[1].height)

        val html =
            """
            <script>window.playerConfig = {"video":{"duration":42,"thumbnail_url":"https://img.example.test/t.jpg"},
            "request":{"files":{"progressive":[{"url":"https://cdn.example.test/p1080.mp4","quality":"1080p"}],
            "hls":{"cdns":{"main":{"url":"https://cdn.example.test/hls/master.m3u8"}}}}}};</script>
            """.trimIndent()
        val config = PlatformPageParsers.parsePlayerConfig(html, "https://www.example.test/watch")
        assertEquals(2, config.size)
        assertTrue(config.any { it.url == "https://cdn.example.test/p1080.mp4" && it.height == 1080 && !it.isHls })
        assertTrue(config.any { it.url == "https://cdn.example.test/hls/master.m3u8" && it.isHls })
    }

    @Test
    fun `eporner hash derivation matches reference base36 encoding`() {
        val vars = PlatformPageParsers.EpornerVars(hash = "0123456789abcdef0123456789abcdef", videoId = "vid123")
        val url = PlatformPageParsers.epornerApiUrl(vars)
        assertNotNull(url)
        val expectedHash =
            listOf("01234567", "89abcdef", "01234567", "89abcdef").joinToString("") { block ->
                java.lang.Long.toString(java.lang.Long.parseLong(block, 16), 36)
            }
        assertEquals(
            "https://www.eporner.com/xhr/video/vid123?hash=" + expectedHash +
                "&domain=www.eporner.com&pixelRatio=1.5&playerWidth=0&playerHeight=0" +
                "&fallback=false&embed=false&supportedFormats=hls,dash,mp4",
            url,
        )
        assertNull(PlatformPageParsers.epornerApiUrl(PlatformPageParsers.EpornerVars("abc", "vid")))
        val page =
            """
            <script>EP.video.player.hash = '0123456789abcdef0123456789abcdef';
            EP.video.player.vid = 'vid123';</script>
            """.trimIndent()
        assertEquals(vars, PlatformPageParsers.parseEpornerVars(page))
        val response =
            """{"sources":{"mp4":{"360":{"src":"https://cdn.example.test/360.mp4","labelShort":"360p"},
            "1080":{"src":"https://cdn.example.test/1080.mp4","labelShort":"1080p"}}}}"""
        val sources = PlatformPageParsers.parseEpornerResponse(response)
        assertEquals(listOf(360, 1080), sources.map { it.height })
    }

    @Test
    fun `bilibili playurl exposes video qualities and audio track`() {
        val json =
            """
            {"data":{"playurl":{"duration":120,
            "video":[{"video_resource":{"url":"https://cdn.example.test/360.mp4","height":360}},
                     {"video_resource":{"url":"https://cdn.example.test/1080.mp4","height":1080}}],
            "audio_resource":[{"url":"https://cdn.example.test/audio.m4a"}]}}}
            """.trimIndent()
        val info = PlatformPageParsers.parseBilibiliPlayUrl(json)
        assertNotNull(info)
        assertEquals(120, info!!.durationSeconds)
        assertEquals(listOf(360, 1080), info.videos.map { it.height })
        assertEquals("https://cdn.example.test/audio.m4a", info.audioUrl)
        assertEquals(
            "https://api.bilibili.tv/intl/gateway/web/playurl?platform=html5_a&ep_id=1726422",
            PlatformMediaExtractors.bilibiliTvApiUrl("https://www.bilibili.tv/en/play/2149246/1726422"),
        )
        assertEquals(
            "https://api.bilibili.tv/intl/gateway/web/playurl?platform=web&aid=998877",
            PlatformMediaExtractors.bilibiliTvApiUrl("https://www.bilibili.tv/en/video/998877"),
        )
        assertNull(PlatformMediaExtractors.bilibiliTvApiUrl("https://www.bilibili.tv/en/anime"))
    }

    @Test
    fun `fc2 playlist walk finds hls and mp4 entries and matchers build api urls`() {
        assertEquals("AbC123", PlatformMediaExtractors.matchFc2("https://video.fc2.com/content/AbC123"))
        assertEquals("AbC123", PlatformMediaExtractors.matchFc2("https://video.fc2.com/a/content/AbC123/"))
        assertNull(PlatformMediaExtractors.matchFc2("https://video.fc2.com/"))
        val body =
            """
            {"playlist":[{"height":720,"play_url":"https://cdn.example.test/fc2/master.m3u8"},
                         {"height":480,"url":"https://cdn.example.test/fc2/480.mp4"}]}
            """.trimIndent()
        val sources = PlatformPageParsers.parseFc2Playlist(body, "https://video.fc2.com")
        assertEquals(2, sources.size)
        assertTrue(sources[0].isHls)
        assertEquals(720, sources[0].height)
        assertFalse(sources[1].isHls)
        assertEquals(480, sources[1].height)
        val rawManifest = PlatformPageParsers.parseFc2Playlist("#EXTM3U\n#EXTINF:6,\nseg.ts", "https://video.fc2.com")
        assertTrue(rawManifest.isEmpty())
    }

    @Test
    fun `platform matchers accept only reference-engine url shapes`() {
        assertTrue(PlatformMediaExtractors.matchEporner("https://www.eporner.com/video-abc123/title/"))
        assertFalse(PlatformMediaExtractors.matchEporner("https://www.eporner.com/category/new/"))
        assertTrue(PlatformMediaExtractors.matchPornhub("https://www.pornhub.com/view_video.php?viewkey=abc"))
        assertTrue(PlatformMediaExtractors.matchPornhub("https://www.pornhub.com/embed/abc123"))
        assertFalse(PlatformMediaExtractors.matchPornhub("https://www.pornhub.com/model/xyz"))
        val extraction =
            runBlocking {
                PlatformMediaExtractors.extract(
                    "https://www.pornhub.com/view_video.php?viewkey=abc123",
                ) { url ->
                    when {
                        url.contains("/embed/") -> EMBED_HTML
                        url.startsWith("https://www.pornhub.com/view_video.php") -> IFRAME_HTML
                        url.startsWith("https://cdn.example.test/remote") -> REMOTE_JSON
                        else -> null
                    }
                }
            }
        assertEquals(
            "https://cdn.example.test/1080.mp4",
            extraction?.qualities?.firstOrNull { it.resolutionHeight == 1080 }?.url,
        )
        val quality720 = extraction?.qualities?.firstOrNull { it.resolutionHeight == 720 }
        assertEquals("https://cdn.example.test/720.mp4", quality720?.url)
        // HLS is a fallback only: when direct MP4 qualities exist the reference engine skips it.
        assertFalse(extraction!!.qualities.any { it.isHls })
    }

    @Test
    fun `generic page extraction also reads inline player variables`() {
        val html =
            """
            <html><head><title>Clip</title></head><body>
            <script>html5player.setVideoUrlHigh('https://cdn.example.test/720.mp4');</script>
            </body></html>
            """.trimIndent()
        val extraction = PlatformMediaExtractors.parseGenericPage(html, "https://www.example.test/video/1")
        assertNotNull(extraction)
        assertTrue(extraction!!.qualities.any { it.url == "https://cdn.example.test/720.mp4" })
    }

    @Test
    fun `resume 404 and concurrency policies follow the reference engine`() {
        assertTrue(DownloadFilePolicy.isGoneResumeError(404))
        assertTrue(DownloadFilePolicy.isGoneResumeError(410))
        assertFalse(DownloadFilePolicy.isGoneResumeError(403))
        assertEquals(3, DownloadFilePolicy.MAX_CONCURRENT_MANIFEST_DOWNLOADS)
        assertEquals("en-US,en;q=0.9", DownloadIdentityPolicy.ACCEPT_LANGUAGE)
    }

    @Test
    fun `generic page reads mediaDefinitions and inline player sites are supported`() {
        val html =
            """
            <html><head><title>Clip</title></head><body>
            <script>{"mediaDefinitions":[{"format":"mp4","videoUrl":"https://cdn.example.test/720.mp4","quality":"720"},
            {"format":"hls","videoUrl":"https://cdn.example.test/master.m3u8","quality":"auto"},
            {"format":"mp4","videoUrl":"https://www.pornhub.com/remote?id=1","quality":"1080","remote":true}]}</script>
            </body></html>
            """.trimIndent()
        val extraction = PlatformMediaExtractors.parseGenericPage(html, "https://www.thumbzilla.com/video/1")
        assertNotNull(extraction)
        val qualities = extraction!!.qualities
        assertEquals(720, qualities.first { it.url == "https://cdn.example.test/720.mp4" }.resolutionHeight)
        assertTrue(qualities.any { it.url == "https://cdn.example.test/master.m3u8" && it.isHls })
        assertFalse(qualities.any { it.url.contains("/remote") })
        assertTrue(PlatformMediaExtractors.isSupported("https://www.xvideos.com/video123/title"))
        assertTrue(PlatformMediaExtractors.isSupported("https://www.thumbzilla.com/video/1"))
        assertFalse(PlatformMediaExtractors.isSupported("https://example.test/video/1"))
    }

    private companion object {
        const val IFRAME_HTML = """<iframe src="https://www.pornhub.com/embed/abc123"></iframe>"""
        const val EMBED_HTML =
            """{"mediaDefinitions":[{"format":"mp4","videoUrl":"https://cdn.example.test/720.mp4","quality":"720"},
            {"format":"mp4","videoUrl":"https://cdn.example.test/remote?id=1","quality":"1080","remote":true},
            {"format":"hls","videoUrl":"https://cdn.example.test/master.m3u8","quality":"auto"}],"other":1}"""
        const val REMOTE_JSON = """[{"videoUrl":"https://cdn.example.test/1080.mp4","quality":"1080"}]"""
    }
}
