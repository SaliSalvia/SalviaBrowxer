package com.salisalvia.salviabrowxer.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    // Hot paths query by url (dedupe, star toggle, deletion) and by parentId (folder views).
    indices = [Index("url"), Index("parentId")],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val category: String = "General",
    val parentId: Long? = null,
    val isFolder: Boolean = false,
    val isPinnedSpeedDial: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "history",
    // Every visit deletes-by-url and trims by recency inside one transaction; without
    // these indices both statements scanned the whole table on each page view.
    indices = [Index("url"), Index("visitedAt")],
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "extensions")
data class ExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val iconKey: String,
    val matchPattern: String,
    val runAt: String, // "document_start" or "document_end"
    val permissions: String,
    val jsCode: String,
    val cssCode: String,
    val isInstalled: Boolean,
    val isEnabled: Boolean,
    val isBuiltIn: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val audioUrl: String = "",
    val sourcePageUrl: String,
    val qualityLabel: String,
    val mimeType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSec: Long = 0L,
    val status: String, // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
    val localUri: String = "",
    val systemDownloadId: Long = -1L,
    val isHlsStream: Boolean = false,
    val isDashStream: Boolean = false,
    val isLiveStream: Boolean = false,
    val supportsResume: Boolean = false,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val manifestRepresentationId: String = "",
    val manifestAudioRepresentationId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "media_download_request_contexts",
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["expiresAt"])],
)
data class MediaDownloadRequestContextEntity(
    @PrimaryKey val downloadId: Long,
    val contextData: String,
    val expiresAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tab_sessions")
data class TabSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val isStartPage: Boolean = true,
    val isDesktopMode: Boolean = false,
    val isPinned: Boolean = false,
    val tabGroupId: String? = null,
    val orderIndex: Int = 0,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "recently_closed_tabs")
data class RecentlyClosedTabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val isDesktopMode: Boolean = false,
    val closedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "adblock_rules")
data class AdBlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val isWhitelist: Boolean = false,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "tab_groups")
data class TabGroupEntity(
    @PrimaryKey val id: String,
    val title: String,
    val colorHex: String,
    val isCollapsed: Boolean = false,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "saved_credentials",
    indices = [Index("host")],
)
data class SavedCredentialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val origin: String,
    val host: String,
    val username: String,
    val encryptedPassword: String,
    val passwordIv: String,
    val encryptedNote: String = "",
    val noteIv: String = "",
    val strengthScore: Int = 0,
    val useCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reading_list",
    indices = [Index(value = ["url"], unique = true)],
)
data class ReadingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val excerpt: String = "",
    val isRead: Boolean = false,
    val archivePath: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "site_policies")
data class SitePolicyEntity(
    @PrimaryKey val host: String,
    val forceDesktopMode: Boolean? = null,
    val allowHttpDowngrade: Boolean = false,
    val adsBlockedCount: Long = 0L,
    val trackersBlockedCount: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "filter_subscriptions",
    indices = [Index(value = ["url"], unique = true)],
)
data class FilterSubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val isEnabled: Boolean = true,
    val ruleCount: Int = 0,
    val contentHash: String = "",
    val lastUpdatedAt: Long = 0L,
)

@Entity(
    tableName = "media_playlist_items",
    indices = [Index(value = ["uri"], unique = true)],
)
data class MediaPlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,
    val mimeType: String,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val orderIndex: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

