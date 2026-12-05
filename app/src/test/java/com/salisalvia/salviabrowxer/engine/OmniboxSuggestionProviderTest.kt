package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniboxSuggestionProviderTest {
    private val now = 1_800_000_000_000L

    private fun history(
        title: String,
        url: String,
        hoursAgo: Long = 1,
    ) = OmniboxCandidate(
        title = title,
        url = url,
        kind = OmniboxSuggestionKind.HISTORY,
        visitedAt = now - hoursAgo * 3_600_000L,
    )

    @Test
    fun `exact host match ranks above a title substring`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "github",
                candidates =
                    listOf(
                        history("My github snippets", "https://blog.example.com/github-tips"),
                        history("GitHub", "https://github.com"),
                    ),
                now = now,
            )
        assertEquals("https://github.com", results.first().url)
    }

    @Test
    fun `open tabs get a bonus over identical history entries`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "kotlin",
                candidates =
                    listOf(
                        history("Kotlin", "https://kotlinlang.org"),
                        OmniboxCandidate("Kotlin", "https://kotlinlang.org", OmniboxSuggestionKind.OPEN_TAB),
                    ),
                now = now,
            )
        assertEquals(1, results.size)
        assertEquals(OmniboxSuggestionKind.OPEN_TAB, results.first().kind)
    }

    @Test
    fun `duplicate urls collapse into a single suggestion`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "example",
                candidates =
                    listOf(
                        history("Example", "https://example.com/"),
                        history("Example again", "https://example.com"),
                    ),
                now = now,
            )
        assertEquals(1, results.size)
    }

    @Test
    fun `non matching candidates are dropped`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "wikipedia",
                candidates = listOf(history("Kotlin", "https://kotlinlang.org")),
                now = now,
            )
        assertTrue(results.isEmpty())
    }

    @Test
    fun `incognito hides regular history and bookmarks but keeps incognito tabs`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "example",
                candidates =
                    listOf(
                        history("Example", "https://example.com"),
                        OmniboxCandidate("Secret", "https://example.org/secret", OmniboxSuggestionKind.OPEN_TAB, isIncognito = true),
                    ),
                incognito = true,
                now = now,
            )
        assertEquals(1, results.size)
        assertEquals("https://example.org/secret", results.first().url)
    }

    @Test
    fun `blank query returns recent entries up to the limit`() {
        val candidates =
            listOf(
                history("One", "https://one.example", hoursAgo = 1),
                history("Two", "https://two.example", hoursAgo = 30),
                history("Three", "https://three.example", hoursAgo = 60),
            )
        val results = OmniboxSuggestionProvider.suggest(query = "", candidates = candidates, limit = 2, now = now)
        assertEquals(2, results.size)
        assertEquals("https://one.example", results.first().url)
    }

    @Test
    fun `uppercase urls still match on their host`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "example.com",
                candidates = listOf(history("Docs", "HTTPS://EXAMPLE.COM/Docs")),
                now = now,
            )
        assertEquals(1, results.size)
    }

    @Test
    fun `the ranked list stays bounded for a large candidate list`() {
        val candidates =
            (1..5_000).map { index ->
                history("Example $index", "https://example.com/page$index", hoursAgo = index.toLong())
            }
        val results =
            OmniboxSuggestionProvider.suggest(query = "example", candidates = candidates, limit = 8, now = now)
        assertEquals(8, results.size)
    }

    @Test
    fun `path prefix match is found`() {
        val results =
            OmniboxSuggestionProvider.suggest(
                query = "example.com/docs",
                candidates = listOf(history("Docs", "https://example.com/docs/start")),
                now = now,
            )
        assertEquals(1, results.size)
    }
}
