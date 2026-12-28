package com.mioo.dao.data.repository

import com.mioo.dao.data.local.FloorBookmarkEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FloorBookmarkRepositoryTest {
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
