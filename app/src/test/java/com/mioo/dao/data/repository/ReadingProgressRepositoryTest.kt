package com.mioo.dao.data.repository

import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.ThreadProgressEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingProgressRepositoryTest {

    private class FakeProgressDao : ProgressDao {
        private val store = LinkedHashMap<String, ThreadProgressEntity>()

        override suspend fun getAll(): List<ThreadProgressEntity> = store.values.toList()

        override suspend fun upsertAll(progress: List<ThreadProgressEntity>) {
            progress.forEach { store[it.threadId] = it }
        }

        override suspend fun upsert(progress: ThreadProgressEntity) {
            store[progress.threadId] = progress
        }

        override suspend fun get(threadId: String): ThreadProgressEntity? = store[threadId]

        override suspend fun delete(threadId: String) {
            store.remove(threadId)
        }

        override suspend fun clearAll() {
            store.clear()
        }
    }

    @Test
    fun saveClampsNegativeValuesAndSupportsGetAndClear() = runBlocking {
        val repo = ReadingProgressRepository(FakeProgressDao())

        repo.saveThreadProgress(
            threadId = "12345",
            page = 0,
            firstVisibleIndex = -3,
            scrollOffset = -10,
            anchorPostId = "999"
        )

        val saved = repo.getThreadProgress("12345")
        assertEquals(1, saved?.page)
        assertEquals(0, saved?.firstVisibleIndex)
        assertEquals(0, saved?.scrollOffset)
        assertEquals("999", saved?.anchorPostId)

        repo.clearThreadProgress("12345")
        assertNull(repo.getThreadProgress("12345"))
    }
}
