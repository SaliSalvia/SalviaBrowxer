package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkFoldersTest {
    private fun bookmark(
        id: Long,
        title: String,
        url: String = "https://example.com/$id",
        parentId: Long? = null,
        isFolder: Boolean = false,
    ) = BookmarkEntity(
        id = id,
        title = title,
        url = if (isFolder) "" else url,
        parentId = parentId,
        isFolder = isFolder,
        createdAt = id,
    )

    private val rows =
        listOf(
            bookmark(id = 1, title = "Dev", isFolder = true),
            bookmark(id = 2, title = "Kotlin", parentId = 1),
            bookmark(id = 3, title = "Nested", isFolder = true, parentId = 1),
            bookmark(id = 4, title = "Android", parentId = 3),
            bookmark(id = 5, title = "Root page"),
        )

    @Test
    fun `children of root hide items that live in a folder and list folders first`() {
        val root = BookmarkFolders.childrenOf(rows, null)

        assertEquals(listOf(1L, 5L), root.map { it.id })
        assertTrue(root.first().isFolder)
    }

    @Test
    fun `children of a folder return only its direct rows`() {
        val children = BookmarkFolders.childrenOf(rows, 1)

        assertEquals(listOf(3L, 2L), children.map { it.id })
    }

    @Test
    fun `rows with a missing parent or a self parent show at the root`() {
        val broken =
            listOf(
                bookmark(id = 10, title = "Orphan", parentId = 99),
                bookmark(id = 11, title = "Loop", parentId = 11, isFolder = true),
            )

        assertEquals(listOf(11L, 10L), BookmarkFolders.childrenOf(broken, null).map { it.id })
    }

    @Test
    fun `folder path runs from the root down to the folder`() {
        assertEquals(listOf(1L, 3L), BookmarkFolders.folderPath(rows, 3).map { it.id })
        assertEquals(emptyList<Long>(), BookmarkFolders.folderPath(rows, null).map { it.id })
    }

    @Test
    fun `folder path stops on a parent loop`() {
        val loop =
            listOf(
                bookmark(id = 20, title = "A", isFolder = true, parentId = 21),
                bookmark(id = 21, title = "B", isFolder = true, parentId = 20),
            )

        assertTrue(BookmarkFolders.folderPath(loop, 20).size <= 2)
    }

    @Test
    fun `bookmark count walks nested folders and skips folders and blank urls`() {
        assertEquals(2, BookmarkFolders.bookmarkCount(rows, 1))
        assertEquals(1, BookmarkFolders.bookmarkCount(rows, 3))
        assertEquals(0, BookmarkFolders.bookmarkCount(rows, 99))
    }
}
