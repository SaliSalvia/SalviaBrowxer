package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import java.util.Locale

/** Which download states the downloads screen shows. */
enum class DownloadStatusFilter {
    ALL,
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED,
}

/**
 * Pure filtering for the downloads library: a status filter plus a case-insensitive text
 * search over the file name, quality label and source page. Order is preserved, so the
 * newest-first order of the database stays intact. Nothing here performs I/O.
 */
object DownloadListFilter {
    fun matchesStatus(
        status: String,
        filter: DownloadStatusFilter,
    ): Boolean {
        // Locale.ROOT, not the default locale: a Turkish "i" would otherwise uppercase to
        // "İ" and stop matching the persisted lowercase statuses.
        val normalized = status.trim().uppercase(Locale.ROOT)
        return when (filter) {
            DownloadStatusFilter.ALL -> true

            DownloadStatusFilter.ACTIVE -> normalized == "DOWNLOADING" || normalized == "QUEUED"

            DownloadStatusFilter.PAUSED -> normalized == "PAUSED"

            DownloadStatusFilter.COMPLETED -> normalized == "COMPLETED"

            // Cancelled records are dead ends too, so they group with failures.
            DownloadStatusFilter.FAILED -> normalized == "FAILED" || normalized == "CANCELLED"
        }
    }

    fun apply(
        downloads: List<DownloadEntity>,
        filter: DownloadStatusFilter = DownloadStatusFilter.ALL,
        query: String = "",
    ): List<DownloadEntity> {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (filter == DownloadStatusFilter.ALL && needle.isEmpty()) return downloads
        return downloads.filter { download ->
            matchesStatus(download.status, filter) &&
                (needle.isEmpty() || haystack(download).contains(needle))
        }
    }

    /** Number of records each filter would show, for chip badges. */
    fun counts(downloads: List<DownloadEntity>): Map<DownloadStatusFilter, Int> =
        DownloadStatusFilter.entries.associateWith { filter ->
            downloads.count { matchesStatus(it.status, filter) }
        }

    private fun haystack(download: DownloadEntity): String =
        buildString {
            append(download.fileName)
            append('\n')
            append(download.qualityLabel)
            append('\n')
            append(download.sourcePageUrl)
        }.lowercase(Locale.ROOT)
}
