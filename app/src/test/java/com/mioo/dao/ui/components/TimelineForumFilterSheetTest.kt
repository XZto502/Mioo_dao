package com.mioo.dao.ui.components

import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineForumFilterSheetTest {

    @Test
    fun shortLabelFormatsActiveModes() {
        assertEquals("", timelineFilterShortLabel(TimelineForumFilter.NONE))
        assertEquals(
            "仅看 2",
            timelineFilterShortLabel(TimelineForumFilter(TimelineForumFilterMode.INCLUDE, listOf("4", "40")))
        )
        assertEquals(
            "屏蔽 1",
            timelineFilterShortLabel(TimelineForumFilter(TimelineForumFilterMode.EXCLUDE, listOf("14")))
        )
    }

    @Test
    fun summaryResolvesNamesAndTruncatesWithFallback() {
        val map = mapOf("4" to "综合版1", "40" to "欢乐恶搞")
        assertEquals("当前显示全部板块的串", timelineFilterSummary(TimelineForumFilter.NONE, map))

        val include = TimelineForumFilter(TimelineForumFilterMode.INCLUDE, listOf("4", "999"))
        assertEquals("仅显示：综合版1、板块 999", timelineFilterSummary(include, map))

        val many = TimelineForumFilter(
            TimelineForumFilterMode.EXCLUDE,
            listOf("4", "40", "1", "2", "3", "5", "6")
        )
        assertEquals(
            "不显示：综合版1、欢乐恶搞、板块 1、板块 2、板块 3、板块 5 等 7 个板块",
            timelineFilterSummary(many, map, maxNames = 6)
        )
    }

    @Test
    fun filterGroupsByQueryMatchesGroupOrForum() {
        val groups = listOf(
            ForumGroup(
                id = "1",
                name = "综合",
                forums = listOf(Forum(id = "4", name = "综合版1"), Forum(id = "40", name = "欢乐恶搞"))
            ),
            ForumGroup(
                id = "2",
                name = "游戏",
                forums = listOf(Forum(id = "17", name = "游戏综合", showName = "Game"))
            )
        )
        assertEquals(2, filterGroupsByQuery(groups, "").size)
        val byForum = filterGroupsByQuery(groups, "恶搞")
        assertEquals(1, byForum.size)
        assertEquals(listOf("40"), byForum.first().forums.map { it.id })

        val byGroup = filterGroupsByQuery(groups, "综合")
        assertEquals(2, byGroup.size)
        assertEquals(2, byGroup.first().forums.size)
    }

    @Test
    fun toggleGroupSelectionAndOrphanAndDraftOrder() {
        val groupIds = listOf("4", "40")
        assertEquals(setOf("4", "40"), toggleGroupSelection(setOf("4"), groupIds))
        assertEquals(emptySet<String>(), toggleGroupSelection(setOf("4", "40"), groupIds))

        val groups = listOf(
            ForumGroup(id = "1", name = "综合", forums = listOf(Forum(id = "4", name = "综合版1")))
        )
        assertEquals(listOf("999"), resolveOrphanSelectedForums(setOf("4", "999"), groups))

        val draft = buildDraftFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            includeIds = setOf("999", "40", "4"),
            excludeIds = setOf("14"),
            canonicalOrder = listOf("4", "14", "40")
        )
        assertEquals(TimelineForumFilterMode.INCLUDE, draft.mode)
        assertEquals(listOf("4", "40", "999"), draft.forumIds)
    }

    @Test
    fun dragDismissThresholdChecksDistanceAndVelocity() {
        assertFalse(
            shouldDismissFilterSheetByDrag(
                offsetPx = 60f,
                velocityPxPerSec = 200f,
                sheetHeightPx = 1000f,
                maxDistanceThresholdPx = 300f,
                velocityThresholdPxPerSec = 1500f
            )
        )
        assertTrue(
            shouldDismissFilterSheetByDrag(
                offsetPx = 250f,
                velocityPxPerSec = 0f,
                sheetHeightPx = 1000f,
                maxDistanceThresholdPx = 300f,
                velocityThresholdPxPerSec = 1500f
            )
        )
        assertTrue(
            shouldDismissFilterSheetByDrag(
                offsetPx = 20f,
                velocityPxPerSec = 1600f,
                sheetHeightPx = 1000f,
                maxDistanceThresholdPx = 300f,
                velocityThresholdPxPerSec = 1500f
            )
        )
        assertTrue(
            shouldDismissFilterSheetByDrag(
                offsetPx = 300f,
                velocityPxPerSec = 0f,
                sheetHeightPx = 0f,
                maxDistanceThresholdPx = 300f,
                velocityThresholdPxPerSec = 1500f
            )
        )
    }
}
