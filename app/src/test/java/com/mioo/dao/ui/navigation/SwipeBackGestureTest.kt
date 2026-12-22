package com.mioo.dao.ui.navigation

import com.mioo.dao.data.model.SwipeBackDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tan

class SwipeBackGestureTest {

    @Test
    fun swipeBackDirectionFromStoredDefaultsToRight() {
        assertEquals(SwipeBackDirection.RIGHT, SwipeBackDirection.fromStored(null))
        assertEquals(SwipeBackDirection.RIGHT, SwipeBackDirection.fromStored(""))
        assertEquals(SwipeBackDirection.RIGHT, SwipeBackDirection.fromStored("unknown"))
        assertEquals(SwipeBackDirection.RIGHT, SwipeBackDirection.fromStored("right"))
        assertEquals(SwipeBackDirection.LEFT, SwipeBackDirection.fromStored("LEFT"))
        assertEquals(SwipeBackDirection.LEFT, SwipeBackDirection.fromStored("left"))
        assertEquals(SwipeBackDirection.BOTH, SwipeBackDirection.fromStored("BoTh"))
    }

    @Test
    fun intentThresholdsProtectHorizontalChildrenAndAllowGentleThumbSwipe() {
        val slop = 20f
        val intent = PageSwipeBackIntent(slop, SwipeBackDirection.RIGHT)
        assertTrue(intent.claimThresholdPx > slop)

        // 25-degree thumb swipe rightward with dx=24f, dy≈11.19f (< 0.65 * slop = 13f)
        val dx = 24f
        val dy = (dx * tan(Math.toRadians(25.0))).toFloat()
        assertTrue(dy < slop * 0.65f)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_RIGHT, intent.add(dx, dy))
    }

    @Test
    fun intentRespectsRightOnlyLeftOnlyAndBothDirections() {
        val slop = 20f

        val rightOnly = PageSwipeBackIntent(slop, SwipeBackDirection.RIGHT)
        assertEquals(PageSwipeBackIntent.Result.WAIT, rightOnly.add(10f, 0f))
        assertEquals(PageSwipeBackIntent.Result.CLAIM_RIGHT, rightOnly.add(15f, 0f))

        val rightOnlyRejectLeft = PageSwipeBackIntent(slop, SwipeBackDirection.RIGHT)
        assertEquals(PageSwipeBackIntent.Result.REJECT, rightOnlyRejectLeft.add(-20f, 0f))

        val leftOnly = PageSwipeBackIntent(slop, SwipeBackDirection.LEFT)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_LEFT, leftOnly.add(-25f, 0f))

        val leftOnlyRejectRight = PageSwipeBackIntent(slop, SwipeBackDirection.LEFT)
        assertEquals(PageSwipeBackIntent.Result.REJECT, leftOnlyRejectRight.add(20f, 0f))

        val bothRight = PageSwipeBackIntent(slop, SwipeBackDirection.BOTH)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_RIGHT, bothRight.add(25f, 0f))

        val bothLeft = PageSwipeBackIntent(slop, SwipeBackDirection.BOTH)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_LEFT, bothLeft.add(-25f, 0f))
    }

    @Test
    fun intentRejectsVerticalAndSteepDiagonalDrags() {
        val slop = 20f

        val vertical = PageSwipeBackIntent(slop, SwipeBackDirection.BOTH)
        assertEquals(PageSwipeBackIntent.Result.REJECT, vertical.add(4f, 20f))

        // Exceeds maxVerticalDrift (1.35 * 20 = 27f) even when |x| > |y|
        val steep = PageSwipeBackIntent(slop, SwipeBackDirection.BOTH)
        assertEquals(PageSwipeBackIntent.Result.REJECT, steep.add(35f, 28f))
    }

    @Test
    fun computeSwipeBackLayerProgressTracksAndClamps() {
        assertEquals(1f, computeSwipeBackLayerProgress(1f, 0f, 1000f), 0.001f)
        assertEquals(0.75f, computeSwipeBackLayerProgress(1f, 250f, 1000f), 0.001f)
        assertEquals(0f, computeSwipeBackLayerProgress(1f, 1200f, 1000f), 0.001f)
        assertEquals(1f, computeSwipeBackLayerProgress(1f, -50f, 1000f), 0.001f)

        // Mid-enter interrupted at 0.6f scales relative to startProgress
        assertEquals(0.6f, computeSwipeBackLayerProgress(0.6f, 0f, 1000f), 0.001f)
        assertEquals(0.3f, computeSwipeBackLayerProgress(0.6f, 500f, 1000f), 0.001f)
    }

    @Test
    fun shouldCommitSwipeBackEvaluatesDistanceAndVelocity() {
        val width = 1000f
        val density = 3f

        // Slow drags rely on 28% distance threshold
        assertFalse(shouldCommitSwipeBack(270f, width, 0f, density))
        assertTrue(shouldCommitSwipeBack(280f, width, 0f, density))

        // Fast flick commits once >= 8% distance is reached
        assertTrue(shouldCommitSwipeBack(80f, width, 360f * density, density))
        assertFalse(shouldCommitSwipeBack(79f, width, 600f * density, density))

        // Strong reverse flick cancels even past 28%
        assertFalse(shouldCommitSwipeBack(500f, width, -240f * density, density))
        assertTrue(shouldCommitSwipeBack(500f, width, -200f * density, density))
    }

    @Test
    fun swipeBackFinishDurationRespectsVelocityAndClamps() {
        assertEquals(110, swipeBackFinishDurationMs(0.5f, 0f, 1000f))
        assertEquals(65, swipeBackFinishDurationMs(0.5f, 10_000f, 1000f))
        assertEquals(220, swipeBackFinishDurationMs(1f, 100f, 1000f))
        assertEquals(95, swipeBackFinishDurationMs(0.5f, 6_000f, 1000f))
    }

    @Test
    fun pageSwipeBackBlockerIsReferenceCounted() {
        val blocker = PageSwipeBackBlocker()
        val a = Any()
        val b = Any()
        assertFalse(blocker.isBlocked)

        blocker.add(a)
        assertTrue(blocker.isBlocked)

        blocker.add(b)
        assertTrue(blocker.isBlocked)

        blocker.remove(a)
        assertTrue(blocker.isBlocked)

        blocker.remove(b)
        assertFalse(blocker.isBlocked)
    }
}
