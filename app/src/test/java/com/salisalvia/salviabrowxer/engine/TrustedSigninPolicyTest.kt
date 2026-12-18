package com.salisalvia.salviabrowxer.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.salisalvia.salviabrowxer.data.local.AdBlockRuleEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Protected behaviour for a sign-in-trusted browser (CORE-NAV-03):
 *
 * 1. Google/X/OAuth authentication surfaces are never blocked, not even by imported
 *    EasyList filter lists — blocking them breaks logins with silent failures.
 * 2. Per-site Shield Pause and user `@@` exception rules override imported filter lists.
 * 3. The X-Requested-With WebView fingerprint header is stripped from every request
 *    whenever the installed WebView engine supports header interception.
 * 4. Mobile and desktop user agents report the same Chromium major version, so no
 *    UA-internal mismatch can betray the browser to sign-in providers.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrustedSigninPolicyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun resetImportedFilterList() {
        AdBlockerEngine.filterListEngine = null
    }

    @Test
    fun `x twitter and google login surfaces are never blocked`() {
        val loginSurfaces =
            listOf(
                "https://x.com/i/flow/login",
                "https://twitter.com/i/flow/login",
                "https://abs-0.twimg.com/homework_static_assets/core_css_css_simplification_2024.css",
                "https://t.co/AbCdEf1234",
                "https://accounts.google.com/v3/signin/identifier",
                "https://ogs.google.com/widget/account?origin=https%3A%2F%2Fexample.com",
                "https://consent.google.com/m?continue=https%3A%2F%2Fwww.google.com",
                "https://oauth2.googleapis.com/token",
                "https://connect.facebook.net/en_US/sdk.js",
                "https://github.com/login/oauth/authorize",
                "https://challenges.cloudflare.com/cdn-cgi/challenge-platform/scripts/jsd/main.js",
            )
        loginSurfaces.forEach { url ->
            val decision =
                AdBlockerEngine.evaluate(
                    url = url,
                    pageHost = "some-other-site.example",
                    adBlockEnabled = true,
                    trackerBlockEnabled = true,
                    customRules = emptyList(),
                )
            assertFalse("login surface must never be blocked: $url", decision.isBlocked)
        }
    }

    @Test
    fun `imported filter list cannot break google or x login surfaces`() {
        AdBlockerEngine.loadFilterList(
            "||x.com^\n" +
                "||twitter.com^\n" +
                "||accounts.google.com^\n" +
                "||doubleclick.net^\n",
        )
        val loginSurfaces =
            listOf(
                "https://x.com/i/flow/login",
                "https://twitter.com/i/flow/login",
                "https://accounts.google.com/v3/signin/identifier",
                "https://oauth2.googleapis.com/token",
            )
        loginSurfaces.forEach { url ->
            val decision =
                AdBlockerEngine.evaluate(
                    url = url,
                    pageHost = "some-other-site.example",
                    adBlockEnabled = true,
                    trackerBlockEnabled = true,
                    customRules = emptyList(),
                )
            assertFalse("imported filter list must not break sign-in: $url", decision.isBlocked)
        }

        // The filter list still blocks non-auth hosts, and IMA ad serving stays blockable.
        val doubleclickDecision =
            AdBlockerEngine.evaluate(
                url = "https://doubleclick.net/ddm/adj/",
                pageHost = "news.example.com",
                adBlockEnabled = true,
                trackerBlockEnabled = true,
                customRules = emptyList(),
            )
        assertTrue(doubleclickDecision.isBlocked)

        val imaDecision =
            AdBlockerEngine.evaluate(
                url = "https://imasdk.googleapis.com/js/sdkloader/ima3.js",
                pageHost = "video.example.com",
                adBlockEnabled = true,
                trackerBlockEnabled = true,
                customRules = emptyList(),
            )
        assertTrue(imaDecision.isBlocked)
    }

    @Test
    fun `per-site shield pause overrides the imported filter list`() {
        AdBlockerEngine.loadFilterList("||blocked-cdn.example^\n")
        val pausedSiteRules =
            listOf(
                AdBlockRuleEntity(id = 1L, pattern = "paused-news.example", isWhitelist = true, isEnabled = true),
            )
        val pausedSiteDecision =
            AdBlockerEngine.evaluate(
                url = "https://blocked-cdn.example/pixel.js",
                pageHost = "paused-news.example",
                adBlockEnabled = true,
                trackerBlockEnabled = true,
                customRules = pausedSiteRules,
            )
        assertFalse(pausedSiteDecision.isBlocked)
    }

    @Test
    fun `user exception rule overrides the imported filter list`() {
        AdBlockerEngine.loadFilterList("||blocked-cdn.example^\n")
        val exceptionRules =
            listOf(
                AdBlockRuleEntity(id = 1L, pattern = "@@||blocked-cdn.example^", isWhitelist = false, isEnabled = true),
            )
        val exceptionDecision =
            AdBlockerEngine.evaluate(
                url = "https://blocked-cdn.example/pixel.js",
                pageHost = "news.example.com",
                adBlockEnabled = true,
                trackerBlockEnabled = true,
                customRules = exceptionRules,
            )
        assertFalse(exceptionDecision.isBlocked)
    }

    @Test
    fun `redirect blocker never breaks google or x login redirects`() {
        assertFalse(
            AdBlockerEngine.shouldBlockAdRedirect(
                targetUrl = "https://accounts.google.com/o/oauth2/auth",
                pageHost = "movies.example.com",
                adBlockEnabled = true,
            ),
        )
        assertFalse(
            AdBlockerEngine.shouldBlockAdRedirect(
                targetUrl = "https://x.com/i/flow/login",
                pageHost = "movies.example.com",
                adBlockEnabled = true,
            ),
        )
    }

    @Test
    fun `trust header updates remove only the webview fingerprint header`() {
        val updates = TrustedSigninHeaders.buildUpdates()
        assertTrue(updates.hasHeader(TrustedSigninHeaders.FINGERPRINT_HEADER))
        assertTrue(updates.isHeaderRemoved(TrustedSigninHeaders.FINGERPRINT_HEADER))
        assertFalse(updates.isHeaderRemoved("DNT"))
        assertFalse(updates.isHeaderRemoved("User-Agent"))
    }

    @Test
    fun `user agent helpers parse and fall back consistently`() {
        assertEquals(142, UserAgentPolicy.chromeMajorOf("Chrome/142.0.7235.157 Mobile"))
        assertEquals(131, UserAgentPolicy.chromeMajorOf("Firefox/128.0"))
        assertTrue(UserAgentPolicy.desktopUserAgent(142).contains("Chrome/142.0.0.0"))
        assertTrue(UserAgentPolicy.desktopUserAgent(131).contains("X11"))
    }

    @Test
    fun `mobile and desktop agents share the same chromium major version`() {
        val mobileUa = WebViewConfigurator.resolveUserAgent(context, desktopMode = false)
        val desktopUa = WebViewConfigurator.resolveUserAgent(context, desktopMode = true)
        assertEquals(
            "desktop mode must not advertise a different Chromium major than mobile",
            UserAgentPolicy.chromeMajorOf(mobileUa),
            UserAgentPolicy.chromeMajorOf(desktopUa),
        )
    }
}
