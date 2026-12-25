package com.mioo.dao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

private const val MAX_WHITE_FOREGROUND_LUMINANCE = 0.175f

internal data class MiuixAccent(
    val primary: Color,
    val onPrimary: Color,
    val badgeText: Color
) {
    fun badgeBackground(surface: Color, darkTheme: Boolean): Color =
        primary.copy(alpha = if (darkTheme) 0.20f else 0.11f).compositeOver(surface)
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
    val accentTextColor = if (surfaceTheme == CustomSurfaceTheme.NONE) {
        when (themeColor) {
            "classic", "amoled" -> if (darkTheme) Color(0xFF82B6FF) else Color(0xFF1558BD)
            "teal" -> if (darkTheme) Color(0xFF6DD0FF) else Color(0xFF006699)
            "pink" -> if (darkTheme) Color(0xFFFF96AB) else Color(0xFFB81D49)
            "green" -> if (darkTheme) Color(0xFF66DC93) else Color(0xFF12703C)
            else -> if (darkTheme) colorScheme.primary else primary
        }
    } else {
        if (darkTheme) colorScheme.primary else primary
    }
    // HyperOS / Miuix switch thumbs, checkboxes, and primary pills always use crisp white foregrounds.
    return MiuixAccent(primary = primary, onPrimary = Color.White, badgeText = accentTextColor)
}
