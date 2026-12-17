package com.mioo.dao.data.repository

import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.ThreadProgressEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists and retrieves per-thread reading progress.
 */
@Singleton
class ReadingProgressRepository @Inject constructor(
    private val progressDao: ProgressDao
) {
    suspend fun saveThreadProgress(
        threadId: String,
        page: Int,
        firstVisibleIndex: Int,
        scrollOffset: Int = 0,
        anchorPostId: String? = null
    ) {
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
        progressDao.get(threadId)

    suspend fun clearThreadProgress(threadId: String) {
        progressDao.delete(threadId)
    }
}
