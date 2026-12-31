package com.mioo.dao.ui.designsystem

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.CustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalCustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalGlassEffectEnabled
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeChildScope
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Shared backdrop [HazeState] for the active Miuix screen surface so floating
 * HyperOS 4.0 Liquid Glass controls (dock, FAB, header pills, composer) can
 * refract live content scrolling beneath them.
 */
val LocalLiquidGlassHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Marks a container as a real-time Liquid Glass backdrop source when Miuix style
 * and glass effects are active on Android 12+. Zero overhead in Material mode or
 * when glass effects are disabled.
 */
fun Modifier.liquidGlassSource(
    hazeState: HazeState?,
    enabled: Boolean = true
): Modifier {
    if (!enabled || hazeState == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return this
    }
    return this.haze(state = hazeState)
}

/**
 * HyperOS 4.0 Liquid Glass surface modifier combining:
 * 1. Hardware-accelerated backdrop blur via Haze at a reduced input resolution
 * 2. Translucent crystalline tint (clear neutral glass or luminous accent-tinted orb)
 * 3. Convex 2.5D top-edge specular sheen
 * 4. Diagonal Fresnel specular rim lighting catching top-left & bottom-right caustics
 * 5. Soft ambient floating shadow
 *
 * Gracefully degrades to crisp solid HyperOS surfaces when [enabled] is false or
 * on Android versions below API 31.
 */
internal fun shouldUseLiveHazeBlur(
    activeGlass: Boolean,
    hasHazeState: Boolean,
    accentTintPresent: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT
): Boolean = activeGlass && hasHazeState && !accentTintPresent && sdkInt >= Build.VERSION_CODES.S

@Composable
@OptIn(ExperimentalHazeApi::class)
fun Modifier.liquidGlassSurface(
    shape: Shape,
    hazeState: HazeState?,
    isDark: Boolean,
    accentTint: Color? = null,
    blurRadius: Dp = 20.dp,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    enabled: Boolean = true,
    blurEnabled: Boolean = true
): Modifier {
    val activeGlass = enabled && LocalGlassEffectEnabled.current && LocalUiStyle.current == UiStyle.MIUIX
    val hasHardwareBlur = shouldUseLiveHazeBlur(
        activeGlass = activeGlass,
        hasHazeState = hazeState != null,
        accentTintPresent = accentTint != null
    )

    val baseBg = when {
        accentTint != null -> accentTint
        isDark -> Color(0xFF1C1C22)
        else -> Color(0xFFFCFCFE)
    }

    if (!activeGlass) {
        val miuixColors = MiuixTheme.colorScheme
        val customSurface = LocalCustomSurfaceTheme.current
        val solidColor = when {
            accentTint != null -> accentTint
            customSurface != CustomSurfaceTheme.NONE -> {
                if (isDark && shadowElevation > 0.dp) {
                    Color.White.copy(alpha = 0.045f).compositeOver(miuixColors.surface)
                } else {
                    miuixColors.surface
                }
            }
            isDark -> if (shadowElevation > 0.dp) Color(0xFF222226) else miuixColors.surface
            else -> miuixColors.surface
        }
        val effectiveShadow = if (shadowElevation > 0.dp) shadowElevation * 0.78f else 0.dp
        val shadowAmbient = if (accentTint != null) {
            accentTint.copy(alpha = if (isDark) 0.34f else 0.24f)
        } else {
            Color.Black.copy(alpha = if (isDark) 0.44f else 0.08f)
        }
        val shadowSpot = if (accentTint != null) {
            accentTint.copy(alpha = if (isDark) 0.44f else 0.34f)
        } else {
            Color.Black.copy(alpha = if (isDark) 0.56f else 0.14f)
        }
        val solidBorderModifier = if (borderWidth > 0.dp) {
            if (accentTint != null) {
                Modifier.border(
                    width = 0.5.dp,
                    color = Color.White.copy(alpha = if (isDark) 0.18f else 0.26f),
                    shape = shape
                )
            } else if (isDark) {
                val darkBorderBrush = remember(miuixColors.dividerLine) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.13f),
                            miuixColors.dividerLine.copy(alpha = 0.72f)
                        )
                    )
                }
                Modifier.border(width = 0.65.dp, brush = darkBorderBrush, shape = shape)
            } else {
                Modifier.border(
                    width = 0.65.dp,
                    color = miuixColors.dividerLine.copy(alpha = 0.85f),
                    shape = shape
                )
            }
        } else {
            Modifier
        }
        val solidLayerBlock: GraphicsLayerScope.() -> Unit = remember(
            effectiveShadow,
            shape,
            shadowAmbient,
            shadowSpot
        ) {
            {
                this.shadowElevation = effectiveShadow.toPx()
                this.shape = shape
                this.clip = true
                this.ambientShadowColor = shadowAmbient
                this.spotShadowColor = shadowSpot
            }
        }
        return this
            .graphicsLayer(solidLayerBlock)
            .background(solidColor, shape)
            .then(solidBorderModifier)
    }

    val tintColor = when {
        accentTint != null -> accentTint.copy(alpha = 0.88f)
        isDark -> Color(0xFF18181E).copy(alpha = if (hasHardwareBlur) 0.56f else 0.88f)
        else -> Color(0xFFFFFFFF).copy(alpha = if (hasHardwareBlur) 0.58f else 0.90f)
    }
    val fallbackTintColor = when {
        accentTint != null -> accentTint.copy(alpha = 0.88f)
        isDark -> Color(0xFF1C1C22).copy(alpha = 0.92f)
        else -> Color(0xFFFDFDFF).copy(alpha = 0.93f)
    }
    val hazeStyle = remember(baseBg, tintColor, fallbackTintColor, blurRadius) {
        HazeStyle(
            backgroundColor = baseBg,
            tint = HazeTint(tintColor),
            blurRadius = blurRadius,
            noiseFactor = 0f,
            fallbackTint = HazeTint(fallbackTintColor)
        )
    }
    val rimBrush = remember(isDark, accentTint) {
        when {
            accentTint != null -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.68f),
                0.35f to Color.White.copy(alpha = 0.22f),
                0.70f to Color.Black.copy(alpha = 0.08f),
                1.00f to Color.White.copy(alpha = 0.40f)
            )
            isDark -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.34f),
                0.35f to Color.White.copy(alpha = 0.11f),
                0.70f to Color.White.copy(alpha = 0.04f),
                1.00f to Color.White.copy(alpha = 0.22f)
            )
            else -> Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.95f),
                0.36f to Color.White.copy(alpha = 0.45f),
                0.72f to Color.Black.copy(alpha = 0.06f),
                1.00f to Color.White.copy(alpha = 0.75f)
            )
        }
    }
    val shadowAmbient = when {
        accentTint != null -> accentTint.copy(alpha = if (isDark) 0.42f else 0.32f)
        isDark -> Color.Black.copy(alpha = 0.50f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    val shadowSpot = when {
        accentTint != null -> accentTint.copy(alpha = if (isDark) 0.52f else 0.42f)
        isDark -> Color.Black.copy(alpha = 0.62f)
        else -> Color.Black.copy(alpha = 0.16f)
    }
    val glassLayerBlock: GraphicsLayerScope.() -> Unit = remember(
        shadowElevation,
        shape,
        shadowAmbient,
        shadowSpot
    ) {
        {
            this.shadowElevation = shadowElevation.toPx()
            this.shape = shape
            this.clip = true
            this.ambientShadowColor = shadowAmbient
            this.spotShadowColor = shadowSpot
        }
    }
    val sheenColors = remember(isDark, accentTint) {
        when {
            accentTint != null -> listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.05f),
                Color.Transparent
            )
            isDark -> listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.02f),
                Color.Transparent
            )
            else -> listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.08f),
                Color.Transparent
            )
        }
    }
    val bottomCausticColors = remember(isDark) {
        listOf(
            Color.Transparent,
            Color.White.copy(alpha = if (isDark) 0.04f else 0.18f)
        )
    }
    val sheenDrawBlock: CacheDrawScope.() -> DrawResult = remember(sheenColors, bottomCausticColors) {
        {
            // 2.5D convex top specular sheen simulating curved liquid-glass thickness
            val topSheenBrush = Brush.verticalGradient(
                colors = sheenColors,
                startY = 0f,
                endY = size.height * 0.58f
            )
            // Subtle bottom caustic bounce light
            val bottomCaustic = Brush.verticalGradient(
                colors = bottomCausticColors,
                startY = size.height * 0.72f,
                endY = size.height
            )
            onDrawBehind {
                drawRect(brush = topSheenBrush)
                drawRect(brush = bottomCaustic)
            }
        }
    }

    val hazeChildBlock: HazeChildScope.() -> Unit = remember(blurEnabled) {
        {
            this.blurEnabled = blurEnabled
            inputScale = HazeInputScale.Fixed(0.35f)
        }
    }

    return this
        .graphicsLayer(glassLayerBlock)
        .let { mod ->
            val sourceState = if (hasHardwareBlur) hazeState else null
            if (sourceState != null) {
                mod.hazeChild(state = sourceState, style = hazeStyle, block = hazeChildBlock)
            } else {
                mod.background(fallbackTintColor, shape)
            }
        }
        .drawWithCache(sheenDrawBlock)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * HyperOS 4.0 2.5D layered squircle glass icon badge for More & Settings hubs.
 * Uses a soft luminous gradient fill + top-lit specular border so category icons
 * carry tactile 2.5D depth instead of flat monochrome M3 squares.
 */
@Composable
fun HyperGlassIconBadge(
    icon: ImageVector,
    tint: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val badgeShape = MiuixCardShapes.radius12
    val glassEnabled = LocalGlassEffectEnabled.current
    val bgBrush = remember(tint, isDark, glassEnabled) {
        if (!glassEnabled) {
            SolidColor(tint.copy(alpha = if (isDark) 0.18f else 0.11f))
        } else if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = 0.28f),
                    tint.copy(alpha = 0.14f)
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    tint.copy(alpha = 0.18f),
                    tint.copy(alpha = 0.09f)
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        }
    }
    val rimBrush = remember(tint, isDark, glassEnabled) {
        if (!glassEnabled) {
            SolidColor(tint.copy(alpha = if (isDark) 0.14f else 0.10f))
        } else {
            Brush.linearGradient(
                colors = listOf(
                    if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.85f),
                    tint.copy(alpha = if (isDark) 0.18f else 0.16f)
                )
            )
        }
    }
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(badgeShape)
            .background(bgBrush, badgeShape)
            .border(if (glassEnabled) 0.75.dp else 0.5.dp, rimBrush, badgeShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = tint
        )
    }
}

/**
 * Subtle specular top rim for Miuix floating sheets / SuperDialog / popups
 * in HyperOS 4.0 Liquid Glass mode.
 */
@Composable
fun miuixLiquidPopupBorder(isDark: Boolean): Brush {
    val divider = MiuixTheme.colorScheme.dividerLine
    val glassEnabled = LocalGlassEffectEnabled.current
    return remember(isDark, divider, glassEnabled) {
        if (!glassEnabled) {
            SolidColor(divider.copy(alpha = if (isDark) 0.78f else 0.88f))
        } else if (isDark) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.28f),
                0.5f to divider.copy(alpha = 0.45f),
                1f to Color.White.copy(alpha = 0.12f)
            )
        } else {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.90f),
                0.5f to divider.copy(alpha = 0.55f),
                1f to Color.White.copy(alpha = 0.65f)
            )
        }
    }
}
