package com.salisalvia.salviabrowxer.engine

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaManifestProxyTest {
    @Test
    fun `transparent proxy returns manifest bytes unchanged and extracts every HLS variant`() {
        val server = MockWebServer()
        server.start()
        try {
            val body =
                """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,NAME="360"
                360/index.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720,NAME="720"
                720/index.m3u8
                #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080
                1080/index.m3u8
                """.trimIndent()
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/vnd.apple.mpegurl")
                    .addHeader("Access-Control-Allow-Origin", "*")
                    .setBody(body),
            )
            val masterUrl = server.url("/stream/master.m3u8?token=abc").toString()
            val outcome =
                MediaManifestProxy().fetch(
                    url = masterUrl,
                    method = "GET",
                    requestHeaders =
                        mapOf(
                            "Accept" to "*/*",
                            "X-Custom-Token" to "secret",
                            "Cookie" to "must-not-be-copied",
                        ),
                    pageUrl = "https://watch.example/page",
                    pageTitle = "Demo",
                    userAgent = "TestBrowser/1.0",
                    cookieHeader = "session=profile-cookie",
                )

            assertNotNull(outcome)
            assertEquals(200, outcome!!.statusCode)
            assertEquals(body, String(outcome.body))
            assertEquals("application/vnd.apple.mpegurl", outcome.mimeType)
            assertEquals("*", outcome.responseHeaders["access-control-allow-origin"])
            val qualities = outcome.detected!!.qualities
            assertEquals(listOf(1080, 720, 360), qualities.map { it.resolutionHeight })
            assertTrue(qualities.first().url.endsWith("/stream/1080/index.m3u8"))
            assertTrue(qualities.all { it.isHls })

            val recorded = server.takeRequest()
            assertEquals("secret", recorded.getHeader("X-Custom-Token"))
            assertEquals("session=profile-cookie", recorded.getHeader("Cookie"))
            assertEquals("https://watch.example/page", recorded.getHeader("Referer"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `proxy failure returns null so the webview can perform its own request`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(403).setBody("denied"))
            val outcome =
                MediaManifestProxy().fetch(
                    url = server.url("/stream/master.m3u8").toString(),
                    method = "GET",
                    requestHeaders = emptyMap(),
                    pageUrl = "https://watch.example/page",
                    pageTitle = "Demo",
                    userAgent = "TestBrowser/1.0",
                    cookieHeader = "",
                )
            assertNull(outcome)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `media playlist body becomes one auto HLS choice without a second request`() {
        val detected =
            MediaSnifferEngine().detectFromManifestBody(
                url = "https://cdn.example.test/stream/index.m3u8",
                pageUrl = "https://watch.example.test/page",
                pageTitle = "Clip",
                body = "#EXTM3U\n#EXTINF:6,\nseg1.ts\n#EXT-X-ENDLIST",
                isDash = false,
            )
        assertNotNull(detected)
        assertEquals(1, detected!!.qualities.size)
        assertTrue(detected.qualities.first().isHls)
        assertEquals("Auto Quality (HLS -> MP4)", detected.qualities.first().label)
        assertTrue(detected.isDownloadable)
    }
}
