package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabQueryTest {
    @Test
    fun `blank query matches every tab`() {
        assertTrue(TabQuery.matches("Example", "https://example.com", "   "))
    }

    @Test
    fun `query matches the title without case sensitivity`() {
        assertTrue(TabQuery.matches("Salvia Browser", "https://example.com", "salvia"))
    }

    @Test
    fun `query matches the url`() {
        assertTrue(TabQuery.matches("Docs", "https://developer.android.com/guide", "android.com"))
    }

    @Test
    fun `query is trimmed before matching`() {
        assertTrue(TabQuery.matches("News", "https://news.example", "  news  "))
    }

    @Test
    fun `unrelated query does not match`() {
        assertFalse(TabQuery.matches("Salvia", "https://example.com", "kotlin"))
    }
}
