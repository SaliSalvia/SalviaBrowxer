package com.salisalvia.salviabrowxer.engine

/**
 * Decides which background tab WebViews may stay alive.
 *
 * Extracted from `BrowserViewModel` so the eviction rule — the part that decides whether a
 * background tab keeps rendering or is hibernated to free memory — is unit-testable without a
 * device. The rule itself is unchanged: the active tab is always retained, at least one
 * background tab may stay live (so switching back and forth does not reload), and anything
 * older than that in MRU order is evicted.
 */
internal object TabRetentionPolicy {
    /**
     * @param mruOrder tab IDs from most to least recently used.
     * @param liveTabIds IDs that currently own a live WebView.
     * @param activeTabId the tab the user is looking at; never evicted.
     * @param maxLiveWebViews configured cap on simultaneously live WebViews.
     * @return tab IDs to hibernate, oldest first.
     */
    fun evictableTabs(
        mruOrder: List<String>,
        liveTabIds: Set<String>,
        activeTabId: String,
        maxLiveWebViews: Int,
    ): List<String> {
        // The cap counts the active tab too, but a cap of 1 must not mean "no background ever":
        // one background WebView keeps tab switching instant and mirrors the previous behaviour.
        val allowedBackground = (maxLiveWebViews - 1).coerceAtLeast(1)
        val background =
            mruOrder
                .distinct()
                .filter { it in liveTabIds && it != activeTabId }
        return if (background.size > allowedBackground) {
            background.drop(allowedBackground)
        } else {
            emptyList()
        }
    }

    /**
     * Which tab becomes active after [closedTabId] goes away. The previous implementation picked
     * the last tab; keeping that rule here makes the behaviour explicit and testable.
     */
    fun nextActiveTab(
        remainingTabIds: List<String>,
        closedTabId: String,
        currentActiveId: String,
    ): String? {
        if (remainingTabIds.isEmpty()) return null
        return if (currentActiveId == closedTabId) remainingTabIds.last() else currentActiveId
    }
}
