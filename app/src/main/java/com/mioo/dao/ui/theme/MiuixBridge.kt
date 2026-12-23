package com.mioo.dao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

val LocalUiStyle = staticCompositionLocalOf { UiStyle.MATERIAL }

val MiuixShapes = Shapes(
    extraSmall = SmoothRoundedCornerShape(8.dp),
    small = SmoothRoundedCornerShape(12.dp),
    medium = SmoothRoundedCornerShape(16.dp),
    large = SmoothRoundedCornerShape(22.dp),
    extraLarge = SmoothRoundedCornerShape(24.dp)
)

internal fun mapToMiuixColors(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): MiuixColors {
    val useHyperOsBlue = themeColor == "classic"
    val primary = if (useHyperOsBlue) {
        if (darkTheme) Color(0xFF277AF7) else Color(0xFF3482FF)
    } else {
        colorScheme.primary
    }
    val onPrimary = if (useHyperOsBlue) Color.White else colorScheme.onPrimary
    val primaryContainer = if (useHyperOsBlue) {
        if (darkTheme) Color(0xFF338FE4) else Color(0xFF3482FF)
    } else {
        colorScheme.primaryContainer
    }
    val onPrimaryContainer = if (useHyperOsBlue) Color.White else colorScheme.onPrimaryContainer
    val tertiaryContainer = if (useHyperOsBlue) {
        if (darkTheme) Color(0xFF2B3B54) else Color(0xFFEAF2FF)
    } else {
        colorScheme.primaryContainer.copy(alpha = if (darkTheme) 0.45f else 0.55f)
    }

    val isThematicSurface = surfaceTheme != CustomSurfaceTheme.NONE
    val background = when {
        isThematicSurface -> colorScheme.background
        darkTheme && themeColor == "amoled" -> Color.Black
        darkTheme -> Color(0xFF0E0E10)
        else -> Color(0xFFF7F7F7)
    }
    val surface = when {
        isThematicSurface -> colorScheme.surface
        darkTheme && themeColor == "amoled" -> Color(0xFF161618)
        darkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val surfaceContainer = when {
        isThematicSurface -> colorScheme.surfaceContainer
        darkTheme && themeColor == "amoled" -> Color(0xFF121214)
        darkTheme -> Color(0xFF18181A)
        else -> Color(0xFFF9F9F9)
    }
    val dividerLine = when {
        isThematicSurface -> colorScheme.outlineVariant.copy(alpha = 0.65f)
        darkTheme -> Color(0xFF2F2F34)
        else -> Color(0xFFE0E0E5)
    }
    val secondaryContainer = if (darkTheme) Color(0xFF2C2C2E) else Color(0xFFECECEE)
    val secondaryVariant = if (darkTheme) Color(0xFF2C2C2E) else Color(0xFFEAEAEF)
    val onSecondaryVariant = if (darkTheme) Color(0xFFEAEAEF) else Color(0xFF1C1C1E)
    val onBackgroundVariant = if (darkTheme) Color(0xFF8E8E93) else Color(0xFF76767C)
    val unselectedNavTint = if (darkTheme) Color(0xFF82828A) else Color(0xFF8C8C94)

    return if (darkTheme) {
        miuixDarkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = primary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondaryVariant = secondaryVariant,
            onSecondaryVariant = onSecondaryVariant,
            secondaryContainer = secondaryContainer,
            secondaryContainerVariant = secondaryContainer,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = primary,
            tertiaryContainerVariant = secondaryContainer,
            background = background,
            onBackgroundVariant = onBackgroundVariant,
            surface = surface,
            surfaceVariant = surface,
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = primary,
            onSurfaceContainerVariant = unselectedNavTint,
            surfaceContainerHigh = surface,
            surfaceContainerHighest = colorScheme.surfaceVariant,
            dividerLine = dividerLine
        )
    } else {
        miuixLightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = primary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondaryVariant = secondaryVariant,
            onSecondaryVariant = onSecondaryVariant,
            secondaryContainer = secondaryContainer,
            secondaryContainerVariant = secondaryContainer,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = primary,
            tertiaryContainerVariant = secondaryContainer,
            background = background,
            onBackgroundVariant = onBackgroundVariant,
            surface = surface,
            surfaceVariant = surface,
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = primary,
            onSurfaceContainerVariant = unselectedNavTint,
            surfaceContainerHigh = Color(0xFFECECEE),
            surfaceContainerHighest = Color(0xFFE8E8EA),
            dividerLine = dividerLine
        )
    }
}
