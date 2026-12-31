package com.mioo.dao.ui.screens.feed

import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.model.FeedFolder
import com.mioo.dao.data.repository.ThreadUpdate

internal enum class FeedSection { FOLDERS, FLOORS, UPDATES }

internal data class FeedTab(
    val label: String,
    val section: FeedSection,
    val folderId: String? = null,
    val notifyEnabled: Boolean = true
) {
    val pageKey = when (section) {
        FeedSection.FOLDERS -> folderId?.let { "folder:$it" } ?: "offline"
        FeedSection.FLOORS -> "floors"
        FeedSection.UPDATES -> "updates"
    }

    fun matchesFolder(id: String?) = section == FeedSection.FOLDERS && folderId == id
}

// The tab strip and HorizontalPager share the same ordered pages.
internal fun feedTabs(folders: List<FeedFolder>, localNotifyEnabled: Boolean): List<FeedTab> = buildList {
    add(FeedTab("已离线", FeedSection.FOLDERS, notifyEnabled = localNotifyEnabled))
    add(FeedTab("楼层", FeedSection.FLOORS))
    add(FeedTab("有更新", FeedSection.UPDATES))
    folders.forEach { folder ->
        add(FeedTab(folder.name, FeedSection.FOLDERS, folder.uuid, folder.notifyEnabled))
    }
}

internal fun List<FeedTab>.folderPage(id: String?): Int =
    indexOfFirst { it.matchesFolder(id) }.coerceAtLeast(0)

// A newly added folder takes focus. Renames, reordering and deleting the last
// visited folder must not pull the reader away from Floors or Updates.
internal fun List<FeedTab>.resolveFeedPage(
    settledPage: Int,
    previousFolderId: String?,
    selectedFolderId: String?
): Int {
    val tab = getOrNull(settledPage)
    val newFolderSelected = selectedFolderId != null && selectedFolderId != previousFolderId
    if (!newFolderSelected && tab != null && tab.section != FeedSection.FOLDERS) return settledPage
    return folderPage(selectedFolderId)
}

private fun String.numberQuery(): String? = removePrefix(">>").removePrefix("#")
    .removePrefix("no.").trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }

internal fun filterFloorBookmarks(bookmarks: List<FloorBookmarkEntity>, query: String): List<FloorBookmarkEntity> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return bookmarks
    val number = q.numberQuery()
    return bookmarks.filter {
        (number != null && (number in it.threadId || number in it.postId)) ||
            it.note.contains(q, ignoreCase = true) || it.excerpt.contains(q, ignoreCase = true) ||
            it.threadTitle.contains(q, ignoreCase = true)
    }
}

internal fun filterThreadUpdates(updates: List<ThreadUpdate>, query: String, onlyPo: Boolean): List<ThreadUpdate> {
    val q = query.trim().lowercase()
    if (!onlyPo && q.isEmpty()) return updates
    val number = q.numberQuery()
    return updates.filter { update ->
        (!onlyPo || update.hasPoUpdate) &&
            (q.isEmpty() || (number != null && number in update.threadId) ||
                update.title.contains(q, ignoreCase = true) || update.preview.orEmpty().contains(q, ignoreCase = true) ||
                update.sources.any { it.contains(q, ignoreCase = true) })
    }
}

internal fun floorBookmarkCaption(bookmark: FloorBookmarkEntity): String = buildList {
    add("No.${bookmark.threadId}")
    if (bookmark.page > 0) add("第 ${bookmark.page} 页")
    if (bookmark.poOnly) add("仅 PO")
    add("长按编辑备注")
}.joinToString(" · ")
