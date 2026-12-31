package com.mioo.dao.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.ui.graphics.Brush
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.mioo.dao.ui.components.LocalThreadCommentPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.isActivitySystemBarsOverridden
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme


// Fixed palettes keep independent primary, secondary and tertiary tonal families.
private fun ColorScheme.withTonalSurfaces(dark: Boolean): ColorScheme = copy(
    onSecondary = if (dark) background else Color.White,
    onTertiary = if (dark) background else Color.White,
    onTertiaryContainer = if (dark) tertiary else Color(0xFF1C2024),
    onBackground = if (dark) Color(0xFFE5E8E6) else Color(0xFF1C2024),
    onSurface = if (dark) Color(0xFFE5E8E6) else Color(0xFF1C2024),
    onSurfaceVariant = if (dark) Color(0xFFC2C7C4) else Color(0xFF444A47),
    outline = if (dark) Color(0xFF8C928F) else Color(0xFF747A77),
    outlineVariant = if (dark) androidx.compose.ui.graphics.lerp(surfaceVariant, Color.White, 0.16f) else outlineVariant,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = if (dark) background else Color.White,
    surfaceContainerLow = if (dark) surface else Color(0xFFFCFCFD),
    surfaceContainer = androidx.compose.ui.graphics.lerp(surface, surfaceVariant, 0.4f),
    surfaceContainerHigh = androidx.compose.ui.graphics.lerp(surface, surfaceVariant, 0.7f),
    surfaceContainerHighest = surfaceVariant,
    surfaceBright = if (dark) androidx.compose.ui.graphics.lerp(surfaceVariant, Color.White, 0.05f) else Color.White,
    surfaceDim = if (dark) background else surfaceVariant
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFF625B71),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1E192B),
    tertiary = Color(0xFF7E5260),
    tertiaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFFF8F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0EEF4),
    outlineVariant = Color(0xFFE2DFE8)
).withTonalSurfaces(false)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378A),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    tertiaryContainer = Color(0xFF633B48),
    background = Color(0xFF131217),
    surface = Color(0xFF1B1920),
    surfaceVariant = Color(0xFF26232D)
).withTonalSurfaces(true)

private val LightTealColorScheme = lightColorScheme(
    primary = Color(0xFF00677D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC5ECFA),
    onPrimaryContainer = Color(0xFF003543),
    secondary = Color(0xFF4B626B),
    secondaryContainer = Color(0xFFD6E5EC),
    onSecondaryContainer = Color(0xFF11262E),
    tertiary = Color(0xFF565D7E),
    tertiaryContainer = Color(0xFFDDE1FF),
    background = Color(0xFFF5F8FA),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECF1F4),
    outlineVariant = Color(0xFFDCE3E7)
).withTonalSurfaces(false)

private val DarkTealColorScheme = darkColorScheme(
    primary = Color(0xFF7CD2EA),
    onPrimary = Color(0xFF003643),
    primaryContainer = Color(0xFF004E5F),
    onPrimaryContainer = Color(0xFFC2ECFA),
    secondary = Color(0xFFB3CAD4),
    secondaryContainer = Color(0xFF334952),
    onSecondaryContainer = Color(0xFFCFE6F0),
    tertiary = Color(0xFFBFC5EB),
    tertiaryContainer = Color(0xFF3E4565),
    background = Color(0xFF101416),
    surface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFF22282C)
).withTonalSurfaces(true)

private val LightPinkColorScheme = lightColorScheme(
    primary = Color(0xFFA84467),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCE5),
    onPrimaryContainer = Color(0xFF481126),
    secondary = Color(0xFF72575E),
    secondaryContainer = Color(0xFFF1DFE4),
    onSecondaryContainer = Color(0xFF2A161C),
    tertiary = Color(0xFF7A5733),
    tertiaryContainer = Color(0xFFFFDCC0),
    background = Color(0xFFFAF6F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF3ECEE),
    outlineVariant = Color(0xFFE6DCE0)
).withTonalSurfaces(false)

private val DarkPinkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB1C7),
    onPrimary = Color(0xFF641132),
    primaryContainer = Color(0xFF7A2946),
    onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFE2BDC6),
    secondaryContainer = Color(0xFF573E45),
    onSecondaryContainer = Color(0xFFFFD9E2),
    tertiary = Color(0xFFE8BE96),
    tertiaryContainer = Color(0xFF5E3F1E),
    background = Color(0xFF161214),
    surface = Color(0xFF1E191B),
    surfaceVariant = Color(0xFF2A2225)
).withTonalSurfaces(true)

private val LightGreenColorScheme = lightColorScheme(
    primary = Color(0xFF2B6A46),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4F0DC),
    onPrimaryContainer = Color(0xFF0D3B22),
    secondary = Color(0xFF4E6354),
    secondaryContainer = Color(0xFFDCE8DF),
    onSecondaryContainer = Color(0xFF192B1F),
    tertiary = Color(0xFF3B6470),
    tertiaryContainer = Color(0xFFC2EAF7),
    background = Color(0xFFF6F8F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF2EE),
    outlineVariant = Color(0xFFDEE4DF)
).withTonalSurfaces(false)

private val DarkGreenColorScheme = darkColorScheme(
    primary = Color(0xFF8ED5A8),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF184F30),
    onPrimaryContainer = Color(0xFFC5F2D3),
    secondary = Color(0xFFB6CCB9),
    secondaryContainer = Color(0xFF35493C),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA3CDD9),
    tertiaryContainer = Color(0xFF214C58),
    background = Color(0xFF111411),
    surface = Color(0xFF181C18),
    surfaceVariant = Color(0xFF232923)
).withTonalSurfaces(true)

// AMOLED 纯黑：深色下背景/表面纯黑省电，其余颜色跟随动态取色；
// 浅色模式退回经典色板（选择入口也仅在深色模式下出现）

enum class CustomSurfaceTheme {
    NONE,
    GREEN_ISLAND,
    WEB_CLASSIC
}

val LocalCustomSurfaceTheme = staticCompositionLocalOf { CustomSurfaceTheme.NONE }

internal val LightGreenIslandColorScheme = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2ECD7),
    onPrimaryContainer = Color(0xFF14451E),
    secondary = Color(0xFF4A6B52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCEEE0),
    onSecondaryContainer = Color(0xFF1F5C2E),
    tertiary = Color(0xFF5A7A1E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4F0CE),
    onTertiaryContainer = Color(0xFF283A09),
    background = Color(0xFFE6EFE7),
    onBackground = Color(0xFF1E2D22),
    surface = Color(0xFFF2F7F2),
    onSurface = Color(0xFF1E2D22),
    surfaceVariant = Color(0xFFE2EEE4),
    onSurfaceVariant = Color(0xFF47644E),
    outline = Color(0xFF6E9276),
    outlineVariant = Color(0xFFC5DCC9)
).copy(
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFF6FAF6),
    surfaceContainerLow = Color(0xFFF2F7F2),
    surfaceContainer = Color(0xFFECF4ED),
    surfaceContainerHigh = Color(0xFFE5F0E6),
    surfaceContainerHighest = Color(0xFFDDECE0),
    surfaceBright = Color(0xFFF6FAF6),
    surfaceDim = Color(0xFFDAE8DC)
)

internal val DarkGreenIslandColorScheme = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF0A3314),
    primaryContainer = Color(0xFF1F4B2A),
    onPrimaryContainer = Color(0xFFC8EBD0),
    secondary = Color(0xFFA7C7AE),
    onSecondary = Color(0xFF101913),
    secondaryContainer = Color(0xFF233B2A),
    onSecondaryContainer = Color(0xFFCFEAD5),
    tertiary = Color(0xFFA6C85A),
    onTertiary = Color(0xFF101913),
    tertiaryContainer = Color(0xFF2C3B16),
    onTertiaryContainer = Color(0xFFDCF0AE),
    background = Color(0xFF101913),
    onBackground = Color(0xFFE2ECE4),
    surface = Color(0xFF17231B),
    onSurface = Color(0xFFE2ECE4),
    surfaceVariant = Color(0xFF203025),
    onSurfaceVariant = Color(0xFFA4BCA9),
    outline = Color(0xFF6B8571),
    outlineVariant = Color(0xFF2C4233)
).copy(
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF0D140F),
    surfaceContainerLow = Color(0xFF17231B),
    surfaceContainer = Color(0xFF1B2920),
    surfaceContainerHigh = Color(0xFF213227),
    surfaceContainerHighest = Color(0xFF283C2F),
    surfaceBright = Color(0xFF2B4032),
    surfaceDim = Color(0xFF101913)
)

internal val LightWebClassicColorScheme = lightColorScheme(
    primary = Color(0xFF800000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEAA88),
    onPrimaryContainer = Color(0xFF5A1410),
    secondary = Color(0xFF8C4A3E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBD0C1),
    onSecondaryContainer = Color(0xFF6B1A15),
    tertiary = Color(0xFF117743),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE7EFE0),
    onTertiaryContainer = Color(0xFF284214),
    background = Color(0xFFFFFFEE),
    onBackground = Color(0xFF5A1E1A),
    surface = Color(0xFFFAF4E6),
    onSurface = Color(0xFF5A1E1A),
    surfaceVariant = Color(0xFFF0E0D6),
    onSurfaceVariant = Color(0xFF7D554B),
    outline = Color(0xFFB5948A),
    outlineVariant = Color(0xFFD9BFB7)
).copy(
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFFF5),
    surfaceContainerLow = Color(0xFFFAF4E6),
    surfaceContainer = Color(0xFFF5EAE0),
    surfaceContainerHigh = Color(0xFFF0E0D6),
    surfaceContainerHighest = Color(0xFFEBD4C7),
    surfaceBright = Color(0xFFFFFFF5),
    surfaceDim = Color(0xFFEDE0D3)
)

internal val DarkWebClassicColorScheme = darkColorScheme(
    primary = Color(0xFFEA9E85),
    onPrimary = Color(0xFF47160B),
    primaryContainer = Color(0xFF5E261C),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFD8B5A8),
    onSecondary = Color(0xFF2B1A15),
    secondaryContainer = Color(0xFF442B24),
    onSecondaryContainer = Color(0xFFF6DED4),
    tertiary = Color(0xFFA6C85A),
    onTertiary = Color(0xFF1A1412),
    tertiaryContainer = Color(0xFF2F3B18),
    onTertiaryContainer = Color(0xFFDCF0AE),
    background = Color(0xFF1A1412),
    onBackground = Color(0xFFF0E4DC),
    surface = Color(0xFF251D1A),
    onSurface = Color(0xFFF0E4DC),
    surfaceVariant = Color(0xFF312622),
    onSurfaceVariant = Color(0xFFC2A89C),
    outline = Color(0xFF8C7064),
    outlineVariant = Color(0xFF45342D)
).copy(
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF140F0E),
    surfaceContainerLow = Color(0xFF251D1A),
    surfaceContainer = Color(0xFF2A211E),
    surfaceContainerHigh = Color(0xFF322723),
    surfaceContainerHighest = Color(0xFF3B2E29),
    surfaceBright = Color(0xFF40322D),
    surfaceDim = Color(0xFF1A1412)
)


internal fun resolveFixedColorScheme(themeColor: String, darkTheme: Boolean): ColorScheme =
    when (themeColor) {
        "classic" -> if (darkTheme) DarkColorScheme else LightColorScheme
        "teal" -> if (darkTheme) DarkTealColorScheme else LightTealColorScheme
        "pink" -> if (darkTheme) DarkPinkColorScheme else LightPinkColorScheme
        "green" -> if (darkTheme) DarkGreenColorScheme else LightGreenColorScheme
        "green_island" -> if (darkTheme) DarkGreenIslandColorScheme else LightGreenIslandColorScheme
        "web_classic" -> if (darkTheme) DarkWebClassicColorScheme else LightWebClassicColorScheme
        "amoled" -> {
            if (darkTheme) {
                DarkColorScheme.copy(
                    background = Color(0xFF000000),
                    surface = Color(0xFF000000),
                    surfaceVariant = Color(0xFF1A1A1E)
                ).copy(surfaceTint = Color.Transparent)
            } else {
                LightColorScheme
            }
        }
        else -> if (darkTheme) DarkColorScheme else LightColorScheme
    }

internal fun resolveAppColorScheme(
    context: Context,
    themeColor: String,
    darkTheme: Boolean
): ColorScheme = when (themeColor) {
    "dynamic" -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            resolveFixedColorScheme("classic", darkTheme)
        }
    }
    "amoled" -> {
        if (darkTheme) {
            // 纯黑：动态取色为基底（低版本回退经典深色），仅把背景/表面压成纯黑
            val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context)
            } else {
                DarkColorScheme
            }
            base.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF000000),
                surfaceVariant = Color(0xFF1A1A1E)
            ).copy(surfaceTint = Color.Transparent)
        } else {
            LightColorScheme
        }
    }
    else -> resolveFixedColorScheme(themeColor, darkTheme)
}

@Composable
fun MiooDaoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeColor: String = "dynamic",
    fontSizeScale: Float = 1.0f,
    lineHeightScale: Float = 1.0f,
    chineseFont: String = "",
    englishFont: String = "",
    dataSaverEnabled: Boolean = false,
    glassEffectEnabled: Boolean = true,
    uiStyle: UiStyle = UiStyle.MATERIAL,
    content: @Composable () -> Unit
) {
    val appContext = LocalContext.current
    val colorScheme = remember(appContext, themeColor, darkTheme) {
        resolveAppColorScheme(
            context = appContext,
            themeColor = themeColor,
            darkTheme = darkTheme
        )
    }

    val surfaceTheme = when (themeColor) {
        "green_island" -> CustomSurfaceTheme.GREEN_ISLAND
        "web_classic" -> CustomSurfaceTheme.WEB_CLASSIC
        else -> CustomSurfaceTheme.NONE
    }
    // Solid surface when glass is off so bars/cards fully cover the background.
    val solidSurface = if (darkTheme || surfaceTheme != CustomSurfaceTheme.NONE) colorScheme.background else Color(0xFFF5F6F8)
    val navBarSurface = when (surfaceTheme) {
        CustomSurfaceTheme.GREEN_ISLAND -> colorScheme.surface
        CustomSurfaceTheme.WEB_CLASSIC -> if (darkTheme) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        CustomSurfaceTheme.NONE -> solidSurface
    }
    val customColors = remember(darkTheme, solidSurface, navBarSurface) {
        if (darkTheme) {
            DaoCustomColors(
                sage = DarkSageColor,
                admin = DarkAdminColor,
                sageTag = DarkSageTagColor,
                glassTopBar = solidSurface,
                glassNavBar = navBarSurface
            )
        } else {
            DaoCustomColors(
                sage = LightSageColor,
                admin = LightAdminColor,
                sageTag = LightSageTagColor,
                glassTopBar = solidSurface,
                glassNavBar = navBarSurface
            )
        }
    }

    val customTypeface = remember(chineseFont, englishFont) {
        com.mioo.dao.utils.FontStore.buildTypeface(appContext, chineseFont.ifBlank { englishFont }, "")
    }
    val customFontFamily = remember(customTypeface) {
        customTypeface?.let { FontFamily(typeface = it) }
    }
    val scaledTypography = remember(fontSizeScale, customFontFamily) {
        Typography.scale(fontSizeScale).withFontFamily(customFontFamily)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        val targetLightStatusBars = activeLightStatusBarsOverride ?: !darkTheme
        val lastBarState = remember { arrayOfNulls<Boolean>(2) }
        androidx.compose.runtime.DisposableEffect(view, darkTheme, targetLightStatusBars) {
            if (!isActivitySystemBarsOverridden &&
                (lastBarState[0] != darkTheme || lastBarState[1] != targetLightStatusBars)
            ) {
                val window = (view.context as Activity).window
                val transparent = Color.Transparent.toArgb()
                window.statusBarColor = transparent
                window.navigationBarColor = transparent
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    window.navigationBarDividerColor = transparent
                }
                WindowCompat.setDecorFitsSystemWindows(window, false)
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = targetLightStatusBars
                    isAppearanceLightNavigationBars = !darkTheme
                }
                lastBarState[0] = darkTheme
                lastBarState[1] = targetLightStatusBars
            }
            onDispose { }
        }
    }

    val commentIconPainter = rememberVectorPainter(
        if (uiStyle == UiStyle.MIUIX) {
            com.mioo.dao.ui.designsystem.HyperIcons.CommentBubble
        } else {
            Icons.AutoMirrored.Outlined.Comment
        }
    )
    val miuixColors = remember(colorScheme, darkTheme, themeColor, surfaceTheme, uiStyle) {
        if (uiStyle == UiStyle.MIUIX) {
            mapToMiuixColors(
                colorScheme = colorScheme,
                darkTheme = darkTheme,
                themeColor = themeColor,
                surfaceTheme = surfaceTheme
            )
        } else {
            null
        }
    }
    val effectiveColorScheme = remember(colorScheme, miuixColors, darkTheme, surfaceTheme) {
        if (miuixColors != null) {
            mapToMiuixMaterialColorScheme(
                base = colorScheme,
                miuix = miuixColors,
                darkTheme = darkTheme,
                surfaceTheme = surfaceTheme
            )
        } else {
            colorScheme
        }
    }
    val effectiveCustomColors = remember(customColors, miuixColors, surfaceTheme) {
        if (miuixColors != null && surfaceTheme == CustomSurfaceTheme.NONE) {
            customColors.copy(
                glassTopBar = miuixColors.background,
                glassNavBar = miuixColors.surfaceContainer
            )
        } else {
            customColors
        }
    }
    val readingCardStyles = remember(
        effectiveColorScheme,
        scaledTypography,
        darkTheme,
        effectiveCustomColors.admin,
        surfaceTheme,
        lineHeightScale,
        uiStyle,
        miuixColors
    ) {
        buildReadingCardStyles(
            colorScheme = effectiveColorScheme,
            typography = scaledTypography,
            dark = darkTheme,
            adminColor = effectiveCustomColors.admin,
            surfaceTheme = surfaceTheme,
            lineHeightScale = lineHeightScale,
            uiStyle = uiStyle,
            miuixColors = miuixColors
        ).also { styles ->
            // Seed bridge during composition before content() creates ViewModels so early SWR prewarms don't bail on null.
            com.mioo.dao.ui.components.HtmlPrewarmBridge.updateTheme(
                quoteLinkColor = styles.quoteLinkColor,
                darkTheme = darkTheme
            )
        }
    }
    val diceTextMeasurer = rememberTextMeasurer(cacheSize = 128)
    val diceWidthCache = remember { BoundedDiceWidthCache(maxEntries = 256) }
    val sharedDiceMeasurer = remember(diceTextMeasurer, diceWidthCache) {
        SharedDiceMeasurer(textMeasurer = diceTextMeasurer, widthCache = diceWidthCache)
    }
    SideEffect {
        com.mioo.dao.ui.components.HtmlPrewarmBridge.updateTheme(
            quoteLinkColor = readingCardStyles.quoteLinkColor,
            darkTheme = darkTheme
        )
    }
    CompositionLocalProvider(
        LocalDaoCustomColors provides effectiveCustomColors,
        LocalGlassEffectEnabled provides glassEffectEnabled,
        LocalDataSaverEnabled provides dataSaverEnabled,
        LocalThreadCommentPainter provides commentIconPainter,
        LocalReadingCardStyles provides readingCardStyles,
        LocalThreadLineHeightScale provides lineHeightScale,
        LocalCustomSurfaceTheme provides surfaceTheme,
        LocalUiStyle provides uiStyle,
        LocalDiceMeasurer provides sharedDiceMeasurer
    ) {
        MaterialTheme(
            colorScheme = effectiveColorScheme,
            typography = scaledTypography,
            shapes = if (uiStyle == UiStyle.MIUIX) MiuixShapes else Shapes
        ) {
            val rootBackground = if (miuixColors != null && surfaceTheme == CustomSurfaceTheme.NONE) {
                miuixColors.background
            } else {
                effectiveColorScheme.background
            }
            val rootModifier = Modifier.fillMaxSize().background(rootBackground)

            Box(modifier = rootModifier) {
                if (miuixColors != null) {
                    MiuixTheme(colors = miuixColors) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            content()
                            top.yukonga.miuix.kmp.utils.MiuixPopupUtil.Companion.MiuixPopupHost()
                        }
                    }
                } else {
                    content()
                }
            }
        }
    }
}

// Convenient object to access custom color palettes inside the application
object DaoTheme {
    val colors: DaoCustomColors
        @Composable
        get() = LocalDaoCustomColors.current

    val glassEffectEnabled: Boolean
        @Composable
        get() = LocalGlassEffectEnabled.current
}
