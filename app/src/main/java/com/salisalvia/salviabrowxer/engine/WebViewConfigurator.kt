package com.salisalvia.salviabrowxer.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.HeaderInterceptor
import androidx.webkit.HeaderUpdates
import androidx.webkit.ProfileStore
import androidx.webkit.RequestMatcher
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.WeakHashMap

/**
 * Central WebView configuration.
 *
 * Private tabs use a dedicated AndroidX WebKit profile when the installed
 * WebView implementation advertises MULTI_PROFILE. Unsupported implementations
 * keep the legacy best-effort private mode, but are never globally cleared:
 * clearing the default CookieManager/WebStorage would erase normal browsing data.
 *
 * Additionally, every freshly configured WebView registers an official header
 * interceptor (when the engine supports it) that removes the X-Requested-With
 * fingerprint header from all outgoing requests, so Google, X and OAuth
 * providers treat sign-ins like a regular Chrome browser instead of rejecting
 * the embedded WebView.
 */
object WebViewConfigurator {
    private const val PRIVATE_PROFILE_NAME = "salvia_incognito"

    /** Same bounds the preferences layer enforces, so WebSettings never sees an out-of-range value. */
    const val MIN_TEXT_ZOOM_PERCENT = 50
    const val MAX_TEXT_ZOOM_PERCENT = 200

    private val lastAppliedConfigs = WeakHashMap<WebView, String>()
    private val isolatedIncognitoWebViews = WeakHashMap<WebView, Boolean>()
    private val profileCookieManagers = WeakHashMap<WebView, CookieManager>()

    fun supportsIsolatedIncognitoProfiles(): Boolean =
        runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)

    /**
     * Generates a clean Chromium Mobile or Desktop User-Agent without the `; wv)` token,
     * so Google Sign-In, Gmail and OAuth providers never reject login attempts with
     * `disallowed_useragent`. See [UserAgentPolicy] for the derivation rules.
     */
    fun resolveUserAgent(
        context: Context,
        desktopMode: Boolean,
    ): String = UserAgentPolicy.resolve(context, desktopMode)

    /**
     * Returns true when a private WebView was successfully attached to the
     * dedicated private profile. On unsupported WebView versions this returns
     * false and the caller should disclose that isolation is best-effort.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun configure(
        webView: WebView,
        isIncognito: Boolean,
        desktopMode: Boolean,
        javaScriptEnabled: Boolean,
        blockThirdPartyCookiesIncognito: Boolean,
        textZoomPercent: Int = 100,
        passkeyEnabledForTab: Boolean = false,
    ): Boolean {
        val zoom = textZoomPercent.coerceIn(MIN_TEXT_ZOOM_PERCENT, MAX_TEXT_ZOOM_PERCENT)
        val signature = "$isIncognito|$desktopMode|$javaScriptEnabled|$blockThirdPartyCookiesIncognito|$zoom|$passkeyEnabledForTab"
        var isFirstConfigure = false
        val isolated =
            synchronized(lastAppliedConfigs) {
                val previous = lastAppliedConfigs[webView]
                if (previous == null) {
                    isFirstConfigure = true
                    if (isIncognito) {
                        isolatedIncognitoWebViews[webView] = attachPrivateProfileIfNeeded(webView)
                    }
                }

                if (previous == signature) {
                    return !isIncognito || isolatedIncognitoWebViews[webView] == true
                }
                lastAppliedConfigs[webView] = signature
                !isIncognito || isolatedIncognitoWebViews[webView] == true
            }

        // First contact with this WebView: strip the WebView fingerprint header from every
        // outgoing request before the first page load, so Google/X sign-in sees a clean browser.
        if (isFirstConfigure) TrustedSigninHeaders.register(webView)

        val context = webView.context
        val settings = webView.settings

        settings.javaScriptEnabled = javaScriptEnabled
        // The stored accessibility setting only has an effect when it reaches WebSettings.
        settings.textZoom = zoom
        // Chromium-level popup blocker: window.open() needs a user gesture. Gesture popups
        // (OAuth / sign-in windows) still reach onCreateWindow.
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(true)
        settings.domStorageEnabled = true
        settings.setGeolocationEnabled(true)
        @Suppress("DEPRECATION")
        settings.databaseEnabled = !isIncognito
        settings.loadsImagesAutomatically = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.allowFileAccess = false
        // Pages must not read other apps' content:// URIs; file uploads use the chooser callback.
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.userAgentString = resolveUserAgent(context, desktopMode)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        if (isIncognito) {
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            @Suppress("DEPRECATION")
            settings.saveFormData = false
        } else {
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            @Suppress("DEPRECATION")
            settings.saveFormData = true
        }

        val cookieManager = cookieManagerFor(webView, isIncognito, isolated)
        if (cookieManager != null) {
            cookieManager.setAcceptCookie(true)
            val allowThirdParty = if (isIncognito) !blockThirdPartyCookiesIncognito else true
            cookieManager.setAcceptThirdPartyCookies(webView, allowThirdParty)
        }
        PasskeyPolicy.applyToWebView(webView, enabledForTab = passkeyEnabledForTab)
        val isolationReady = !isIncognito || (isolated && cookieManager != null)
        synchronized(lastAppliedConfigs) {
            isolatedIncognitoWebViews[webView] = isolationReady
            if (cookieManager != null) {
                profileCookieManagers[webView] = cookieManager
            } else {
                profileCookieManagers.remove(webView)
            }
        }
        return isolationReady
    }

    /**
     * Attaches a freshly created WebView to the dedicated private profile. Must happen
     * before accessing WebSettings, evaluating JS or loading a URL. Returns false when
     * the installed WebView has no MULTI_PROFILE support.
     */
    private fun attachPrivateProfileIfNeeded(webView: WebView): Boolean {
        if (!supportsIsolatedIncognitoProfiles()) return false
        return runCatching {
            WebViewCompat.setProfile(webView, PRIVATE_PROFILE_NAME)
            true
        }.getOrDefault(false)
    }

    /**
     * Uses the CookieManager belonging to the WebView's current profile.
     * This is required for authenticated media requests in isolated private tabs.
     */
    fun cookieHeader(
        webView: WebView?,
        url: String,
        isIncognito: Boolean = false,
    ): String {
        val manager = cookieManagerForTab(webView, isIncognito) ?: return ""
        return runCatching { manager.getCookie(url).orEmpty() }.getOrDefault("")
    }

    /**
     * Returns the CookieManager bound to the requested browsing profile.
     * Incognito never falls back to the default CookieManager, including when
     * its WebView is hibernated or multi-profile is unsupported.
     */
    fun cookieManagerForTab(
        webView: WebView?,
        isIncognito: Boolean,
    ): CookieManager? {
        if (!isIncognito) return CookieManager.getInstance()
        if (webView == null) return null
        return synchronized(lastAppliedConfigs) {
            val privateProfileIsolated =
                isolatedIncognitoWebViews[webView] == true &&
                    lastAppliedConfigs[webView]?.startsWith("true|") == true
            if (privateProfileIsolated) profileCookieManagers[webView] else null
        }
    }

    private fun cookieManagerFor(
        webView: WebView,
        isIncognito: Boolean,
        isolated: Boolean,
    ): CookieManager? {
        if (!isIncognito) return CookieManager.getInstance()
        if (!isolated) return null
        return runCatching { WebViewCompat.getProfile(webView).cookieManager }.getOrNull()
    }

    /**
     * Clears data only inside the dedicated private profile. Never calls global
     * WebStorage.deleteAllData/removeAllCookies, which would wipe normal browsing
     * data. The installed WebView may complete storage deletion asynchronously.
     */
    @Suppress("UNUSED_PARAMETER")
    fun clearIncognitoAndVolatileData(
        context: Context,
        clearCookiesToo: Boolean,
    ): Boolean {
        if (!supportsIsolatedIncognitoProfiles()) return false
        return runCatching {
            val store = ProfileStore.getInstance()
            // Delete the dedicated profile itself rather than clearing only selected stores.
            // Do not call getOrCreateProfile/getProfile here: ProfileStore rejects deletion
            // while that API has an in-memory Profile handle. All private WebViews must
            // already have been destroyed by the caller.
            if (PRIVATE_PROFILE_NAME !in store.allProfileNames) {
                true
            } else {
                store.deleteProfile(PRIVATE_PROFILE_NAME)
            }
        }.getOrDefault(false)
    }

    fun clearAllBrowsingData(
        context: Context,
        hadLiveWebViews: Boolean = false,
    ) {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            android.webkit.WebStorage
                .getInstance()
                .deleteAllData()
            android.webkit.WebViewDatabase
                .getInstance(context)
                .clearHttpAuthUsernamePassword()
            if (!hadLiveWebViews) {
                WebView(context).apply {
                    clearCache(true)
                    clearHistory()
                    clearFormData()
                    destroy()
                }
            }
        }
    }
}

/**
 * User-agent derivation for a sign-in-trusted browser.
 *
 * Google blocks OAuth sign-ins from embedded WebViews detected via the `; wv)` token and
 * `Version/4.0` marker, so the mobile agent is the device's real WebView agent with both
 * stripped. The desktop agent reports the same Chromium major version as the installed
 * engine, so no UA-internal mismatch (mobile Chromium 142 vs "desktop" 131) can betray
 * the browser to sign-in providers.
 */
object UserAgentPolicy {
    private const val DESKTOP_UA_TEMPLATE =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%d.0.0.0 Safari/537.36"

    /** Used when the live WebView version cannot be parsed; matches the fallback mobile UA. */
    private const val FALLBACK_DESKTOP_CHROME_MAJOR = 131

    private const val FALLBACK_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36"

    private val chromeMajorPattern = Regex("Chrome/(\\d+)")

    @Volatile
    private var cachedMobileUa: String? = null

    /** WebView package version the cached agent was derived from. */
    @Volatile
    private var cachedWebViewVersionName: String? = null

    fun resolve(
        context: Context,
        desktopMode: Boolean,
    ): String {
        invalidateCacheIfWebViewUpdated(context)
        val mobileUa = cachedMobileUa ?: resolveMobileUserAgent(context)
        return if (desktopMode) desktopUserAgent(chromeMajorOf(mobileUa)) else mobileUa
    }

    /**
     * The cached agent must track the installed WebView engine: after a WebView update the
     * system provider reports a new versionName, and a stale agent (old Chromium major, old
     * platform string) is exactly the mismatch sign-in providers fingerprint. The version
     * probe is a cheap package-manager read; failures keep the cache as-is.
     */
    private fun invalidateCacheIfWebViewUpdated(context: Context) {
        if (cachedMobileUa == null) return
        val cachedVersion = cachedWebViewVersionName ?: return
        val currentVersion =
            runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull()
                ?: return
        if (currentVersion != cachedVersion) {
            cachedMobileUa = null
            cachedWebViewVersionName = null
        }
    }

    private fun resolveMobileUserAgent(context: Context): String {
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        val cleaned =
            defaultUa
                .replace("; wv)", ")")
                .replace("; wv;", ";")
                .replace("Version/4.0 ", "")
        val resolved =
            if (cleaned.isBlank() || !cleaned.contains("Chrome/", ignoreCase = true)) {
                FALLBACK_MOBILE_UA
            } else {
                cleaned
            }
        cachedMobileUa = resolved
        cachedWebViewVersionName =
            runCatching { WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull()
        return resolved
    }

    /** Extracts the Chromium major version from a user agent; falls back to the pinned major. */
    internal fun chromeMajorOf(userAgent: String): Int =
        chromeMajorPattern
            .find(userAgent)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: FALLBACK_DESKTOP_CHROME_MAJOR

    /** Desktop-mode UA with the given Chromium major version. */
    internal fun desktopUserAgent(chromeMajor: Int): String = DESKTOP_UA_TEMPLATE.format(chromeMajor)
}

/**
 * Removes the X-Requested-With fingerprint header from every WebView request.
 *
 * Android WebView attaches this header to every request, and Google/X use it to detect
 * embedded WebViews and reject sign-ins ("This browser or app may not be secure").
 * Chromium cancelled the platform-wide removal of the header, so stripping it per
 * WebView through the official androidx.webkit header interceptor is the only clean
 * escape. Requires WebView providers with HEADER_INTERCEPTOR support; elsewhere this
 * is a fail-open no-op and the cleaned user agent carries sign-in compatibility alone.
 */
@androidx.annotation.OptIn(markerClass = [WebViewCompat.ExperimentalHeaderInterceptor::class])
object TrustedSigninHeaders {
    const val FINGERPRINT_HEADER = "X-Requested-With"

    /** Diagnostics: whether the installed WebView engine supports request header interception. */
    fun supportsStripping(): Boolean =
        runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.HEADER_INTERCEPTOR) }.getOrDefault(false)

    /**
     * Registers the stripping interceptor on a freshly created WebView. Must be called
     * exactly once per WebView, before its first page load: interceptors take effect per
     * document load and are never removed, so the registration naturally lives and dies
     * with the WebView instance.
     */
    fun register(webView: WebView) {
        if (!supportsStripping()) return
        runCatching {
            WebViewCompat.addHeaderInterceptor(webView, RequestMatcher.forAnyUrl(), Stripper)
        }
    }

    /**
     * The header updates applied to every intercepted request: remove the fingerprint
     * header, nothing else. Constant and exception-free, so this can never crash the app
     * from a WebView worker thread (uncaught interceptor exceptions do).
     */
    internal fun buildUpdates(): HeaderUpdates = HeaderUpdates.Builder().setHeaderRemoved(FINGERPRINT_HEADER).build()

    private object Stripper : HeaderInterceptor {
        override fun interceptRequest(request: WebResourceRequest): HeaderUpdates = buildUpdates()
    }
}
