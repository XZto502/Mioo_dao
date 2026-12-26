package com.mioo.dao.data.repository

import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.BookmarkMetadataUpdate
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CacheEntity
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages local thread bookmarks and syncs their subscription watch state.
 */
@Singleton
class BookmarkRepository @Inject constructor(
    private val historyDao: HistoryDao,
    private val cacheDao: CacheDao,
    private val threadFetcher: ThreadPayloadFetcher,
    private val subscriptionWatchRepository: SubscriptionWatchRepository
) {
    fun getBookmarks(): Flow<List<BookmarkEntity>> = historyDao.getAllBookmarks()

    fun isBookmarked(id: String): Flow<Boolean> = historyDao.isBookmarked(id)

    suspend fun addBookmark(thread: Thread) {
        val count = thread.replyCount ?: 0
        historyDao.insertBookmark(
            BookmarkEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                lastReadReplyCount = count,
                lastKnownReplyCount = count
            )
        )
        subscriptionWatchRepository.upsertWatchOnSubscribe(
            threadId = thread.idStr,
            title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
            poUserHash = thread.userHash,
            replyCount = count,
            source = SubscriptionWatchSource.LOCAL_BOOKMARK
        )
    }

    suspend fun removeBookmark(id: String) {
        historyDao.deleteBookmarkById(id)
        subscriptionWatchRepository.reconcileWatchForThread(id)
    }

    suspend fun insertBookmarks(threads: List<Thread>) {
        if (threads.isEmpty()) return
        val entities = threads.map { thread ->
            val count = thread.replyCount ?: 0
            BookmarkEntity(
                id = thread.idStr,
                fid = thread.fidStr,
                content = thread.content,
                userid = thread.userHash,
                now = thread.now,
                title = thread.title,
                name = thread.name,
                lastReadReplyCount = count,
                lastKnownReplyCount = count
            )
        }
        historyDao.insertBookmarks(entities)
        threads.forEach { thread ->
            subscriptionWatchRepository.upsertWatchOnSubscribe(
                threadId = thread.idStr,
                title = resolveWatchDisplayTitle(thread.title, thread.content, threadId = thread.idStr),
                poUserHash = thread.userHash,
                replyCount = thread.replyCount ?: 0,
                source = SubscriptionWatchSource.LOCAL_BOOKMARK
            )
        }
    }

    suspend fun markBookmarkRead(threadId: String, replyCount: Int) {
        historyDao.markBookmarkRead(threadId, replyCount)
        subscriptionWatchRepository.markWatchRead(threadId, replyCount)
    }

    suspend fun refreshBookmarkReplyCounts(limit: Int = 20) {
        require(limit >= 0)
        val bookmarks = historyDao.getRecentBookmarks(limit)
        val pendingUpdates = ArrayList<BookmarkMetadataUpdate>(minOf(bookmarks.size, 8))
        for (bookmark in bookmarks) {
            try {
                val thread = threadFetcher.fetchThread(bookmark.id, 1)
                val count = thread.replyCount ?: 0
                // Skip Room write when badge count unchanged
                if (count != bookmark.lastKnownReplyCount) {
                    // 定向元数据更新：不覆盖 lastReadReplyCount，也不复活刚删除的收藏
                    pendingUpdates.add(
                        BookmarkMetadataUpdate(
                            id = bookmark.id,
                            content = thread.content,
                            title = thread.title,
                            now = thread.now,
                            knownCount = count
                        )
                    )
                    if (pendingUpdates.size >= 8) {
                        historyDao.updateBookmarkMetadataBatch(pendingUpdates)
                        pendingUpdates.clear()
                    }
                }
                delay(200)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        if (pendingUpdates.isNotEmpty()) {
            historyDao.updateBookmarkMetadataBatch(pendingUpdates)
        }
    }

    fun preloadBookmarks(onProgress: (Int, Int) -> Unit): Flow<XdResponse<Unit>> = flow {
        try {
            val bookmarks = historyDao.getAllBookmarks().first()
            if (bookmarks.isEmpty()) {
                emit(XdResponse.Success(Unit))
                return@flow
            }
            val total = bookmarks.size
            var current = 0
            for (bookmark in bookmarks) {
                val tid = bookmark.id
                try {
                    val fetched = threadFetcher.fetchThreadWithRaw(tid, 1)
                    cacheDao.insertIndexedCache(CacheEntity("thread_$tid", 1, fetched.rawJson), listOf(fetched.thread))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
                current++
                onProgress(current, total)
            }
            emit(XdResponse.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emit(XdResponse.Error(message = e.localizedMessage ?: "Preloading failed", throwable = e))
        }
    }.flowOn(Dispatchers.IO)
}
