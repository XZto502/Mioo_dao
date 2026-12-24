package com.mioo.dao.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
    extraLarge = SmoothRoundedCornerShape(28.dp)
)

/**
 * Shared immutable [SmoothRoundedCornerShape] instances allocated on first UI use.
 * Keeping them in a dedicated object avoids triggering Miuix class loading inside
 * file `<clinit>` when JVM unit tests invoke pure helper functions from screen files.
 */
internal object MiuixCardShapes {
    val radius5 by lazy { SmoothRoundedCornerShape(5.dp) }
    val radius6 by lazy { SmoothRoundedCornerShape(6.dp) }
    val radius8 by lazy { SmoothRoundedCornerShape(8.dp) }
    val radius12 by lazy { SmoothRoundedCornerShape(12.dp) }
    val radius14 by lazy { SmoothRoundedCornerShape(14.dp) }
    val radius16 by lazy { SmoothRoundedCornerShape(16.dp) }
    val radius22 by lazy { SmoothRoundedCornerShape(22.dp) }
    val radius24 by lazy { SmoothRoundedCornerShape(24.dp) }
    val radius30 by lazy { SmoothRoundedCornerShape(30.dp) }
    val drawerTop14 by lazy { SmoothRoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 0.dp) }
    val drawerBottom14 by lazy { SmoothRoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 14.dp, bottomStart = 14.dp) }
    val drawerTop16 by lazy { SmoothRoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 0.dp, bottomStart = 0.dp) }
    val drawerBottom16 by lazy { SmoothRoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomEnd = 16.dp, bottomStart = 16.dp) }
    val drawerSheetEnd24 by lazy { SmoothRoundedCornerShape(topStart = 0.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 0.dp) }
}

internal fun resolveMiuixPrimary(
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

internal fun mapToMiuixColors(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    themeColor: String,
    surfaceTheme: CustomSurfaceTheme
): MiuixColors {
    val primary = resolveMiuixPrimary(colorScheme, darkTheme, themeColor, surfaceTheme)
    val isThematicSurface = surfaceTheme != CustomSurfaceTheme.NONE
    val onPrimary = if (isThematicSurface) colorScheme.onPrimary else Color.White

    val background = when {
        isThematicSurface -> colorScheme.background
        darkTheme -> Color.Black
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
        darkTheme -> Color(0xFF0E0E10)
        else -> Color(0xFFF9F9FB)
    }
    val dividerLine = when {
        isThematicSurface -> colorScheme.outlineVariant.copy(alpha = 0.72f)
        darkTheme -> Color(0xFF2E2E32)
        else -> Color(0xFFE4E4EA)
    }
    val secondaryContainer = when {
        isThematicSurface -> colorScheme.surfaceVariant
        darkTheme -> Color(0xFF2C2C2E)
        else -> Color(0xFFEFEFF3)
    }
    val secondaryVariant = when {
        isThematicSurface -> colorScheme.surfaceVariant
        darkTheme -> Color(0xFF2C2C2E)
        else -> Color(0xFFEFEFF3)
    }
    val onSecondaryVariant = when {
        isThematicSurface -> colorScheme.onSurface
        darkTheme -> Color(0xFFF2F2F7)
        else -> Color(0xFF1C1C1E)
    }
    val tertiaryContainer = if (isThematicSurface) {
        colorScheme.primaryContainer.copy(alpha = if (darkTheme) 0.45f else 0.55f)
    } else {
        primary.copy(alpha = if (darkTheme) 0.20f else 0.11f).compositeOver(surface)
    }
    val onBackgroundVariant = if (darkTheme) Color(0xFF8E8E93) else Color(0xFF7A7A82)
    val unselectedNavTint = if (darkTheme) Color(0xFF787880) else Color(0xFF8C8C94)

    return if (darkTheme) {
        miuixDarkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = primary,
            primaryContainer = primary,
            onPrimaryContainer = Color.White,
            secondaryVariant = secondaryVariant,
            onSecondaryVariant = onSecondaryVariant,
            secondaryContainer = secondaryContainer,
            secondaryContainerVariant = secondaryContainer,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = primary,
            tertiaryContainerVariant = secondaryContainer,
            background = background,
            onBackground = Color(0xFFF2F2F7),
            onBackgroundVariant = onBackgroundVariant,
            surface = surface,
            onSurface = Color(0xFFF2F2F7),
            surfaceVariant = surface,
            onSurfaceSecondary = Color(0xFFCCCCCC),
            onSurfaceVariantSummary = Color(0xFF8E8E93),
            onSurfaceVariantActions = Color(0xFF787880),
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = primary,
            onSurfaceContainerVariant = unselectedNavTint,
            surfaceContainerHigh = Color(0xFF262629),
            surfaceContainerHighest = Color(0xFF323236),
            dividerLine = dividerLine
        )
    } else {
        miuixLightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = primary,
            primaryContainer = primary,
            onPrimaryContainer = Color.White,
            secondaryVariant = secondaryVariant,
            onSecondaryVariant = onSecondaryVariant,
            secondaryContainer = secondaryContainer,
            secondaryContainerVariant = secondaryContainer,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = primary,
            tertiaryContainerVariant = secondaryContainer,
            background = background,
            onBackground = Color(0xFF000000),
            onBackgroundVariant = onBackgroundVariant,
            surface = surface,
            onSurface = Color(0xFF111113),
            surfaceVariant = surface,
            onSurfaceSecondary = Color(0xFF3C3C43),
            onSurfaceVariantSummary = Color(0xFF6E6E73),
            onSurfaceVariantActions = Color(0xFF8E8E93),
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = primary,
            onSurfaceContainerVariant = unselectedNavTint,
            surfaceContainerHigh = Color(0xFFEFEFF3),
            surfaceContainerHighest = Color(0xFFE5E5EA),
            dividerLine = dividerLine
        )
    }
}

/**
 * Aligns Material3 tokens with the active Miuix HyperOS palette so bridged
 * reading cards, HTML links, badges, and dialogs never bleed Material You tints.
 */
internal fun mapToMiuixMaterialColorScheme(
    base: ColorScheme,
    miuix: MiuixColors,
    darkTheme: Boolean,
    surfaceTheme: CustomSurfaceTheme
): ColorScheme {
    if (surfaceTheme != CustomSurfaceTheme.NONE) return base
    return base.copy(
        primary = miuix.primary,
        onPrimary = miuix.onPrimary,
        primaryContainer = miuix.tertiaryContainer,
        onPrimaryContainer = miuix.primary,
        secondary = miuix.primary,
        onSecondary = miuix.onPrimary,
        secondaryContainer = miuix.secondaryContainer,
        onSecondaryContainer = miuix.onSecondaryVariant,
        tertiary = miuix.primary,
        tertiaryContainer = miuix.tertiaryContainer,
        onTertiaryContainer = miuix.primary,
        background = miuix.background,
        onBackground = miuix.onBackground,
        surface = miuix.surface,
        onSurface = miuix.onSurface,
        surfaceVariant = miuix.secondaryContainer,
        onSurfaceVariant = miuix.onBackgroundVariant,
        outline = if (darkTheme) Color(0xFF48484D) else Color(0xFFC7C7CC),
        outlineVariant = miuix.dividerLine,
        error = if (darkTheme) Color(0xFFFF453A) else Color(0xFFE53935),
        onError = Color.White,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = miuix.background,
        surfaceContainerLow = miuix.surface,
        surfaceContainer = miuix.surfaceContainer,
        surfaceContainerHigh = miuix.surfaceContainerHigh,
        surfaceContainerHighest = miuix.surfaceContainerHighest,
        surfaceBright = miuix.surface,
        surfaceDim = miuix.background
    )
}
