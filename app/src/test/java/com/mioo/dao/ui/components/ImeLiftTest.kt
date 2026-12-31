package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ImeLiftTest {

    @Test
    fun openingFromClosedBelowTarget_keepsCurrentImeHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 400,
            imeSourceBottomPx = 0,
            imeTargetBottomPx = 881,
            navBottomPx = 52
        )
        assertEquals(400, result)
    }

    @Test
    fun openingFromClosedWithOvershoot_clampsToTarget() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 975,
            imeSourceBottomPx = 0,
            imeTargetBottomPx = 881,
            navBottomPx = 52
        )
        assertEquals(881, result)
    }

    @Test
    fun openingWhenSourceEqualsNavBar_clampsOvershootToTarget() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 910,
            imeSourceBottomPx = 52,
            imeTargetBottomPx = 881,
            navBottomPx = 52
        )
        assertEquals(881, result)
    }

    @Test
    fun closingAnimation_doesNotClampToZeroTarget() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 500,
            imeSourceBottomPx = 881,
            imeTargetBottomPx = 0,
            navBottomPx = 52
        )
        assertEquals(500, result)
    }

    @Test
    fun resizingWhileAlreadyOpen_preservesLiveHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 1050,
            imeSourceBottomPx = 1100,
            imeTargetBottomPx = 881,
            navBottomPx = 52
        )
        assertEquals(1050, result)
    }

    @Test
    fun missingTargetInset_preservesLiveHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 881,
            imeSourceBottomPx = 0,
            imeTargetBottomPx = 0,
            navBottomPx = 52
        )
        assertEquals(881, result)
    }

    @Test
    fun openingWithStaleTallTarget_clampsToSettledHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 975,
            imeSourceBottomPx = 0,
            imeTargetBottomPx = 975,
            navBottomPx = 52,
            settledImeHeightPx = 881,
            imeWasSettledOpen = false
        )
        assertEquals(881, result)
    }

    @Test
    fun openingBeforeOnStartUpdatesSource_clampsToSettledHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 975,
            imeSourceBottomPx = 881,
            imeTargetBottomPx = 0,
            navBottomPx = 52,
            settledImeHeightPx = 881,
            imeWasSettledOpen = false
        )
        assertEquals(881, result)
    }

    @Test
    fun resizingTallerAfterSettledOpen_isNotClampedBySettledHeight() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 1050,
            imeSourceBottomPx = 881,
            imeTargetBottomPx = 1050,
            navBottomPx = 52,
            settledImeHeightPx = 881,
            imeWasSettledOpen = true
        )
        assertEquals(1050, result)
    }

    @Test
    fun closingBelowNav_returnsImeBottom() {
        val result = resolveImeSlotHeightPx(
            imeBottomPx = 0,
            imeSourceBottomPx = 881,
            imeTargetBottomPx = 0,
            navBottomPx = 52,
            settledImeHeightPx = 881,
            imeWasSettledOpen = false
        )
        assertEquals(0, result)
    }

    @Test
    fun dismissWait_staysPendingBeforeTargetDropsToZero() {
        assertEquals(
            ImeDismissWaitState.PENDING,
            resolveImeDismissWaitState(imeBottomPx = 881, imeTargetBottomPx = 881, sawTargetZero = false)
        )
    }

    @Test
    fun dismissWait_staysPendingWhileAnimatingDown() {
        assertEquals(
            ImeDismissWaitState.PENDING,
            resolveImeDismissWaitState(imeBottomPx = 16, imeTargetBottomPx = 0, sawTargetZero = true)
        )
    }

    @Test
    fun dismissWait_reportsHiddenWhenBottomAndTargetReachZero() {
        assertEquals(
            ImeDismissWaitState.HIDDEN,
            resolveImeDismissWaitState(imeBottomPx = 0, imeTargetBottomPx = 0, sawTargetZero = true)
        )
        assertEquals(
            ImeDismissWaitState.HIDDEN,
            resolveImeDismissWaitState(imeBottomPx = 0, imeTargetBottomPx = 0, sawTargetZero = false)
        )
    }

    @Test
    fun dismissWait_reportsReopenedWhenTargetRisesAfterZero() {
        assertEquals(
            ImeDismissWaitState.REOPENED,
            resolveImeDismissWaitState(imeBottomPx = 0, imeTargetBottomPx = 881, sawTargetZero = true)
        )
        assertEquals(
            ImeDismissWaitState.REOPENED,
            resolveImeDismissWaitState(imeBottomPx = 200, imeTargetBottomPx = 881, sawTargetZero = true)
        )
    }

    @Test
    fun imeShowFallback_triggersWhenFocusedAndImeNotStarted() {
        assertEquals(
            true,
            shouldTriggerImeShowFallback(
                inputFocused = true,
                panelExpanded = false,
                imeBottomPx = 0,
                imeTargetBottomPx = 0
            )
        )
    }

    @Test
    fun imeShowFallback_skipsWhenUnfocusedPanelExpandedOrImeVisible() {
        assertEquals(
            false,
            shouldTriggerImeShowFallback(
                inputFocused = false,
                panelExpanded = false,
                imeBottomPx = 0,
                imeTargetBottomPx = 0
            )
        )
        assertEquals(
            false,
            shouldTriggerImeShowFallback(
                inputFocused = true,
                panelExpanded = true,
                imeBottomPx = 0,
                imeTargetBottomPx = 0
            )
        )
        assertEquals(
            false,
            shouldTriggerImeShowFallback(
                inputFocused = true,
                panelExpanded = false,
                imeBottomPx = 0,
                imeTargetBottomPx = 881
            )
        )
        assertEquals(
            false,
            shouldTriggerImeShowFallback(
                inputFocused = true,
                panelExpanded = false,
                imeBottomPx = 400,
                imeTargetBottomPx = 0
            )
        )
    }
}
