package com.mioo.dao.ui.screens.settings

import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.repository.extractThreadImageFromCacheJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPageStateTest {
    private fun item(id: String, type: HistoryType = HistoryType.BROWSE, threadId: String? = id) = HistoryItem(
        id = id,
        type = type,
        threadId = threadId,
        forumName = "综合版1",
        cookieHash = "abc",
        timestamp = 100L,
        title = "标题 $id",
        content = "内容 $id"
    )

    @Test
    fun removeHistoryItemDropsOnlyTargetAndPreservesOrder() {
        val initial = HistoryPageState(
            loaded = true,
            items = listOf(item("1"), item("2"), item("3")),
            isRefreshing = false
        )
        val updated = removeHistoryItem(initial, "2")
        assertTrue(updated.loaded)
        assertFalse(updated.isRefreshing)
        assertEquals(listOf("1", "3"), updated.items.map { it.id })
    }

    @Test
    fun clearHistoryPageEmptiesItemsAndMarksLoaded() {
        val initial = HistoryPageState(
            loaded = false,
            items = listOf(item("1"), item("2")),
            isRefreshing = true
        )
        val cleared = clearHistoryPage(initial)
        assertTrue(cleared.loaded)
        assertFalse(cleared.isRefreshing)
        assertTrue(cleared.items.isEmpty())
    }

    @Test
    fun patchResolvedThreadIdUpdatesMatchingEntryInPlace() {
        val initial = HistoryPageState(
            loaded = true,
            items = listOf(
                item("a", HistoryType.NEW_THREAD, threadId = null),
                item("b", HistoryType.NEW_THREAD, threadId = "200")
            )
        )
        val patched = patchResolvedThreadId(initial, "a", "999")
        assertEquals(listOf("999", "200"), patched.items.map { it.threadId })
        assertEquals(listOf("a", "b"), patched.items.map { it.id })
    }

    @Test
    fun extractThreadImageFromCacheJsonReadsMainPostOnly() {
        val withEscapedSlash = """{"id":1,"img":"2026-12-13\/abc123","ext":".jpg","Replies":[{"id":2,"img":"reply\/nope","ext":".png"}]}"""
        assertEquals("2026-12-13/abc123.jpg", extractThreadImageFromCacheJson(withEscapedSlash))

        val replyImageOnly = """{"id":1,"img":"","ext":"","Replies":[{"id":2,"img":"2026-12-13\/reply","ext":".png"}]}"""
        assertEquals("", extractThreadImageFromCacheJson(replyImageOnly))

        val missingExt = """{"id":1,"img":"2026-12-13/abc123"}"""
        assertEquals("", extractThreadImageFromCacheJson(missingExt))
    }

    @Test
    fun mergeHistoryRefreshReturnsSameInstanceWhenLoadedAndUnchanged() {
        val initial = HistoryPageState(
            loaded = true,
            items = listOf(item("1"), item("2")),
            isRefreshing = false
        )
        val merged = mergeHistoryRefresh(initial, listOf(item("1"), item("2")))
        assertSame(initial, merged)
    }

    @Test
    fun mergeHistoryRefreshUpdatesWhenUnloadedRefreshingOrChanged() {
        val unloaded = HistoryPageState(loaded = false, items = listOf(item("1")), isRefreshing = false)
        assertTrue(mergeHistoryRefresh(unloaded, listOf(item("1"))).loaded)

        val refreshing = HistoryPageState(loaded = true, items = listOf(item("1")), isRefreshing = true)
        val settled = mergeHistoryRefresh(refreshing, listOf(item("1")))
        assertTrue(settled.loaded)
        assertFalse(settled.isRefreshing)

        val loaded = HistoryPageState(loaded = true, items = listOf(item("1")), isRefreshing = false)
        val pageChanged = mergeHistoryRefresh(loaded, listOf(item("1").copy(lastReadPage = 3)))
        assertEquals(3, pageChanged.items.first().lastReadPage)

        val prepended = mergeHistoryRefresh(loaded, listOf(item("2"), item("1")))
        assertEquals(listOf("2", "1"), prepended.items.map { it.id })
    }

    @Test
    fun shouldScrollHistoryToTopOnlyWhenPreviousTopMovedDown() {
        assertFalse(shouldScrollHistoryToTop(null, listOf(item("1"))))
        assertFalse(shouldScrollHistoryToTop("1", listOf(item("1"), item("2"))))
        assertTrue(shouldScrollHistoryToTop("1", listOf(item("2"), item("1"))))
        assertTrue(shouldScrollHistoryToTop("2", listOf(item("1"), item("2"), item("3"))))
        assertFalse(shouldScrollHistoryToTop("1", listOf(item("2"), item("3"))))
        assertFalse(shouldScrollHistoryToTop("1", emptyList()))
    }
}
