package com.mioo.dao.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelReaderSettingsTest {

    @Test
    fun roundTripJsonPreservesAllFields() {
        val original = NovelReaderSettings(
            paperTheme = NovelPaperTheme.EYE_GREEN,
            fontSizeSp = 21.5f,
            lineHeightMultiplier = 1.85f,
            horizontalPaddingDp = 28,
            paragraphSpacingDp = 16,
            indentFirstLine = false,
            useSerifFont = true,
            volumeKeyPagingEnabled = false,
            volumeKeyReversed = true,
            pageTurnMode = NovelPageTurnMode.FADE,
            showFloorMeta = false
        )

        val encoded = original.toJsonString()
        val decoded = NovelReaderSettings.fromJsonString(encoded)

        assertEquals(original, decoded)
    }

    @Test
    fun invalidOrBlankJsonFallsBackToDefaults() {
        val defaults = NovelReaderSettings()

        assertEquals(defaults, NovelReaderSettings.fromJsonString(null))
        assertEquals(defaults, NovelReaderSettings.fromJsonString(""))
        assertEquals(defaults, NovelReaderSettings.fromJsonString("   \n\t "))
        assertEquals(defaults, NovelReaderSettings.fromJsonString("not-json"))
        assertEquals(defaults, NovelReaderSettings.fromJsonString("[]"))
        assertEquals(defaults, NovelReaderSettings.fromJsonString("{\"paperTheme\":"))
        assertEquals(defaults, NovelReaderSettings.fromJsonString("{\"paperTheme\":\"AUTO\"} trailing"))
    }

    @Test
    fun partialOrUnknownFieldsFallBackGracefully() {
        val partial = """
            {
              "paperTheme": "night_ink",
              "pageTurnMode": "UNKNOWN_MODE",
              "fontSizeSp": "not-a-number",
              "useSerifFont": true,
              "extraNested": {"a": [1, 2, true]}
            }
        """.trimIndent()

        val decoded = NovelReaderSettings.fromJsonString(partial)

        assertEquals(NovelPaperTheme.NIGHT_INK, decoded.paperTheme)
        assertEquals(NovelPageTurnMode.SLIDE, decoded.pageTurnMode)
        assertEquals(NovelReaderSettings.DEFAULT_FONT_SIZE_SP, decoded.fontSizeSp, 0.0001f)
        assertTrue(decoded.useSerifFont)
        assertTrue(decoded.indentFirstLine)
        assertFalse(decoded.volumeKeyReversed)
    }

    @Test
    fun normalizedAndDecodedClampOutOfRangeValues() {
        val low = NovelReaderSettings(
            fontSizeSp = 6f,
            lineHeightMultiplier = 0.8f,
            horizontalPaddingDp = 2,
            paragraphSpacingDp = -5
        ).normalized()

        assertEquals(NovelReaderSettings.MIN_FONT_SIZE_SP, low.fontSizeSp, 0.0001f)
        assertEquals(NovelReaderSettings.MIN_LINE_HEIGHT_MULTIPLIER, low.lineHeightMultiplier, 0.0001f)
        assertEquals(NovelReaderSettings.MIN_HORIZONTAL_PADDING_DP, low.horizontalPaddingDp)
        assertEquals(NovelReaderSettings.MIN_PARAGRAPH_SPACING_DP, low.paragraphSpacingDp)

        val highJson = """
            {
              "fontSizeSp": 99.0,
              "lineHeightMultiplier": 4.5,
              "horizontalPaddingDp": 120,
              "paragraphSpacingDp": 80
            }
        """.trimIndent()
        val high = NovelReaderSettings.fromJsonString(highJson)

        assertEquals(NovelReaderSettings.MAX_FONT_SIZE_SP, high.fontSizeSp, 0.0001f)
        assertEquals(NovelReaderSettings.MAX_LINE_HEIGHT_MULTIPLIER, high.lineHeightMultiplier, 0.0001f)
        assertEquals(NovelReaderSettings.MAX_HORIZONTAL_PADDING_DP, high.horizontalPaddingDp)
        assertEquals(NovelReaderSettings.MAX_PARAGRAPH_SPACING_DP, high.paragraphSpacingDp)

        val nonFinite = NovelReaderSettings(
            fontSizeSp = Float.NaN,
            lineHeightMultiplier = Float.POSITIVE_INFINITY
        ).normalized()

        assertEquals(NovelReaderSettings.DEFAULT_FONT_SIZE_SP, nonFinite.fontSizeSp, 0.0001f)
        assertEquals(NovelReaderSettings.DEFAULT_LINE_HEIGHT_MULTIPLIER, nonFinite.lineHeightMultiplier, 0.0001f)
    }

    @Test
    fun enumFromStoredHandlesWhitespaceCaseAndUnknowns() {
        assertEquals(NovelPaperTheme.AMOLED_BLACK, NovelPaperTheme.fromStored(" amoled_black "))
        assertEquals(NovelPaperTheme.AUTO, NovelPaperTheme.fromStored("missing"))
        assertEquals(NovelPageTurnMode.NONE, NovelPageTurnMode.fromStored(" none "))
        assertEquals(NovelPageTurnMode.SLIDE, NovelPageTurnMode.fromStored(null))
    }
}
