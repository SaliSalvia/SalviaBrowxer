package com.salisalvia.salviabrowxer.engine

/**
 * Bounded, short-lived, per-tab capture of non-credential metadata from real WebView
 * subresource requests. It is promoted to media evidence only after URL or MIME
 * detection independently identifies the resource as media.
 */
class MediaRequestHeaderStore(
    private val maxEntriesPerTab: Int = 160,
    private val maxTabs: Int = 8,
    private val ttlMs: Long = 10 * 60 * 1000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(
        val origin: String,
        val headers: Map<String, String>,
        val capturedAt: Long,
        val isMediaEvidence: Boolean,
    )

    private val lock = Any()
    private val tabs = LinkedHashMap<String, LinkedHashMap<String, Entry>>()

    fun capture(
        tabId: String,
        url: String,
        method: String,
        isMainFrame: Boolean,
        headers: Map<String, String>,
        mediaEvidence: Boolean,
    ) {
        if (tabId.isBlank() || isMainFrame) return
        val origin = MediaRequestHeaderPolicy.originForUrl(url) ?: return
        val normalizedMethod = method.uppercase()
        val platformOrigin = PlatformAuthHeaderPolicy.allowedHeaderNamesForOrigin(origin).isNotEmpty()
        // Metadata from GET/HEAD only; platform API POST traffic is also observed because
        // that is where Instagram/X attach their app-id and CSRF headers.
        val methodAllowed =
            normalizedMethod in setOf("GET", "HEAD") || (normalizedMethod == "POST" && platformOrigin)
        if (!methodAllowed) return
        val safe = MediaRequestHeaderPolicy.sanitize(headers, origin)
        if (safe.isEmpty()) return
        val now = clock()
        synchronized(lock) {
            purgeExpired(now)
            val entries = tabs.getOrPut(tabId) { LinkedHashMap() }
            val previous = entries[url]
            entries[url] =
                Entry(
                    origin = origin,
                    headers = MediaRequestHeaderPolicy.sanitize(previous?.headers.orEmpty() + safe, origin),
                    capturedAt = now,
                    isMediaEvidence = mediaEvidence || previous?.isMediaEvidence == true,
                )
            while (entries.size > maxEntriesPerTab) {
                val iterator = entries.entries.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                }
            }
            while (tabs.size > maxTabs) {
                val iterator = tabs.entries.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                }
            }
        }
    }

    /** Promote a previously observed request once MIME/URL evidence confirms media. */
    fun markMedia(
        tabId: String,
        url: String,
    ) {
        synchronized(lock) {
            purgeExpired(clock())
            val entry = tabs[tabId]?.get(url) ?: return
            tabs[tabId]?.set(url, entry.copy(capturedAt = clock(), isMediaEvidence = true))
        }
    }

    /**
     * Snapshot only origins with independently observed media requests. The selected
     * media origin must be present; unrelated page-resource origins are never exported.
     */
    fun snapshot(
        tabId: String,
        selectedMediaUrl: String,
    ): Map<String, Map<String, String>> {
        val selectedOrigin = MediaRequestHeaderPolicy.originForUrl(selectedMediaUrl) ?: return emptyMap()
        synchronized(lock) {
            purgeExpired(clock())
            val entries =
                tabs[tabId]
                    ?.values
                    .orEmpty()
                    .filter { it.isMediaEvidence && it.headers.isNotEmpty() }
            if (entries.none { it.origin == selectedOrigin }) return emptyMap()

            // Prefer the exact selected resource's observed headers. A later HLS/DASH
            // segment on the same origin may use a different Accept value and must not
            // silently replace the manifest/direct-resource context.
            val exactSelected =
                tabs[tabId]
                    ?.get(selectedMediaUrl)
                    ?.takeIf { it.isMediaEvidence && it.origin == selectedOrigin && it.headers.isNotEmpty() }
                    ?.headers
            val grouped =
                entries
                    .groupBy { it.origin }
                    .mapValues { (origin, values) ->
                        // groupBy never yields an empty group, but maxByOrNull returns
                        // nullable: degrade to no headers instead of an NPE if that invariant
                        // is ever broken by a future change.
                        MediaRequestHeaderPolicy.sanitize(
                            values.maxByOrNull { it.capturedAt }?.headers ?: emptyMap(),
                            origin,
                        )
                    }
            val selectedHeaders =
                MediaRequestHeaderPolicy.sanitize(
                    exactSelected ?: grouped[selectedOrigin].orEmpty(),
                    selectedOrigin,
                )
            val otherOrigins = grouped.keys.filter { it != selectedOrigin }.sorted()
            val orderedOrigins = listOf(selectedOrigin) + otherOrigins
            return orderedOrigins
                .take(8)
                .associateWith { origin ->
                    MediaRequestHeaderPolicy.sanitize(
                        if (origin == selectedOrigin) selectedHeaders else grouped[origin].orEmpty(),
                        origin,
                    )
                }.filterValues { it.isNotEmpty() }
        }
    }

    /**
     * Platform authentication headers (Instagram / X / FC2) captured for the selected
     * URL's own origin. Unlike [snapshot] this does not require media evidence on that
     * origin, because the page's API traffic is where the tokens appear; the result is
     * still restricted to the platform allow-list and to that exact origin.
     */
    fun platformAuthSnapshot(
        tabId: String,
        url: String,
    ): Map<String, Map<String, String>> {
        val origin = MediaRequestHeaderPolicy.originForUrl(url)
        val eligible = origin != null && PlatformAuthHeaderPolicy.allowedHeaderNamesForOrigin(origin).isNotEmpty()
        if (!eligible || origin == null) return emptyMap()
        synchronized(lock) {
            purgeExpired(clock())
            val merged = linkedMapOf<String, String>()
            tabs[tabId]
                ?.values
                ?.filter { it.origin == origin }
                ?.sortedBy { it.capturedAt }
                ?.forEach { entry -> merged.putAll(PlatformAuthHeaderPolicy.sanitize(origin, entry.headers)) }
            return if (merged.isEmpty()) emptyMap() else mapOf(origin to merged)
        }
    }

    /**
     * Download/probe context for [url]: media-evidenced metadata for every relevant origin
     * plus platform auth headers for the selected origin itself.
     */
    fun snapshotForDownload(
        tabId: String,
        url: String,
    ): Map<String, Map<String, String>> {
        val base = snapshot(tabId, url)
        val auth = platformAuthSnapshot(tabId, url)
        if (auth.isEmpty()) return base
        val merged = linkedMapOf<String, MutableMap<String, String>>()
        base.forEach { (origin, headers) -> merged[origin] = headers.toMutableMap() }
        auth.forEach { (origin, headers) ->
            merged.getOrPut(origin) { linkedMapOf() }.putAll(headers)
        }
        return merged.mapValues { (origin, headers) -> MediaRequestHeaderPolicy.sanitize(headers, origin) }
    }

    fun clearTab(tabId: String) {
        synchronized(lock) { tabs.remove(tabId) }
    }

    fun clearTabs(tabIds: Collection<String>) {
        synchronized(lock) { tabIds.forEach(tabs::remove) }
    }

    /** Removes all transient request metadata when browsing data is cleared. */
    fun clearAll() {
        synchronized(lock) { tabs.clear() }
    }

    private fun purgeExpired(now: Long) {
        val tabsIterator = tabs.entries.iterator()
        while (tabsIterator.hasNext()) {
            val entries = tabsIterator.next().value
            entries.entries.removeAll { now - it.value.capturedAt > ttlMs }
            if (entries.isEmpty()) tabsIterator.remove()
        }
    }
}
