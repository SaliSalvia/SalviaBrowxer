package com.salisalvia.salviabrowxer.engine

import android.content.Context
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import java.util.Locale

/**
 * Per-host overrides for the few page settings that reasonably differ from site to site.
 *
 * Every field is nullable on purpose: `null` means "inherit the global setting", so a host
 * with no overrides behaves exactly as it did before this store existed and costs a single
 * failed map lookup. Keys are normalized hosts, so `www.example.com` and `EXAMPLE.com`
 * share one entry.
 */
data class PerSiteSettings(
    val javaScriptEnabled: Boolean? = null,
    val cookiesEnabled: Boolean? = null,
    val adBlockEnabled: Boolean? = null,
    val desktopMode: Boolean? = null,
    val textZoomPercent: Int? = null,
) {
    val hasOverrides: Boolean
        get() =
            javaScriptEnabled != null ||
                cookiesEnabled != null ||
                adBlockEnabled != null ||
                desktopMode != null ||
                textZoomPercent != null

    /** The values actually handed to WebView, with unset fields falling back to the globals. */
    fun resolve(
        global: BrowserSettings,
        tabDesktopMode: Boolean,
    ): EffectivePageSettings =
        EffectivePageSettings(
            javaScriptEnabled = javaScriptEnabled ?: global.javaScriptEnabled,
            // Cookies stay on unless the user opts this site out; there is no global switch.
            cookiesEnabled = cookiesEnabled ?: true,
            adBlockEnabled = adBlockEnabled ?: global.adBlockEnabled,
            desktopMode = desktopMode ?: tabDesktopMode,
            textZoomPercent = (textZoomPercent ?: global.textZoomPercent).coerceIn(MIN_TEXT_ZOOM, MAX_TEXT_ZOOM),
        )

    companion object {
        const val MIN_TEXT_ZOOM = 50
        const val MAX_TEXT_ZOOM = 200
        const val TEXT_ZOOM_STEP = 10

        /**
         * Normalizes a host or full URL into the store key: lowercase, no scheme, path, port
         * (except inside an IPv6 literal), trailing dot or leading `www.`.
         */
        fun normalizeHost(value: String?): String {
            val raw = value?.trim().orEmpty()
            if (raw.isEmpty()) return ""
            val host =
                if (raw.contains("://")) {
                    runCatching { java.net.URI(raw).host }.getOrNull().orEmpty()
                } else {
                    raw
                }
            val withoutPath = host.substringBefore('/')
            val withoutPort = if (withoutPath.startsWith("[")) withoutPath else withoutPath.substringBefore(':')
            return withoutPort
                .trim()
                .removeSuffix(".")
                .lowercase(Locale.ROOT)
                .removePrefix("www.")
        }
    }
}

/** Concrete page settings after per-site overrides have been applied. */
data class EffectivePageSettings(
    val javaScriptEnabled: Boolean,
    val cookiesEnabled: Boolean,
    val adBlockEnabled: Boolean,
    val desktopMode: Boolean,
    val textZoomPercent: Int,
)

/**
 * Local persistence for [PerSiteSettings]. Entries live in their own preferences file so the
 * global `nava_browser_prefs` DataStore schema stays untouched, and each field is its own key
 * (`host|field`), which keeps writes small and forward-compatible.
 */
class PerSiteSettingsStore(
    context: Context,
) {
    private val prefs =
        context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE,
        )

    /** Every host with at least one override. */
    fun all(): Map<String, PerSiteSettings> {
        val byHost = LinkedHashMap<String, PerSiteSettings>()
        prefs.all.forEach { (key, value) ->
            val separator = key.lastIndexOf(SEPARATOR)
            if (separator <= 0) return@forEach
            val host = key.substring(0, separator)
            val field = key.substring(separator + 1)
            val current = byHost[host] ?: PerSiteSettings()
            val updated = current.withField(field, value) ?: return@forEach
            byHost[host] = updated
        }
        return byHost.filterValues { it.hasOverrides }
    }

    fun update(
        value: String?,
        settings: PerSiteSettings,
    ) {
        val host = PerSiteSettings.normalizeHost(value)
        if (host.isEmpty()) return
        val editor = prefs.edit()
        putOrRemove(editor, host, KEY_JAVASCRIPT, settings.javaScriptEnabled)
        putOrRemove(editor, host, KEY_COOKIES, settings.cookiesEnabled)
        putOrRemove(editor, host, KEY_AD_BLOCK, settings.adBlockEnabled)
        putOrRemove(editor, host, KEY_DESKTOP, settings.desktopMode)
        putOrRemove(
            editor,
            host,
            KEY_TEXT_ZOOM,
            settings.textZoomPercent?.coerceIn(PerSiteSettings.MIN_TEXT_ZOOM, PerSiteSettings.MAX_TEXT_ZOOM),
        )
        editor.apply()
    }

    fun clearHost(value: String?) {
        val host = PerSiteSettings.normalizeHost(value)
        if (host.isEmpty()) return
        val prefix = "$host$SEPARATOR"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun putOrRemove(
        editor: android.content.SharedPreferences.Editor,
        host: String,
        field: String,
        value: Any?,
    ) {
        val key = "$host$SEPARATOR$field"
        if (value == null) {
            editor.remove(key)
        } else if (value is Boolean) {
            editor.putBoolean(key, value)
        } else if (value is Int) {
            editor.putInt(key, value)
        }
    }

    private fun PerSiteSettings.withField(
        field: String,
        value: Any?,
    ): PerSiteSettings? =
        when (field) {
            KEY_JAVASCRIPT -> (value as? Boolean)?.let { copy(javaScriptEnabled = it) }
            KEY_COOKIES -> (value as? Boolean)?.let { copy(cookiesEnabled = it) }
            KEY_AD_BLOCK -> (value as? Boolean)?.let { copy(adBlockEnabled = it) }
            KEY_DESKTOP -> (value as? Boolean)?.let { copy(desktopMode = it) }
            KEY_TEXT_ZOOM ->
                (value as? Int)?.let {
                    copy(textZoomPercent = it.coerceIn(PerSiteSettings.MIN_TEXT_ZOOM, PerSiteSettings.MAX_TEXT_ZOOM))
                }
            else -> null
        }

    private companion object {
        const val PREFS_NAME = "per_site_settings_v1"
        const val SEPARATOR = '|'
        const val KEY_JAVASCRIPT = "js"
        const val KEY_COOKIES = "cookies"
        const val KEY_AD_BLOCK = "adblock"
        const val KEY_DESKTOP = "desktop"
        const val KEY_TEXT_ZOOM = "text_zoom"
    }
}
