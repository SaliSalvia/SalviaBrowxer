package com.salisalvia.salviabrowxer.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization test for the private-tab bookmark guard: `BrowserViewModel` refuses to
 * write bookmarks when the active tab is incognito, and that decision is the pure property
 * [BrowserTab.canBookmark] covered here.
 */
class BrowserTabBookmarkPolicyTest {
    @Test
    fun `private tabs never allow bookmarks`() {
        assertFalse(BrowserTab(isIncognito = true).canBookmark)
        assertFalse(BrowserTab(isIncognito = true, url = "https://example.test").canBookmark)
    }

    @Test
    fun `regular tabs allow bookmarks`() {
        assertTrue(BrowserTab().canBookmark)
        assertTrue(BrowserTab(isIncognito = false, url = "https://example.test").canBookmark)
    }

    @Test
    fun `leaving private mode re-enables bookmarks`() {
        val privateTab = BrowserTab(isIncognito = true)

        assertFalse(privateTab.canBookmark)
        assertTrue(privateTab.copy(isIncognito = false).canBookmark)
    }
}
