package com.mioo.dao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

private const val MAX_WHITE_FOREGROUND_LUMINANCE = 0.175f

internal fun contrastRatio(a: Color, b: Color): Double {
    val l1 = a.luminance().toDouble() + 0.05
    val l2 = b.luminance().toDouble() + 0.05
    return maxOf(l1, l2) / minOf(l1, l2)
}

internal data class MiuixAccent(
    val primary: Color,
    val onPrimary: Color,
    val badgeText: Color
) {
    fun badgeBackground(surface: Color, darkTheme: Boolean): Color =
        primary.copy(alpha = if (darkTheme) 0.20f else 0.11f).compositeOver(surface)
}

internal data class MiuixMaterialAccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color
)

private fun colorToHsl(color: Color): Triple<Float, Float, Float> {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val lOrig = (max + min) * 0.5f
    val sOrig = if (delta < 1e-5f) {
        0f
    } else {
        delta / (1f - abs(2f * lOrig - 1f))
    }
    val hue = when {
        delta < 1e-5f -> 0f
        max == r -> ((g - b) / delta + if (g < b) 6f else 0f) * 60f
        max == g -> ((b - r) / delta + 2f) * 60f
        else -> ((r - g) / delta + 4f) * 60f
    }
    return Triple(hue, sOrig, lOrig)
}

private fun hslToColor(hue: Float, sat: Float, lightness: Float, alpha: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val c = (1f - abs(2f * lightness - 1f)) * sat
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = lightness - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = alpha
    )
}

/**
 * Ensures an accent fill used behind crisp white HyperOS controls (switch thumbs,
 * selected pills, primary buttons) stays rich enough for >= 4.5:1 white contrast
 * while preserving the source wallpaper or theme hue.
 */
private fun ensureWhiteReadablePrimary(color: Color): Color {
    if (color.luminance() <= MAX_WHITE_FOREGROUND_LUMINANCE) return color
    val delta = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
    val (hue, sOrig, lOrig) = colorToHsl(color)
    // Cap saturation near the source chroma so pale Material You dark pastels
    // keep their soft wallpaper character instead of turning neon when darkened.
    val sat = if (sOrig >= 0.08f) {
        minOf(sOrig, (delta * 1.35f).coerceIn(0.24f, 0.58f))
    } else {
        sOrig
    }
    var low = 0f
    var high = lOrig
    var best = Color.Black
    repeat(18) {
        val mid = (low + high) * 0.5f
        val candidate = hslToColor(hue, sat, mid, color.alpha)
        if (candidate.luminance() <= MAX_WHITE_FOREGROUND_LUMINANCE) {
            best = candidate
            low = mid
        } else {
            high = mid
        }
    }
    return best
}

/**
 * Adjusts lightness while preserving hue so accent text/icons stay >= [minContrast]
 * on both light/dark surfaces and tinted badge backgrounds.
 */
internal fun ensureReadableAccentText(
    color: Color,
    background: Color,
    darkTheme: Boolean,
    minContrast: Double = 4.5
): Color = ensureReadableAccentText(
    color = color,
    backgrounds = listOf(background),
    darkTheme = darkTheme,
    minContrast = minContrast
)

private fun ensureReadableAccentText(
    color: Color,
    backgrounds: List<Color>,
    darkTheme: Boolean,
    minContrast: Double = 4.5
): Color {
    if (backgrounds.all { contrastRatio(color, it) >= minContrast }) return color
    val (hue, sat, lOrig) = colorToHsl(color)
    var low = if (darkTheme) lOrig else 0f
    var high = if (darkTheme) 1f else lOrig
    var best = if (darkTheme) Color.White else Color.Black
    repeat(20) {
        val mid = (low + high) * 0.5f
        val candidate = hslToColor(hue, sat, mid, color.alpha)
        if (backgrounds.all { contrastRatio(candidate, it) >= minContrast }) {
            best = candidate
            if (darkTheme) {
                high = mid
            } else {
                low = mid
            }
        } else {
            if (darkTheme) {
                low = mid
            } else {
                high = mid
            }
        }
    }
    return best
}

internal fun readableMaterialOnPrimary(primary: Color, fallback: Color): Color = when {
    contrastRatio(primary, Color.White) >= 4.5 -> Color.White
    contrastRatio(primary, fallback) >= 4.5 -> fallback
    else -> Color(0xFF101216)
}

internal fun resolveMiuixSurface(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): Color = when {
    surfaceTheme != CustomSurfaceTheme.NONE -> colorScheme.surface
    darkTheme && themeColor == "amoled" -> Color(0xFF161618)
    darkTheme -> Color(0xFF1C1C1E)
    else -> Color.White
}

private fun resolveMiuixPrimary(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): Color {
    if (surfaceTheme != CustomSurfaceTheme.NONE) {
        return ensureWhiteReadablePrimary(colorScheme.primary)
    }
    return when (themeColor) {
        "classic", "amoled" -> if (darkTheme) Color(0xFF277AF7) else Color(0xFF3482FF)
        "teal" -> if (darkTheme) Color(0xFF0277BD) else Color(0xFF0077B6)
        "pink" -> if (darkTheme) Color(0xFFDC2F5E) else Color(0xFFD82D5C)
        "green" -> if (darkTheme) Color(0xFF1A8548) else Color(0xFF168245)
        else -> ensureWhiteReadablePrimary(colorScheme.primary)
    }
}

internal fun resolveMiuixAccent(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): MiuixAccent {
    val primary = resolveMiuixPrimary(colorScheme, darkTheme, themeColor, surfaceTheme)
    val surface = resolveMiuixSurface(colorScheme, darkTheme, themeColor, surfaceTheme)
    val badgeBg = primary.copy(alpha = if (darkTheme) 0.20f else 0.11f).compositeOver(surface)
    val accentTextColor = if (surfaceTheme == CustomSurfaceTheme.NONE) {
        when (themeColor) {
            "classic", "amoled" -> if (darkTheme) Color(0xFF82B6FF) else Color(0xFF1558BD)
            "teal" -> if (darkTheme) Color(0xFF6DD0FF) else Color(0xFF006699)
            "pink" -> if (darkTheme) Color(0xFFFF96AB) else Color(0xFFB81D49)
            "green" -> if (darkTheme) Color(0xFF66DC93) else Color(0xFF12703C)
            else -> ensureReadableAccentText(
                color = if (darkTheme) colorScheme.primary else primary,
                backgrounds = listOf(surface, badgeBg),
                darkTheme = darkTheme
            )
        }
    } else {
        val thematicContainer = colorScheme.primaryContainer
            .copy(alpha = if (darkTheme) 0.45f else 0.55f)
            .compositeOver(surface)
        ensureReadableAccentText(
            color = if (darkTheme) colorScheme.primary else primary,
            backgrounds = listOf(surface, badgeBg, thematicContainer),
            darkTheme = darkTheme
        )
    }
    // HyperOS / Miuix switch thumbs, checkboxes, and primary pills always use crisp white foregrounds.
    return MiuixAccent(primary = primary, onPrimary = Color.White, badgeText = accentTextColor)
}

internal fun resolveMiuixMaterialAccentTokens(
    base: ColorScheme,
    accent: MiuixAccent,
    darkTheme: Boolean
): MiuixMaterialAccentTokens {
    val primary = if (darkTheme) accent.badgeText else accent.primary
    val onPrimary = if (darkTheme) {
        readableMaterialOnPrimary(primary, base.onPrimary)
    } else {
        accent.onPrimary
    }
    val onSecondary = if (darkTheme) {
        readableMaterialOnPrimary(primary, base.onSecondary)
    } else {
        accent.onPrimary
    }
    return MiuixMaterialAccentTokens(
        primary = primary,
        onPrimary = onPrimary,
        secondary = primary,
        onSecondary = onSecondary,
        tertiary = primary
    )
}
