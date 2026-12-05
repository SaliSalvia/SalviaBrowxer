package com.salisalvia.salviabrowxer.engine

import android.content.Context
import android.content.pm.PackageInfo
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Checks the installed WebView provider version and feature availability (Wave 4).
 * Used to prompt the user to update WebView when it is missing or outdated.
 */
object WebViewVersionGate {
    data class WebViewInfo(
        val packageName: String?,
        val versionName: String?,
        val versionCode: Long,
        val isAvailable: Boolean,
    )

    fun getCurrentWebViewInfo(context: Context): WebViewInfo =
        try {
            val packageInfo: PackageInfo? = WebViewCompat.getCurrentWebViewPackage(context)
            if (packageInfo == null) {
                WebViewInfo(null, null, 0L, false)
            } else {
                WebViewInfo(
                    packageName = packageInfo.packageName,
                    versionName = packageInfo.versionName,
                    versionCode =
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                            packageInfo.longVersionCode
                        } else {
                            @Suppress("DEPRECATION")
                            packageInfo.versionCode.toLong()
                        },
                    isAvailable = true,
                )
            }
        } catch (e: Exception) {
            WebViewInfo(null, null, 0L, false)
        }

    fun isWebViewAvailable(context: Context): Boolean = getCurrentWebViewInfo(context).isAvailable

    fun supportsFeature(feature: String): Boolean =
        try {
            WebViewFeature.isFeatureSupported(feature)
        } catch (e: Exception) {
            false
        }

    fun minimumRecommendedVersionCode(): Long = 500000000L // Roughly Chrome 100+
}
