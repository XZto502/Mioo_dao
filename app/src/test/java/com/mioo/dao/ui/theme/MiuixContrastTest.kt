package com.mioo.dao.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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

    @Test
    fun dynamicAndThematicLightAndDarkPalettesKeepReadableBadgeTextContrast() {
        val dynamicCases = listOf(
            Triple(false, "dynamic", lightColorScheme(primary = Color(0xFF1D76A0))),
            Triple(false, "dynamic", lightColorScheme(primary = Color(0xFF6750A4))),
            Triple(false, "dynamic", lightColorScheme(primary = Color(0xFF2E7D32))),
            Triple(true, "dynamic", darkColorScheme(primary = Color(0xFFFFB4AB), onPrimary = Color(0xFF690005))),
            Triple(true, "dynamic", darkColorScheme(primary = Color(0xFFF9B6B2), onPrimary = Color(0xFF613331))),
            Triple(true, "dynamic", darkColorScheme(primary = Color(0xFF3E6580), onPrimary = Color(0xFF001E30)))
        )
        for ((dark, name, scheme) in dynamicCases) {
            val accent = resolveMiuixAccent(scheme, dark, name, CustomSurfaceTheme.NONE)
            val surface = resolveMiuixSurface(scheme, dark, name, CustomSurfaceTheme.NONE)
            val badgeBg = accent.badgeBackground(surface, dark)
            assertEquals("dynamic onPrimary dark=$dark", Color.White, accent.onPrimary)
            assertTrue("dynamic button dark=$dark", contrast(accent.primary, Color.White) >= 4.5)
            assertTrue("dynamic badge vs surface dark=$dark", contrast(surface, accent.badgeText) >= 4.5)
            assertTrue("dynamic badge vs badgeBg dark=$dark", contrast(badgeBg, accent.badgeText) >= 4.5)
        }

        val thematicCases = listOf(
            Triple(false, "green_island", LightGreenIslandColorScheme to CustomSurfaceTheme.GREEN_ISLAND),
            Triple(true, "green_island", DarkGreenIslandColorScheme to CustomSurfaceTheme.GREEN_ISLAND),
            Triple(false, "web_classic", LightWebClassicColorScheme to CustomSurfaceTheme.WEB_CLASSIC),
            Triple(true, "web_classic", DarkWebClassicColorScheme to CustomSurfaceTheme.WEB_CLASSIC)
        )
        for ((dark, name, pair) in thematicCases) {
            val (scheme, surfaceTheme) = pair
            val accent = resolveMiuixAccent(scheme, dark, name, surfaceTheme)
            val surface = resolveMiuixSurface(scheme, dark, name, surfaceTheme)
            val badgeBg = accent.badgeBackground(surface, dark)
            val thematicContainer = scheme.primaryContainer
                .copy(alpha = if (dark) 0.45f else 0.55f)
                .compositeOver(surface)
            assertEquals("$name onPrimary dark=$dark", Color.White, accent.onPrimary)
            assertTrue("$name button dark=$dark", contrast(accent.primary, Color.White) >= 4.5)
            assertTrue("$name badgeText vs surface dark=$dark", contrast(surface, accent.badgeText) >= 4.5)
            assertTrue("$name badgeText vs badgeBg dark=$dark", contrast(badgeBg, accent.badgeText) >= 4.5)
            assertTrue("$name badgeText vs container dark=$dark", contrast(thematicContainer, accent.badgeText) >= 4.5)
        }
    }

    @Test
    fun bridgedMaterialDarkSchemeKeepsReadablePrimaryAndMatchingOnPrimary() {
        val darkSchemes = listOf(
            "classic" to resolveFixedColorScheme("classic", darkTheme = true),
            "amoled" to resolveFixedColorScheme("amoled", darkTheme = true),
            "teal" to resolveFixedColorScheme("teal", darkTheme = true),
            "pink" to resolveFixedColorScheme("pink", darkTheme = true),
            "green" to resolveFixedColorScheme("green", darkTheme = true),
            "dynamic" to darkColorScheme(primary = Color(0xFFFFB4AB), onPrimary = Color(0xFF690005)),
            "dynamic" to darkColorScheme(primary = Color(0xFFF9B6B2), onPrimary = Color(0xFF613331)),
            "dynamic" to darkColorScheme(primary = Color(0xFFFFB4AB), onPrimary = Color.White)
        )
        val miuixDarkSurface = Color(0xFF1C1C1E)
        for ((name, scheme) in darkSchemes) {
            val accent = resolveMiuixAccent(scheme, darkTheme = true, name, CustomSurfaceTheme.NONE)
            val tokens = resolveMiuixMaterialAccentTokens(scheme, accent, darkTheme = true)
            val surface = resolveMiuixSurface(scheme, darkTheme = true, name, CustomSurfaceTheme.NONE)
            val badgeBg = accent.badgeBackground(surface, darkTheme = true)
            assertTrue("$name dark bridged primary vs #1C1C1E", contrast(tokens.primary, miuixDarkSurface) >= 4.5)
            assertTrue("$name dark bridged primary vs surface", contrast(tokens.primary, surface) >= 4.5)
            assertTrue("$name dark bridged primary vs badgeBg", contrast(tokens.primary, badgeBg) >= 4.5)
            assertTrue("$name dark bridged primary vs onPrimary", contrast(tokens.primary, tokens.onPrimary) >= 4.5)
            assertTrue("$name dark bridged secondary vs onSecondary", contrast(tokens.secondary, tokens.onSecondary) >= 4.5)
        }

        for (name in listOf("teal", "pink", "green", "classic")) {
            val scheme = resolveFixedColorScheme(name, darkTheme = false)
            val accent = resolveMiuixAccent(scheme, darkTheme = false, name, CustomSurfaceTheme.NONE)
            val tokens = resolveMiuixMaterialAccentTokens(scheme, accent, darkTheme = false)
            assertEquals("$name light bridged primary", accent.primary, tokens.primary)
            assertEquals("$name light bridged onPrimary", Color.White, tokens.onPrimary)
            if (name != "classic") {
                assertTrue("$name light bridged button contrast", contrast(tokens.primary, tokens.onPrimary) >= 4.5)
            }
        }
    }
}
