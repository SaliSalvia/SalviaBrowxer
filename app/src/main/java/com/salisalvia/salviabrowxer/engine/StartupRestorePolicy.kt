package com.salisalvia.salviabrowxer.engine

/**
 * Decides whether the saved startup behaviour (continue / homepage) may replace the current tab
 * list.
 *
 * Both actions rebuild the tab list from scratch, which is only correct while the user has not
 * opened anything yet. An incoming share, search or view intent is handled before the persisted
 * session finishes loading, so applying the behaviour then would discard the page the user asked
 * for. Hidden behind a tiny pure policy so the rule is verifiable without a device.
 */
internal object StartupRestorePolicy {
    fun canApplyStartupBehavior(
        tabCount: Int,
        firstTabIsStartPage: Boolean,
    ): Boolean = tabCount == 1 && firstTabIsStartPage

    /**
     * Tabs that were opened while the persisted session was still loading and must therefore
     * survive the restore: every live tab except the pristine start-page placeholder.
     */
    fun <T> openedBeforeRestore(
        liveTabs: List<T>,
        initialTabId: String,
        id: (T) -> String,
        isStartPage: (T) -> Boolean,
    ): List<T> = liveTabs.filterNot { id(it) == initialTabId && isStartPage(it) }
}
