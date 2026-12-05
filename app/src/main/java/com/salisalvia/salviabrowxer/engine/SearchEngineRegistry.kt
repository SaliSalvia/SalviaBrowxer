package com.salisalvia.salviabrowxer.engine

import java.net.URLEncoder
import java.util.Locale

/**
 * A search engine definition in the OpenSearch style (Wave 2).
 *
 * [template] must contain [QUERY_PLACEHOLDER] (`{query}`) or the legacy [LEGACY_QUERY_PLACEHOLDER] (`%s`).
 * [keyword] enables omnibox shortcuts, e.g. `g android browser` searches Google for "android browser".
 */
data class SearchEngineDefinition(
    val id: String,
    val name: String,
    val template: String,
    val keyword: String = "",
    val suggestUrlTemplate: String = "",
    val isBuiltIn: Boolean = true,
) {
    val isValid: Boolean
        get() = template.contains(QUERY_PLACEHOLDER) || template.contains(LEGACY_QUERY_PLACEHOLDER)

    companion object {
        const val QUERY_PLACEHOLDER = "{query}"
        const val LEGACY_QUERY_PLACEHOLDER = "%s"
    }
}

/** Result of resolving an omnibox keyword shortcut. */
data class SearchShortcutResolution(
    val engine: SearchEngineDefinition,
    val query: String,
)

/**
 * Built-in search engines plus helpers to expand a query into a search URL, resolve
 * `keyword query` shortcuts and validate user-supplied custom engine templates.
 *
 * Pure Kotlin (no Android APIs) so it is unit-testable on the JVM.
 */
object SearchEngineRegistry {
    val builtIns: List<SearchEngineDefinition> =
        listOf(
            SearchEngineDefinition(
                id = "google",
                name = "Google",
                template = "https://www.google.com/search?q={query}",
                keyword = "g",
                suggestUrlTemplate = "https://suggestqueries.google.com/complete/search?client=firefox&q={query}",
            ),
            SearchEngineDefinition(
                id = "duckduckgo",
                name = "DuckDuckGo",
                template = "https://duckduckgo.com/?q={query}",
                keyword = "ddg",
                suggestUrlTemplate = "https://duckduckgo.com/ac/?q={query}&type=list",
            ),
            SearchEngineDefinition(
                id = "startpage",
                name = "Startpage",
                template = "https://www.startpage.com/sp/search?query={query}",
                keyword = "sp",
            ),
            SearchEngineDefinition(
                id = "bing",
                name = "Bing",
                template = "https://www.bing.com/search?q={query}",
                keyword = "b",
                suggestUrlTemplate = "https://api.bing.com/osjson.aspx?query={query}",
            ),
            SearchEngineDefinition(
                id = "brave",
                name = "Brave Search",
                template = "https://search.brave.com/search?q={query}",
                keyword = "br",
            ),
            SearchEngineDefinition(
                id = "wikipedia-fa",
                name = "ویکی‌پدیا (فارسی)",
                template = "https://fa.wikipedia.org/w/index.php?search={query}",
                keyword = "w",
            ),
            SearchEngineDefinition(
                id = "youtube",
                name = "YouTube",
                template = "https://www.youtube.com/results?search_query={query}",
                keyword = "yt",
            ),
        )

    fun byId(id: String): SearchEngineDefinition? = builtIns.firstOrNull { it.id == id }

    fun byKeyword(keyword: String): SearchEngineDefinition? =
        builtIns.firstOrNull { it.keyword.isNotEmpty() && it.keyword.equals(keyword, ignoreCase = true) }

    /**
     * Expands [query] into a search URL for [engine]. Returns an empty string when the
     * template has no query placeholder or the query is blank.
     */
    fun expand(
        engine: SearchEngineDefinition,
        query: String,
    ): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !engine.isValid) return ""
        val encoded = encode(trimmed)
        return engine.template
            .replace(SearchEngineDefinition.QUERY_PLACEHOLDER, encoded)
            .replace(SearchEngineDefinition.LEGACY_QUERY_PLACEHOLDER, encoded)
    }

    /**
     * Resolves a `keyword query` omnibox shortcut against [engines]. Returns null when the
     * input is not a shortcut (or the shortcut has no query), so the caller can fall back to
     * normal URL/search handling.
     *
     * A leading `!` is accepted as an alias for the keyword (`!g cats` == `g cats`).
     */
    fun resolveShortcut(
        input: String,
        engines: List<SearchEngineDefinition> = builtIns,
    ): SearchShortcutResolution? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val firstSpace = trimmed.indexOfFirst { it.isWhitespace() }
        if (firstSpace <= 0) return null
        val token = trimmed.substring(0, firstSpace).removePrefix("!").lowercase(Locale.ROOT)
        if (token.isEmpty()) return null
        val engine = engines.firstOrNull { it.keyword.isNotEmpty() && it.keyword.lowercase(Locale.ROOT) == token } ?: return null
        val query = trimmed.substring(firstSpace + 1).trim()
        if (query.isEmpty()) return null
        return SearchShortcutResolution(engine = engine, query = query)
    }

    /**
     * Builds a custom search engine from a user-supplied template. The template must contain
     * `{query}` (preferred) or `%s` and must be an http(s) URL. Returns null when invalid.
     */
    fun customEngine(
        name: String,
        template: String,
        keyword: String = "",
        id: String = "custom:${template.hashCode()}",
    ): SearchEngineDefinition? {
        val trimmedTemplate = template.trim()
        if (!trimmedTemplate.startsWith("https://") && !trimmedTemplate.startsWith("http://")) return null
        val candidate =
            SearchEngineDefinition(
                id = id,
                name = name.trim().ifEmpty { trimmedTemplate },
                template = trimmedTemplate,
                keyword = keyword.trim().removePrefix("!").lowercase(Locale.ROOT),
                isBuiltIn = false,
            )
        return candidate.takeIf { it.isValid }
    }

    /** True when [input] looks like a full search template rather than a keyword. */
    fun looksLikeTemplate(input: String): Boolean =
        (
            input.contains(SearchEngineDefinition.QUERY_PLACEHOLDER) ||
                input.contains(SearchEngineDefinition.LEGACY_QUERY_PLACEHOLDER)
        ) &&
            (input.startsWith("https://") || input.startsWith("http://"))

    private fun encode(query: String): String = runCatching { URLEncoder.encode(query, Charsets.UTF_8.name()) }.getOrDefault(query)
}
