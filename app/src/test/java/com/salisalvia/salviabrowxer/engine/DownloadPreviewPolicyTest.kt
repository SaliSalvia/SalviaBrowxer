package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The in-app viewer classifies finished downloads by MIME type first and by known file
 * extension only when the stored MIME type is meaningless (blank, an any-type wildcard,
 * or a generic octet-stream).
 */
class DownloadPreviewPolicyTest {
    @Test
    fun `video mime types are previewable regardless of extension`() {
        assertTrue(DownloadFilePolicy.isVideoFile("video/mp4", "clip.bin"))
        assertTrue(DownloadFilePolicy.isVideoFile("video/webm", "noext"))
    }

    @Test
    fun `audio mime types are previewable regardless of extension`() {
        assertTrue(DownloadFilePolicy.isAudioFile("audio/mpeg", "track.bin"))
        assertTrue(DownloadFilePolicy.isAudioFile("audio/mp4", "track.m4a"))
    }

    @Test
    fun `image mime types are previewable`() {
        assertTrue(DownloadFilePolicy.isImageFile("image/jpeg", "pic.dat"))
        assertTrue(DownloadFilePolicy.isImageFile("image/webp", "pic"))
    }

    @Test
    fun `known media extensions rescue blank or generic mime types`() {
        assertTrue(DownloadFilePolicy.isVideoFile("", "movie.mp4"))
        assertTrue(DownloadFilePolicy.isVideoFile("*/*", "movie.mkv"))
        assertTrue(DownloadFilePolicy.isVideoFile("application/octet-stream", "clip.webm"))
        assertTrue(DownloadFilePolicy.isAudioFile("", "song.flac"))
        assertTrue(DownloadFilePolicy.isImageFile("application/octet-stream", "photo.jpg"))
    }

    @Test
    fun `unrelated mime types never fall back to the extension`() {
        // A page or a document named like a video must not open in the player.
        assertFalse(DownloadFilePolicy.isVideoFile("text/html", "page.mp4"))
        assertFalse(DownloadFilePolicy.isVideoFile("application/pdf", "doc.mp4"))
        assertFalse(DownloadFilePolicy.isAudioFile("text/plain", "song.mp3"))
        assertFalse(DownloadFilePolicy.isImageFile("text/html", "photo.png"))
    }

    @Test
    fun `isPreviewableMediaFile covers every supported kind`() {
        assertTrue(DownloadFilePolicy.isPreviewableMediaFile("video/mp4", "a.mp4"))
        assertTrue(DownloadFilePolicy.isPreviewableMediaFile("audio/ogg", "a.ogg"))
        assertTrue(DownloadFilePolicy.isPreviewableMediaFile("image/png", "a.png"))
        assertFalse(DownloadFilePolicy.isPreviewableMediaFile("application/zip", "a.zip"))
        assertFalse(DownloadFilePolicy.isPreviewableMediaFile("", "unknown.xyz"))
    }
}
