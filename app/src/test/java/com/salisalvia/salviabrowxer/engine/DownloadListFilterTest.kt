package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadListFilterTest {
    private fun download(
        id: Long,
        name: String = "video.mp4",
        status: String = "COMPLETED",
        quality: String = "720p",
        source: String = "https://example.com/watch",
    ) = DownloadEntity(
        id = id,
        fileName = name,
        url = "https://cdn.example.com/$name",
        sourcePageUrl = source,
        qualityLabel = quality,
        mimeType = "video/mp4",
        totalBytes = 100L,
        downloadedBytes = 100L,
        status = status,
    )

    private val all =
        listOf(
            download(1, "clip.mp4", "DOWNLOADING"),
            download(2, "song.m4a", "QUEUED", quality = "audio"),
            download(3, "film.mp4", "PAUSED"),
            download(4, "movie.mp4", "COMPLETED", source = "https://vimeo.com/1"),
            download(5, "broken.mp4", "FAILED"),
            download(6, "gone.mp4", "CANCELLED"),
        )

    @Test
    fun `active groups downloading and queued`() {
        assertEquals(listOf(1L, 2L), DownloadListFilter.apply(all, DownloadStatusFilter.ACTIVE).map { it.id })
    }

    @Test
    fun `completed and failed filters are exclusive`() {
        assertEquals(listOf(4L), DownloadListFilter.apply(all, DownloadStatusFilter.COMPLETED).map { it.id })
        assertEquals(listOf(5L, 6L), DownloadListFilter.apply(all, DownloadStatusFilter.FAILED).map { it.id })
        assertEquals(listOf(3L), DownloadListFilter.apply(all, DownloadStatusFilter.PAUSED).map { it.id })
    }

    @Test
    fun `all filter keeps every record and the original order`() {
        assertEquals(all.map { it.id }, DownloadListFilter.apply(all).map { it.id })
        assertTrue(DownloadListFilter.apply(all, DownloadStatusFilter.ALL, "   ") === all)
    }

    @Test
    fun `search matches name quality and source page case insensitively`() {
        assertEquals(listOf(4L), DownloadListFilter.apply(all, query = "VIMEO").map { it.id })
        assertEquals(listOf(2L), DownloadListFilter.apply(all, query = "audio").map { it.id })
        assertEquals(listOf(2L), DownloadListFilter.apply(all, query = " .M4A").map { it.id })
        assertTrue(DownloadListFilter.apply(all, query = "nothing-like-this").isEmpty())
    }

    @Test
    fun `search and status filter combine`() {
        assertEquals(
            listOf(1L),
            DownloadListFilter.apply(all, DownloadStatusFilter.ACTIVE, "clip").map { it.id },
        )
        assertTrue(DownloadListFilter.apply(all, DownloadStatusFilter.COMPLETED, "clip").isEmpty())
    }

    @Test
    fun `counts cover every filter and stay stable`() {
        val counts = DownloadListFilter.counts(all)
        assertEquals(all.size, counts[DownloadStatusFilter.ALL])
        assertEquals(2, counts[DownloadStatusFilter.ACTIVE])
        assertEquals(1, counts[DownloadStatusFilter.PAUSED])
        assertEquals(1, counts[DownloadStatusFilter.COMPLETED])
        assertEquals(2, counts[DownloadStatusFilter.FAILED])
    }

    @Test
    fun `status matching normalizes case and whitespace`() {
        assertTrue(DownloadListFilter.matchesStatus(" completed ", DownloadStatusFilter.COMPLETED))
        assertFalse(DownloadListFilter.matchesStatus("CANCELLED", DownloadStatusFilter.COMPLETED))
        assertFalse(DownloadListFilter.matchesStatus("", DownloadStatusFilter.ACTIVE))
    }

    @Test
    fun `an unknown status stays visible under all and outside every bucket`() {
        // Older installs or manual imports may hold statuses this version never writes; they
        // must not disappear from the library, only from the specialized chips.
        val legacy = download(7, "legacy.mp4", "PENDING")
        assertEquals(listOf(7L), DownloadListFilter.apply(listOf(legacy)).map { it.id })
        DownloadStatusFilter.entries
            .filterNot { it == DownloadStatusFilter.ALL }
            .forEach { filter ->
                assertTrue(DownloadListFilter.apply(listOf(legacy), filter).isEmpty())
            }
    }

    @Test
    fun `status matching does not follow the turkish locale`() {
        // Turkish uppercases "i" to "İ" and lowercases "I" to "ı", which would break matching
        // the persisted statuses and file names; Locale.ROOT must win regardless of locale.
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("tr", "TR"))
            assertTrue(DownloadListFilter.matchesStatus("downloading", DownloadStatusFilter.ACTIVE))
            assertEquals(listOf(3L), DownloadListFilter.apply(all, query = "FILM").map { it.id })
        } finally {
            java.util.Locale.setDefault(original)
        }
    }
}
