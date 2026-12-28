package com.mioo.dao.data.repository

import com.mioo.dao.data.local.FloorBookmarkDao
import com.mioo.dao.data.local.FloorBookmarkEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class FloorBookmarkRepository @Inject constructor(private val dao: FloorBookmarkDao) {
    val bookmarks: Flow<List<FloorBookmarkEntity>> = dao.observeAll()

    suspend fun get(threadId: String, postId: String): FloorBookmarkEntity? = dao.get(threadId, postId)

    suspend fun save(bookmark: FloorBookmarkEntity) = dao.upsert(bookmark.copy(updatedAt = System.currentTimeMillis()))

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
