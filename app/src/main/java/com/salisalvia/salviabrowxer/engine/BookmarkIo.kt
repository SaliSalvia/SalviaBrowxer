package com.salisalvia.salviabrowxer.engine

/**
 * A bookmark or bookmark folder in the import/export tree (Wave 5).
 *
 * [url] is empty for folders; folders carry their contents in [children].
 */
data class BookmarkNode(
    val title: String,
    val url: String = "",
    val isFolder: Boolean = false,
    val children: List<BookmarkNode> = emptyList(),
    val createdAt: Long = 0L,
)

/**
 * A flat bookmark row as stored by the app, used to rebuild an export tree.
 *
 * Kept separate from the Room entity so [BookmarkIo] stays free of Android and database types.
 */
data class FlatBookmark(
    val id: Long,
    val title: String,
    val url: String,
    val isFolder: Boolean = false,
    val parentId: Long? = null,
    val createdAt: Long = 0L,
)

/**
 * Bookmark import/export in the two interchange formats browsers agree on (Wave 5):
 *  - Netscape bookmark HTML (`<!DOCTYPE NETSCAPE-Bookmark-file-1>`), understood by Firefox,
 *    Chrome, Safari and Edge.
 *  - A plain JSON document owned by this app, used for lossless round-trips.
 *
 * Pure Kotlin: no Android or org.json dependency, so it is fully unit-testable.
 */
object BookmarkIo {
    private const val JSON_VERSION = 1

    /**
     * Rebuilds the folder tree from flat rows. Unknown parents and self-parented rows fall back
     * to the root so a broken import can never loop forever or drop a bookmark silently.
     */
    fun buildTree(items: List<FlatBookmark>): List<BookmarkNode> {
        val knownIds = items.mapTo(HashSet()) { it.id }
        // Effective parent of each row: unknown parents and self-parents fall back to the root.
        val parentOf =
            items
                .associate { item ->
                    val parent = item.parentId
                    item.id to if (parent != null && parent in knownIds && parent != item.id) parent else null
                }.toMutableMap()
        // Break longer cycles (A -> B -> A) at the row where the loop closes, so every bookmark
        // still reaches the exported tree exactly once instead of vanishing from the export.
        for (item in items) {
            val seen = HashSet<Long>()
            seen.add(item.id)
            var current = parentOf[item.id]
            while (current != null) {
                if (!seen.add(current)) {
                    parentOf[item.id] = null
                    break
                }
                current = parentOf[current]
            }
        }
        val byParent = items.groupBy { item -> parentOf[item.id] }

        fun childrenOf(parentId: Long?): List<BookmarkNode> =
            byParent[parentId].orEmpty().map { item ->
                if (item.isFolder) {
                    BookmarkNode(
                        title = item.title,
                        isFolder = true,
                        children = childrenOf(item.id),
                        createdAt = item.createdAt,
                    )
                } else {
                    BookmarkNode(title = item.title, url = item.url, createdAt = item.createdAt)
                }
            }

        return childrenOf(null).filter { it.isFolder || it.url.isNotBlank() }
    }

    /** Number of real bookmarks (folders excluded) in an imported/exported tree. */
    fun countBookmarks(nodes: List<BookmarkNode>): Int =
        nodes.sumOf { node ->
            if (node.isFolder) {
                countBookmarks(node.children)
            } else if (node.url.isBlank()) {
                0
            } else {
                1
            }
        }

    // --- Netscape HTML -----------------------------------------------------

    fun exportNetscape(
        nodes: List<BookmarkNode>,
        title: String = "Bookmarks",
        now: Long = System.currentTimeMillis() / 1000L,
    ): String =
        buildString {
            appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
            appendLine("<!-- This is an automatically generated file. It will be read and overwritten. -->")
            appendLine("""<META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">""")
            appendLine("<TITLE>${escapeHtml(title)}</TITLE>")
            appendLine("<H1>${escapeHtml(title)}</H1>")
            appendLine("<DL><p>")
            appendNetscapeNodes(nodes, depth = 1, fallbackDate = now)
            appendLine("</DL><p>")
        }

    private fun StringBuilder.appendNetscapeNodes(
        nodes: List<BookmarkNode>,
        depth: Int,
        fallbackDate: Long,
    ) {
        val indent = "    ".repeat(depth)
        for (node in nodes) {
            val date = if (node.createdAt > 0L) node.createdAt / 1000L else fallbackDate
            if (node.isFolder) {
                appendLine("$indent<DT><H3 ADD_DATE=\"$date\">${escapeHtml(node.title)}</H3>")
                appendLine("$indent<DL><p>")
                appendNetscapeNodes(node.children, depth + 1, fallbackDate)
                appendLine("$indent</DL><p>")
            } else if (node.url.isNotBlank()) {
                appendLine("$indent<DT><A HREF=\"${escapeHtml(node.url)}\" ADD_DATE=\"$date\">${escapeHtml(node.title)}</A>")
            }
        }
    }

    fun parseNetscape(html: String): List<BookmarkNode> {
        val root = mutableListOf<BookmarkNode>()
        val listStack = ArrayDeque<MutableList<BookmarkNode>>()
        val folderStack = ArrayDeque<Pair<String, Long>?>()
        listStack.addLast(root)

        var pendingFolder: Pair<String, Long>? = null

        for (rawLine in html.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("<DT><H3", ignoreCase = true) -> {
                    pendingFolder = folderTitle(line) to attributeLong(line, "ADD_DATE")
                }

                line.startsWith("<DL", ignoreCase = true) -> {
                    listStack.addLast(mutableListOf())
                    folderStack.addLast(pendingFolder)
                    pendingFolder = null
                }

                line.startsWith("</DL", ignoreCase = true) -> {
                    if (listStack.size > 1) {
                        val children = listStack.removeLast()
                        val folder = folderStack.removeLast()
                        if (folder != null) {
                            listStack.last().add(
                                BookmarkNode(
                                    title = folder.first,
                                    isFolder = true,
                                    children = children,
                                    createdAt = folder.second,
                                ),
                            )
                        } else {
                            // A DL without a folder header: hoist its entries into the parent.
                            listStack.last().addAll(children)
                        }
                    }
                }

                line.startsWith("<DT><A", ignoreCase = true) -> {
                    val href = attribute(line, "HREF")
                    if (!href.isNullOrBlank()) {
                        listStack.last().add(
                            BookmarkNode(
                                title = linkTitle(line).ifBlank { href },
                                url = unescapeHtml(href),
                                createdAt = attributeLong(line, "ADD_DATE"),
                            ),
                        )
                    }
                }
            }
        }
        return root
    }

    private fun folderTitle(line: String): String {
        val start = line.indexOf('>', line.indexOf("<H3", ignoreCase = true).coerceAtLeast(0))
        if (start < 0) return ""
        val end = line.indexOf("</H3>", start, ignoreCase = true)
        if (end < 0) return ""
        return unescapeHtml(line.substring(start + 1, end))
    }

    private fun linkTitle(line: String): String {
        val start = line.indexOf('>', line.indexOf("<A", ignoreCase = true).coerceAtLeast(0))
        if (start < 0) return ""
        val end = line.indexOf("</A>", start, ignoreCase = true)
        if (end < 0) return ""
        return unescapeHtml(line.substring(start + 1, end))
    }

    private fun attribute(
        line: String,
        name: String,
    ): String? {
        val marker = "$name=\""
        val index = line.indexOf(marker, ignoreCase = true)
        if (index < 0) return null
        val valueStart = index + marker.length
        val valueEnd = line.indexOf('"', valueStart)
        if (valueEnd < 0) return null
        return line.substring(valueStart, valueEnd)
    }

    private fun attributeLong(
        line: String,
        name: String,
    ): Long = attribute(line, name)?.toLongOrNull() ?: 0L

    // --- JSON --------------------------------------------------------------

    fun exportJson(
        nodes: List<BookmarkNode>,
        exportedAt: Long = System.currentTimeMillis(),
    ): String =
        buildString {
            append("{\"version\":").append(JSON_VERSION)
            append(",\"exportedAt\":").append(exportedAt)
            append(",\"bookmarks\":")
            appendJsonNodes(nodes)
            append('}')
        }

    private fun StringBuilder.appendJsonNodes(nodes: List<BookmarkNode>) {
        append('[')
        nodes.forEachIndexed { index, node ->
            if (index > 0) append(',')
            append('{')
            append("\"title\":").append(jsonString(node.title))
            append(",\"url\":").append(jsonString(node.url))
            append(",\"isFolder\":").append(node.isFolder)
            append(",\"createdAt\":").append(node.createdAt)
            append(",\"children\":")
            appendJsonNodes(node.children)
            append('}')
        }
        append(']')
    }

    /** Parses a JSON export produced by [exportJson]. Returns an empty list on malformed input. */
    fun parseJson(json: String): List<BookmarkNode> {
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() ?: return emptyList()
        val root = parsed as? Map<*, *> ?: return emptyList()
        val bookmarks = root["bookmarks"] as? List<*> ?: return emptyList()
        return bookmarks.mapNotNull { toNode(it) }
    }

    private fun toNode(value: Any?): BookmarkNode? {
        val map = value as? Map<*, *> ?: return null
        val title = (map["title"] as? String).orEmpty()
        val url = (map["url"] as? String).orEmpty()
        val isFolder = map["isFolder"] as? Boolean ?: false
        val createdAt = (map["createdAt"] as? Number)?.toLong() ?: 0L
        val children = (map["children"] as? List<*>).orEmpty().mapNotNull { toNode(it) }
        if (url.isBlank() && !isFolder) return null
        return BookmarkNode(title = title, url = url, isFolder = isFolder, children = children, createdAt = createdAt)
    }

    // --- Escaping ----------------------------------------------------------

    fun escapeHtml(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }

    fun unescapeHtml(value: String): String {
        if (!value.contains('&')) return value
        return value
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
    }

    private fun jsonString(value: String): String =
        buildString(value.length + 2) {
            append('"')
            for (ch in value) {
                when (ch) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) append(String.format(java.util.Locale.ROOT, "\\u%04x", ch.code)) else append(ch)
                }
            }
            append('"')
        }

    /** Minimal JSON reader: objects, arrays, strings, numbers, booleans and null. */
    private object MiniJson {
        fun parse(text: String): Any? {
            val reader = Reader(text)
            val value = reader.readValue()
            reader.skipWhitespace()
            return value
        }

        private class Reader(
            private val text: String,
        ) {
            private var position = 0

            fun skipWhitespace() {
                while (position < text.length && text[position].isWhitespace()) position++
            }

            fun readValue(): Any? {
                skipWhitespace()
                if (position >= text.length) throw IllegalArgumentException("Unexpected end of JSON")
                return when (val ch = text[position]) {
                    '{' -> readObject()
                    '[' -> readArray()
                    '"' -> readString()
                    't' -> readLiteral("true", true)
                    'f' -> readLiteral("false", false)
                    'n' -> readLiteral("null", null)
                    else -> if (ch == '-' || ch.isDigit()) readNumber() else throw IllegalArgumentException("Unexpected '$ch'")
                }
            }

            private fun readObject(): Map<String, Any?> {
                expect('{')
                val result = LinkedHashMap<String, Any?>()
                skipWhitespace()
                if (peek() == '}') {
                    position++
                    return result
                }
                while (true) {
                    skipWhitespace()
                    val key = readString()
                    skipWhitespace()
                    expect(':')
                    result[key] = readValue()
                    skipWhitespace()
                    when (peek()) {
                        ',' -> {
                            position++
                        }

                        '}' -> {
                            position++
                            return result
                        }

                        else -> {
                            throw IllegalArgumentException("Expected ',' or '}' at $position")
                        }
                    }
                }
            }

            private fun readArray(): List<Any?> {
                expect('[')
                val result = mutableListOf<Any?>()
                skipWhitespace()
                if (peek() == ']') {
                    position++
                    return result
                }
                while (true) {
                    result.add(readValue())
                    skipWhitespace()
                    when (peek()) {
                        ',' -> {
                            position++
                        }

                        ']' -> {
                            position++
                            return result
                        }

                        else -> {
                            throw IllegalArgumentException("Expected ',' or ']' at $position")
                        }
                    }
                }
            }

            private fun readString(): String {
                expect('"')
                val builder = StringBuilder()
                while (position < text.length) {
                    val ch = text[position++]
                    when (ch) {
                        '"' -> {
                            return builder.toString()
                        }

                        '\\' -> {
                            if (position >= text.length) break
                            when (val escaped = text[position++]) {
                                '"' -> {
                                    builder.append('"')
                                }

                                '\\' -> {
                                    builder.append('\\')
                                }

                                '/' -> {
                                    builder.append('/')
                                }

                                'b' -> {
                                    builder.append('\b')
                                }

                                'f' -> {
                                    builder.append('\u000C')
                                }

                                'n' -> {
                                    builder.append('\n')
                                }

                                'r' -> {
                                    builder.append('\r')
                                }

                                't' -> {
                                    builder.append('\t')
                                }

                                'u' -> {
                                    if (position + 4 > text.length) throw IllegalArgumentException("Truncated \\u escape")
                                    builder.append(text.substring(position, position + 4).toInt(16).toChar())
                                    position += 4
                                }

                                else -> {
                                    throw IllegalArgumentException("Bad escape '\\$escaped'")
                                }
                            }
                        }

                        else -> {
                            builder.append(ch)
                        }
                    }
                }
                throw IllegalArgumentException("Unterminated string")
            }

            private fun readNumber(): Double {
                val start = position
                if (peek() == '-') position++
                while (position < text.length && (text[position].isDigit() || text[position] in ".eE+-")) position++
                return text.substring(start, position).toDoubleOrNull()
                    ?: throw IllegalArgumentException("Bad number at $start")
            }

            private fun readLiteral(
                literal: String,
                value: Any?,
            ): Any? {
                if (!text.startsWith(literal, position)) throw IllegalArgumentException("Expected $literal at $position")
                position += literal.length
                return value
            }

            private fun peek(): Char = if (position < text.length) text[position] else '\u0000'

            private fun expect(ch: Char) {
                skipWhitespace()
                if (peek() != ch) throw IllegalArgumentException("Expected '$ch' at $position")
                position++
            }
        }
    }
}
