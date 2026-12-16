package com.mioo.dao.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.mioo.dao.ui.screens.settings.availableThemeColorOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GreenIslandThemeTest {

    @Test
    fun lightGreenIslandReadingStylesMatchClassicPalette() {
        val styles = buildReadingCardStyles(
            colorScheme = LightGreenIslandColorScheme,
            typography = Typography,
            dark = false,
            surfaceTheme = CustomSurfaceTheme.GREEN_ISLAND
        )
        assertEquals(Color(0xFFF4F9F4), styles.cardColor)
        assertEquals(Color(0xFFBFD9C4), styles.cardBorderColor)
        assertEquals(Color(0xFF1E2D22), styles.bodyTextColor)
        assertEquals(Color(0xFFE5F2E7), styles.quoteBg)
        assertEquals(Color(0xFF789922).copy(alpha = 0.88f), styles.quoteStripeColor)
        assertEquals(Color(0xFF2E7D32), styles.quoteLinkColor)
    }

    @Test
    fun darkGreenIslandReadingStylesMatchDarkSagePalette() {
        val styles = buildReadingCardStyles(
            colorScheme = DarkGreenIslandColorScheme,
            typography = Typography,
            dark = true,
            surfaceTheme = CustomSurfaceTheme.GREEN_ISLAND
        )
        assertEquals(Color(0xFF17231B), styles.cardColor)
        assertNull(styles.cardBorder)
        assertEquals(Color(0xFFE2ECE4), styles.bodyTextColor)
        assertEquals(Color(0xFF1E2E23), styles.quoteBg)
        assertEquals(Color(0xFF81C784), styles.quoteLinkColor)
    }

    @Test
    fun nonGreenIslandLightPaletteRemainsUnchanged() {
        val styles = buildReadingCardStyles(
            colorScheme = lightColorScheme(),
            typography = Typography,
            dark = false,
            surfaceTheme = CustomSurfaceTheme.NONE
        )
        assertEquals(Color(0xFFFCFCFD), styles.cardColor)
        assertEquals(Color(0xFF242629), styles.bodyTextColor)
    }

    @Test
    fun webClassicReadingStylesMatchXIslandWebPalette() {
        val lightStyles = buildReadingCardStyles(
            colorScheme = LightWebClassicColorScheme,
            typography = Typography,
            dark = false,
            surfaceTheme = CustomSurfaceTheme.WEB_CLASSIC
        )
        assertEquals(Color(0xFFF0E0D6), lightStyles.cardColor)
        assertEquals(Color(0xFFD9BFB7), lightStyles.cardBorderColor)
        assertEquals(Color(0xFF5A1E1A), lightStyles.bodyTextColor)
        assertEquals(Color(0xFFE6D3C7), lightStyles.quoteBg)
        assertEquals(Color(0xFF789922).copy(alpha = 0.9f), lightStyles.quoteStripeColor)
        assertEquals(Color(0xFF608018), lightStyles.quoteLinkColor)

        val darkStyles = buildReadingCardStyles(
            colorScheme = DarkWebClassicColorScheme,
            typography = Typography,
            dark = true,
            surfaceTheme = CustomSurfaceTheme.WEB_CLASSIC
        )
        assertEquals(Color(0xFF251D1A), darkStyles.cardColor)
        assertNull(darkStyles.cardBorder)
        assertEquals(Color(0xFFF0E4DC), darkStyles.bodyTextColor)
        assertEquals(Color(0xFF2E231F), darkStyles.quoteBg)
        assertEquals(Color(0xFFA6C85A), darkStyles.quoteLinkColor)
    }

    @Test
    fun webClassicThemeOptionIsHiddenUntilUnlockedOrActive() {
        val lockedKeys = availableThemeColorOptions(
            darkNow = false,
            greenIslandUnlocked = false,
            webClassicUnlocked = false
        ).map { it.first }
        assertFalse("web_classic" in lockedKeys)

        val unlockedOptions = availableThemeColorOptions(
            darkNow = false,
            greenIslandUnlocked = false,
            webClassicUnlocked = true
        )
        assertTrue(("web_classic" to "经典网页 (X岛网页端)") in unlockedOptions)

        val restoredKeys = availableThemeColorOptions(
            darkNow = true,
            greenIslandUnlocked = false,
            webClassicUnlocked = false,
            currentThemeColor = "web_classic"
        ).map { it.first }
        assertTrue("web_classic" in restoredKeys)
    }

    @Test
    fun greenIslandThemeOptionIsHiddenUntilUnlockedOrActive() {
        val lockedKeys = availableThemeColorOptions(darkNow = false, greenIslandUnlocked = false).map { it.first }
        assertFalse("green_island" in lockedKeys)

        val unlockedLightOptions = availableThemeColorOptions(darkNow = false, greenIslandUnlocked = true)
        assertTrue(("green_island" to "早苗绿 (Sanae Green)") in unlockedLightOptions)

        val unlockedDarkKeys = availableThemeColorOptions(darkNow = true, greenIslandUnlocked = true).map { it.first }
        assertTrue("green_island" in unlockedDarkKeys)
        assertTrue("amoled" in unlockedDarkKeys)

        val restoredKeys = availableThemeColorOptions(
            darkNow = false,
            greenIslandUnlocked = false,
            currentThemeColor = "green_island"
        ).map { it.first }
        assertTrue("green_island" in restoredKeys)
    }
}
