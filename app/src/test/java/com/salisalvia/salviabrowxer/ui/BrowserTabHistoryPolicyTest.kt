package com.salisalvia.salviabrowxer.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization test for the private-tab history guard: `BrowserViewModel` skips
 * recording history when the active tab is incognito, and that decision is the pure
 * property [BrowserTab.canRecordHistory] covered here.
 */
class BrowserTabHistoryPolicyTest {
    @Test
    fun `private tabs never record history`() {
        assertFalse(BrowserTab(isIncognito = true).canRecordHistory)
        assertFalse(BrowserTab(isIncognito = true, url = "https://example.test").canRecordHistory)
    }

    @Test
    fun `regular tabs record history`() {
        assertTrue(BrowserTab().canRecordHistory)
        assertTrue(BrowserTab(isIncognito = false, url = "https://example.test").canRecordHistory)
    }

    @Test
    fun `leaving private mode re-enables history`() {
        val privateTab = BrowserTab(isIncognito = true)

        assertFalse(privateTab.canRecordHistory)
        assertTrue(privateTab.copy(isIncognito = false).canRecordHistory)
    }
}
