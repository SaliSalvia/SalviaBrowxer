package com.salisalvia.salviabrowxer.engine

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The rename path carries all the data-integrity rules for finished downloads: it must never
 * replace an existing file, never escape the app's download folder, and must hand back the
 * values the record has to store (the effective name and, for legacy files, the new URI).
 */
@RunWith(RobolectricTestRunner::class)
class DownloadFileAccessTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val downloadDir: File =
        File(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
            DownloadFileAccess.DOWNLOAD_FOLDER,
        ).apply { mkdirs() }

    private fun publishedFile(
        name: String,
        content: String = "payload-$name",
    ): File {
        downloadDir.mkdirs()
        return File(downloadDir, name).apply { writeText(content) }
    }

    @Test
    fun `legacy rename renames the file and returns the new file provider uri`() {
        val original = publishedFile("old.mp4")
        val storedUri = DownloadFileAccess.shareableUriForFile(context, original).toString()

        val renamed = DownloadFileAccess.renamePublishedFile(context, storedUri, "renamed.mp4")

        assertEquals("renamed.mp4", renamed?.fileName)
        assertFalse(File(downloadDir, "old.mp4").exists())
        assertTrue(File(downloadDir, "renamed.mp4").exists())
        // The record must follow the file: the returned URI names the renamed file.
        assertEquals("renamed.mp4", Uri.parse(renamed!!.storedUri).lastPathSegment)
        assertNotEquals(storedUri, renamed.storedUri)
    }

    @Test
    fun `rename onto an existing file fails instead of replacing it`() {
        val original = publishedFile("old.mp4", "original")
        val innocent = publishedFile("target.mp4", "do-not-destroy")
        val storedUri = DownloadFileAccess.shareableUriForFile(context, original).toString()

        val renamed = DownloadFileAccess.renamePublishedFile(context, storedUri, "target.mp4")

        // POSIX rename() would have silently replaced the destination; refuse instead.
        assertNull(renamed)
        assertTrue(original.exists())
        assertEquals("do-not-destroy", innocent.readText())
    }

    @Test
    fun `path traversal in the requested name is rejected`() {
        val original = publishedFile("old.mp4")
        val storedUri = DownloadFileAccess.shareableUriForFile(context, original).toString()

        assertNull(DownloadFileAccess.renamePublishedFile(context, storedUri, "../escape.mp4"))
        assertTrue(original.exists())
    }

    @Test
    fun `blank requested name is rejected`() {
        val original = publishedFile("old.mp4")
        val storedUri = DownloadFileAccess.shareableUriForFile(context, original).toString()

        assertNull(DownloadFileAccess.renamePublishedFile(context, storedUri, "   "))
        assertTrue(original.exists())
    }

    @Test
    fun `a file outside the download folder is never renamed`() {
        val outside = File(context.filesDir, "outside.mp4").apply { writeText("outside") }
        val storedUri = Uri.fromFile(outside).toString()

        assertNull(DownloadFileAccess.renamePublishedFile(context, storedUri, "moved.mp4"))
        assertTrue(outside.exists())
    }

    @Test
    fun `a foreign content authority fails closed`() {
        // The app owns only its own MediaStore rows; a resolver update the provider rejects
        // must surface as "not renamed" rather than as a half-applied state.
        val foreignUri = Uri.parse("content://media/external/downloads/12345").toString()

        assertNull(DownloadFileAccess.renamePublishedFile(context, foreignUri, "renamed.mp4"))
    }

    @Test
    fun `a missing stored uri fails closed`() {
        assertNull(DownloadFileAccess.renamePublishedFile(context, "", "renamed.mp4"))
    }
}
