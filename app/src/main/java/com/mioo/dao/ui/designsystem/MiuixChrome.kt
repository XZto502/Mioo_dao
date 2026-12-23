package com.mioo.dao.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixScrollBehaviorContract
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.ArrowBack
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaoLargeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    scrollBehavior: MiuixScrollBehaviorContract? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    materialContainerColor: Color = DaoTheme.colors.glassTopBar,
    miuixContainerColor: Color? = null,
    largeMaterialTitle: Boolean = false
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixTopAppBar(
            title = title,
            largeTitle = title,
            modifier = modifier,
            color = miuixContainerColor ?: MiuixTheme.colorScheme.background,
            scrollBehavior = scrollBehavior,
            horizontalPadding = 20.dp,
            navigationIcon = {
                if (onBackClick != null) {
                    MiuixIconButton(
                        modifier = Modifier.padding(start = 12.dp),
                        onClick = onBackClick
                    ) {
                        Icon(
                            imageVector = MiuixIcons.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(22.dp),
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                }
            },
            actions = actions
        )
    } else {
        DaoSmallTopBar(
            title = title,
            modifier = modifier,
            onBackClick = onBackClick,
            actions = actions,
            materialContainerColor = materialContainerColor,
            miuixContainerColor = miuixContainerColor,
            largeMaterialTitle = largeMaterialTitle
        )
    }
}

@Composable
fun DaoSmallTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixSmallTitle(
            text = text,
            modifier = modifier,
            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
        )
    }
}

@Composable
fun DaoActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            cornerRadius = 12.dp,
            colors = if (primary) MiuixButtonDefaults.textButtonColorsPrimary() else MiuixButtonDefaults.textButtonColors()
        )
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(text)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaoSmallTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    materialContainerColor: Color = DaoTheme.colors.glassTopBar,
    miuixContainerColor: Color? = null,
    largeMaterialTitle: Boolean = false
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixSmallTopAppBar(
            title = title,
            modifier = modifier,
            color = miuixContainerColor ?: MiuixTheme.colorScheme.background,
            horizontalPadding = 20.dp,
            navigationIcon = {
                if (onBackClick != null) {
                    MiuixIconButton(
                        modifier = Modifier.padding(start = 12.dp),
                        onClick = onBackClick
                    ) {
                        Icon(
                            imageVector = MiuixIcons.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(22.dp),
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                }
            },
            actions = actions
        )
    } else {
        TopAppBar(
            title = {
                val baseStyle = MaterialTheme.typography.titleMedium
                Text(
                    text = title,
                    style = if (largeMaterialTitle) {
                        baseStyle.copy(fontSize = baseStyle.fontSize * 1.125f)
                    } else {
                        baseStyle
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            },
            modifier = modifier,
            navigationIcon = {
                if (onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = materialContainerColor
            )
        )
    }
}

@Composable
fun DaoSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled
        )
    } else {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled
        )
    }
}

@Composable
fun DaoSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixSlider(
            progress = value.coerceIn(valueRange.start, valueRange.endInclusive),
            minValue = valueRange.start,
            maxValue = valueRange.endInclusive,
            onProgressChange = { raw ->
                val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
                val snapped = if (steps > 0) {
                    val intervals = steps + 1
                    val fraction = (clamped - valueRange.start) / (valueRange.endInclusive - valueRange.start)
                    val nearest = (fraction * intervals).roundToInt().coerceIn(0, intervals)
                    valueRange.start + (valueRange.endInclusive - valueRange.start) * (nearest.toFloat() / intervals)
                } else {
                    clamped
                }
                onValueChange(snapped)
            },
            colors = MiuixSliderDefaults.sliderColors(
                backgroundColor = MiuixTheme.colorScheme.tertiaryContainerVariant
            ),
            effect = true,
            modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
            enabled = enabled
        )
    } else {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = modifier,
            enabled = enabled
        )
    }
}

@Composable
fun DaoChoicePill(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val shape = remember { SmoothRoundedCornerShape(12.dp) }
        val colors = MiuixTheme.colorScheme
        val bg = if (selected) colors.primary else colors.secondaryContainer
        val fg = if (selected) colors.onPrimary else colors.onSurface
        Box(
            modifier = modifier
                .clip(shape)
                .background(bg)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1
            )
        }
    } else {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            shape = CircleShape,
            modifier = modifier
        )
    }
}
