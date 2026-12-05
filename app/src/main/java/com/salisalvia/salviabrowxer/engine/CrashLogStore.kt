package com.salisalvia.salviabrowxer.engine

import java.io.File

/**
 * Local-only crash record (Wave 4).
 *
 * The browser never uploads crash data: an entry is a plain text file inside the app's private
 * `filesDir`, capped in size and rotation so a crash loop can never fill the disk. The user can
 * read or delete them from the app's storage; nothing leaves the device.
 *
 * Uses only `java.io` so it is unit-testable on the JVM without Robolectric.
 */
object CrashLogStore {
    const val MAX_ENTRIES = 5
    const val FILE_PREFIX = "crash-"
    private const val FILE_SUFFIX = ".txt"
    private const val MAX_STACK_CHARS = 12_000

    fun entryFileName(at: Long): String = "$FILE_PREFIX$at$FILE_SUFFIX"

    /** The text written for one crash. Stack trace is bounded so one entry stays readable. */
    fun format(
        threadName: String,
        throwable: Throwable,
        at: Long = System.currentTimeMillis(),
    ): String {
        val header = "# SalviaBrowxer crash · $at · thread=$threadName · ${throwable.javaClass.name}"
        val message = throwable.message?.take(1_000).orEmpty()
        val stack = throwable.stackTraceToString().take(MAX_STACK_CHARS)
        return buildString {
            appendLine(header)
            if (message.isNotEmpty()) appendLine("message: $message")
            // Chained causes explain most WebView crashes, so include them explicitly.
            var cause = throwable.cause
            var depth = 0
            while (cause != null && depth < 3) {
                appendLine("cause[$depth]: ${cause.javaClass.name}: ${cause.message.orEmpty().take(500)}")
                cause = cause.cause
                depth++
            }
            appendLine()
            appendLine(stack)
        }
    }

    /**
     * Writes [throwable] into [directory] and rotates old entries. Returns the written file, or
     * null when the write failed (a crash logger must never throw and hide the original crash).
     */
    fun write(
        directory: File,
        threadName: String,
        throwable: Throwable,
        at: Long = System.currentTimeMillis(),
    ): File? =
        runCatching {
            directory.mkdirs()
            val target = File(directory, entryFileName(at))
            target.writeText(format(threadName, throwable, at))
            prune(directory)
            target
        }.getOrNull()

    /** Deletes all but the newest [keep] entries. Returns the files that were removed. */
    fun prune(
        directory: File,
        keep: Int = MAX_ENTRIES,
    ): List<File> {
        val entries =
            directory
                .listFiles { file -> file.isFile && file.name.startsWith(FILE_PREFIX) }
                ?.sortedByDescending { it.name }
                .orEmpty()
        if (entries.size <= keep.coerceAtLeast(0)) return emptyList()
        return entries.drop(keep).mapNotNull { file -> if (file.delete()) file else null }
    }
}
