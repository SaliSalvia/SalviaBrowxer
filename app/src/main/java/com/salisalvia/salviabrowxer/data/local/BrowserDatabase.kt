package com.salisalvia.salviabrowxer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.salisalvia.salviabrowxer.engine.ExtensionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        ExtensionEntity::class,
        DownloadEntity::class,
        AdBlockRuleEntity::class,
        MediaDownloadRequestContextEntity::class,
        TabSessionEntity::class,
        RecentlyClosedTabEntity::class,
        TabGroupEntity::class,
        SavedCredentialEntity::class,
        ReadingListEntity::class,
        SitePolicyEntity::class,
        FilterSubscriptionEntity::class,
        MediaPlaylistItemEntity::class,
    ],
    version = DATABASE_VERSION_11,
    exportSchema = true,
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao

    abstract fun historyDao(): HistoryDao

    abstract fun extensionDao(): ExtensionDao

    abstract fun downloadDao(): DownloadDao

    abstract fun adBlockRuleDao(): AdBlockRuleDao

    abstract fun tabSessionDao(): TabSessionDao

    abstract fun recentlyClosedTabDao(): RecentlyClosedTabDao

    abstract fun tabGroupDao(): TabGroupDao

    abstract fun credentialDao(): CredentialDao

    abstract fun readingListDao(): ReadingListDao

    abstract fun sitePolicyDao(): SitePolicyDao

    abstract fun filterSubscriptionDao(): FilterSubscriptionDao

    abstract fun mediaPlaylistDao(): MediaPlaylistDao

    companion object {
        internal val MIGRATION_8_9 =
            object : Migration(DATABASE_VERSION_8, DATABASE_VERSION_9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    // v9 adds the lookup indices declared on BookmarkEntity/HistoryEntity:
                    // url/parentId for the bookmark dedupe, star toggle and folder views, and
                    // url/visitedAt for the delete-by-url + trim-by-recency transaction that
                    // runs on every visit. The `index_<table>_<column>` names match Room's
                    // generated ones so schema validation passes after the upgrade.
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_bookmarks_url ON bookmarks(url)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_bookmarks_parentId ON bookmarks(parentId)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_history_url ON history(url)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_history_visitedAt ON history(visitedAt)")
                }
            }

        internal val MIGRATION_7_8 =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE bookmarks ADD COLUMN parentId INTEGER")
                    db.execSQL("ALTER TABLE bookmarks ADD COLUMN isFolder INTEGER NOT NULL DEFAULT 0")
                }
            }

        internal val MIGRATION_6_7 =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS tab_sessions (" +
                            "id TEXT NOT NULL, title TEXT NOT NULL, url TEXT NOT NULL, " +
                            "isStartPage INTEGER NOT NULL, isDesktopMode INTEGER NOT NULL, " +
                            "isPinned INTEGER NOT NULL, tabGroupId TEXT, orderIndex INTEGER NOT NULL, " +
                            "lastActiveAt INTEGER NOT NULL, createdAt INTEGER NOT NULL, " +
                            "PRIMARY KEY(id))",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS recently_closed_tabs (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                            "url TEXT NOT NULL, isDesktopMode INTEGER NOT NULL, closedAt INTEGER NOT NULL)",
                    )
                }
            }

        internal val MIGRATION_5_6 =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS media_download_request_contexts (" +
                            "downloadId INTEGER NOT NULL, contextData TEXT NOT NULL, expiresAt INTEGER NOT NULL, " +
                            "createdAt INTEGER NOT NULL, PRIMARY KEY(downloadId), " +
                            "FOREIGN KEY(downloadId) REFERENCES downloads(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_media_download_request_contexts_expiresAt " +
                            "ON media_download_request_contexts(expiresAt)",
                    )
                }
            }

        internal val MIGRATION_4_5 =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE downloads ADD COLUMN manifestRepresentationId TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE downloads ADD COLUMN manifestAudioRepresentationId TEXT NOT NULL DEFAULT ''")
                }
            }

        internal val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE downloads ADD COLUMN isDesktopMode INTEGER NOT NULL DEFAULT 0",
                    )
                }
            }

        internal val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE downloads ADD COLUMN isIncognito INTEGER NOT NULL DEFAULT 0",
                    )
                }
            }

        /**
         * Every supported upgrade path in order. Kept public to the module so tests can apply
         * the same chain an installed app runs on launch.
         */
        internal val MIGRATION_9_10 =
            object : Migration(DATABASE_VERSION_9, DATABASE_VERSION_10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE downloads ADD COLUMN isLiveStream INTEGER NOT NULL DEFAULT 0")
                }
            }

        internal val MIGRATION_10_11 =
            object : Migration(DATABASE_VERSION_10, DATABASE_VERSION_11) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS tab_groups (" +
                            "id TEXT NOT NULL, title TEXT NOT NULL, colorHex TEXT NOT NULL, " +
                            "isCollapsed INTEGER NOT NULL DEFAULT 0, orderIndex INTEGER NOT NULL DEFAULT 0, " +
                            "createdAt INTEGER NOT NULL, PRIMARY KEY(id))",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS saved_credentials (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, origin TEXT NOT NULL, " +
                            "host TEXT NOT NULL, username TEXT NOT NULL, encryptedPassword TEXT NOT NULL, " +
                            "passwordIv TEXT NOT NULL, encryptedNote TEXT NOT NULL, noteIv TEXT NOT NULL, " +
                            "strengthScore INTEGER NOT NULL DEFAULT 0, useCount INTEGER NOT NULL DEFAULT 0, " +
                            "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_saved_credentials_host ON saved_credentials(host)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS reading_list (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, url TEXT NOT NULL, " +
                            "title TEXT NOT NULL, excerpt TEXT NOT NULL, isRead INTEGER NOT NULL DEFAULT 0, " +
                            "archivePath TEXT NOT NULL, addedAt INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS index_reading_list_url ON reading_list(url)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS site_policies (" +
                            "host TEXT NOT NULL, forceDesktopMode INTEGER, " +
                            "allowHttpDowngrade INTEGER NOT NULL DEFAULT 0, " +
                            "adsBlockedCount INTEGER NOT NULL DEFAULT 0, " +
                            "trackersBlockedCount INTEGER NOT NULL DEFAULT 0, " +
                            "updatedAt INTEGER NOT NULL, PRIMARY KEY(host))",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS filter_subscriptions (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                            "url TEXT NOT NULL, isEnabled INTEGER NOT NULL DEFAULT 1, " +
                            "ruleCount INTEGER NOT NULL DEFAULT 0, contentHash TEXT NOT NULL, " +
                            "lastUpdatedAt INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS index_filter_subscriptions_url " +
                            "ON filter_subscriptions(url)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS media_playlist_items (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                            "uri TEXT NOT NULL, mimeType TEXT NOT NULL, durationMs INTEGER NOT NULL DEFAULT 0, " +
                            "lastPositionMs INTEGER NOT NULL DEFAULT 0, orderIndex INTEGER NOT NULL DEFAULT 0, " +
                            "addedAt INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS index_media_playlist_items_uri " +
                            "ON media_playlist_items(uri)",
                    )
                }
            }

        internal val ALL_MIGRATIONS =
            arrayOf(
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
            )

        @Volatile
        private var dbInstance: BrowserDatabase? = null

        // Process-lifetime scope for one-shot seeding; SupervisorJob keeps a failure isolated.
        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun getInstance(context: Context): BrowserDatabase =
            dbInstance ?: synchronized(this) {
                dbInstance ?: buildDatabase(context).also { dbInstance = it }
            }

        /**
         * The seeding callback captures the instance it belongs to instead of re-entering
         * getInstance(): onCreate fires lazily on the first DAO access, always after this
         * builder has returned, but re-entering the singleton path from the callback kept a
         * latent double-checked-locking dependency that a future refactor could turn into a
         * deadlock on a different lock.
         */
        private fun buildDatabase(context: Context): BrowserDatabase {
            lateinit var instance: BrowserDatabase
            instance =
                Room
                    .databaseBuilder(
                        context.applicationContext,
                        BrowserDatabase::class.java,
                        "salvia_browser_db",
                    ).addMigrations(*ALL_MIGRATIONS)
                    // No destructive fallback: versions 2..9 all have explicit migrations
                    // and version 1 never shipped. A schema mismatch fails loudly instead of
                    // silently wiping user data.
                    .addCallback(
                        object : Callback() {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                super.onCreate(db)
                                seedScope.launch {
                                    instance.extensionDao().insertAllIgnore(ExtensionEngine.builtInExtensions())
                                    defaultSpeedDialBookmarks().forEach {
                                        instance.bookmarkDao().insert(it)
                                    }
                                }
                            }
                        },
                    ).build()
            return instance
        }

        private fun defaultSpeedDialBookmarks(): List<BookmarkEntity> =
            listOf(
                BookmarkEntity(
                    title = "Gmail",
                    url = "https://mail.google.com",
                    category = "Mail & Google",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "Google",
                    url = "https://www.google.com",
                    category = "Search",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "YouTube",
                    url = "https://m.youtube.com",
                    category = "Video",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "Aparat",
                    url = "https://www.aparat.com",
                    category = "Video",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "GitHub",
                    url = "https://github.com",
                    category = "Developer",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "Wikipedia",
                    url = "https://www.wikipedia.org",
                    category = "Encyclopedia",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "DuckDuckGo",
                    url = "https://duckduckgo.com",
                    category = "Privacy",
                    isPinnedSpeedDial = true,
                ),
                BookmarkEntity(
                    title = "MDN Docs",
                    url = "https://developer.mozilla.org",
                    category = "Developer",
                    isPinnedSpeedDial = true,
                ),
            )
    }
}

private const val DATABASE_VERSION_8 = 8
private const val DATABASE_VERSION_9 = 9
private const val DATABASE_VERSION_10 = 10
private const val DATABASE_VERSION_11 = 11
