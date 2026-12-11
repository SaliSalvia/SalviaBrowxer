package com.salisalvia.salviabrowxer

import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the startup flag that keeps Compose focus search off detached layout nodes (b/469958424). */
@OptIn(ExperimentalComposeUiApi::class)
class ComposeUiWorkaroundsTest {
    @After
    fun restoreDefault() {
        ComposeUiFlags.isBypassUnfocusableComposeViewEnabled = true
    }

    @Test
    fun `workaround turns off focus search through unfocusable compose views`() {
        ComposeUiFlags.isBypassUnfocusableComposeViewEnabled = true

        SalviaApplication.applyComposeUiWorkarounds()

        assertFalse(ComposeUiFlags.isBypassUnfocusableComposeViewEnabled)
    }

    @Test
    fun `compose default is on so the workaround is still needed`() {
        assertTrue(ComposeUiFlags.isBypassUnfocusableComposeViewEnabled)
    }
}
