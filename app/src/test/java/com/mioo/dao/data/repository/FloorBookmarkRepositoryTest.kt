package com.mioo.dao.data.repository

import com.mioo.dao.data.local.FloorBookmarkDao
import com.mioo.dao.data.local.FloorBookmarkEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloorBookmarkRepositoryTest {
    @Test
    fun sameThreadCanKeepMultipleFloorsWithoutLosingNotesOrRevivingDeletedRows() = runBlocking {
        val dao = MemoryFloorDao()
        val repository = FloorBookmarkRepository(dao)
        val a = FloorBookmarkEntity("77", "101", 1, false, "title", "first", imageUrl = "1.jpg")
        val b = a.copy(postId = "201", page = 2, excerpt = "second")
        assertTrue(repository.addOrOpen(a).second)
        assertTrue(repository.addOrOpen(b).second)
        repository.updateNote(a, "  read again  ")
        val (saved, created) = repository.addOrOpen(a.copy(excerpt = "changed"))
        assertFalse(created)
        assertEquals("read again", saved.note)
        assertEquals("first", saved.excerpt)
        assertEquals("1.jpg", saved.imageUrl)
        assertEquals(2, dao.rows.value.size)
        repository.remove(saved)
        assertTrue(runCatching { repository.updateNote(a, "stale") }.isFailure)
        assertEquals(listOf(b), dao.rows.value)
    }

    private class MemoryFloorDao : FloorBookmarkDao {
        val rows = MutableStateFlow(emptyList<FloorBookmarkEntity>())
        override fun observeAll() = rows
        override suspend fun get(threadId: String, postId: String) =
            rows.value.singleOrNull { it.threadId == threadId && it.postId == postId }
        override suspend fun insertIfAbsent(bookmark: FloorBookmarkEntity): Long {
            if (get(bookmark.threadId, bookmark.postId) != null) return -1L
            rows.value += bookmark
            return rows.value.size.toLong()
        }
        override suspend fun updateNote(threadId: String, postId: String, note: String, updatedAt: Long): Int {
            val row = get(threadId, postId) ?: return 0
            rows.value = rows.value.map { if (it == row) it.copy(note = note, updatedAt = updatedAt) else it }
            return 1
        }
        override suspend fun remove(threadId: String, postId: String) {
            val row = get(threadId, postId) ?: return
            rows.value -= row
        }
        override suspend fun upsertAll(bookmarks: List<FloorBookmarkEntity>) = error("unused")
    }

    @Test
    fun excerptDropsSpoilerContentAndConvertsHtmlToText() {
        assertEquals("正文 [剧透已隐藏] 收尾", floorBookmarkExcerpt("<p>正文 <span class='h'>不应显示</span> 收尾</p>"))
        assertEquals("正文 [剧透已隐藏]", floorBookmarkExcerpt("正文[h]隐藏文字[/h]"))
    }

    @Test
    fun backupMergeKeepsNewestNoteAndKeepsUnrelatedFloors() {
        val local = FloorBookmarkEntity("11", "101", 2, false, "title", "excerpt", note = "local old", updatedAt = 5)
        val incoming = FloorBookmarkEntity("11", "101", 2, false, "title", "excerpt", note = "backup new", updatedAt = 10)
        val other = FloorBookmarkEntity("11", "102", 2, false, "title", "excerpt", note = "other", updatedAt = 7)

        assertEquals(listOf(incoming, other), mergeFloorBookmarks(listOf(local, other), listOf(incoming)))
        assertEquals(listOf(local, other), mergeFloorBookmarks(listOf(local, other), emptyList()))
    }
}
