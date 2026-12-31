package com.mioo.dao.ui.components

import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TIMELINE_FORUM_ID
import com.mioo.dao.ui.screens.forum.shouldRefreshAfterCreateThread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostBoardPickerTest {

    private val sampleGroups = listOf(
        ForumGroup(
            id = "0",
            name = "时间线",
            forums = listOf(Forum(id = TIMELINE_FORUM_ID, name = "时间线"))
        ),
        ForumGroup(
            id = "1",
            name = "综合",
            forums = listOf(
                Forum(id = "4", name = "综合版1"),
                Forum(id = "40", name = "欢乐恶搞")
            )
        )
    )

    @Test
    fun isPostableBoardIdRejectsBlankLegacyAndPseudoBoards() {
        assertFalse(isPostableBoardId(null))
        assertFalse(isPostableBoardId(""))
        assertFalse(isPostableBoardId("   "))
        assertFalse(isPostableBoardId("-1"))
        assertFalse(isPostableBoardId("-2"))
        assertFalse(isPostableBoardId(LEGACY_POST_DRAFT_TARGET_ID))

        assertTrue(isPostableBoardId("4"))
        assertTrue(isPostableBoardId(" 40 "))
    }

    @Test
    fun resolveInitialPostBoardHandlesRealBoardTimelineAndDrafts() {
        assertEquals(
            PostBoardTarget(id = "4", name = "综合版1"),
            resolveInitialPostBoard(
                draft = null,
                currentForumId = "4",
                currentForumName = "综合1",
                forumGroups = sampleGroups
            )
        )

        assertNull(
            resolveInitialPostBoard(
                draft = null,
                currentForumId = TIMELINE_FORUM_ID,
                currentForumName = "时间线",
                forumGroups = sampleGroups
            )
        )

        val draftWithKnownBoard = DraftEntity(
            type = DraftEntity.TYPE_POST,
            targetId = "40",
            targetName = "旧名字",
            content = "hello"
        )
        assertEquals(
            PostBoardTarget(id = "40", name = "欢乐恶搞"),
            resolveInitialPostBoard(
                draft = draftWithKnownBoard,
                currentForumId = TIMELINE_FORUM_ID,
                currentForumName = "时间线",
                forumGroups = sampleGroups
            )
        )

        val draftWithUnknownBoard = DraftEntity(
            type = DraftEntity.TYPE_POST,
            targetId = "99",
            targetName = "未知版",
            content = "hello"
        )
        assertEquals(
            PostBoardTarget(id = "99", name = "未知版"),
            resolveInitialPostBoard(
                draft = draftWithUnknownBoard,
                currentForumId = TIMELINE_FORUM_ID,
                currentForumName = "时间线",
                forumGroups = sampleGroups
            )
        )

        val legacyDraft = DraftEntity(
            type = DraftEntity.TYPE_POST,
            targetId = LEGACY_POST_DRAFT_TARGET_ID,
            targetName = "草稿",
            content = "hello"
        )
        assertEquals(
            PostBoardTarget(id = "4", name = "综合版1"),
            resolveInitialPostBoard(
                draft = legacyDraft,
                currentForumId = "4",
                currentForumName = "综合版1",
                forumGroups = sampleGroups
            )
        )
        assertNull(
            resolveInitialPostBoard(
                draft = legacyDraft,
                currentForumId = TIMELINE_FORUM_ID,
                currentForumName = "时间线",
                forumGroups = sampleGroups
            )
        )
    }

    @Test
    fun resolvePostBoardDisplayNameUsesCatalogFallbackAndEmptyForInvalidId() {
        assertEquals("综合版1", resolvePostBoardDisplayName("4", "旧名", sampleGroups))
        assertEquals("自定义名", resolvePostBoardDisplayName("99", "自定义名", sampleGroups))
        assertEquals("板块 99", resolvePostBoardDisplayName("99", "", sampleGroups))
        assertEquals("", resolvePostBoardDisplayName(TIMELINE_FORUM_ID, "时间线", sampleGroups))
    }

    @Test
    fun resolveDraftStorageTargetMapsInvalidBoardToLegacyFallback() {
        assertEquals(
            PostBoardTarget(id = "4", name = "综合版1"),
            resolveDraftStorageTarget("4", "综合版1")
        )
        assertEquals(
            PostBoardTarget(id = LEGACY_POST_DRAFT_TARGET_ID, name = UNASSIGNED_POST_DRAFT_BOARD_NAME),
            resolveDraftStorageTarget("", "")
        )
        assertEquals(
            PostBoardTarget(id = LEGACY_POST_DRAFT_TARGET_ID, name = UNASSIGNED_POST_DRAFT_BOARD_NAME),
            resolveDraftStorageTarget(TIMELINE_FORUM_ID, "时间线")
        )
        assertEquals(
            PostBoardTarget(id = LEGACY_POST_DRAFT_TARGET_ID, name = UNASSIGNED_POST_DRAFT_BOARD_NAME),
            resolveDraftStorageTarget(LEGACY_POST_DRAFT_TARGET_ID, "草稿")
        )
    }

    @Test
    fun filterPostDraftsForBoardFiltersWhenSelectedAndShowsAllOtherwise() {
        val drafts = listOf(
            DraftEntity(id = 1, type = DraftEntity.TYPE_POST, targetId = "4", targetName = "综合版1", content = "a"),
            DraftEntity(id = 2, type = DraftEntity.TYPE_POST, targetId = "40", targetName = "欢乐恶搞", content = "b")
        )
        assertEquals(listOf(1L), filterPostDraftsForBoard(drafts, "4").map { it.id })
        assertEquals(listOf(1L, 2L), filterPostDraftsForBoard(drafts, "").map { it.id })
        assertEquals(listOf(1L, 2L), filterPostDraftsForBoard(drafts, TIMELINE_FORUM_ID).map { it.id })
    }

    @Test
    fun resolvePostableBoardPinnedForumsPreservesOrderAndDeduplicates() {
        val forumById = mapOf(
            "4" to Forum(id = "4", name = "综合版1"),
            "40" to Forum(id = "40", name = "欢乐恶搞")
        )
        val result = resolvePostableBoardPinnedForums(
            pinnedForums = listOf(TIMELINE_FORUM_ID, " 40 ", "999", "4", "40"),
            forumById = forumById
        )
        assertEquals(listOf("40", "4"), result.map { it.id })
    }

    @Test
    fun shouldRefreshAfterCreateThreadMatchesTargetAndTimeline() {
        assertTrue(shouldRefreshAfterCreateThread(targetForumId = "4", currentForumId = "4"))
        assertTrue(shouldRefreshAfterCreateThread(targetForumId = "4", currentForumId = TIMELINE_FORUM_ID))
        assertFalse(shouldRefreshAfterCreateThread(targetForumId = "4", currentForumId = "40"))
    }
}
