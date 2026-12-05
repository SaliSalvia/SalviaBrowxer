package com.salisalvia.salviabrowxer.ui

/**
 * Per-tab ring buffers backing the DevTools Console and Network panes.
 *
 * Extracted from `BrowserViewModel`: the buffers were three separate `ConcurrentHashMap` fields
 * whose trimming rules (console 200 entries, newest last; network 120 entries, newest first)
 * were inline and untested. Keeping them here makes the retention rules explicit, keeps a single
 * lock instead of one monitor per deque, and lets a tab's buffers be dropped as one operation.
 *
 * Not thread-safe by design of the caller? No — every method may be called from the UI thread,
 * IO threads and the WebView callback threads, so all access is serialised on [lock].
 */
internal class DevToolsLogStore(
    private val consoleCapacity: Int = CONSOLE_CAPACITY,
    private val networkCapacity: Int = NETWORK_CAPACITY,
) {
    private val lock = Any()
    private val consoleBuffers = HashMap<String, ArrayDeque<ConsoleLogEntry>>()
    private val networkBuffers = HashMap<String, ArrayDeque<NetworkRequestEntry>>()

    init {
        require(consoleCapacity > 0) { "consoleCapacity must be positive" }
        require(networkCapacity > 0) { "networkCapacity must be positive" }
    }

    /** Appends a console line; the oldest line is dropped once the buffer is full. */
    fun addConsole(
        tabId: String,
        entry: ConsoleLogEntry,
    ) {
        synchronized(lock) {
            val buffer = consoleBuffers.getOrPut(tabId) { ArrayDeque() }
            buffer.addLast(entry)
            while (buffer.size > consoleCapacity) buffer.removeFirst()
        }
    }

    /** Prepends a network request; the DevTools network pane shows newest requests first. */
    fun addNetwork(
        tabId: String,
        entry: NetworkRequestEntry,
    ) {
        synchronized(lock) {
            val buffer = networkBuffers.getOrPut(tabId) { ArrayDeque() }
            buffer.addFirst(entry)
            while (buffer.size > networkCapacity) buffer.removeLast()
        }
    }

    fun consoleSnapshot(tabId: String): List<ConsoleLogEntry> =
        synchronized(lock) {
            consoleBuffers[tabId]?.toList().orEmpty()
        }

    fun networkSnapshot(tabId: String): List<NetworkRequestEntry> =
        synchronized(lock) {
            networkBuffers[tabId]?.toList().orEmpty()
        }

    fun clearConsole(tabId: String) {
        synchronized(lock) { consoleBuffers[tabId]?.clear() }
    }

    fun clearNetwork(tabId: String) {
        synchronized(lock) { networkBuffers[tabId]?.clear() }
    }

    /** Drops everything held for a closed tab, in both panes. */
    fun forgetTab(tabId: String) {
        synchronized(lock) {
            consoleBuffers.remove(tabId)
            networkBuffers.remove(tabId)
        }
    }

    fun clear() {
        synchronized(lock) {
            consoleBuffers.clear()
            networkBuffers.clear()
        }
    }

    companion object {
        const val CONSOLE_CAPACITY = 200
        const val NETWORK_CAPACITY = 120
    }
}
