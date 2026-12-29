package com.mioo.dao.data.repository

import com.mioo.dao.data.local.FloorBookmarkDao
import com.mioo.dao.data.local.FloorBookmarkEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class FloorBookmarkRepository @Inject constructor(private val dao: FloorBookmarkDao) {
    val bookmarks: Flow<List<FloorBookmarkEntity>> = dao.observeAll()

    // A second long-press must reopen the existing note, even if the first save just completed.
    suspend fun addOrOpen(bookmark: FloorBookmarkEntity): Pair<FloorBookmarkEntity, Boolean> {
        if (dao.insertIfAbsent(bookmark) != -1L) return bookmark to true
        return checkNotNull(dao.get(bookmark.threadId, bookmark.postId)) to false
    }

    suspend fun updateNote(bookmark: FloorBookmarkEntity, note: String) {
        // An open editor can outlive a delete or a backup import. Never replace the entire snapshot.
        check(dao.updateNote(bookmark.threadId, bookmark.postId, note.trim(), System.currentTimeMillis()) == 1)
    }

    suspend fun remove(bookmark: FloorBookmarkEntity) = dao.remove(bookmark.threadId, bookmark.postId)
}

private val bookmarkSpoilers = Regex(
    """\[h\][\s\S]*?\[/h\]|<span\b(?=[^>]*\bclass\s*=\s*["'][^"']*\bh(?:-hidden-text)?\b[^"']*["'])[^>]*>[\s\S]*?</span\s*>""",
    RegexOption.IGNORE_CASE
)

internal fun floorBookmarkExcerpt(html: String): String {
    val withoutSpoilers = bookmarkSpoilers.replace(html, " [剧透已隐藏] ")
    return withoutSpoilers
        .replace(Regex("(?i)<br\\s*/?>|</p\\s*>|</div\\s*>|</li\\s*>"), " ")
        .replace(Regex("<[^>]*>"), "")
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'", ignoreCase = true)
        .replace(Regex("[\\t\\r\\n ]+"), " ")
        .trim()
}

internal fun mergeFloorBookmarks(
    existing: List<FloorBookmarkEntity>,
    imported: List<FloorBookmarkEntity>
): List<FloorBookmarkEntity> = (existing + imported)
    .groupBy { it.threadId to it.postId }
    .map { (_, versions) -> versions.maxBy { it.updatedAt } }
