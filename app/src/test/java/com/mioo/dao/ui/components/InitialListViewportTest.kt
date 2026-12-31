package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InitialListViewportTest {

    @Test
    fun stageHeightsProgressMonotonicallyFromDeferredSkipToFullHeight() {
        val viewport = InitialListViewport(steps = 6, deferFirstRow = true)
        assertFalse(viewport.ready)

        val fullHeight = 2400
        assertEquals(0, viewport.viewportHeightForStage(fullHeight, 0))
        assertEquals(400, viewport.viewportHeightForStage(fullHeight, 1))
        assertEquals(800, viewport.viewportHeightForStage(fullHeight, 2))
        assertEquals(1200, viewport.viewportHeightForStage(fullHeight, 3))
        assertEquals(1600, viewport.viewportHeightForStage(fullHeight, 4))
        assertEquals(2000, viewport.viewportHeightForStage(fullHeight, 5))
        assertEquals(2400, viewport.viewportHeightForStage(fullHeight, 6))
        assertEquals(2400, viewport.viewportHeightForStage(fullHeight, 7))
    }

    @Test
    fun zeroOrNegativeFullHeightReturnsZero() {
        val viewport = InitialListViewport(steps = 6, deferFirstRow = true)
        assertEquals(0, viewport.viewportHeightForStage(0, 0))
        assertEquals(0, viewport.viewportHeightForStage(0, 3))
        assertEquals(0, viewport.viewportHeightForStage(-10, 2))
    }

    @Test
    fun nonDeferredViewportStartsAtFirstSlice() {
        val viewport = InitialListViewport(steps = 4, deferFirstRow = false, initialActive = true)
        assertTrue(viewport.active)
        assertEquals(500, viewport.viewportHeightForStage(2000))
    }

    @Test
    fun coveredBoardStartsWithContentAndFillsOddHeightsByTheNextFrame() {
        val viewport = InitialListViewport(steps = 2, initialActive = true)
        assertEquals(901, viewport.viewportHeightForStage(1803))
        assertEquals(1803, viewport.viewportHeightForStage(1803, 2))
        assertEquals(1803, viewport.viewportHeightForStage(1803, 3))
        assertEquals(1, viewport.viewportHeightForStage(1))
    }

    @Test
    fun defaultViewportUsesThreeNonDeferredSteps() {
        val viewport = InitialListViewport()
        assertFalse(viewport.ready)
        assertEquals(800, viewport.viewportHeightForStage(2400))
        assertEquals(1600, viewport.viewportHeightForStage(2400, 2))
        assertEquals(2400, viewport.viewportHeightForStage(2400, 3))
    }
}
