package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.BookmarkEntity

/**
 * Pure helpers that turn the flat Room bookmark rows into a folder view.
 *
 * A row whose parent is missing, or points at itself, behaves like a root row, so a broken
 * import can never hide a bookmark or loop forever. No Android types are used.
 */
object BookmarkFolders {
    private fun parentOf(
        item: BookmarkEntity,
        knownIds: Set<Long>,
    ): Long? = item.parentId?.takeIf { it in knownIds && it != item.id }

    /** Direct children of [parentId]; `null` means the root. Folders come first, newest first. */
    fun childrenOf(
        items: List<BookmarkEntity>,
        parentId: Long?,
    ): List<BookmarkEntity> {
        val knownIds = items.mapTo(HashSet()) { it.id }
        return items
            .filter { parentOf(it, knownIds) == parentId }
            .sortedWith(compareByDescending<BookmarkEntity> { it.isFolder }.thenByDescending { it.createdAt })
    }

    /** Ancestor folders from the root down to [folderId]. Empty for the root or unknown ids. */
    fun folderPath(
        items: List<BookmarkEntity>,
        folderId: Long?,
    ): List<BookmarkEntity> {
        if (folderId == null) return emptyList()
        val byId = items.associateBy { it.id }
        val path = ArrayDeque<BookmarkEntity>()
        val seen = HashSet<Long>()
        var current = byId[folderId]
        while (current != null && current.isFolder && seen.add(current.id)) {
            path.addFirst(current)
            current = current.parentId?.let(byId::get)
        }
        return path.toList()
    }

    /** Number of real bookmarks inside [folderId], at any depth. Folders themselves are not counted. */
    fun bookmarkCount(
        items: List<BookmarkEntity>,
        folderId: Long,
    ): Int {
        val knownIds = items.mapTo(HashSet()) { it.id }
        val byParent = items.groupBy { parentOf(it, knownIds) }
        val seenFolders = HashSet<Long>()
        val pending = ArrayDeque<Long>()
        pending.addLast(folderId)
        var count = 0
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            if (!seenFolders.add(current)) continue
            byParent[current].orEmpty().forEach { child ->
                if (child.isFolder) {
                    pending.addLast(child.id)
                } else if (child.url.isNotBlank()) {
                    count++
                }
            }
        }
        return count
    }
}
