package com.salisalvia.salviabrowxer.engine

import android.net.Uri

/**
 * Strips known tracking parameters from URLs (Wave 3 privacy feature).
 * Only removes parameters whose names are in the known tracking set;
 * never alters other query parameters or the fragment.
 */
object TrackingParamStripper {
    private val TRACKING_PARAMS =
        setOf(
            "utm_source",
            "utm_medium",
            "utm_campaign",
            "utm_term",
            "utm_content",
            "utm_id",
            "utm_source_platform",
            "utm_creative_format",
            "utm_marketing_tactic",
            "fbclid",
            "gclid",
            "gclsrc",
            "dclid",
            "msclkid",
            "twclid",
            "li_fat_id",
            "mc_eid",
            "mc_cid",
            "igshid",
            "yclid",
            "wbraid",
            "gbraid",
            "_ga",
            "_gl",
            "_hsenc",
            "_hsmi",
            "hsCtaTracking",
            "ref",
            "ref_src",
            "ref_url",
            "s_cid",
            "s_kwcid",
        )

    fun strip(url: String): String {
        if (url.isBlank()) return url
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        val params = uri.queryParameterNames
        if (params.isEmpty()) return url
        val toRemove = params.filter { it.lowercase() in TRACKING_PARAMS }
        if (toRemove.isEmpty()) return url
        val builder = uri.buildUpon().clearQuery()
        for (name in params) {
            if (name.lowercase() in TRACKING_PARAMS) continue
            uri.getQueryParameter(name)?.let { value ->
                builder.appendQueryParameter(name, value)
            }
        }
        return builder.build().toString()
    }

    fun isTrackingParam(name: String): Boolean = name.lowercase() in TRACKING_PARAMS
}
