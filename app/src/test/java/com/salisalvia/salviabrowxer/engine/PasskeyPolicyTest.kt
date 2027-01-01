package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasskeyPolicyTest {
    private val supportedCaps =
        PasskeyCapabilitySnapshot(
            webViewWebAuthnSupported = true,
            preferredWebViewMode = PasskeyWebViewMode.FOR_BROWSER,
            credentialManagerAvailable = true,
            conditionalUiSupported = false,
        )

    private val unsupportedCaps =
        PasskeyCapabilitySnapshot(
            webViewWebAuthnSupported = false,
            preferredWebViewMode = PasskeyWebViewMode.UNSUPPORTED,
            credentialManagerAvailable = true,
            conditionalUiSupported = false,
        )

    @Test
    fun `normalizeHttpsOrigin accepts only valid https origins`() {
        assertEquals("https://example.com", PasskeyPolicy.normalizeHttpsOrigin("https://Example.COM/login?next=/home#top"))
        assertEquals("https://example.com", PasskeyPolicy.normalizeHttpsOrigin("https://example.com:443/account"))
        assertEquals("https://example.com:8443", PasskeyPolicy.normalizeHttpsOrigin("https://example.com:8443/signin"))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin("http://example.com/login"))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin("javascript:alert(1)"))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin("file:///sdcard/test.html"))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin("about:blank"))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin(""))
        assertNull(PasskeyPolicy.normalizeHttpsOrigin("not a valid url"))
    }

    @Test
    fun `resolveStatus enforces fail-closed precedence`() {
        assertEquals(
            PasskeyTabStatus.START_PAGE,
            PasskeyPolicy
                .resolveStatus(
                    url = "",
                    isStartPage = true,
                    isIncognito = false,
                    passkeysEnabled = true,
                    incognitoAllowedForOrigin = false,
                    capabilities = supportedCaps,
                ).status,
        )

        assertEquals(
            PasskeyTabStatus.DISABLED_BY_USER,
            PasskeyPolicy
                .resolveStatus(
                    url = "https://github.com/login",
                    isStartPage = false,
                    isIncognito = false,
                    passkeysEnabled = false,
                    incognitoAllowedForOrigin = true,
                    capabilities = supportedCaps,
                ).status,
        )

        assertEquals(
            PasskeyTabStatus.BLOCKED_INSECURE_HTTP,
            PasskeyPolicy
                .resolveStatus(
                    url = "http://insecure.example/login",
                    isStartPage = false,
                    isIncognito = false,
                    passkeysEnabled = true,
                    incognitoAllowedForOrigin = false,
                    capabilities = supportedCaps,
                ).status,
        )

        assertEquals(
            PasskeyTabStatus.WEBVIEW_UNSUPPORTED,
            PasskeyPolicy
                .resolveStatus(
                    url = "https://github.com/login",
                    isStartPage = false,
                    isIncognito = false,
                    passkeysEnabled = true,
                    incognitoAllowedForOrigin = false,
                    capabilities = unsupportedCaps,
                ).status,
        )

        val incognitoBlocked =
            PasskeyPolicy.resolveStatus(
                url = "https://accounts.google.com/signin",
                isStartPage = false,
                isIncognito = true,
                passkeysEnabled = true,
                incognitoAllowedForOrigin = false,
                capabilities = supportedCaps,
            )
        assertEquals(PasskeyTabStatus.INCOGNITO_APPROVAL_REQUIRED, incognitoBlocked.status)
        assertFalse(incognitoBlocked.isEnabledForWebView)

        val incognitoAllowed =
            PasskeyPolicy.resolveStatus(
                url = "https://accounts.google.com/signin",
                isStartPage = false,
                isIncognito = true,
                passkeysEnabled = true,
                incognitoAllowedForOrigin = true,
                capabilities = supportedCaps,
            )
        assertEquals(PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION, incognitoAllowed.status)
        assertTrue(incognitoAllowed.isEnabledForWebView)

        val normalReady =
            PasskeyPolicy.resolveStatus(
                url = "https://accounts.google.com/signin",
                isStartPage = false,
                isIncognito = false,
                passkeysEnabled = true,
                incognitoAllowedForOrigin = false,
                capabilities = supportedCaps,
            )
        assertEquals(PasskeyTabStatus.READY, normalReady.status)
        assertEquals(PasskeyWebViewMode.FOR_BROWSER, normalReady.effectiveMode)
        assertTrue(normalReady.isEnabledForWebView)
    }

    @Test
    fun `consent store isolates grants by tab and normalized origin`() {
        val store = PasskeySessionConsentStore()
        store.allow("tab-1", "https://Example.com/login")

        assertTrue(store.isAllowed("tab-1", "https://example.com/settings"))
        assertFalse(store.isAllowed("tab-2", "https://example.com/settings"))
        assertFalse(store.isAllowed("tab-1", "https://other.com/login"))
        assertFalse(store.isAllowed("tab-1", "http://example.com/login"))

        store.allow("tab-1", "http://insecure.example")
        assertEquals(1, store.snapshotAllowed().size)

        store.dismiss("tab-2", "https://example.com/auth")
        assertTrue(store.isDismissed("tab-2", "https://example.com"))
        store.allow("tab-2", "https://example.com")
        assertFalse(store.isDismissed("tab-2", "https://example.com"))

        store.revoke("tab-1", "https://example.com")
        assertFalse(store.isAllowed("tab-1", "https://example.com"))
        assertTrue(store.isAllowed("tab-2", "https://example.com"))

        store.markRequested("tab-2", "https://example.com/passkey")
        assertTrue(store.isRequested("tab-2", "https://example.com"))

        store.clearTab("tab-2")
        assertFalse(store.isAllowed("tab-2", "https://example.com"))
        assertFalse(store.isRequested("tab-2", "https://example.com"))
        assertTrue(store.snapshotAllowed().isEmpty())
    }

    @Test
    fun `clearAll wipes every tab grant and request flag`() {
        val store = PasskeySessionConsentStore()
        store.allow("tab-a", "https://a.example")
        store.allow("tab-b", "https://b.example")
        store.dismiss("tab-c", "https://c.example")
        store.markRequested("tab-c", "https://c.example")

        store.clearAll()

        assertTrue(store.snapshotAllowed().isEmpty())
        assertFalse(store.isAllowed("tab-a", "https://a.example"))
        assertFalse(store.isAllowed("tab-b", "https://b.example"))
        assertFalse(store.isDismissed("tab-c", "https://c.example"))
        assertFalse(store.isRequested("tab-c", "https://c.example"))
    }
}
