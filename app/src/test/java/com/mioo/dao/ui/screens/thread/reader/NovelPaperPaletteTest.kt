package com.mioo.dao.ui.screens.thread.reader

import com.mioo.dao.data.model.NovelPaperTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelPaperPaletteTest {

    private val concreteThemes = listOf(
        NovelPaperTheme.WARM_PAPER,
        NovelPaperTheme.PURE_PAPER,
        NovelPaperTheme.EYE_GREEN,
        NovelPaperTheme.NIGHT_INK,
        NovelPaperTheme.AMOLED_BLACK
    )

    @Test
    fun allFivePalettesMeetWcagContrastThresholds() {
        for (theme in concreteThemes) {
            val palette = resolveNovelPaperPalette(theme, appDarkTheme = false)
            assertEquals(theme, palette.theme)

            val textContrast = wcagContrastRatio(palette.text, palette.background)
            assertTrue(
                "Expected text contrast >= 7.0 for $theme, got $textContrast",
                textContrast >= 7.0f
            )

            val accentContrast = wcagContrastRatio(palette.accent, palette.background)
            assertTrue(
                "Expected accent contrast >= 4.5 for $theme, got $accentContrast",
                accentContrast >= 4.5f
            )
        }
    }

    @Test
    fun autoThemeResolvesToWarmPaperInLightAndNightInkInDark() {
        val lightAuto = resolveNovelPaperPalette(NovelPaperTheme.AUTO, appDarkTheme = false)
        assertEquals(NovelPaperTheme.WARM_PAPER, lightAuto.theme)
        assertFalse(lightAuto.isDark)
        assertEquals(resolveNovelPaperPalette(NovelPaperTheme.WARM_PAPER, appDarkTheme = false), lightAuto)

        val darkAuto = resolveNovelPaperPalette(NovelPaperTheme.AUTO, appDarkTheme = true)
        assertEquals(NovelPaperTheme.NIGHT_INK, darkAuto.theme)
        assertTrue(darkAuto.isDark)
        assertEquals(resolveNovelPaperPalette(NovelPaperTheme.NIGHT_INK, appDarkTheme = true), darkAuto)
    }

    @Test
    fun explicitThemesPreserveDarkFlagRegardlessOfAppTheme() {
        for (appDark in listOf(false, true)) {
            assertFalse(resolveNovelPaperPalette(NovelPaperTheme.WARM_PAPER, appDark).isDark)
            assertFalse(resolveNovelPaperPalette(NovelPaperTheme.PURE_PAPER, appDark).isDark)
            assertFalse(resolveNovelPaperPalette(NovelPaperTheme.EYE_GREEN, appDark).isDark)
            assertTrue(resolveNovelPaperPalette(NovelPaperTheme.NIGHT_INK, appDark).isDark)
            assertTrue(resolveNovelPaperPalette(NovelPaperTheme.AMOLED_BLACK, appDark).isDark)
        }
    }
}
