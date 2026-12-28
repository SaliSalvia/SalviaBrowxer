package com.salisalvia.salviabrowxer.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class LiveHlsRecorderTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val client =
        OkHttpClient
            .Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    private fun pipeline(cookie: (String) -> String = { "" }): ProfileRequestPipeline =
        ProfileRequestPipeline(client) { url -> cookie(url) }

    private fun recordingOptions(
        server: MockWebServer,
        pipeline: MediaRequestPipeline,
        refreshIntervalMs: Long = 5L,
        stallTimeoutMs: Long = 500L,
        maxDurationMs: Long = 20_000L,
    ): LiveHlsRecorder.RecordingOptions =
        LiveHlsRecorder.RecordingOptions(
            referer = server.url("/page").toString(),
            userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
            pipeline = pipeline,
            refreshIntervalMs = refreshIntervalMs,
            stallTimeoutMs = stallTimeoutMs,
            maxDurationMs = maxDurationMs,
        )

    @Test
    fun `detection follows redirects per-hop cookies harvested headers and UA fallback`() =
        runBlocking {
            val server = MockWebServer()
            val seen = CopyOnWriteArrayList<RecordedRequest>()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        seen += request
                        return when (request.path) {
                            "/start.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(302)
                                    .addHeader("Location", server.url("/hop.m3u8").toString())
                            }

                            "/hop.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(302)
                                    .addHeader("Location", server.url("/real/live.m3u8").toString())
                            }

                            "/real/live.m3u8" -> {
                                liveResponse(request)
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                    }
                }
            server.start()
            try {
                val cookie: (String) -> String = { url ->
                    when {
                        url.endsWith("/hop.m3u8") -> "sid=hop"
                        url.endsWith("/real/live.m3u8") -> "sid=live"
                        else -> ""
                    }
                }
                val origin = MediaRequestHeaderPolicy.originForUrl(server.url("/").toString()).orEmpty()
                val contexts = mapOf(origin to mapOf("Accept" to "video/*"))
                val route =
                    withContext(MediaRequestHeaderContextElement(contexts)) {
                        LiveHlsRecorder.resolveRoute(
                            playlistUrl = server.url("/start.m3u8").toString(),
                            preferredAudioUrl = "",
                            referer = server.url("/page").toString(),
                            userAgent =
                                "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 " +
                                    "Chrome/131.0.0.0 Mobile Safari/537.36",
                            pipeline = pipeline(cookie),
                        )
                    }

                assertNotNull("redirecting live playlist must resolve through the shared pipeline", route)
                assertTrue(route!!.live)
                assertTrue(route.mediaPlaylistUrl.endsWith("/real/live.m3u8"))
                val hop = seen.first { it.path == "/hop.m3u8" }
                assertEquals("sid=hop", hop.getHeader("Cookie"))
                val last = seen.last { it.path == "/real/live.m3u8" }
                assertEquals("sid=live", last.getHeader("Cookie"))
                assertEquals("video/*", last.getHeader("Accept"))
                assertFalse(
                    "403 UA fallback must switch to the alternate identity",
                    last.getHeader("User-Agent").orEmpty().contains("Mobile"),
                )
            } finally {
                server.shutdown()
            }
        }

    private fun liveResponse(request: RecordedRequest): MockResponse {
        val cookieOk = request.getHeader("Cookie") == "sid=live"
        val headerOk = request.getHeader("Accept") == "video/*"
        val mobile = request.getHeader("User-Agent").orEmpty().contains("Mobile")
        return when {
            !cookieOk || !headerOk -> MockResponse().setResponseCode(403)
            mobile -> MockResponse().setResponseCode(403)
            else -> MockResponse().setResponseCode(200).setBody(mediaPlaylist(5, listOf(5, 6), endList = false))
        }
    }

    @Test
    fun `detection failure returns null instead of throwing for ordinary HLS`() =
        runBlocking {
            val server = MockWebServer()
            server.enqueue(MockResponse().setResponseCode(404))
            server.start()
            try {
                val route =
                    LiveHlsRecorder.resolveRoute(
                        playlistUrl = server.url("/missing.m3u8").toString(),
                        preferredAudioUrl = "",
                        referer = "",
                        userAgent = "Mozilla/5.0",
                        pipeline = pipeline(),
                    )
                assertNull(route)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `live master resolves variant and audio rendition before routing`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/master.m3u8" -> {
                                MockResponse().setResponseCode(200).setBody(MASTER_PLAYLIST)
                            }

                            "/video/high.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(mediaPlaylist(5, listOf(5, 6), endList = false))
                            }

                            "/vod/master.m3u8" -> {
                                MockResponse().setResponseCode(200).setBody(VOD_MASTER_PLAYLIST)
                            }

                            "/vod/video.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(mediaPlaylist(1, listOf(1, 2), endList = true))
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val liveRoute =
                    LiveHlsRecorder.resolveRoute(
                        playlistUrl = server.url("/master.m3u8").toString(),
                        preferredAudioUrl = "",
                        referer = "",
                        userAgent = "Mozilla/5.0",
                        pipeline = pipeline(),
                    )
                val live = assertNotNullRoute(liveRoute)
                assertTrue("live master must route to recorder", live.live)
                assertTrue(live.mediaPlaylistUrl.endsWith("/video/high.m3u8"))
                assertTrue(live.audioPlaylistUrl.endsWith("/audio/live.m3u8"))

                val vodRoute =
                    LiveHlsRecorder.resolveRoute(
                        playlistUrl = server.url("/vod/master.m3u8").toString(),
                        preferredAudioUrl = "",
                        referer = "",
                        userAgent = "Mozilla/5.0",
                        pipeline = pipeline(),
                    )
                val vod = assertNotNullRoute(vodRoute)
                assertFalse("ENDLIST master stays on the VOD path", vod.live)
                assertTrue(vod.mediaPlaylistUrl.endsWith("/vod/video.m3u8"))
            } finally {
                server.shutdown()
            }
        }

    private fun assertNotNullRoute(route: LiveHlsRecorder.HlsRoute?): LiveHlsRecorder.HlsRoute {
        assertNotNull(route)
        return route!!
    }

    @Test
    fun `recording follows sliding window by media sequence`() =
        runBlocking {
            val server = MockWebServer()
            val playlistRequests = AtomicInteger(0)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val path = request.path.orEmpty()
                        if (path == "/live.m3u8") {
                            val index = playlistRequests.getAndIncrement()
                            val body =
                                when (index) {
                                    0 -> mediaPlaylist(1, listOf(1, 2, 3), endList = false)
                                    1 -> mediaPlaylist(2, listOf(2, 3, 4), endList = false)
                                    else -> mediaPlaylist(3, listOf(3, 4, 5), endList = true)
                                }
                            return MockResponse().setResponseCode(200).setBody(body)
                        }
                        val match = SEGMENT_PATH.matchEntire(path)
                        return if (match != null) {
                            MockResponse().setResponseCode(200).setBody("S${match.groupValues[1]}")
                        } else {
                            MockResponse().setResponseCode(404)
                        }
                    }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("window")
                val output = File(tempFolder.root, "window_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/live.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline()),
                    )

                assertEquals("S1S2S3S4S5", output.readText())
                assertEquals(5, result.segments)
                assertTrue(result.ended)
                assertTrue(
                    "segments must be staged by sequence, not playlist index",
                    File(staging, "live/video/segments/seg_5_-1_-1.bin").exists(),
                )
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `byte-range segments sharing one uri are tracked separately`() =
        runBlocking {
            val server = MockWebServer()
            server.start()
            try {
                val staging = tempFolder.newFolder("range")
                val output = File(tempFolder.root, "range_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/range.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val body =
                    """
                    #EXTM3U
                    #EXT-X-VERSION:4
                    #EXT-X-TARGETDURATION:2
                    #EXT-X-MEDIA-SEQUENCE:10
                    #EXTINF:2.0,
                    #EXT-X-BYTERANGE:4@0
                    media.ts
                    #EXTINF:2.0,
                    #EXT-X-BYTERANGE:4@4
                    media.ts
                    #EXT-X-ENDLIST
                    """.trimIndent()
                server.dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse =
                            when (request.path) {
                                "/range.m3u8" -> {
                                    MockResponse().setResponseCode(200).setBody(body)
                                }

                                "/media.ts" -> {
                                    when (request.getHeader("Range")) {
                                        "bytes=0-3" -> {
                                            MockResponse()
                                                .setResponseCode(206)
                                                .setHeader("Content-Range", "bytes 0-3/8")
                                                .setBody("AAAA")
                                        }

                                        "bytes=4-7" -> {
                                            MockResponse()
                                                .setResponseCode(206)
                                                .setHeader("Content-Range", "bytes 4-7/8")
                                                .setBody("BBBB")
                                        }

                                        else -> {
                                            MockResponse().setResponseCode(400)
                                        }
                                    }
                                }

                                else -> {
                                    MockResponse().setResponseCode(404)
                                }
                            }
                    }
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline()),
                    )

                assertEquals("AAAABBBB", output.readText())
                assertEquals(2, result.segments)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `audio rendition playlist is recorded alongside video`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/video_live.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(
                                        """
                                        #EXTM3U
                                        #EXT-X-TARGETDURATION:2
                                        #EXT-X-MEDIA-SEQUENCE:1
                                        #EXTINF:2.0,
                                        /v1.ts
                                        #EXTINF:2.0,
                                        /v2.ts
                                        #EXT-X-ENDLIST
                                        """.trimIndent(),
                                    )
                            }

                            "/audio_live.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(
                                        """
                                        #EXTM3U
                                        #EXT-X-TARGETDURATION:2
                                        #EXT-X-MEDIA-SEQUENCE:1
                                        #EXTINF:2.0,
                                        /a1.aac
                                        #EXTINF:2.0,
                                        /a2.aac
                                        #EXT-X-ENDLIST
                                        """.trimIndent(),
                                    )
                            }

                            "/v1.ts" -> {
                                MockResponse().setResponseCode(200).setBody("V1")
                            }

                            "/v2.ts" -> {
                                MockResponse().setResponseCode(200).setBody("V2")
                            }

                            "/a1.aac" -> {
                                MockResponse().setResponseCode(200).setBody("A1")
                            }

                            "/a2.aac" -> {
                                MockResponse().setResponseCode(200).setBody("A2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("audio")
                val videoFile = File(tempFolder.root, "audio_video.raw")
                val audioFile = File(tempFolder.root, "audio_track.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/video_live.m3u8").toString(),
                        audioPlaylistUrl = server.url("/audio_live.m3u8").toString(),
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = videoFile,
                        audioOutput = audioFile,
                        options = recordingOptions(server, pipeline()),
                    )

                assertEquals("V1V2", videoFile.readText())
                assertEquals("A1A2", audioFile.readText())
                assertEquals(2, result.segments)
                assertTrue(result.audioBytes > 0L)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `stream without endlist publishes captured segments on stall`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/live.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(mediaPlaylist(1, listOf(1, 2), endList = false))
                            }

                            "/seg/1.ts" -> {
                                MockResponse().setResponseCode(200).setBody("S1")
                            }

                            "/seg/2.ts" -> {
                                MockResponse().setResponseCode(200).setBody("S2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("stall")
                val output = File(tempFolder.root, "stall_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/live.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline(), refreshIntervalMs = 10L, stallTimeoutMs = 80L),
                    )

                assertEquals("S1S2", output.readText())
                assertEquals(2, result.segments)
                assertTrue("stall must end the recording instead of looping to the 3h cap", result.ended)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `stream ending with 404 without endlist keeps captured segments`() =
        runBlocking {
            val server = MockWebServer()
            val playlistRequests = AtomicInteger(0)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/gone.m3u8" -> {
                                if (playlistRequests.getAndIncrement() == 0) {
                                    MockResponse()
                                        .setResponseCode(200)
                                        .setBody(mediaPlaylist(1, listOf(1, 2), endList = false))
                                } else {
                                    MockResponse().setResponseCode(404)
                                }
                            }

                            "/seg/1.ts" -> {
                                MockResponse().setResponseCode(200).setBody("K1")
                            }

                            "/seg/2.ts" -> {
                                MockResponse().setResponseCode(200).setBody("K2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("gone")
                val output = File(tempFolder.root, "gone_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/gone.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options =
                            recordingOptions(
                                server,
                                pipeline(),
                                refreshIntervalMs = 10L,
                                stallTimeoutMs = 5_000L,
                            ),
                    )

                assertEquals("K1K2", output.readText())
                assertTrue(result.videoBytes > 0L)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `persisted state resumes without duplicate or stale segments`() =
        runBlocking {
            val server = MockWebServer()
            val playlistRequests = AtomicInteger(0)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        if (request.path == "/resume.m3u8") {
                            val body =
                                if (playlistRequests.getAndIncrement() == 0) {
                                    mediaPlaylist(1, listOf(1, 2, 3), endList = false)
                                } else {
                                    mediaPlaylist(3, listOf(3, 4, 5), endList = true)
                                }
                            return MockResponse().setResponseCode(200).setBody(body)
                        }
                        val match = SEGMENT_PATH.matchEntire(request.path.orEmpty())
                        return if (match != null) {
                            MockResponse().setResponseCode(200).setBody("S${match.groupValues[1]}")
                        } else {
                            MockResponse().setResponseCode(404)
                        }
                    }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("resume")
                val output = File(tempFolder.root, "resume_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/resume.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val first =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options =
                            recordingOptions(server, pipeline(), maxDurationMs = 0L),
                    )
                assertTrue(
                    "first pass must persist its captured segments",
                    LiveHlsRecorder.hasPersistedSession(staging),
                )
                assertEquals("S1S2S3", output.readText())
                assertEquals(3, first.segments)

                val resumed =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline()),
                    )
                assertEquals("S1S2S3S4S5", output.readText())
                assertEquals(5, resumed.segments)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `cancelled recording keeps persisted state and finalizes captured segments`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/live.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(mediaPlaylist(1, listOf(1, 2), endList = false))
                            }

                            "/seg/1.ts" -> {
                                MockResponse().setResponseCode(200).setBody("C1")
                            }

                            "/seg/2.ts" -> {
                                MockResponse().setResponseCode(200).setBody("C2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("cancel")
                val output = File(tempFolder.root, "cancel_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/live.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val capturedSegments = AtomicInteger(0)
                val job =
                    launch(Dispatchers.Default) {
                        LiveHlsRecorder.record(
                            route = route,
                            stagingRoot = staging,
                            videoOutput = output,
                            audioOutput = null,
                            options =
                                recordingOptions(
                                    server,
                                    pipeline(),
                                    refreshIntervalMs = 20L,
                                    stallTimeoutMs = 10_000L,
                                ).copy(onProgress = { _, count -> capturedSegments.set(count) }),
                        )
                    }
                withTimeout(5_000L) {
                    while (capturedSegments.get() < 2) {
                        delay(5L)
                    }
                }
                job.cancelAndJoin()

                assertTrue("stop must keep the persisted track state", LiveHlsRecorder.hasPersistedSession(staging))
                val finalVideo = File(tempFolder.root, "cancel_final.raw")
                val finalized = LiveHlsRecorder.finalizeToFiles(staging, finalVideo, null)
                assertEquals("C1C2", finalVideo.readText())
                assertEquals(2, finalized.segments)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `discontinuities and init segment changes are written in order`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/init.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(
                                        """
                                        #EXTM3U
                                        #EXT-X-VERSION:7
                                        #EXT-X-TARGETDURATION:2
                                        #EXT-X-MEDIA-SEQUENCE:1
                                        #EXT-X-MAP:URI="init1.mp4"
                                        #EXTINF:2.0,
                                        seg1.m4s
                                        #EXT-X-DISCONTINUITY
                                        #EXT-X-MAP:URI="init2.mp4"
                                        #EXTINF:2.0,
                                        seg2.m4s
                                        #EXT-X-ENDLIST
                                        """.trimIndent(),
                                    )
                            }

                            "/init1.mp4" -> {
                                MockResponse().setResponseCode(200).setBody("I1")
                            }

                            "/seg1.m4s" -> {
                                MockResponse().setResponseCode(200).setBody("A1")
                            }

                            "/init2.mp4" -> {
                                MockResponse().setResponseCode(200).setBody("I2")
                            }

                            "/seg2.m4s" -> {
                                MockResponse().setResponseCode(200).setBody("A2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("discontinuity")
                val output = File(tempFolder.root, "disc_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/init.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline()),
                    )

                assertEquals("I1A1I2A2", output.readText())
                assertEquals(2, result.segments)
                val stateLines = File(staging, "live/video/state.txt").readLines()
                assertTrue("discontinuity flag must be persisted", stateLines.last().endsWith("\t1"))
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `AES-128 live segments decrypt with the media sequence IV`() =
        runBlocking {
            val key = ByteArray(16) { (it + 1).toByte() }
            val iv = ByteArray(16).also { it[15] = 1 }
            val cipher =
                Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                    init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                }
            val encrypted = cipher.doFinal("HELLO".toByteArray())
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/enc.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(
                                        """
                                        #EXTM3U
                                        #EXT-X-TARGETDURATION:2
                                        #EXT-X-MEDIA-SEQUENCE:1
                                        #EXT-X-KEY:METHOD=AES-128,URI="key.bin"
                                        #EXTINF:2.0,
                                        enc.ts
                                        #EXT-X-ENDLIST
                                        """.trimIndent(),
                                    )
                            }

                            "/key.bin" -> {
                                MockResponse().setResponseCode(200).setBody(okio.Buffer().write(key))
                            }

                            "/enc.ts" -> {
                                MockResponse().setResponseCode(200).setBody(okio.Buffer().write(encrypted))
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("aes")
                val output = File(tempFolder.root, "aes_video.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/enc.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )
                val result =
                    LiveHlsRecorder.record(
                        route = route,
                        stagingRoot = staging,
                        videoOutput = output,
                        audioOutput = null,
                        options = recordingOptions(server, pipeline()),
                    )

                assertEquals("HELLO", output.readText())
                assertEquals(1, result.segments)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `resumed recording seeds progress with persisted bytes and segments`() =
        runBlocking {
            val server = MockWebServer()
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.path) {
                            "/live.m3u8" -> {
                                MockResponse()
                                    .setResponseCode(200)
                                    .setBody(mediaPlaylist(1, listOf(1, 2), endList = false))
                            }

                            "/seg/1.ts" -> {
                                MockResponse().setResponseCode(200).setBody("C1")
                            }

                            "/seg/2.ts" -> {
                                MockResponse().setResponseCode(200).setBody("C2")
                            }

                            else -> {
                                MockResponse().setResponseCode(404)
                            }
                        }
                }
            server.start()
            try {
                val staging = tempFolder.newFolder("resume-progress")
                val output = File(tempFolder.root, "resume_progress.raw")
                val route =
                    LiveHlsRecorder.HlsRoute(
                        mediaPlaylistUrl = server.url("/live.m3u8").toString(),
                        audioPlaylistUrl = "",
                        live = true,
                    )

                // First run: capture both segments, then stop.
                val firstBytes = AtomicLong(0L)
                val firstRun =
                    launch(Dispatchers.Default) {
                        LiveHlsRecorder.record(
                            route = route,
                            stagingRoot = staging,
                            videoOutput = output,
                            audioOutput = null,
                            options =
                                recordingOptions(server, pipeline(), refreshIntervalMs = 20L, stallTimeoutMs = 10_000L)
                                    .copy(onProgress = { bytes, _ -> firstBytes.set(bytes) }),
                        )
                    }
                withTimeout(5_000L) {
                    while (firstBytes.get() < 4L) {
                        delay(5L)
                    }
                }
                firstRun.cancelAndJoin()

                assertTrue("stop must keep the persisted track state", LiveHlsRecorder.hasPersistedSession(staging))
                val persisted = LiveHlsRecorder.persistedSessionTotals(staging)
                assertNotNull("persisted session must expose totals", persisted)
                assertEquals("persisted bytes must match the staged segments", 4L, persisted!!.bytes)
                assertEquals(2, persisted.videoSegments)

                // Second run over the same staging: the FIRST progress report must already
                // carry the persisted totals, before anything new could be ingested.
                val resumeReports = CopyOnWriteArrayList<Pair<Long, Int>>()
                val resumeRun =
                    launch(Dispatchers.Default) {
                        LiveHlsRecorder.record(
                            route = route,
                            stagingRoot = staging,
                            videoOutput = File(tempFolder.root, "resume_progress_2.raw"),
                            audioOutput = null,
                            options =
                                recordingOptions(server, pipeline(), refreshIntervalMs = 20L, stallTimeoutMs = 10_000L)
                                    .copy(onProgress = { bytes, count -> resumeReports += bytes to count }),
                        )
                    }
                withTimeout(5_000L) {
                    while (resumeReports.isEmpty()) {
                        delay(5L)
                    }
                }
                resumeRun.cancelAndJoin()

                val firstResumeReport = resumeReports.first()
                assertEquals(
                    "resume must seed progress with persisted bytes",
                    4L,
                    firstResumeReport.first,
                )
                assertEquals(
                    "resume must seed progress with persisted segment count",
                    2,
                    firstResumeReport.second,
                )
            } finally {
                server.shutdown()
            }
        }

    private fun mediaPlaylist(
        mediaSequence: Int,
        segments: List<Int>,
        endList: Boolean,
    ): String =
        buildString {
            append("#EXTM3U\n")
            append("#EXT-X-VERSION:3\n")
            append("#EXT-X-TARGETDURATION:2\n")
            append("#EXT-X-MEDIA-SEQUENCE:").append(mediaSequence).append('\n')
            for (segment in segments) {
                append("#EXTINF:2.0,\n")
                append("/seg/").append(segment).append(".ts\n")
            }
            if (endList) append("#EXT-X-ENDLIST\n")
        }

    private companion object {
        val SEGMENT_PATH = Regex("/seg/(\\d+)\\.ts")

        const val MASTER_PLAYLIST =
            "#EXTM3U\n" +
                "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"aud\",NAME=\"English\",DEFAULT=YES,URI=\"audio/live.m3u8\"\n" +
                "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"aud\",NAME=\"Other\",DEFAULT=NO,URI=\"audio/other.m3u8\"\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,AUDIO=\"aud\"\n" +
                "video/low.m3u8\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720,AUDIO=\"aud\"\n" +
                "video/high.m3u8\n"

        const val VOD_MASTER_PLAYLIST =
            "#EXTM3U\n" +
                "#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\n" +
                "video.m3u8\n"
    }
}
