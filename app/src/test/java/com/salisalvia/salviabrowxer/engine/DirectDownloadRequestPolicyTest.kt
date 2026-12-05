package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectDownloadRequestPolicyTest {
    private fun isMedia(
        mimeType: String,
        url: String,
    ) = DirectDownloadRequestPolicy.isMediaResponse(mimeType, url)

    @Test
    fun `media mime types win over the url shape`() {
        assertTrue(isMedia("video/mp4", "https://example.com/download?id=7"))
        assertTrue(isMedia("audio/mpeg", "https://example.com/stream"))
        assertTrue(isMedia("application/x-mpegURL; charset=utf-8", "https://example.com/live"))
        assertTrue(isMedia("application/dash+xml", "https://example.com/manifest"))
        assertTrue(isMedia("  Video/MP4 ; codecs=avc1", "https://example.com/file"))
    }

    @Test
    fun `known containers are recognised without a mime type`() {
        assertTrue(isMedia("", "https://cdn.example.com/video/MOVIE.MP4"))
        assertTrue(isMedia("application/octet-stream", "https://cdn.example.com/clip.webm"))
        assertTrue(isMedia("", "https://cdn.example.com/audio/track.m4a"))
        assertTrue(isMedia("", "https://cdn.example.com/movie.mkv"))
        assertTrue(isMedia("", "https://cdn.example.com/playlist.m3u8?token=abc"))
        assertTrue(isMedia("", "https://cdn.example.com/manifest.mpd#t=10"))
    }

    @Test
    fun `non media responses stay non media`() {
        assertFalse(isMedia("application/pdf", "https://example.com/report.pdf"))
        assertFalse(isMedia("", "https://example.com/archive.zip"))
        assertFalse(isMedia("text/html", "https://example.com/page"))
        assertFalse(isMedia("", ""))
    }

    @Test
    fun `a media looking query parameter is not enough`() {
        assertFalse(isMedia("text/html", "https://example.com/watch?url=https://cdn.example.com/x.mp4"))
        assertFalse(isMedia("text/html", "https://example.com/redirect?file=clip.mp4"))
    }

    @Test
    fun `urls the java parser rejects still match by suffix`() {
        assertTrue(isMedia("", "https://example.com/my video.mp4"))
        assertTrue(isMedia("", "http://example.com/پوشه/ویدیو.mp4"))
    }

    @Test
    fun `quality option carries streaming flags and a printable format`() {
        val hls =
            DirectDownloadRequestPolicy.qualityOption(
                url = "https://cdn.example.com/master.m3u8",
                fileName = "master.m3u8",
                mimeType = "application/x-mpegurl",
                label = "Direct Download",
            )
        assertEquals("Direct Download", hls.label)
        assertEquals(0, hls.resolutionHeight)
        assertEquals("M3U8", hls.format)
        assertEquals("application/x-mpegurl", hls.mimeType)
        assertTrue(hls.isHls)
        assertFalse(hls.isDash)

        val dash =
            DirectDownloadRequestPolicy.qualityOption(
                url = "https://cdn.example.com/manifest.MPD",
                fileName = "no-extension",
                mimeType = "",
                label = "Direct Download",
            )
        assertEquals("BIN", dash.format)
        assertEquals("application/octet-stream", dash.mimeType)
        assertTrue(dash.isDash)
        assertFalse(dash.isHls)

        val plain =
            DirectDownloadRequestPolicy.qualityOption(
                url = "https://example.com/report.pdf",
                fileName = "report.pdf",
                mimeType = "application/pdf",
                label = "Direct Download",
            )
        assertEquals("PDF", plain.format)
        assertFalse(plain.isHls)
        assertFalse(plain.isDash)
    }
}
