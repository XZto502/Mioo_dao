package com.mioo.dao.ui.screens.thread

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadSearchBackTest {

    @Test
    fun inactiveSearchNeverHandlesSearchBack() {
        assertFalse(shouldHandleThreadSearchBack(isSearchMode = false, hasBlockingOverlay = false))
        assertFalse(shouldHandleThreadSearchBack(isSearchMode = false, hasBlockingOverlay = true))
    }

    @Test
    fun activeSearchWithoutOverlaysBlocksSwipeBackAndHandlesSystemBack() {
        assertTrue(shouldHandleThreadSearchBack(isSearchMode = true, hasBlockingOverlay = false))
    }

    @Test
    fun activeSearchWithBlockingOverlayDefersBackToOverlay() {
        assertFalse(shouldHandleThreadSearchBack(isSearchMode = true, hasBlockingOverlay = true))
    }
}
