package com.mioo.dao.data.repository

import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.ReaderProgressEntity
import com.mioo.dao.data.local.ThreadProgressEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists and retrieves per-thread reading progress.
 */
@Singleton
class ReadingProgressRepository @Inject constructor(
    private val progressDao: ProgressDao
) {
    // A new detail screen can open before its predecessor has finished leaving.
    // Queue the final anchor/exit ahead of a subsequent read across ViewModels.
    private val progressLock = Mutex()

    suspend fun readerForOpening(threadId: String): ReaderProgressEntity? =
        progressLock.withLock { progressDao.reader(threadId) }

    suspend fun saveReader(position: ReaderProgressEntity) = progressLock.withLock {
        if (position.postId.isBlank() || position.postId == "9999999") return@withLock
        progressDao.saveReaders(listOf(position.copy(
            page = position.page.coerceAtLeast(1),
            charOffset = position.charOffset.coerceAtLeast(0)
        )))
    }

    suspend fun exitReader(threadId: String, position: ThreadProgressEntity?) = progressLock.withLock {
        require(position == null || position.threadId == threadId)
        progressDao.exitReader(threadId, position)
    }

    suspend fun saveThreadProgress(
        threadId: String,
        page: Int,
        firstVisibleIndex: Int,
        scrollOffset: Int = 0,
        anchorPostId: String? = null
    ) = progressLock.withLock {
        progressDao.upsert(
            ThreadProgressEntity(
                threadId = threadId,
                page = page.coerceAtLeast(1),
                firstVisibleIndex = firstVisibleIndex.coerceAtLeast(0),
                scrollOffset = scrollOffset.coerceAtLeast(0),
                anchorPostId = anchorPostId
            )
        )
    }

    suspend fun getThreadProgress(threadId: String): ThreadProgressEntity? =
        progressLock.withLock { progressDao.get(threadId) }

    suspend fun clearThreadProgress(threadId: String) {
        progressLock.withLock { progressDao.clearThread(threadId) }
    }
}
