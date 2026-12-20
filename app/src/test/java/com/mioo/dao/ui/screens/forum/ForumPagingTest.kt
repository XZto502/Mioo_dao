package com.mioo.dao.ui.screens.forum

import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.ui.components.toFilteredThreadListItems
import com.mioo.dao.utils.KeywordMatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class ForumPagingTest {
    @Test fun cachedPageDoesNotPaintBeforeNetworkFinishes() = runBlocking {
        val network = CompletableDeferred<Unit>()
        val painted = mutableListOf<List<Int>>()
        val job = launch {
            flow {
                emit(listOf(1, 2))
                network.await()
                emit(listOf(3, 1))
            }.settledForumPage().toList(painted)
        }
        yield()
        assertTrue(painted.isEmpty())
        network.complete(Unit)
        job.join()
        assertEquals(listOf(listOf(3, 1)), painted)
    }

    @Test fun offlineCachedResultIsRetained() = runBlocking {
        assertEquals(listOf(listOf(1)), flow { emit(listOf(1)) }.settledForumPage().toList())
    }

    @Test fun cancelledBoardRequestNeverPublishesItsCache() = runBlocking {
        val painted = mutableListOf<List<Int>>()
        val job = launch {
            flow {
                emit(listOf(1))
                CompletableDeferred<Unit>().await()
            }.settledForumPage().toList(painted)
        }
        yield()
        job.cancelAndJoin()
        assertTrue(painted.isEmpty())
    }

    @Test fun coldStartCacheFirstFlowEmitsCacheBeforeNetworkFinishes() = runBlocking {
        val network = CompletableDeferred<Unit>()
        val painted = mutableListOf<List<Int>>()
        val job = launch {
            flow {
                emit(listOf(1, 2))
                network.await()
                emit(listOf(3, 1))
            }.toList(painted)
        }
        yield()
        assertEquals(listOf(listOf(1, 2)), painted)
        network.complete(Unit)
        job.join()
        assertEquals(listOf(listOf(1, 2), listOf(3, 1)), painted)
    }

    @Test fun coldStartCacheFirstFlowCompletesWithSingleOfflineEmission() = runBlocking {
        val painted = flow { emit(listOf(1)) }.toList()
        assertEquals(listOf(listOf(1)), painted)
    }

    @Test fun coldStartCacheFirstFlowStopsEmittingAfterCancellation() = runBlocking {
        val network = CompletableDeferred<Unit>()
        val painted = mutableListOf<List<Int>>()
        val job = launch {
            flow {
                emit(listOf(1))
                network.await()
                emit(listOf(2))
            }.toList(painted)
        }
        yield()
        job.cancelAndJoin()
        network.complete(Unit)
        assertEquals(listOf(listOf(1)), painted)
    }

    @Test fun bumpedThreadsUpdateInPlaceInsteadOfMovingToTheEnd() {
        val old = listOf(1 to "old", 2 to "old", 3 to "old")
        val next = listOf(2 to "new", 4 to "new", 4 to "latest")
        assertEquals(listOf(1 to "old", 2 to "new", 3 to "old", 4 to "latest"),
            appendForumPage(old, next) { it.first })
    }
    @Test fun boardProjectionReusesOnlyUnchangedRowsAndPreservesFiltering() {
        val first = Thread(id = 1, content = "first")
        val bumped = Thread(id = 2, content = "original")
        val hidden = Thread(id = 3, content = "contains muted")
        val initial = listOf(first, bumped, hidden)
        val keywords = KeywordMatcher.build(listOf("muted"))
        val projection = ForumThreadRows(keywordMatcher = keywords)
        val before = projection.build(initial)

        val next = appendForumPage(initial, listOf(
            bumped.copy(content = "edited", replyCount = 20),
            hidden.copy(content = "visible now"),
            Thread(id = 4, content = "also MUTED"),
            Thread(id = 5, content = "new")
        )) { it.id }
        val after = projection.build(next)
        assertEquals(next.toFilteredThreadListItems(emptySet(), emptySet(), keywords), after)
        assertEquals(listOf(1L, 2L, 3L, 5L), after.map { it.id })
        assertSame(before.first(), after.first())
        assertNotSame(before[1], after[1])

        val withNewRules = ForumThreadRows(blockedThreads = setOf("1")).build(next)
        assertEquals(listOf(2L, 3L, 4L, 5L), withNewRules.map { it.id })
    }

    @Test fun timelineForumFilterAppliesOnlyWhenEnabledAndResetsProjectionOnModeToggle() {
        val threads = listOf(
            Thread(id = 1, fid = 4L, content = "board 4"),
            Thread(id = 2, fid = 40L, content = "board 40"),
            Thread(id = 3, fid = 14L, content = "board 14"),
            Thread(id = 4, fid = null, content = "no fid")
        )
        val includeFilter = TimelineForumFilter(
            mode = TimelineForumFilterMode.INCLUDE,
            forumIds = listOf("4", "14")
        )
        val projection = ForumThreadRows(
            blockedThreads = setOf("3"),
            timelineForumFilter = includeFilter
        )
        val timelineRows = projection.build(threads, applyTimelineFilter = true)
        assertEquals(listOf(1L), timelineRows.map { it.id })

        val boardRows = projection.build(threads, applyTimelineFilter = false)
        assertEquals(listOf(1L, 2L, 4L), boardRows.map { it.id })

        val excludeFilter = TimelineForumFilter(
            mode = TimelineForumFilterMode.EXCLUDE,
            forumIds = listOf("40")
        )
        val excluded = ForumThreadRows(timelineForumFilter = excludeFilter)
            .build(threads, applyTimelineFilter = true)
        assertEquals(listOf(1L, 3L, 4L), excluded.map { it.id })
    }

    @Test fun filteredEmptyHintDistinguishesTimelineFilterAndBlockRules() {
        assertEquals(
            "这些串未命中当前时间线板块筛选或已被屏蔽",
            resolveFilteredEmptyHint(isTimeline = true, timelineFilterActive = true, reachedSkipCap = false)
        )
        assertEquals(
            "连续多页没有符合当前时间线板块筛选的串",
            resolveFilteredEmptyHint(isTimeline = true, timelineFilterActive = true, reachedSkipCap = true)
        )
        assertEquals(
            "这些串都被屏蔽规则挡住了",
            resolveFilteredEmptyHint(isTimeline = false, timelineFilterActive = true, reachedSkipCap = false)
        )
        assertEquals(
            "连续多页都被屏蔽规则挡住了",
            resolveFilteredEmptyHint(isTimeline = true, timelineFilterActive = false, reachedSkipCap = true)
        )
    }
}
