package com.salisalvia.salviabrowxer.engine

/**
 * Cookie handling for sites the user opted out of in per-site settings.
 *
 * WebView has no per-site cookie switch: `CookieManager` is per profile, not per host. A site
 * with cookies disabled therefore gets every cookie it holds expired right after the page
 * load finishes, so it cannot keep a session or a tracking id across visits. Cookies created
 * during the current page's lifetime are visible to that page until then; this is a documented
 * best effort, not a hard block.
 */
object PerSiteCookiePolicy {
    private const val EXPIRED = "Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/"

    /** `Set-Cookie` values that expire every cookie name present in a `Cookie` header. */
    fun expiryCookies(cookieHeader: String): List<String> =
        cookieHeader
            .split(';')
            .mapNotNull { part ->
                val name = part.substringBefore('=', "").trim()
                // Attribute fragments ("$Path", "$Version") and empty names are not cookies.
                if (name.isEmpty() || name.startsWith("$")) null else "$name=; $EXPIRED"
            }.distinct()
}
