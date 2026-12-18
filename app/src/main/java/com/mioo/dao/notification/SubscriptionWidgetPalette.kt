package com.mioo.dao.notification

import android.content.Context
import android.os.Build
import androidx.annotation.ColorInt
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.ui.theme.resolveAppColorScheme

data class WidgetColorSet(
    @ColorInt val surface: Int,
    @ColorInt val itemSurface: Int,
    @ColorInt val rowUnreadBg: Int,
    @ColorInt val iconBtnBg: Int,
    @ColorInt val accent: Int,
    @ColorInt val badgeUnreadBg: Int,
    @ColorInt val badgeUnreadText: Int,
    @ColorInt val pillTonalBg: Int,
    @ColorInt val pillTonalText: Int,
    @ColorInt val textPrimary: Int,
    @ColorInt val textSecondary: Int,
    @ColorInt val textTertiary: Int
)

data class WidgetThemeSpec(
    val useSystemDynamicXml: Boolean,
    val light: WidgetColorSet,
    val dark: WidgetColorSet
)

internal fun buildWidgetColorSet(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    isAmoled: Boolean = false
): WidgetColorSet {
    val surfaceColor = if (darkTheme) colorScheme.background else colorScheme.surfaceContainerHigh
    val itemSurfaceColor = if (darkTheme) {
        if (isAmoled) colorScheme.surfaceVariant else colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceContainerLowest
    }
    val rowUnreadBgColor = lerp(
        itemSurfaceColor,
        colorScheme.primaryContainer,
        if (darkTheme) 0.25f else 0.30f
    )
    val textTertiaryColor = lerp(colorScheme.onSurfaceVariant, surfaceColor, 0.30f)

    return WidgetColorSet(
        surface = surfaceColor.toArgb(),
        itemSurface = itemSurfaceColor.toArgb(),
        rowUnreadBg = rowUnreadBgColor.toArgb(),
        iconBtnBg = colorScheme.primaryContainer.toArgb(),
        accent = colorScheme.primary.toArgb(),
        badgeUnreadBg = colorScheme.primary.toArgb(),
        badgeUnreadText = colorScheme.onPrimary.toArgb(),
        pillTonalBg = colorScheme.primaryContainer.toArgb(),
        pillTonalText = colorScheme.onPrimaryContainer.toArgb(),
        textPrimary = colorScheme.onSurface.toArgb(),
        textSecondary = colorScheme.onSurfaceVariant.toArgb(),
        textTertiary = textTertiaryColor.toArgb()
    )
}

internal fun resolveWidgetThemeSpec(
    themeColor: String,
    themeMode: ThemeMode,
    isApi31Plus: Boolean,
    scheduledDark: Boolean = false,
    schemeProvider: (darkTheme: Boolean) -> ColorScheme
): WidgetThemeSpec {
    val useSystemDynamicXml = isApi31Plus && themeColor == "dynamic" && themeMode == ThemeMode.SYSTEM
    return when (themeMode) {
        ThemeMode.SYSTEM -> {
            val lightSet = buildWidgetColorSet(
                colorScheme = schemeProvider(false),
                darkTheme = false,
                isAmoled = false
            )
            val darkSet = buildWidgetColorSet(
                colorScheme = schemeProvider(true),
                darkTheme = true,
                isAmoled = themeColor == "amoled"
            )
            WidgetThemeSpec(
                useSystemDynamicXml = useSystemDynamicXml,
                light = lightSet,
                dark = darkSet
            )
        }
        ThemeMode.LIGHT -> {
            val fixedLight = buildWidgetColorSet(
                colorScheme = schemeProvider(false),
                darkTheme = false,
                isAmoled = false
            )
            WidgetThemeSpec(
                useSystemDynamicXml = false,
                light = fixedLight,
                dark = fixedLight
            )
        }
        ThemeMode.DARK -> {
            val fixedDark = buildWidgetColorSet(
                colorScheme = schemeProvider(true),
                darkTheme = true,
                isAmoled = themeColor == "amoled"
            )
            WidgetThemeSpec(
                useSystemDynamicXml = false,
                light = fixedDark,
                dark = fixedDark
            )
        }
        ThemeMode.SCHEDULED -> {
            val fixedSet = buildWidgetColorSet(
                colorScheme = schemeProvider(scheduledDark),
                darkTheme = scheduledDark,
                isAmoled = scheduledDark && themeColor == "amoled"
            )
            WidgetThemeSpec(
                useSystemDynamicXml = false,
                light = fixedSet,
                dark = fixedSet
            )
        }
    }
}

internal fun resolveWidgetThemeSpec(
    context: Context,
    themeColor: String,
    themeMode: ThemeMode,
    scheduledDark: Boolean = false
): WidgetThemeSpec = resolveWidgetThemeSpec(
    themeColor = themeColor,
    themeMode = themeMode,
    isApi31Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    scheduledDark = scheduledDark,
    schemeProvider = { dark -> resolveAppColorScheme(context, themeColor, dark) }
)
