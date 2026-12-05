package com.salisalvia.salviabrowxer.engine

import java.util.Locale

enum class OmniboxSuggestionKind {
    HISTORY,
    BOOKMARK,
    OPEN_TAB,
}

/** A candidate the omnibox may suggest, gathered from history, bookmarks and open tabs. */
data class OmniboxCandidate(
    val title: String,
    val url: String,
    val kind: OmniboxSuggestionKind,
    val visitedAt: Long = 0L,
    val isIncognito: Boolean = false,
)

data class OmniboxSuggestion(
    val title: String,
    val url: String,
    val kind: OmniboxSuggestionKind,
    val score: Int,
)

/**
 * Local-only omnibox completion (Wave 2). No network, no engine suggest endpoint: it ranks
 * the user's own history, bookmarks and open tabs so typing stays private by default.
 *
 * In incognito mode only incognito tabs of the current session are suggested, so private
 * browsing never leaks the regular profile's history or bookmarks.
 */
object OmniboxSuggestionProvider {
    const val DEFAULT_LIMIT = 8

    private const val SCORE_EXACT_URL = 1000
    private const val SCORE_HOST_EXACT = 900
    private const val SCORE_URL_PREFIX = 850
    private const val SCORE_HOST_PREFIX = 800
    private const val SCORE_TITLE_PREFIX = 700
    private const val SCORE_TITLE_WORD = 600
    private const val SCORE_TITLE_CONTAINS = 500
    private const val SCORE_URL_CONTAINS = 400
    private const val BONUS_OPEN_TAB = 120
    private const val BONUS_BOOKMARK = 60
    private const val MAX_RECENCY_BONUS = 50

    fun suggest(
        query: String,
        candidates: List<OmniboxCandidate>,
        limit: Int = DEFAULT_LIMIT,
        incognito: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): List<OmniboxSuggestion> {
        if (limit <= 0) return emptyList()
        val visible = candidates.filter { !incognito || (it.kind == OmniboxSuggestionKind.OPEN_TAB && it.isIncognito) }
        if (visible.isEmpty()) return emptyList()

        val normalizedQuery = PersianNormalizer.normalize(query)
        val rated =
            visible.mapNotNull { candidate ->
                val score = score(candidate, normalizedQuery, now)
                if (normalizedQuery.isNotEmpty() && score <= 0) {
                    null
                } else {
                    OmniboxSuggestion(
                        title = candidate.title.ifBlank { candidate.url },
                        url = candidate.url,
                        kind = candidate.kind,
                        score = score,
                    )
                }
            }

        return rated
            .sortedWith(
                compareByDescending<OmniboxSuggestion> { it.score }
                    .thenByDescending { kindPriority(it.kind) }
                    .thenBy { PersianNormalizer.normalize(it.title) },
            ).distinctBy { canonicalUrl(it.url) }
            .take(limit)
    }

    private fun score(
        candidate: OmniboxCandidate,
        query: String,
        now: Long,
    ): Int {
        var score = 0
        if (query.isNotEmpty()) {
            val url = PersianNormalizer.normalize(candidate.url)
            val title = PersianNormalizer.normalize(candidate.title)
            // Cheap reject before the host parse: every branch below needs the query somewhere in
            // the url or the title, and the host lookup dominates the cost of a large candidate list.
            score =
                if (!url.contains(query) && !title.contains(query)) {
                    0
                } else {
                    val host = hostOf(url)
                    when {
                        url == query || url == "$query/" -> SCORE_EXACT_URL
                        host == query -> SCORE_HOST_EXACT
                        url.startsWith(query) -> SCORE_URL_PREFIX
                        host.startsWith(query) -> SCORE_HOST_PREFIX
                        title.startsWith(query) -> SCORE_TITLE_PREFIX
                        title.split(' ', '.', '-', '_', '/').any { it.isNotEmpty() && it.startsWith(query) } -> SCORE_TITLE_WORD
                        title.contains(query) -> SCORE_TITLE_CONTAINS
                        url.contains(query) -> SCORE_URL_CONTAINS
                        else -> 0
                    }
                }
            if (score <= 0) return 0
        }

        score +=
            when (candidate.kind) {
                OmniboxSuggestionKind.OPEN_TAB -> BONUS_OPEN_TAB
                OmniboxSuggestionKind.BOOKMARK -> BONUS_BOOKMARK
                OmniboxSuggestionKind.HISTORY -> 0
            }

        if (candidate.visitedAt > 0L && now > candidate.visitedAt) {
            val ageHours = (now - candidate.visitedAt) / HOUR_MILLIS
            // Fresh entries get a small boost that fades out over roughly a week.
            val recency = (MAX_RECENCY_BONUS - ageHours.coerceAtMost(MAX_RECENCY_BONUS.toLong()).toInt()).coerceAtLeast(0)
            score += recency
        }
        return score
    }

    private fun kindPriority(kind: OmniboxSuggestionKind): Int =
        when (kind) {
            OmniboxSuggestionKind.OPEN_TAB -> 3
            OmniboxSuggestionKind.BOOKMARK -> 2
            OmniboxSuggestionKind.HISTORY -> 1
        }

    fun hostOf(url: String): String =
        runCatching { java.net.URI(url).host }
            .getOrNull()
            ?.lowercase(Locale.ROOT)
            ?.removePrefix("www.")
            .orEmpty()

    /** Stability key so the same page from history and tabs collapses into one row. */
    fun canonicalUrl(url: String): String {
        val trimmed = url.trim().removeSuffix("/")
        val schemeIndex = trimmed.indexOf("://")
        return if (schemeIndex >= 0) trimmed.lowercase(Locale.ROOT) else trimmed
    }

    private const val HOUR_MILLIS = 3_600_000L
}
