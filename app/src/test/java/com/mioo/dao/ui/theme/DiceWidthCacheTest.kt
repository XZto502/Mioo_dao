package com.mioo.dao.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DiceWidthCacheTest {

    @Test
    fun boundedDiceWidthCache_hitsMatchingKeyAndDistinguishesAllKeyDimensions() {
        val cache = BoundedDiceWidthCache(maxEntries = 16)
        var measures = 0
        val baseKey = DiceBadgeWidthKey(
            badgeText = "42 [1,100]",
            fontSizeSp = 12.5f,
            fontScale = 1.0f,
            density = 3.0f,
            fontFamily = FontFamily.SansSerif,
            fontStyle = FontStyle.Normal
        )

        assertEquals(120, cache.getOrMeasure(baseKey) { measures++; 120 })
        assertEquals(120, cache.getOrMeasure(baseKey) { measures++; 999 })
        assertEquals(1, measures)

        val variants = listOf(
            baseKey.copy(badgeText = "99 [1,100]"),
            baseKey.copy(fontSizeSp = 14.0f),
            baseKey.copy(fontScale = 1.15f),
            baseKey.copy(density = 2.0f),
            baseKey.copy(fontFamily = FontFamily.Monospace),
            baseKey.copy(fontStyle = FontStyle.Italic)
        )
        variants.forEachIndexed { idx, variant ->
            val expected = 130 + idx
            assertEquals(expected, cache.getOrMeasure(variant) { measures++; expected })
        }
        assertEquals(1 + variants.size, measures)
    }

    @Test
    fun boundedDiceWidthCache_evictsLeastRecentlyUsedEntriesAboveMaxEntries() {
        val cache = BoundedDiceWidthCache(maxEntries = 2)
        val k1 = DiceBadgeWidthKey("1 [1,6]", 12.5f, 1f, 2f, FontFamily.Default)
        val k2 = DiceBadgeWidthKey("2 [1,6]", 12.5f, 1f, 2f, FontFamily.Default)
        val k3 = DiceBadgeWidthKey("3 [1,6]", 12.5f, 1f, 2f, FontFamily.Default)

        cache.put(k1, 50)
        cache.put(k2, 60)
        // Touch k1 so k2 becomes least recently used.
        assertEquals(50, cache.get(k1))
        cache.put(k3, 70)

        assertEquals(2, cache.size())
        assertNotNull(cache.get(k1))
        assertNull(cache.get(k2))
        assertNotNull(cache.get(k3))
    }

    @Test
    fun buildReadingCardStyles_precomputesScaledDiceBadgeStyleAndFontFamily() {
        val scaled = Typography.scale(1.2f).withFontFamily(FontFamily.Serif)
        val styles = buildReadingCardStyles(
            colorScheme = lightColorScheme(),
            typography = scaled,
            dark = false
        )
        assertEquals(scaled.bodyMedium.fontSize.value / 14f, styles.diceScale, 0.0001f)
        assertEquals((12.5f * styles.diceScale).sp, styles.diceBadgeStyle.fontSize)
        assertEquals(FontFamily.Serif, styles.diceBadgeStyle.fontFamily)
    }
}
