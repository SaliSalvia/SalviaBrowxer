package com.salisalvia.salviabrowxer.ui

import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.salisalvia.salviabrowxer.ui.components.PageContextTarget
import java.util.WeakHashMap

internal data class PendingSslWarning(
    val url: String,
    val handler: SslErrorHandler,
)

internal data class PendingHttpAuth(
    val host: String,
    val realm: String?,
    val handler: HttpAuthHandler,
)

internal data class PendingJsDialog(
    val kind: String,
    val origin: String,
    val message: String,
    val defaultValue: String,
    val result: JsResult,
    val promptResult: JsPromptResult? = null,
)

internal data class PendingWebPermission(
    val tabId: String,
    val origin: String,
    val description: String,
    val androidPermissions: List<String>,
    val resources: List<String> = emptyList(),
    val permissionRequest: PermissionRequest? = null,
    val onGrant: (Set<String>) -> Unit,
    val onDeny: () -> Unit,
)

/** Callbacks owned by one composition of [WebViewContainer]. */
internal data class WebViewUiHandlers(
    val onShowFileChooser: (ValueCallback<Array<Uri>>) -> Unit,
    val onSslWarning: (String, SslErrorHandler) -> Unit,
    val onRequestHttpAuth: (PendingHttpAuth) -> Unit,
    val onRequestJsDialog: (PendingJsDialog) -> Unit,
    val onRequestWebPermission: (PermissionRequest, String?) -> Unit,
    val onRequestGeolocation: (String, String?, GeolocationPermissions.Callback) -> Unit,
    val onCancelWebPermission: (PermissionRequest) -> Unit,
    val onCancelGeolocation: () -> Unit,
    val onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    val onExitFullscreen: () -> Unit,
    val onExternalIntent: (Intent, String) -> Unit,
    val onPageContextMenu: (PageContextTarget) -> Unit,
    val onOpenPopup: (Message, Boolean, String?) -> Boolean,
)

/**
 * Stable bridge between a cached WebView and the newest composition of its tab.
 *
 * A WebView can outlive the composition that created it. Its clients then call this bridge
 * instead of lambdas from the old composition. Every composition swaps in its own handlers,
 * so callbacks always reach the current tab, the current Activity and the current state.
 * With no handlers (disposed tab or destroyed Activity) every call fails closed.
 * Each callback has its own small forwarder, which the rule counts as many functions.
 */
@Suppress("TooManyFunctions")
internal class WebViewUiCallbackBridge {
    @Volatile
    private var handlers: WebViewUiHandlers? = null

    fun update(value: WebViewUiHandlers) {
        handlers = value
    }

    fun clear() {
        handlers = null
    }

    fun onShowFileChooser(callback: ValueCallback<Array<Uri>>) {
        val handler = handlers?.onShowFileChooser
        if (handler == null) callback.onReceiveValue(null) else handler(callback)
    }

    fun onSslWarning(
        url: String,
        handler: SslErrorHandler,
    ) {
        val callback = handlers?.onSslWarning
        if (callback == null) handler.cancel() else callback(url, handler)
    }

    fun onRequestHttpAuth(pending: PendingHttpAuth) {
        val callback = handlers?.onRequestHttpAuth
        if (callback == null) pending.handler.cancel() else callback(pending)
    }

    fun onRequestJsDialog(pending: PendingJsDialog) {
        val callback = handlers?.onRequestJsDialog
        if (callback == null) pending.result.cancel() else callback(pending)
    }

    fun onRequestWebPermission(
        request: PermissionRequest,
        currentUrl: String?,
    ) {
        val callback = handlers?.onRequestWebPermission
        if (callback == null) request.deny() else callback(request, currentUrl)
    }

    fun onRequestGeolocation(
        origin: String,
        currentUrl: String?,
        callback: GeolocationPermissions.Callback,
    ) {
        val handler = handlers?.onRequestGeolocation
        if (handler == null) callback.invoke(origin, false, false) else handler(origin, currentUrl, callback)
    }

    fun onCancelWebPermission(request: PermissionRequest) {
        handlers?.onCancelWebPermission?.invoke(request)
    }

    fun onCancelGeolocation() {
        handlers?.onCancelGeolocation?.invoke()
    }

    fun onEnterFullscreen(
        view: View,
        callback: WebChromeClient.CustomViewCallback,
    ) {
        val handler = handlers?.onEnterFullscreen
        if (handler == null) callback.onCustomViewHidden() else handler(view, callback)
    }

    fun onExitFullscreen() {
        handlers?.onExitFullscreen?.invoke()
    }

    fun onExternalIntent(
        intent: Intent,
        label: String,
    ) {
        handlers?.onExternalIntent?.invoke(intent, label)
    }

    fun onPageContextMenu(target: PageContextTarget) {
        handlers?.onPageContextMenu?.invoke(target)
    }

    fun onOpenPopup(
        message: Message,
        isUserGesture: Boolean,
        openerUrl: String?,
    ): Boolean = handlers?.onOpenPopup?.invoke(message, isUserGesture, openerUrl) ?: false
}

/** One bridge per WebView, so a cached WebView always reaches its newest handlers. */
internal object WebViewUiCallbackBridgeRegistry {
    private val bridges = WeakHashMap<WebView, WebViewUiCallbackBridge>()

    @Synchronized
    fun attach(
        webView: WebView,
        handlers: WebViewUiHandlers,
    ): WebViewUiCallbackBridge {
        val bridge = bridges.getOrPut(webView) { WebViewUiCallbackBridge() }
        bridge.update(handlers)
        return bridge
    }

    @Synchronized
    fun update(
        webView: WebView,
        handlers: WebViewUiHandlers,
    ) {
        val bridge = bridges.getOrPut(webView) { WebViewUiCallbackBridge() }
        bridge.update(handlers)
    }

    @Synchronized
    fun clear(webView: WebView) {
        bridges[webView]?.clear()
    }
}
