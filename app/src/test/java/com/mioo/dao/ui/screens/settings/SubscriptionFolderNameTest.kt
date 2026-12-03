package com.mioo.dao.ui.screens.settings

import com.mioo.dao.data.model.FeedFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionFolderNameTest {
    @Test
    fun resolveSubscriptionFolderNameUsesTrimmedCustomNameWhenProvided() {
        val existing = listOf(FeedFolder(name = "订阅 1", uuid = "u1"))
        assertEquals(
            "我的跑团",
            resolveSubscriptionFolderName("  我的跑团  ", "u2", existing)
        )
    }

    @Test
    fun resolveSubscriptionFolderNameGeneratesSequentialDefaultWhenBlank() {
        assertEquals(
            "订阅 1",
            resolveSubscriptionFolderName("   ", "u1", emptyList())
        )
        val existing = listOf(
            FeedFolder(name = "订阅 1", uuid = "u1"),
            FeedFolder(name = "自定义", uuid = "u2")
        )
        assertEquals(
            "订阅 2",
            resolveSubscriptionFolderName("", "u3", existing)
        )
    }

    @Test
    fun resolveSubscriptionFolderNameAllowsReusingOwnSlotWhenEditing() {
        val existing = listOf(
            FeedFolder(name = "订阅 1", uuid = "u1"),
            FeedFolder(name = "订阅 2", uuid = "u2")
        )
        assertEquals(
            "订阅 1",
            resolveSubscriptionFolderName("", "u1", existing, editingFolderUuid = "u1")
        )
    }
}
