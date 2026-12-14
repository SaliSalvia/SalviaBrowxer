package com.salisalvia.salviabrowxer.engine

/** Title/URL matching for the tab switcher search field. */
object TabQuery {
    /** Returns true when the tab title or URL contains [query]; a blank query matches all tabs. */
    fun matches(
        title: String,
        url: String,
        query: String,
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return title.contains(trimmed, ignoreCase = true) || url.contains(trimmed, ignoreCase = true)
    }
}
