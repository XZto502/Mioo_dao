package com.mioo.dao.ui.screens.thread.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mioo.dao.data.model.NovelPaperTheme
import kotlin.math.max
import kotlin.math.min

@Immutable
data class NovelPaperPalette(
    val theme: NovelPaperTheme,
    val background: Color,
    val surface: Color,
    val hudContainer: Color,
    val text: Color,
    val secondaryText: Color,
    val divider: Color,
    val accent: Color,
    val quoteText: Color,
    val quoteBar: Color,
    val greenText: Color,
    val swatchColor: Color,
    val isDark: Boolean
)

private val WarmPaperPalette = NovelPaperPalette(
    theme = NovelPaperTheme.WARM_PAPER,
    background = Color(0xFFF5EFE0),
    surface = Color(0xFFEDE4CE),
    hudContainer = Color(0xFFFAF5E9),
    text = Color(0xFF2C261F),
    secondaryText = Color(0xFF756858),
    divider = Color(0xFFDCD0B8),
    accent = Color(0xFF8C4E20),
    quoteText = Color(0xFF5C4C3A),
    quoteBar = Color(0xFFC2A882),
    greenText = Color(0xFF4A6722),
    swatchColor = Color(0xFFF2E8D0),
    isDark = false
)

private val PurePaperPalette = NovelPaperPalette(
    theme = NovelPaperTheme.PURE_PAPER,
    background = Color(0xFFFAF9F6),
    surface = Color(0xFFEFECE6),
    hudContainer = Color(0xFFFFFFFF),
    text = Color(0xFF1D1D1F),
    secondaryText = Color(0xFF6E6E73),
    divider = Color(0xFFE2E0DA),
    accent = Color(0xFF1558BD),
    quoteText = Color(0xFF4E4E55),
    quoteBar = Color(0xFFC5C5CC),
    greenText = Color(0xFF46681B),
    swatchColor = Color(0xFFFAF9F6),
    isDark = false
)

private val EyeGreenPalette = NovelPaperPalette(
    theme = NovelPaperTheme.EYE_GREEN,
    background = Color(0xFFE2EFE3),
    surface = Color(0xFFD3E5D5),
    hudContainer = Color(0xFFEDF6EE),
    text = Color(0xFF1D2D21),
    secondaryText = Color(0xFF4F6855),
    divider = Color(0xFFBDD4C0),
    accent = Color(0xFF1B6638),
    quoteText = Color(0xFF3A5441),
    quoteBar = Color(0xFF88AE91),
    greenText = Color(0xFF346117),
    swatchColor = Color(0xFFD7EAD9),
    isDark = false
)

private val NightInkPalette = NovelPaperPalette(
    theme = NovelPaperTheme.NIGHT_INK,
    background = Color(0xFF16171A),
    surface = Color(0xFF202227),
    hudContainer = Color(0xFF1E2025),
    text = Color(0xFFC9C5BC),
    secondaryText = Color(0xFF88857E),
    divider = Color(0xFF2D2F36),
    accent = Color(0xFF82B6FF),
    quoteText = Color(0xFFA4A097),
    quoteBar = Color(0xFF454852),
    greenText = Color(0xFF94BC58),
    swatchColor = Color(0xFF23262C),
    isDark = true
)

private val AmoledBlackPalette = NovelPaperPalette(
    theme = NovelPaperTheme.AMOLED_BLACK,
    background = Color(0xFF000000),
    surface = Color(0xFF141416),
    hudContainer = Color(0xFF141416),
    text = Color(0xFFB8B5AD),
    secondaryText = Color(0xFF7D7B75),
    divider = Color(0xFF242428),
    accent = Color(0xFF7CB0FC),
    quoteText = Color(0xFF96948D),
    quoteBar = Color(0xFF38383E),
    greenText = Color(0xFF8AB051),
    swatchColor = Color(0xFF09090A),
    isDark = true
)

internal fun resolveNovelPaperPalette(
    theme: NovelPaperTheme,
    appDarkTheme: Boolean
): NovelPaperPalette = when (theme) {
    NovelPaperTheme.AUTO -> if (appDarkTheme) NightInkPalette else WarmPaperPalette
    NovelPaperTheme.WARM_PAPER -> WarmPaperPalette
    NovelPaperTheme.PURE_PAPER -> PurePaperPalette
    NovelPaperTheme.EYE_GREEN -> EyeGreenPalette
    NovelPaperTheme.NIGHT_INK -> NightInkPalette
    NovelPaperTheme.AMOLED_BLACK -> AmoledBlackPalette
}

internal fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}
