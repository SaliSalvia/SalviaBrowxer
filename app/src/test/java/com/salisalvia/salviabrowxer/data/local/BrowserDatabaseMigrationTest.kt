package com.salisalvia.salviabrowxer.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs the exact migration objects the shipped app uses when it opens an existing install.
 *
 * Room's MigrationTestHelper cannot be used here: versions 1-5 were created with
 * `exportSchema = false`, so no historical schema JSON exists to build the old database from.
 * This test therefore constructs the v2 schema from the v2 entity shape (the current columns
 * minus the four columns added by migrations 2->3, 3->4 and 4->5) and then applies the real
 * migration chain, which is what actually protects user data on upgrade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrowserDatabaseMigrationTest {
    private lateinit var helper: SupportSQLiteOpenHelper
    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration =
            SupportSQLiteOpenHelper.Configuration
                .builder(context)
                // A null name keeps the database in memory: nothing touches the device disk.
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) = Unit

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                ).build()
        helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        db = helper.writableDatabase
        createVersion2Schema(db)
    }

    @After
    fun tearDown() {
        helper.close()
    }

    @Test
    fun `full chain upgrades v2 without losing rows`() {
        db.execSQL(
            "INSERT INTO downloads (id, fileName, url, audioUrl, sourcePageUrl, qualityLabel, mimeType, " +
                "totalBytes, downloadedBytes, speedBytesPerSec, status, localUri, systemDownloadId, " +
                "isHlsStream, isDashStream, supportsResume, createdAt) VALUES " +
                "(1, 'clip.mp4', 'https://cdn.example.com/clip.mp4', '', 'https://example.com', " +
                "'720p', 'video/mp4', 1048576, 2048, 128, 'PAUSED', '', -1, 0, 0, 1, 1700000000000)",
        )
        db.execSQL(
            "INSERT INTO bookmarks (title, url, category, isPinnedSpeedDial, createdAt) " +
                "VALUES ('Example', 'https://example.com', 'General', 1, 1700000000000)",
        )

        BrowserDatabase.ALL_MIGRATIONS.forEach { it.migrate(db) }

        val downloads = columns("downloads")
        assertTrue("isIncognito", "isIncognito" in downloads)
        assertTrue("isDesktopMode", "isDesktopMode" in downloads)
        assertTrue("manifestRepresentationId", "manifestRepresentationId" in downloads)
        assertTrue("manifestAudioRepresentationId", "manifestAudioRepresentationId" in downloads)
        assertTrue("isLiveStream", "isLiveStream" in downloads)
        assertTrue(tableExists("media_download_request_contexts"))
        assertTrue(indexExists("media_download_request_contexts", "index_media_download_request_contexts_expiresAt"))
        assertTrue(indexExists("bookmarks", "index_bookmarks_url"))
        assertTrue(indexExists("bookmarks", "index_bookmarks_parentId"))
        assertTrue(indexExists("history", "index_history_url"))
        assertTrue(indexExists("history", "index_history_visitedAt"))
        assertTrue("tab_groups", tableExists("tab_groups"))
        assertTrue("saved_credentials", tableExists("saved_credentials"))
        assertTrue("reading_list", tableExists("reading_list"))
        assertTrue("site_policies", tableExists("site_policies"))
        assertTrue("filter_subscriptions", tableExists("filter_subscriptions"))
        assertTrue("media_playlist_items", tableExists("media_playlist_items"))

        db
            .query(
                "SELECT fileName, status, downloadedBytes, totalBytes, isIncognito, isDesktopMode, " +
                    "manifestRepresentationId, manifestAudioRepresentationId, isLiveStream FROM downloads WHERE id = 1",
            ).use { cursor ->
                assertTrue("migrated row is still readable", cursor.moveToFirst())
                assertEquals("clip.mp4", cursor.getString(0))
                assertEquals("PAUSED", cursor.getString(1))
                assertEquals(2048L, cursor.getLong(2))
                assertEquals(1048576L, cursor.getLong(3))
                assertEquals("new boolean column defaults to 0", 0, cursor.getInt(4))
                assertEquals("new boolean column defaults to 0", 0, cursor.getInt(5))
                assertEquals("", cursor.getString(6))
                assertEquals("", cursor.getString(7))
                assertEquals("live recording flag defaults to off", 0, cursor.getInt(8))
            }

        db.query("SELECT title FROM bookmarks WHERE url = 'https://example.com'").use { cursor ->
            assertTrue("unrelated table survives", cursor.moveToFirst())
            assertEquals("Example", cursor.getString(0))
        }
    }

    @Test
    fun `each step adds exactly its own columns with safe defaults`() {
        BrowserDatabase.MIGRATION_2_3.migrate(db)
        assertTrue("isIncognito" in columns("downloads"))
        assertTrue("isDesktopMode" !in columns("downloads"))

        BrowserDatabase.MIGRATION_3_4.migrate(db)
        assertTrue("isDesktopMode" in columns("downloads"))
        assertEquals("0", defaultValue("downloads", "isDesktopMode"))

        BrowserDatabase.MIGRATION_4_5.migrate(db)
        assertEquals("''", defaultValue("downloads", "manifestRepresentationId"))
        assertEquals("''", defaultValue("downloads", "manifestAudioRepresentationId"))

        BrowserDatabase.MIGRATION_5_6.migrate(db)
        assertTrue(tableExists("media_download_request_contexts"))

        BrowserDatabase.MIGRATION_7_8.migrate(db)
        BrowserDatabase.MIGRATION_8_9.migrate(db)
        assertTrue("isLiveStream" !in columns("downloads"))

        BrowserDatabase.MIGRATION_9_10.migrate(db)
        assertTrue("isLiveStream" in columns("downloads"))
        assertEquals("0", defaultValue("downloads", "isLiveStream"))
    }

    @Test
    fun `migration 8_9 is idempotent and keeps rows intact`() {
        BrowserDatabase.ALL_MIGRATIONS.forEach { it.migrate(db) }
        db.execSQL(
            "INSERT INTO history (title, url, visitedAt) VALUES ('Keep', 'https://keep.example.com', 1700000000000)",
        )

        // A retried upgrade path must not fail: the migration uses IF NOT EXISTS, and a
        // second run must not lose the row written between the two attempts.
        BrowserDatabase.MIGRATION_8_9.migrate(db)

        assertTrue(indexExists("bookmarks", "index_bookmarks_url"))
        assertTrue(indexExists("bookmarks", "index_bookmarks_parentId"))
        assertTrue(indexExists("history", "index_history_url"))
        assertTrue(indexExists("history", "index_history_visitedAt"))
        db.query("SELECT COUNT(*) FROM history WHERE url = 'https://keep.example.com'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("rows survive a repeated 8->9 migration", 1, cursor.getInt(0))
        }
    }

    @Test
    fun `request context rows cascade with their download`() {
        BrowserDatabase.ALL_MIGRATIONS.forEach { it.migrate(db) }
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL(
            "INSERT INTO downloads (id, fileName, url, audioUrl, sourcePageUrl, qualityLabel, mimeType, " +
                "totalBytes, downloadedBytes, speedBytesPerSec, status, localUri, systemDownloadId, " +
                "isHlsStream, isDashStream, supportsResume, createdAt) VALUES " +
                "(7, 'a.mp4', 'https://cdn.example.com/a.mp4', '', 'https://example.com', '1080p', " +
                "'video/mp4', 10, 0, 0, 'QUEUED', '', -1, 0, 0, 0, 1700000000000)",
        )
        db.execSQL(
            "INSERT INTO media_download_request_contexts (downloadId, contextData, expiresAt, createdAt) " +
                "VALUES (7, '{}', 1700000000000, 1700000000000)",
        )

        db.execSQL("DELETE FROM downloads WHERE id = 7")

        db.query("SELECT COUNT(*) FROM media_download_request_contexts WHERE downloadId = 7").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("orphaned context must be removed", 0, cursor.getInt(0))
        }
    }

    // --- helpers -------------------------------------------------------------

    private fun columns(table: String): Set<String> {
        val names = mutableSetOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            while (cursor.moveToNext()) names += cursor.getString(1)
        }
        return names
    }

    private fun defaultValue(
        table: String,
        column: String,
    ): String? {
        db.query("PRAGMA table_info($table)").use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == column) return cursor.getString(4)
            }
        }
        return null
    }

    private fun tableExists(table: String): Boolean =
        db
            .query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table))
            .use { it.moveToFirst() }

    private fun indexExists(
        table: String,
        index: String,
    ): Boolean {
        db.query("PRAGMA index_list($table)").use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == index) return true
            }
        }
        return false
    }

    /**
     * v2 `downloads` shape: the current entity minus isIncognito (2->3), isDesktopMode (3->4),
     * manifestRepresentationId and manifestAudioRepresentationId (4->5).
     */
    private fun createVersion2Schema(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS bookmarks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "title TEXT NOT NULL, url TEXT NOT NULL, category TEXT NOT NULL, " +
                "isPinnedSpeedDial INTEGER NOT NULL, createdAt INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "title TEXT NOT NULL, url TEXT NOT NULL, visitedAt INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS extensions (id TEXT NOT NULL, name TEXT NOT NULL, " +
                "version TEXT NOT NULL, author TEXT NOT NULL, description TEXT NOT NULL, " +
                "iconKey TEXT NOT NULL, matchPattern TEXT NOT NULL, runAt TEXT NOT NULL, " +
                "permissions TEXT NOT NULL, jsCode TEXT NOT NULL, cssCode TEXT NOT NULL, " +
                "isInstalled INTEGER NOT NULL, isEnabled INTEGER NOT NULL, isBuiltIn INTEGER NOT NULL, " +
                "updatedAt INTEGER NOT NULL, PRIMARY KEY(id))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS adblock_rules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "pattern TEXT NOT NULL, isWhitelist INTEGER NOT NULL, isEnabled INTEGER NOT NULL, " +
                "createdAt INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS downloads (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "fileName TEXT NOT NULL, url TEXT NOT NULL, audioUrl TEXT NOT NULL, " +
                "sourcePageUrl TEXT NOT NULL, qualityLabel TEXT NOT NULL, mimeType TEXT NOT NULL, " +
                "totalBytes INTEGER NOT NULL, downloadedBytes INTEGER NOT NULL, " +
                "speedBytesPerSec INTEGER NOT NULL, status TEXT NOT NULL, localUri TEXT NOT NULL, " +
                "systemDownloadId INTEGER NOT NULL, isHlsStream INTEGER NOT NULL, " +
                "isDashStream INTEGER NOT NULL, supportsResume INTEGER NOT NULL, createdAt INTEGER NOT NULL)",
        )
        assertNotNull("v2 schema must be writable", db)
    }
}
