package com.mioo.dao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

internal data class MiuixAccent(
    val primary: Color,
    val onPrimary: Color,
    val badgeText: Color
) {
    fun badgeBackground(surface: Color, darkTheme: Boolean): Color =
        primary.copy(alpha = if (darkTheme) 0.20f else 0.11f).compositeOver(surface)
}

private fun resolveMiuixPrimary(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): Color {
    if (surfaceTheme != CustomSurfaceTheme.NONE) return colorScheme.primary
    return when (themeColor) {
        "classic", "amoled" -> if (darkTheme) Color(0xFF277AF7) else Color(0xFF3482FF)
        "teal" -> if (darkTheme) Color(0xFF29B6F6) else Color(0xFF0088CC)
        "pink" -> if (darkTheme) Color(0xFFFF6482) else Color(0xFFEB416E)
        "green" -> if (darkTheme) Color(0xFF30C96E) else Color(0xFF1E9E56)
        else -> colorScheme.primary
    }
}

private fun pickHighContrastOnPrimary(background: Color): Color {
    val bgLuminance = background.luminance()
    val whiteContrast = 1.05 / (bgLuminance + 0.05)
    val blackContrast = (bgLuminance + 0.05) / 0.05
    return if (blackContrast > whiteContrast) Color.Black else Color.White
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
            else -> primary
        }
    } else {
        primary
    }
    val isThematicSurface = surfaceTheme != CustomSurfaceTheme.NONE
    val onPrimary = when {
        isThematicSurface -> colorScheme.onPrimary
        themeColor == "classic" || themeColor == "amoled" -> Color.White
        themeColor == "teal" || themeColor == "pink" || themeColor == "green" -> pickHighContrastOnPrimary(primary)
        else -> colorScheme.onPrimary
    }
    return MiuixAccent(primary, onPrimary, accentTextColor)
}
