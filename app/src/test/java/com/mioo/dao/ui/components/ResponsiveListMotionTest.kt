package com.mioo.dao.ui.components

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.DecayAnimation
import androidx.compose.animation.core.VectorConverter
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
    fun grabOnlyAdvancesToTouchOnceAndPreservesTotalDecay() {
        fun run(speed: Float, down: Long, nanos: Long = 0L): List<Float> {
            val fling = ResponsiveListFling(exponentialDecay(0.52f, 105f), 2f, 100f)
            val deltas = mutableListOf<Float>()
            val scope = object : ScrollScope {
                override fun scrollBy(pixels: Float) = pixels.also { deltas += it }
            }
            val clock = FixedFrameClock(10_000_000L) {
                fling.advanceToTouch(down, down * 1_000_000L + nanos)
                fling.advanceToTouch(down + 1, (down + 1) * 1_000_000L)
            }
            runBlocking(clock) { with(fling) { scope.performFling(speed) } }
            fling.advanceToTouch(1020, 1_020_000_000L)
            return deltas
        }
        for (speed in listOf(2400f, -2400f)) {
            val normal = run(speed, 1010)
            val grabbed = run(speed, 1015)
            assertEquals(normal.size + 1, grabbed.size)
            assertTrue(grabbed[1] / normal[1] in 0.49f..0.51f)
            assertEquals(normal[1], grabbed[1] + grabbed[2], 0.01f)
            assertEquals(normal.sum(), grabbed.sum(), 0.01f)
            assertEquals(normal, run(speed, 1031))
            val partial = run(speed, 1010, 500_000L)
            assertEquals(normal.size + 1, partial.size)
            assertTrue(partial[1] / normal[1] in 0.049f..0.052f)
            assertEquals(run(speed, 1010, 999_999L), run(speed, 1010, 3_000_000L))
            assertEquals(normal, run(speed, 1009, 3_000_000L))
        }
        for (speed in listOf(9000f, -9000f)) {
            // Catching a rapid fling must not queue an old-direction step.
            assertEquals(run(speed, 1010), run(speed, 1015))
        }
    }


    @Test
    fun grabOn120HzClampsMillisecondRoundingOvershootAndRejectsStaleElapsed() {
        val periodNanos = 8_333_333L
        fun run(speed: Float, downMillis: Long, downNanos: Long): List<Float> {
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
                override fun scrollBy(pixels: Float) = pixels.also { deltas += it }
            }
            val clock = FixedFrameClock(periodNanos) {
                fling.advanceToTouch(downMillis, downNanos)
            }
            runBlocking(clock) { with(fling) { scope.performFling(speed) } }
            return deltas
        }

        for (speed in listOf(2400f, -2400f)) {
            val normal = run(speed, 1008L, 1_008_333_333L)
            val atPeriod = run(speed, 1016L, 1_008_333_333L + periodNanos)
            val slightlyAbovePeriod = run(speed, 1017L, 1_008_333_333L + periodNanos + 500_000L)
            val stale = run(speed, 1026L, 1_008_333_333L + periodNanos * 2L + 1_000_000L)

            assertEquals(normal.size + 1, slightlyAbovePeriod.size)
            assertEquals(atPeriod, slightlyAbovePeriod)
            assertEquals(normal.sum(), slightlyAbovePeriod.sum(), 0.01f)
            assertEquals(normal, stale)
        }
    }

    @Test
    fun fractionalFramePeriodsDoNotIntroducePeriodicSpeedUps() {
        for (hz in listOf(90, 120)) {
            val period = 1_000_000_000L / hz
            val fling = ResponsiveListFling(exponentialDecay(0.52f, 105f), 2f, hz.toFloat())
            val deltas = mutableListOf<Float>()
            val scope = object : ScrollScope {
                override fun scrollBy(pixels: Float) = pixels.also { deltas += it }
            }
            runBlocking(FixedFrameClock(period)) { with(fling) { scope.performFling(2400f) } }
            // At 90 Hz the ninth/tenth sample crosses an extra integer
            // millisecond. It should still decay, just like its neighbours.
            assertTrue(deltas.size > 20)
            for (i in 1 until 20) {
                assertTrue("Unexpected speed-up at $hz Hz, frame $i", deltas[i] < deltas[i - 1])
            }
        }
    }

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

    @Test
    fun performFling_neverEmitsBackwardTailStepAcrossRatesVelocitiesAndOffsets() {
        val density = 3f
        for (hz in listOf(60, 90, 120, 144)) {
            val periodNanos = 1_000_000_000L / hz
            val threshold = responsiveFlingVelocityThresholdPx(density = density, refreshRateHz = hz.toFloat())
            val decay = exponentialDecay<Float>(
                frictionMultiplier = 0.52f,
                absVelocityThreshold = threshold
            )
            for (initialVelocity in listOf(600f, -600f, 1800f, -1800f, 2400f, -2400f, 5000f, -5000f)) {
                val scaledVelocity = scaleResponsiveFlingVelocity(initialVelocity, density)
                val expectedTarget = DecayAnimation(
                    animationSpec = decay,
                    typeConverter = Float.VectorConverter,
                    initialValue = 0f,
                    initialVelocityVector = AnimationVector1D(scaledVelocity)
                ).targetValue
                for (offsetNanos in listOf(0L, 250_000L, 500_000L, 750_000L, 999_999L)) {
                    val fling = ResponsiveListFling(decay, density, hz.toFloat())
                    val deltas = mutableListOf<Float>()
                    val scope = object : ScrollScope {
                        override fun scrollBy(pixels: Float): Float {
                            deltas += pixels
                            return pixels
                        }
                    }
                    val clock = FixedFrameClock(periodNanos, secondFrameOffsetNanos = offsetNanos)
                    runBlocking(clock) { with(fling) { scope.performFling(initialVelocity) } }

                    assertTrue(
                        "Expected emitted frames for hz=$hz velocity=$initialVelocity offset=$offsetNanos",
                        deltas.isNotEmpty()
                    )
                    for (i in deltas.indices) {
                        val delta = deltas[i]
                        if (delta != 0f) {
                            assertTrue(
                                "Backward step at hz=$hz velocity=$initialVelocity offset=$offsetNanos frame=$i delta=$delta",
                                if (scaledVelocity > 0f) delta > 0f else delta < 0f
                            )
                        }
                    }
                    assertEquals(
                        "Total displacement mismatch at hz=$hz velocity=$initialVelocity offset=$offsetNanos",
                        expectedTarget,
                        deltas.sum(),
                        0.01f
                    )
                }
            }
        }
    }
}

private class FixedFrameClock(
    private val stepNanos: Long,
    private val secondFrameOffsetNanos: Long = 0L,
    private val afterFirst: () -> Unit = {}
) : MonotonicFrameClock {
    private var currentNanos = 1_000_000_000L
    private var frameCount = 0

    override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
        frameCount++
        currentNanos += stepNanos + if (frameCount == 2) secondFrameOffsetNanos else 0L
        return onFrame(currentNanos).also {
            if (frameCount == 1) afterFirst()
        }
    }
}
