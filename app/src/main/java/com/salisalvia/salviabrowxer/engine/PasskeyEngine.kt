package com.salisalvia.salviabrowxer.engine

import android.content.Context
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import androidx.credentials.CredentialManager
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import java.net.URI

/** Effective WebView WebAuthn support level reported to UI and diagnostics. */
enum class PasskeyWebViewMode {
    FOR_BROWSER,
    FOR_APP,
    UNSUPPORTED,
}

/** Resolved Passkey status for a specific browser tab and origin. */
enum class PasskeyTabStatus {
    READY,
    DISABLED_BY_USER,
    BLOCKED_INSECURE_HTTP,
    INCOGNITO_APPROVAL_REQUIRED,
    INCOGNITO_ALLOWED_SESSION,
    WEBVIEW_UNSUPPORTED,
    START_PAGE,
}

/** Device-level capability snapshot for Passkey (WebView + Credential Manager). */
data class PasskeyCapabilitySnapshot(
    val webViewWebAuthnSupported: Boolean,
    val preferredWebViewMode: PasskeyWebViewMode,
    val credentialManagerAvailable: Boolean,
    val conditionalUiSupported: Boolean = false,
)

/** Per-tab resolved Passkey status snapshot shown in Site Info and diagnostics. */
data class PasskeyTabSnapshot(
    val origin: String,
    val status: PasskeyTabStatus,
    val effectiveMode: PasskeyWebViewMode?,
    val webAuthnRequested: Boolean = false,
) {
    val isEnabledForWebView: Boolean
        get() = status == PasskeyTabStatus.READY || status == PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION
}

/** Pending explicit confirmation request shown when an Incognito page invokes WebAuthn. */
data class PasskeyPromptRequest(
    val tabId: String,
    val origin: String,
)

/** Active ephemeral Incognito Passkey grant entry displayed in the Vault. */
data class IncognitoPasskeyGrant(
    val tabId: String,
    val origin: String,
)

/**
 * Central WebAuthn / Passkey policy and WebView integration helper.
 *
 * Security invariants:
 * - Fail-closed: WebView WebAuthn support defaults to `WEB_AUTHENTICATION_SUPPORT_NONE`
 *   whenever Passkeys are disabled globally, on non-HTTPS origins, on the start page,
 *   or inside Incognito tabs without explicit per-tab, per-origin user consent.
 * - Origin normalization uses strict `java.net.URI` parsing so Robolectric/JVM unit tests
 *   and runtime agree identically; only `https` with a non-blank host is accepted.
 * - Never reads, caches, or logs credential assertions, challenges, or raw WebAuthn payloads.
 */
object PasskeyPolicy {
    /**
     * Normalizes [url] to a lowercase `https://host` (or `https://host:port` for non-443 ports)
     * origin string, or returns `null` for HTTP, `file:`, `javascript:`, `about:`, or malformed URLs.
     */
    fun normalizeHttpsOrigin(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        val host =
            parsed.host
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() } ?: return null
        val port = parsed.port
        val formattedHost = if (host.contains(':') && !host.startsWith('[')) "[$host]" else host
        return if (port > 0 && port != 443) {
            "https://$formattedHost:$port"
        } else {
            "https://$formattedHost"
        }
    }

    /** Probes device WebView `WEB_AUTHENTICATION` and Jetpack `CredentialManager` availability. */
    fun probeCapabilities(context: Context): PasskeyCapabilitySnapshot {
        val webAuthnSupported =
            runCatching {
                WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)
            }.getOrDefault(false)
        val credentialManagerAvailable =
            runCatching {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                    CredentialManager.create(context) != null
            }.getOrDefault(false)
        val preferredMode =
            if (webAuthnSupported) {
                PasskeyWebViewMode.FOR_BROWSER
            } else {
                PasskeyWebViewMode.UNSUPPORTED
            }
        return PasskeyCapabilitySnapshot(
            webViewWebAuthnSupported = webAuthnSupported,
            preferredWebViewMode = preferredMode,
            credentialManagerAvailable = credentialManagerAvailable,
            // Android WebView does not yet expose WebAuthn Conditional UI autofill mediation.
            conditionalUiSupported = false,
        )
    }

    /**
     * Resolves the exact Passkey state for a tab/origin combination.
     */
    fun resolveStatus(
        url: String,
        isStartPage: Boolean,
        isIncognito: Boolean,
        passkeysEnabled: Boolean,
        incognitoAllowedForOrigin: Boolean,
        capabilities: PasskeyCapabilitySnapshot,
        webAuthnRequested: Boolean = false,
    ): PasskeyTabSnapshot {
        if (isStartPage || url.isBlank() || url.startsWith("about:", ignoreCase = true)) {
            return PasskeyTabSnapshot(
                origin = "",
                status = PasskeyTabStatus.START_PAGE,
                effectiveMode = null,
                webAuthnRequested = false,
            )
        }
        val origin = normalizeHttpsOrigin(url)
        if (!passkeysEnabled) {
            return PasskeyTabSnapshot(
                origin = origin.orEmpty(),
                status = PasskeyTabStatus.DISABLED_BY_USER,
                effectiveMode = null,
                webAuthnRequested = webAuthnRequested,
            )
        }
        if (origin == null) {
            return PasskeyTabSnapshot(
                origin = "",
                status = PasskeyTabStatus.BLOCKED_INSECURE_HTTP,
                effectiveMode = null,
                webAuthnRequested = webAuthnRequested,
            )
        }
        if (!capabilities.webViewWebAuthnSupported) {
            return PasskeyTabSnapshot(
                origin = origin,
                status = PasskeyTabStatus.WEBVIEW_UNSUPPORTED,
                effectiveMode = PasskeyWebViewMode.UNSUPPORTED,
                webAuthnRequested = webAuthnRequested,
            )
        }
        if (isIncognito) {
            return if (incognitoAllowedForOrigin) {
                PasskeyTabSnapshot(
                    origin = origin,
                    status = PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION,
                    effectiveMode = capabilities.preferredWebViewMode,
                    webAuthnRequested = webAuthnRequested,
                )
            } else {
                PasskeyTabSnapshot(
                    origin = origin,
                    status = PasskeyTabStatus.INCOGNITO_APPROVAL_REQUIRED,
                    effectiveMode = null,
                    webAuthnRequested = webAuthnRequested,
                )
            }
        }
        return PasskeyTabSnapshot(
            origin = origin,
            status = PasskeyTabStatus.READY,
            effectiveMode = capabilities.preferredWebViewMode,
            webAuthnRequested = webAuthnRequested,
        )
    }

    /**
     * Applies WebView `WEB_AUTHENTICATION` support mode safely with fail-closed fallback.
     * Returns the actual mode applied to [webView].
     */
    fun applyToWebView(
        webView: WebView,
        enabledForTab: Boolean,
    ): PasskeyWebViewMode {
        val supported =
            runCatching {
                WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)
            }.getOrDefault(false)
        if (!supported) return PasskeyWebViewMode.UNSUPPORTED

        val settings = webView.settings
        if (!enabledForTab) {
            runCatching {
                WebSettingsCompat.setWebAuthenticationSupport(
                    settings,
                    WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_NONE,
                )
            }
            return PasskeyWebViewMode.UNSUPPORTED
        }

        val browserApplied =
            runCatching {
                WebSettingsCompat.setWebAuthenticationSupport(
                    settings,
                    WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER,
                )
                true
            }.getOrDefault(false)
        if (browserApplied) return PasskeyWebViewMode.FOR_BROWSER

        val appApplied =
            runCatching {
                WebSettingsCompat.setWebAuthenticationSupport(
                    settings,
                    WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP,
                )
                true
            }.getOrDefault(false)
        return if (appApplied) PasskeyWebViewMode.FOR_APP else PasskeyWebViewMode.UNSUPPORTED
    }

    /**
     * Non-invasive observer injected at document start (or page start fallback) to detect
     * WebAuthn (`publicKey`) calls inside Incognito tabs so the browser can surface the
     * explicit consent dialog without inspecting, altering, or logging any credential data.
     */
    fun webAuthnObserverScript(): String =
        """
        (function() {
          if (window.__salviaWebAuthnObserverInstalled) return;
          window.__salviaWebAuthnObserverInstalled = true;
          try {
            if (!navigator || !navigator.credentials) return;
            var notify = function() {
              try {
                var b = ${BridgeContracts.MEDIA_BRIDGE_JS};
                if (b && typeof b.onPasskeyRequest === 'function') {
                  b.onPasskeyRequest();
                }
              } catch (_) {}
            };
            var creds = navigator.credentials;
            if (typeof creds.get === 'function') {
              var origGet = creds.get.bind(creds);
              creds.get = function(options) {
                if (options && options.publicKey) notify();
                return origGet.apply(creds, arguments);
              };
            }
            if (typeof creds.create === 'function') {
              var origCreate = creds.create.bind(creds);
              creds.create = function(options) {
                if (options && options.publicKey) notify();
                return origCreate.apply(creds, arguments);
              };
            }
          } catch (_) {}
        })();
        """.trimIndent()

    /** Safe host helper for UI badges without throwing on malformed URLs. */
    fun displayHostFor(origin: String): String = runCatching { Uri.parse(origin).host.orEmpty() }.getOrDefault(origin).ifBlank { origin }
}

/**
 * Strictly in-memory store for Incognito Passkey session consents.
 * Never persisted to Room, DataStore, or SharedPreferences — cleared on tab close,
 * close-all-incognito, and the Fire Button.
 */
class PasskeySessionConsentStore {
    private val lock = Any()
    private val allowedByTab = mutableMapOf<String, MutableSet<String>>()
    private val dismissedByTab = mutableMapOf<String, MutableSet<String>>()
    private val requestedByTab = mutableMapOf<String, MutableSet<String>>()

    fun allow(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        synchronized(lock) {
            allowedByTab.getOrPut(tabId) { linkedSetOf() }.add(normalized)
            dismissedByTab[tabId]?.remove(normalized)
        }
    }

    fun revoke(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        synchronized(lock) {
            allowedByTab[tabId]?.remove(normalized)
            if (allowedByTab[tabId]?.isEmpty() == true) allowedByTab.remove(tabId)
        }
    }

    fun dismiss(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        synchronized(lock) {
            dismissedByTab.getOrPut(tabId) { linkedSetOf() }.add(normalized)
        }
    }

    fun markRequested(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        synchronized(lock) {
            requestedByTab.getOrPut(tabId) { linkedSetOf() }.add(normalized)
        }
    }

    fun isAllowed(
        tabId: String,
        origin: String?,
    ): Boolean {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return false
        synchronized(lock) {
            return allowedByTab[tabId]?.contains(normalized) == true
        }
    }

    fun isDismissed(
        tabId: String,
        origin: String?,
    ): Boolean {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return false
        synchronized(lock) {
            return dismissedByTab[tabId]?.contains(normalized) == true
        }
    }

    fun isRequested(
        tabId: String,
        origin: String?,
    ): Boolean {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return false
        synchronized(lock) {
            return requestedByTab[tabId]?.contains(normalized) == true
        }
    }

    fun clearTab(tabId: String) {
        synchronized(lock) {
            allowedByTab.remove(tabId)
            dismissedByTab.remove(tabId)
            requestedByTab.remove(tabId)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            allowedByTab.clear()
            dismissedByTab.clear()
            requestedByTab.clear()
        }
    }

    fun snapshotAllowed(): List<IncognitoPasskeyGrant> =
        synchronized(lock) {
            allowedByTab.flatMap { (tabId, origins) ->
                origins.map { origin -> IncognitoPasskeyGrant(tabId = tabId, origin = origin) }
            }
        }
}
