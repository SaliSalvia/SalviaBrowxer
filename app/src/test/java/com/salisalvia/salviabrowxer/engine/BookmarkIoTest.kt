package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkIoTest {
    private val sampleTree =
        listOf(
            BookmarkNode(
                title = "Dev",
                isFolder = true,
                createdAt = 1_700_000_000_000L,
                children =
                    listOf(
                        BookmarkNode(title = "Kotlin & JVM", url = "https://kotlinlang.org/?a=1&b=2", createdAt = 1_700_000_001_000L),
                    ),
            ),
            BookmarkNode(title = "Example", url = "https://example.com", createdAt = 1_700_000_002_000L),
        )

    @Test
    fun `netscape export contains the doctype, folder and links`() {
        val html = BookmarkIo.exportNetscape(sampleTree)
        assertTrue(html.startsWith("<!DOCTYPE NETSCAPE-Bookmark-file-1>"))
        assertTrue(html.contains("<DT><H3 ADD_DATE=\"1700000000\">Dev</H3>"))
        assertTrue(html.contains("HREF=\"https://example.com\""))
        assertTrue(html.contains("Kotlin &amp; JVM"))
    }

    @Test
    fun `netscape round-trip preserves folders, links and titles`() {
        val parsed = BookmarkIo.parseNetscape(BookmarkIo.exportNetscape(sampleTree))
        assertEquals(2, parsed.size)
        val folder = parsed.first()
        assertTrue(folder.isFolder)
        assertEquals("Dev", folder.title)
        assertEquals(1, folder.children.size)
        assertEquals("https://kotlinlang.org/?a=1&b=2", folder.children.first().url)
        assertEquals("Kotlin & JVM", folder.children.first().title)
        assertEquals("https://example.com", parsed.last().url)
    }

    @Test
    fun `parses a browser-style bookmark export`() {
        val html =
            """
            <!DOCTYPE NETSCAPE-Bookmark-file-1>
            <TITLE>Bookmarks</TITLE>
            <H1>Bookmarks</H1>
            <DL><p>
                <DT><H3 ADD_DATE="1700000000" LAST_MODIFIED="1700000000">Bookmarks bar</H3>
                <DL><p>
                    <DT><A HREF="https://news.ycombinator.com/" ADD_DATE="1700000001">Hacker News</A>
                    <DT><H3 ADD_DATE="1700000002">Research</H3>
                    <DL><p>
                        <DT><A HREF="https://arxiv.org" ADD_DATE="1700000003">arXiv</A>
                    </DL><p>
                </DL><p>
            </DL><p>
            """.trimIndent()

        val parsed = BookmarkIo.parseNetscape(html)
        assertEquals(1, parsed.size)
        val bar = parsed.first()
        assertEquals("Bookmarks bar", bar.title)
        assertEquals(2, bar.children.size)
        assertEquals("Hacker News", bar.children[0].title)
        assertEquals("Research", bar.children[1].title)
        assertEquals(
            "https://arxiv.org",
            bar.children[1]
                .children
                .single()
                .url,
        )
    }

    @Test
    fun `json round-trip preserves the tree`() {
        val json = BookmarkIo.exportJson(sampleTree, exportedAt = 1_700_000_100_000L)
        val parsed = BookmarkIo.parseJson(json)
        assertEquals(2, parsed.size)
        assertEquals("Dev", parsed.first().title)
        assertTrue(parsed.first().isFolder)
        assertEquals(
            "Kotlin & JVM",
            parsed
                .first()
                .children
                .single()
                .title,
        )
        assertEquals(
            1_700_000_001_000L,
            parsed
                .first()
                .children
                .single()
                .createdAt,
        )
    }

    @Test
    fun `json survives quotes, newlines and unicode`() {
        val tree = listOf(BookmarkNode(title = "He said \"hi\"\nفارسی", url = "https://example.com/a?q=1"))
        val parsed = BookmarkIo.parseJson(BookmarkIo.exportJson(tree))
        assertEquals("He said \"hi\"\nفارسی", parsed.single().title)
    }

    @Test
    fun `malformed json returns an empty list instead of throwing`() {
        assertTrue(BookmarkIo.parseJson("{\"bookmarks\": [").isEmpty())
        assertTrue(BookmarkIo.parseJson("not json").isEmpty())
        assertTrue(BookmarkIo.parseJson("{\"version\":1}").isEmpty())
    }

    @Test
    fun `json entries without url or folder flag are dropped`() {
        val parsed = BookmarkIo.parseJson("""{"version":1,"bookmarks":[{"title":"x"}]}""")
        assertTrue(parsed.isEmpty())
    }

    @Test
    fun `flat rows rebuild a folder tree for export`() {
        val rows =
            listOf(
                FlatBookmark(id = 1, title = "Dev", url = "", isFolder = true, createdAt = 10L),
                FlatBookmark(id = 2, title = "Kotlin", url = "https://kotlinlang.org", parentId = 1),
                FlatBookmark(id = 3, title = "Root", url = "https://example.com"),
            )
        val tree = BookmarkIo.buildTree(rows)
        val folder = tree.first { it.isFolder }
        assertEquals("Dev", folder.title)
        assertEquals("https://kotlinlang.org", folder.children.single().url)
        assertTrue(tree.any { it.url == "https://example.com" })
        assertEquals(2, BookmarkIo.countBookmarks(tree))
    }

    @Test
    fun `buildTree keeps orphans and self-parented rows at the root`() {
        val rows =
            listOf(
                FlatBookmark(id = 1, title = "Loop", url = "", isFolder = true, parentId = 1),
                FlatBookmark(id = 2, title = "Orphan", url = "https://orphan.test", parentId = 99),
            )
        val tree = BookmarkIo.buildTree(rows)
        assertEquals(2, tree.size)
        assertEquals(1, BookmarkIo.countBookmarks(tree))
    }

    @Test
    fun `buildTree breaks cyclic parent links without dropping bookmarks`() {
        val rows =
            listOf(
                FlatBookmark(id = 1, title = "A", url = "", isFolder = true, parentId = 2),
                FlatBookmark(id = 2, title = "B", url = "", isFolder = true, parentId = 1),
                FlatBookmark(id = 3, title = "Leaf", url = "https://leaf.test", parentId = 2),
            )
        val tree = BookmarkIo.buildTree(rows)
        assertEquals(1, tree.size)
        val folder = tree.single()
        assertTrue(folder.isFolder)
        val inner = folder.children.single()
        assertEquals("B", inner.title)
        assertEquals("https://leaf.test", inner.children.single().url)
        assertEquals(1, BookmarkIo.countBookmarks(tree))
    }

    @Test
    fun `html escaping round-trips`() {
        val value = "<a href=\"x\">&'"
        assertEquals(value, BookmarkIo.unescapeHtml(BookmarkIo.escapeHtml(value)))
        assertFalse(BookmarkIo.escapeHtml(value).contains("<"))
    }
}
