package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import java.util.Locale

/**
 * Pure, offline search over the bookmark library. Matches the title, the URL and the category
 * with a case-insensitive substring test. Order is preserved so the caller keeps the order the
 * database returned. Nothing here performs I/O.
 */
object BookmarkSearch {
    const val MAX_RESULTS = 500

    fun matches(
        bookmark: BookmarkEntity,
        query: String,
    ): Boolean {
        // Locale.ROOT: Turkish case rules would fold "i" to "İ" and break matching.
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return true
        return haystack(bookmark).contains(needle)
    }

    fun apply(
        bookmarks: List<BookmarkEntity>,
        query: String,
        limit: Int = MAX_RESULTS,
    ): List<BookmarkEntity> {
        if (query.isBlank()) return bookmarks
        return bookmarks.filter { matches(it, query) }.take(limit.coerceAtLeast(1))
    }

    private fun haystack(bookmark: BookmarkEntity): String =
        buildString {
            append(bookmark.title)
            append('\n')
            append(bookmark.url)
            append('\n')
            append(bookmark.category)
        }.lowercase(Locale.ROOT)
}
