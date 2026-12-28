package com.salisalvia.salviabrowxer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.browserDataStore: DataStore<Preferences> by preferencesDataStore(name = "nava_browser_prefs")

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
) {
    ENGLISH("en", "English"),
    PERSIAN("fa", "فارسی"),
}

enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo (Private)", "https://duckduckgo.com/?q=%s"),
    STARTPAGE("Startpage (Secure)", "https://www.startpage.com/sp/search?query=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
}

enum class ThemePreference(
    val label: String,
) {
    DARK("Cosmic Dark"),
    LIGHT("Light"),
    SYSTEM("Follow System"),
}

enum class StartupBehavior(
    val label: String,
) {
    CONTINUE("Continue where I left off"),
    NEW_TAB("Open a new tab"),
    HOMEPAGE("Open homepage"),
}

data class BrowserSettings(
    val adBlockEnabled: Boolean = true,
    val trackerBlockEnabled: Boolean = true,
    val httpsUpgradeEnabled: Boolean = true,
    val blockThirdPartyCookiesIncognito: Boolean = true,
    val incognitoSecureScreen: Boolean = true,
    val incognitoHideFromRecents: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val doNotTrackEnabled: Boolean = true,
    /** Clicks "reject all / only necessary" on consent banners (off by default). */
    val cookieBannerAutoReject: Boolean = false,
    /** Media sniffer master switch; always forced off in incognito regardless of this value. */
    val mediaDetectionEnabled: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val textZoomPercent: Int = 100,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val startupBehavior: StartupBehavior = StartupBehavior.CONTINUE,
    val homepageUrl: String = "",
    val totalAdsBlockedLifetime: Long = 0L,
    val totalTrackersBlockedLifetime: Long = 0L,
)

class PreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val TRACKER_BLOCK = booleanPreferencesKey("tracker_block_enabled")
        val HTTPS_UPGRADE = booleanPreferencesKey("https_upgrade_enabled")
        val INCOGNITO_3P_COOKIES = booleanPreferencesKey("incognito_block_3p_cookies")
        val INCOGNITO_SECURE_SCREEN = booleanPreferencesKey("incognito_secure_screen")
        val INCOGNITO_HIDE_RECENTS = booleanPreferencesKey("incognito_hide_recents")
        val JS_ENABLED = booleanPreferencesKey("js_enabled")
        val DO_NOT_TRACK = booleanPreferencesKey("do_not_track")
        val COOKIE_BANNER = booleanPreferencesKey("cookie_banner_auto_reject")
        val MEDIA_DETECTION = booleanPreferencesKey("media_detection_enabled")
        val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh")
        val TEXT_ZOOM =
            androidx.datastore.preferences.core
                .intPreferencesKey("text_zoom_percent")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val THEME = stringPreferencesKey("theme_preference")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val STARTUP_BEHAVIOR = stringPreferencesKey("startup_behavior")
        val HOMEPAGE_URL = stringPreferencesKey("homepage_url")
        val LIFETIME_ADS = longPreferencesKey("lifetime_ads_blocked")
        val LIFETIME_TRACKERS = longPreferencesKey("lifetime_trackers_blocked")
    }

    // A corrupt or unreadable preferences file must not kill the stream: fall back to
    // defaults so the UI still starts and later writes can repair the file.
    private val preferencesFlow: Flow<Preferences> =
        context.browserDataStore.data.catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    val settingsFlow: Flow<BrowserSettings> =
        preferencesFlow.map { prefs ->
            val engine =
                prefs[Keys.SEARCH_ENGINE]?.let { name ->
                    SearchEngine.entries.firstOrNull { it.name == name }
                } ?: SearchEngine.GOOGLE
            val theme =
                prefs[Keys.THEME]?.let { name ->
                    ThemePreference.entries.firstOrNull { it.name == name }
                } ?: ThemePreference.DARK
            val language =
                prefs[Keys.APP_LANGUAGE]?.let { name ->
                    AppLanguage.entries.firstOrNull { it.name == name }
                } ?: AppLanguage.ENGLISH
            val startupBehavior =
                prefs[Keys.STARTUP_BEHAVIOR]?.let { name ->
                    StartupBehavior.entries.firstOrNull { it.name == name }
                } ?: StartupBehavior.CONTINUE
            val homepageUrl = prefs[Keys.HOMEPAGE_URL] ?: ""

            BrowserSettings(
                adBlockEnabled = prefs[Keys.AD_BLOCK] ?: true,
                trackerBlockEnabled = prefs[Keys.TRACKER_BLOCK] ?: true,
                httpsUpgradeEnabled = prefs[Keys.HTTPS_UPGRADE] ?: true,
                blockThirdPartyCookiesIncognito = prefs[Keys.INCOGNITO_3P_COOKIES] ?: true,
                incognitoSecureScreen = prefs[Keys.INCOGNITO_SECURE_SCREEN] ?: true,
                incognitoHideFromRecents = prefs[Keys.INCOGNITO_HIDE_RECENTS] ?: true,
                javaScriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
                doNotTrackEnabled = prefs[Keys.DO_NOT_TRACK] ?: true,
                cookieBannerAutoReject = prefs[Keys.COOKIE_BANNER] ?: false,
                mediaDetectionEnabled = prefs[Keys.MEDIA_DETECTION] ?: true,
                pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH] ?: true,
                textZoomPercent = prefs[Keys.TEXT_ZOOM] ?: 100,
                searchEngine = engine,
                themePreference = theme,
                appLanguage = language,
                startupBehavior = startupBehavior,
                homepageUrl = homepageUrl,
                totalAdsBlockedLifetime = prefs[Keys.LIFETIME_ADS] ?: 0L,
                totalTrackersBlockedLifetime = prefs[Keys.LIFETIME_TRACKERS] ?: 0L,
            )
        }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.AD_BLOCK] = enabled }
    }

    suspend fun setTrackerBlockEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.TRACKER_BLOCK] = enabled }
    }

    suspend fun setHttpsUpgradeEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.HTTPS_UPGRADE] = enabled }
    }

    suspend fun setIncognito3pCookieBlock(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.INCOGNITO_3P_COOKIES] = enabled }
    }

    suspend fun setIncognitoSecureScreen(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.INCOGNITO_SECURE_SCREEN] = enabled }
    }

    suspend fun setIncognitoHideFromRecents(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.INCOGNITO_HIDE_RECENTS] = enabled }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.JS_ENABLED] = enabled }
    }

    suspend fun setDoNotTrackEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.DO_NOT_TRACK] = enabled }
    }

    suspend fun setCookieBannerAutoReject(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.COOKIE_BANNER] = enabled }
    }

    suspend fun setMediaDetectionEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.MEDIA_DETECTION] = enabled }
    }

    suspend fun setPullToRefreshEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.PULL_TO_REFRESH] = enabled }
    }

    suspend fun setTextZoomPercent(percent: Int) {
        context.browserDataStore.edit { it[Keys.TEXT_ZOOM] = percent.coerceIn(50, 200) }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.browserDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.browserDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setStartupBehavior(behavior: StartupBehavior) {
        context.browserDataStore.edit { it[Keys.STARTUP_BEHAVIOR] = behavior.name }
    }

    suspend fun setHomepageUrl(url: String) {
        context.browserDataStore.edit { it[Keys.HOMEPAGE_URL] = url }
    }

    suspend fun incrementBlockedStats(
        adsDelta: Long,
        trackersDelta: Long,
    ) {
        if (adsDelta == 0L && trackersDelta == 0L) return
        context.browserDataStore.edit { prefs ->
            prefs[Keys.LIFETIME_ADS] = (prefs[Keys.LIFETIME_ADS] ?: 0L) + adsDelta
            prefs[Keys.LIFETIME_TRACKERS] = (prefs[Keys.LIFETIME_TRACKERS] ?: 0L) + trackersDelta
        }
    }
}
