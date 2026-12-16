package com.mioo.dao.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElasticOverscrollTest {

    @Test
    fun `applyElasticOverscroll damps and clamps top and bottom pulls`() {
        val topPull = applyElasticOverscroll(currentOffsetPx = 0f, deltaYPx = 100f, maxOffsetPx = 150f)
        assertEquals(48f, topPull, 0.01f)

        val topClamped = applyElasticOverscroll(currentOffsetPx = 149f, deltaYPx = 500f, maxOffsetPx = 150f)
        assertTrue(topClamped <= 150f)

        val bottomPull = applyElasticOverscroll(currentOffsetPx = 0f, deltaYPx = -100f, maxOffsetPx = 150f)
        assertEquals(-48f, bottomPull, 0.01f)

        val bottomClamped = applyElasticOverscroll(currentOffsetPx = -149f, deltaYPx = -500f, maxOffsetPx = 150f)
        assertTrue(bottomClamped >= -150f)
    }

    @Test
    fun `unwindElasticOverscroll unwinds without overshooting zero`() {
        val partial = unwindElasticOverscroll(currentOffsetPx = 40f, deltaYPx = -15f)
        assertEquals(25f, partial.newOffsetPx, 0.001f)
        assertEquals(-15f, partial.consumedYPx, 0.001f)

        val full = unwindElasticOverscroll(currentOffsetPx = 20f, deltaYPx = -50f)
        assertEquals(0f, full.newOffsetPx, 0.001f)
        assertEquals(-20f, full.consumedYPx, 0.001f)

        val bottomUnwind = unwindElasticOverscroll(currentOffsetPx = -30f, deltaYPx = 12f)
        assertEquals(-18f, bottomUnwind.newOffsetPx, 0.001f)
        assertEquals(12f, bottomUnwind.consumedYPx, 0.001f)

        val sameDir = unwindElasticOverscroll(currentOffsetPx = 20f, deltaYPx = 10f)
        assertEquals(20f, sameDir.newOffsetPx, 0.001f)
        assertEquals(0f, sameDir.consumedYPx, 0.001f)
    }

    @Test
    fun `computeFlingBouncePeak ignores low velocity and bounds high velocity`() {
        assertEquals(
            0f,
            computeFlingBouncePeak(velocityYPxPerSec = 300f, minVelocityPxPerSec = 500f, maxPeakPx = 90f),
            0.001f
        )

        val topPeak = computeFlingBouncePeak(
            velocityYPxPerSec = 6000f,
            minVelocityPxPerSec = 500f,
            maxPeakPx = 90f
        )
        assertTrue(topPeak > 0f && topPeak < 90f)

        val bottomPeak = computeFlingBouncePeak(
            velocityYPxPerSec = -6000f,
            minVelocityPxPerSec = 500f,
            maxPeakPx = 90f
        )
        assertTrue(bottomPeak < 0f && bottomPeak > -90f)
    }

    @Test
    fun `shouldAcceptEdgeDrag rejects mid-list sub-pixel residuals`() {
        assertFalse(
            shouldAcceptEdgeDrag(
                consumedYPx = 12f,
                availableYPx = 0.6f,
                enableTop = true,
                enableBottom = true,
                canScrollBackward = false,
                canScrollForward = false
            )
        )
        assertFalse(
            shouldAcceptEdgeDrag(
                consumedYPx = 0f,
                availableYPx = 0.4f,
                enableTop = true,
                enableBottom = true,
                canScrollBackward = false,
                canScrollForward = false
            )
        )
        assertFalse(
            shouldAcceptEdgeDrag(
                consumedYPx = 0f,
                availableYPx = 12f,
                enableTop = true,
                enableBottom = true,
                canScrollBackward = true,
                canScrollForward = false
            )
        )
        assertTrue(
            shouldAcceptEdgeDrag(
                consumedYPx = 0f,
                availableYPx = 12f,
                enableTop = true,
                enableBottom = true,
                canScrollBackward = false,
                canScrollForward = true
            )
        )
    }
}
