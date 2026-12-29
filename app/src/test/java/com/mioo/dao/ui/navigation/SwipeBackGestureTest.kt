package com.mioo.dao.ui.navigation

import com.mioo.dao.data.model.SwipeBackDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tan

class SwipeBackGestureTest {

    @Test
    fun readerReservesOnlyInwardDragsFromTheConfiguredEdge() {
        assertEquals(null, edgeBackDirection(500f, 1000f, 60f, SwipeBackDirection.BOTH))
        assertEquals(null, edgeBackDirection(16f, 1000f, 60f, SwipeBackDirection.LEFT))
        assertEquals(null, edgeBackDirection(951f, 1000f, 60f, SwipeBackDirection.RIGHT))
        assertEquals(SwipeBackDirection.RIGHT, edgeBackDirection(16f, 1000f, 60f, SwipeBackDirection.BOTH))
        assertEquals(SwipeBackDirection.LEFT, edgeBackDirection(951f, 1000f, 60f, SwipeBackDirection.BOTH))
    }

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

        // Steep drag exceeding maxVerticalDrift (1.5 * 20 = 30f) even when |x| > |y|
        val steep = PageSwipeBackIntent(slop, SwipeBackDirection.BOTH)
        assertEquals(PageSwipeBackIntent.Result.REJECT, steep.add(42f, 31f))
    }

    @Test
    fun intentResetClearsAccumulatedStateAndUpdatesConfig() {
        val intent = PageSwipeBackIntent()
        intent.reset(20f, SwipeBackDirection.RIGHT)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_RIGHT, intent.add(25f, 0f))

        intent.reset(20f, SwipeBackDirection.LEFT)
        assertEquals(0f, intent.totalDx, 0.001f)
        assertEquals(PageSwipeBackIntent.Result.REJECT, intent.add(20f, 0f))

        intent.reset(20f, SwipeBackDirection.LEFT)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_LEFT, intent.add(-25f, 0f))
    }

    @Test
    fun intentAllowsNaturalDiagonalArcWithinTolerance() {
        val slop = 20f
        val intent = PageSwipeBackIntent(slop, SwipeBackDirection.RIGHT)
        // dx=25 > 23 (1.15*slop), dx > dy*1.35 (24.3), ay=18 <= rejectSlop (19)
        assertEquals(PageSwipeBackIntent.Result.CLAIM_RIGHT, intent.add(25f, 18f))
    }

    @Test
    fun shouldCommitSwipeBackEvaluatesDistanceAndVelocity() {
        val width = 1000f
        val density = 3f

        // Slow drags rely on 18% distance threshold
        assertFalse(shouldCommitSwipeBack(179f, width, 0f, density))
        assertTrue(shouldCommitSwipeBack(180f, width, 0f, density))

        // Fast flick commits once >= 8% distance is reached
        assertTrue(shouldCommitSwipeBack(80f, width, 260f * density, density))
        assertFalse(shouldCommitSwipeBack(79f, width, 600f * density, density))

        // Strong reverse flick cancels even past 18%
        assertFalse(shouldCommitSwipeBack(500f, width, -200f * density, density))
        assertTrue(shouldCommitSwipeBack(500f, width, -199f * density, density))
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
