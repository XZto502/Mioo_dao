package com.mioo.dao.ui.screens.feed

import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.model.FeedFolder
import com.mioo.dao.data.repository.ThreadUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedSectionsTest {
    @Test
    fun specialTabsStayInFrontAndDoNotChangeCloudPagerIndices() {
        val folders = List(12) { FeedFolder("收藏夹 $it", "uuid$it", notifyEnabled = it != 3) }
        val tabs = feedTabs(folders, localNotifyEnabled = false)
        assertEquals(listOf("已离线", "楼层", "有更新"), tabs.take(3).map { it.label })
        assertEquals((0..12).toList(), tabs.mapNotNull { it.folderPage })
        assertEquals("收藏夹 3", tabs.single { it.selected(FeedSection.FOLDERS, 4) }.label)
        assertFalse(tabs.single { it.folderPage == 4 }.notifyEnabled)
        assertFalse(tabs.first().notifyEnabled)
        assertEquals("有更新", tabs.single { it.selected(FeedSection.UPDATES, 4) }.label)
        assertEquals(tabs.take(3), feedTabs(emptyList(), localNotifyEnabled = false))
    }

    @Test
    fun floorSearchMatchesThreadNumberFloorReferenceNoteAndExcerpt() {
        val first = FloorBookmarkEntity("89", "101", 0, false, "讨论", "Kotlin 示例", note = "开头")
        val last = first.copy(postId = "102", page = 7, poOnly = true, excerpt = "总结", note = "结尾")
        val list = listOf(last, first)
        assertEquals(list, filterFloorBookmarks(list, " No.89 "))
        assertEquals(listOf(last), filterFloorBookmarks(list, ">>No.102"))
        assertEquals(listOf(first), filterFloorBookmarks(list, "#101"))
        assertEquals(listOf(first), filterFloorBookmarks(list, "kOTLin"))
        assertEquals(listOf(last), filterFloorBookmarks(list, "结尾"))
        assertTrue(filterFloorBookmarks(list, "No.").isEmpty())
        assertFalse("第 0 页" in floorBookmarkCaption(first))
        assertTrue("第 7 页 · 仅 PO" in floorBookmarkCaption(last))
    }

    @Test
    fun poAndSearchIntersectionIsAlsoTheBatchReadSnapshot() {
        val a = ThreadUpdate("123", "新回复", listOf("本地收藏", "云端：测试"), 20, 18, 127, 1, true, 3, null)
        val b = a.copy(threadId = "456", hasPoUpdate = false, updatedAt = 2)
        val c = a.copy(threadId = "789", sources = listOf("本地收藏"), updatedAt = 1, preview = "abc")
        val rows = listOf(a, b, c)
        val snapshot = filterThreadUpdates(rows, "测试", onlyPo = true)
        assertEquals(listOf(a), snapshot)
        assertEquals(listOf(a, c), filterThreadUpdates(rows, "", onlyPo = true))
        assertEquals(listOf(c), filterThreadUpdates(rows, "ABC", onlyPo = false))
        assertEquals(listOf(b), filterThreadUpdates(rows, "No.456", onlyPo = false))
        assertEquals(emptyList<ThreadUpdate>(), filterThreadUpdates(rows, "No.456", onlyPo = true))
        assertEquals(rows, filterThreadUpdates(rows, "", onlyPo = false))
    }
}
