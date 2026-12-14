package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The startup behaviour (continue / homepage) rebuilds the tab list, so it may only run on the
 * untouched initial session. Every other state means the user already has a tab to keep.
 */
class StartupRestorePolicyTest {
    @Test
    fun `untouched start page allows the startup behaviour`() {
        assertTrue(StartupRestorePolicy.canApplyStartupBehavior(tabCount = 1, firstTabIsStartPage = true))
    }

    @Test
    fun `a tab opened from an intent blocks the startup behaviour`() {
        assertFalse(StartupRestorePolicy.canApplyStartupBehavior(tabCount = 2, firstTabIsStartPage = true))
    }

    @Test
    fun `a start page that already navigated blocks the startup behaviour`() {
        assertFalse(StartupRestorePolicy.canApplyStartupBehavior(tabCount = 1, firstTabIsStartPage = false))
    }

    @Test
    fun `an empty tab list never consumes a startup behaviour`() {
        assertFalse(StartupRestorePolicy.canApplyStartupBehavior(tabCount = 0, firstTabIsStartPage = false))
    }

    // --- Tabs that arrived while the persisted session was still loading ---

    private data class TabStub(
        val id: String,
        val isStartPage: Boolean = false,
        val url: String = "",
    )

    @Test
    fun `opened before restore keeps the intent tab and drops the pristine start page`() {
        val live = listOf(TabStub("start", isStartPage = true), TabStub("intent", url = "https://example.com"))
        val kept = StartupRestorePolicy.openedBeforeRestore(live, "start", { it.id }, { it.isStartPage })
        assertEquals(listOf("intent"), kept.map { it.id })
    }

    @Test
    fun `opened before restore is empty when only the placeholder remains`() {
        val live = listOf(TabStub("start", isStartPage = true))
        val kept = StartupRestorePolicy.openedBeforeRestore(live, "start", { it.id }, { it.isStartPage })
        assertTrue(kept.isEmpty())
    }

    @Test
    fun `opened before restore keeps several intent tabs in order`() {
        val live =
            listOf(
                TabStub("start", isStartPage = true),
                TabStub("first", url = "https://first.example"),
                TabStub("second", url = "https://second.example"),
            )
        val kept = StartupRestorePolicy.openedBeforeRestore(live, "start", { it.id }, { it.isStartPage })
        assertEquals(listOf("first", "second"), kept.map { it.id })
    }

    @Test
    fun `opened before restore keeps the start page once it navigated away`() {
        val live = listOf(TabStub("start", isStartPage = false, url = "https://first.example"))
        // A navigated start page is no longer the pristine placeholder, so it must survive.
        val kept = StartupRestorePolicy.openedBeforeRestore(live, "start", { it.id }, { it.isStartPage })
        assertEquals(listOf("start"), kept.map { it.id })
    }
}
