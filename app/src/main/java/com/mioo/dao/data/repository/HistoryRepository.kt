package com.mioo.dao.data.repository

import com.mioo.dao.data.local.BrowseHistoryRecord
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.HistoryEntity
import com.mioo.dao.data.model.Thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages browsing history records and backfills missing forum names / thumbnails.
 */
@Singleton
class HistoryRepository @Inject constructor(
    private val historyDao: HistoryDao,
    private val cacheDao: CacheDao,
    private val forumNameResolver: ForumNameResolver
) {
    fun observeBrowsingHistory(query: String): Flow<List<BrowseHistoryRecord>> = flow {
        val missingFids = historyDao.missingForumIds()
        if (missingFids.isNotEmpty()) {
            historyDao.fillForumNames(missingFids.associateWith { forumNameResolver.lookup(it) })
        }
        backfillMissingHistoryImages()
        emitAll(historyDao.observeBrowsing(query))
    }.flowOn(Dispatchers.IO)

    private suspend fun backfillMissingHistoryImages() {
        val missingIds = historyDao.missingImageHistoryIds(150)
        if (missingIds.isEmpty()) return
        missingIds.chunked(100).forEach { chunk ->
            val keys = chunk.map { "thread_$it" }
            val cachedByKey = cacheDao.getFirstPageCacheByKeys(keys).associateBy { it.cacheKey }
            val updates = LinkedHashMap<String, String>(chunk.size)
            chunk.forEach { id ->
                val row = cachedByKey["thread_$id"]
                updates[id] = if (row != null) extractThreadImageFromCacheJson(row.jsonResponse) else ""
            }
            historyDao.updateHistoryImageUrls(updates)
        }
    }

    suspend fun deleteBrowsingHistory(id: String) = historyDao.deleteHistoryById(id)

    fun getHistory(): Flow<List<HistoryEntity>> = historyDao.getAllHistory()

    suspend fun saveToHistory(thread: Thread) {
        val threadImage = thread.imageUrl.orEmpty()
        val existing = historyDao.getHistoryById(thread.idStr)
        if (existing != null) {
            // Keep the actual visit time even when the thread content is unchanged.
            val contentSame =
                existing.content == thread.content &&
                    existing.title == thread.title &&
                    existing.userid == thread.userHash && existing.forumName.isNotBlank() &&
                    existing.forumName != "板块 ${thread.fidStr}" &&
                    existing.imageUrl == threadImage
            if (contentSame) {
                historyDao.touchHistory(thread.idStr)
                return
            }
        }
        historyDao.insertHistory(
            HistoryEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                forumName = forumNameResolver.lookup(thread.fidStr),
                imageUrl = threadImage
            )
        )
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }
}

private val CACHE_IMG_REGEX = Regex(""""img"\s*:\s*"([^"]*)"""")
private val CACHE_EXT_REGEX = Regex(""""ext"\s*:\s*"([^"]*)"""")

internal fun extractThreadImageFromCacheJson(json: String): String {
    if (json.isBlank()) return ""
    val header = json.substringBefore("\"Replies\"")
    val img = CACHE_IMG_REGEX.find(header)?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim().orEmpty()
    val ext = CACHE_EXT_REGEX.find(header)?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim().orEmpty()
    return if (img.isNotEmpty() && ext.isNotEmpty()) "$img$ext" else ""
}
