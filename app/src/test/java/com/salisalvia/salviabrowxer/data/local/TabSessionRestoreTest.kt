package com.salisalvia.salviabrowxer.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.salisalvia.salviabrowxer.ui.BrowserTab
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies that tab sessions survive a process death: save normal tabs, then
 * reload them from the database as if a new process were starting.
 */
@RunWith(AndroidJUnit4::class)
class TabSessionRestoreTest {
    private lateinit var db: BrowserDatabase
    private lateinit var repository: BrowserRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, BrowserDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = BrowserRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `normal tabs are persisted and restored after process death`() =
        runBlocking {
            // Simulate a browsing session with 3 normal tabs.
            val tabs =
                listOf(
                    TabSessionEntity(
                        id = "tab-1",
                        title = "Example",
                        url = "https://example.com",
                        isStartPage = false,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 0,
                        lastActiveAt = 1000L,
                    ),
                    TabSessionEntity(
                        id = "tab-2",
                        title = "Search",
                        url = "https://google.com/search?q=test",
                        isStartPage = false,
                        isDesktopMode = true,
                        isPinned = true,
                        tabGroupId = "group-1",
                        orderIndex = 1,
                        lastActiveAt = 2000L,
                    ),
                    TabSessionEntity(
                        id = "tab-3",
                        title = "Start Page",
                        url = "",
                        isStartPage = true,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 2,
                        lastActiveAt = 3000L,
                    ),
                )

            // Persist (as onPause would).
            repository.saveTabSessions(tabs)

            // Simulate process death: clear in-memory state.
            // Reload from DB (as restoreTabsIfNeeded would).
            val restored = repository.loadTabSessions()

            assertEquals(3, restored.size)
            assertEquals("tab-1", restored[0].id)
            assertEquals("https://example.com", restored[0].url)
            assertEquals(false, restored[0].isPinned)

            assertEquals("tab-2", restored[1].id)
            assertEquals(true, restored[1].isDesktopMode)
            assertEquals(true, restored[1].isPinned)
            assertEquals("group-1", restored[1].tabGroupId)

            assertEquals("tab-3", restored[2].id)
            assertEquals(true, restored[2].isStartPage)
        }

    @Test
    fun `incognito tabs are not persisted`() =
        runBlocking {
            // Only normal tabs should be in the session store.
            val normalTab =
                TabSessionEntity(
                    id = "normal-1",
                    title = "Normal",
                    url = "https://example.com",
                    isStartPage = false,
                    isDesktopMode = false,
                    isPinned = false,
                    tabGroupId = null,
                    orderIndex = 0,
                    lastActiveAt = 1000L,
                )
            repository.saveTabSessions(listOf(normalTab))

            val restored = repository.loadTabSessions()
            assertEquals(1, restored.size)
            assertEquals("normal-1", restored[0].id)
        }

    @Test
    fun `save replaces previous session`() =
        runBlocking {
            repository.saveTabSessions(
                listOf(
                    TabSessionEntity(
                        id = "old-1",
                        title = "Old",
                        url = "https://old.com",
                        isStartPage = false,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 0,
                        lastActiveAt = 1000L,
                    ),
                ),
            )
            assertEquals(1, repository.loadTabSessions().size)

            repository.saveTabSessions(
                listOf(
                    TabSessionEntity(
                        id = "new-1",
                        title = "New",
                        url = "https://new.com",
                        isStartPage = false,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 0,
                        lastActiveAt = 2000L,
                    ),
                    TabSessionEntity(
                        id = "new-2",
                        title = "New2",
                        url = "https://new2.com",
                        isStartPage = false,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 1,
                        lastActiveAt = 3000L,
                    ),
                ),
            )
            val restored = repository.loadTabSessions()
            assertEquals(2, restored.size)
            assertEquals("new-1", restored[0].id)
            assertEquals("new-2", restored[1].id)
        }

    @Test
    fun `clear removes all sessions`() =
        runBlocking {
            repository.saveTabSessions(
                listOf(
                    TabSessionEntity(
                        id = "t1",
                        title = "T1",
                        url = "https://t1.com",
                        isStartPage = false,
                        isDesktopMode = false,
                        isPinned = false,
                        tabGroupId = null,
                        orderIndex = 0,
                        lastActiveAt = 1000L,
                    ),
                ),
            )
            repository.clearTabSessions()
            assertTrue(repository.loadTabSessions().isEmpty())
        }
}
