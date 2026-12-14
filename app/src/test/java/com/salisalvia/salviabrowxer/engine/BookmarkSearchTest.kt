package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkSearchTest {
    private val bookmarks =
        listOf(
            BookmarkEntity(id = 1, title = "Kotlin Docs", url = "https://kotlinlang.org/docs", category = "Dev"),
            BookmarkEntity(id = 2, title = "News", url = "https://example.com/news", category = "Reading"),
            BookmarkEntity(id = 3, title = "Kotlin Weekly", url = "https://weekly.example.com", category = "Reading"),
            BookmarkEntity(id = 4, title = "Folder", url = "", category = "General", isFolder = true),
        )

    @Test
    fun `blank query returns the whole library untouched`() {
        assertTrue(BookmarkSearch.apply(bookmarks, "   ") === bookmarks)
        assertEquals(bookmarks.map { it.id }, BookmarkSearch.apply(bookmarks, "").map { it.id })
    }

    @Test
    fun `search matches title url and category case insensitively`() {
        assertEquals(listOf(1L, 3L), BookmarkSearch.apply(bookmarks, "KOTLIN").map { it.id })
        assertEquals(listOf(2L, 3L), BookmarkSearch.apply(bookmarks, "reading").map { it.id })
        assertEquals(listOf(2L), BookmarkSearch.apply(bookmarks, "example.com/news").map { it.id })
    }

    @Test
    fun `no match returns an empty list`() {
        assertTrue(BookmarkSearch.apply(bookmarks, "no-such-bookmark").isEmpty())
        assertFalse(BookmarkSearch.matches(bookmarks[0], "weekly"))
    }

    @Test
    fun `result limit is applied and never drops below one`() {
        assertEquals(2, BookmarkSearch.apply(bookmarks, "kotlin", limit = 2).size)
        assertEquals(1, BookmarkSearch.apply(bookmarks, "kotlin", limit = 0).size)
    }

    @Test
    fun `search does not follow the turkish locale`() {
        // Under the Turkish locale "KIRALIK".lowercase() folds the dotted I to "ı" and would
        // stop matching "kiralik"; Locale.ROOT keeps the search locale-independent.
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("tr", "TR"))
            val turkish =
                listOf(
                    BookmarkEntity(id = 10, title = "kiralik ev", url = "https://ev.example", category = "Genel"),
                )
            assertTrue(BookmarkSearch.apply(turkish, "KIRALIK").isNotEmpty())
        } finally {
            java.util.Locale.setDefault(original)
        }
    }
}
}
