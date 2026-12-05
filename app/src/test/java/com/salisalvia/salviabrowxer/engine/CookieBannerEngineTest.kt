package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieBannerEngineTest {
    @Test
    fun `recognises English reject labels`() {
        assertTrue(CookieBannerEngine.matchesRejectText("Reject All"))
        assertTrue(CookieBannerEngine.matchesRejectText("Only necessary"))
        assertTrue(CookieBannerEngine.matchesRejectText("Continue without accepting"))
        assertTrue(CookieBannerEngine.matchesRejectText("Decline all cookies"))
    }

    @Test
    fun `recognises Persian reject labels`() {
        assertTrue(CookieBannerEngine.matchesRejectText("رد کردن"))
        assertTrue(CookieBannerEngine.matchesRejectText("فقط موارد ضروری"))
        assertTrue(CookieBannerEngine.matchesRejectText("انصراف"))
    }

    @Test
    fun `does not classify accept labels as reject`() {
        assertFalse(CookieBannerEngine.matchesRejectText("Accept all"))
        assertFalse(CookieBannerEngine.matchesRejectText("I agree"))
        assertFalse(CookieBannerEngine.matchesRejectText(""))
        assertTrue(CookieBannerEngine.matchesAcceptText("Accept all"))
        assertTrue(CookieBannerEngine.matchesAcceptText("قبول همه"))
    }

    @Test
    fun `reject script is a self-contained guarded iife`() {
        val script = CookieBannerEngine.rejectScript()
        assertTrue(script.startsWith("(function(){"))
        assertTrue(script.endsWith("})();"))
        assertTrue(script.contains("__salviaCookieHandled"))
        assertTrue(script.contains("onetrust-reject-all-handler"))
        assertTrue(script.contains("looksAccept"))
        assertTrue(script.contains("hideBanners"))
        assertTrue(script.contains("setInterval"))
        // Never accepts on the user's behalf.
        assertFalse(script.contains("acceptAll("))
    }

    @Test
    fun `banner css hides every known container`() {
        val css = CookieBannerEngine.hideBannerCss()
        assertTrue(css.contains("#onetrust-banner-sdk{display:none !important;}"))
        assertTrue(css.contains(".cc-window{display:none !important;}"))
        assertTrue(css.lines().filter { it.isNotBlank() }.size == CookieBannerEngine.bannerSelectors.size)
    }

    @Test
    fun `detection script returns a boolean expression`() {
        val script = CookieBannerEngine.detectionScript()
        assertTrue(script.startsWith("(function(){try{"))
        assertTrue(script.endsWith("})();"))
        assertTrue(script.contains("getBoundingClientRect"))
    }

    @Test
    fun `selectors are non-empty and embedded as escaped javascript strings`() {
        val all = CookieBannerEngine.rejectButtonSelectors + CookieBannerEngine.bannerSelectors
        assertTrue(all.isNotEmpty())
        assertTrue(all.none { it.isBlank() })
        val script = CookieBannerEngine.rejectScript()
        assertTrue(script.contains("button[data-testid=\\\"uc-reject-all-button\\\"]"))
    }
}
