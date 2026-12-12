package com.mioo.dao.ui.components

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ResponsiveListMotionTest {

    @Test
    fun slowReleaseSettlesNearFingerWhileNormalAndReverseFlicksKeepMomentum() {
        val density = 3f
        // Very slow release (<= 60 dp/s) settles gently.
        assertEquals(0.15f * (40f * density), scaleResponsiveFlingVelocity(40f * density, density), 0.1f)
        // Medium/quick reverse swipe (250 dp/s) keeps most of its velocity instead of dying.
        val quickReverse = scaleResponsiveFlingVelocity(-250f * density, density)
        assertTrue(quickReverse < -250f * density * 0.90f)
        // Fast fling retains responsive boost capped at 16000 px/s.
        assertEquals(16000f, scaleResponsiveFlingVelocity(20000f, density), 0.01f)
        assertEquals(-16000f, scaleResponsiveFlingVelocity(-20000f, density), 0.01f)
    }

    @Test
    fun velocityThresholdPreventsSubPixelTailSteppingAcrossRefreshRates() {
        assertEquals(126f, responsiveFlingVelocityThresholdPx(density = 3.25f, refreshRateHz = 120f), 0.01f)
        assertEquals(94.5f, responsiveFlingVelocityThresholdPx(density = 2.0f, refreshRateHz = 90f), 0.01f)
        assertEquals(63f, responsiveFlingVelocityThresholdPx(density = 2.0f, refreshRateHz = 60f), 0.01f)
        assertEquals(72f, responsiveFlingVelocityThresholdPx(density = 6.0f, refreshRateHz = 60f), 0.01f)
    }

    @Test
    fun performFling_advancesNonZeroDeltaOnFirstFrame() = runBlocking(FixedFrameClock(8_333_333L)) {
        val fling = ResponsiveListFling(
            decay = exponentialDecay(
                frictionMultiplier = 0.52f,
                absVelocityThreshold = responsiveFlingVelocityThresholdPx(density = 3f, refreshRateHz = 120f)
            ),
            density = 3f,
            refreshRateHz = 120f
        )
        val deltas = mutableListOf<Float>()
        val scope = object : ScrollScope {
            override fun scrollBy(pixels: Float): Float {
                deltas += pixels
                return pixels
            }
        }

        val remaining = with(fling) { scope.performFling(2400f) }

        assertEquals(0f, remaining, 0.01f)
        assertTrue("Expected multiple frames, got ${deltas.size}", deltas.size > 5)
        assertTrue("Expected first-frame delta > 10f, got ${deltas.first()}", deltas.first() > 10f)
        for (i in deltas.indices) {
            assertTrue("Expected positive delta at $i", deltas[i] > 0f)
        }
        assertTrue("Expected fling to decay", deltas.last() < deltas.first() * 0.5f)
        assertFalse(fling.running)
        assertEquals(0f, fling.currentVelocity, 0.01f)
    }

    @Test
    fun performFling_returnsRemainingVelocityWhenHittingBoundary() = runBlocking(FixedFrameClock(8_333_333L)) {
        val fling = ResponsiveListFling(
            decay = exponentialDecay(
                frictionMultiplier = 0.52f,
                absVelocityThreshold = responsiveFlingVelocityThresholdPx(density = 3f, refreshRateHz = 120f)
            ),
            density = 3f,
            refreshRateHz = 120f
        )
        var calls = 0
        val scope = object : ScrollScope {
            override fun scrollBy(pixels: Float): Float {
                calls++
                return pixels.coerceAtMost(5f)
            }
        }

        val remaining = with(fling) { scope.performFling(2400f) }

        assertEquals(1, calls)
        assertTrue("Expected non-zero remaining velocity, got $remaining", abs(remaining) > 100f)
        assertFalse(fling.running)
        assertEquals(0f, fling.currentVelocity, 0.01f)
    }
}

private class FixedFrameClock(private val stepNanos: Long) : MonotonicFrameClock {
    private var currentNanos = 1_000_000_000L

    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
        currentNanos += stepNanos
        return onFrame(currentNanos)
    }
}
