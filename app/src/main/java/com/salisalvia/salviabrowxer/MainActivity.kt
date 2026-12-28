package com.salisalvia.salviabrowxer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.speech.RecognizerIntent
import android.view.WindowManager
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.data.local.ThemePreference
import com.salisalvia.salviabrowxer.engine.OmniboxCandidate
import com.salisalvia.salviabrowxer.engine.OmniboxSuggestionKind
import com.salisalvia.salviabrowxer.ui.ActiveSheet
import com.salisalvia.salviabrowxer.ui.BrowserViewModel
import com.salisalvia.salviabrowxer.ui.components.BookmarksSheet
import com.salisalvia.salviabrowxer.ui.components.BrowserBottomBar
import com.salisalvia.salviabrowxer.ui.components.BrowserTopBar
import com.salisalvia.salviabrowxer.ui.components.CosmicSpaceBackdrop
import com.salisalvia.salviabrowxer.ui.components.DevToolsSheet
import com.salisalvia.salviabrowxer.ui.components.DownloadsSheet
import com.salisalvia.salviabrowxer.ui.components.ExtensionsSheet
import com.salisalvia.salviabrowxer.ui.components.FloatingDownloadBubble
import com.salisalvia.salviabrowxer.ui.components.HistorySheet
import com.salisalvia.salviabrowxer.ui.components.MediaDownloaderSheet
import com.salisalvia.salviabrowxer.ui.components.SettingsSheet
import com.salisalvia.salviabrowxer.ui.components.SiteInfoSheet
import com.salisalvia.salviabrowxer.ui.components.StartPageScreen
import com.salisalvia.salviabrowxer.ui.components.TabSwitcherScreen
import com.salisalvia.salviabrowxer.ui.components.WebViewContainer
import com.salisalvia.salviabrowxer.ui.i18n.AppStrings
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.stringsFor
import com.salisalvia.salviabrowxer.ui.theme.NavaBrowserTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only handle the launch intent on a genuine launch: replaying it on every Activity
        // recreation (rotation, theme/locale change, process-death restore) duplicated the tab.
        if (savedInstanceState == null) handleIncomingIntent(intent)

        setContent {
            SalviaBrowserApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Keep getIntent() in sync so later code paths observe the newest intent.
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        // Compose disposal clears Activity-bound WebView callbacks first. The retained
        // ViewModel then snapshots and destroys WebViews so no instance keeps this Activity.
        // Release on system-initiated destroys as well (not just config changes): some OEM
        // builds report isChangingConfigurations() unreliably, and a WebView that survives
        // its destroyed Activity re-attaches the dead Context into the new hierarchy.
        val releasing = isChangingConfigurations || !isFinishing
        super.onDestroy()
        if (releasing) viewModel.releaseWebViewsForActivityRecreation()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    override fun onPause() {
        super.onPause()
        // Persist normal (non-incognito) tab sessions so they survive process death.
        viewModel.persistTabSessions()
    }

    override fun onStop() {
        super.onStop()
        viewModel.persistTabSessions()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            // "Share to SalviaBrowxer" and the system "Search" action: open the shared link, or
            // search for the shared text with the user's search engine.
            Intent.ACTION_SEND, Intent.ACTION_WEB_SEARCH, Intent.ACTION_PROCESS_TEXT -> {
                val text =
                    when (intent.action) {
                        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                        Intent.ACTION_WEB_SEARCH -> intent.getStringExtra(android.app.SearchManager.QUERY)
                        else -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                    }?.trim()?.take(4_096)
                if (!text.isNullOrBlank()) {
                    val sharedUrl = Regex("https?://\\S+").find(text)?.value
                    viewModel.createNewTab(
                        isIncognito = false,
                        initialUrl = viewModel.normalizeInputToUrl(sharedUrl ?: text),
                    )
                }
            }

            else -> {
                val dataUrl = intent.dataString
                if (!dataUrl.isNullOrBlank() && (dataUrl.startsWith("http://") || dataUrl.startsWith("https://"))) {
                    viewModel.createNewTab(isIncognito = false, initialUrl = dataUrl)
                }
            }
        }
    }
}

@Composable
fun SalviaBrowserApp(viewModel: BrowserViewModel) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val devToolsTab by viewModel.devToolsTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val extensions by viewModel.extensions.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val customAdRules by viewModel.customAdRules.collectAsStateWithLifecycle()
    val toastMessage by viewModel.statusToast.collectAsStateWithLifecycle()
    val findQuery by viewModel.findInPageQuery.collectAsStateWithLifecycle()

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var hadIncognitoTabs by remember { mutableStateOf(tabs.any { it.isIncognito }) }

    LaunchedEffect(tabs.count { it.isIncognito }) {
        val hasIncognitoTabs = tabs.any { it.isIncognito }
        if (hasIncognitoTabs) {
            hadIncognitoTabs = true
        } else if (hadIncognitoTabs) {
            // Runs after the outgoing WebViewContainer has disposed its popup and primary WebView.
            viewModel.onIncognitoSessionClosed()
            hadIncognitoTabs = false
        }
    }

    val isDarkTheme =
        when (settings.themePreference) {
            ThemePreference.DARK -> true
            ThemePreference.LIGHT -> false
            ThemePreference.SYSTEM -> isSystemInDarkTheme()
        }
    val activeExtensionsCount = extensions.count { it.isInstalled && it.isEnabled }
    val isBookmarked = !activeTab.isStartPage && bookmarks.any { it.url == activeTab.url }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Incognito hardening is stored as a setting, so it also has to be applied to the window:
    // FLAG_SECURE blocks screenshots and recents thumbnails while a private tab is in front, and
    // API 33+ can additionally suppress the task snapshot.
    val hostActivity = context.findActivity()
    // The default-browser role changes in system UI outside this process, so re-read it every
    // time the app resumes instead of only when this composition first runs.
    var isDefaultBrowser by remember(hostActivity) {
        mutableStateOf(hostActivity?.let { viewModel.isDefaultBrowser(it) } == true)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, hostActivity) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    isDefaultBrowser = hostActivity?.let { viewModel.isDefaultBrowser(it) } == true
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(
        activeTab.isIncognito,
        settings.incognitoSecureScreen,
        settings.incognitoHideFromRecents,
    ) {
        val window = hostActivity?.window ?: return@LaunchedEffect
        val secureWindow = activeTab.isIncognito && settings.incognitoSecureScreen
        if (secureWindow) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hostActivity.setRecentsScreenshotEnabled(
                !(activeTab.isIncognito && settings.incognitoHideFromRecents),
            )
        }
    }

    // Local-only omnibox candidates: the current profile's tabs, bookmarks and history.
    // Incognito tabs are only offered to incognito omniboxes so the private session never leaks.
    val omniboxCandidates =
        remember(tabs, bookmarks, history, activeTab.isIncognito) {
            buildList {
                tabs.forEach { candidateTab ->
                    if (!candidateTab.isStartPage &&
                        candidateTab.url.isNotBlank() &&
                        candidateTab.isIncognito == activeTab.isIncognito
                    ) {
                        add(
                            OmniboxCandidate(
                                title = candidateTab.title,
                                url = candidateTab.url,
                                kind = OmniboxSuggestionKind.OPEN_TAB,
                                isIncognito = candidateTab.isIncognito,
                            ),
                        )
                    }
                }
                bookmarks.forEach { bookmark ->
                    if (!bookmark.isFolder && bookmark.url.isNotBlank()) {
                        add(OmniboxCandidate(bookmark.title, bookmark.url, OmniboxSuggestionKind.BOOKMARK))
                    }
                }
                history.forEach { entry ->
                    add(
                        OmniboxCandidate(
                            title = entry.title,
                            url = entry.url,
                            kind = OmniboxSuggestionKind.HISTORY,
                            visitedAt = entry.visitedAt,
                        ),
                    )
                }
            }
        }

    // Bookmark import/export through the Storage Access Framework: no broad storage permission.
    // The stream I/O runs in the ViewModel on Dispatchers.IO — reading or writing megabytes of
    // bookmark HTML on the main thread janked the picker return.
    val exportBookmarksLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
            if (uri != null) viewModel.exportBookmarksToSafUri(context.contentResolver, uri)
        }
    val importBookmarksLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importBookmarksFromSafUri(context.contentResolver, uri)
        }

    // Voice search uses the system recognizer, so the app itself needs no microphone permission.
    val voiceSearchLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val spoken =
                result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.trim()
            if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrEmpty()) {
                viewModel.navigateActiveTab(spoken)
            }
        }

    LaunchedEffect(Unit) {
        viewModel.recoverPendingDownloads()
    }

    // Android 13+: download progress/completion notifications need the runtime permission.
    // Ask in context, the first time a download is actually running.
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!granted) viewModel.showToast(stringsFor(settings.appLanguage).toastNotificationsDenied)
        }
    val hasRunningDownload = downloads.any { it.status == "QUEUED" || it.status == "DOWNLOADING" }
    LaunchedEffect(hasRunningDownload) {
        if (hasRunningDownload && !notificationPermissionAsked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    BackHandler(enabled = activeSheet == ActiveSheet.FIND_IN_PAGE) {
        viewModel.closeSheet()
    }

    BackHandler(enabled = activeSheet == ActiveSheet.NONE && !activeTab.isStartPage) {
        viewModel.goBack()
    }

    val appStrings = remember(settings.appLanguage) { stringsFor(settings.appLanguage) }
    val layoutDirection = if (settings.appLanguage == AppLanguage.PERSIAN) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalLayoutDirection provides layoutDirection,
    ) {
        NavaBrowserTheme(
            darkTheme = isDarkTheme,
            isIncognito = activeTab.isIncognito,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val scaffoldContent: @Composable () -> Unit = {
                    Scaffold(
                        // The starfield backdrop is the browser canvas for every tab, so the
                        // scaffold itself stays transparent and lets it show through the chrome.
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            BrowserTopBar(
                                tab = activeTab,
                                isBookmarked = isBookmarked,
                                adBlockEnabled = settings.adBlockEnabled,
                                activeExtensionsCount = activeExtensionsCount,
                                findInPageActive = activeSheet == ActiveSheet.FIND_IN_PAGE,
                                findQuery = findQuery,
                                omniboxCandidates = omniboxCandidates,
                                onNavigate = { viewModel.navigateActiveTab(it) },
                                onReloadOrStop = { viewModel.reloadOrStop() },
                                onOpenSheet = { viewModel.openSheet(it) },
                                onToggleBookmark = { viewModel.toggleBookmarkActiveTab() },
                                onToggleDesktopMode = { viewModel.toggleDesktopModeForActiveTab() },
                                onCreateIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                                onFindQueryChange = { viewModel.findInPage(it) },
                                onFindNext = { viewModel.findNext(it) },
                                onCloseFind = { viewModel.closeSheet() },
                                onSharePage = {
                                    val share =
                                        Intent(Intent.ACTION_SEND)
                                            .setType("text/plain")
                                            .putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                            .putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                    runCatching {
                                        context.startActivity(Intent.createChooser(share, appStrings.menuSharePage))
                                    }
                                },
                                onToggleReaderMode = { viewModel.toggleReaderMode(isDarkTheme) },
                                onPrintPage = {
                                    printPage(
                                        host = hostActivity,
                                        context = context,
                                        appStrings = appStrings,
                                        webView = viewModel.getWebView(activeTab.id),
                                        jobName = "SalviaBrowser-${activeTab.id.take(PRINT_JOB_ID_LENGTH)}",
                                    )
                                },
                                onVoiceSearch = {
                                    val voiceIntent = viewModel.voiceSearchIntent()
                                    val launched = runCatching { voiceSearchLauncher.launch(voiceIntent) }
                                    if (launched.isFailure) {
                                        // Route through the in-app language system, not the
                                        // system locale a raw string resource would resolve to.
                                        viewModel.showToast(appStrings.toastVoiceSearchUnavailable)
                                    }
                                },
                            )
                        },
                        bottomBar = {
                            BrowserBottomBar(
                                tab = activeTab,
                                tabCount = tabs.size,
                                onBack = { viewModel.goBack() },
                                onForward = { viewModel.goForward() },
                                onHome = { viewModel.goHomeActiveTab() },
                                onOpenExtensions = { viewModel.openSheet(ActiveSheet.EXTENSIONS) },
                                onOpenTabSwitcher = { viewModel.openSheet(ActiveSheet.TABS) },
                            )
                        },
                    ) { innerPadding ->
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (activeTab.isStartPage) {
                                    StartPageScreen(
                                        isIncognito = activeTab.isIncognito,
                                        settings = settings,
                                        bookmarks = bookmarks,
                                        activeExtensionsCount = activeExtensionsCount,
                                        onNavigate = { viewModel.navigateActiveTab(it) },
                                        onOpenSheet = { viewModel.openSheet(it) },
                                        onNewIncognitoTab = { viewModel.createNewTab(isIncognito = true) },
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                    )
                                } else {
                                    WebViewContainer(
                                        tab = activeTab,
                                        settings = settings,
                                        viewModel = viewModel,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                    )
                                }
                            }

                            // Floating Magnetic Draggable Download Bubble over browser viewport
                            FloatingDownloadBubble(
                                hasMedia = activeTab.hasMainMedia,
                                mediaCount = activeTab.detectedMedia.size,
                                onClick = { viewModel.openSheet(ActiveSheet.MEDIA_DOWNLOADER) },
                            )
                        }
                    }
                }

                CosmicSpaceBackdrop(
                    isIncognito = activeTab.isIncognito,
                    showEmblemWatermark = activeTab.isStartPage,
                ) {
                    scaffoldContent()
                }

                // Overlays & Modal Sheets
                AnimatedContent(
                    targetState = activeSheet,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(170)) + scaleIn(initialScale = 0.97f, animationSpec = tween(170)))
                            .togetherWith(fadeOut(animationSpec = tween(130)))
                    },
                    label = "active_sheet_transition",
                ) { sheet ->
                    when (sheet) {
                        ActiveSheet.TABS -> {
                            TabSwitcherScreen(
                                tabs = tabs,
                                activeTabId = activeTab.id,
                                onSelectTab = { viewModel.selectTab(it) },
                                onCloseTab = { viewModel.closeTab(it) },
                                onNewTab = { incognito -> viewModel.createNewTab(isIncognito = incognito) },
                                onCloseAllIncognito = { viewModel.closeAllIncognitoTabs() },
                                onDismiss = { viewModel.closeSheet() },
                                recentlyClosedTabs = viewModel.recentlyClosedTabs.collectAsStateWithLifecycle().value,
                                onReopenRecentlyClosed = { viewModel.reopenRecentlyClosedTab(it) },
                                onTogglePinTab = { viewModel.togglePinTab(it) },
                                onDuplicateTab = { viewModel.duplicateTab(it) },
                                onCloseOtherTabs = { viewModel.closeOtherTabs(viewModel.activeTabId.value) },
                                onClearRecentlyClosed = { viewModel.clearRecentlyClosedTabs() },
                            )
                        }

                        ActiveSheet.MEDIA_DOWNLOADER -> {
                            MediaDownloaderSheet(
                                detectedMedia = activeTab.detectedMedia,
                                onStartDownload = { fileName, quality, pageUrl ->
                                    viewModel.downloadMedia(fileName, quality, pageUrl)
                                },
                                onRescanMedia = { viewModel.rescanActiveTabMedia() },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.EXTENSIONS -> {
                            ExtensionsSheet(
                                extensions = extensions,
                                onToggleEnabled = { id, enabled -> viewModel.setExtensionEnabled(id, enabled) },
                                onSetInstalled = { id, installed -> viewModel.setExtensionInstalled(id, installed) },
                                onCreateCustomExtension = { name, desc, match, runAt, js, css ->
                                    viewModel.saveCustomExtension(name, desc, match, runAt, js, css)
                                },
                                onDeleteCustomExtension = { id -> viewModel.deleteCustomExtension(id) },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.DEVTOOLS -> {
                            DevToolsSheet(
                                tab = activeTab,
                                selectedTab = devToolsTab,
                                onSelectDevToolsTab = { viewModel.setDevToolsTab(it) },
                                onEvaluateJs = { viewModel.evaluateJsInActiveTab(it) },
                                onClearConsole = { viewModel.clearConsoleLogs() },
                                onClearNetwork = { viewModel.clearNetworkLogs() },
                                onRefreshDom = { viewModel.refreshDomInspection() },
                                onCopyFeedback = { viewModel.showToast(it) },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.DOWNLOADS -> {
                            DownloadsSheet(
                                downloads = downloads.filter { it.isIncognito == activeTab.isIncognito },
                                onPause = { viewModel.pauseDownload(it) },
                                onResume = { viewModel.resumeDownload(it) },
                                onStopAndSave = { viewModel.stopAndSaveDownload(it) },
                                onCancel = { viewModel.cancelDownload(it) },
                                onDelete = { viewModel.deleteDownload(it) },
                                onRename = { download, name -> viewModel.renameDownload(download, name) },
                                onClearFinished = { viewModel.clearFinishedDownloads() },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.BOOKMARKS -> {
                            BookmarksSheet(
                                bookmarks = bookmarks,
                                onOpenUrl = { viewModel.navigateActiveTab(it) },
                                onAddBookmark = { t, u, p -> viewModel.addQuickBookmark(t, u, p) },
                                onDeleteBookmark = { viewModel.removeBookmark(it) },
                                onExportBookmarks = { exportBookmarksLauncher.launch("salvia-bookmarks.html") },
                                onImportBookmarks = {
                                    importBookmarksLauncher.launch(
                                        arrayOf("text/html", "application/json", "text/plain"),
                                    )
                                },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.HISTORY -> {
                            HistorySheet(
                                history = history,
                                onOpenUrl = { viewModel.navigateActiveTab(it) },
                                onDeleteItem = { viewModel.deleteHistoryItem(it) },
                                onClearAll = { viewModel.clearHistory() },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.SITE_INFO -> {
                            SiteInfoSheet(
                                tab = activeTab,
                                adBlockEnabled = settings.adBlockEnabled,
                                isSiteWhitelisted =
                                    viewModel.isHostWhitelisted(
                                        runCatching {
                                            android.net.Uri
                                                .parse(activeTab.url)
                                                .host
                                        }.getOrNull(),
                                    ),
                                onToggleSiteAdBlock = { host -> viewModel.toggleSiteAdBlock(host) },
                                onToggleDesktopMode = { viewModel.toggleDesktopModeForActiveTab() },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.SETTINGS -> {
                            SettingsSheet(
                                settings = settings,
                                customAdRules = customAdRules,
                                onToggleAdBlock = { viewModel.setAdBlockEnabled(it) },
                                onToggleTrackerBlock = { viewModel.setTrackerBlockEnabled(it) },
                                onToggleHttpsUpgrade = { viewModel.setHttpsUpgradeEnabled(it) },
                                onToggleIncognito3pCookies = { viewModel.setIncognito3pCookieBlock(it) },
                                onToggleJavaScript = { viewModel.setJavaScriptEnabled(it) },
                                onToggleDoNotTrack = { viewModel.setDoNotTrackEnabled(it) },
                                onToggleCookieBanner = { viewModel.setCookieBannerAutoReject(it) },
                                onToggleMediaDetection = { viewModel.setMediaDetectionEnabled(it) },
                                onTogglePullToRefresh = { viewModel.setPullToRefreshEnabled(it) },
                                onSelectSearchEngine = { viewModel.setSearchEngine(it) },
                                onSelectStartupBehavior = { viewModel.setStartupBehavior(it) },
                                onSelectTheme = { viewModel.setThemePreference(it) },
                                onSelectLanguage = { viewModel.setAppLanguage(it) },
                                onAddAdRule = { pat, wl -> viewModel.addCustomAdRule(pat, wl) },
                                onDeleteAdRule = { viewModel.deleteAdRule(it) },
                                onSaveHomepage = { viewModel.setHomepageUrl(it) },
                                onToggleIncognitoSecureScreen = { viewModel.setIncognitoSecureScreen(it) },
                                onToggleIncognitoHideFromRecents = { viewModel.setIncognitoHideFromRecents(it) },
                                onSetTextZoomPercent = { viewModel.setTextZoomPercent(it) },
                                onRequestDefaultBrowser = {
                                    hostActivity?.let { viewModel.requestDefaultBrowserRole(it) }
                                },
                                isDefaultBrowser = isDefaultBrowser,
                                onClearAllBrowsingData = { viewModel.clearAllBrowsingData() },
                                onDismiss = { viewModel.closeSheet() },
                            )
                        }

                        ActiveSheet.FIND_IN_PAGE, ActiveSheet.NONE -> {
                            Unit
                        }
                    }
                }
            }
        }
    }
}

/** Runs the native print pipeline; the system dialog also offers Save as PDF. */
private fun printPage(
    host: Activity?,
    context: Context,
    appStrings: AppStrings,
    webView: WebView?,
    jobName: String,
) {
    val printManager = host?.getSystemService(Context.PRINT_SERVICE) as? PrintManager
    if (webView == null || printManager == null) {
        Toast.makeText(context, appStrings.printUnavailable, Toast.LENGTH_SHORT).show()
        return
    }
    val started =
        runCatching {
            printManager.print(
                jobName,
                webView.createPrintDocumentAdapter("SalviaBrowser"),
                PrintAttributes.Builder().build(),
            )
        }
    if (started.isFailure) {
        Toast.makeText(context, appStrings.printFailed, Toast.LENGTH_SHORT).show()
    }
}

private const val PRINT_JOB_ID_LENGTH = 8

/** Resolves the Activity hosting this composition (the app has a single ComponentActivity). */
private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
