package com.mioo.dao.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalFoundationApi::class)
class ListPrefetchStrategyTest {
    private val scheduled = mutableListOf<Int>()
    private val scope = object : LazyListPrefetchScope {
        private val state = LazyLayoutPrefetchState()
        override fun schedulePrefetch(index: Int): LazyLayoutPrefetchState.PrefetchHandle {
            scheduled.add(index)
            return state.schedulePrefetch(index)
        }
    }

    private fun layout(total: Int, indices: IntRange) = object : LazyListLayoutInfo {
        override val totalItemsCount = total
        override val viewportStartOffset = 0
        override val viewportEndOffset = 200
        override val visibleItemsInfo = indices.map { i ->
            object : LazyListItemInfo {
                override val index = i
                override val key = i
                override val offset = (i - indices.first) * 100
                override val size = 100
            }
        }
    }

    @Test
    fun firstBoardLayoutSkipsLoadingAndReusesRequestsOnFirstDrag() {
        with(ListPrefetchStrategy(warmFirstViewport = true)) {
            scope.onVisibleItemsUpdated(layout(1, 0..0))
            assertEquals(emptyList<Int>(), scheduled)
            val first = layout(8, 0..1)
            scope.onVisibleItemsUpdated(first)
            assertEquals(listOf(2, 3), scheduled)
            scope.onVisibleItemsUpdated(first)
            scope.onScroll(-10f, first)
            assertEquals(listOf(2, 3), scheduled)
            scope.onVisibleItemsUpdated(layout(8, 1..2))
            scope.onScroll(-10f, layout(8, 1..2))
            scope.onScroll(10f, layout(8, 1..2))
            assertEquals(listOf(2, 3, 4, 0), scheduled)
        }
    }

    @Test
    fun reversalRequestsNearestCardFirstAndReusesOverlappingRequests() {
        with(ListPrefetchStrategy(aheadCount = 2)) {
            scope.onScroll(-30f, layout(12, 4..5))
            scope.onScroll(10f, layout(12, 4..5))
            assertEquals(listOf(6, 7, 3), scheduled)
            scope.onScroll(10f, layout(12, 4..5))
            scope.onVisibleItemsUpdated(layout(12, 3..4))
            scope.onScroll(10f, layout(12, 3..4))
            assertEquals(listOf(6, 7, 3, 2, 1), scheduled)
            scope.onScroll(-10f, layout(12, 3..4))
            assertEquals(listOf(6, 7, 3, 2, 1, 5), scheduled)
            scope.onScroll(-10f, layout(12, 3..4))
            assertEquals(listOf(6, 7, 3, 2, 1, 5, 6), scheduled)
        }
    }

    @Test
    fun respectsEndOfListAndDoesNotWarmRestoredOrDetailLists() {
        with(ListPrefetchStrategy()) { scope.onVisibleItemsUpdated(layout(9, 0..1)) }
        with(ListPrefetchStrategy(warmFirstViewport = true)) {
            scope.onVisibleItemsUpdated(layout(9, 3..4))
        }
        assertEquals(emptyList<Int>(), scheduled)
        with(ListPrefetchStrategy(warmFirstViewport = true)) {
            scope.onVisibleItemsUpdated(layout(3, 0..1))
        }
        assertEquals(listOf(2), scheduled)
    }
}
