package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InShotMediaEnginePoliciesTest {
    @Test
    fun `platform auth headers are accepted only for their own platform origin and shape`() {
        val origin = "https://www.instagram.com"
        val safe =
            PlatformAuthHeaderPolicy.sanitize(
                origin,
                mapOf(
                    "X-IG-App-ID" to "936619743392459",
                    "X-ASBD-ID" to "129477",
                    "X-CSRFToken" to "abcDEF123456",
                    "Cookie" to "sessionid=secret",
                    "Authorization" to "Bearer session-secret",
                ),
            )
        assertEquals(
            mapOf(
                "x-ig-app-id" to "936619743392459",
                "x-asbd-id" to "129477",
                "x-csrftoken" to "abcDEF123456",
            ),
            safe,
        )
        assertTrue(PlatformAuthHeaderPolicy.sanitize("https://cdn.example.test", mapOf("X-IG-App-ID" to "1")).isEmpty())
        val xOrigin = "https://x.com"
        assertTrue(
            PlatformAuthHeaderPolicy.sanitize(xOrigin, mapOf("Authorization" to "Bearer userSessionToken")).isEmpty(),
        )
        val guestBearer = "Bearer " + "A".repeat(20) + "guesttoken123456"
        assertEquals(
            mapOf("authorization" to guestBearer),
            PlatformAuthHeaderPolicy.sanitize("https://x.com", mapOf("authorization" to guestBearer)),
        )
        val fc2Headers = mapOf("X-FC2-Video-Access-Token" to "bad token!")
        assertTrue(PlatformAuthHeaderPolicy.sanitize("https://video.fc2.com", fc2Headers).isEmpty())
    }

    @Test
    fun `platform auth headers are replayed only to the origin that captured them`() {
        val store = MediaRequestHeaderStore()
        val igApi = "https://www.instagram.com/graphql/query/"
        store.capture(
            tabId = "tab",
            url = igApi,
            method = "GET",
            isMainFrame = false,
            headers =
                mapOf(
                    "X-IG-App-ID" to "936619743392459",
                    "X-CSRFToken" to "abcDEF123456",
                    "Cookie" to "sessionid=secret",
                ),
            mediaEvidence = false,
        )
        val auth = store.platformAuthSnapshot("tab", igApi)
        assertEquals(
            mapOf("x-ig-app-id" to "936619743392459", "x-csrftoken" to "abcDEF123456"),
            auth["https://www.instagram.com"],
        )
        assertTrue(store.platformAuthSnapshot("tab", "https://scontent.cdninstagram.com/clip.mp4").isEmpty())
        assertTrue(store.platformAuthSnapshot("other-tab", igApi).isEmpty())
        assertEquals(auth, store.snapshotForDownload("tab", igApi))
        val igHeaders = MediaRequestHeaderPolicy.headersForUrl("https://www.instagram.com/other", auth)
        assertTrue(igHeaders.containsKey("x-ig-app-id"))
        assertTrue(MediaRequestHeaderPolicy.headersForUrl("https://x.com/other", auth).isEmpty())
    }

    @Test
    fun `manifest proxy policy selects only manifest GET subresources and copies safe headers`() {
        assertEquals("hls", MediaProxyPolicy.manifestKind("https://cdn.example.test/stream/master.m3u8?token=abc"))
        assertEquals("dash", MediaProxyPolicy.manifestKind("https://cdn.example.test/manifest.mpd?x=1"))
        assertNull(MediaProxyPolicy.manifestKind("https://cdn.example.test/video/movie.mp4"))
        assertTrue(MediaProxyPolicy.isProxyCandidate("https://cdn.example.test/master.m3u8", "GET", false, false))
        assertFalse(MediaProxyPolicy.isProxyCandidate("https://cdn.example.test/master.m3u8", "GET", true, false))
        assertFalse(MediaProxyPolicy.isProxyCandidate("https://cdn.example.test/master.m3u8", "POST", false, false))
        assertFalse(MediaProxyPolicy.isProxyCandidate("https://cdn.example.test/master.m3u8", "GET", false, true))
        assertFalse(MediaProxyPolicy.isProxyCandidate("https://cdn.example.test/video.mp4", "GET", false, false))

        val copied =
            MediaProxyPolicy.copiedHeaders(
                mapOf(
                    "Host" to "cdn.example.test",
                    "Connection" to "keep-alive",
                    "Content-Length" to "5",
                    "Accept-Encoding" to "gzip",
                    "Range" to "bytes=0-1",
                    "Cookie" to "session=must-not-copy",
                    "User-Agent" to "Browser UA",
                    "X-IG-App-ID" to "936619743392459",
                ),
            )
        assertEquals(mapOf("User-Agent" to "Browser UA", "X-IG-App-ID" to "936619743392459"), copied)
        assertEquals("application/vnd.apple.mpegurl", MediaProxyPolicy.mimeTypeFor("hls", "application/x-mpegURL"))
        assertEquals("application/dash+xml", MediaProxyPolicy.mimeTypeFor("dash", ""))
        assertTrue(MediaProxyPolicy.isMediaSegmentUrl("https://cdn.example.test/seg/0001.ts?token=1"))
    }

    @Test
    fun `hls variant height prefers meaningful name then resolution then 720`() {
        assertEquals(720, HlsVariantPolicy.heightForAttributes("BANDWIDTH=500000,RESOLUTION=1280x720"))
        assertEquals(1080, HlsVariantPolicy.heightForAttributes("NAME=\"1080\",RESOLUTION=1920x1080"))
        assertEquals(720, HlsVariantPolicy.heightForAttributes("NAME=\"Auto\",BANDWIDTH=900000"))
        assertEquals(360, HlsVariantPolicy.heightForAttributes("NAME=\"60\",RESOLUTION=640x360"))
        assertEquals(900, HlsVariantPolicy.heightForAttributes("NAME=\"900\""))
        assertEquals(720, HlsVariantPolicy.heightForAttributes(""))
        assertEquals(2160, HlsVariantPolicy.heightForLabel("4k"))
        assertEquals(1080, HlsVariantPolicy.heightForLabel("Source"))
        assertEquals(1080, HlsVariantPolicy.heightForLabel("original"))
        assertEquals(720, HlsVariantPolicy.heightForLabel("720p"))
        assertEquals(0, HlsVariantPolicy.heightForAttributes("BANDWIDTH=900000", fallback = 0))
        assertEquals(0, HlsVariantPolicy.heightForLabel("auto"))
        assertEquals("1080p Full HD (MP4)", HlsVariantPolicy.qualityLabel(1080, 0L, "MP4"))
        assertEquals("1500 kbps (HLS)", HlsVariantPolicy.qualityLabel(0, 1_500_000L, "HLS"))
    }

    @Test
    fun `size estimate multiplies one segment and adds margin only when the rule applies`() {
        assertEquals(10_000_000L, SizeEstimatePolicy.estimateFromSegment(1_000_000L, 10))
        assertEquals(13_200_000L, SizeEstimatePolicy.estimateFromSegment(1_000_000L, 11))
        assertEquals(300_000_000L * 11, SizeEstimatePolicy.estimateFromSegment(300_000_000L, 11))
        assertEquals(4_000_000L, SizeEstimatePolicy.estimateFromSegment(4_000_000L, 1))
        assertEquals(-1L, SizeEstimatePolicy.estimateFromSegment(0L, 5))
        assertEquals(-1L, SizeEstimatePolicy.estimateFromSegment(1_000L, 0))
    }

    @Test
    fun `alternate user agent switches between mobile and desktop identities`() {
        val mobile = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/142.0.0.0 Mobile Safari/537.36"
        val desktop = DownloadIdentityPolicy.alternateUserAgent(mobile)
        assertNotNull(desktop)
        assertTrue(desktop!!.contains("X11; Linux x86_64"))
        assertTrue(desktop.contains("Chrome/142.0.0.0"))
        val back = DownloadIdentityPolicy.alternateUserAgent(desktop)
        assertNotNull(back)
        assertTrue(back!!.contains("Mobile Safari/537.36"))
        assertNull(DownloadIdentityPolicy.alternateUserAgent(null))
        assertNull(DownloadIdentityPolicy.alternateUserAgent(""))
    }

    @Test
    fun `cross origin redirect strips captured platform auth headers`() {
        val source =
            okhttp3.Request
                .Builder()
                .url("https://www.instagram.com/api/v1/media/")
                .header("X-IG-App-ID", "936619743392459")
                .header("X-CSRFToken", "abcDEF123456")
                .header("Accept", "video/*")
                .build()
        val response =
            okhttp3.Response
                .Builder()
                .request(source)
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(302)
                .message("Found")
                .body(okhttp3.ResponseBody.create(null, ByteArray(0)))
                .build()
        val next =
            MediaRequestRedirectPolicy.nextRequest(
                response = response,
                target = source.url.resolve("https://cdn.example.test/video.mp4")!!,
                resolveCookiePerHop = true,
            )!!
        assertNull(next.header("X-IG-App-ID"))
        assertNull(next.header("X-CSRFToken"))
        assertNull(next.header("Accept"))
        response.close()
    }
}
