package com.mioo.dao.ui.screens.usersystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserSystemThemeCssTest {

    private fun samplePalette(isDark: Boolean, bottomSafePaddingDp: Int) = UserSystemWebPalette(
        pageBgHex = if (isDark) "#0E1015" else "#F0F1F4",
        cardBgHex = if (isDark) "#16181E" else "#FFFFFF",
        inputBgHex = if (isDark) "#1F222A" else "#F4F5F8",
        stripeBgHex = "rgba(128, 128, 128, 0.060)",
        textPrimaryHex = if (isDark) "#E6E1E5" else "#1D1B20",
        textSecondaryHex = if (isDark) "#CAC4D0" else "#49454F",
        primaryHex = "#6750A4",
        primaryContainerHex = "#EADDFF",
        onPrimaryContainerHex = "#21005D",
        borderHex = "rgba(128, 128, 128, 0.220)",
        isDark = isDark,
        bottomSafePaddingDp = bottomSafePaddingDp
    )

    @Test
    fun colorFormatHelpersProduceValidCssValues() {
        assertEquals("#6750A4", colorToCssHex(0xFF6750A4.toInt()))
        assertEquals("#000000", colorToCssHex(0xFF000000.toInt()))
        assertEquals("rgba(255, 128, 0, 0.500)", colorToCssRgba(0xFFFF8000.toInt(), 0.5f))
    }

    @Test
    fun lightModeKeepsMinimalAdaptationWithoutHeavyOverrides() {
        val lightCss = buildUserSystemInjectedCss(samplePalette(isDark = false, bottomSafePaddingDp = 4))
        assertTrue(lightCss.contains("height: auto !important;"))
        assertTrue(lightCss.contains("overflow: visible !important;"))
        assertTrue(lightCss.contains("body::after"))
        assertTrue(lightCss.contains("height: 16px;"))
        assertTrue(lightCss.contains("display: none !important;"))
        assertTrue(lightCss.contains(".mioo-qr-replaced-card"))
        assertTrue(lightCss.contains(".mioo-imported-badge"))
        assertTrue(!lightCss.contains("color-scheme: dark;"))
        assertTrue(!lightCss.contains(".am-btn"))
        assertTrue(!lightCss.contains("overflow-x: hidden"))
        assertTrue(!lightCss.contains("\na {\n"))
    }

    @Test
    fun darkModeAdaptsSurfacesWithoutPillReskinOrClipping() {
        val darkCss = buildUserSystemInjectedCss(samplePalette(isDark = true, bottomSafePaddingDp = 128))
        assertTrue(darkCss.contains("color-scheme: dark;"))
        assertTrue(darkCss.contains("height: auto !important;"))
        assertTrue(darkCss.contains("overflow: visible !important;"))
        assertTrue(darkCss.contains("body::after"))
        assertTrue(darkCss.contains("height: 128px;"))
        assertTrue(darkCss.contains(".mioo-qr-replaced-card"))
        assertTrue(darkCss.contains(".mioo-imported-badge"))
        assertTrue(darkCss.contains("img[src*=\"verify.html\"]"))
        assertTrue(darkCss.contains("background: #ffffff !important;"))
        assertTrue(!darkCss.contains(".am-btn-primary"))
        assertTrue(!darkCss.contains("overflow-x: hidden"))
    }

    @Test
    fun injectThemeStyleScriptIsIdempotentAndSafelyEscaped() {
        val css = buildUserSystemInjectedCss(samplePalette(isDark = true, bottomSafePaddingDp = 96))
        val script = buildInjectThemeStyleScript(css)
        assertTrue(script.contains("mioo-usersystem-theme"))
        assertTrue(script.contains("getElementById(styleId)"))
        assertTrue(script.contains("\\n"))
        assertTrue(!script.contains(";\nvar el = document.createElement('style');\nel.id = styleId;\n}\n"))
    }
}
