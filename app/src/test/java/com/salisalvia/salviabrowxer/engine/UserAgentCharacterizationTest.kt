package com.salisalvia.salviabrowxer.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterization test for the protected sign-in behaviour (CORE-NAV-02):
 * Google and other OAuth providers reject WebViews that advertise the `; wv)` token,
 * so every user agent this app applies must stay free of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserAgentCharacterizationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `desktop user agent is a clean chromium agent`() {
        val userAgent = WebViewConfigurator.resolveUserAgent(context, desktopMode = true)

        assertTrue("desktop agent must be Chromium-based, was: $userAgent", userAgent.contains("Chrome/"))
        assertTrue("desktop agent must request a desktop layout, was: $userAgent", userAgent.contains("X11"))
        assertFalse("desktop agent must not look like a desktop WebView, was: $userAgent", userAgent.contains("Android"))
        assertFalse("desktop agent must not carry the wv token, was: $userAgent", userAgent.contains("; wv)"))
    }

    @Test
    fun `mobile user agent keeps Chrome and drops the wv token`() {
        val userAgent = WebViewConfigurator.resolveUserAgent(context, desktopMode = false)

        assertTrue("mobile agent must not be blank", userAgent.isNotBlank())
        assertTrue("mobile agent must be Chromium-based, was: $userAgent", userAgent.contains("Chrome/"))
        assertFalse("mobile agent must not carry the wv token, was: $userAgent", userAgent.contains("; wv)"))
        assertFalse("mobile agent must not carry the legacy version token, was: $userAgent", userAgent.contains("Version/4.0"))
    }
}
