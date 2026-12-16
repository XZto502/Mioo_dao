package com.mioo.dao.ui.navigation

import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.MonotonicFrameClock
import com.mioo.dao.ui.screens.forum.forumScrollToTopPreJumpIndex
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class HomeTabPagingTest {
    @Test fun roundedPixelMotionNeverReversesOrCorrectsAfterAColdFrame() = runBlocking(
        object : MonotonicFrameClock {
            var time = 0L
            var frame = 0
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                time += if (++frame == 15) 50_000_000L else 16_666_667L
                return onFrame(time)
            }
        }
    ) {
        for (distance in listOf(1080f, -1080f, 611.7f, -611.7f)) {
            val deltas = mutableListOf<Float>()
            val scope = object : ScrollScope {
                override fun scrollBy(pixels: Float): Float {
                    deltas += pixels
                    return pixels
                }
            }
            scope.animateHomeTabDistance(distance)
            assertTrue(deltas.all { it * distance > 0f })
            assertTrue(deltas.all { it == it.toInt().toFloat() })
            assertEquals(distance, deltas.sum(), 0.5f)
        }
    }

    private class Frames : MonotonicFrameClock {
        private var time = 0L
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            time += 16_666_667L
            return onFrame(time)
        }
    }

    private class Pages(initial: Float) : ScrollScope {
        var position = initial
        val frames = mutableListOf(initial)
        override fun scrollBy(pixels: Float): Float {
            val before = position
            position = (position + pixels).coerceIn(0f, 1080f)
            frames += position
            return position - before
        }
    }

    @Test fun boardToMoreAnimatesAcrossAllFourTabsWithoutAPreJump() = runBlocking(Frames()) {
        val pages = Pages(0f)
        pages.animateHomeTabDistance(1080f)
        assertEquals(1080f, pages.position, 0.1f)
        assertTrue(pages.frames.any { it in 1f..359f })
        assertTrue(pages.frames.any { it in 361f..719f })
        assertTrue(pages.frames.any { it in 721f..1079f })
        assertTrue(pages.frames.zipWithNext().all { (a, b) -> abs(b - a) < 360f })
    }

    @Test fun reverseAndMidwayRetargetingStartAtTheActualPosition() = runBlocking(Frames()) {
        for (initial in listOf(1080f, 612f)) {
            val pages = Pages(initial)
            pages.animateHomeTabDistance(-initial)
            assertEquals(0f, pages.position, 0.1f)
            assertTrue(pages.frames.size > 2)
            assertTrue(pages.frames.zipWithNext().all { (a, b) -> abs(b - a) < 360f })
        }
    }

    @Test fun tappingBoardTabFromAnotherTabSwitchesWithoutScrollingToTop() {
        for (tab in listOf(1, 2, 3)) {
            assertEquals(
                HomeTabTapAction.SwitchTab,
                resolveHomeTabTap(currentTabIndex = tab, tappedTabIndex = 0, drawerClosed = true)
            )
            assertEquals(
                HomeTabTapAction.SwitchTab,
                resolveHomeTabTap(currentTabIndex = tab, tappedTabIndex = 0, drawerClosed = false)
            )
        }
    }

    @Test fun retappingBoardTabScrollsToTopOnlyWhenDrawerIsClosed() {
        assertEquals(
            HomeTabTapAction.ScrollForumToTop,
            resolveHomeTabTap(currentTabIndex = 0, tappedTabIndex = 0, drawerClosed = true)
        )
        assertEquals(
            HomeTabTapAction.Ignore,
            resolveHomeTabTap(currentTabIndex = 0, tappedTabIndex = 0, drawerClosed = false)
        )
    }

    @Test fun retappingNonBoardTabsIsIgnored() {
        for (tab in listOf(1, 2, 3)) {
            assertEquals(
                HomeTabTapAction.Ignore,
                resolveHomeTabTap(currentTabIndex = tab, tappedTabIndex = tab, drawerClosed = true)
            )
        }
    }

    @Test fun forumScrollToTopPreJumpsOnlyPastThreshold() {
        assertNull(forumScrollToTopPreJumpIndex(0))
        assertNull(forumScrollToTopPreJumpIndex(1))
        assertNull(forumScrollToTopPreJumpIndex(12))
        assertEquals(12, forumScrollToTopPreJumpIndex(13))
        assertEquals(12, forumScrollToTopPreJumpIndex(80))
    }
}
