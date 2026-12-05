package com.salisalvia.salviabrowxer.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Characterization test for the protected history bounds (CORE-DATA-02):
 * the table never grows without limit and the list is always newest first.
 *
 * This exercises the exact DAO queries the app runs, on an in-memory database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HistoryRetentionCharacterizationTest {
    private lateinit var database: BrowserDatabase
    private lateinit var historyDao: HistoryDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, BrowserDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        historyDao = database.historyDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `trim keeps only the newest 300 entries`() =
        runTest {
            repeat(305) { index ->
                historyDao.insert(
                    HistoryEntity(title = "page-$index", url = "https://example.com/$index", visitedAt = index.toLong()),
                )
            }

            historyDao.trimTo(300)
            val recent = historyDao.getRecentHistory().first()

            assertEquals(300, recent.size)
            assertEquals("page-304", recent.first().title)
            assertEquals("page-5", recent.last().title)
        }

    @Test
    fun `recent history is ordered newest first`() =
        runTest {
            historyDao.insert(HistoryEntity(title = "old", url = "https://example.com/old", visitedAt = 1_000))
            historyDao.insert(HistoryEntity(title = "new", url = "https://example.com/new", visitedAt = 9_000))

            val recent = historyDao.getRecentHistory().first()

            assertEquals(listOf("new", "old"), recent.map { it.title })
            assertTrue(recent.all { it.url.startsWith("https://example.com/") })
        }
}
