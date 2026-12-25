package com.mioo.dao.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiuixContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val x = a.luminance() + 0.05
        val y = b.luminance() + 0.05
        return maxOf(x, y) / minOf(x, y)
    }

    @Test
    fun foregroundsRemainReadableOnButtonsAndReplyBadges() {
        for (dark in listOf(false, true)) {
            val base = if (dark) darkColorScheme() else lightColorScheme()
            for (name in listOf("teal", "pink", "green")) {
                val colors = resolveMiuixAccent(base, dark, name, CustomSurfaceTheme.NONE)
                assertTrue("$name button dark=$dark", contrast(colors.primary, colors.onPrimary) >= 4.5)
                val surface = if (dark) Color(0xFF1C1C1E) else Color.White
                val background = colors.badgeBackground(surface, dark)
                assertTrue("$name badge dark=$dark", contrast(background, colors.badgeText) >= 4.5)
            }
        }
    }

    @Test
    fun dynamicPalettePreservesSystemForeground() {
        val base = darkColorScheme(primary = Color(0xFFFFB4AB), onPrimary = Color(0xFF690005))
        val colors = resolveMiuixAccent(base, true, "dynamic", CustomSurfaceTheme.NONE)
        assertEquals(base.onPrimary, colors.onPrimary)
    }
}
