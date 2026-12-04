package com.mioo.dao.ui.components

import com.mioo.dao.ui.screens.thread.CreatorButtonScrollTracker
import com.mioo.dao.ui.screens.thread.LastVisibleReadingPosition
import com.mioo.dao.ui.screens.thread.computeTailClearanceScrollPx
import com.mioo.dao.ui.screens.thread.isInReplyBarTailZone
import com.mioo.dao.ui.screens.thread.replyBarSlideDurationMs
import com.mioo.dao.ui.screens.thread.readingLazyIndex
import com.mioo.dao.ui.screens.thread.resolveReadingIndex
import com.mioo.dao.ui.screens.thread.shouldLoadPreviousAtEdge
import com.mioo.dao.ui.screens.thread.shouldRevealReadingList
import com.mioo.dao.ui.screens.thread.resolveWindowReadingIndex
import com.mioo.dao.ui.screens.thread.loadedPageJumpIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPositionTest {
    @Test fun savingUsesTheLiveAnchorOrLastPositionAfterLayoutLeaves() {
        val progress = LastVisibleReadingPosition()
        assertEquals(null, progress.resolve(null, 0))

        progress.record(12345L, 18)
        progress.record(null, 0)
        assertEquals(12345L to 18, progress.resolve(null, 0))
        assertEquals(12346L to 31, progress.resolve(12346L, 31))

        progress.record(12346L, 31)
        assertEquals(12346L to 31, progress.resolve(null, 0))
    }

    @Test fun loadedPageCanBeTargetedWithoutWaitingForAppendOrRefresh() {
        assertEquals(24, loadedPageJumpIndex(3, 2, false) { 23 })
        assertEquals(0, readingLazyIndex(loadedPageJumpIndex(2, 2, false) { 0 }!!, false))
    }

    @Test fun replacingPageNeverUsesStaleRowsAndFirstPageSkipsReplyScan() {
        assertEquals(null, loadedPageJumpIndex(3, 1, true) { error("Must not scan stale rows") })
        assertEquals(0, loadedPageJumpIndex(1, 1, false) { error("OP needs no scan") })
        assertEquals(null, loadedPageJumpIndex(1, 2, false) { -1 })
        assertEquals(null, loadedPageJumpIndex(4, 1, false) { -1 })
    }
    @Test fun jumpToShortLastPageStartsAtItsReplyWithinThePreparedWindow() {
        assertEquals(4, resolveWindowReadingIndex(null, "op",
            listOf("9999999", "last"), listOf("9999999", "a", "b", "last"), 0, 3))
    }

    @Test fun resumeUsesFloorIdentityAfterAdjacentPagesAndFiltersChangeIndexes() {
        val window = listOf("earlier", "a", "saved", "next")
        assertEquals(3, resolveWindowReadingIndex("saved", "op", listOf("a", "saved"), window, 19, 2))
        assertEquals(3, resolveWindowReadingIndex(null, "op", listOf("a", "saved"), window, 2, 2))
        assertEquals(0, resolveWindowReadingIndex("op", "op", listOf("a"), window, 0, 1))
        assertEquals(0, resolveWindowReadingIndex(null, "op", listOf("a"), window, 0, 1))
    }

    @Test fun shortThirdPageCanLoadEarlierRepliesWithoutAnyListMovement() {
        assertTrue(shouldLoadPreviousAtEdge(12f, true, false, 3, false, false))
        assertFalse(shouldLoadPreviousAtEdge(-12f, true, false, 3, false, false))
        assertFalse(shouldLoadPreviousAtEdge(12f, false, false, 3, false, false))
        assertFalse(shouldLoadPreviousAtEdge(12f, true, true, 3, false, false))
        assertFalse(shouldLoadPreviousAtEdge(12f, true, false, 1, false, false))
        assertFalse(shouldLoadPreviousAtEdge(12f, true, false, 3, true, false))
        assertFalse(shouldLoadPreviousAtEdge(12f, true, false, 3, false, true))
    }

    @Test fun laterPagesOmitTheMainPostExactlyOnce() {
        assertEquals(1, readingLazyIndex(1, true))
        assertEquals(0, readingLazyIndex(1, false))
        assertEquals(18, readingLazyIndex(19, false))
        assertEquals(0, readingLazyIndex(0, false))
    }

    @Test fun floorIdentitySurvivesFilteringOrEarlierInsertions() {
        assertEquals(2, resolveReadingIndex("b", "op", listOf("a", "b", "c"), 10))
        assertEquals(1, resolveReadingIndex("b", "op", listOf("b", "c"), 10))
        assertEquals(3, resolveReadingIndex("b", "op", listOf("new", "a", "b"), 1))
        assertEquals(0, resolveReadingIndex("op", "op", listOf("a"), 10))
        assertEquals(4, resolveReadingIndex("removed", "op", listOf("a"), 4))
    }

    @Test fun creatorButtonSinksOnUpwardSwipeAndReturnsOnDownwardSwipe() {
        val tracker = CreatorButtonScrollTracker(hideDistancePx = 36f, showDistancePx = 16f)
        // Tiny upward jitter stays visible
        assertTrue(tracker.onDrag(-20f, currentVisible = true))
        // Crossing hideDistance sinks the button
        assertFalse(tracker.onDrag(-20f, currentVisible = true))
        // Continuing upward stays hidden
        assertFalse(tracker.onDrag(-25f, currentVisible = false))
        // Tiny downward reverse stays hidden until threshold, then immediately restores
        assertFalse(tracker.onDrag(10f, currentVisible = false))
        assertTrue(tracker.onDrag(8f, currentVisible = false))
        // At top edge, any downward swipe restores immediately
        assertFalse(tracker.onDrag(-40f, currentVisible = true))
        assertTrue(tracker.onDrag(4f, currentVisible = false, atTop = true))
    }

    @Test fun quotePrefetchWindowPrioritizesAnchorAndFillsBackward() {
        val posts = (0..19).toList()
        assertEquals(emptyList<Int>(), com.mioo.dao.ui.screens.thread.selectQuotePrefetchWindow(posts, 5, 0))
        assertEquals((0..13).toList(), com.mioo.dao.ui.screens.thread.selectQuotePrefetchWindow(posts, 0, 14))
        assertEquals((10..19).toList() + listOf(9, 8, 7, 6), com.mioo.dao.ui.screens.thread.selectQuotePrefetchWindow(posts, 10, 14))
        assertEquals(listOf(19) + (18 downTo 6).toList(), com.mioo.dao.ui.screens.thread.selectQuotePrefetchWindow(posts, 99, 14))
    }

    @Test fun bottomEdgeOverscrollDoesNotHideReplyBarAndTailClearanceShiftsOverlap() {
        val tracker = CreatorButtonScrollTracker(hideDistancePx = 36f, showDistancePx = 16f)
        // Upward drag at bottom edge never hides visible bar
        assertTrue(tracker.onDrag(-80f, currentVisible = true, atBottom = true))

        // At last page with tail visible and overlapping the rising reply bar by 140px
        assertEquals(
            140f,
            computeTailClearanceScrollPx(
                lastVisibleIndex = 19,
                totalItemsCount = 20,
                lastItemBottomPx = 2200,
                viewportEndOffsetPx = 2300,
                replyBarHeightPx = 220,
                clearanceGapPx = 20,
                isLastPage = true,
                canScrollForward = true
            )
        )
        // No scroll needed when tail already sits above reply bar or mid-thread
        assertEquals(
            0f,
            computeTailClearanceScrollPx(
                lastVisibleIndex = 19,
                totalItemsCount = 20,
                lastItemBottomPx = 2000,
                viewportEndOffsetPx = 2300,
                replyBarHeightPx = 220,
                clearanceGapPx = 20,
                isLastPage = true,
                canScrollForward = true
            )
        )
        assertEquals(
            0f,
            computeTailClearanceScrollPx(
                lastVisibleIndex = 10,
                totalItemsCount = 20,
                lastItemBottomPx = 2200,
                viewportEndOffsetPx = 2300,
                replyBarHeightPx = 220,
                clearanceGapPx = 20,
                isLastPage = true,
                canScrollForward = true
            )
        )
    }

    @Test fun creatorReplyStyleDefaultsToFullscreenAndParsesStoredValues() {
        assertEquals(
            com.mioo.dao.data.model.CreatorReplyStyle.FULLSCREEN,
            com.mioo.dao.data.model.CreatorReplyStyle.fromStored(null)
        )
        assertEquals(
            com.mioo.dao.data.model.CreatorReplyStyle.FULLSCREEN,
            com.mioo.dao.data.model.CreatorReplyStyle.fromStored("UNKNOWN")
        )
        assertEquals(
            com.mioo.dao.data.model.CreatorReplyStyle.COMPACT_BAR,
            com.mioo.dao.data.model.CreatorReplyStyle.fromStored("COMPACT_BAR")
        )
    }

    @Test fun tailZoneAndProportionalReversalKeepRepeatedScrollConsistent() {
        assertFalse(isInReplyBarTailZone(isLastPage = true, canScrollForward = true, tailItemVisible = false))
        assertFalse(isInReplyBarTailZone(isLastPage = false, canScrollForward = true, tailItemVisible = true))
        assertTrue(isInReplyBarTailZone(isLastPage = true, canScrollForward = true, tailItemVisible = true))
        assertTrue(isInReplyBarTailZone(isLastPage = false, canScrollForward = false, tailItemVisible = false))

        assertEquals(0, replyBarSlideDurationMs(0f, 0f))
        assertEquals(420, replyBarSlideDurationMs(0f, 1f))
        assertEquals(440, replyBarSlideDurationMs(1f, 0f))
        assertEquals(220, replyBarSlideDurationMs(0.5f, 0f))
        assertEquals(120, replyBarSlideDurationMs(0.1f, 0f))

        val tracker = CreatorButtonScrollTracker(hideDistancePx = 36f, showDistancePx = 16f)
        // Repeated mid-thread up/down cycles alternate predictably
        repeat(3) {
            assertFalse(tracker.onDrag(-40f, currentVisible = true, atBottom = false))
            assertTrue(tracker.onDrag(20f, currentVisible = false, atBottom = false))
        }
        // In the tail zone, repeated upward drags never hide the bar
        repeat(3) {
            assertTrue(tracker.onDrag(-60f, currentVisible = true, atBottom = true))
        }
    }

    @Test fun readingListStaysHiddenUntilAnchorRestoresThenRemainsVisibleAcrossPrepends() {
        assertFalse(shouldRevealReadingList(false, false, null, false))
        assertFalse(shouldRevealReadingList(true, false, 12, false))
        assertTrue(shouldRevealReadingList(true, false, null, false))
        assertTrue(shouldRevealReadingList(true, false, 12, true))
        assertTrue(shouldRevealReadingList(true, true, 12, false))
        assertFalse(shouldRevealReadingList(false, true, null, true))
    }
}
