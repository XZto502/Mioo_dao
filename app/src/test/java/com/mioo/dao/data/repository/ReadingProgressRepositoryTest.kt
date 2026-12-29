package com.mioo.dao.data.repository

import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.ReaderProgressEntity
import com.mioo.dao.data.local.ThreadProgressEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Test

class ReadingProgressRepositoryTest {

    private class FakeProgressDao : ProgressDao {
        private val store = LinkedHashMap<String, ThreadProgressEntity>()
        private val readers = LinkedHashMap<String, ReaderProgressEntity>()
        var writeGate: CompletableDeferred<Unit>? = null

        override suspend fun reader(threadId: String) = readers[threadId]
        override suspend fun allReaders() = readers.values.toList()
        override suspend fun saveReaders(positions: List<ReaderProgressEntity>) {
            writeGate?.await()
            positions.forEach { readers[it.threadId] = it }
        }
        override suspend fun deleteReader(threadId: String) { readers.remove(threadId) }
        override suspend fun clearReaders() = readers.clear()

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

        override suspend fun clearLists() {
            store.clear()
        }
    }

    @Test fun readerResumesPerThreadAndExplicitExitHandsOffTheSameFloor() = runBlocking {
        val dao = FakeProgressDao()
        val anchor = ReaderProgressEntity("10", "300", 5, 937, false)
        ReadingProgressRepository(dao).saveReader(anchor)
        val reopened = ReadingProgressRepository(dao)
        assertEquals(anchor, reopened.readerForOpening("10"))
        assertNull(reopened.readerForOpening("11"))
        reopened.saveReader(anchor.copy(postId = "9999999", charOffset = 0))
        assertEquals(anchor, reopened.readerForOpening("10"))
        val list = ThreadProgressEntity("10", 5, 2, 0, "300")
        reopened.exitReader("10", list)
        assertNull(reopened.readerForOpening("10"))
        assertEquals(list, reopened.getThreadProgress("10"))
    }

    @Test fun poPagesNeverReplaceNormalListProgressAndClearingRemovesBoth() = runBlocking {
        val repo = ReadingProgressRepository(FakeProgressDao())
        repo.saveThreadProgress("10", 51, 3, 90, "310")
        val po = ReaderProgressEntity("10", "720", 7, Int.MAX_VALUE, true)
        repo.saveReader(po)
        assertEquals(po, repo.readerForOpening("10"))
        repo.exitReader("10", null)
        assertEquals(51, repo.getThreadProgress("10")?.page)
        assertEquals(90, repo.getThreadProgress("10")?.scrollOffset)
        repo.saveReader(po)
        repo.clearThreadProgress("10")
        assertNull(repo.readerForOpening("10"))
        assertNull(repo.getThreadProgress("10"))
    }

    @Test fun immediateReopenWaitsForTheLastPageTurn() = runBlocking {
        val dao = FakeProgressDao()
        val repo = ReadingProgressRepository(dao)
        val gate = CompletableDeferred<Unit>()
        dao.writeGate = gate
        val anchor = ReaderProgressEntity("12", "19", 2, 1248, false, pageCounts = "42;1:12,2:7")
        val save = async { repo.saveReader(anchor) }
        yield()
        val open = async { repo.readerForOpening("12") }
        yield()
        assertFalse(open.isCompleted)
        gate.complete(Unit)
        save.await()
        assertEquals(anchor, open.await())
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
