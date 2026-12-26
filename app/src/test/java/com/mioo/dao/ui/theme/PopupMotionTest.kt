package com.mioo.dao.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupMotionTest {

    @Test
    fun `popup motion durations and scale tokens stay silky and responsive`() {
        assertTrue(MiooMotion.DurationPopupEnter in 180..260)
        assertTrue(MiooMotion.DurationPopupExit in 140..200)
        assertTrue(MiooMotion.DurationPopupEnter < MiooMotion.DurationModal)
        assertTrue(MiooMotion.DurationPopupExit < MiooMotion.DurationExitFast)
        assertTrue(MiooMotion.ScalePopupEnterFrom in 0.88f..0.93f)
        assertTrue(MiooMotion.ScalePopupExitTo in 0.90f..0.95f)
    }

    @Test
    fun `popup motion transitions respect reduced motion and configure size transforms`() {
        assertNotNull(MiooMotion.popupEnter(reducedMotion = false))
        assertNotNull(MiooMotion.popupEnter(reducedMotion = true))
        assertNotNull(MiooMotion.popupExit(reducedMotion = false))
        assertNotNull(MiooMotion.popupExit(reducedMotion = true))
        val swap = MiooMotion.popupSwapTransition(reducedMotion = false)
        assertNotNull(swap)
        assertNotNull(swap.sizeTransform)
        assertNotNull(MiooMotion.popupSwapTransition(reducedMotion = true).sizeTransform)
        val bodySwap = MiooMotion.popupBodySwapTransition(reducedMotion = false)
        assertNotNull(bodySwap)
        assertNull(bodySwap.sizeTransform)
        assertNull(MiooMotion.popupBodySwapTransition(reducedMotion = true).sizeTransform)
        assertTrue(MiooMotion.popupSizeTween<Float>(reducedMotion = false) is TweenSpec)
        assertTrue(MiooMotion.popupSizeTween<Float>(reducedMotion = true) is SnapSpec)
    }
}
