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
 */
@OptIn(ExperimentalFoundationApi::class)
internal class ListPrefetchStrategy(
    private val aheadCount: Int = 2
) : LazyListPrefetchStrategy {
    private val activeHandles = ArrayList<Pair<Int, LazyLayoutPrefetchState.PrefetchHandle>>(aheadCount)

    override fun LazyListPrefetchScope.onScroll(delta: Float, layoutInfo: LazyListLayoutInfo) {
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isEmpty() || delta == 0f) return
        val total = layoutInfo.totalItemsCount
        if (total <= 0) return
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
        for (idx in startIdx..endIdx) {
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

    override fun LazyListPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyListLayoutInfo) {
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isEmpty() || activeHandles.isEmpty()) return
        val first = visible.first().index
        val last = visible.last().index
        val total = layoutInfo.totalItemsCount
        for (i in activeHandles.lastIndex downTo 0) {
            val (idx, handle) = activeHandles[i]
            if (idx in first..last || idx >= total) {
                handle.cancel()
                activeHandles.removeAt(i)
            }
        }
    }

    override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) = Unit

    private fun cancelAll() {
        for (i in activeHandles.indices) {
            activeHandles[i].second.cancel()
        }
        activeHandles.clear()
    }
}
