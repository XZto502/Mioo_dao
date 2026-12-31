package com.mioo.dao.ui.theme

import androidx.compose.material3.lightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingLineHeightScopeTest {

    @Test
    fun lineHeightScaleAffectsOnlyThreadBodyAndQuoteStyles() {
        val baseStyles = buildReadingCardStyles(
            colorScheme = lightColorScheme(),
            typography = Typography,
            dark = false,
            lineHeightScale = 1.0f
        )
        val scaledStyles = buildReadingCardStyles(
            colorScheme = lightColorScheme(),
            typography = Typography,
            dark = false,
            lineHeightScale = 1.8f
        )

        assertEquals(baseStyles.bodyMediumStyle.lineHeight.value * 1.8f, scaledStyles.bodyMediumStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.quoteBodyStyle.lineHeight.value * 1.8f, scaledStyles.quoteBodyStyle.lineHeight.value, 0.01f)

        assertEquals(baseStyles.compactBodyMediumStyle.lineHeight.value, scaledStyles.compactBodyMediumStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.pillStyle.lineHeight.value, scaledStyles.pillStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.metaStyle.lineHeight.value, scaledStyles.metaStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.identityNormalStyle.lineHeight.value, scaledStyles.identityNormalStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.poBadgeStyle.lineHeight.value, scaledStyles.poBadgeStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.replyBadgeStyle.lineHeight.value, scaledStyles.replyBadgeStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.quoteNoStyle.lineHeight.value, scaledStyles.quoteNoStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.quoteIdNormalStyle.lineHeight.value, scaledStyles.quoteIdNormalStyle.lineHeight.value, 0.01f)
        assertEquals(baseStyles.quotePoBadgeStyle.lineHeight.value, scaledStyles.quotePoBadgeStyle.lineHeight.value, 0.01f)
    }

    @Test
    fun fontSizeScaleAndLineHeightScaleComposeOnlyForThreadBody() {
        val scaledTypography = Typography.scale(1.25f)
        val styles = buildReadingCardStyles(
            colorScheme = lightColorScheme(),
            typography = scaledTypography,
            dark = false,
            lineHeightScale = 1.6f
        )

        assertEquals(Typography.bodyMedium.lineHeight.value * 1.25f, scaledTypography.bodyMedium.lineHeight.value, 0.01f)
        assertEquals(23.5f * 1.25f * 1.6f, styles.bodyMediumStyle.lineHeight.value, 0.01f)
        assertEquals(23.5f * 1.25f, styles.compactBodyMediumStyle.lineHeight.value, 0.01f)
        assertEquals(14f * 1.25f, styles.pillStyle.lineHeight.value, 0.01f)
    }
}
