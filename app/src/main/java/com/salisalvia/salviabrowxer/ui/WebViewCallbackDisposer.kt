package com.salisalvia.salviabrowxer.ui

import android.webkit.WebView
import java.util.WeakHashMap

/**
 * Lets the ViewModel release Activity-bound WebView callbacks without depending on Compose UI.
 *
 * The disposer captures only the callback bridge, never the WebView key. This keeps the weak-key
 * registry from retaining a destroyed WebView through its value.
 */
internal object WebViewCallbackDisposer {
    private val callbacks = WeakHashMap<WebView, () -> Unit>()

    @Synchronized
    fun register(
        webView: WebView,
        disposer: () -> Unit,
    ) {
        callbacks[webView] = disposer
    }

    @Synchronized
    fun dispose(webView: WebView) {
        callbacks.remove(webView)?.invoke()
    }
}
