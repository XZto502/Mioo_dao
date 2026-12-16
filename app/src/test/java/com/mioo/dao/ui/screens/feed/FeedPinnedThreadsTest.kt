package com.mioo.dao.ui.screens.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedPinnedThreadsTest {

    @Test
    fun feedPinnedFolderKeyMapsNullOrBlankToLocalKey() {
        assertEquals(LOCAL_PINNED_FOLDER_KEY, feedPinnedFolderKey(null))
        assertEquals(LOCAL_PINNED_FOLDER_KEY, feedPinnedFolderKey(""))
        assertEquals(LOCAL_PINNED_FOLDER_KEY, feedPinnedFolderKey("   "))
        assertEquals("folder-1", feedPinnedFolderKey("folder-1"))
    }

    @Test
    fun togglePinnedThreadInMapPrependsAndRemovesCleanly() {
        val (afterPin1, pinned1) = togglePinnedThreadInMap(emptyMap(), "f1", "101")
        assertTrue(pinned1)
        assertEquals(listOf("101"), afterPin1["f1"])

        val (afterPin2, pinned2) = togglePinnedThreadInMap(afterPin1, "f1", "202")
        assertTrue(pinned2)
        assertEquals(listOf("202", "101"), afterPin2["f1"])

        val (afterUnpin1, pinned3) = togglePinnedThreadInMap(afterPin2, "f1", "202")
        assertFalse(pinned3)
        assertEquals(listOf("101"), afterUnpin1["f1"])

        val (afterUnpin2, pinned4) = togglePinnedThreadInMap(afterUnpin1, "f1", "101")
        assertFalse(pinned4)
        assertFalse(afterUnpin2.containsKey("f1"))
    }

    @Test
    fun removeAndMigrateFolderHelpersUpdateMap() {
        val initial = mapOf(
            "old" to listOf("10", "20"),
            "other" to listOf("30")
        )

        val migrated = migratePinnedFolderInMap(initial, "old", "new")
        assertFalse(migrated.containsKey("old"))
        assertEquals(listOf("10", "20"), migrated["new"])
        assertEquals(listOf("30"), migrated["other"])

        val afterThreadRemove = removePinnedThreadFromMap(migrated, "new", "10")
        assertEquals(listOf("20"), afterThreadRemove["new"])

        val afterFolderRemove = removePinnedFolderFromMap(afterThreadRemove, "new")
        assertFalse(afterFolderRemove.containsKey("new"))
        assertEquals(listOf("30"), afterFolderRemove["other"])
    }

    @Test
    fun applyPinnedOrderPlacesPinnedFirstInPinnedOrder() {
        val items = listOf("a", "b", "c", "d", "e")
        val ordered = applyPinnedOrder(items, listOf("d", "b", "missing")) { it }
        assertEquals(listOf("d", "b", "a", "c", "e"), ordered)
    }

    @Test
    fun applyPinnedOrderReturnsOriginalWhenNoPinnedMatch() {
        val items = listOf("a", "b", "c")
        assertEquals(items, applyPinnedOrder(items, emptyList()) { it })
        assertEquals(items, applyPinnedOrder(items, listOf("x")) { it })
    }
}
