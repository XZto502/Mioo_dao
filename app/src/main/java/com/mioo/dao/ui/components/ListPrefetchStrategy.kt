package com.mioo.dao.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import androidx.compose.foundation.lazy.layout.NestedPrefetchScope

/**
 * Prefetches [aheadCount] upcoming items in the scroll direction and cancels stale
 * handles when items become visible or scroll reverses.
 *
 * When [warmFirstViewport] is enabled, schedules [aheadCount] items after the first
 * valid scrollable viewport while idle at the top so the initial scroll does not
 * perform first-time prefetch scheduling on the first scroll frame.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ListPrefetchStrategy(
    private val aheadCount: Int = 2,
    warmFirstViewport: Boolean = false
) : LazyListPrefetchStrategy {
    private val activeHandles = ArrayList<Pair<Int, LazyLayoutPrefetchState.PrefetchHandle>>(aheadCount.coerceAtLeast(0))
    private var warmPending = warmFirstViewport
    private var lastDirection = 0

    override fun LazyListPrefetchScope.onScroll(delta: Float, layoutInfo: LazyListLayoutInfo) {
        if (delta == 0f) return
        warmPending = false
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) {
            cancelAll()
            return
        }
        val total = layoutInfo.totalItemsCount
        if (total <= 0) {
            cancelAll()
            return
        }
        val startIdx: Int
        val endIdx: Int
        if (delta < 0f) {
            val last = visible.last().index
            startIdx = last + 1
            endIdx = minOf(last + aheadCount, total - 1)
        } else {
            val first = visible.first().index
            startIdx = maxOf(first - aheadCount, 0)
            endIdx = first - 1
        }
        val direction = if (delta < 0f) 1 else -1
        val reversed = lastDirection == -direction
        lastDirection = direction
        // Avoid scheduling two new compositions alongside gesture hand-off.
        // The next scroll delta fills the rest of the window if the drag continues.
        if (reversed && startIdx < endIdx) {
            val nearest = if (direction > 0) startIdx else endIdx
            scheduleRange(nearest, nearest)
        } else {
            scheduleRange(startIdx, endIdx, backwards = direction < 0)
        }
    }

    override fun LazyListPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyListLayoutInfo) {
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) {
            cancelAll()
            return
        }
        val firstItem = visible.first()
        val lastItem = visible.last()
        val first = firstItem.index
        val last = lastItem.index
        val total = layoutInfo.totalItemsCount
        if (activeHandles.isNotEmpty()) {
            for (i in activeHandles.lastIndex downTo 0) {
                val (idx, handle) = activeHandles[i]
                if (idx in first..last || idx >= total) {
                    handle.cancel()
                    activeHandles.removeAt(i)
                }
            }
        }
        if (!warmPending || aheadCount <= 0) return
        if (layoutInfo.reverseLayout) return
        if (layoutInfo.viewportEndOffset <= 0 || lastItem.offset + lastItem.size <= 0) return
        if (last >= total - 1) return
        if (first != 0 || firstItem.offset != 0) return
        val startIdx = last + 1
        val endIdx = minOf(last + aheadCount, total - 1)
        if (startIdx > endIdx) return
        warmPending = false
        scheduleRange(startIdx, endIdx)
    }

    override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) = Unit

    private fun LazyListPrefetchScope.scheduleRange(startIdx: Int, endIdx: Int, backwards: Boolean = false) {
        if (startIdx > endIdx) {
            cancelAll()
            return
        }
        for (i in activeHandles.lastIndex downTo 0) {
            val (idx, handle) = activeHandles[i]
            if (idx < startIdx || idx > endIdx) {
                handle.cancel()
                activeHandles.removeAt(i)
            }
        }
        // After reversing, the next card is immediately before the first visible
        // card. Give it the first available prefetch slot in a short frame.
        for (offset in 0..(endIdx - startIdx)) {
            val idx = if (backwards) endIdx - offset else startIdx + offset
            var exists = false
            for (i in activeHandles.indices) {
                if (activeHandles[i].first == idx) {
                    exists = true
                    break
                }
            }
            if (!exists) {
                activeHandles.add(idx to schedulePrefetch(idx))
            }
        }
    }

    private fun cancelAll() {
        for (i in activeHandles.indices) {
            activeHandles[i].second.cancel()
        }
        activeHandles.clear()
    }
}
