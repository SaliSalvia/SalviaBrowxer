package com.salisalvia.salviabrowxer.engine

/**
 * Decides when private browsing is allowed.
 *
 * WebView isolates a private profile only when the installed implementation advertises
 * MULTI_PROFILE. Without that feature a private tab would write its cookies and site data
 * into the normal profile. The browser then fails closed: it opens no private tab and never
 * loads a private page in the shared profile.
 */
object IncognitoPolicy {
    /** A private tab is allowed only when WebView can give it a separate profile. */
    fun canOpenPrivateTab(isolationSupported: Boolean): Boolean = isolationSupported

    /** A private page must never load in the normal profile. */
    fun mustBlockPrivateLoad(
        isIncognito: Boolean,
        isolationSupported: Boolean,
    ): Boolean = isIncognito && !isolationSupported
}
