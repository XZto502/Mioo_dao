package com.mioo.dao.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineForumFilterTest {

    @Test
    fun fromStoredFallsBackToAllOnUnknownOrNull() {
        assertEquals(TimelineForumFilterMode.ALL, TimelineForumFilterMode.fromStored(null))
        assertEquals(TimelineForumFilterMode.ALL, TimelineForumFilterMode.fromStored(""))
        assertEquals(TimelineForumFilterMode.ALL, TimelineForumFilterMode.fromStored("UNKNOWN"))
        assertEquals(TimelineForumFilterMode.INCLUDE, TimelineForumFilterMode.fromStored("INCLUDE"))
        assertEquals(TimelineForumFilterMode.EXCLUDE, TimelineForumFilterMode.fromStored("EXCLUDE"))
    }

    @Test
    fun normalizedStripsBlankPseudoBoardsAndDuplicates() {
        val raw = TimelineForumFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            forumIds = listOf(" 4 ", "-1", "-2", "", "40", "4", " 14 ")
        )
        val normalized = raw.normalized()
        assertEquals(TimelineForumFilterMode.INCLUDE, normalized.mode)
        assertEquals(listOf("4", "40", "14"), normalized.forumIds)
        assertTrue(normalized.isActive)

        val emptyInclude = TimelineForumFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            forumIds = listOf("-1", " ")
        ).normalized()
        assertEquals(TimelineForumFilter.NONE, emptyInclude)
        assertFalse(emptyInclude.isActive)

        val allWithIds = TimelineForumFilter(
            mode = TimelineForumFilterMode.ALL,
            forumIds = listOf("4", "40")
        ).normalized()
        assertEquals(TimelineForumFilter.NONE, allWithIds)
    }

    @Test
    fun matchesHandlesAllIncludeExcludeAndMissingFid() {
        val include = TimelineForumFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            forumIds = listOf("4", "40")
        )
        assertTrue(include.matches("4"))
        assertTrue(include.matches(" 40 "))
        assertFalse(include.matches("14"))
        assertFalse(include.matches(null))
        assertFalse(include.matches(""))

        val exclude = TimelineForumFilter(
            mode = TimelineForumFilterMode.EXCLUDE,
            forumIds = listOf("4", "40")
        )
        assertFalse(exclude.matches("4"))
        assertFalse(exclude.matches(" 40 "))
        assertTrue(exclude.matches("14"))
        assertTrue(exclude.matches(null))
        assertTrue(exclude.matches(""))

        assertTrue(TimelineForumFilter.NONE.matches("4"))
        assertTrue(TimelineForumFilter.NONE.matches(null))
    }

    @Test
    fun hideBoardFromTimelineTransitionsAllExcludeAndInclude() {
        val fromAll = TimelineForumFilter.NONE.hideBoardFromTimeline("4")
        assertEquals(
            TimelineForumFilter(TimelineForumFilterMode.EXCLUDE, listOf("4")),
            fromAll
        )

        val addSecond = fromAll.hideBoardFromTimeline("40")
        assertEquals(
            TimelineForumFilter(TimelineForumFilterMode.EXCLUDE, listOf("4", "40")),
            addSecond
        )
        assertEquals(addSecond, addSecond.hideBoardFromTimeline("4"))

        val includeTwo = TimelineForumFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            forumIds = listOf("4", "40")
        )
        val afterRemoveOne = includeTwo.hideBoardFromTimeline("4")
        assertEquals(
            TimelineForumFilter(TimelineForumFilterMode.INCLUDE, listOf("40")),
            afterRemoveOne
        )
        val afterRemoveLast = afterRemoveOne.hideBoardFromTimeline("40")
        assertEquals(TimelineForumFilter.NONE, afterRemoveLast)

        assertEquals(TimelineForumFilter.NONE, TimelineForumFilter.NONE.hideBoardFromTimeline("-1"))
    }

    @Test
    fun filterSelectableTimelineForumGroupsRemovesPseudoBoardsAndDuplicates() {
        val groups = listOf(
            ForumGroup(
                id = "0",
                name = "时间线",
                forums = listOf(
                    Forum(id = "-1", name = "时间线"),
                    Forum(id = "-2", name = "综合线")
                )
            ),
            ForumGroup(
                id = "1",
                name = "综合",
                forums = listOf(
                    Forum(id = " 4 ", name = "综合版1"),
                    Forum(id = "40", name = "欢乐恶搞")
                )
            ),
            ForumGroup(
                id = "2",
                name = "重复测试",
                forums = listOf(
                    Forum(id = "4", name = "综合版1")
                )
            )
        )
        val selectable = filterSelectableTimelineForumGroups(groups)
        assertEquals(1, selectable.size)
        assertEquals("1", selectable.first().id)
        assertEquals(listOf("4", "40"), selectable.first().forums.map { it.id })
    }

    @Test
    fun timelineIdHelpersMapAllTimelinesAndRejectInvalidIds() {
        assertEquals("-1", timelineForumId("1"))
        assertEquals("-2", timelineForumId("2"))
        assertEquals("-3", timelineForumId(" 3 "))

        assertEquals("1", timelineApiId("-1"))
        assertEquals("2", timelineApiId("-2"))
        assertEquals("3", timelineApiId("-3"))
        assertEquals("7", timelineApiId("-7"))

        assertTrue(isTimelineForumId("-1"))
        assertTrue(isTimelineForumId("-2"))
        assertTrue(isTimelineForumId("-3"))
        assertTrue(isTimelineForumId("-7"))

        assertEquals(null, timelineApiId("4"))
        assertEquals(null, timelineApiId("0"))
        assertEquals(null, timelineApiId("-0"))
        assertEquals(null, timelineApiId("-"))
        assertEquals(null, timelineApiId(""))
        assertEquals(null, timelineApiId(null))
        assertEquals(null, timelineApiId("abc"))

        assertFalse(isTimelineForumId("4"))
        assertFalse(isTimelineForumId("-0"))
        assertFalse(isTimelineForumId(null))
    }

    @Test
    fun supportsCustomTimelineFilterOnlyForGeneralTimeline() {
        assertTrue(supportsCustomTimelineFilter("-1"))
        assertTrue(supportsCustomTimelineFilter(" -1 "))

        assertFalse(supportsCustomTimelineFilter("-2"))
        assertFalse(supportsCustomTimelineFilter("-3"))
        assertFalse(supportsCustomTimelineFilter("-7"))
        assertFalse(supportsCustomTimelineFilter("4"))
        assertFalse(supportsCustomTimelineFilter(""))
        assertFalse(supportsCustomTimelineFilter(null))
    }
}
