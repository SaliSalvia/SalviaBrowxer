package com.salisalvia.salviabrowxer.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The DevTools panes are backed by bounded ring buffers; these tests pin the retention rules that
 * used to be inline in BrowserViewModel (console keeps the newest 200 in arrival order, network
 * keeps the newest 120 with newest first) plus the per-tab cleanup performed when a tab closes.
 */
class DevToolsLogStoreTest {
    private fun console(
        store: DevToolsLogStore,
        tabId: String,
        message: String,
    ) {
        store.addConsole(tabId, ConsoleLogEntry(level = "LOG", message = message))
    }

    private fun network(
        store: DevToolsLogStore,
        tabId: String,
        url: String,
    ) {
        store.addNetwork(tabId, NetworkRequestEntry(method = "GET", url = url, resourceType = "DOC"))
    }

    @Test
    fun `console keeps arrival order`() {
        val store = DevToolsLogStore()
        console(store, "t", "first")
        console(store, "t", "second")
        console(store, "t", "third")

        assertEquals(
            listOf("first", "second", "third"),
            store.consoleSnapshot("t").map { it.message },
        )
    }

    @Test
    fun `console drops the oldest entries past capacity`() {
        val store = DevToolsLogStore(consoleCapacity = 3)
        repeat(5) { index -> console(store, "t", "m$index") }

        assertEquals(listOf("m2", "m3", "m4"), store.consoleSnapshot("t").map { it.message })
    }

    @Test
    fun `network shows newest first and drops the oldest`() {
        val store = DevToolsLogStore(networkCapacity = 3)
        repeat(5) { index -> network(store, "t", "https://example.com/$index") }

        assertEquals(
            listOf(
                "https://example.com/4",
                "https://example.com/3",
                "https://example.com/2",
            ),
            store.networkSnapshot("t").map { it.url },
        )
    }

    @Test
    fun `buffers are isolated per tab`() {
        val store = DevToolsLogStore()
        console(store, "a", "from-a")
        console(store, "b", "from-b")
        network(store, "a", "https://a.example/")
        network(store, "b", "https://b.example/")

        assertEquals(listOf("from-a"), store.consoleSnapshot("a").map { it.message })
        assertEquals(listOf("from-b"), store.consoleSnapshot("b").map { it.message })
        assertEquals(listOf("https://a.example/"), store.networkSnapshot("a").map { it.url })
        assertEquals(listOf("https://b.example/"), store.networkSnapshot("b").map { it.url })
    }

    @Test
    fun `snapshots are copies and cannot mutate the store`() {
        val store = DevToolsLogStore()
        console(store, "t", "kept")
        val snapshot = store.consoleSnapshot("t").toMutableList()
        snapshot.clear()

        assertEquals(listOf("kept"), store.consoleSnapshot("t").map { it.message })
    }

    @Test
    fun `clearing one pane leaves the other intact`() {
        val store = DevToolsLogStore()
        console(store, "t", "line")
        network(store, "t", "https://example.com/")

        store.clearConsole("t")
        assertTrue(store.consoleSnapshot("t").isEmpty())
        assertEquals(1, store.networkSnapshot("t").size)

        store.clearNetwork("t")
        assertTrue(store.networkSnapshot("t").isEmpty())
    }

    @Test
    fun `closing a tab drops both panes for that tab only`() {
        val store = DevToolsLogStore()
        console(store, "closed", "gone")
        network(store, "closed", "https://gone.example/")
        console(store, "open", "kept")

        store.forgetTab("closed")

        assertTrue(store.consoleSnapshot("closed").isEmpty())
        assertTrue(store.networkSnapshot("closed").isEmpty())
        assertEquals(listOf("kept"), store.consoleSnapshot("open").map { it.message })
    }

    @Test
    fun `clear drops every tab`() {
        val store = DevToolsLogStore()
        console(store, "a", "x")
        network(store, "b", "https://example.com/")

        store.clear()

        assertTrue(store.consoleSnapshot("a").isEmpty())
        assertTrue(store.networkSnapshot("b").isEmpty())
    }

    @Test
    fun `concurrent writers cannot exceed capacity or corrupt the buffer`() {
        val store = DevToolsLogStore(consoleCapacity = 50, networkCapacity = 50)
        val threads = 4
        val perThread = 100
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        try {
            repeat(threads) { threadIndex ->
                pool.execute {
                    start.await()
                    repeat(perThread) { index ->
                        console(store, "t", "t$threadIndex-$index")
                        network(store, "t", "https://example.com/$threadIndex/$index")
                    }
                }
            }
            start.countDown()
            pool.shutdown()
            assertTrue("workers did not finish", pool.awaitTermination(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }

        val console = store.consoleSnapshot("t")
        val network = store.networkSnapshot("t")
        assertEquals(50, console.size)
        assertEquals(50, network.size)
        assertEquals(50, console.map { it.id }.toSet().size)
        assertEquals(50, network.map { it.id }.toSet().size)
    }
}
