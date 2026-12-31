package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePrefetchWindowTest {

    @Test
    fun forwardWindowStartsAtLastPlusOneAndExcludesVisibleItems() {
        val window = computePrefetchWindow(
            firstVisible = 2,
            lastVisible = 5,
            totalCount = 20,
            ahead = 4,
            scrollingBackward = false
        )
        assertFalse(window.isEmpty)
        assertFalse(window.reverseOrder)
        assertEquals(listOf(6, 7, 8, 9), window.indices().toList())
    }

    @Test
    fun forwardWindowClampsToTotalCountAndIsEmptyAtBottom() {
        val partial = computePrefetchWindow(
            firstVisible = 6,
            lastVisible = 8,
            totalCount = 10,
            ahead = 4,
            scrollingBackward = false
        )
        assertEquals(listOf(9), partial.indices().toList())

        val atBottom = computePrefetchWindow(
            firstVisible = 6,
            lastVisible = 9,
            totalCount = 10,
            ahead = 4,
            scrollingBackward = false
        )
        assertTrue(atBottom.isEmpty)
    }

    @Test
    fun backwardWindowPrefetchesNearestAboveFirstInReverseOrder() {
        val window = computePrefetchWindow(
            firstVisible = 5,
            lastVisible = 8,
            totalCount = 20,
            ahead = 3,
            scrollingBackward = true
        )
        assertFalse(window.isEmpty)
        assertTrue(window.reverseOrder)
        assertEquals(listOf(4, 3, 2), window.indices().toList())

        val nearTop = computePrefetchWindow(
            firstVisible = 2,
            lastVisible = 5,
            totalCount = 20,
            ahead = 4,
            scrollingBackward = true
        )
        assertEquals(listOf(1, 0), nearTop.indices().toList())

        val atTop = computePrefetchWindow(
            firstVisible = 0,
            lastVisible = 3,
            totalCount = 20,
            ahead = 4,
            scrollingBackward = true
        )
        assertTrue(atTop.isEmpty)
    }

    @Test
    fun emptyListOrZeroAheadReturnsEmptyWindow() {
        assertTrue(computePrefetchWindow(0, 0, 0, 4, false).isEmpty)
        assertTrue(computePrefetchWindow(0, 2, 10, 0, false).isEmpty)
    }
}
