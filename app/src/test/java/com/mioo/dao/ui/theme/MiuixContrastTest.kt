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
    fun foregroundsRemainWhiteAndReadableOnButtonsAndReplyBadges() {
        for (dark in listOf(false, true)) {
            val base = if (dark) darkColorScheme() else lightColorScheme()
            for (name in listOf("teal", "pink", "green")) {
                val colors = resolveMiuixAccent(base, dark, name, CustomSurfaceTheme.NONE)
                assertEquals("$name onPrimary dark=$dark", Color.White, colors.onPrimary)
                assertTrue("$name button dark=$dark", contrast(colors.primary, colors.onPrimary) >= 4.5)
                val surface = if (dark) Color(0xFF1C1C1E) else Color.White
                val background = colors.badgeBackground(surface, dark)
                assertTrue("$name badge dark=$dark", contrast(background, colors.badgeText) >= 4.5)
            }
            val hyperos = resolveMiuixAccent(base, dark, "classic", CustomSurfaceTheme.NONE)
            assertEquals("classic onPrimary dark=$dark", Color.White, hyperos.onPrimary)
        }
    }

    @Test
    fun dynamicAndThematicDarkPalettesKeepWhiteSwitchThumbsAndReadablePrimary() {
        val dynamicDark = darkColorScheme(primary = Color(0xFFFFB4AB), onPrimary = Color(0xFF690005))
        val dynamicResolved = resolveMiuixAccent(dynamicDark, true, "dynamic", CustomSurfaceTheme.NONE)
        assertEquals(Color.White, dynamicResolved.onPrimary)
        assertTrue(contrast(dynamicResolved.primary, Color.White) >= 4.5)
        assertEquals(dynamicDark.primary, dynamicResolved.badgeText)
        val pastelDark = darkColorScheme(primary = Color(0xFFF9B6B2), onPrimary = Color(0xFF613331))
        val pastelResolved = resolveMiuixAccent(pastelDark, true, "dynamic", CustomSurfaceTheme.NONE)
        assertEquals(Color.White, pastelResolved.onPrimary)
        assertTrue(contrast(pastelResolved.primary, Color.White) >= 4.5)
        val chroma = maxOf(pastelResolved.primary.red, pastelResolved.primary.green, pastelResolved.primary.blue) -
            minOf(pastelResolved.primary.red, pastelResolved.primary.green, pastelResolved.primary.blue)
        assertTrue("soft pastel should not oversaturate to neon: $chroma", chroma <= 0.45f)

        val greenIslandDark = resolveMiuixAccent(
            DarkGreenIslandColorScheme,
            true,
            "green_island",
            CustomSurfaceTheme.GREEN_ISLAND
        )
        assertEquals(Color.White, greenIslandDark.onPrimary)
        assertTrue(contrast(greenIslandDark.primary, Color.White) >= 4.5)

        val webClassicDark = resolveMiuixAccent(
            DarkWebClassicColorScheme,
            true,
            "web_classic",
            CustomSurfaceTheme.WEB_CLASSIC
        )
        assertEquals(Color.White, webClassicDark.onPrimary)
        assertTrue(contrast(webClassicDark.primary, Color.White) >= 4.5)
    }
}
