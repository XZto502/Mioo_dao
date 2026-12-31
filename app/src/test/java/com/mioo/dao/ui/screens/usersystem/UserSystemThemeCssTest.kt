package com.mioo.dao.ui.screens.usersystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserSystemThemeCssTest {

    private fun samplePalette(bottomSafePaddingDp: Int) = UserSystemWebPalette(
        primaryContainerHex = "#EADDFF",
        onPrimaryContainerHex = "#21005D",
        borderHex = "rgba(128, 128, 128, 0.220)",
        bottomSafePaddingDp = bottomSafePaddingDp
    )

    @Test
    fun colorFormatHelpersProduceValidCssValues() {
        assertEquals("#6750A4", colorToCssHex(0xFF6750A4.toInt()))
        assertEquals("#000000", colorToCssHex(0xFF000000.toInt()))
        assertEquals("rgba(255, 128, 0, 0.500)", colorToCssRgba(0xFFFF8000.toInt(), 0.5f))
    }

    @Test
    fun injectedCssStaysStrictlyNonIntrusiveAndPreservesOriginalWebpage() {
        val css = buildUserSystemInjectedCss(samplePalette(bottomSafePaddingDp = 4))
        assertTrue(css.contains("body::after"))
        assertTrue(css.contains("height: 16px;"))
        assertTrue(css.contains("body[data-type=\"login\"]"))
        assertTrue(css.contains("#334054"))
        assertTrue(css.contains(".mioo-qr-replaced-card"))
        assertTrue(css.contains(".mioo-imported-badge"))
        assertTrue(!css.contains("header.am-topbar"))
        assertTrue(!css.contains("color-scheme: dark"))
        assertTrue(!css.contains(".tpl-portlet"))
        assertTrue(!css.contains(".am-btn"))
        assertTrue(!css.contains("overflow: visible"))
        assertTrue(!css.contains("!important"))

        val tallCss = buildUserSystemInjectedCss(samplePalette(bottomSafePaddingDp = 128))
        assertTrue(tallCss.contains("height: 128px;"))
    }

    @Test
    fun injectThemeStyleScriptIsIdempotentAndSafelyEscaped() {
        val css = buildUserSystemInjectedCss(samplePalette(bottomSafePaddingDp = 96))
        val script = buildInjectThemeStyleScript(css)
        assertTrue(script.contains("mioo-usersystem-theme"))
        assertTrue(script.contains("getElementById(styleId)"))
        assertTrue(script.contains("\\n"))
        assertTrue(!script.contains(";\nvar el = document.createElement('style');\nel.id = styleId;\n}\n"))
    }
}
