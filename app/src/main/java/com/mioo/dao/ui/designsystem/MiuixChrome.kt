package com.mioo.dao.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.rememberPressScale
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
import top.yukonga.miuix.kmp.extra.SuperDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.ArrowBack
import top.yukonga.miuix.kmp.icon.icons.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtil
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaoLargeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    scrollBehavior: MiuixScrollBehaviorContract? = null,
    onBackClick: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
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
                if (navigationIcon != null) {
                    navigationIcon()
                } else if (onBackClick != null) {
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
            actions = {
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        )
    } else {
        DaoSmallTopBar(
            title = title,
            modifier = modifier,
            onBackClick = onBackClick,
            navigationIcon = navigationIcon,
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
            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
        )
    }
}

@Composable
fun DaoActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val colors = when {
            destructive -> MiuixButtonDefaults.textButtonColors(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                textColor = MaterialTheme.colorScheme.error
            )
            primary -> MiuixButtonDefaults.textButtonColorsPrimary()
            else -> MiuixButtonDefaults.textButtonColors()
        }
        MiuixTextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            cornerRadius = 14.dp,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            colors = colors
        )
    } else {
        if (primary) {
            Button(onClick = onClick, modifier = modifier, enabled = enabled) {
                Text(text)
            }
        } else {
            OutlinedButton(onClick = onClick, modifier = modifier, enabled = enabled) {
                Text(
                    text = text,
                    color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaoSmallTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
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
                if (navigationIcon != null) {
                    navigationIcon()
                } else if (onBackClick != null) {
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
            actions = {
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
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
                if (navigationIcon != null) {
                    navigationIcon()
                } else if (onBackClick != null) {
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

/**
 * Hosts a Miuix [SuperDialog] safely with conditional Compose presence (`if (show) { ... }`).
 * Dismisses the global [MiuixPopupUtil] dialog slot on dispose so it never leaks.
 */
@Composable
fun DaoSuperDialog(
    title: String? = null,
    summary: String? = null,
    onDismiss: () -> Unit,
    content: @Composable (dismiss: () -> Unit) -> Unit
) {
    val showState = remember { mutableStateOf(true) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val closeDialog = remember {
        {
            if (showState.value) {
                MiuixPopupUtil.dismissDialog(showState)
                latestOnDismiss()
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (showState.value) {
                MiuixPopupUtil.dismissDialog(showState)
            }
        }
    }
    SuperDialog(
        show = showState,
        title = title,
        summary = summary,
        onDismissRequest = closeDialog
    ) {
        content(closeDialog)
    }
}

/**
 * Confirmation dialog that renders as a bottom-anchored HyperOS [SuperDialog]
 * in Miuix mode and standard Material3 [AlertDialog] in Material mode.
 */
@Composable
fun DaoConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "取消",
    destructive: Boolean = false
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialog(
            title = title,
            summary = message,
            onDismiss = onDismiss
        ) { dismiss ->
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiuixTextButton(
                    text = dismissText,
                    onClick = dismiss,
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    insideMargin = PaddingValues(vertical = 13.dp),
                    colors = MiuixButtonDefaults.textButtonColors()
                )
                MiuixTextButton(
                    text = confirmText,
                    onClick = {
                        dismiss()
                        onConfirm()
                    },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    insideMargin = PaddingValues(vertical = 13.dp),
                    colors = if (destructive) {
                        MiuixButtonDefaults.textButtonColors(
                            color = MaterialTheme.colorScheme.error,
                            textColor = Color.White
                        )
                    } else {
                        MiuixButtonDefaults.textButtonColorsPrimary()
                    }
                )
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = immersiveDialogProperties(),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 0.dp,
            title = {
                ImmersiveDialogEffect()
                Text(title)
            },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismiss()
                        onConfirm()
                    }
                ) {
                    Text(
                        text = confirmText,
                        color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(dismissText)
                }
            }
        )
    }
}

/**
 * Clean HyperOS pill search field used across Miuix screens (Search, Feed, History).
 */
@Composable
fun DaoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null
) {
    val shape = remember { SmoothRoundedCornerShape(22.dp) }
    val colors = MiuixTheme.colorScheme
    val reducedMotion = isReducedMotionEnabled()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(colors.secondaryContainer)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = HyperIcons.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.onSurfaceVariantActions
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 15.sp,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    color = colors.onSurface
                ),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        AnimatedVisibility(
            visible = value.isNotEmpty(),
            enter = MiooMotion.softEnter(reducedMotion),
            exit = MiooMotion.softExit(reducedMotion)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.onSurfaceVariantActions.copy(alpha = 0.22f))
                    .clickable {
                        onValueChange("")
                        onClear?.invoke()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "清除",
                    modifier = Modifier.size(14.dp),
                    tint = colors.onSurface
                )
            }
        }
    }
}

/**
 * HyperOS pill search top bar for Miuix screens (`FeedScreen`, `HistoryScreen`).
 */
@Composable
fun DaoMiuixSearchTopBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onInputPositioned: (() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    containerColor: Color = MiuixTheme.colorScheme.background
) {
    val pillShape = remember { SmoothRoundedCornerShape(22.dp) }
    val cancelShape = remember { SmoothRoundedCornerShape(12.dp) }
    val colors = MiuixTheme.colorScheme
    val reducedMotion = isReducedMotionEnabled()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
            shape = pillShape,
            color = colors.surface,
            shadowElevation = 0.dp,
            border = BorderStroke(0.5.dp, colors.dividerLine.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = HyperIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.onBackgroundVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 15.sp,
                            color = colors.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            color = colors.onSurface
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                                else Modifier
                            )
                            .then(
                                if (onInputPositioned != null) {
                                    Modifier.onGloballyPositioned { onInputPositioned() }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
                AnimatedVisibility(
                    visible = value.isNotEmpty(),
                    enter = MiooMotion.softEnter(reducedMotion),
                    exit = MiooMotion.softExit(reducedMotion)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.secondaryContainer)
                                .clickable {
                                    onValueChange("")
                                    onClear?.invoke()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "清除",
                                modifier = Modifier.size(13.dp),
                                tint = colors.onBackgroundVariant
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .clip(cancelShape)
                .clickable(onClick = onCancel)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "取消",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.primary,
                maxLines = 1
            )
        }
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
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val changeTick = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val pendingFinish = remember { androidx.compose.runtime.mutableStateOf(false) }
        val latestFinished by rememberUpdatedState(onValueChangeFinished)
        androidx.compose.runtime.LaunchedEffect(changeTick.intValue) {
            if (changeTick.intValue > 0 && latestFinished != null) {
                kotlinx.coroutines.delay(220L)
                pendingFinish.value = false
                latestFinished?.invoke()
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                if (pendingFinish.value) {
                    pendingFinish.value = false
                    latestFinished?.invoke()
                }
            }
        }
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
                if (latestFinished != null) {
                    pendingFinish.value = true
                    changeTick.intValue++
                }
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
            onValueChangeFinished = onValueChangeFinished,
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
        val reducedMotion = isReducedMotionEnabled()
        val interactionSource = remember { MutableInteractionSource() }
        val pressScale = rememberPressScale(interactionSource, MiooMotion.ScalePress)
        val bg by animateColorAsState(
            targetValue = if (selected) colors.primary else colors.secondaryContainer,
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "daoChoicePillBg"
        )
        val fg by animateColorAsState(
            targetValue = if (selected) colors.onPrimary else colors.onSurface,
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "daoChoicePillFg"
        )
        Box(
            modifier = modifier
                .graphicsPressScale(pressScale)
                .clip(shape)
                .background(bg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick
                )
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
