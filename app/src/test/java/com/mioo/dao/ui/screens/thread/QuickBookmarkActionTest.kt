package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.model.FeedFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickBookmarkActionTest {
    private val f1 = FeedFolder(name = "订阅 1", uuid = "u1")
    private val f2 = FeedFolder(name = "订阅 2", uuid = "u2")

    @Test
    fun noFoldersPromptsWhenNotSubscribedAndOpensMenuWhenSubscribedOrFailed() {
        assertEquals(
            QuickBookmarkAction.PromptAddSubscription,
            resolveQuickBookmarkAction(emptyList(), emptySet(), null, hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(emptyList(), setOf("u1"), null, hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(listOf(f1), emptySet(), null, hasFailedRemovals = true)
        )
    }

    @Test
    fun singleFolderTogglesDirectlyBetweenSaveAndRemove() {
        assertEquals(
            QuickBookmarkAction.SaveToFolder(f1),
            resolveQuickBookmarkAction(listOf(f1), emptySet(), null, hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.RemoveFromFolder(f1),
            resolveQuickBookmarkAction(listOf(f1), setOf("u1"), null, hasFailedRemovals = false)
        )
    }

    @Test
    fun multipleFoldersRequireDefaultAndHandleMultiFolderMembership() {
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(listOf(f1, f2), emptySet(), null, hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(listOf(f1, f2), emptySet(), "missing", hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.SaveToFolder(f2),
            resolveQuickBookmarkAction(listOf(f1, f2), emptySet(), "u2", hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.RemoveFromFolder(f2),
            resolveQuickBookmarkAction(listOf(f1, f2), setOf("u2"), "u2", hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(listOf(f1, f2), setOf("u1"), "u2", hasFailedRemovals = false)
        )
        assertEquals(
            QuickBookmarkAction.OpenMenu,
            resolveQuickBookmarkAction(listOf(f1, f2), setOf("u1", "u2"), "u2", hasFailedRemovals = false)
        )
    }
}
