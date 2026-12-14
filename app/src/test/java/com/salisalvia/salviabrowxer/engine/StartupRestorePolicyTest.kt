package com.salisalvia.salviabrowxer.engine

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
}
