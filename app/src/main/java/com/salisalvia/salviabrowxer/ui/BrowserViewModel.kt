package com.salisalvia.salviabrowxer.ui

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salisalvia.salviabrowxer.data.local.AdBlockRuleEntity
import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import com.salisalvia.salviabrowxer.data.local.BrowserDatabase
import com.salisalvia.salviabrowxer.data.local.BrowserRepository
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import com.salisalvia.salviabrowxer.data.local.ExtensionEntity
import com.salisalvia.salviabrowxer.data.local.HistoryEntity
import com.salisalvia.salviabrowxer.data.local.PreferencesRepository
import com.salisalvia.salviabrowxer.data.local.RecentlyClosedTabEntity
import com.salisalvia.salviabrowxer.data.local.SearchEngine
import com.salisalvia.salviabrowxer.data.local.StartupBehavior
import com.salisalvia.salviabrowxer.data.local.TabSessionEntity
import com.salisalvia.salviabrowxer.data.local.ThemePreference
import com.salisalvia.salviabrowxer.engine.AdBlockerEngine
import com.salisalvia.salviabrowxer.engine.BlockCategory
import com.salisalvia.salviabrowxer.engine.BlockDecision
import com.salisalvia.salviabrowxer.engine.BlockedStatsAccumulator
import com.salisalvia.salviabrowxer.engine.BookmarkIo
import com.salisalvia.salviabrowxer.engine.BookmarkNode
import com.salisalvia.salviabrowxer.engine.BridgeGuard
import com.salisalvia.salviabrowxer.engine.BrowserScripts
import com.salisalvia.salviabrowxer.engine.CookieBannerEngine
import com.salisalvia.salviabrowxer.engine.DirectDownloadRequestPolicy
import com.salisalvia.salviabrowxer.engine.DownloadFileAccess
import com.salisalvia.salviabrowxer.engine.DownloadFilePolicy
import com.salisalvia.salviabrowxer.engine.DownloadRuntime
import com.salisalvia.salviabrowxer.engine.ExtensionEngine
import com.salisalvia.salviabrowxer.engine.FlatBookmark
import com.salisalvia.salviabrowxer.engine.HttpsUpgradePolicy
import com.salisalvia.salviabrowxer.engine.IncognitoPasskeyGrant
import com.salisalvia.salviabrowxer.engine.MediaDetectionPolicy
import com.salisalvia.salviabrowxer.engine.MediaManifestProxy
import com.salisalvia.salviabrowxer.engine.MediaProxyPolicy
import com.salisalvia.salviabrowxer.engine.MediaRequestHeaderPolicy
import com.salisalvia.salviabrowxer.engine.MediaRequestHeaderStore
import com.salisalvia.salviabrowxer.engine.MediaSnifferEngine
import com.salisalvia.salviabrowxer.engine.MseNetworkAttributionPolicy
import com.salisalvia.salviabrowxer.engine.PasskeyCapabilitySnapshot
import com.salisalvia.salviabrowxer.engine.PasskeyPolicy
import com.salisalvia.salviabrowxer.engine.PasskeyPromptRequest
import com.salisalvia.salviabrowxer.engine.PasskeySessionConsentStore
import com.salisalvia.salviabrowxer.engine.PasskeyTabSnapshot
import com.salisalvia.salviabrowxer.engine.SearchEngineRegistry
import com.salisalvia.salviabrowxer.engine.SitePermissionStore
import com.salisalvia.salviabrowxer.engine.StartupRestorePolicy
import com.salisalvia.salviabrowxer.engine.TabRetentionPolicy
import com.salisalvia.salviabrowxer.engine.UrlInputNormalizer
import com.salisalvia.salviabrowxer.engine.WebViewConfigurator
import com.salisalvia.salviabrowxer.ui.i18n.AppStrings
import com.salisalvia.salviabrowxer.ui.i18n.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/** Upper bound for waiting on the Room-backed ad-rule flow before reloading a page. */
private const val AD_BLOCK_RELOAD_TIMEOUT_MS = 1_000L

class BrowserViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val db = BrowserDatabase.getInstance(application)
    private val repository = BrowserRepository(db)
    private val prefsRepository = PreferencesRepository(application)
    private val mediaSniffer = MediaSnifferEngine()
    private val mediaRequestHeaderStore = MediaRequestHeaderStore()
    private val mediaManifestProxy = MediaManifestProxy(mediaSniffer)

    // Process-wide coordinator: the notification receiver and startup recovery use the
    // same scheduler facade, so no download state lives in this ViewModel.
    private val downloadCoordinator = DownloadRuntime.coordinator(application)

    private val webViews = ConcurrentHashMap<String, WebView>()
    private val bridgeGuard = BridgeGuard()
    private val httpsUpgradePolicy = HttpsUpgradePolicy()
    private val passkeyConsentStore = PasskeySessionConsentStore()
    private val antiFpSessionSeed = java.security.SecureRandom().nextInt()
    private val savedTabStates = ConcurrentHashMap<String, Bundle>()
    private val tabMruOrder = ArrayDeque<String>()
    private val pendingProbedUrls = ConcurrentHashMap.newKeySet<String>()
    private val devToolsLogStore = DevToolsLogStore()
    private val blockedStats = BlockedStatsAccumulator()
    private var statsFlushJob: kotlinx.coroutines.Job? = null
    private val sessionPersistMutex = Mutex()
    private val latestSessionSnapshot = AtomicReference<List<TabSessionEntity>>(emptyList())

    @Volatile
    private var lastDevToolsSyncMs: Long = 0L
    private var devToolsTrailingSyncJob: kotlinx.coroutines.Job? = null
    private var incognitoSessionGeneration: Long = 0L
    private var incognitoCleanupJob: kotlinx.coroutines.Job? = null

    @Volatile
    private var sessionRestoreCompleted: Boolean = false

    private val maxLiveWebViews: Int =
        runCatching {
            val am = application.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am?.isLowRamDevice == true) 2 else 3
        }.getOrDefault(3)

    private val initialTab = BrowserTab(title = "Start Page", isStartPage = true)
    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _activeSheet = MutableStateFlow(ActiveSheet.NONE)
    val activeSheet: StateFlow<ActiveSheet> = _activeSheet.asStateFlow()

    private val _devToolsTab = MutableStateFlow(DevToolsTab.CONSOLE)
    val devToolsTab: StateFlow<DevToolsTab> = _devToolsTab.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _findInPageQuery = MutableStateFlow("")
    val findInPageQuery: StateFlow<String> = _findInPageQuery.asStateFlow()

    val passkeyCapabilities: PasskeyCapabilitySnapshot = PasskeyPolicy.probeCapabilities(application)

    private val _passkeyPromptRequest = MutableStateFlow<PasskeyPromptRequest?>(null)
    val passkeyPromptRequest: StateFlow<PasskeyPromptRequest?> = _passkeyPromptRequest.asStateFlow()

    private val _incognitoPasskeyGrants = MutableStateFlow<List<IncognitoPasskeyGrant>>(emptyList())
    val incognitoPasskeyGrants: StateFlow<List<IncognitoPasskeyGrant>> = _incognitoPasskeyGrants.asStateFlow()

    private val _passkeyRevision = MutableStateFlow(0)
    val passkeyRevision: StateFlow<Int> = _passkeyRevision.asStateFlow()

    val settings: StateFlow<BrowserSettings> =
        prefsRepository.settingsFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        repository.bookmarks
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> =
        repository.history
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extensions: StateFlow<List<ExtensionEntity>> =
        repository.extensions
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloads: StateFlow<List<DownloadEntity>> =
        repository.downloads
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customAdRules: StateFlow<List<AdBlockRuleEntity>> =
        repository.customAdRules
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tabGroups: StateFlow<List<com.salisalvia.salviabrowxer.data.local.TabGroupEntity>> =
        repository.tabGroups
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val credentials: StateFlow<List<com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity>> =
        repository.credentials
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val readingList: StateFlow<List<com.salisalvia.salviabrowxer.data.local.ReadingListEntity>> =
        repository.readingList
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sitePolicies: StateFlow<List<com.salisalvia.salviabrowxer.data.local.SitePolicyEntity>> =
        repository.sitePolicies
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filterSubscriptions: StateFlow<List<com.salisalvia.salviabrowxer.data.local.FilterSubscriptionEntity>> =
        repository.filterSubscriptions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaPlaylist: StateFlow<List<com.salisalvia.salviabrowxer.data.local.MediaPlaylistItemEntity>> =
        repository.mediaPlaylist
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _findInPageState = MutableStateFlow(FindInPageState())
    val findInPageState: StateFlow<FindInPageState> = _findInPageState.asStateFlow()

    private val _lastClosedTabForUndo = MutableStateFlow<RecentlyClosedTabEntity?>(null)
    val lastClosedTabForUndo: StateFlow<RecentlyClosedTabEntity?> = _lastClosedTabForUndo.asStateFlow()

    init {
        // Clear leftovers from a previous process before any private WebView is created.
        if (WebViewConfigurator.supportsIsolatedIncognitoProfiles()) {
            WebViewConfigurator.clearIncognitoAndVolatileData(application, clearCookiesToo = false)
        }
        viewModelScope.launch(Dispatchers.IO) {
            // Leftover private downloads are swept once per process by DownloadLifecycle with a
            // process-start cutoff. Deleting every private row here could remove a transfer that
            // is still running while this ViewModel is being recreated.
            repository.ensureSeeded()
            repository.ensureDefaultFilterSubscriptions(
                com.salisalvia.salviabrowxer.engine.FilterSubscriptionsCatalog
                    .defaults(),
            )
            try {
                // Read the persisted behaviour instead of `settings.value`: the DataStore emission
                // is asynchronous, so the state holder can still hold its default at this point.
                restoreTabsIfNeeded(prefsRepository.settingsFlow.first())
            } finally {
                // Persisting is meaningless before the saved session has been read: an incoming
                // share/view intent creates a tab immediately, and writing it here would replace
                // the user's stored session before it could be restored.
                sessionRestoreCompleted = true
                persistTabSessions()
            }
        }
    }

    /**
     * Restores persisted tabs on startup according to the user's startup behavior setting.
     * Incognito tabs are never persisted and are not restored.
     *
     * The startup behaviour only ever applies to an untouched session. A share/view intent is
     * handled before the database read finishes, so replacing the tabs here would silently drop
     * the page the user just asked to open.
     */
    private suspend fun restoreTabsIfNeeded(startupSettings: BrowserSettings) {
        when (startupSettings.startupBehavior) {
            StartupBehavior.CONTINUE -> {
                val saved = repository.loadTabSessions()
                if (saved.isNotEmpty()) restoreContinueSession(saved)
            }

            StartupBehavior.HOMEPAGE -> {
                val homepage = startupSettings.homepageUrl
                if (homepage.isNotBlank()) openHomepageSession(homepage)
            }

            StartupBehavior.NEW_TAB -> { /* keep initial tab */ }
        }
    }

    /**
     * Replaces the current tab list with the persisted session, keeping any tab that arrived
     * while the database read was in flight (a share/view intent). The live list is read
     * here, inside the Main-dispatched block — not before the read — so the read-and-replace
     * stays atomic against other Main-thread tab mutations. Only the pristine placeholder
     * start page is dropped.
     */
    private suspend fun restoreContinueSession(saved: List<TabSessionEntity>) {
        withContext(Dispatchers.Main) {
            val restored =
                saved.map { entity ->
                    BrowserTab(
                        id = entity.id,
                        title = entity.title,
                        url = entity.url,
                        isStartPage = entity.isStartPage,
                        isDesktopMode = entity.isDesktopMode,
                        isPinned = entity.isPinned,
                        tabGroupId = entity.tabGroupId,
                    )
                }
            // The active tab was persisted with a positive lastActiveAt marker; older sessions
            // where every row carried the same timestamp fall back to the first tab.
            val restoredActiveId =
                saved.maxByOrNull { it.lastActiveAt }?.takeIf { it.lastActiveAt > 0L }?.id ?: saved.first().id
            // One CAS update: WebView IO threads bump per-tab counters through updateTab{}
            // concurrently, and a blind read-then-write would silently revert their writes.
            var nextActiveId = restoredActiveId
            _tabs.update { list ->
                val untouchedSession =
                    StartupRestorePolicy.canApplyStartupBehavior(
                        list.size,
                        list.firstOrNull()?.isStartPage == true,
                    )
                val openedEarlier =
                    if (untouchedSession) {
                        emptyList()
                    } else {
                        StartupRestorePolicy.openedBeforeRestore(
                            list,
                            initialTab.id,
                            { it.id },
                            { it.isStartPage },
                        )
                    }
                nextActiveId = openedEarlier.lastOrNull()?.id ?: restoredActiveId
                restored + openedEarlier
            }
            _activeTabId.value = nextActiveId
            _tabs.value.forEach { touchTabMru(it.id) }
            syncWebViewLifecycleAndMemory(_activeTabId.value)
        }
    }

    /** Opens the configured homepage, but never replaces a tab opened before the restore. */
    private suspend fun openHomepageSession(homepage: String) {
        withContext(Dispatchers.Main) {
            // Same CAS discipline as restoreContinueSession: the list replacement is one
            // atomic update against concurrent updateTab{} writes from WebView IO threads.
            var homepageTab: BrowserTab? = null
            _tabs.update { list ->
                val untouchedSession =
                    StartupRestorePolicy.canApplyStartupBehavior(
                        list.size,
                        list.firstOrNull()?.isStartPage == true,
                    )
                if (untouchedSession) {
                    val tab =
                        BrowserTab(
                            title = s().startPageTitle,
                            url = homepage,
                            isStartPage = false,
                            isIncognito = false,
                        )
                    homepageTab = tab
                    listOf(tab)
                } else {
                    list
                }
            }
            homepageTab?.let {
                _activeTabId.value = it.id
                touchTabMru(it.id)
            }
        }
    }

    private fun s(): AppStrings = stringsFor(settings.value.appLanguage)

    private fun cookieHeaderForTab(
        tab: BrowserTab,
        url: String,
    ): String {
        val tabWebView = webViews[tab.id]
        // A missing/hibernated private WebView must never fall back to normal-profile cookies.
        if (tab.isIncognito && tabWebView == null) return ""
        return WebViewConfigurator.cookieHeader(tabWebView, url, tab.isIncognito)
    }

    private fun cookieManagerForTab(tab: BrowserTab): CookieManager? =
        WebViewConfigurator.cookieManagerForTab(webViews[tab.id], tab.isIncognito)

    fun getCurrentTab(): BrowserTab = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun registerWebView(
        tabId: String,
        webView: WebView,
    ) {
        webViews[tabId] = webView
        touchTabMru(tabId)
        syncWebViewLifecycleAndMemory(activeId = _activeTabId.value)
    }

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    /**
     * WebViews are cached in this ViewModel across Activity recreation. Release every live
     * instance while the old Activity is being destroyed so no WebView retains its Activity
     * Context; the saved state is restored by the next WebViewContainer composition.
     */
    fun releaseWebViewsForActivityRecreation() {
        webViews.keys.toList().forEach(::hibernateWebView)
    }

    fun onIncognitoIsolationUnavailable() {
        _statusToast.value =
            getApplication<Application>().getString(
                com.salisalvia.salviabrowxer.R.string.incognito_isolation_unavailable,
            )
    }

    fun onPopupBlocked() {
        _statusToast.value = s().toastPopupBlocked
    }

    fun consumeSavedTabState(tabId: String): Bundle? {
        val state = savedTabStates.remove(tabId)
        updateTab(tabId) { it.copy(isHibernated = false) }
        return state
    }

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            val activeId = _activeTabId.value
            val backgroundIds = webViews.keys.filter { it != activeId }
            backgroundIds.forEach { hibernateWebView(it) }
            if (pendingProbedUrls.size > 150) {
                pendingProbedUrls.clear()
            }
        }
    }

    private fun touchTabMru(tabId: String) {
        synchronized(tabMruOrder) {
            tabMruOrder.remove(tabId)
            tabMruOrder.addFirst(tabId)
        }
    }

    private fun syncWebViewLifecycleAndMemory(activeId: String) {
        webViews.forEach { (id, wv) ->
            if (id == activeId) {
                runCatching { wv.onResume() }
            } else {
                runCatching { wv.onPause() }
            }
        }
        val evictIds =
            synchronized(tabMruOrder) {
                TabRetentionPolicy.evictableTabs(
                    mruOrder = tabMruOrder.toList(),
                    liveTabIds = webViews.keys.toSet(),
                    activeTabId = activeId,
                    maxLiveWebViews = maxLiveWebViews,
                )
            }
        evictIds.forEach { hibernateWebView(it) }
    }

    private fun hibernateWebView(tabId: String) {
        val wv = webViews.remove(tabId) ?: return
        WebViewCallbackDisposer.dispose(wv)
        // saveState can throw on a renderer-dead WebView; the teardown below must still run
        // or that WebView leaks its Activity context forever.
        val saved =
            runCatching {
                val bundle = Bundle()
                if (wv.saveState(bundle) != null) bundle else null
            }.getOrNull()
        if (saved != null) savedTabStates[tabId] = saved
        runCatching {
            wv.onPause()
            wv.stopLoading()
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.removeAllViews()
            wv.destroy()
        }
        updateTab(tabId) { it.copy(isHibernated = true, isLoading = false) }
    }

    fun openSheet(sheet: ActiveSheet) {
        _activeSheet.value = sheet
        if (sheet == ActiveSheet.TABS) {
            loadRecentlyClosedTabs()
        }
        if (sheet == ActiveSheet.DEVTOOLS) {
            syncDevToolsBuffers(_activeTabId.value)
            refreshDomInspection()
        }
        if (sheet == ActiveSheet.MEDIA_DOWNLOADER) {
            // Force a zero-latency viewport rescan so the sheet always reflects
            // the exact video or carousel slide visible right this instant.
            val tabId = _activeTabId.value
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            if (tab != null && !tab.isStartPage &&
                MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)
            ) {
                webViews[tabId]?.evaluateJavascript(
                    "if(typeof window.__salviaScanMediaNow==='function'){window.__salviaScanMediaNow();}",
                    null,
                )
            }
        }
    }

    fun closeSheet() {
        if (_activeSheet.value == ActiveSheet.FIND_IN_PAGE) {
            webViews[_activeTabId.value]?.clearMatches()
            _findInPageQuery.value = ""
        }
        _activeSheet.value = ActiveSheet.NONE
    }

    fun setDevToolsTab(tab: DevToolsTab) {
        _devToolsTab.value = tab
        syncDevToolsBuffers(_activeTabId.value)
        if (tab == DevToolsTab.DOM || tab == DevToolsTab.STORAGE) {
            refreshDomInspection()
        }
    }

    fun clearToast() {
        _statusToast.value = null
    }

    fun showToast(message: String) {
        _statusToast.value = message
    }

    // --- Tab Management ---

    /**
     * Persists the current normal (non-incognito) tabs to the database so they can be restored
     * after a restart or process death. Incognito tabs are never persisted.
     */
    fun persistTabSessions() {
        if (!sessionRestoreCompleted) return
        val activeId = _activeTabId.value
        val now = System.currentTimeMillis()
        val entities =
            _tabs.value
                .filterNot { it.isIncognito }
                .mapIndexed { index, tab ->
                    TabSessionEntity(
                        id = tab.id,
                        title = tab.title,
                        url = tab.url,
                        isStartPage = tab.isStartPage,
                        isDesktopMode = tab.isDesktopMode,
                        isPinned = tab.isPinned,
                        tabGroupId = tab.tabGroupId,
                        orderIndex = index,
                        // Only the active tab gets a positive marker so startup can restore it;
                        // the rest keep 0 so the newest marker is always the active tab.
                        lastActiveAt = if (tab.id == activeId) now else 0L,
                    )
                }
        // The database write runs on IO and several calls can overlap (onPause + onStop +
        // tab edits). The mutex serialises those writes and each write stores the newest
        // snapshot, so an older snapshot that starts late can never overwrite a newer one.
        latestSessionSnapshot.set(entities)
        viewModelScope.launch(Dispatchers.IO) {
            sessionPersistMutex.withLock {
                repository.saveTabSessions(latestSessionSnapshot.get())
            }
        }
    }

    fun createNewTab(
        isIncognito: Boolean = false,
        initialUrl: String? = null,
        isDesktopMode: Boolean = false,
    ) {
        if (isIncognito) {
            incognitoSessionGeneration += 1L
            incognitoCleanupJob?.cancel()
            incognitoCleanupJob = null
        }
        val resolved = initialUrl?.let { normalizeInputToUrl(it) }
        val strings = s()
        val newTab =
            BrowserTab(
                title = if (isIncognito) strings.incognitoTabTitle else strings.newTabTitle,
                url = resolved.orEmpty(),
                isStartPage = resolved.isNullOrBlank(),
                isIncognito = isIncognito,
                isDesktopMode = isDesktopMode,
            )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _activeSheet.value = ActiveSheet.NONE
        touchTabMru(newTab.id)
        syncWebViewLifecycleAndMemory(newTab.id)
        if (!isIncognito) persistTabSessions()
    }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
            _activeSheet.value = ActiveSheet.NONE
            touchTabMru(tabId)
            syncWebViewLifecycleAndMemory(tabId)
        }
    }

    fun closeTab(tabId: String) {
        val tabToClose = _tabs.value.firstOrNull { it.id == tabId } ?: return
        // Record recently closed tab (only normal tabs, not incognito).
        if (!tabToClose.isIncognito && !tabToClose.isStartPage) {
            val closedEntry =
                RecentlyClosedTabEntity(
                    title = tabToClose.title,
                    url = tabToClose.url,
                    isDesktopMode = tabToClose.isDesktopMode,
                )
            _lastClosedTabForUndo.value = closedEntry
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordRecentlyClosed(closedEntry)
            }
        }
        destroyWebView(tabId)
        savedTabStates.remove(tabId)
        devToolsLogStore.forgetTab(tabId)
        mediaRequestHeaderStore.clearTab(tabId)
        bridgeGuard.forgetTab(tabId)
        passkeyConsentStore.clearTab(tabId)
        if (_passkeyPromptRequest.value?.tabId == tabId) {
            _passkeyPromptRequest.value = null
        }
        publishPasskeyState()
        synchronized(tabMruOrder) { tabMruOrder.remove(tabId) }
        pendingProbedUrls.removeIf { it.startsWith("$tabId|") }

        // The whole list replacement is one CAS update: WebView IO threads may be bumping
        // per-tab counters through updateTab{} while this runs on the Main dispatcher.
        // MutableStateFlow.update{} returns Unit, so the filtered list is captured inside the
        // lambda; if CAS contention re-runs the lambda, the last captured write wins.
        var freshTab: BrowserTab? = null
        var remaining: List<BrowserTab> = emptyList()
        _tabs.update { list ->
            val next = list.filterNot { it.id == tabId }
            remaining = next
            if (next.isEmpty()) {
                val fresh = BrowserTab(title = s().startPageTitle, isStartPage = true, isIncognito = false)
                freshTab = fresh
                listOf(fresh)
            } else {
                next
            }
        }
        val fresh = freshTab
        if (fresh != null) {
            _activeTabId.value = fresh.id
            touchTabMru(fresh.id)
        } else {
            TabRetentionPolicy
                .nextActiveTab(
                    remainingTabIds = remaining.map { it.id },
                    closedTabId = tabId,
                    currentActiveId = _activeTabId.value,
                )?.let { nextId -> _activeTabId.value = nextId }
            touchTabMru(_activeTabId.value)
            syncWebViewLifecycleAndMemory(_activeTabId.value)
        }
        persistTabSessions()
    }

    // --- Recently closed tabs ---

    private val _recentlyClosedTabs = MutableStateFlow<List<RecentlyClosedTabEntity>>(emptyList())
    val recentlyClosedTabs: StateFlow<List<RecentlyClosedTabEntity>> = _recentlyClosedTabs.asStateFlow()

    fun loadRecentlyClosedTabs() {
        viewModelScope.launch(Dispatchers.IO) {
            _recentlyClosedTabs.value = repository.getRecentlyClosedTabs()
        }
    }

    fun reopenRecentlyClosedTab(closedTab: RecentlyClosedTabEntity) {
        createNewTab(initialUrl = closedTab.url, isDesktopMode = closedTab.isDesktopMode)
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeRecentlyClosedTab(closedTab.id)
            _recentlyClosedTabs.value = repository.getRecentlyClosedTabs()
        }
    }

    fun clearRecentlyClosedTabs() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearRecentlyClosedTabs()
            _recentlyClosedTabs.value = emptyList()
        }
    }

    // --- Pinned tabs ---

    fun togglePinTab(tabId: String) {
        updateTab(tabId) { it.copy(isPinned = !it.isPinned) }
        persistTabSessions()
    }

    // --- Duplicate tab ---

    fun duplicateTab(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        // Desktop mode is part of the identity the user duplicated; keeping it stops the copy
        // from silently reloading with the mobile user agent.
        createNewTab(isIncognito = tab.isIncognito, initialUrl = tab.url, isDesktopMode = tab.isDesktopMode)
    }

    // --- Close others ---

    fun closeOtherTabs(keepTabId: String) {
        val keepTab = _tabs.value.firstOrNull { it.id == keepTabId } ?: return
        // Only the keep-tab's own profile is closed: wiping normal tabs must not also destroy
        // the private session, which has its own dedicated control.
        val toClose =
            _tabs.value.filter {
                it.id != keepTabId && !it.isPinned && it.isIncognito == keepTab.isIncognito
            }
        toClose.forEach { closeTab(it.id) }
    }

    fun closeAllIncognitoTabs() {
        val incognitoIds = _tabs.value.filter { it.isIncognito }.map { it.id }
        incognitoIds.forEach { id ->
            destroyWebView(id)
            savedTabStates.remove(id)
            devToolsLogStore.forgetTab(id)
            mediaRequestHeaderStore.clearTab(id)
            bridgeGuard.forgetTab(id)
            passkeyConsentStore.clearTab(id)
            synchronized(tabMruOrder) { tabMruOrder.remove(id) }
            pendingProbedUrls.removeIf { it.startsWith("$id|") }
        }
        if (_passkeyPromptRequest.value?.tabId in incognitoIds) {
            _passkeyPromptRequest.value = null
        }
        publishPasskeyState()
        // CAS list replacement, same discipline as closeTab: MutableStateFlow.update{}
        // returns Unit, so the filtered list is captured inside the lambda.
        var freshTab: BrowserTab? = null
        var normalTabs: List<BrowserTab> = emptyList()
        _tabs.update { list ->
            val next = list.filterNot { it.isIncognito }
            normalTabs = next
            if (next.isEmpty()) {
                val fresh = BrowserTab(title = s().startPageTitle, isStartPage = true, isIncognito = false)
                freshTab = fresh
                listOf(fresh)
            } else {
                next
            }
        }
        val fresh = freshTab
        if (fresh != null) {
            _activeTabId.value = fresh.id
            touchTabMru(fresh.id)
        } else {
            if (normalTabs.none { it.id == _activeTabId.value }) {
                _activeTabId.value = normalTabs.last().id
            }
            touchTabMru(_activeTabId.value)
            syncWebViewLifecycleAndMemory(_activeTabId.value)
        }
    }

    /**
     * Called after Compose has disposed the final private WebView and any popup
     * WebView associated with it. Cleanup is profile-scoped and never touches
     * the default browsing profile.
     */
    fun onIncognitoSessionClosed() {
        val requestedGeneration = incognitoSessionGeneration
        incognitoCleanupJob?.cancel()
        incognitoCleanupJob =
            viewModelScope.launch {
                // A short grace period prevents a close/open gesture from deleting the new session.
                delay(750L)
                if (requestedGeneration != incognitoSessionGeneration || _tabs.value.any { it.isIncognito }) {
                    return@launch
                }

                // Stop private transfers and remove their Room metadata before deleting the profile.
                withContext(Dispatchers.IO) {
                    downloadCoordinator.clearIncognitoDownloads()
                }

                // ProfileStore is a UI-thread API. Revalidate after returning to Main before deletion.
                val profileCleanupSucceeded =
                    withContext(Dispatchers.Main) {
                        if (requestedGeneration != incognitoSessionGeneration || _tabs.value.any { it.isIncognito }) {
                            return@withContext null
                        }
                        WebViewConfigurator.clearIncognitoAndVolatileData(
                            getApplication(),
                            clearCookiesToo = false,
                        )
                    } ?: return@launch

                val cleanupMessage =
                    when {
                        profileCleanupSucceeded -> {
                            com.salisalvia.salviabrowxer.R.string.incognito_profile_cleared
                        }

                        !WebViewConfigurator.supportsIsolatedIncognitoProfiles() -> {
                            com.salisalvia.salviabrowxer.R.string.incognito_isolation_unavailable
                        }

                        else -> {
                            com.salisalvia.salviabrowxer.R.string.incognito_cleanup_failed
                        }
                    }
                _statusToast.value = getApplication<Application>().getString(cleanupMessage)
            }
    }

    private fun destroyWebView(tabId: String) {
        webViews.remove(tabId)?.apply {
            WebViewCallbackDisposer.dispose(this)
            onPause()
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            (parent as? ViewGroup)?.removeView(this)
            removeAllViews()
            destroy()
        }
    }

    // --- Navigation ---

    fun navigateActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val targetUrl = normalizeInputToUrl(trimmed)
        val tabId = _activeTabId.value
        updateTab(tabId) {
            it.copy(
                url = targetUrl,
                isStartPage = false,
                isLoading = true,
                progress = 10,
                detectedMedia = emptyList(),
                loadError = null,
                isReaderMode = false,
            )
        }
        webViews[tabId]?.let { loadUrlWithPrivacy(it, targetUrl) }
    }

    /** Loads a URL attaching DNT/GPC request headers when the user enabled them. */
    fun loadUrlWithPrivacy(
        webView: WebView,
        url: String,
    ) {
        val headers = privacyRequestHeaders()
        if (headers.isEmpty()) webView.loadUrl(url) else webView.loadUrl(url, headers)
    }

    fun privacyRequestHeaders(): Map<String, String> = BrowserScripts.privacyHeaders(settings.value.doNotTrackEnabled)

    /**
     * HTTPS-First for in-page navigations. Returns the https:// URL the main frame should load
     * instead, or null to continue unchanged.
     */
    fun httpsUpgradeFor(
        tabId: String,
        url: String,
    ): String? {
        val st = settings.value
        if (!st.httpsUpgradeEnabled && !st.httpsOnlyMode) return null
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull().orEmpty()
        if (host.isNotBlank() && sitePolicies.value.any { it.host.equals(host, true) && it.allowHttpDowngrade }) {
            return null
        }
        return httpsUpgradePolicy.upgradeFor(tabId, url)
    }

    /** Safe Browsing blocked a main-frame navigation; the interstitial is already showing. */
    fun onSafeBrowsingBlocked(
        tabId: String,
        url: String,
    ) {
        val safeHost = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("").ifBlank { "unknown" }
        android.util.Log.w("SalviaSafeBrowsing", "Blocked navigation to host=$safeHost in tab=$tabId")
        _statusToast.value = s().toastSafeBrowsingBlocked
    }

    /**
     * Main-frame load failure. Returns an http:// URL to fall back to when the failure was an
     * automatic HTTPS upgrade; otherwise records the error so the browser error page shows.
     */
    fun onMainFrameError(
        tabId: String,
        failingUrl: String,
        description: String,
    ): String? {
        val fallback = httpsUpgradePolicy.fallbackFor(tabId, failingUrl)
        if (fallback != null) {
            val host = runCatching { Uri.parse(failingUrl).host?.lowercase() }.getOrNull().orEmpty()
            val downgradeAllowed = sitePolicies.value.any { it.host.equals(host, true) && it.allowHttpDowngrade }
            if (!settings.value.httpsOnlyMode || downgradeAllowed) {
                return fallback
            }
            updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    progress = 0,
                    loadError =
                        PageLoadError(
                            url = failingUrl,
                            description =
                                if (s().isPersian) {
                                    "حالت فقط HTTPS فعال است و اتصال امن برقرار نشد ($description)."
                                } else {
                                    "HTTPS-Only mode blocked an insecure HTTP fallback ($description)."
                                },
                        ),
                )
            }
            return null
        }
        updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 0,
                loadError = PageLoadError(url = failingUrl, description = description),
            )
        }
        return null
    }

    /** The WebView renderer died. The WebView is unusable and must be destroyed and recreated. */
    fun onRendererGone(
        tabId: String,
        view: WebView,
        crashed: Boolean,
    ) {
        if (webViews[tabId] === view) webViews.remove(tabId)
        WebViewCallbackDisposer.dispose(view)
        runCatching {
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.destroy()
        }
        val strings = s()
        updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 0,
                loadError =
                    PageLoadError(
                        url = it.url,
                        description = if (crashed) strings.errorRendererCrashed else strings.errorRendererKilled,
                        isRendererCrash = true,
                    ),
            )
        }
    }

    /** Retry button on the browser error page. */
    fun retryAfterLoadError() {
        val tab = getCurrentTab()
        val error = tab.loadError
        updateTab(tab.id) { it.copy(loadError = null, isLoading = true, progress = 10) }
        val wv = webViews[tab.id] ?: return // A crashed WebView is recreated (and loads tab.url) on recomposition.
        val target = error?.url?.takeIf { it.isNotBlank() } ?: tab.url
        if (target.isNotBlank()) loadUrlWithPrivacy(wv, target)
    }

    fun allowBridgeCall(
        tabId: String,
        channel: String,
    ): Boolean = bridgeGuard.allow(tabId, channel)

    /** Toggles reader mode for the active tab (restores the page when already in reader mode). */
    fun toggleReaderMode(isDarkTheme: Boolean) {
        val tab = getCurrentTab()
        if (tab.isStartPage) return
        val wv = webViews[tab.id] ?: return
        wv.evaluateJavascript(BrowserScripts.readerModeScript(isDarkTheme)) { result ->
            val state = result?.trim('"').orEmpty()
            when (state) {
                "reader" -> updateTab(tab.id) { it.copy(isReaderMode = true) }
                "restored" -> updateTab(tab.id) { it.copy(isReaderMode = false) }
                else -> _statusToast.value = s().toastReaderUnavailable
            }
        }
    }

    fun goHomeActiveTab() {
        // An explicitly configured homepage replaces the built-in start page for the Home button.
        val homepage = settings.value.homepageUrl
        if (homepage.isNotBlank()) {
            navigateActiveTab(homepage)
            return
        }
        val tabId = _activeTabId.value
        webViews[tabId]?.stopLoading()
        val strings = s()
        updateTab(tabId) {
            it.copy(
                isStartPage = true,
                url = "",
                title = if (it.isIncognito) strings.incognitoStartTitle else strings.startPageTitle,
                isLoading = false,
                progress = 0,
                detectedMedia = emptyList(),
            )
        }
    }

    fun goBack(): Boolean {
        val tab = getCurrentTab()
        val wv = webViews[tab.id]
        if (!tab.isStartPage && wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        if (!tab.isStartPage) {
            goHomeActiveTab()
            return true
        }
        return false
    }

    fun goForward() {
        val tab = getCurrentTab()
        val wv = webViews[tab.id]
        if (tab.isStartPage && wv != null && wv.url != null && wv.url != "about:blank") {
            updateTab(tab.id) { it.copy(isStartPage = false, url = wv.url.orEmpty()) }
            return
        }
        if (wv != null && wv.canGoForward()) {
            wv.goForward()
        }
    }

    /** Pull-to-refresh: always reloads (never stops), recovering from an error page too. */
    fun pullToRefresh() {
        val tab = getCurrentTab()
        if (tab.isStartPage) return
        if (tab.loadError != null) {
            retryAfterLoadError()
            return
        }
        val wv = webViews[tab.id] ?: return
        pendingProbedUrls.removeIf { it.startsWith("${tab.id}|") }
        updateTab(tab.id) { it.copy(detectedMedia = emptyList()) }
        wv.reload()
    }

    fun reloadOrStop() {
        val tab = getCurrentTab()
        val wv = webViews[tab.id] ?: return
        if (tab.isLoading) {
            wv.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else if (!tab.isStartPage) {
            pendingProbedUrls.removeIf { it.startsWith("${tab.id}|") }
            updateTab(tab.id) { it.copy(detectedMedia = emptyList()) }
            wv.reload()
        }
    }

    fun toggleDesktopModeForActiveTab() {
        val tab = getCurrentTab()
        val nextDesktop = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = nextDesktop) }
        val host = runCatching { Uri.parse(tab.url).host }.getOrNull()
        if (!tab.isIncognito && !host.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.setSiteDesktopMode(host, nextDesktop)
            }
        }
        webViews[tab.id]?.let { wv ->
            val nextTab = tab.copy(isDesktopMode = nextDesktop)
            WebViewConfigurator.configure(
                webView = wv,
                isIncognito = tab.isIncognito,
                desktopMode = nextDesktop,
                javaScriptEnabled = settings.value.javaScriptEnabled,
                blockThirdPartyCookiesIncognito = settings.value.blockThirdPartyCookiesIncognito,
                textZoomPercent = settings.value.textZoomPercent,
                passkeyEnabledForTab = isPasskeyEnabledForWebView(nextTab),
            )
            if (!tab.isStartPage) wv.reload()
        }
        _statusToast.value = if (nextDesktop) s().toastDesktopEnabled else s().toastMobileEnabled
    }

    // --- Default browser (Wave 2) ---

    fun requestDefaultBrowserRole(activity: android.app.Activity) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val roleManager = activity.getSystemService(android.app.role.RoleManager::class.java)
            if (roleManager != null && !roleManager.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER)) {
                val intent = roleManager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER)
                activity.startActivityForResult(intent, 1001)
            } else {
                _statusToast.value = s().toastAlreadyDefaultBrowser
            }
        } else {
            _statusToast.value = s().toastDefaultBrowserUnsupported
        }
    }

    fun isDefaultBrowser(activity: android.app.Activity): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val roleManager = activity.getSystemService(android.app.role.RoleManager::class.java)
            roleManager?.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER) == true
        } else {
            false
        }

    // --- Voice search (Wave 2) ---

    /** Intent for the system speech recognizer; the caller starts it and navigates on RESULT_OK. */
    fun voiceSearchIntent(): android.content.Intent =
        android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(
                android.speech.RecognizerIntent.EXTRA_PROMPT,
                s().voiceSearchPrompt,
            )
            // Without an explicit language the recognizer follows the system locale, which is
            // usually wrong for a Persian-speaking user on an English-locale device.
            val recognizerLanguage =
                if (settings.value.appLanguage == AppLanguage.PERSIAN) {
                    "fa-IR"
                } else {
                    java.util.Locale
                        .getDefault()
                        .toLanguageTag()
                }
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, recognizerLanguage)
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

    fun normalizeInputToUrl(input: String): String {
        val currentSettings = settings.value
        // Wave 2: omnibox keyword shortcuts such as "g kotlin" or "!ddg privacy".
        val shortcut = SearchEngineRegistry.resolveShortcut(input)
        if (shortcut != null) {
            val expanded = SearchEngineRegistry.expand(shortcut.engine, shortcut.query)
            if (expanded.isNotEmpty()) return expanded
        }
        return UrlInputNormalizer.normalize(
            input = input,
            httpsUpgradeEnabled = currentSettings.httpsUpgradeEnabled,
            searchUrlTemplate = currentSettings.searchEngine.searchUrlTemplate,
        )
    }

    // --- WebView Callbacks & Engines ---

    fun onPageStarted(
        tabId: String,
        url: String,
    ) {
        pendingProbedUrls.removeIf { it.startsWith("$tabId|") }
        updateTab(tabId) {
            it.copy(
                loadError = null,
                isReaderMode = false,
                url = url,
                isStartPage = false,
                isLoading = true,
                progress = 15,
                isSecureHttps = url.startsWith("https://"),
                isHibernated = false,
                detectedMedia = emptyList(),
            )
        }
        reapplyPasskeyPolicyForTab(tabId)
    }

    fun onPageProgress(
        tabId: String,
        progress: Int,
    ) {
        updateTab(tabId) {
            it.copy(progress = progress, isLoading = progress < 100)
        }
    }

    fun onPageFinished(
        tabId: String,
        url: String,
        title: String?,
        canBack: Boolean,
        canForward: Boolean,
    ) {
        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: url
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        // Failed loads are not added to history and do not get page scripts injected.
        if (tab?.loadError != null) {
            updateTab(tabId) { it.copy(isLoading = false, canGoBack = canBack, canGoForward = canForward) }
            return
        }
        updateTab(tabId) {
            it.copy(
                url = url,
                title = resolvedTitle,
                isStartPage = false,
                isLoading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward,
                isSecureHttps = url.startsWith("https://"),
            )
        }

        // Only save history in Normal tabs (strictly skipped in Incognito!)
        if (tab != null && tab.canRecordHistory) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordHistory(resolvedTitle, url)
            }
        }

        // Inject Aloha AdBlock cosmetic/popup shield, Media Sniffer, Console Hook, and active Firefox-style Extensions
        webViews[tabId]?.let { wv ->
            if (settings.value.adBlockEnabled &&
                !AdBlockerEngine.isSiteWhitelisted(
                    runCatching { Uri.parse(url).host }.getOrNull(),
                    customAdRules.value,
                )
            ) {
                val pageHost = runCatching { Uri.parse(url).host }.getOrNull()
                wv.evaluateJavascript(AdBlockerEngine.cosmeticAdHideScript(customAdRules.value), null)
                val cosmeticScript = AdBlockerEngine.filterListEngine?.cosmeticScript(pageHost)
                if (!cosmeticScript.isNullOrBlank()) {
                    wv.evaluateJavascript(cosmeticScript, null)
                }
            }
            if (settings.value.cookieBannerAutoReject && tab?.isIncognito != true) {
                wv.evaluateJavascript(CookieBannerEngine.rejectScript(), null)
            }
            if (MediaDetectionPolicy.shouldDetect(
                    settings.value.mediaDetectionEnabled,
                    tab?.isIncognito == true,
                )
            ) {
                wv.evaluateJavascript(mediaSniffer.earlyMediaHookScript(), null)
                wv.evaluateJavascript(mediaSniffer.domSnifferScript(), null)
            }
            wv.evaluateJavascript(consoleHookScript(), null)
            val extScript =
                ExtensionEngine.buildInjectionScript(
                    extensions.value,
                    url,
                    "document_end",
                    isIncognito = tab?.isIncognito == true,
                )
            if (extScript.isNotBlank()) {
                wv.evaluateJavascript(extScript, null)
            }
        }

        // Automatic page extraction runs for every http(s) page, like the reference engine's
        // onPageFinished parser: dedicated platform extractors first, then the fail-closed
        // generic extractor (OpenGraph / JSON-LD / inline players / hydration JSON / audio).
        if (tab != null &&
            (url.startsWith("http://") || url.startsWith("https://")) &&
            MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)
        ) {
            val platformTab = tab
            val platformCacheKey = tabId + "|platform|" + url
            if (pendingProbedUrls.add(platformCacheKey)) {
                val ua = WebViewConfigurator.resolveUserAgent(getApplication(), platformTab.isDesktopMode)
                viewModelScope.launch(Dispatchers.IO) {
                    val detected =
                        mediaSniffer.probePlatformPage(
                            pageUrl = url,
                            pageTitle = resolvedTitle,
                            userAgent = ua,
                            cookieHeader = cookieHeaderForTab(platformTab, url),
                            requestHeadersByOrigin = mediaRequestHeaderStore.platformAuthSnapshot(tabId, url),
                        )
                    if (detected != null) {
                        updateTab(tabId) { current ->
                            current.copy(detectedMedia = mediaSniffer.mergeAndPrioritize(current.detectedMedia, detected))
                        }
                    }
                }
            }
        }
    }

    /** Scripts registered with addDocumentStartJavaScript where supported (run before page JS). */
    fun documentStartScripts(isIncognito: Boolean): List<String> =
        buildList {
            if (MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, isIncognito)) {
                add(mediaSniffer.earlyMediaHookScript())
            }
            if (settings.value.doNotTrackEnabled) add(BrowserScripts.privacySignalsScript())
            if (settings.value.antiFingerprintEnabled || isIncognito) {
                add(
                    com.salisalvia.salviabrowxer.engine.AntiFingerprintEngine
                        .buildScript(antiFpSessionSeed + if (isIncognito) 17 else 0),
                )
            }
            if (settings.value.passkeysEnabled) {
                add(PasskeyPolicy.webAuthnObserverScript())
            }
        }

    fun injectStartExtensions(
        tabId: String,
        url: String,
    ) {
        // Fallback for WebViews without DOCUMENT_START_SCRIPT; the scripts are idempotent.
        val isIncognito = _tabs.value.firstOrNull { it.id == tabId }?.isIncognito == true
        if (MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, isIncognito)) {
            webViews[tabId]?.evaluateJavascript(mediaSniffer.earlyMediaHookScript(), null)
        }
        if (settings.value.doNotTrackEnabled) {
            webViews[tabId]?.evaluateJavascript(BrowserScripts.privacySignalsScript(), null)
        }
        if (settings.value.antiFingerprintEnabled || isIncognito) {
            webViews[tabId]?.evaluateJavascript(
                com.salisalvia.salviabrowxer.engine.AntiFingerprintEngine
                    .buildScript(antiFpSessionSeed + if (isIncognito) 17 else 0),
                null,
            )
        }
        if (settings.value.passkeysEnabled) {
            webViews[tabId]?.evaluateJavascript(PasskeyPolicy.webAuthnObserverScript(), null)
        }
        val script = ExtensionEngine.buildInjectionScript(extensions.value, url, "document_start", isIncognito)
        if (script.isNotBlank()) {
            webViews[tabId]?.evaluateJavascript(script, null)
        }
        if (settings.value.cookieBannerAutoReject && !isIncognito) {
            webViews[tabId]?.evaluateJavascript(CookieBannerEngine.rejectScript(), null)
        }
    }

    fun evaluateRequest(
        tabId: String,
        requestUrl: String,
        method: String,
        isMainFrame: Boolean,
        headers: Map<String, String>,
    ): BlockDecision {
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        val tabUrl = tab?.url.orEmpty()
        val pageHost = if (tabUrl.isNotBlank()) runCatching { Uri.parse(tabUrl).host }.getOrNull() else null
        val preInferredType = inferResourceType(requestUrl, isMainFrame, isMedia = false)
        val filterResourceType =
            when (preInferredType) {
                "SCRIPT" -> "script"
                "IMG" -> "image"
                "CSS" -> "stylesheet"
                "XHR" -> "xmlhttprequest"
                "MEDIA" -> "media"
                else -> null
            }
        val decision =
            if (isMainFrame) {
                BlockDecision(false)
            } else {
                AdBlockerEngine.evaluate(
                    url = requestUrl,
                    pageHost = pageHost,
                    adBlockEnabled = settings.value.adBlockEnabled,
                    trackerBlockEnabled = settings.value.trackerBlockEnabled,
                    customRules = customAdRules.value,
                    resourceType = filterResourceType,
                )
            }

        val isCandidateMedia =
            !decision.isBlocked &&
                MediaDetectionPolicy.shouldDetect(
                    settings.value.mediaDetectionEnabled,
                    tab?.isIncognito == true,
                ) &&
                mediaSniffer.isCandidateMediaUrl(requestUrl)
        if (!decision.isBlocked) {
            mediaRequestHeaderStore.capture(
                tabId = tabId,
                url = requestUrl,
                method = method,
                isMainFrame = isMainFrame,
                headers = headers,
                mediaEvidence = isCandidateMedia || isLikelyMediaSegmentUrl(requestUrl),
            )
        }
        if (isCandidateMedia) {
            probeAndAttachNetworkMedia(tabId, requestUrl, tabUrl, tab?.title.orEmpty())
        }

        if (decision.isBlocked) {
            val isTracker = decision.category == BlockCategory.TRACKER
            val adInc = if (isTracker) 0 else 1
            val trkInc = if (isTracker) 1 else 0
            updateTab(tabId) { current ->
                current.copy(
                    blockedAdsCount = current.blockedAdsCount + adInc,
                    blockedTrackersCount = current.blockedTrackersCount + trkInc,
                )
            }
            blockedStats.record(isTracker)
            scheduleBlockedStatsFlush()
            if (tab?.isIncognito != true && !pageHost.isNullOrBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.recordSiteBlockedStats(pageHost, adInc.toLong(), trkInc.toLong())
                }
            }
        }

        val resourceType = inferResourceType(requestUrl, isMainFrame, isCandidateMedia)
        val entry =
            NetworkRequestEntry(
                method = method,
                url = requestUrl,
                resourceType = resourceType,
                isBlocked = decision.isBlocked,
                blockReason = decision.matchedRule.orEmpty(),
                isMediaDetected = isCandidateMedia,
                headersSummary = MediaRequestHeaderPolicy.safeSummary(headers),
            )
        devToolsLogStore.addNetwork(tabId, entry)
        if (_activeSheet.value == ActiveSheet.DEVTOOLS && _activeTabId.value == tabId) {
            syncDevToolsBuffersThrottled(tabId)
        }

        return decision
    }

    /**
     * WebView subresource gate for shouldInterceptRequest (called on a WebView IO thread).
     *
     * Ad blocking, header harvesting, candidate probing and DevTools logging are unchanged.
     * For manifest requests (.m3u8/.mpd) this adds the reference engine's transparent proxy:
     * the manifest is re-fetched once with the page's own request headers, parsed for its
     * quality list, and returned to the WebView byte-for-byte so playback never stops while
     * the download sheet learns every variant. The normal probe is skipped for proxied
     * manifests and restored if the proxy could not complete.
     */
    fun interceptRequest(
        tabId: String,
        requestUrl: String,
        method: String,
        isMainFrame: Boolean,
        headers: Map<String, String>,
    ): WebResourceResponse? {
        val proxyCandidate =
            MediaProxyPolicy.isProxyCandidate(
                url = requestUrl,
                method = method,
                isMainFrame = isMainFrame,
                isBlocked = false,
            )
        val proxyKey = "$tabId|$requestUrl"
        if (proxyCandidate) pendingProbedUrls.add(proxyKey)
        val decision = evaluateRequest(tabId, requestUrl, method, isMainFrame, headers)
        return when {
            decision.isBlocked -> {
                pendingProbedUrls.remove(proxyKey)
                AdBlockerEngine.emptyBlockedResponse()
            }

            !proxyCandidate -> {
                null
            }

            else -> {
                val proxied =
                    runCatching {
                        proxyManifestForTab(tabId, requestUrl, method, headers)
                    }.getOrNull()
                if (proxied == null) restoreNetworkProbe(tabId, requestUrl)
                proxied
            }
        }
    }

    /** Re-enables the 2.3.0 network probe when the transparent manifest proxy did not run. */
    private fun restoreNetworkProbe(
        tabId: String,
        requestUrl: String,
    ) {
        pendingProbedUrls.remove("$tabId|$requestUrl")
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        probeAndAttachNetworkMedia(tabId, requestUrl, tab.url, tab.title)
    }

    private fun proxyManifestForTab(
        tabId: String,
        url: String,
        method: String,
        headers: Map<String, String>,
    ): WebResourceResponse? {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return null
        val ua = WebViewConfigurator.resolveUserAgent(getApplication(), tab.isDesktopMode)
        val outcome =
            mediaManifestProxy.fetch(
                url = url,
                method = method,
                requestHeaders = headers,
                pageUrl = tab.url,
                pageTitle = tab.title,
                userAgent = ua,
                cookieHeader = cookieHeaderForTab(tab, url),
            )
        val detected = outcome?.detected
        if (detected != null) {
            updateTab(tabId) { current ->
                current.copy(
                    detectedMedia = mediaSniffer.mergeAndPrioritize(current.detectedMedia, detected),
                )
            }
        } else if (outcome != null) {
            // The manifest was returned to the WebView but carried no usable media: fall back
            // to the normal probe so detection still matches the 2.3.0 behaviour.
            restoreNetworkProbe(tabId, url)
        }
        return outcome?.let { result ->
            WebResourceResponse(
                result.mimeType,
                result.charset,
                result.statusCode,
                result.reasonPhrase,
                result.responseHeaders,
                ByteArrayInputStream(result.body),
            )
        }
    }

    fun incrementBlockedAd(tabId: String) {
        updateTab(tabId) { current ->
            current.copy(blockedAdsCount = current.blockedAdsCount + 1)
        }
        blockedStats.recordAd()
        scheduleBlockedStatsFlush()
    }

    private fun isLikelyMediaSegmentUrl(url: String): Boolean {
        val path =
            runCatching {
                Uri
                    .parse(url)
                    .path
                    ?.lowercase()
                    .orEmpty()
            }.getOrDefault("")
        return listOf(".ts", ".m4s", ".cmfv", ".cmfa", ".aac", ".vtt").any(path::endsWith)
    }

    private fun scheduleBlockedStatsFlush() {
        if (statsFlushJob?.isActive == true) return
        statsFlushJob =
            viewModelScope.launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(1500L)
                flushBlockedStatsNow()
            }
    }

    private suspend fun flushBlockedStatsNow() {
        val pending = blockedStats.drain()
        if (!pending.isEmpty) {
            prefsRepository.incrementBlockedStats(pending.ads, pending.trackers)
        }
    }

    fun rescanActiveTabMedia() {
        val tab = getCurrentTab()
        if (tab.isStartPage) return
        if (!MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)) {
            _statusToast.value = s().toastMediaDetectionOff
            return
        }
        pendingProbedUrls.removeIf { it.startsWith("${tab.id}|") }
        webViews[tab.id]?.let { wv ->
            wv.evaluateJavascript(mediaSniffer.earlyMediaHookScript(), null)
            wv.evaluateJavascript(mediaSniffer.domSnifferScript(), null)
        }
        // Deep scan covers every http(s) page, not just known platforms: the generic
        // extractor (OpenGraph / JSON-LD / inline players / hydration JSON) is the
        // "almost every website" layer of the engine. This extra page fetch only ever
        // happens on this explicit user action, never automatically on page loads.
        if (tab.url.startsWith("http://") || tab.url.startsWith("https://")) {
            val platformCacheKey = tab.id + "|platform|" + tab.url
            if (pendingProbedUrls.add(platformCacheKey)) {
                val ua = WebViewConfigurator.resolveUserAgent(getApplication(), tab.isDesktopMode)
                viewModelScope.launch(Dispatchers.IO) {
                    val detected =
                        mediaSniffer.probePlatformPage(
                            pageUrl = tab.url,
                            pageTitle = tab.title,
                            userAgent = ua,
                            cookieHeader = cookieHeaderForTab(tab, tab.url),
                            requestHeadersByOrigin = mediaRequestHeaderStore.platformAuthSnapshot(tab.id, tab.url),
                        )
                    if (detected != null) {
                        updateTab(tab.id) { current ->
                            current.copy(detectedMedia = mediaSniffer.mergeAndPrioritize(current.detectedMedia, detected))
                        }
                    }
                }
            }
        }
        _statusToast.value = s().toastDeepMediaScan
    }

    fun onHookedMediaUrl(
        tabId: String,
        mediaUrl: String,
        titleHint: String,
    ) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        // The JS bridge is callable by any page script, so the incognito/setting gate must
        // live here too, not only in the injected sniffer scripts.
        if (!MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)) return
        val resolvedMediaUrl = mediaSniffer.resolveMediaUrl(tab.url, mediaUrl)
        if (!mediaSniffer.isCandidateMediaUrl(resolvedMediaUrl)) return
        mediaRequestHeaderStore.markMedia(tabId, resolvedMediaUrl)
        probeAndAttachNetworkMedia(
            tabId,
            resolvedMediaUrl,
            tab.url,
            titleHint.ifBlank { tab.title },
        )
    }

    /** Accepts extensionless network resources only when the browser observed a media MIME type. */
    fun onHookedResource(
        tabId: String,
        mediaUrl: String,
        titleHint: String,
        contentType: String,
    ) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (!MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)) return
        val mime = contentType.substringBefore(";").trim().lowercase()
        if (!(
                mime.startsWith("video/") || mime.startsWith("audio/") ||
                    mime.contains("mpegurl") || mime.contains("dash+xml")
            )
        ) {
            return
        }
        val resolved = mediaSniffer.resolveMediaUrl(tab.url, mediaUrl)
        if (!MediaSourceUrlPolicy.isVerifiedHttpUrl(resolved)) return
        mediaRequestHeaderStore.markMedia(tabId, resolved)
        probeAndAttachNetworkMedia(tabId, resolved, tab.url, titleHint.ifBlank { tab.title }, mime)
    }

    /**
     * MSE attribution is accepted only when the exact ArrayBuffer/Blob-derived backing buffer
     * observed from a network response is passed to SourceBuffer.appendBuffer. Temporal or
     * same-origin guesses are never promoted to downloadable candidates.
     */
    fun onMseNetworkSourceObserved(
        tabId: String,
        sourceBufferMimeType: String,
        responseContentType: String,
        sourceUrl: String,
        byteLength: Int,
        responseStatus: Int,
        contentRange: String,
    ) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val resolved = mediaSniffer.resolveMediaUrl(tab.url, sourceUrl)
        val verified =
            MseNetworkAttributionPolicy.verifiedSourceUrl(
                sourceBufferMimeType = sourceBufferMimeType,
                responseContentType = responseContentType,
                sourceUrl = resolved,
                byteLength = byteLength,
                responseStatus = responseStatus,
                contentRange = contentRange,
            ) ?: return
        onHookedResource(
            tabId = tabId,
            mediaUrl = verified,
            titleHint = tab.title,
            contentType = sourceBufferMimeType,
        )
        onConsoleLog(
            tabId = tabId,
            level = "INFO",
            message = "MSE buffer provenance matched an exact HTTP(S) response; existing media probe invoked (payload not captured)",
            source = "Media Intelligence",
        )
    }

    private fun probeAndAttachNetworkMedia(
        tabId: String,
        mediaUrl: String,
        pageUrl: String,
        pageTitle: String,
        contentTypeHint: String = "",
    ) {
        val cacheKey = "$tabId|$mediaUrl"
        if (!pendingProbedUrls.add(cacheKey)) return
        val sourceTab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val ua =
            WebViewConfigurator.resolveUserAgent(
                getApplication(),
                desktopMode = sourceTab.isDesktopMode,
            )
        val cookieHeader = cookieHeaderForTab(sourceTab, mediaUrl)
        val requestHeadersByOrigin = mediaRequestHeaderStore.snapshotForDownload(tabId, mediaUrl)
        viewModelScope.launch(Dispatchers.IO) {
            val detected =
                mediaSniffer.probeNetworkMedia(
                    mediaUrl = mediaUrl,
                    pageUrl = pageUrl,
                    pageTitle = pageTitle,
                    userAgent = ua,
                    cookieHeader = cookieHeader,
                    contentTypeHint = contentTypeHint,
                    requestHeadersByOrigin = requestHeadersByOrigin,
                )
            if (detected != null) {
                updateTab(tabId) { current ->
                    current.copy(
                        detectedMedia = mediaSniffer.mergeAndPrioritize(current.detectedMedia, detected),
                    )
                }
            }
        }
    }

    fun onDomMediaSniffed(
        tabId: String,
        jsonPayload: String,
    ) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (!MediaDetectionPolicy.shouldDetect(settings.value.mediaDetectionEnabled, tab.isIncognito)) return
        val items = mediaSniffer.parseDomMediaPayload(jsonPayload, tab.url, tab.title)
        updateTab(tabId) { current ->
            current.copy(
                detectedMedia = mediaSniffer.reconcileDomViewportSnapshot(current.detectedMedia, items, tab.url),
            )
        }
        items.forEach { media ->
            mediaRequestHeaderStore.markMedia(tabId, media.primaryUrl)
            media.qualities.filter { it.isHls || it.isDash }.forEach { streamOpt ->
                probeAndAttachNetworkMedia(tabId, streamOpt.url, tab.url, media.title)
            }
        }
    }

    fun visibleMediaSelectionFor(tab: BrowserTab): VisibleMediaSelection =
        mediaSniffer.selectVisibleMediaForSheet(tab.detectedMedia, tab.url)

    fun downloadAllCarouselItems(items: List<DetectedMedia>) {
        if (items.isEmpty()) return
        items.forEachIndexed { index, media ->
            val bestQuality = media.downloadableQualities.firstOrNull() ?: return@forEachIndexed
            val baseName =
                DownloadFilePolicy.buildTitleWithQuality(
                    rawTitle = media.title,
                    qualityLabel = bestQuality.label,
                    resolutionHeight = bestQuality.resolutionHeight,
                    format = bestQuality.format,
                    isAudio = media.isAudioOnly,
                    isImage = media.isImage,
                    slideNumber = index + 1,
                )
            downloadMedia(
                fileName = baseName,
                quality = bestQuality,
                sourcePageUrl = media.sourcePageUrl,
            )
        }
    }

    // --- Media Download Action ---

    fun downloadMedia(
        fileName: String,
        quality: MediaQualityOption,
        sourcePageUrl: String,
    ) {
        if (!quality.isVerifiedDownloadSource) {
            _statusToast.value = s().unavailableMediaSourceNotice
            return
        }
        val tab = getCurrentTab()
        val ua = WebViewConfigurator.resolveUserAgent(getApplication(), tab.isDesktopMode)
        val sessionCookieManager = cookieManagerForTab(tab)
        val requestHeadersByOrigin = mediaRequestHeaderStore.snapshotForDownload(tab.id, quality.url)
        DownloadRuntime.launchMaintenance {
            runCatching {
                downloadCoordinator.enqueue(
                    fileName = fileName,
                    quality = quality,
                    sourcePageUrl = sourcePageUrl,
                    userAgent = ua,
                    sessionCookieManager = sessionCookieManager,
                    isIncognito = tab.isIncognito,
                    isDesktopMode = tab.isDesktopMode,
                    requestHeadersByOrigin = requestHeadersByOrigin,
                )
            }.onFailure {
                withContext(Dispatchers.Main) {
                    _statusToast.value =
                        getApplication<Application>().getString(
                            com.salisalvia.salviabrowxer.R.string.download_schedule_failed,
                        )
                }
            }
        }
        _statusToast.value = String.format(s().toastDownloadStartedFormat, fileName)
    }

    fun downloadGenericUrl(
        url: String,
        mimeType: String,
        contentDisposition: String?,
    ) {
        if (!MediaSourceUrlPolicy.isVerifiedHttpUrl(url)) {
            _statusToast.value = s().unavailableMediaSourceNotice
            return
        }
        val guessedName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
        val tab = getCurrentTab()
        val ua = WebViewConfigurator.resolveUserAgent(getApplication(), tab.isDesktopMode)
        val strings = s()
        // Classification and the request entry are engine policy, not UI policy.
        val opt =
            DirectDownloadRequestPolicy.qualityOption(
                url = url,
                fileName = guessedName,
                mimeType = mimeType,
                label = strings.directDownloadLabel,
            )
        val sessionCookieManager = cookieManagerForTab(tab)
        val isMediaDownload = DirectDownloadRequestPolicy.isMediaResponse(mimeType, url)
        if (isMediaDownload) mediaRequestHeaderStore.markMedia(tab.id, url)
        val requestHeadersByOrigin =
            if (isMediaDownload) {
                mediaRequestHeaderStore.snapshotForDownload(tab.id, url)
            } else {
                emptyMap()
            }
        DownloadRuntime.launchMaintenance {
            runCatching {
                downloadCoordinator.enqueue(
                    fileName = guessedName,
                    quality = opt,
                    sourcePageUrl = tab.url,
                    userAgent = ua,
                    sessionCookieManager = sessionCookieManager,
                    isIncognito = tab.isIncognito,
                    isDesktopMode = tab.isDesktopMode,
                    requestHeadersByOrigin = requestHeadersByOrigin,
                )
            }.onFailure {
                withContext(Dispatchers.Main) {
                    _statusToast.value =
                        getApplication<Application>().getString(
                            com.salisalvia.salviabrowxer.R.string.download_schedule_failed,
                        )
                }
            }
        }
        _statusToast.value = String.format(strings.toastDownloadingFileFormat, guessedName)
    }

    fun pauseDownload(download: DownloadEntity) {
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.pause(download)
        }
    }

    fun resumeDownload(download: DownloadEntity) {
        val sessionTab =
            if (download.isIncognito) {
                _tabs.value.firstOrNull { it.isIncognito }
            } else {
                getCurrentTab()
            }
        if (download.isIncognito && sessionTab == null) {
            _statusToast.value =
                getApplication<Application>().getString(
                    com.salisalvia.salviabrowxer.R.string.incognito_isolation_unavailable,
                )
            return
        }
        val ua =
            WebViewConfigurator.resolveUserAgent(
                getApplication(),
                desktopMode = download.isDesktopMode,
            )
        val sessionCookieManager =
            if (download.isIncognito && sessionTab != null) {
                cookieManagerForTab(sessionTab)
            } else {
                CookieManager.getInstance()
            }
        val privateRequestHeadersByOrigin =
            if (download.isIncognito && sessionTab != null) {
                mediaRequestHeaderStore.snapshotForDownload(sessionTab.id, download.url)
            } else {
                emptyMap()
            }
        if (download.isIncognito && sessionCookieManager == null) {
            _statusToast.value =
                getApplication<Application>().getString(
                    com.salisalvia.salviabrowxer.R.string.incognito_isolation_unavailable,
                )
            return
        }
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.resume(
                download = download,
                privateCookieManager = sessionCookieManager,
                privateUserAgent = ua,
                privateRequestHeadersByOrigin = privateRequestHeadersByOrigin,
            )
        }
    }

    fun cancelDownload(download: DownloadEntity) {
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.cancel(download)
        }
    }

    fun stopAndSaveDownload(download: DownloadEntity) {
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.stopAndSave(download)
        }
    }

    fun isHostWhitelisted(host: String?): Boolean = AdBlockerEngine.isSiteWhitelisted(host, customAdRules.value)

    fun toggleSiteAdBlock(host: String) {
        if (host.isBlank()) return
        val currentlyWhitelisted = AdBlockerEngine.isSiteWhitelisted(host, customAdRules.value)
        val targetWhitelisted = !currentlyWhitelisted
        viewModelScope.launch {
            if (currentlyWhitelisted) {
                repository.removeAdBlockRuleByPattern(host, isWhitelist = true)
                _statusToast.value = String.format(s().toastShieldEnabledHostFormat, host)
            } else {
                repository.addAdBlockRule(host, isWhitelist = true)
                _statusToast.value = String.format(s().toastShieldPausedHostFormat, host)
            }
            // Reload only after the Room-backed whitelist flow reflects the new rule; otherwise
            // the page would reload with the old shield state. Bounded so a slow write cannot
            // keep the reload pending forever.
            withTimeoutOrNull(AD_BLOCK_RELOAD_TIMEOUT_MS) {
                customAdRules.first { AdBlockerEngine.isSiteWhitelisted(host, it) == targetWhitelisted }
            }
            val active = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: return@launch
            if (!active.isStartPage) webViews[active.id]?.reload()
        }
    }

    fun deleteDownload(
        download: DownloadEntity,
        deleteFile: Boolean = true,
    ) {
        DownloadRuntime.launchMaintenance {
            val removed = downloadCoordinator.delete(download, deleteFile)
            if (deleteFile && !removed) {
                withContext(Dispatchers.Main) { _statusToast.value = s().toastDownloadFileDeleteFailed }
            }
        }
    }

    /**
     * Renames a download record and, for a finished download, its published file.
     * The file is renamed first and the record only afterwards, with the effective name and
     * URI, so the two never disagree for long: a failed file rename keeps the record
     * untouched, and a failed record write rolls the file rename back.
     */
    fun renameDownload(
        download: DownloadEntity,
        rawName: String,
    ) {
        val extension = download.fileName.substringAfterLast('.', "").ifBlank { "bin" }
        val requestedName = DownloadFilePolicy.sanitizeFileName(rawName, extension)
        // A case-only change ("movie.mp4" → "Movie.mp4") is a real rename on Android's
        // case-sensitive filesystem, so it must not be skipped.
        if (requestedName == download.fileName) return
        val context = getApplication<Application>()
        DownloadRuntime.launchMaintenance {
            // Re-read the record: the sheet's snapshot may be stale by the time the user
            // confirms, and an in-flight download publishes under its captured name.
            val record = repository.getDownloadById(download.id) ?: return@launchMaintenance
            if (record.fileName == requestedName) return@launchMaintenance
            val renameFile = record.status == "COMPLETED" && record.localUri.isNotBlank()
            val renamed =
                if (renameFile) {
                    DownloadFileAccess.renamePublishedFile(context, record.localUri, requestedName)
                } else {
                    DownloadFileAccess.RenamedFile(storedUri = record.localUri, fileName = requestedName)
                }
            if (renamed == null) {
                withContext(Dispatchers.Main) { _statusToast.value = s().toastDownloadRenameFailed }
                return@launchMaintenance
            }
            val updated =
                runCatching {
                    if (renameFile) {
                        repository.updateDownloadFileNameAndUri(record.id, renamed.fileName, renamed.storedUri)
                    } else {
                        repository.updateDownloadFileName(record.id, renamed.fileName)
                    }
                }
            if (updated.isFailure) {
                // The record still names the old state; put the file back so they keep agreeing.
                if (renameFile) {
                    DownloadFileAccess.renamePublishedFile(context, renamed.storedUri, record.fileName)
                }
                withContext(Dispatchers.Main) { _statusToast.value = s().toastDownloadRenameFailed }
                return@launchMaintenance
            }
            withContext(Dispatchers.Main) { _statusToast.value = s().toastDownloadRenamed }
        }
    }

    fun clearFinishedDownloads() {
        // Route through the coordinator (not the DAO) so staging files and pending platform
        // jobs of FAILED/CANCELLED rows are cleaned up with the record. Published files of
        // COMPLETED downloads stay in Downloads, as in the system download manager.
        DownloadRuntime.launchMaintenance {
            repository.getFinishedDownloads().forEach { finished ->
                downloadCoordinator.delete(finished, deleteFile = false)
            }
            withContext(Dispatchers.Main) { _statusToast.value = s().toastDownloadsCleared }
        }
    }

    fun recoverPendingDownloads() {
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.recoverPendingDownloads()
        }
    }

    // --- DevTools ---

    fun onConsoleLog(
        tabId: String,
        level: String,
        message: String,
        source: String,
    ) {
        val entry = ConsoleLogEntry(level = level, message = message, source = source)
        devToolsLogStore.addConsole(tabId, entry)
        if (_activeSheet.value == ActiveSheet.DEVTOOLS && _activeTabId.value == tabId) {
            syncDevToolsBuffersThrottled(tabId)
        }
    }

    fun evaluateJsInActiveTab(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return
        val tab = getCurrentTab()
        onConsoleLog(tab.id, "EVAL", "> $trimmed", "DevTools REPL")
        val wv = webViews[tab.id]
        if (wv == null || tab.isStartPage) {
            onConsoleLog(tab.id, "WARN", s().devToolsPromptOpenPage, "DevTools")
            return
        }
        val wrapped =
            """
            (function() {
                try {
                    var res = eval(${JSONObject.quote(trimmed)});
                    if (typeof res === 'object') return JSON.stringify(res, null, 2);
                    return String(res);
                } catch (e) {
                    return 'Error: ' + e.message;
                }
            })();
            """.trimIndent()
        wv.evaluateJavascript(wrapped) { result ->
            val unquoted =
                runCatching {
                    if (result != null && result.startsWith("\"")) {
                        JSONObject("{\"v\":$result}").getString("v")
                    } else {
                        result ?: "undefined"
                    }
                }.getOrDefault(result ?: "undefined")
            val lvl = if (unquoted.startsWith("Error:")) "ERROR" else "LOG"
            onConsoleLog(tab.id, lvl, unquoted, "Result")
        }
    }

    fun clearConsoleLogs() {
        val tabId = _activeTabId.value
        devToolsLogStore.clearConsole(tabId)
        updateTab(tabId) { it.copy(consoleLogs = emptyList()) }
    }

    fun clearNetworkLogs() {
        val tabId = _activeTabId.value
        devToolsLogStore.clearNetwork(tabId)
        updateTab(tabId) { it.copy(networkRequests = emptyList()) }
    }

    private fun syncDevToolsBuffersThrottled(tabId: String) {
        val now = System.currentTimeMillis()
        if (now - lastDevToolsSyncMs >= 250L) {
            lastDevToolsSyncMs = now
            syncDevToolsBuffers(tabId)
        } else if (devToolsTrailingSyncJob?.isActive != true) {
            devToolsTrailingSyncJob =
                viewModelScope.launch {
                    kotlinx.coroutines.delay(250L)
                    if (_activeSheet.value == ActiveSheet.DEVTOOLS && _activeTabId.value == tabId) {
                        lastDevToolsSyncMs = System.currentTimeMillis()
                        syncDevToolsBuffers(tabId)
                    }
                }
        }
    }

    private fun syncDevToolsBuffers(tabId: String) {
        val netSnapshot = devToolsLogStore.networkSnapshot(tabId)
        val conSnapshot = devToolsLogStore.consoleSnapshot(tabId)
        updateTab(tabId) { it.copy(networkRequests = netSnapshot, consoleLogs = conSnapshot) }
    }

    fun refreshDomInspection() {
        val tab = getCurrentTab()
        val wv = webViews[tab.id] ?: return
        if (tab.isStartPage) return
        val inspectJs =
            """
            (function() {
                try {
                    var metas = [];
                    document.querySelectorAll('meta').forEach(m => {
                        var k = m.getAttribute('name') || m.getAttribute('property') || m.getAttribute('http-equiv') || '';
                        var v = m.getAttribute('content') || '';
                        if (k && v) metas.push([k, v]);
                    });
                    var ls = {};
                    try { for (var i=0; i<localStorage.length; i++) { var k=localStorage.key(i); ls[k]=localStorage.getItem(k); } } catch(e){}
                    var ss = {};
                    try { for (var i=0; i<sessionStorage.length; i++) { var k=sessionStorage.key(i); ss[k]=sessionStorage.getItem(k); } } catch(e){}
                    return JSON.stringify({
                        url: location.href,
                        title: document.title,
                        html: document.documentElement ? document.documentElement.outerHTML.slice(0, 18000) : '',
                        metas: metas.slice(0, 40),
                        localStorage: JSON.stringify(ls, null, 2),
                        sessionStorage: JSON.stringify(ss, null, 2),
                        viewport: window.innerWidth + 'x' + window.innerHeight + ' (DPR ' + window.devicePixelRatio + ')'
                    });
                } catch(e) {
                    return JSON.stringify({ error: e.message });
                }
            })();
            """.trimIndent()

        wv.evaluateJavascript(inspectJs) { raw ->
            val jsonStr =
                runCatching {
                    if (raw != null && raw.startsWith("\"")) JSONObject("{\"v\":$raw}").getString("v") else raw
                }.getOrNull() ?: return@evaluateJavascript

            val obj = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return@evaluateJavascript
            val metasArr = obj.optJSONArray("metas")
            val metaList =
                buildList {
                    if (metasArr != null) {
                        for (i in 0 until metasArr.length()) {
                            val pair = metasArr.optJSONArray(i)
                            if (pair != null && pair.length() >= 2) {
                                add(pair.optString(0) to pair.optString(1))
                            }
                        }
                    }
                }
            val currentUrl = obj.optString("url", tab.url)
            // Read cookies from the tab-owned profile; private tabs must never expose default-profile cookies.
            val cookies = cookieHeaderForTab(tab, currentUrl)
            val ua = wv.settings.userAgentString
            updateTab(tab.id) { current ->
                current.copy(
                    domSnapshot =
                        DomInspectionSnapshot(
                            url = currentUrl,
                            title = obj.optString("title", tab.title),
                            htmlSource = obj.optString("html", ""),
                            metaTags = metaList,
                            cookies = cookies,
                            localStorageJson = obj.optString("localStorage", "{}"),
                            sessionStorageJson = obj.optString("sessionStorage", "{}"),
                            userAgent = ua,
                            viewport = obj.optString("viewport", ""),
                        ),
                )
            }
        }
    }

    fun findInPage(query: String) {
        _findInPageQuery.value = query
        _findInPageState.update { it.copy(query = query, activeMatchOrdinal = 0, totalMatches = 0) }
        val wv = webViews[_activeTabId.value] ?: return
        wv.setFindListener { activeOrdinal, numberOfMatches, _ ->
            _findInPageState.update { current ->
                current.copy(
                    activeMatchOrdinal = if (numberOfMatches > 0) activeOrdinal + 1 else 0,
                    totalMatches = numberOfMatches,
                )
            }
        }
        if (query.isBlank()) {
            wv.clearMatches()
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        webViews[_activeTabId.value]?.findNext(forward)
    }

    fun toggleFindCaseSensitive() {
        _findInPageState.update { it.copy(caseSensitive = !it.caseSensitive) }
    }

    // --- Bookmarks & History ---

    fun toggleBookmarkActiveTab() {
        val tab = getCurrentTab()
        if (rejectIncognitoBookmark(tab)) return
        if (tab.isStartPage || tab.url.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            // Atomic decide-and-write in the repository: reading the UI-side StateFlow is a
            // check-then-act that lags the Room write by one emission and loses quick toggles.
            val added = repository.toggleBookmarkByUrl(tab.title, tab.url)
            _statusToast.value = if (added) s().toastBookmarkAdded else s().toastBookmarkRemoved
        }
    }

    fun addQuickBookmark(
        title: String,
        url: String,
        pinned: Boolean,
    ) {
        if (rejectIncognitoBookmark(getCurrentTab())) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.addBookmark(title, normalizeInputToUrl(url), pinned = pinned)
        }
    }

    /** Shows the blocked message and returns true when [tab] must not save bookmarks. */
    private fun rejectIncognitoBookmark(tab: BrowserTab): Boolean {
        if (tab.canBookmark) return false
        _statusToast.value =
            getApplication<Application>().getString(
                com.salisalvia.salviabrowxer.R.string.incognito_bookmark_blocked,
            )
        return true
    }

    fun removeBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.removeBookmarkById(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
            _statusToast.value = s().toastHistoryCleared
        }
    }

    // --- Bookmark import/export (Wave 5) ---

    /** Netscape bookmark HTML for the current tree; the UI writes it through SAF. */
    fun exportBookmarksNetscape(): String =
        BookmarkIo.exportNetscape(
            BookmarkIo.buildTree(
                bookmarks.value.map {
                    FlatBookmark(
                        id = it.id,
                        title = it.title,
                        url = it.url,
                        isFolder = it.isFolder,
                        parentId = it.parentId,
                        createdAt = it.createdAt,
                    )
                },
            ),
        )

    /**
     * Writes the Netscape bookmark export to a SAF document on Dispatchers.IO. The picker
     * return used to stream the file on the main thread, janking the UI on large exports.
     */
    fun exportBookmarksToSafUri(
        resolver: ContentResolver,
        uri: Uri,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val html = exportBookmarksNetscape()
            val written =
                runCatching {
                    resolver.openOutputStream(uri)?.use { it.write(html.toByteArray(Charsets.UTF_8)) } != null
                }.getOrDefault(false)
            _statusToast.value = if (written) s().toastBookmarksExported else s().toastLibraryIoFailed
        }
    }

    /**
     * Reads a bookmark document from SAF and imports it, entirely on Dispatchers.IO. A
     * multi-megabyte import used to block the main thread between the picker return and
     * the first Room write.
     */
    fun importBookmarksFromSafUri(
        resolver: ContentResolver,
        uri: Uri,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val text =
                runCatching {
                    resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                }.getOrNull()
            if (text.isNullOrBlank()) {
                _statusToast.value = s().toastLibraryIoFailed
            } else {
                importBookmarksDocument(text)
            }
        }
    }

    /**
     * Imports a bookmark document chosen through SAF. Netscape HTML (the format every desktop
     * browser exports) is detected by its doctype; anything else is treated as our JSON export.
     */
    fun importBookmarksDocument(content: String) {
        val trimmed = content.trimStart()
        val nodes =
            if (trimmed.contains("NETSCAPE-Bookmark-file", ignoreCase = true) || trimmed.contains("<DT><A", ignoreCase = true)) {
                BookmarkIo.parseNetscape(content)
            } else {
                BookmarkIo.parseJson(content)
            }
        if (nodes.isEmpty()) {
            _statusToast.value = s().toastLibraryIoFailed
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            suspend fun walk(
                items: List<BookmarkNode>,
                parentId: Long?,
            ) {
                for (node in items) {
                    if (node.isFolder) {
                        val folderId = repository.createBookmarkFolder(node.title.ifBlank { "Imported" }, parentId)
                        walk(node.children, folderId)
                    } else if (node.url.isNotBlank()) {
                        repository.addBookmark(
                            title = node.title,
                            url = node.url,
                            parentId = parentId,
                        )
                    }
                }
            }
            walk(nodes, null)
            val imported = BookmarkIo.countBookmarks(nodes)
            _statusToast.value = String.format(s().toastBookmarksImportedFormat, imported)
        }
    }

    // --- Extensions ---

    fun setExtensionEnabled(
        id: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setExtensionEnabled(id, enabled)
        }
    }

    fun setExtensionInstalled(
        id: String,
        installed: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setExtensionInstalled(id, installed)
        }
    }

    fun saveCustomExtension(
        name: String,
        description: String,
        matchPattern: String,
        runAt: String,
        jsCode: String,
        cssCode: String,
    ) {
        val strings = s()
        val pattern = matchPattern.trim().ifBlank { "*://*/*" }
        if (!ExtensionEngine.isValidMatchPattern(pattern)) {
            _statusToast.value = strings.toastInvalidMatchPattern
            return
        }
        val ext =
            ExtensionEntity(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                name = name.trim(),
                version = "1.0.0",
                author = strings.extCustomAuthorDefault,
                description = description.ifBlank { strings.extCustomDescDefault },
                iconKey = "extension",
                matchPattern = pattern,
                runAt = runAt,
                // Declares the real capability: page scripting on the matched hosts.
                permissions = if (ExtensionEngine.isAllSitesPattern(pattern)) "scripting, <all_urls>" else "scripting, $pattern",
                jsCode = jsCode,
                cssCode = cssCode,
                isInstalled = true,
                isEnabled = true,
                isBuiltIn = false,
            )
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveCustomExtension(ext)
            _statusToast.value = String.format(strings.toastCustomExtInstalledFormat, ext.name)
        }
    }

    fun deleteCustomExtension(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCustomExtension(id)
        }
    }

    // --- Settings & Privacy ---

    fun setAdBlockEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setAdBlockEnabled(enabled) }

    fun setCookieBannerAutoReject(enabled: Boolean) = viewModelScope.launch { prefsRepository.setCookieBannerAutoReject(enabled) }

    fun setMediaDetectionEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setMediaDetectionEnabled(enabled) }

    fun setTrackerBlockEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setTrackerBlockEnabled(enabled) }

    fun setHttpsUpgradeEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setHttpsUpgradeEnabled(enabled) }

    fun setIncognito3pCookieBlock(enabled: Boolean) = viewModelScope.launch { prefsRepository.setIncognito3pCookieBlock(enabled) }

    fun setJavaScriptEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setJavaScriptEnabled(enabled) }

    fun setDoNotTrackEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setDoNotTrackEnabled(enabled) }

    fun setStartupBehavior(behavior: StartupBehavior) = viewModelScope.launch { prefsRepository.setStartupBehavior(behavior) }

    /** Stores a normalized homepage; blank input clears it. Accepts bare hosts like example.com. */
    fun setHomepageUrl(url: String) {
        val normalized = url.trim().let { if (it.isBlank()) "" else normalizeInputToUrl(it) }
        viewModelScope.launch {
            prefsRepository.setHomepageUrl(normalized)
        }
    }

    fun setIncognitoSecureScreen(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setIncognitoSecureScreen(enabled) }
    }

    fun setIncognitoHideFromRecents(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setIncognitoHideFromRecents(enabled) }
    }

    fun setTextZoomPercent(percent: Int) = viewModelScope.launch { prefsRepository.setTextZoomPercent(percent) }

    fun setPullToRefreshEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setPullToRefreshEnabled(enabled) }

    fun setSearchEngine(engine: SearchEngine) = viewModelScope.launch { prefsRepository.setSearchEngine(engine) }

    fun setThemePreference(theme: ThemePreference) = viewModelScope.launch { prefsRepository.setThemePreference(theme) }

    fun setAppLanguage(language: AppLanguage) = viewModelScope.launch { prefsRepository.setAppLanguage(language) }

    fun addCustomAdRule(
        pattern: String,
        isWhitelist: Boolean,
    ) {
        if (pattern.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.addAdBlockRule(pattern, isWhitelist)
        }
    }

    fun deleteAdRule(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteAdBlockRule(id) }
    }

    fun clearAllBrowsingData() {
        // WebView APIs must run on the main thread, but one long synchronous pass over
        // clearCache/clearHistory/create+destroy is a classic input-dispatch ANR. The pass
        // runs as a main-thread coroutine and yields between WebView calls so the looper
        // keeps serving input events while the heavy native work proceeds.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
            // Clear newly introduced origin grants and transient observed request metadata too.
            SitePermissionStore(getApplication()).clearAll()
            mediaRequestHeaderStore.clearAll()
            passkeyConsentStore.clearAll()
            _passkeyPromptRequest.value = null
            publishPasskeyState()
            val liveList = webViews.values.toList()
            liveList.forEach { wv ->
                runCatching { wv.clearCache(true) }
                yield()
                runCatching {
                    wv.clearHistory()
                    wv.clearFormData()
                }
                yield()
            }
            WebViewConfigurator.clearAllBrowsingData(getApplication(), hadLiveWebViews = liveList.isNotEmpty())
            httpsUpgradePolicy.clear()
            viewModelScope.launch(Dispatchers.IO) {
                repository.clearHistory()
                _statusToast.value = s().toastAllBrowsingDataCleared
            }
        }
    }

    // --- New World-Class Settings Setters ---

    fun setBottomAddressBar(enabled: Boolean) = viewModelScope.launch { prefsRepository.setBottomAddressBar(enabled) }

    fun setHttpsOnlyMode(enabled: Boolean) = viewModelScope.launch { prefsRepository.setHttpsOnlyMode(enabled) }

    fun setAntiFingerprintEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setAntiFingerprintEnabled(enabled) }

    fun setPersianDigitsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setPersianDigitsEnabled(enabled) }

    fun setJalaliDatesEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setJalaliDatesEnabled(enabled) }

    fun setOnboardingCompleted(completed: Boolean) = viewModelScope.launch { prefsRepository.setOnboardingCompleted(completed) }

    fun setVaultBiometricEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepository.setVaultBiometricEnabled(enabled) }

    fun setMediaBackgroundPlayback(enabled: Boolean) = viewModelScope.launch { prefsRepository.setMediaBackgroundPlayback(enabled) }

    fun setFireClearHistory(enabled: Boolean) = viewModelScope.launch { prefsRepository.setFireClearHistory(enabled) }

    fun setFireClearCookies(enabled: Boolean) = viewModelScope.launch { prefsRepository.setFireClearCookies(enabled) }

    fun setDohProvider(provider: com.salisalvia.salviabrowxer.data.local.DohProvider) =
        viewModelScope.launch { prefsRepository.setDohProvider(provider) }

    // --- Passkey (WebAuthn) controls & ephemeral Incognito consent ---

    private fun publishPasskeyState() {
        _incognitoPasskeyGrants.value = passkeyConsentStore.snapshotAllowed()
        _passkeyRevision.update { it + 1 }
    }

    fun passkeyStatusForTab(tab: BrowserTab): PasskeyTabSnapshot {
        val origin = PasskeyPolicy.normalizeHttpsOrigin(tab.url)
        val allowedInIncognito = tab.isIncognito && passkeyConsentStore.isAllowed(tab.id, origin)
        val requested = passkeyConsentStore.isRequested(tab.id, origin)
        return PasskeyPolicy.resolveStatus(
            url = tab.url,
            isStartPage = tab.isStartPage,
            isIncognito = tab.isIncognito,
            passkeysEnabled = settings.value.passkeysEnabled,
            incognitoAllowedForOrigin = allowedInIncognito,
            capabilities = passkeyCapabilities,
            webAuthnRequested = requested,
        )
    }

    fun isPasskeyEnabledForWebView(tab: BrowserTab): Boolean = passkeyStatusForTab(tab).isEnabledForWebView

    private fun reapplyPasskeyPolicyForTab(
        tabId: String,
        passkeysEnabledOverride: Boolean? = null,
    ) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val wv = webViews[tabId] ?: return
        val s = settings.value
        val origin = PasskeyPolicy.normalizeHttpsOrigin(tab.url)
        val allowedInIncognito = tab.isIncognito && passkeyConsentStore.isAllowed(tab.id, origin)
        val requested = passkeyConsentStore.isRequested(tab.id, origin)
        val enabled =
            PasskeyPolicy
                .resolveStatus(
                    url = tab.url,
                    isStartPage = tab.isStartPage,
                    isIncognito = tab.isIncognito,
                    passkeysEnabled = passkeysEnabledOverride ?: s.passkeysEnabled,
                    incognitoAllowedForOrigin = allowedInIncognito,
                    capabilities = passkeyCapabilities,
                    webAuthnRequested = requested,
                ).isEnabledForWebView
        viewModelScope.launch(Dispatchers.Main.immediate) {
            WebViewConfigurator.configure(
                webView = wv,
                isIncognito = tab.isIncognito,
                desktopMode = tab.isDesktopMode,
                javaScriptEnabled = s.javaScriptEnabled,
                blockThirdPartyCookiesIncognito = s.blockThirdPartyCookiesIncognito,
                textZoomPercent = s.textZoomPercent,
                passkeyEnabledForTab = enabled,
            )
        }
    }

    fun setPasskeysEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setPasskeysEnabled(enabled)
            if (!enabled) {
                passkeyConsentStore.clearAll()
                _passkeyPromptRequest.value = null
            }
            publishPasskeyState()
            _tabs.value.forEach { tab ->
                reapplyPasskeyPolicyForTab(tab.id, passkeysEnabledOverride = enabled)
            }
        }
    }

    fun onWebAuthnRequestDetected(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage || !settings.value.passkeysEnabled) return
        val origin = PasskeyPolicy.normalizeHttpsOrigin(tab.url) ?: return
        passkeyConsentStore.markRequested(tabId, origin)
        publishPasskeyState()
        if (
            tab.isIncognito &&
            passkeyCapabilities.webViewWebAuthnSupported &&
            !passkeyConsentStore.isAllowed(tabId, origin) &&
            !passkeyConsentStore.isDismissed(tabId, origin)
        ) {
            _passkeyPromptRequest.value = PasskeyPromptRequest(tabId = tabId, origin = origin)
        }
    }

    fun requestIncognitoPasskeyPrompt(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        _passkeyPromptRequest.value = PasskeyPromptRequest(tabId = tabId, origin = normalized)
    }

    fun approveIncognitoPasskey(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin) ?: return
        passkeyConsentStore.allow(tabId, normalized)
        _passkeyPromptRequest.value = null
        publishPasskeyState()
        reapplyPasskeyPolicyForTab(tabId)
        _statusToast.value =
            if (s().isPersian) {
                "کلید عبور فقط برای این تب ناشناس و این دامنه فعال شد"
            } else {
                "Passkeys enabled for this Incognito tab & origin"
            }
    }

    fun dismissIncognitoPasskey(
        tabId: String,
        origin: String,
    ) {
        val normalized = PasskeyPolicy.normalizeHttpsOrigin(origin)
        if (normalized != null) {
            passkeyConsentStore.dismiss(tabId, normalized)
        }
        _passkeyPromptRequest.value = null
        publishPasskeyState()
    }

    fun revokeIncognitoPasskey(
        tabId: String,
        origin: String,
    ) {
        passkeyConsentStore.revoke(tabId, origin)
        publishPasskeyState()
        reapplyPasskeyPolicyForTab(tabId)
        _statusToast.value =
            if (s().isPersian) {
                "دسترسی کلید عبور این نشست ناشناس لغو شد"
            } else {
                "Incognito Passkey access revoked"
            }
    }

    fun revokeAllIncognitoPasskeys() {
        val impactedTabs = passkeyConsentStore.snapshotAllowed().map { it.tabId }.distinct()
        passkeyConsentStore.clearAll()
        _passkeyPromptRequest.value = null
        publishPasskeyState()
        impactedTabs.forEach { reapplyPasskeyPolicyForTab(it) }
        _statusToast.value =
            if (s().isPersian) {
                "تمام مجوزهای کلید عبور تب‌های ناشناس لغو شدند"
            } else {
                "All Incognito Passkey grants revoked"
            }
    }

    // --- Undo closed tab & Fire Button ---

    fun dismissUndoClosedTab() {
        _lastClosedTabForUndo.value = null
    }

    fun undoLastClosedTab() {
        val entry = _lastClosedTabForUndo.value ?: return
        _lastClosedTabForUndo.value = null
        createNewTab(isIncognito = false, initialUrl = entry.url)
    }

    fun burnFireSession() {
        val currentSettings = settings.value
        viewModelScope.launch(Dispatchers.Main.immediate) {
            val allIds = _tabs.value.map { it.id }
            allIds.forEach { id ->
                destroyWebView(id)
                savedTabStates.remove(id)
                devToolsLogStore.forgetTab(id)
                mediaRequestHeaderStore.clearTab(id)
                bridgeGuard.forgetTab(id)
                passkeyConsentStore.clearTab(id)
            }
            passkeyConsentStore.clearAll()
            _passkeyPromptRequest.value = null
            publishPasskeyState()
            val fresh = BrowserTab(title = s().startPageTitle, isStartPage = true, isIncognito = false)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
            _lastClosedTabForUndo.value = null
            WebViewConfigurator.clearAllBrowsingData(
                getApplication(),
                hadLiveWebViews = allIds.isNotEmpty(),
            )
            httpsUpgradePolicy.clear()
            viewModelScope.launch(Dispatchers.IO) {
                if (currentSettings.fireClearHistory) repository.clearHistory()
                repository.clearRecentlyClosedTabs()
                repository.clearTabSessions()
                _statusToast.value =
                    if (s().isPersian) "نشست، کوکی‌ها و حافظه کش پاک‌سازی شدند 🔥" else "Session burned: tabs, cookies & cache cleared 🔥"
            }
        }
    }

    // --- SSL Certificate Summary ---

    fun getSslCertSummary(tabId: String): SslCertSummary? {
        val cert = webViews[tabId]?.certificate ?: return null
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return SslCertSummary(
            issuedTo = cert.issuedTo?.cName.orEmpty(),
            issuedBy = cert.issuedBy?.cName.orEmpty(),
            validFrom = cert.validNotBeforeDate?.let { fmt.format(it) }.orEmpty(),
            validTo = cert.validNotAfterDate?.let { fmt.format(it) }.orEmpty(),
            isTrusted = true,
        )
    }

    // --- Tab Groups ---

    fun createTabGroup(
        title: String,
        colorHex: String,
        tabIdToAssign: String? = null,
    ) {
        val cleanTitle = title.trim().ifBlank { if (s().isPersian) "گروه جدید" else "New Group" }
        val groupId =
            java.util.UUID
                .randomUUID()
                .toString()
        val order = tabGroups.value.size
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveTabGroup(
                com.salisalvia.salviabrowxer.data.local.TabGroupEntity(
                    id = groupId,
                    title = cleanTitle,
                    colorHex = colorHex,
                    orderIndex = order,
                ),
            )
        }
        if (tabIdToAssign != null) {
            assignTabToGroup(tabIdToAssign, groupId)
        }
    }

    fun assignTabToGroup(
        tabId: String,
        groupId: String?,
    ) {
        updateTab(tabId) { it.copy(tabGroupId = groupId) }
        persistTabSessions()
    }

    fun toggleTabGroupCollapsed(
        groupId: String,
        collapsed: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) { repository.setTabGroupCollapsed(groupId, collapsed) }
    }

    fun deleteTabGroup(groupId: String) {
        _tabs.update { list -> list.map { if (it.tabGroupId == groupId) it.copy(tabGroupId = null) else it } }
        viewModelScope.launch(Dispatchers.IO) { repository.deleteTabGroup(groupId) }
        persistTabSessions()
    }

    // --- Encrypted Credential Vault ---

    fun saveCredential(
        origin: String,
        username: String,
        plainPassword: String,
        note: String = "",
    ) {
        val cleanOrigin = origin.trim()
        val host =
            com.salisalvia.salviabrowxer.engine.CredentialCsvCodec
                .extractHost(cleanOrigin)
        if (host.isBlank() || plainPassword.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val encPass =
                    com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                        .encrypt(plainPassword)
                val encNote =
                    com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                        .encrypt(note)
                val score =
                    com.salisalvia.salviabrowxer.engine.PasswordStrengthAndGenerator
                        .score(plainPassword)
                repository.saveCredential(
                    com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity(
                        origin = if (cleanOrigin.contains("://")) cleanOrigin else "https://$cleanOrigin",
                        host = host,
                        username = username.trim(),
                        encryptedPassword = encPass.ciphertextBase64,
                        passwordIv = encPass.ivBase64,
                        encryptedNote = encNote.ciphertextBase64,
                        noteIv = encNote.ivBase64,
                        strengthScore = score,
                    ),
                )
            }.onSuccess {
                _statusToast.value = if (s().isPersian) "رمز با رمزنگاری سخت‌افزاری ذخیره شد" else "Credential saved securely"
            }.onFailure {
                _statusToast.value = if (s().isPersian) "خطا در رمزنگاری کلید" else "Failed to encrypt credential"
            }
        }
    }

    fun decryptPassword(entity: com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity): String =
        runCatching {
            com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto.decrypt(
                com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto.EncryptedField(
                    entity.encryptedPassword,
                    entity.passwordIv,
                ),
            )
        }.getOrDefault("")

    fun deleteCredential(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteCredential(id) }
    }

    fun importCredentialsFromCsvUri(
        resolver: android.content.ContentResolver,
        uri: Uri,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val csvText =
                    resolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        .orEmpty()
                val items =
                    com.salisalvia.salviabrowxer.engine.CredentialCsvCodec
                        .parse(csvText)
                items.forEach { item ->
                    val encPass =
                        com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                            .encrypt(item.password)
                    val encNote =
                        com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                            .encrypt(item.note)
                    repository.saveCredential(
                        com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity(
                            origin = item.origin,
                            host = item.host,
                            username = item.username,
                            encryptedPassword = encPass.ciphertextBase64,
                            passwordIv = encPass.ivBase64,
                            encryptedNote = encNote.ciphertextBase64,
                            noteIv = encNote.ivBase64,
                            strengthScore =
                                com.salisalvia.salviabrowxer.engine.PasswordStrengthAndGenerator
                                    .score(item.password),
                        ),
                    )
                }
                items.size
            }.onSuccess { count ->
                _statusToast.value =
                    if (s().isPersian) "$count رمز درون‌ریزی شد — فایل CSV را فوراً حذف کنید" else "Imported $count passwords — delete the CSV file"
            }.onFailure {
                _statusToast.value = if (s().isPersian) "خطا در خواندن فایل CSV" else "Could not import CSV"
            }
        }
    }

    // --- Reading List & Offline MHTML Archive ---

    fun addActiveTabToReadingList() {
        val tab = getCurrentTab()
        if (tab.isStartPage || tab.url.isBlank()) return
        if (tab.isIncognito) {
            _statusToast.value =
                if (s().isPersian) "صفحه ناشناس در فهرست مطالعه ذخیره نمی‌شود" else "Private tabs are not added to reading list"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveReadingListItem(
                com.salisalvia.salviabrowxer.data.local.ReadingListEntity(
                    url = tab.url,
                    title = tab.title.ifBlank { tab.url },
                    excerpt = tab.domSnapshot.title.ifBlank { tab.url },
                ),
            )
            _statusToast.value = if (s().isPersian) "به فهرست مطالعه اضافه شد" else "Added to reading list"
        }
        val archiveDir = java.io.File(getApplication<Application>().filesDir, "offline_pages").apply { mkdirs() }
        val fileName = "${com.salisalvia.salviabrowxer.engine.FilterSubscriptionsCatalog.sha256Hex(tab.url).take(16)}.mht"
        val destFile = java.io.File(archiveDir, fileName)
        webViews[tab.id]?.saveWebArchive(destFile.absolutePath, false) { savedPath ->
            if (!savedPath.isNullOrBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.setReadingListArchivePath(tab.url, savedPath)
                }
            }
        }
    }

    fun toggleReadingListRead(
        id: Long,
        isRead: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) { repository.setReadingListItemRead(id, isRead) }
    }

    fun deleteReadingListItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteReadingListItem(id) }
    }

    // --- Filter List Subscriptions ---

    fun toggleFilterSubscription(
        id: Long,
        enabled: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) { repository.setFilterSubscriptionEnabled(id, enabled) }
    }

    fun refreshFilterSubscription(sub: com.salisalvia.salviabrowxer.data.local.FilterSubscriptionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val client = okhttp3.OkHttpClient.Builder().build()
                val req =
                    okhttp3.Request
                        .Builder()
                        .url(sub.url)
                        .build()
                val body =
                    client.newCall(req).execute().use { resp ->
                        check(resp.isSuccessful) { "HTTP ${resp.code}" }
                        resp.body?.string().orEmpty()
                    }
                val engine =
                    com.salisalvia.salviabrowxer.engine.FilterListEngine
                        .parse(body)
                AdBlockerEngine.filterListEngine = engine
                val hash =
                    com.salisalvia.salviabrowxer.engine.FilterSubscriptionsCatalog
                        .sha256Hex(body)
                repository.saveFilterSubscription(
                    sub.copy(
                        isEnabled = true,
                        ruleCount = engine.ruleCount,
                        contentHash = hash,
                        lastUpdatedAt = System.currentTimeMillis(),
                    ),
                )
                engine.ruleCount
            }.onSuccess { count ->
                _statusToast.value =
                    if (s().isPersian) "فهرست ${sub.name} با $count قاعده به‌روزرسانی شد" else "Updated ${sub.name} ($count rules)"
            }.onFailure {
                _statusToast.value =
                    if (s().isPersian) "به‌روزرسانی ${sub.name} ناموفق بود" else "Failed to update ${sub.name}"
            }
        }
    }

    // --- Encrypted Full Backup & Restore (AES-256-GCM) ---

    fun exportEncryptedBackupToUri(
        resolver: android.content.ContentResolver,
        uri: Uri,
        passphrase: String,
        includeCredentials: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bms =
                    bookmarks.value.filter { !it.isFolder }.map {
                        com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.BackupBookmark(
                            it.title,
                            it.url,
                            it.category,
                            it.isPinnedSpeedDial,
                        )
                    }
                val rules =
                    customAdRules.value.map {
                        com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.BackupRule(
                            it.pattern,
                            it.isWhitelist,
                            it.isEnabled,
                        )
                    }
                val reading =
                    repository.getReadingListOnce().map {
                        com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.BackupReadingItem(
                            it.url,
                            it.title,
                            it.excerpt,
                            it.isRead,
                        )
                    }
                val creds =
                    if (includeCredentials) {
                        repository.getAllCredentialsOnce().map {
                            com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.BackupCredential(
                                origin = it.origin,
                                host = it.host,
                                username = it.username,
                                password = decryptPassword(it),
                                note =
                                    runCatching {
                                        com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto.decrypt(
                                            com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto.EncryptedField(
                                                it.encryptedNote,
                                                it.noteIv,
                                            ),
                                        )
                                    }.getOrDefault(""),
                            )
                        }
                    } else {
                        emptyList()
                    }
                val st = settings.value
                val envelope =
                    com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.encryptBackup(
                        com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine.BackupPayload(
                            exportedAt = System.currentTimeMillis(),
                            bookmarks = bms,
                            adRules = rules,
                            readingList = reading,
                            credentials = creds,
                            settings =
                                mapOf(
                                    "theme" to st.themePreference.name,
                                    "language" to st.appLanguage.name,
                                    "searchEngine" to st.searchEngine.name,
                                    "bottomBar" to st.bottomAddressBar.toString(),
                                    "httpsOnly" to st.httpsOnlyMode.toString(),
                                    "antiFp" to st.antiFingerprintEnabled.toString(),
                                ),
                        ),
                        passphrase = passphrase,
                    )
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(envelope.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open backup output stream")
            }.onSuccess {
                _statusToast.value =
                    if (s().isPersian) "بکاپ رمزنگاری‌شده AES-256 ذخیره شد" else "Encrypted backup saved"
            }.onFailure { err ->
                _statusToast.value = err.message ?: if (s().isPersian) "خطا در ایجاد بکاپ" else "Backup failed"
            }
        }
    }

    fun importEncryptedBackupFromUri(
        resolver: android.content.ContentResolver,
        uri: Uri,
        passphrase: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val text =
                    resolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        .orEmpty()
                val payload =
                    com.salisalvia.salviabrowxer.engine.EncryptedBackupEngine
                        .decryptBackup(text, passphrase)
                payload.bookmarks.forEach {
                    repository.addBookmark(it.title, it.url, it.category, it.isPinnedSpeedDial)
                }
                payload.adRules.forEach {
                    repository.addAdBlockRule(it.pattern, it.isWhitelist)
                }
                payload.readingList.forEach {
                    repository.saveReadingListItem(
                        com.salisalvia.salviabrowxer.data.local.ReadingListEntity(
                            url = it.url,
                            title = it.title,
                            excerpt = it.excerpt,
                            isRead = it.isRead,
                        ),
                    )
                }
                payload.credentials.forEach { cred ->
                    val encPass =
                        com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                            .encrypt(cred.password)
                    val encNote =
                        com.salisalvia.salviabrowxer.engine.CredentialVaultCrypto
                            .encrypt(cred.note)
                    repository.saveCredential(
                        com.salisalvia.salviabrowxer.data.local.SavedCredentialEntity(
                            origin = cred.origin,
                            host = cred.host,
                            username = cred.username,
                            encryptedPassword = encPass.ciphertextBase64,
                            passwordIv = encPass.ivBase64,
                            encryptedNote = encNote.ciphertextBase64,
                            noteIv = encNote.ivBase64,
                            strengthScore =
                                com.salisalvia.salviabrowxer.engine.PasswordStrengthAndGenerator
                                    .score(cred.password),
                        ),
                    )
                }
                payload
            }.onSuccess { payload ->
                val msg =
                    if (s().isPersian) {
                        "بازیابی انجام شد: ${payload.bookmarks.size} نشانک، ${payload.credentials.size} رمز، ${payload.readingList.size} مورد مطالعه"
                    } else {
                        "Restored ${payload.bookmarks.size} bookmarks, ${payload.credentials.size} passwords, ${payload.readingList.size} reading items"
                    }
                _statusToast.value = msg
            }.onFailure {
                _statusToast.value =
                    if (s().isPersian) "گذرواژه اشتباه یا فایل بکاپ نامعتبر است" else "Wrong passphrase or invalid backup file"
            }
        }
    }

    // --- Media Playlist Position ---

    fun recordMediaPlaylistPosition(
        title: String,
        uri: String,
        mimeType: String,
        positionMs: Long,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePlaylistItem(
                com.salisalvia.salviabrowxer.data.local.MediaPlaylistItemEntity(
                    title = title,
                    uri = uri,
                    mimeType = mimeType,
                    lastPositionMs = positionMs,
                ),
            )
        }
    }

    private fun updateTab(
        tabId: String,
        transform: (BrowserTab) -> BrowserTab,
    ) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }

    private fun inferResourceType(
        url: String,
        isMainFrame: Boolean,
        isMedia: Boolean,
    ): String {
        if (isMainFrame) return "DOC"
        if (isMedia) return "MEDIA"
        val lower = url.lowercase()
        return when {
            lower.contains(".js") -> "SCRIPT"

            lower.contains(".css") -> "CSS"

            lower.endsWith(
                ".png",
            ) || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") || lower.endsWith(".svg") -> "IMG"

            lower.contains("xhr") || lower.contains("api") || lower.contains("graphql") || lower.contains("json") -> "XHR"

            else -> "OTHER"
        }
    }

    private fun consoleHookScript(): String =
        """
        (function() {
            if (window.__navaConsoleHooked) return;
            window.__navaConsoleHooked = true;

            // The bridge is injected under both names (ADR 0002); never assume only one.
            function consoleBridge() { return window.SalviaConsoleBridge || window.NavaConsoleBridge; }
            ['log', 'warn', 'error', 'info'].forEach(function(fn) {
                var orig = console[fn];
                console[fn] = function() {
                    try {
                        var msg = Array.from(arguments).map(function(a) {
                            if (typeof a === 'object') {
                                try { return JSON.stringify(a); } catch(e) { return String(a); }
                            }
                            return String(a);
                        }).join(' ');
                        if (consoleBridge()) {
                            consoleBridge().onLog(fn.toUpperCase(), msg, location.hostname || 'page');
                        }
                    } catch(err) {}
                    if (orig) return orig.apply(console, arguments);
                };
            });
            window.addEventListener('error', function(e) {
                if (consoleBridge()) {
                    consoleBridge().onLog('ERROR', e.message + ' (' + (e.filename || '') + ':' + e.lineno + ')', 'uncaught');
                }
            });
        })();
        """.trimIndent()

    override fun onCleared() {
        // Release all live/hibernated WebViews first. Private download tasks are
        // stopped in the process-wide runtime before their profile is deleted.
        webViews.keys.toList().forEach(::destroyWebView)
        DownloadRuntime.launchMaintenance {
            downloadCoordinator.clearIncognitoDownloads()
            if (WebViewConfigurator.supportsIsolatedIncognitoProfiles()) {
                withContext(Dispatchers.Main.immediate) {
                    WebViewConfigurator.clearIncognitoAndVolatileData(
                        getApplication(),
                        clearCookiesToo = false,
                    )
                }
            }
        }

        val remaining = blockedStats.drain()
        if (!remaining.isEmpty) {
            // Process-wide scope: survives the ViewModel without leaking an unowned scope.
            DownloadRuntime.launchMaintenance {
                prefsRepository.incrementBlockedStats(remaining.ads, remaining.trackers)
            }
        }
        httpsUpgradePolicy.clear()
        savedTabStates.clear()
        devToolsLogStore.clear()
        pendingProbedUrls.clear()
        super.onCleared()
    }
}
