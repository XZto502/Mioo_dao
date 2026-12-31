package com.mioo.dao.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.model.UiStyle

/**
 * Precomputed immutable card typography and chrome shared across every visible list row.
 * Eliminates repeated per-row [TextStyle.copy], luminance checks, and [BorderStroke] allocations.
 */
@Immutable
data class ReadingCardStyles(
    val darkTheme: Boolean,
    val cardColor: Color,
    val cardBorder: BorderStroke?,
    val bodyMediumStyle: TextStyle,
    val compactBodyMediumStyle: TextStyle,
    val bodyTextColor: Color,
    val metaStyle: TextStyle,
    val identityNormalStyle: TextStyle,
    val identityBoldStyle: TextStyle,
    val poBadgeStyle: TextStyle,
    val pillStyle: TextStyle,
    val replyBadgeStyle: TextStyle,
    val replyPillBg: Color,
    val quoteLinkColor: Color,
    val quoteColorArgb: Int,
    val quoteBg: Color,
    val quoteStripeColor: Color,
    val quoteBodyStyle: TextStyle,
    val quoteNoStyle: TextStyle,
    val quoteIdNormalStyle: TextStyle,
    val quoteIdBoldStyle: TextStyle,
    val quotePoBadgeStyle: TextStyle,
    val thumbBorderColor: Color,
    val thumbPlaceholderPainter: ColorPainter,
    val cardBorderColor: Color?,
    val toolbarColorArgb: Int,
    val metaColoredStyle: TextStyle,
    val identityNormalColoredStyle: TextStyle,
    val identityPoColoredStyle: TextStyle,
    val identityAdminColoredStyle: TextStyle,
    val poBadgeBgColor: Color,
    val poBadgeColoredStyle: TextStyle,
    val quoteNoColoredStyle: TextStyle,
    val quoteIdNormalColoredStyle: TextStyle,
    val quoteIdPoColoredStyle: TextStyle,
    val quoteIdAdminColoredStyle: TextStyle,
    val quotePoBadgeBgColor: Color,
    val quotePoBadgeColoredStyle: TextStyle,
    val replyBadgeColoredStyle: TextStyle,
    val pillDefaultContainerColor: Color,
    val pillDefaultColoredStyle: TextStyle,
    val subjectTitleColoredStyle: TextStyle,
    val subjectNameColoredStyle: TextStyle,
    val replyPillMiuixBg: Color,
    val replyPillIconColor: Color,
    val diceScale: Float = 1.0f,
    val diceBadgeStyle: TextStyle = TextStyle.Default
)

val LocalReadingCardStyles = staticCompositionLocalOf<ReadingCardStyles?> { null }
val LocalThreadLineHeightScale = staticCompositionLocalOf { 1.0f }

internal data class DiceBadgeWidthKey(
    val badgeText: String,
    val fontSizeSp: Float,
    val fontScale: Float,
    val density: Float,
    val fontFamily: FontFamily?,
    val fontStyle: FontStyle? = null
)

internal class BoundedDiceWidthCache(private val maxEntries: Int = 256) {
    private val entries = object : LinkedHashMap<DiceBadgeWidthKey, Int>(maxEntries + 16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<DiceBadgeWidthKey, Int>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: DiceBadgeWidthKey): Int? = entries[key]

    @Synchronized
    fun put(key: DiceBadgeWidthKey, widthPx: Int) {
        entries[key] = widthPx
    }

    fun getOrMeasure(key: DiceBadgeWidthKey, measure: () -> Int): Int {
        get(key)?.let { return it }
        val measured = measure()
        put(key, measured)
        return measured
    }

    @Synchronized
    fun size(): Int = entries.size
}

@Immutable
class SharedDiceMeasurer internal constructor(
    private val textMeasurer: TextMeasurer,
    private val widthCache: BoundedDiceWidthCache = BoundedDiceWidthCache(maxEntries = 256)
) {
    fun measureBadgeWidthPx(
        badgeText: String,
        style: TextStyle,
        density: Density
    ): Int {
        val key = DiceBadgeWidthKey(
            badgeText = badgeText,
            fontSizeSp = style.fontSize.value,
            fontScale = density.fontScale,
            density = density.density,
            fontFamily = style.fontFamily,
            fontStyle = style.fontStyle
        )
        return widthCache.getOrMeasure(key) {
            textMeasurer.measure(
                text = AnnotatedString(badgeText),
                style = style,
                maxLines = 1,
                softWrap = false
            ).size.width
        }
    }
}

val LocalDiceMeasurer = staticCompositionLocalOf<SharedDiceMeasurer?> { null }

internal fun buildReadingCardStyles(
    colorScheme: ColorScheme,
    typography: Typography,
    dark: Boolean,
    adminColor: Color = colorScheme.error,
    surfaceTheme: CustomSurfaceTheme = CustomSurfaceTheme.NONE,
    lineHeightScale: Float = 1.0f,
    uiStyle: UiStyle = UiStyle.MATERIAL,
    miuixColors: top.yukonga.miuix.kmp.theme.Colors? = null
): ReadingCardStyles {
    val base = typography.bodyMedium
    val scaleSize = base.fontSize.value / 14f
    val bodyLineScale = scaleSize * lineHeightScale
    val isMiuix = uiStyle == UiStyle.MIUIX
    val isMiuixDefault = isMiuix && surfaceTheme == CustomSurfaceTheme.NONE
    val cardColor = when {
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF17231B) else Color(0xFFF4F9F4)
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        isMiuixDefault -> colorScheme.surface
        colorScheme.background == Color.Black -> Color(0xFF0E0F12)
        dark -> colorScheme.surfaceContainerLow.copy(alpha = 1f)
        else -> Color(0xFFFCFCFD)
    }
    val cardBorder = when {
        dark || isMiuixDefault -> null
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> BorderStroke(0.5.dp, Color(0xFFBFD9C4))
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> BorderStroke(0.5.dp, Color(0xFFD9BFB7))
        else -> BorderStroke(0.5.dp, colorScheme.onSurface.copy(alpha = 0.06f))
    }
    val bodyTextColor = when {
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFFE2ECE4) else Color(0xFF1E2D22)
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFF0E4DC) else Color(0xFF5A1E1A)
        isMiuixDefault && dark -> Color(0xFFE8E8ED)
        isMiuixDefault -> Color(0xFF1C1C1E)
        dark -> Color(0xFFE3E6EA)
        else -> Color(0xFF242629)
    }
    val bodyStyle = base.copy(
        fontSize = (15f * scaleSize).sp,
        lineHeight = ((if (isMiuix) 24f else 23.5f) * bodyLineScale).sp,
        fontWeight = if (isMiuix) FontWeight.Normal else FontWeight.Medium,
        letterSpacing = if (isMiuix) 0.1.sp else 0.25.sp,
        color = bodyTextColor
    )
    val compactBodyStyle = bodyStyle.copy(
        lineHeight = ((if (isMiuix) 24f else 23.5f) * scaleSize).sp
    )
    val metaStyle = base.copy(
        fontSize = (11.5f * scaleSize).sp,
        lineHeight = (16f * scaleSize).sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    )
    val identityNormalStyle = base.copy(
        fontSize = ((if (isMiuix) 12.5f else 12f) * scaleSize).sp,
        lineHeight = (16f * scaleSize).sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = if (isMiuix) 0.1.sp else 0.3.sp
    )
    val identityBoldStyle = identityNormalStyle.copy(fontWeight = if (isMiuix) FontWeight.SemiBold else FontWeight.Bold)
    val poBadgeStyle = base.copy(
        fontSize = (if (isMiuix) 10.5f else 11f).sp,
        lineHeight = (if (isMiuix) 11f else 11f).sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val pillStyle = base.copy(
        fontSize = (10.5f * scaleSize).sp,
        lineHeight = (14f * scaleSize).sp,
        fontWeight = if (isMiuix) FontWeight.Medium else FontWeight.Bold,
        letterSpacing = 0.sp
    )
    val replyBadgeStyle = typography.labelMedium.copy(
        fontSize = (if (isMiuix) 12f else 11.5f).sp,
        lineHeight = (if (isMiuix) 12f else 11.5f).sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val replyPillBg = if (isMiuixDefault) {
        colorScheme.primary.copy(alpha = if (dark) 0.20f else 0.11f)
    } else {
        colorScheme.primaryContainer.copy(alpha = 0.4f)
    }
    val quoteLinkColor = when {
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFA6C85A) else Color(0xFF608018)
        isMiuixDefault && dark -> miuixColors?.onTertiaryContainer ?: colorScheme.primary
        else -> colorScheme.primary
    }
    val quoteColorArgb = quoteLinkColor.toArgb()
    val quoteBg = when {
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF1E2E23) else Color(0xFFE5F2E7)
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF2E231F) else Color(0xFFE6D3C7)
        isMiuixDefault && dark -> Color(0xFF26262A)
        isMiuixDefault -> Color(0xFFF4F5F8)
        else -> colorScheme.onSurface.copy(alpha = if (dark) 0.05f else 0.035f)
    }
    val quoteStripeColor = when {
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF9AC44B).copy(alpha = 0.85f) else Color(0xFF789922).copy(alpha = 0.88f)
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFA6C85A).copy(alpha = 0.85f) else Color(0xFF789922).copy(alpha = 0.9f)
        isMiuixDefault -> colorScheme.primary.copy(alpha = if (dark) 0.82f else 0.78f)
        else -> colorScheme.primary.copy(alpha = 0.40f)
    }
    val quoteBodyStyle = base.copy(
        fontSize = (13.5f * scaleSize).sp,
        lineHeight = (20f * bodyLineScale).sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        color = if (isMiuixDefault) {
            if (dark) Color(0xFFAEAEB2) else Color(0xFF48484A)
        } else {
            colorScheme.onSurface.copy(alpha = 0.75f)
        }
    )
    val quoteNoStyle = base.copy(
        fontSize = (11f * scaleSize).sp,
        lineHeight = (16f * scaleSize).sp,
        fontWeight = if (isMiuix) FontWeight.Medium else FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    )
    val quoteIdNormalStyle = base.copy(
        fontSize = (11f * scaleSize).sp,
        lineHeight = (16f * scaleSize).sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    )
    val quoteIdBoldStyle = quoteIdNormalStyle.copy(fontWeight = FontWeight.SemiBold)
    val quotePoBadgeStyle = base.copy(
        fontSize = (10f * scaleSize).sp,
        lineHeight = (10f * scaleSize).sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val thumbBorderColor = if (isMiuixDefault) {
        colorScheme.outlineVariant.copy(alpha = 0.55f)
    } else {
        colorScheme.onSurface.copy(alpha = 0.12f)
    }
    val thumbPlaceholderPainter = ColorPainter(colorScheme.surfaceVariant.copy(alpha = if (isMiuixDefault) 0.75f else 0.3f))
    val cardBorderColor = when {
        dark || isMiuixDefault -> null
        surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> Color(0xFFBFD9C4)
        surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> Color(0xFFD9BFB7)
        else -> colorScheme.onSurface.copy(alpha = 0.06f)
    }
    val toolbarColorArgb = colorScheme.surface.toArgb()
    val metaColoredStyle = metaStyle.copy(
        color = if (isMiuixDefault) {
            if (dark) Color(0xFF92929A) else Color(0xFF68686D)
        } else {
            colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        }
    )
    val identityNormalColoredStyle = identityNormalStyle.copy(
        color = if (isMiuixDefault) {
            if (dark) Color(0xFFAEAEB2) else Color(0xFF48484A)
        } else {
            colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
        }
    )
    val identityPoColoredStyle = identityBoldStyle.copy(
        color = if (isMiuixDefault) colorScheme.onSurface else colorScheme.onSurface
    )
    val identityAdminColoredStyle = identityBoldStyle.copy(color = adminColor)
    val poBadgeBgColor = if (isMiuixDefault) colorScheme.primaryContainer else colorScheme.secondaryContainer
    val poBadgeColoredStyle = poBadgeStyle.copy(
        color = if (isMiuixDefault) (miuixColors?.onTertiaryContainer ?: colorScheme.primary) else colorScheme.onSecondaryContainer
    )
    val quoteNoColoredStyle = quoteNoStyle.copy(
        color = when {
            surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF9AC44B) else Color(0xFF5A7A1E)
            surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFA6C85A) else Color(0xFF5C7817)
            isMiuixDefault -> (miuixColors?.onTertiaryContainer ?: colorScheme.primary).copy(alpha = 0.90f)
            else -> colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        }
    )
    val quoteIdNormalColoredStyle = quoteIdNormalStyle.copy(color = colorScheme.onSurfaceVariant.copy(alpha = 0.78f))
    val quoteIdPoColoredStyle = quoteIdBoldStyle.copy(color = colorScheme.onSurface)
    val quoteIdAdminColoredStyle = quoteIdBoldStyle.copy(color = adminColor)
    val quotePoBadgeBgColor = if (isMiuixDefault) colorScheme.primaryContainer else colorScheme.secondaryContainer
    val quotePoBadgeColoredStyle = quotePoBadgeStyle.copy(
        color = if (isMiuixDefault) (miuixColors?.onTertiaryContainer ?: colorScheme.primary) else colorScheme.onSecondaryContainer
    )
    val replyBadgeColoredStyle = replyBadgeStyle.copy(color = miuixColors?.onTertiaryContainer ?: quoteLinkColor)
    val pillDefaultContainerColor = miuixColors?.secondaryContainer ?: colorScheme.primary.copy(alpha = 0.12f)
    val pillDefaultColoredStyle = pillStyle.copy(
        color = miuixColors?.onSurfaceVariantSummary ?: colorScheme.primary
    )
    val subjectTitleColoredStyle = base.copy(
        fontSize = if (isMiuix) 16.5.sp else 15.5.sp,
        lineHeight = if (isMiuix) 22.sp else 21.sp,
        letterSpacing = if (isMiuix) (-0.15).sp else 0.sp,
        fontWeight = FontWeight.SemiBold,
        color = miuixColors?.onBackground ?: colorScheme.onSurface
    )
    val subjectNameColoredStyle = base.copy(
        fontSize = if (isMiuix) 12.5.sp else 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        color = miuixColors?.onSurfaceVariantSummary ?: colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
    )
    val replyPillMiuixBg = miuixColors?.tertiaryContainer ?: replyPillBg
    val replyPillIconColor = miuixColors?.onTertiaryContainer ?: quoteLinkColor
    val diceScale = scaleSize
    val diceBadgeStyle = typography.bodyLarge.merge(
        TextStyle(
            fontSize = (12.5f * diceScale).sp,
            lineHeight = (12.5f * diceScale).sp,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            fontWeight = FontWeight.Medium,
            fontFamily = base.fontFamily
        )
    )
    return ReadingCardStyles(
        darkTheme = dark,
        cardColor = cardColor,
        cardBorder = cardBorder,
        bodyMediumStyle = bodyStyle,
        compactBodyMediumStyle = compactBodyStyle,
        bodyTextColor = bodyTextColor,
        metaStyle = metaStyle,
        identityNormalStyle = identityNormalStyle,
        identityBoldStyle = identityBoldStyle,
        poBadgeStyle = poBadgeStyle,
        pillStyle = pillStyle,
        replyBadgeStyle = replyBadgeStyle,
        replyPillBg = replyPillBg,
        quoteLinkColor = quoteLinkColor,
        quoteColorArgb = quoteColorArgb,
        quoteBg = quoteBg,
        quoteStripeColor = quoteStripeColor,
        quoteBodyStyle = quoteBodyStyle,
        quoteNoStyle = quoteNoStyle,
        quoteIdNormalStyle = quoteIdNormalStyle,
        quoteIdBoldStyle = quoteIdBoldStyle,
        quotePoBadgeStyle = quotePoBadgeStyle,
        thumbBorderColor = thumbBorderColor,
        thumbPlaceholderPainter = thumbPlaceholderPainter,
        cardBorderColor = cardBorderColor,
        toolbarColorArgb = toolbarColorArgb,
        metaColoredStyle = metaColoredStyle,
        identityNormalColoredStyle = identityNormalColoredStyle,
        identityPoColoredStyle = identityPoColoredStyle,
        identityAdminColoredStyle = identityAdminColoredStyle,
        poBadgeBgColor = poBadgeBgColor,
        poBadgeColoredStyle = poBadgeColoredStyle,
        quoteNoColoredStyle = quoteNoColoredStyle,
        quoteIdNormalColoredStyle = quoteIdNormalColoredStyle,
        quoteIdPoColoredStyle = quoteIdPoColoredStyle,
        quoteIdAdminColoredStyle = quoteIdAdminColoredStyle,
        quotePoBadgeBgColor = quotePoBadgeBgColor,
        quotePoBadgeColoredStyle = quotePoBadgeColoredStyle,
        replyBadgeColoredStyle = replyBadgeColoredStyle,
        pillDefaultContainerColor = pillDefaultContainerColor,
        pillDefaultColoredStyle = pillDefaultColoredStyle,
        subjectTitleColoredStyle = subjectTitleColoredStyle,
        subjectNameColoredStyle = subjectNameColoredStyle,
        replyPillMiuixBg = replyPillMiuixBg,
        replyPillIconColor = replyPillIconColor,
        diceScale = diceScale,
        diceBadgeStyle = diceBadgeStyle
    )
}

// Ratios use the project's font-size-scaled typography; thread line-height applies only to thread body/quote styles.
@Composable
fun readingTextStyle(size: Float, height: Float, weight: FontWeight = FontWeight.Normal): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val scaleSize = base.fontSize.value / 14f
    return base.copy(fontSize = (size * scaleSize).sp,
        lineHeight = (height * scaleSize).sp, fontWeight = weight,
        letterSpacing = 0.sp)
}

@Composable
fun readingBodyStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceTheme = LocalCustomSurfaceTheme.current
    val lineHeightScale = LocalThreadLineHeightScale.current
    return remember(base, dark, surfaceTheme, lineHeightScale) {
        val scaleSize = base.fontSize.value / 14f
        base.copy(
            fontSize = (15f * scaleSize).sp,
            lineHeight = (23.5f * scaleSize * lineHeightScale).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.25.sp,
            color = when {
                surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFFE2ECE4) else Color(0xFF1E2D22)
                surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFF0E4DC) else Color(0xFF5A1E1A)
                dark -> Color(0xFFE3E6EA)
                else -> Color(0xFF242629)
            }
        )
    }
}

@Composable
fun readingCompactBodyStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surfaceTheme = LocalCustomSurfaceTheme.current
    return remember(base, dark, surfaceTheme) {
        val scaleSize = base.fontSize.value / 14f
        base.copy(
            fontSize = (15f * scaleSize).sp,
            lineHeight = (23.5f * scaleSize).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.25.sp,
            color = when {
                surfaceTheme == CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFFE2ECE4) else Color(0xFF1E2D22)
                surfaceTheme == CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFFF0E4DC) else Color(0xFF5A1E1A)
                dark -> Color(0xFFE3E6EA)
                else -> Color(0xFF242629)
            }
        )
    }
}

@Composable
fun readingQuoteStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val onSurface = MaterialTheme.colorScheme.onSurface
    val lineHeightScale = LocalThreadLineHeightScale.current
    return remember(base, onSurface, lineHeightScale) {
        val scaleSize = base.fontSize.value / 14f
        base.copy(
            fontSize = (13.5f * scaleSize).sp,
            lineHeight = (19.5f * scaleSize * lineHeightScale).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
            color = onSurface.copy(alpha = 0.75f)
        )
    }
}

@Composable
fun readingMetaStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    return remember(base) {
        val scaleSize = base.fontSize.value / 14f
        base.copy(
            fontSize = (11.5f * scaleSize).sp,
            lineHeight = (16f * scaleSize).sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
            fontFeatureSettings = "tnum"
        )
    }
}

@Composable
fun readingTitleStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    return remember(base) {
        val scaleSize = base.fontSize.value / 14f
        base.copy(
            fontSize = (16.5f * scaleSize).sp,
            lineHeight = (23f * scaleSize).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp
        )
    }
}

@Composable
fun readingBackground(): Color = when {
    LocalCustomSurfaceTheme.current != CustomSurfaceTheme.NONE -> MaterialTheme.colorScheme.background
    LocalUiStyle.current == UiStyle.MIUIX -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background
    MaterialTheme.colorScheme.background.luminance() < 0.5f -> MaterialTheme.colorScheme.background
    else -> Color(0xFFF5F6F8)
}

/** Opaque backing for the entire reply composer, including the navigation/IME slot. */
@Composable
fun readingComposerColor(): Color = readingBackground()

@Composable
fun readingCardColor(): Color = when {
    LocalCustomSurfaceTheme.current == CustomSurfaceTheme.GREEN_ISLAND ->
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF17231B) else Color(0xFFF4F9F4)
    LocalCustomSurfaceTheme.current == CustomSurfaceTheme.WEB_CLASSIC ->
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF251D1A) else Color(0xFFF0E0D6)
    LocalUiStyle.current == UiStyle.MIUIX -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface
    MaterialTheme.colorScheme.background == Color.Black -> Color(0xFF0E0F12)
    MaterialTheme.colorScheme.background.luminance() < 0.5f -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
    else -> Color(0xFFFCFCFD)
}

@Composable
fun readingCardBorder(): BorderStroke? {
    val light = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    if (!light) return null
    if (LocalUiStyle.current == UiStyle.MIUIX && LocalCustomSurfaceTheme.current == CustomSurfaceTheme.NONE) return null
    return when (LocalCustomSurfaceTheme.current) {
        CustomSurfaceTheme.GREEN_ISLAND -> remember { BorderStroke(0.5.dp, Color(0xFFBFD9C4)) }
        CustomSurfaceTheme.WEB_CLASSIC -> remember { BorderStroke(0.5.dp, Color(0xFFD9BFB7)) }
        CustomSurfaceTheme.NONE -> {
            val onSurface = MaterialTheme.colorScheme.onSurface
            remember(onSurface) { BorderStroke(0.5.dp, onSurface.copy(alpha = 0.06f)) }
        }
    }
}

@Composable
fun readingTopBarColor(): Color = readingBackground()

/** Shared type scale for settings controls and cookie selection surfaces. */
@Composable
fun settingsItemStyle() = readingTextStyle(15f, 22f, FontWeight.Medium)

@Composable
fun settingsDescriptionStyle() = readingTextStyle(12f, 18f, FontWeight.Normal)
