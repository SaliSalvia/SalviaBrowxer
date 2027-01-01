package com.salisalvia.salviabrowxer.engine

/**
 * Request-identity fallback used when a CDN answers 403 to the browser's own User-Agent.
 * The downloader retries the same request once with the other identity, mirroring the
 * reference engine's desktop/mobile agent switching.
 */
object DownloadIdentityPolicy {
    /** Neutral language identity sent when the caller did not already provide one. */
    const val ACCEPT_LANGUAGE = "en-US,en;q=0.9"

    private const val DESKTOP_UA_TEMPLATE =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%d.0.0.0 Safari/537.36"
    private const val MOBILE_UA_TEMPLATE =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%d.0.0.0 Mobile Safari/537.36"
    private const val FALLBACK_CHROME_MAJOR = 131
    private val chromeMajorPattern = Regex("Chrome/(\\d+)")

    fun alternateUserAgent(current: String?): String? {
        if (current.isNullOrBlank()) return null
        val major =
            chromeMajorPattern
                .find(current)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull() ?: FALLBACK_CHROME_MAJOR
        return if (current.contains("Mobile", ignoreCase = true) || current.contains("Android", ignoreCase = true)) {
            DESKTOP_UA_TEMPLATE.format(major)
        } else {
            MOBILE_UA_TEMPLATE.format(major)
        }
    }
}
