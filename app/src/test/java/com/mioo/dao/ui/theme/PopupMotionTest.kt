package com.mioo.dao.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupMotionTest {

    @Test
    fun `popup motion durations and scale tokens stay crisp`() {
        assertTrue(MiooMotion.DurationPopupEnter <= 200)
        assertTrue(MiooMotion.DurationPopupExit <= 150)
        assertTrue(MiooMotion.DurationPopupEnter < MiooMotion.DurationModal)
        assertTrue(MiooMotion.DurationPopupExit < MiooMotion.DurationExitFast)
        assertTrue(MiooMotion.ScalePopupEnterFrom in 0.90f..0.97f)
        assertTrue(MiooMotion.ScalePopupExitTo in 0.92f..0.99f)
    }

    @Test
    fun `popup motion transitions respect reduced motion without crashing`() {
        assertNotNull(MiooMotion.popupEnter(reducedMotion = false))
        assertNotNull(MiooMotion.popupEnter(reducedMotion = true))
        assertNotNull(MiooMotion.popupExit(reducedMotion = false))
        assertNotNull(MiooMotion.popupExit(reducedMotion = true))
        assertNotNull(MiooMotion.popupSwapTransition(reducedMotion = false))
        assertNotNull(MiooMotion.popupSwapTransition(reducedMotion = true))
        assertNotNull(MiooMotion.popupBodySwapTransition(reducedMotion = false))
        assertNotNull(MiooMotion.popupBodySwapTransition(reducedMotion = true))
        assertTrue(MiooMotion.popupSizeTween<Float>(reducedMotion = false) is TweenSpec)
        assertTrue(MiooMotion.popupSizeTween<Float>(reducedMotion = true) is SnapSpec)
    }
}
