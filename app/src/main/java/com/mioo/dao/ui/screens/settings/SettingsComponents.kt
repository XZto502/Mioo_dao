package com.mioo.dao.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.rememberPressScale
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

internal fun toggleSection(current: Set<String>, key: String): Set<String> =
    if (key in current) current - key else current + key

@Composable
internal fun secondaryPageBackground(): Color {
    val bg = MaterialTheme.colorScheme.background
    if (com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current != com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE) return bg
    if (LocalUiStyle.current == UiStyle.MIUIX) return MiuixTheme.colorScheme.background
    return when { bg == Color.Black -> Color.Black; bg.luminance() < 0.5f -> Color(0xFF0E1015); else -> Color(0xFFF0F1F4) }
}

@Composable
internal fun secondaryCardBackground(): Color {
    val bg = MaterialTheme.colorScheme.background
    val dark = bg.luminance() < 0.5f
    return when (com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current) {
        com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF17231B) else Color(0xFFF4F9F4)
        com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE -> {
            if (LocalUiStyle.current == UiStyle.MIUIX) MiuixTheme.colorScheme.surface
            else when { bg == Color.Black -> Color(0xFF121318); dark -> Color(0xFF16181E); else -> Color.White }
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    elevation: CardElevation = CardDefaults.cardElevation(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixCard(
            modifier = modifier,
            cornerRadius = 16.dp,
            color = secondaryCardBackground(),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = secondaryCardBackground(),
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            elevation = elevation,
            content = content
        )
    }
}

@Composable
internal fun SettingsHeaderIcon(imageVector: ImageVector, contentDescription: String?) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val iconShape = remember(isMiuix) {
        if (isMiuix) SmoothRoundedCornerShape(10.dp) else RoundedCornerShape(10.dp)
    }
    val tint = if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(36.dp)
            .background(tint.copy(alpha = 0.10f), iconShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector,
            contentDescription,
            modifier = Modifier.size(19.dp),
            tint = tint
        )
    }
}

@Composable
internal fun SettingsGroupDivider(hasLeadingIcon: Boolean = true) {
    val startPadding = if (hasLeadingIcon) 62.dp else 16.dp
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixHorizontalDivider(
            modifier = Modifier.padding(start = startPadding, end = 16.dp),
            thickness = 0.5.dp,
            color = MiuixTheme.colorScheme.dividerLine
        )
    } else {
        HorizontalDivider(
            modifier = Modifier.padding(start = startPadding, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
        )
    }
}

/**
 * Miuix 模式下使用高对比度的 `onSurfaceVariantSummary`；Material 模式下保持原有 alpha 淡化值。
 */
@Composable
internal fun settingsSummaryColor(materialAlpha: Float): Color =
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = materialAlpha)
    }

/**
 * Miuix 模式下装饰性/辅助性尾标图标使用 `onSurfaceVariantActions`；Material 模式下保持原有 alpha。
 */
@Composable
internal fun settingsActionIconTint(materialAlpha: Float): Color =
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = materialAlpha)
    }

/**
 * Miuix 模式下子分组标题直接采用高对比度 `onTertiaryContainer`，Material 模式下维持原有 0.85f 强调色。
 */
@Composable
internal fun settingsSectionLabelColor(materialAlpha: Float = 0.85f): Color =
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = materialAlpha)
    }

@Composable
internal fun FolderActionButton(onClick: () -> Unit, tonal: Boolean = false, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (tonal) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        ProvideTextStyle(
            MaterialTheme.typography.labelLarge.copy(
                color = if (tonal) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            ),
            content = content
        )
    }
}

@Composable
internal fun MiooCompactNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    containerColor: Color = secondaryCardBackground()
) {
    var focused by remember { mutableStateOf(false) }
    val reducedMotion = isReducedMotionEnabled()
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            focused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "compactNumberFieldBorder"
    )
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(containerColor, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onDone = { onImeAction?.invoke() },
                onNext = { onImeAction?.invoke() }
            ),
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
        )
        if (!suffix.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = suffix,
                style = MaterialTheme.typography.labelSmall,
                color = settingsSummaryColor(0.72f)
            )
        }
    }
}

@Composable
internal fun MiooTimeInputGroup(
    label: String,
    hourValue: String,
    minuteValue: String,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
    isHourError: Boolean,
    isMinuteError: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = settingsSummaryColor(0.78f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MiooCompactNumberField(
                value = hourValue,
                onValueChange = onHourChange,
                isError = isHourError,
                imeAction = ImeAction.Next,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = ":",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MiooCompactNumberField(
                value = minuteValue,
                onValueChange = onMinuteChange,
                isError = isMinuteError,
                imeAction = ImeAction.Done,
                onImeAction = onDone,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun MiooTonalApplyChip(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val reducedMotion = isReducedMotionEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, MiooMotion.ScalePress, enabled = enabled)
    val bgColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "tonalApplyChipBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "tonalApplyChipFg"
    )
    Box(
        modifier = Modifier
            .height(36.dp)
            .graphicsPressScale(pressScale)
            .clip(shape)
            .background(bgColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

internal fun Modifier.settingsOptionHighlight(
    isHighlighted: Boolean,
    alphaProvider: () -> Float,
    primaryColor: Color,
    cornerRadiusDp: Dp = 16.dp,
    insetDp: Dp = 0.dp
): Modifier {
    if (!isHighlighted) return this
    val baseModifier = if (insetDp == 0.dp) {
        this.clip(RoundedCornerShape(cornerRadiusDp))
    } else {
        this
    }
    return baseModifier.drawWithContent {
        drawContent()
        val a = alphaProvider().coerceIn(0f, 1f)
        if (a > 0f) {
            val insetPx = insetDp.toPx()
            val strokeWidthPx = 1.5.dp.toPx()
            val halfStroke = strokeWidthPx / 2f
            val radius = cornerRadiusDp.toPx()
            val fillCorner = CornerRadius(radius, radius)
            val fillWidth = (size.width - insetPx * 2f).coerceAtLeast(0f)
            val fillHeight = (size.height - insetPx * 2f).coerceAtLeast(0f)
            drawRoundRect(
                color = primaryColor.copy(alpha = 0.10f * a),
                topLeft = Offset(insetPx, insetPx),
                size = Size(fillWidth, fillHeight),
                cornerRadius = fillCorner
            )
            val innerRadius = (radius - halfStroke).coerceAtLeast(0f)
            drawRoundRect(
                color = primaryColor.copy(alpha = 0.65f * a),
                topLeft = Offset(insetPx + halfStroke, insetPx + halfStroke),
                size = Size(
                    width = (fillWidth - strokeWidthPx).coerceAtLeast(0f),
                    height = (fillHeight - strokeWidthPx).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(innerRadius, innerRadius),
                style = Stroke(width = strokeWidthPx)
            )
        }
    }
}

internal fun Modifier.settingsSectionHighlight(
    isHighlighted: Boolean,
    alphaProvider: () -> Float,
    primaryColor: Color,
    shape: Shape
): Modifier = settingsOptionHighlight(
    isHighlighted = isHighlighted,
    alphaProvider = alphaProvider,
    primaryColor = primaryColor
)
