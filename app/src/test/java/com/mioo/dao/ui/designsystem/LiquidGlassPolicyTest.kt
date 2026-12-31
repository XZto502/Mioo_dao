package com.mioo.dao.ui.designsystem

import android.os.Build
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassPolicyTest {

    @Test
    fun shouldUseLiveHazeBlurRequiresApi31ActiveGlassHazeStateAndNoAccentTint() {
        assertTrue(
            shouldUseLiveHazeBlur(
                activeGlass = true,
                hasHazeState = true,
                accentTintPresent = false,
                sdkInt = Build.VERSION_CODES.S
            )
        )
        assertFalse(
            shouldUseLiveHazeBlur(
                activeGlass = true,
                hasHazeState = true,
                accentTintPresent = false,
                sdkInt = Build.VERSION_CODES.R
            )
        )
        assertFalse(
            shouldUseLiveHazeBlur(
                activeGlass = false,
                hasHazeState = true,
                accentTintPresent = false,
                sdkInt = Build.VERSION_CODES.S
            )
        )
        assertFalse(
            shouldUseLiveHazeBlur(
                activeGlass = true,
                hasHazeState = false,
                accentTintPresent = false,
                sdkInt = Build.VERSION_CODES.S
            )
        )
        assertFalse(
            shouldUseLiveHazeBlur(
                activeGlass = true,
                hasHazeState = true,
                accentTintPresent = true,
                sdkInt = Build.VERSION_CODES.S
            )
        )
    }
}
