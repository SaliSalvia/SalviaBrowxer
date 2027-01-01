package com.salisalvia.salviabrowxer.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.engine.AdBlockerEngine
import com.salisalvia.salviabrowxer.engine.BridgeContracts
import com.salisalvia.salviabrowxer.engine.BridgeGuard
import com.salisalvia.salviabrowxer.engine.ExternalIntentPolicy
import com.salisalvia.salviabrowxer.engine.SitePermissionStore
import com.salisalvia.salviabrowxer.engine.WebPermissionPolicy
import com.salisalvia.salviabrowxer.engine.WebViewConfigurator
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.BrowserViewModel
import com.salisalvia.salviabrowxer.ui.WebViewCallbackDisposer
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import java.util.Locale
import java.util.WeakHashMap

private data class PendingSslWarning(
    val url: String,
    val handler: SslErrorHandler,
)

private data class PendingHttpAuth(
    val host: String,
    val realm: String?,
    val handler: HttpAuthHandler,
)

private data class PendingJsDialog(
    val kind: String,
    val origin: String,
    val message: String,
    val defaultValue: String,
    val result: JsResult,
    val promptResult: JsPromptResult? = null,
)

private data class PendingWebPermission(
    val tabId: String,
    val origin: String,
    @StringRes val descriptionResId: Int,
    val androidPermissions: List<String>,
    val resources: List<String> = emptyList(),
    val permissionRequest: PermissionRequest? = null,
    val isGeolocation: Boolean = false,
    val onGrant: (Set<String>) -> Unit,
    val onDeny: () -> Unit,
)

private data class WebViewUiHandlers(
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

private class WebViewUiCallbackBridge {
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

private object WebViewUiCallbackBridgeRegistry {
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

@Composable
fun WebViewContainer(
    tab: BrowserTab,
    settings: BrowserSettings,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var sslWarning by remember { mutableStateOf<PendingSslWarning?>(null) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var popupTitle by remember { mutableStateOf(s.sslPopupDefaultTitle) }
    var pendingWebPermission by remember(tab.id) { mutableStateOf<PendingWebPermission?>(null) }
    var pendingHttpAuth by remember(tab.id) { mutableStateOf<PendingHttpAuth?>(null) }
    var authUsername by remember(tab.id) { mutableStateOf("") }
    var authPassword by remember(tab.id) { mutableStateOf("") }
    var pendingJsDialog by remember(tab.id) { mutableStateOf<PendingJsDialog?>(null) }
    var jsDialogsSuppressedFor by remember(tab.id) { mutableStateOf<String?>(null) }
    var pendingExternalIntent by remember(tab.id) { mutableStateOf<Pair<Intent, String>?>(null) }
    var pageContextTarget by remember(tab.id) { mutableStateOf<PageContextTarget?>(null) }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { results ->
            val pending = pendingWebPermission ?: return@rememberLauncherForActivityResult
            val currentUrl = viewModel.getWebView(pending.tabId)?.url.orEmpty()
            val originStillMatches = WebPermissionPolicy.isSameSecureOrigin(pending.origin, currentUrl)
            if (!originStillMatches) {
                pending.onDeny()
                pendingWebPermission = null
                return@rememberLauncherForActivityResult
            }

            val grantedPermissions =
                pending.androidPermissions
                    .filter { permission ->
                        results[permission] == true ||
                            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                    }.toSet()

            if (pending.resources.isNotEmpty()) {
                val grantedResources =
                    pending.resources
                        .filter { resource ->
                            val required = WebPermissionPolicy.androidPermissionsForCapture(listOf(resource))
                            required != null && required.all(grantedPermissions::contains)
                        }.toSet()
                if (grantedResources.isNotEmpty()) pending.onGrant(grantedResources) else pending.onDeny()
            } else {
                val locationGranted =
                    Manifest.permission.ACCESS_FINE_LOCATION in grantedPermissions ||
                        Manifest.permission.ACCESS_COARSE_LOCATION in grantedPermissions
                if (locationGranted) pending.onGrant(emptySet()) else pending.onDeny()
            }
            pendingWebPermission = null
        }

    val showPermissionPrompt: (PendingWebPermission) -> Unit = { next ->
        pendingWebPermission?.onDeny?.invoke()
        pendingWebPermission = next
    }

    val dismissPopup: () -> Unit = {
        popupWebView?.let { popup ->
            runCatching {
                popup.onPause()
                popup.stopLoading()
                popup.loadUrl("about:blank")
                (popup.parent as? ViewGroup)?.removeView(popup)
                popup.removeAllViews()
                popup.destroy()
            }
        }
        popupWebView = null
    }

    DisposableEffect(tab.id) {
        onDispose {
            // Detach the callback bridge first so teardown callbacks cannot mutate
            // state owned by a composition that is already being disposed.
            viewModel.getWebView(tab.id)?.let(WebViewUiCallbackBridgeRegistry::clear)
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            sslWarning?.handler?.cancel()
            sslWarning = null
            pendingHttpAuth?.handler?.cancel()
            pendingHttpAuth = null
            pendingJsDialog?.result?.cancel()
            pendingJsDialog = null
            pendingWebPermission?.onDeny?.invoke()
            pendingWebPermission = null
            fullscreenCallback?.onCustomViewHidden()
            fullscreenCallback = null
            fullscreenView = null
            pendingExternalIntent = null
            pageContextTarget = null
            dismissPopup()
        }
    }

    val filePickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            pendingFileCallback?.onReceiveValue(uris.toTypedArray())
            pendingFileCallback = null
        }

    val uiHandlers =
        WebViewUiHandlers(
            onShowFileChooser = { callback ->
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = callback
                filePickerLauncher.launch(arrayOf("*/*"))
            },
            onSslWarning = { url, handler ->
                // A second error replaces the pending dialog; the superseded SslErrorHandler
                // must be cancelled or that load suspends forever waiting for proceed()/cancel().
                sslWarning?.handler?.cancel()
                sslWarning = PendingSslWarning(url, handler)
            },
            onRequestHttpAuth = { pending ->
                authUsername = ""
                authPassword = ""
                pendingHttpAuth?.handler?.cancel()
                pendingHttpAuth = pending
            },
            onRequestJsDialog = { pending ->
                val host = runCatching { Uri.parse(pending.origin).host }.getOrNull()
                if (host != null && host == jsDialogsSuppressedFor) {
                    pending.result.cancel()
                } else {
                    pendingJsDialog?.takeIf { it !== pending }?.result?.cancel()
                    pendingJsDialog = pending
                }
            },
            onRequestWebPermission = { request, currentUrl ->
                val resources = request.resources.toList()
                val androidPermissions = WebPermissionPolicy.androidPermissionsForCapture(resources)
                val origin = request.origin.toString()
                val sitePermissions = SitePermissionStore(context)
                val rememberedGrant =
                    !tab.isIncognito && resources.isNotEmpty() &&
                        resources.all { sitePermissions.isGranted(origin, it) } &&
                        androidPermissions?.all { permission ->
                            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                        } == true
                if (
                    androidPermissions == null ||
                    !WebPermissionPolicy.isSameSecureOrigin(origin, currentUrl.orEmpty())
                ) {
                    request.deny()
                } else if (rememberedGrant) {
                    request.grant(resources.toTypedArray())
                } else {
                    val descriptionResId =
                        when {
                            resources.contains(WebPermissionPolicy.CAMERA_RESOURCE) &&
                                resources.contains(WebPermissionPolicy.MICROPHONE_RESOURCE) -> {
                                R.string.web_permission_camera_microphone
                            }

                            resources.contains(WebPermissionPolicy.CAMERA_RESOURCE) -> {
                                R.string.web_permission_camera
                            }

                            else -> {
                                R.string.web_permission_microphone
                            }
                        }
                    showPermissionPrompt(
                        PendingWebPermission(
                            tabId = tab.id,
                            origin = origin,
                            descriptionResId = descriptionResId,
                            androidPermissions = androidPermissions,
                            resources = resources,
                            permissionRequest = request,
                            onGrant = { granted ->
                                if (!tab.isIncognito) sitePermissions.rememberGrant(origin, granted)
                                request.grant(granted.toTypedArray())
                            },
                            onDeny = { request.deny() },
                        ),
                    )
                }
            },
            onRequestGeolocation = { origin, currentUrl, callback ->
                val sitePermissions = SitePermissionStore(context)
                val geoPermissionsAvailable =
                    WebPermissionPolicy.locationAndroidPermissions.any { permission ->
                        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                    }
                if (!WebPermissionPolicy.isSameSecureOrigin(origin, currentUrl.orEmpty())) {
                    callback.invoke(origin, false, false)
                } else if (!tab.isIncognito && geoPermissionsAvailable &&
                    sitePermissions.isGranted(origin, "GEOLOCATION")
                ) {
                    // retain=false: SitePermissionStore is the only persistence layer. The
                    // WebView-internal cache would survive "clear browsing data" and silently
                    // auto-grant future requests (including incognito) without re-entering
                    // this secure-origin gate.
                    callback.invoke(origin, true, false)
                } else {
                    showPermissionPrompt(
                        PendingWebPermission(
                            tabId = tab.id,
                            origin = origin,
                            descriptionResId = R.string.web_permission_location,
                            androidPermissions = WebPermissionPolicy.locationAndroidPermissions,
                            isGeolocation = true,
                            onGrant = {
                                if (!tab.isIncognito) sitePermissions.rememberGrant(origin, listOf("GEOLOCATION"))
                                // retain=false, see the remembered-grant branch above.
                                callback.invoke(origin, true, false)
                            },
                            onDeny = { callback.invoke(origin, false, false) },
                        ),
                    )
                }
            },
            onCancelWebPermission = { request ->
                val pending = pendingWebPermission
                if (pending?.permissionRequest === request) {
                    pending.onDeny()
                    pendingWebPermission = null
                }
            },
            onCancelGeolocation = {
                val pending = pendingWebPermission
                if (pending?.tabId == tab.id && pending.isGeolocation) {
                    pending.onDeny()
                    pendingWebPermission = null
                }
            },
            onEnterFullscreen = { view, callback ->
                fullscreenView = view
                fullscreenCallback = callback
            },
            onExitFullscreen = {
                fullscreenView = null
                fullscreenCallback?.onCustomViewHidden()
                fullscreenCallback = null
            },
            onExternalIntent = { intent, label ->
                pendingExternalIntent = intent to label
            },
            onPageContextMenu = { target ->
                pageContextTarget = target
            },
            onOpenPopup = { resultMessage, isUserGesture, openerUrl ->
                if (!isUserGesture) {
                    viewModel.onPopupBlocked()
                    false
                } else {
                    val currentTab = viewModel.tabs.value.firstOrNull { it.id == tab.id } ?: tab
                    val popup =
                        createPopupWebView(
                            PopupWebViewConfig(
                                context = context,
                                tab = currentTab,
                                settings = viewModel.settings.value,
                                parentUrl = openerUrl.orEmpty(),
                                viewModel = viewModel,
                                onTitleChanged = { title -> popupTitle = title },
                                onClosePopup = dismissPopup,
                                onExternalIntent = { intent, label ->
                                    pendingExternalIntent = intent to label
                                },
                            ),
                        )
                    dismissPopup()
                    popupWebView = popup
                    val transport = resultMessage.obj as? WebView.WebViewTransport
                    transport?.webView = popup
                    resultMessage.sendToTarget()
                    true
                }
            },
        )

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val frame =
                    FrameLayout(ctx).apply {
                        layoutParams =
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                    }
                // Pull-to-refresh like mobile Chrome. A gesture only starts when the page's root
                // scroller is at the very top, so in-page scrolling is never hijacked.
                SwipeRefreshLayout(ctx).apply {
                    layoutParams =
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    addView(frame)
                    setOnChildScrollUpCallback { _, _ ->
                        val web = frame.getChildAt(0) as? WebView
                        web == null || web.scrollY > 0 || web.canScrollVertically(-1)
                    }
                    setOnRefreshListener {
                        viewModel.pullToRefresh()
                        postDelayed({ isRefreshing = false }, 700L)
                    }
                }
            },
            update = { swipe ->
                swipe.isEnabled = !tab.isStartPage && settings.pullToRefreshEnabled
                val container = swipe.contentFrame()
                val existingWebView = viewModel.getWebView(tab.id)
                val targetWebView =
                    existingWebView?.also { cached ->
                        WebViewUiCallbackBridgeRegistry.update(cached, uiHandlers)
                    } ?: createConfiguredWebView(
                        context = context,
                        tab = tab,
                        settings = settings,
                        viewModel = viewModel,
                        uiHandlers = uiHandlers,
                    ).also { created ->
                        val savedBundle = viewModel.consumeSavedTabState(tab.id)
                        viewModel.registerWebView(tab.id, created)
                        val restored = savedBundle != null && created.restoreState(savedBundle) != null
                        // After a renderer crash the tab shows the crash page and the user
                        // decides when to retry; auto-reloading tab.url here would clear it on
                        // onPageStarted and could loop forever on a page that kills the renderer.
                        if (!restored && tab.url.isNotBlank() && tab.loadError?.isRendererCrash != true) {
                            viewModel.loadUrlWithPrivacy(created, tab.url)
                        }
                        // A find-in-page session survives WebView recreation (rotation,
                        // hibernation); re-apply the persisted query so highlights do not
                        // silently vanish until the user retypes.
                        viewModel.findInPageQuery.value
                            .takeIf { it.isNotBlank() }
                            ?.let { query -> created.findAllAsync(query) }
                    }

                // Keep only the active tab's WebView attached to the FrameLayout
                if (container.childCount != 1 || container.getChildAt(0) !== targetWebView) {
                    container.removeAllViews()
                    (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                    container.addView(
                        targetWebView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }

                WebViewConfigurator.configure(
                    webView = targetWebView,
                    isIncognito = tab.isIncognito,
                    desktopMode = tab.isDesktopMode,
                    javaScriptEnabled = settings.javaScriptEnabled,
                    blockThirdPartyCookiesIncognito = settings.blockThirdPartyCookiesIncognito,
                    textZoomPercent = settings.textZoomPercent,
                    passkeyEnabledForTab = viewModel.isPasskeyEnabledForWebView(tab),
                )
            },
        )

        tab.loadError?.let { error ->
            BrowserErrorPage(
                error = error,
                onRetry = { viewModel.retryAfterLoadError() },
                modifier = Modifier.fillMaxSize(),
            )
        }

        pendingExternalIntent?.let { (intent, label) ->
            ExternalAppDialog(
                targetLabel = label,
                onOpen = {
                    pendingExternalIntent = null
                    runCatching { context.startActivity(intent) }
                        .onFailure { viewModel.showToast(s.externalAppFailed) }
                },
                onDismiss = { pendingExternalIntent = null },
            )
        }

        pageContextTarget?.let { target ->
            PageContextMenuDialog(
                target = target,
                isIncognito = tab.isIncognito,
                onOpenInNewTab = { url ->
                    pageContextTarget = null
                    viewModel.createNewTab(isIncognito = false, initialUrl = url)
                },
                onOpenInIncognitoTab = { url ->
                    pageContextTarget = null
                    viewModel.createNewTab(isIncognito = true, initialUrl = url)
                },
                onCopy = { url ->
                    pageContextTarget = null
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("URL", url))
                    viewModel.showToast(s.toastLinkCopied)
                },
                onShare = { url ->
                    pageContextTarget = null
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                    runCatching { context.startActivity(Intent.createChooser(share, s.ctxShareLink)) }
                },
                onDownload = { url ->
                    pageContextTarget = null
                    viewModel.downloadGenericUrl(url, "", null)
                },
                onDismiss = { pageContextTarget = null },
            )
        }

        // Printing lives in the browser overflow menu, so the page keeps its full width.

        // OAuth / Google Sign-In / Multi-Window Popup Overlay
        popupWebView?.let { popup ->
            Dialog(
                onDismissRequest = dismissPopup,
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = s.secureSignInDesc,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = popupTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = dismissPopup,
                                modifier = Modifier.testTag("close_popup_button"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = s.closeWindowDesc)
                            }
                        }
                        AndroidView(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            factory = { popup },
                        )
                    }
                }
            }
        }

        // Fullscreen Video Overlay
        fullscreenView?.let { fsView ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { fsView },
                )
            }
        }

        pendingWebPermission?.let { pending ->
            AlertDialog(
                onDismissRequest = {
                    pending.onDeny()
                    pendingWebPermission = null
                },
                title = { Text(s.webPermissionTitle) },
                text = {
                    Text(
                        String.format(
                            Locale.ROOT,
                            s.webPermissionBodyFormat,
                            when (pending.descriptionResId) {
                                R.string.web_permission_camera -> s.webPermissionCamera
                                R.string.web_permission_microphone -> s.webPermissionMicrophone
                                R.string.web_permission_camera_microphone -> s.webPermissionCameraMicrophone
                                R.string.web_permission_location -> s.webPermissionLocation
                                else -> error("Unsupported web permission label resource")
                            },
                            "\u2068${pending.origin}\u2069",
                        ),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            permissionLauncher.launch(pending.androidPermissions.toTypedArray())
                        },
                    ) {
                        Text(s.webPermissionAllow)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = {
                            pending.onDeny()
                            pendingWebPermission = null
                        },
                    ) {
                        Text(s.webPermissionDeny)
                    }
                },
            )
        }

        pendingHttpAuth?.let { pending ->
            AlertDialog(
                onDismissRequest = {
                    pending.handler.cancel()
                    authUsername = ""
                    authPassword = ""
                    pendingHttpAuth = null
                },
                title = { Text(String.format(s.httpAuthTitleFormat, pending.host)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(pending.realm.orEmpty())
                        OutlinedTextField(
                            value = authUsername,
                            onValueChange = { authUsername = it },
                            label = { Text(s.httpAuthUsername) },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = authPassword,
                            onValueChange = { authPassword = it },
                            label = { Text(s.httpAuthPassword) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        pending.handler.proceed(authUsername, authPassword)
                        authUsername = ""
                        authPassword = ""
                        pendingHttpAuth = null
                    }) { Text(s.httpAuthSignIn) }
                },
                dismissButton = {
                    OutlinedButton(onClick = {
                        pending.handler.cancel()
                        authUsername = ""
                        authPassword = ""
                        pendingHttpAuth = null
                    }) { Text(s.dialogCancel) }
                },
            )
        }

        pendingJsDialog?.let { pending ->
            var promptValue by remember(pending) { mutableStateOf(pending.defaultValue) }
            AlertDialog(
                onDismissRequest = {
                    pending.result.cancel()
                    pendingJsDialog = null
                },
                title = {
                    val originHost =
                        runCatching { Uri.parse(pending.origin).host }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() } ?: pending.origin.take(60)
                    Text(String.format(s.jsAlertTitleFormat, originHost))
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Pages cannot spoof long fake-UI messages: the text is capped and scrolls.
                        Text(pending.message.take(4_000), modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()))
                        if (pending.kind == "prompt") {
                            OutlinedTextField(value = promptValue, onValueChange = { promptValue = it }, singleLine = true)
                        }
                        // Dialog-loop protection (as in Chrome): stop this page's further dialogs.
                        androidx.compose.material3.TextButton(onClick = {
                            jsDialogsSuppressedFor = runCatching { Uri.parse(pending.origin).host }.getOrNull()
                            pending.result.cancel()
                            pendingJsDialog = null
                        }) { Text(s.jsDialogSuppress, style = MaterialTheme.typography.labelMedium) }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (pending.kind == "prompt") pending.promptResult?.confirm(promptValue) else pending.result.confirm()
                        pendingJsDialog = null
                    }) { Text(s.jsDialogOk) }
                },
                dismissButton = {
                    if (pending.kind != "alert") {
                        OutlinedButton(onClick = {
                            pending.result.cancel()
                            pendingJsDialog = null
                        }) { Text(s.dialogCancel) }
                    }
                },
            )
        }

        // SSL Warning Dialog
        sslWarning?.let { warning ->
            AlertDialog(
                onDismissRequest = {
                    warning.handler.cancel()
                    sslWarning = null
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = s.sslDialogIconDesc,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                title = { Text(s.sslDialogTitle) },
                text = {
                    Text(
                        String.format(s.sslDialogBodyFormat, warning.url),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                // "Back to safety" is the primary action; proceeding is a de-emphasized,
                // explicitly destructive choice (as in Chrome's interstitial).
                confirmButton = {
                    Button(
                        onClick = {
                            warning.handler.cancel()
                            sslWarning = null
                        },
                    ) {
                        Text(s.sslBackToSafetyButton)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            warning.handler.proceed()
                            sslWarning = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(s.sslProceedButton)
                    }
                },
            )
        }
    }
}

/**
 * Resolves the SwipeRefreshLayout content container without depending on child order.
 *
 * SwipeRefreshLayout inserts its progress spinner (a CircleImageView) as its very first
 * child inside the constructor, before any content child is attached, so a positional
 * lookup of the content frame returns the spinner. The previous `getChildAt(0) as
 * FrameLayout` therefore crashed the first navigation away from the start page in every
 * build with a ClassCastException (obfuscated in release APKs to "zs cannot be cast to
 * android.widget.FrameLayout"; PR #52). The frame is resolved by type instead, and a
 * missing frame self-heals so the update block can neither take the app down nor
 * silently drop the WebView.
 */
internal fun SwipeRefreshLayout.contentFrame(): FrameLayout {
    children.filterIsInstance<FrameLayout>().firstOrNull()?.let { return it }
    // Unreachable while the AndroidView factory owns construction; kept so a future
    // factory change degrades to a rebuilt container instead of a crash.
    return FrameLayout(context).also { frame ->
        frame.layoutParams =
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        addView(frame)
    }
}

@SuppressLint("JavascriptInterface")
private fun createConfiguredWebView(
    context: android.content.Context,
    tab: BrowserTab,
    settings: BrowserSettings,
    viewModel: BrowserViewModel,
    uiHandlers: WebViewUiHandlers,
): WebView {
    val tabId = tab.id
    return WebView(context).apply {
        val hostWebView = this
        val uiBridge = WebViewUiCallbackBridgeRegistry.attach(this, uiHandlers)
        WebViewCallbackDisposer.register(this) { uiBridge.clear() }
        // AndroidX MULTI_PROFILE must be applied before any WebView API is touched.
        val privateProfileReady =
            WebViewConfigurator.configure(
                webView = this,
                isIncognito = tab.isIncognito,
                desktopMode = tab.isDesktopMode,
                javaScriptEnabled = settings.javaScriptEnabled,
                blockThirdPartyCookiesIncognito = settings.blockThirdPartyCookiesIncognito,
                textZoomPercent = settings.textZoomPercent,
                passkeyEnabledForTab = viewModel.isPasskeyEnabledForWebView(tab),
            )
        if (tab.isIncognito && !privateProfileReady) {
            viewModel.onIncognitoIsolationUnavailable()
        }
        layoutParams =
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )

        // Register the media hook (and privacy signals) to run before any page script in every
        // frame, so early MSE/fetch/XHR media requests are never missed. The scripts are
        // idempotent, so the onPageStarted evaluateJavascript fallback stays harmless.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            viewModel.documentStartScripts(tab.isIncognito).forEach { script ->
                runCatching { WebViewCompat.addDocumentStartJavaScript(this, script, setOf("*")) }
            }
        }

        // Long-press context menu for links and images.
        setOnLongClickListener {
            val hit = hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val link = hit.extra?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    if (link == null) {
                        false
                    } else {
                        uiBridge.onPageContextMenu(PageContextTarget(linkUrl = link, imageUrl = null))
                        true
                    }
                }

                WebView.HitTestResult.IMAGE_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val image = hit.extra?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    if (hit.type != WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                        if (image == null) {
                            false
                        } else {
                            uiBridge.onPageContextMenu(PageContextTarget(linkUrl = null, imageUrl = image))
                            true
                        }
                    } else {
                        // requestFocusNodeHref is asynchronous: the href only lands in the
                        // message after the WebView dispatches it, so reading message.data
                        // synchronously (the old code) always returned null and image-anchor
                        // long presses never offered "open link".
                        val hrefHandler =
                            Handler(Looper.getMainLooper()) { msg ->
                                val href =
                                    msg.data
                                        .getString("url")
                                        ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                                if (image == null && href == null) {
                                    false
                                } else {
                                    uiBridge.onPageContextMenu(PageContextTarget(linkUrl = href, imageUrl = image))
                                    true
                                }
                            }
                        requestFocusNodeHref(Message.obtain(hrefHandler))
                        true
                    }
                }

                else -> {
                    false
                }
            }
        }

        // The bridge used to be called NavaMediaBridge; both names are registered for the same
        // object so already-injected scripts keep working (ADR 0002).
        val mediaBridge =
            object {
                // Every bridge call is size-capped and rate-limited per tab; downstream
                // verification (probe/MIME/DRM checks) still applies to every payload.
                @JavascriptInterface
                fun onMediaFound(json: String?) {
                    if (json.isNullOrEmpty() || json.length > BridgeGuard.MAX_JSON_CHARS) return
                    if (!viewModel.allowBridgeCall(tabId, "dom")) return
                    viewModel.onDomMediaSniffed(tabId, json)
                }

                @JavascriptInterface
                fun onHookedUrl(
                    url: String?,
                    titleHint: String?,
                ) {
                    if (!BridgeGuard.isAcceptableUrl(url)) return
                    // isAcceptableUrl rejects null, but Kotlin cannot smart-cast through a
                    // custom predicate; bind once so a future guard change cannot NPE here.
                    val acceptedUrl = url ?: return
                    if (!viewModel.allowBridgeCall(tabId, "hook")) return
                    viewModel.onHookedMediaUrl(tabId, acceptedUrl.trim(), BridgeGuard.clip(titleHint, BridgeGuard.MAX_TITLE_CHARS))
                }

                @JavascriptInterface
                fun onHookedResource(
                    url: String?,
                    titleHint: String?,
                    contentType: String?,
                ) {
                    if (!BridgeGuard.isAcceptableUrl(url)) return
                    val acceptedUrl = url ?: return
                    if (!viewModel.allowBridgeCall(tabId, "hook")) return
                    viewModel.onHookedResource(
                        tabId,
                        acceptedUrl.trim(),
                        BridgeGuard.clip(titleHint, BridgeGuard.MAX_TITLE_CHARS),
                        BridgeGuard.clip(contentType, 256),
                    )
                }

                @JavascriptInterface
                fun onMseBufferObserved(
                    mimeType: String,
                    byteLength: Int,
                    sourceUrl: String,
                    responseContentType: String,
                    responseStatus: Int,
                    contentRange: String,
                ) {
                    if (!BridgeGuard.isAcceptableUrl(sourceUrl)) return
                    if (!viewModel.allowBridgeCall(tabId, "mse")) return
                    viewModel.onMseNetworkSourceObserved(
                        tabId = tabId,
                        sourceBufferMimeType = BridgeGuard.clip(mimeType, 256),
                        responseContentType = BridgeGuard.clip(responseContentType, 256),
                        sourceUrl = sourceUrl.trim(),
                        byteLength = byteLength,
                        responseStatus = responseStatus,
                        contentRange = BridgeGuard.clip(contentRange, 128),
                    )
                }

                @JavascriptInterface
                fun onPasskeyRequest() {
                    if (!viewModel.allowBridgeCall(tabId, "passkey")) return
                    viewModel.onWebAuthnRequestDetected(tabId)
                }
            }
        BridgeContracts.MEDIA_BRIDGE_NAMES.forEach { addJavascriptInterface(mediaBridge, it) }

        // The bridge used to be called NavaConsoleBridge; both names are registered for the same
        // object so already-injected scripts keep working (ADR 0002).
        val consoleBridge =
            object {
                @JavascriptInterface
                fun onLog(
                    level: String?,
                    msg: String?,
                    source: String?,
                ) {
                    if (!viewModel.allowBridgeCall(tabId, "console")) return
                    viewModel.onConsoleLog(
                        tabId,
                        BridgeGuard.clip(level, 16),
                        BridgeGuard.clip(msg, BridgeGuard.MAX_LOG_CHARS),
                        BridgeGuard.clip(source, 256),
                    )
                }
            }
        BridgeContracts.CONSOLE_BRIDGE_NAMES.forEach { addJavascriptInterface(consoleBridge, it) }

        setDownloadListener { url, _, contentDisposition, mimeType, _ ->
            viewModel.downloadGenericUrl(url, mimeType, contentDisposition)
        }

        webViewClient =
            object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        val pageHost = runCatching { Uri.parse(view?.url.orEmpty()).host }.getOrNull()
                        if (
                            AdBlockerEngine.shouldBlockAdRedirect(
                                url,
                                pageHost,
                                viewModel.settings.value.adBlockEnabled,
                            )
                        ) {
                            viewModel.incrementBlockedAd(tabId)
                            return true // Block off-domain ad redirect cleanly like Aloha
                        }
                        if (request.isForMainFrame) {
                            val upgraded = viewModel.httpsUpgradeFor(tabId, url)
                            if (upgraded != null && view != null) {
                                viewModel.loadUrlWithPrivacy(view, upgraded)
                                return true
                            }
                        }
                        return false
                    }
                    // Internal schemes are handled by the WebView itself.
                    if (url.startsWith("about:") || url.startsWith("blob:")) return false
                    if (!request.isForMainFrame && url.startsWith("data:")) return false
                    // External apps: only from a user gesture or a server redirect (OAuth app
                    // links), always sanitized (BROWSABLE only, no component/flags) and confirmed.
                    if (!request.hasGesture() && !request.isRedirect) return true
                    val pm = context.packageManager
                    val decision =
                        ExternalIntentPolicy.resolve(url) { candidate ->
                            runCatching { candidate.resolveActivity(pm) != null }.getOrDefault(false)
                        }
                    when (decision) {
                        is ExternalIntentPolicy.Decision.LoadInBrowser -> {
                            view?.let { viewModel.loadUrlWithPrivacy(it, decision.url) }
                        }

                        is ExternalIntentPolicy.Decision.LaunchExternal -> {
                            uiBridge.onExternalIntent(decision.intent, decision.targetLabel)
                        }

                        ExternalIntentPolicy.Decision.Block -> {
                            Unit
                        }
                    }
                    return true
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    super.onReceivedError(view, request, error)
                    if (request == null || !request.isForMainFrame) return
                    val description = error?.description?.toString().orEmpty()
                    // Cancelled navigations (stop button, download hand-off) are not errors.
                    if (description.contains("ERR_ABORTED", ignoreCase = true)) return
                    val fallback = viewModel.onMainFrameError(tabId, request.url.toString(), description)
                    if (fallback != null && view != null) viewModel.loadUrlWithPrivacy(view, fallback)
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    // Returning true keeps the app alive; the dead WebView is destroyed and the tab
                    // shows a crash page that recreates it on retry.
                    if (view == null) return false
                    // RenderProcessGoneDetail#didCrash() only exists from API 26; below that the
                    // renderer is always reported as an OOM kill, which the tab handles the same way.
                    val crashed =
                        detail != null &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            detail.didCrash()
                    viewModel.onRendererGone(tabId, view, crashed = crashed)
                    return true
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString() ?: return null
                    // Ad blocking, header harvesting and the transparent manifest proxy.
                    return viewModel.interceptRequest(
                        tabId = tabId,
                        requestUrl = reqUrl,
                        method = request.method ?: "GET",
                        isMainFrame = request.isForMainFrame,
                        headers = request.requestHeaders ?: emptyMap(),
                    )
                }

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: Bitmap?,
                ) {
                    super.onPageStarted(view, url, favicon)
                    if (!url.isNullOrBlank()) {
                        viewModel.onPageStarted(tabId, url)
                        viewModel.injectStartExtensions(tabId, url)
                    }
                }

                override fun onPageFinished(
                    view: WebView?,
                    url: String?,
                ) {
                    super.onPageFinished(view, url)
                    if (!url.isNullOrBlank() && url != "about:blank") {
                        viewModel.onPageFinished(
                            tabId = tabId,
                            url = url,
                            title = view?.title,
                            canBack = view?.canGoBack() == true,
                            canForward = view?.canGoForward() == true,
                        )
                    }
                }

                @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.O_MR1)
                override fun onSafeBrowsingHit(
                    view: WebView?,
                    request: WebResourceRequest?,
                    threatType: Int,
                    callback: android.webkit.SafeBrowsingResponse?,
                ) {
                    // Chromium's interstitial with "Back to safety" as the primary action; reporting
                    // is opt-in by the user from the interstitial itself.
                    callback?.showInterstitial(true)
                    if (request?.isForMainFrame == true) {
                        viewModel.onSafeBrowsingBlocked(tabId, request.url?.toString().orEmpty())
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request?.isForMainFrame == true && errorResponse != null) {
                        android.util.Log.i("SalviaWebView", "HTTP ${errorResponse.statusCode} for main frame of tab $tabId")
                    }
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler,
                    host: String,
                    realm: String?,
                ) {
                    uiBridge.onRequestHttpAuth(PendingHttpAuth(host, realm, handler))
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    if (handler != null) {
                        uiBridge.onSslWarning(error?.url ?: view?.url.orEmpty(), handler)
                    }
                }
            }

        webChromeClient =
            object : WebChromeClient() {
                override fun onJsAlert(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?,
                ): Boolean {
                    if (result == null) return false
                    uiBridge.onRequestJsDialog(PendingJsDialog("alert", url.orEmpty(), message.orEmpty(), "", result))
                    return true
                }

                override fun onJsConfirm(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    result: JsResult?,
                ): Boolean {
                    if (result == null) return false
                    uiBridge.onRequestJsDialog(PendingJsDialog("confirm", url.orEmpty(), message.orEmpty(), "", result))
                    return true
                }

                override fun onJsPrompt(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    defaultValue: String?,
                    result: JsPromptResult?,
                ): Boolean {
                    if (result == null) return false
                    uiBridge.onRequestJsDialog(
                        PendingJsDialog(
                            kind = "prompt",
                            origin = url.orEmpty(),
                            message = message.orEmpty(),
                            defaultValue = defaultValue.orEmpty(),
                            result = result,
                            promptResult = result,
                        ),
                    )
                    return true
                }

                override fun onProgressChanged(
                    view: WebView?,
                    newProgress: Int,
                ) {
                    viewModel.onPageProgress(tabId, newProgress)
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    consoleMessage?.let {
                        viewModel.onConsoleLog(
                            tabId = tabId,
                            level = it.messageLevel().name,
                            message = it.message(),
                            source = "${it.sourceId().substringAfterLast('/')}:${it.lineNumber()}",
                        )
                    }
                    return super.onConsoleMessage(consoleMessage)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    if (filePathCallback == null) return false
                    uiBridge.onShowFileChooser(filePathCallback)
                    return true
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    if (resultMsg == null) return false
                    return uiBridge.onOpenPopup(resultMsg, isUserGesture, view?.url)
                }

                override fun onShowCustomView(
                    view: View?,
                    callback: CustomViewCallback?,
                ) {
                    if (view != null && callback != null) {
                        uiBridge.onEnterFullscreen(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    uiBridge.onExitFullscreen()
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    uiBridge.onRequestWebPermission(request, hostWebView.url)
                }

                override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                    if (request != null) uiBridge.onCancelWebPermission(request)
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?,
                ) {
                    if (origin.isNullOrBlank() || callback == null) {
                        callback?.invoke(origin.orEmpty(), false, false)
                        return
                    }
                    uiBridge.onRequestGeolocation(origin, hostWebView.url, callback)
                }

                override fun onGeolocationPermissionsHidePrompt() {
                    uiBridge.onCancelGeolocation()
                }
            }
    }
}

private data class PopupWebViewConfig(
    val context: android.content.Context,
    val tab: BrowserTab,
    val settings: BrowserSettings,
    val parentUrl: String,
    val viewModel: BrowserViewModel,
    val onTitleChanged: (String) -> Unit,
    val onClosePopup: () -> Unit,
    val onExternalIntent: (Intent, String) -> Unit,
)

private fun createPopupWebView(config: PopupWebViewConfig): WebView {
    val context = config.context
    val tab = config.tab
    val settings = config.settings
    val parentUrl = config.parentUrl
    val viewModel = config.viewModel
    val onTitleChanged = config.onTitleChanged
    val onClosePopup = config.onClosePopup
    val onExternalIntent = config.onExternalIntent
    val initialParentHost = runCatching { Uri.parse(parentUrl).host }.getOrNull()
    return WebView(context).apply {
        val privateProfileReady =
            WebViewConfigurator.configure(
                webView = this,
                isIncognito = tab.isIncognito,
                desktopMode = tab.isDesktopMode,
                javaScriptEnabled = settings.javaScriptEnabled,
                blockThirdPartyCookiesIncognito = settings.blockThirdPartyCookiesIncognito,
                textZoomPercent = settings.textZoomPercent,
                passkeyEnabledForTab = viewModel.isPasskeyEnabledForWebView(tab),
            )
        if (tab.isIncognito && !privateProfileReady) {
            viewModel.onIncognitoIsolationUnavailable()
        }
        webViewClient =
            object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    val currentOpenerUrl = viewModel.getWebView(tab.id)?.url.orEmpty()
                    val parentHost =
                        runCatching {
                            Uri.parse(currentOpenerUrl.ifBlank { parentUrl }).host
                        }.getOrNull() ?: initialParentHost
                    if (
                        AdBlockerEngine.shouldBlockAdRedirect(
                            url,
                            parentHost,
                            viewModel.settings.value.adBlockEnabled,
                        )
                    ) {
                        viewModel.incrementBlockedAd(tab.id)
                        onClosePopup()
                        return true
                    }
                    val scheme = request.url?.scheme?.lowercase()
                    if (scheme == "http" || scheme == "https") return false
                    // Popups (OAuth, payment) often finish by redirecting to an app scheme or an
                    // intent:// link: apply the same hardened external-intent policy as tabs.
                    val pm = context.packageManager
                    when (
                        val decision =
                            ExternalIntentPolicy.resolve(url) { candidate ->
                                runCatching { candidate.resolveActivity(pm) != null }.getOrDefault(false)
                            }
                    ) {
                        is ExternalIntentPolicy.Decision.LoadInBrowser -> {
                            view?.loadUrl(decision.url)
                        }

                        is ExternalIntentPolicy.Decision.LaunchExternal -> {
                            if (request.hasGesture() || request.isRedirect) {
                                onExternalIntent(decision.intent, decision.targetLabel)
                            }
                            if (view?.url.isNullOrBlank() || view?.url == "about:blank") onClosePopup()
                        }

                        ExternalIntentPolicy.Decision.Block -> {
                            Unit
                        }
                    }
                    return true
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null
                    return viewModel.interceptRequest(
                        tabId = tab.id,
                        requestUrl = url,
                        method = request.method ?: "GET",
                        isMainFrame = request.isForMainFrame,
                        headers = request.requestHeaders ?: emptyMap(),
                    )
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    onClosePopup()
                    return true
                }
            }
        webChromeClient =
            object : WebChromeClient() {
                override fun onReceivedTitle(
                    view: WebView?,
                    title: String?,
                ) {
                    if (!title.isNullOrBlank()) onTitleChanged(title)
                }

                override fun onCloseWindow(window: WebView?) {
                    onClosePopup()
                }
            }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
