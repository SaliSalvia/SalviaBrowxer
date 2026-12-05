package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerSiteSettingsTest {
    private val global =
        BrowserSettings(
            javaScriptEnabled = false,
            adBlockEnabled = false,
            textZoomPercent = 120,
        )

    @Test
    fun `hosts are normalized from urls, ports and www prefixes`() {
        assertEquals("example.com", PerSiteSettings.normalizeHost("https://WWW.Example.com/path?q=1"))
        assertEquals("example.com", PerSiteSettings.normalizeHost("example.com"))
        assertEquals("example.com", PerSiteSettings.normalizeHost("Http://example.com.:8080/x"))
        assertEquals("[::1]", PerSiteSettings.normalizeHost("http://[::1]:8080/"))
        assertEquals("", PerSiteSettings.normalizeHost("   "))
        assertEquals("", PerSiteSettings.normalizeHost(null))
    }

    @Test
    fun `unset fields inherit the global settings`() {
        val effective = PerSiteSettings().resolve(global, tabDesktopMode = false)
        assertFalse(effective.javaScriptEnabled)
        assertFalse(effective.adBlockEnabled)
        assertEquals(120, effective.textZoomPercent)
        assertFalse(effective.desktopMode)
        // Cookies have no global switch, so they stay on unless this site opts out.
        assertTrue(effective.cookiesEnabled)
    }

    @Test
    fun `overrides win over the global settings`() {
        val effective =
            PerSiteSettings(
                javaScriptEnabled = true,
                cookiesEnabled = false,
                adBlockEnabled = true,
                desktopMode = true,
                textZoomPercent = 160,
            ).resolve(global, tabDesktopMode = false)
        assertTrue(effective.javaScriptEnabled)
        assertFalse(effective.cookiesEnabled)
        assertTrue(effective.adBlockEnabled)
        assertTrue(effective.desktopMode)
        assertEquals(160, effective.textZoomPercent)
    }

    @Test
    fun `text zoom is clamped to the supported range`() {
        assertEquals(
            PerSiteSettings.MIN_TEXT_ZOOM,
            PerSiteSettings(textZoomPercent = 10).resolve(global, false).textZoomPercent,
        )
        assertEquals(
            PerSiteSettings.MAX_TEXT_ZOOM,
            PerSiteSettings(textZoomPercent = 500).resolve(global, false).textZoomPercent,
        )
    }

    @Test
    fun `only explicit overrides count as overrides`() {
        assertFalse(PerSiteSettings().hasOverrides)
        assertTrue(PerSiteSettings(desktopMode = false).hasOverrides)
    }

    @Test
    fun `cookie expiry targets every reported cookie name`() {
        val cookies = PerSiteCookiePolicy.expiryCookies("session=abc; theme=dark; broken")
        assertEquals(2, cookies.size)
        assertTrue(cookies[0].startsWith("session=;"))
        assertTrue(cookies[1].startsWith("theme=;"))
        assertTrue(cookies.all { it.contains("Max-Age=0") })
    }

    @Test
    fun `cookie expiry ignores an empty or attribute-only header`() {
        assertTrue(PerSiteCookiePolicy.expiryCookies("").isEmpty())
        assertTrue(PerSiteCookiePolicy.expiryCookies("\$Path=/; \$Version=1").isEmpty())
    }

    @Test
    fun `duplicate cookie names expire once`() {
        assertEquals(1, PerSiteCookiePolicy.expiryCookies("id=1; id=2").size)
    }

    @Test
    fun `per-site adblock override disables blocking even when global is on`() {
        val globalOn = global.copy(adBlockEnabled = true)
        val disabled = PerSiteSettings(adBlockEnabled = false).resolve(globalOn, tabDesktopMode = false)
        assertFalse(disabled.adBlockEnabled)
        val inherited = PerSiteSettings().resolve(globalOn, tabDesktopMode = false)
        assertTrue(inherited.adBlockEnabled)
        val enabledOverride = PerSiteSettings(adBlockEnabled = true).resolve(global.copy(adBlockEnabled = false), false)
        assertTrue(enabledOverride.adBlockEnabled)
    }
}
