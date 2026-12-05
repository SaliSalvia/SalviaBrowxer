package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashLogStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `format includes type, message, thread and cause`() {
        val throwable = IllegalStateException("boom", RuntimeException("root cause"))
        val text = CrashLogStore.format("main", throwable, at = 1_700_000_000_000L)
        assertTrue(text.contains("java.lang.IllegalStateException"))
        assertTrue(text.contains("message: boom"))
        assertTrue(text.contains("thread=main"))
        assertTrue(text.contains("cause[0]: java.lang.RuntimeException: root cause"))
    }

    @Test
    fun `write creates the directory and keeps the newest entries only`() {
        val directory = temporaryFolder.newFolder("crash-logs")
        for (index in 0 until CrashLogStore.MAX_ENTRIES + 3) {
            CrashLogStore.write(directory, "worker-$index", RuntimeException("crash-$index"), at = 1_000L + index)
        }
        val files = directory.listFiles()!!.sortedByDescending { it.name }
        assertEquals(CrashLogStore.MAX_ENTRIES, files.size)
        assertTrue(files.first().readText().contains("crash-${CrashLogStore.MAX_ENTRIES + 2}"))
    }

    @Test
    fun `write returns null instead of throwing when the log directory cannot be created`() {
        // A regular file where a directory is expected makes mkdirs fail on every platform.
        val blocker = temporaryFolder.newFile("blocker")
        assertEquals(null, CrashLogStore.write(blocker, "main", RuntimeException("x")))
    }

    @Test
    fun `prune reports the files it removed`() {
        val directory = temporaryFolder.newFolder("prune")
        for (index in 0 until 3) {
            CrashLogStore.write(directory, "main", RuntimeException("e$index"), at = 10L + index)
        }
        val removed = CrashLogStore.prune(directory, keep = 1)
        assertEquals(2, removed.size)
        assertEquals(1, directory.listFiles()!!.size)
        assertNotNull(removed.first())
    }
}
