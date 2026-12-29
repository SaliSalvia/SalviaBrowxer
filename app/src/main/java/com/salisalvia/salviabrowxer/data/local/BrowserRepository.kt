package com.salisalvia.salviabrowxer.data.local

import androidx.room.withTransaction
import com.salisalvia.salviabrowxer.engine.ExtensionEngine
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val db: BrowserDatabase,
) {
    private val bookmarkDao = db.bookmarkDao()
    private val historyDao = db.historyDao()
    private val extensionDao = db.extensionDao()
    private val downloadDao = db.downloadDao()
    private val adBlockRuleDao = db.adBlockRuleDao()
    private val tabSessionDao = db.tabSessionDao()
    private val recentlyClosedTabDao = db.recentlyClosedTabDao()
    private val tabGroupDao = db.tabGroupDao()
    private val credentialDao = db.credentialDao()
    private val readingListDao = db.readingListDao()
    private val sitePolicyDao = db.sitePolicyDao()
    private val filterSubscriptionDao = db.filterSubscriptionDao()
    private val mediaPlaylistDao = db.mediaPlaylistDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getAllBookmarks()
    val history: Flow<List<HistoryEntity>> = historyDao.getRecentHistory()
    val extensions: Flow<List<ExtensionEntity>> = extensionDao.getAllExtensions()
    val activeExtensions: Flow<List<ExtensionEntity>> = extensionDao.getActiveExtensions()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.getAllDownloads()
    val customAdRules: Flow<List<AdBlockRuleEntity>> = adBlockRuleDao.getAllRules()
    val tabGroups: Flow<List<TabGroupEntity>> = tabGroupDao.getAllGroups()
    val credentials: Flow<List<SavedCredentialEntity>> = credentialDao.getAllCredentials()
    val readingList: Flow<List<ReadingListEntity>> = readingListDao.getAllItems()
    val sitePolicies: Flow<List<SitePolicyEntity>> = sitePolicyDao.getAllPolicies()
    val filterSubscriptions: Flow<List<FilterSubscriptionEntity>> = filterSubscriptionDao.getAll()
    val mediaPlaylist: Flow<List<MediaPlaylistItemEntity>> = mediaPlaylistDao.getAll()

    suspend fun ensureSeeded() {
        val builtIns = ExtensionEngine.builtInExtensions()
        extensionDao.insertAllIgnore(builtIns)
        builtIns.forEach { fresh ->
            extensionDao.refreshBuiltIn(
                id = fresh.id,
                name = fresh.name,
                version = fresh.version,
                description = fresh.description,
                jsCode = fresh.jsCode,
                cssCode = fresh.cssCode,
                matchPattern = fresh.matchPattern,
                runAt = fresh.runAt,
                permissions = fresh.permissions,
            )
        }
    }

    fun isBookmarked(url: String): Flow<Boolean> = bookmarkDao.isBookmarked(url)

    fun getRootBookmarks(): Flow<List<BookmarkEntity>> = bookmarkDao.getRootBookmarks()

    fun getBookmarksInFolder(parentId: Long): Flow<List<BookmarkEntity>> = bookmarkDao.getBookmarksInFolder(parentId)

    suspend fun createBookmarkFolder(
        name: String,
        parentId: Long? = null,
    ): Long {
        val entity =
            BookmarkEntity(
                title = name,
                url = "",
                category = "Folder",
                parentId = parentId,
                isFolder = true,
            )
        return bookmarkDao.insert(entity)
    }

    suspend fun addBookmark(
        title: String,
        url: String,
        category: String = "Bookmarks",
        pinned: Boolean = false,
        parentId: Long? = null,
    ) {
        // De-duplicate by URL: re-adding an existing bookmark updates it instead of cloning it.
        // The lookup and the write share one transaction so two quick adds cannot both insert.
        db.withTransaction {
            val existing = bookmarkDao.findByUrl(url)
            if (existing != null) {
                bookmarkDao.insert(
                    existing.copy(
                        title = title.ifBlank { existing.title },
                        category = category,
                        isPinnedSpeedDial = pinned || existing.isPinnedSpeedDial,
                        parentId = existing.parentId ?: parentId,
                    ),
                )
            } else {
                bookmarkDao.insert(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        category = category,
                        isPinnedSpeedDial = pinned,
                        parentId = parentId,
                    ),
                )
            }
        }
    }

    suspend fun removeBookmarkByUrl(url: String) = bookmarkDao.deleteByUrl(url)

    suspend fun removeBookmarkById(id: Long) = bookmarkDao.deleteById(id)

    /**
     * Adds [url] as a bookmark when it is not stored yet and removes it otherwise, deciding
     * and writing inside one transaction.
     *
     * The star toggle used to read the UI-side `bookmarks` StateFlow first and then add or
     * remove; that check-then-act lags the Room write by one emission and loses quick
     * double-toggles. This is the single atomic entry point for that button.
     *
     * @return true when the URL ended up added, false when it was removed.
     */
    suspend fun toggleBookmarkByUrl(
        title: String,
        url: String,
    ): Boolean =
        db.withTransaction {
            val existing = bookmarkDao.findByUrl(url)
            if (existing == null) {
                bookmarkDao.insert(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        category = "Bookmarks",
                    ),
                )
                true
            } else {
                bookmarkDao.deleteByUrl(url)
                false
            }
        }

    suspend fun recordHistory(
        title: String,
        url: String,
    ) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("salvia://")) return
        if (url.startsWith("data:") || url.startsWith("javascript:")) return
        // A revisit moves the entry to the top instead of creating a duplicate row. The
        // delete/insert/trim sequence runs in one transaction so a crash cannot drop the entry.
        db.withTransaction {
            historyDao.deleteByUrl(url)
            historyDao.insert(HistoryEntity(title = title.ifBlank { url }, url = url))
            historyDao.trimTo(MAX_HISTORY_ENTRIES)
        }
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun setExtensionEnabled(
        id: String,
        enabled: Boolean,
    ) = extensionDao.setEnabled(id, enabled)

    suspend fun setExtensionInstalled(
        id: String,
        installed: Boolean,
    ) = extensionDao.setInstalled(id, installed)

    suspend fun saveCustomExtension(extension: ExtensionEntity) = extensionDao.upsert(extension)

    suspend fun deleteCustomExtension(id: String) = extensionDao.deleteCustomById(id)

    suspend fun getDownloadById(id: Long): DownloadEntity? = downloadDao.getById(id)

    suspend fun saveMediaRequestContext(context: MediaDownloadRequestContextEntity) = downloadDao.upsertMediaRequestContext(context)

    suspend fun getMediaRequestContext(downloadId: Long): MediaDownloadRequestContextEntity? =
        downloadDao.getMediaRequestContext(downloadId, System.currentTimeMillis())

    suspend fun deleteMediaRequestContext(downloadId: Long) = downloadDao.deleteMediaRequestContext(downloadId)

    suspend fun cleanupExpiredMediaRequestContexts() = downloadDao.deleteExpiredMediaRequestContexts(System.currentTimeMillis())

    suspend fun getIncognitoDownloads(): List<DownloadEntity> = downloadDao.getIncognitoDownloads()

    suspend fun deleteIncognitoDownloads() = downloadDao.deleteIncognitoDownloads()

    suspend fun getPendingNormalDownloads(): List<DownloadEntity> = downloadDao.getPendingNormalDownloads()

    suspend fun markInterruptedDownloadQueued(id: Long): Int = downloadDao.markInterruptedQueued(id)

    suspend fun updateDownloadStatusIfNonTerminal(
        id: Long,
        status: String,
    ): Int = downloadDao.updateNonTerminalStatus(id, status)

    suspend fun insertDownload(download: DownloadEntity): Long = downloadDao.insert(download)

    suspend fun updateDownloadProgress(
        id: Long,
        downloaded: Long,
        total: Long,
        speedBytesPerSec: Long,
        status: String,
        localUri: String = "",
        supportsResume: Boolean = false,
    ) = downloadDao.updateProgress(id, downloaded, total, speedBytesPerSec, status, localUri, supportsResume)

    suspend fun setSystemDownloadId(
        id: Long,
        sysId: Long,
    ) = downloadDao.setSystemDownloadId(id, sysId)

    suspend fun updateDownloadStatus(
        id: Long,
        status: String,
    ) = downloadDao.updateStatus(id, status)

    suspend fun updateDownloadLiveStream(
        id: Long,
        isLive: Boolean,
    ) = downloadDao.updateLiveStream(id, isLive)

    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)

    suspend fun updateDownloadFileName(
        id: Long,
        fileName: String,
    ) = downloadDao.updateFileName(id, fileName)

    suspend fun updateDownloadFileNameAndUri(
        id: Long,
        fileName: String,
        localUri: String,
    ) = downloadDao.updateFileNameAndUri(id, fileName, localUri)

    suspend fun getFinishedDownloads(): List<DownloadEntity> = downloadDao.getFinished()

    // --- Tab sessions (Wave 1) ---

    suspend fun saveTabSessions(tabs: List<TabSessionEntity>) {
        // Atomic replace: a crash between delete and insert must not leave the user without tabs.
        db.withTransaction {
            tabSessionDao.deleteAll()
            tabSessionDao.upsertAll(tabs)
        }
    }

    suspend fun loadTabSessions(): List<TabSessionEntity> = tabSessionDao.getAllTabs()

    suspend fun clearTabSessions() = tabSessionDao.deleteAll()

    suspend fun recordRecentlyClosed(tab: RecentlyClosedTabEntity) {
        db.withTransaction {
            recentlyClosedTabDao.insert(tab)
            recentlyClosedTabDao.deleteOlderThan(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000)
        }
    }

    suspend fun getRecentlyClosedTabs(): List<RecentlyClosedTabEntity> = recentlyClosedTabDao.getRecent()

    suspend fun clearRecentlyClosedTabs() = recentlyClosedTabDao.clearAll()

    suspend fun removeRecentlyClosedTab(id: Long) = recentlyClosedTabDao.deleteById(id)

    suspend fun addAdBlockRule(
        pattern: String,
        isWhitelist: Boolean,
    ) {
        adBlockRuleDao.insert(AdBlockRuleEntity(pattern = pattern.trim(), isWhitelist = isWhitelist))
    }

    suspend fun removeAdBlockRuleByPattern(
        pattern: String,
        isWhitelist: Boolean,
    ) {
        adBlockRuleDao.deleteByPattern(pattern.trim(), isWhitelist)
    }

    suspend fun toggleAdBlockRule(
        id: Long,
        enabled: Boolean,
    ) = adBlockRuleDao.setEnabled(id, enabled)

    suspend fun deleteAdBlockRule(id: Long) = adBlockRuleDao.deleteById(id)

    // --- Tab groups ---

    suspend fun saveTabGroup(group: TabGroupEntity) = tabGroupDao.upsert(group)

    suspend fun setTabGroupCollapsed(
        id: String,
        collapsed: Boolean,
    ) = tabGroupDao.setCollapsed(id, collapsed)

    suspend fun renameTabGroup(
        id: String,
        title: String,
        colorHex: String,
    ) = tabGroupDao.renameAndColor(id, title.trim(), colorHex)

    suspend fun deleteTabGroup(id: String) = tabGroupDao.deleteById(id)

    // --- Encrypted credential vault ---

    suspend fun getAllCredentialsOnce(): List<SavedCredentialEntity> = credentialDao.getAllCredentialsOnce()

    suspend fun getCredentialsForHost(host: String): List<SavedCredentialEntity> = credentialDao.getByHost(host.lowercase().trim())

    suspend fun saveCredential(credential: SavedCredentialEntity): Long = credentialDao.upsert(credential)

    suspend fun markCredentialUsed(id: Long) = credentialDao.incrementUse(id)

    suspend fun deleteCredential(id: Long) = credentialDao.deleteById(id)

    suspend fun clearAllCredentials() = credentialDao.clearAll()

    // --- Reading list & offline archive ---

    suspend fun getReadingListOnce(): List<ReadingListEntity> = readingListDao.getAllItemsOnce()

    suspend fun saveReadingListItem(item: ReadingListEntity): Long = readingListDao.upsert(item)

    suspend fun setReadingListItemRead(
        id: Long,
        isRead: Boolean,
    ) = readingListDao.setRead(id, isRead)

    suspend fun setReadingListArchivePath(
        url: String,
        archivePath: String,
    ) = readingListDao.setArchivePath(url, archivePath)

    suspend fun deleteReadingListItem(id: Long) = readingListDao.deleteById(id)

    suspend fun clearReadingList() = readingListDao.clearAll()

    // --- Per-site policies & local analytics ---

    suspend fun getSitePolicy(host: String): SitePolicyEntity? = sitePolicyDao.getByHost(host.lowercase().trim())

    suspend fun setSiteDesktopMode(
        host: String,
        desktopMode: Boolean?,
    ) {
        val cleanHost = host.lowercase().trim()
        if (cleanHost.isEmpty()) return
        db.withTransaction {
            val existing = sitePolicyDao.getByHost(cleanHost)
            sitePolicyDao.upsert(
                (existing ?: SitePolicyEntity(host = cleanHost)).copy(
                    forceDesktopMode = desktopMode,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun setSiteAllowHttpDowngrade(
        host: String,
        allowed: Boolean,
    ) {
        val cleanHost = host.lowercase().trim()
        if (cleanHost.isEmpty()) return
        db.withTransaction {
            val existing = sitePolicyDao.getByHost(cleanHost)
            sitePolicyDao.upsert(
                (existing ?: SitePolicyEntity(host = cleanHost)).copy(
                    allowHttpDowngrade = allowed,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun recordSiteBlockedStats(
        host: String,
        adsDelta: Long,
        trackersDelta: Long,
    ) {
        val cleanHost = host.lowercase().trim()
        if (cleanHost.isEmpty() || (adsDelta == 0L && trackersDelta == 0L)) return
        db.withTransaction {
            val updated = sitePolicyDao.addBlockedCounts(cleanHost, adsDelta, trackersDelta)
            if (updated == 0) {
                sitePolicyDao.upsert(
                    SitePolicyEntity(
                        host = cleanHost,
                        adsBlockedCount = adsDelta,
                        trackersBlockedCount = trackersDelta,
                    ),
                )
            }
        }
    }

    suspend fun clearSitePolicies() = sitePolicyDao.clearAll()

    // --- Filter list subscriptions ---

    suspend fun ensureDefaultFilterSubscriptions(defaults: List<FilterSubscriptionEntity>) {
        filterSubscriptionDao.insertAllIgnore(defaults)
    }

    suspend fun saveFilterSubscription(subscription: FilterSubscriptionEntity): Long = filterSubscriptionDao.upsert(subscription)

    suspend fun setFilterSubscriptionEnabled(
        id: Long,
        enabled: Boolean,
    ) = filterSubscriptionDao.setEnabled(id, enabled)

    suspend fun deleteFilterSubscription(id: Long) = filterSubscriptionDao.deleteById(id)

    // --- Media playlist queue ---

    suspend fun savePlaylistItem(item: MediaPlaylistItemEntity): Long = mediaPlaylistDao.upsert(item)

    suspend fun updatePlaylistPosition(
        uri: String,
        positionMs: Long,
    ) = mediaPlaylistDao.updatePosition(uri, positionMs)

    suspend fun deletePlaylistItem(id: Long) = mediaPlaylistDao.deleteById(id)

    suspend fun clearMediaPlaylist() = mediaPlaylistDao.clearAll()

    private companion object {
        const val MAX_HISTORY_ENTRIES = 5_000
    }
}
