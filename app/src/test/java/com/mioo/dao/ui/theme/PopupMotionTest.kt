package com.mioo.dao.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupMotionTest {

    @Test
    fun `popup responds immediately without finishing the zoom in the first few frames`() {
        val enter = MiooMotion.popupProgressTween(open = true)
        val exit = MiooMotion.popupProgressTween(open = false)
        assertTrue(enter.durationMillis in 190..210)
        assertTrue(exit.durationMillis in 135..155)
        assertEquals(0, enter.delay)
        assertEquals(0, exit.delay)
        assertTrue(enter.easing.transform(0.25f) in 0.65f..0.78f)
        assertTrue(MiooMotion.ScalePopupEnterFrom in 0.94f..1f)
        assertTrue(MiooMotion.ScalePopupExitTo in 0.96f..1f)
    }

    @Test
    fun `loading to result and nested references resize smoothly without a delay`() {
        for (samePost in listOf(true, false)) {
            val swap = MiooMotion.popupSwapTransition(reducedMotion = false, samePost = samePost)
            val size = requireNotNull(swap.sizeTransform)
            val spec = size.createAnimationSpec(IntSize(360, 88), IntSize(360, 460))
            val duration = if (samePost) 150..170 else 170..190
            assertTrue(spec is TweenSpec && spec.delay == 0 && spec.durationMillis in duration)
        }
    }

    @Test
    fun `reduced motion skips both content and size animations`() {
        for (samePost in listOf(true, false)) {
            val swap = MiooMotion.popupSwapTransition(reducedMotion = true, samePost = samePost)
            assertEquals(EnterTransition.None, swap.targetContentEnter)
            assertEquals(ExitTransition.None, swap.initialContentExit)
            assertNull(swap.sizeTransform)
        }
    }
}
