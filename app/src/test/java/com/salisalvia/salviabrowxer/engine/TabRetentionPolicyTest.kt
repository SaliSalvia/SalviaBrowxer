package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the WebView eviction rule extracted from BrowserViewModel: the active tab always lives,
 * at least one background tab stays live, and everything older in MRU order is hibernated.
 */
class TabRetentionPolicyTest {
    @Test
    fun `no live webviews means nothing to evict`() {
        assertEquals(
            emptyList<String>(),
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("a", "b"),
                liveTabIds = emptySet(),
                activeTabId = "a",
                maxLiveWebViews = 3,
            ),
        )
    }

    @Test
    fun `tabs within the cap are all retained`() {
        assertEquals(
            emptyList<String>(),
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("a", "b", "c"),
                liveTabIds = setOf("a", "b", "c"),
                activeTabId = "a",
                maxLiveWebViews = 4,
            ),
        )
    }

    @Test
    fun `oldest background tabs are evicted first`() {
        // maxLiveWebViews = 3 keeps the active tab plus the two most recent background tabs.
        assertEquals(
            listOf("d"),
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("a", "b", "c", "d"),
                liveTabIds = setOf("a", "b", "c", "d"),
                activeTabId = "a",
                maxLiveWebViews = 3,
            ),
        )
    }

    @Test
    fun `active tab is never evicted even when it is least recently used`() {
        val evicted =
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("b", "c", "a"),
                liveTabIds = setOf("a", "b", "c"),
                activeTabId = "a",
                maxLiveWebViews = 2,
            )
        assertEquals(listOf("c"), evicted)
        assertTrue("a" !in evicted)
    }

    @Test
    fun `cap of one still keeps a single background tab`() {
        assertEquals(
            listOf("c"),
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("a", "b", "c"),
                liveTabIds = setOf("a", "b", "c"),
                activeTabId = "a",
                maxLiveWebViews = 1,
            ),
        )
    }

    @Test
    fun `duplicate mru entries do not inflate the live count`() {
        assertEquals(
            emptyList<String>(),
            TabRetentionPolicy.evictableTabs(
                mruOrder = listOf("a", "b", "b", "a"),
                liveTabIds = setOf("a", "b"),
                activeTabId = "a",
                maxLiveWebViews = 5,
            ),
        )
    }

    @Test
    fun `closing the active tab falls back to the last remaining tab`() {
        assertEquals(
            "c",
            TabRetentionPolicy.nextActiveTab(
                remainingTabIds = listOf("a", "b", "c"),
                closedTabId = "b",
                currentActiveId = "b",
            ),
        )
    }

    @Test
    fun `closing a background tab keeps the active tab`() {
        assertEquals(
            "a",
            TabRetentionPolicy.nextActiveTab(
                remainingTabIds = listOf("a", "c"),
                closedTabId = "b",
                currentActiveId = "a",
            ),
        )
    }

    @Test
    fun `closing the last tab reports that a replacement is needed`() {
        assertNull(
            TabRetentionPolicy.nextActiveTab(
                remainingTabIds = emptyList(),
                closedTabId = "a",
                currentActiveId = "a",
            ),
        )
    }
}
