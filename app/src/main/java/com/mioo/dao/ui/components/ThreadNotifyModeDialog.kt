package com.mioo.dao.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NotifyOptionSpec(
    val mode: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

/**
 * 喵岛风格单串提醒设置弹窗：支持「跟随收藏夹」与单串强制覆盖（全部 / 仅 PO / 静音）。
 */
@Composable
fun ThreadNotifyModeDialog(
    threadId: String,
    currentMode: Int,
    folderDefaultEnabled: Boolean,
    folderLabel: String,
    onSelectMode: (Int) -> Unit,
    onDismiss: () -> Unit,
    onRemoveSubscription: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reducedMotion = isReducedMotionEnabled()
    var dialogVisible by remember(threadId) { mutableStateOf(false) }
    LaunchedEffect(threadId) { dialogVisible = true }

    val dialogScale by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else MiooMotion.ScaleEnterFrom,
        animationSpec = MiooMotion.softSpring(),
        label = "notifyDialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else 0f,
        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationTooltip),
        label = "notifyDialogAlpha"
    )

    fun closeWithAnimation(after: (() -> Unit)? = null) {
        if (reducedMotion) {
            onDismiss()
            after?.invoke()
            return
        }
        dialogVisible = false
        scope.launch {
            delay(MiooMotion.DurationTooltip.toLong())
            onDismiss()
            after?.invoke()
        }
    }

    val options = remember(folderDefaultEnabled, folderLabel) {
        val defaultDesc = if (folderDefaultEnabled) "开启提醒" else "不提醒"
        listOf(
            NotifyOptionSpec(
                mode = SubscriptionNotifyMode.FOLLOW_FOLDER,
                title = "跟随收藏夹",
                subtitle = "$folderLabel 默认：$defaultDesc",
                icon = Icons.Outlined.Folder
            ),
            NotifyOptionSpec(
                mode = SubscriptionNotifyMode.ALL,
                title = "全部新回复",
                subtitle = "新回复都提醒，不受收藏夹关闭影响",
                icon = Icons.Outlined.NotificationsActive
            ),
            NotifyOptionSpec(
                mode = SubscriptionNotifyMode.PO_ONLY,
                title = "仅 PO 主更新",
                subtitle = "仅 PO 主发言时提醒，不受收藏夹关闭影响",
                icon = Icons.Outlined.PersonOutline
            ),
            NotifyOptionSpec(
                mode = SubscriptionNotifyMode.MUTE,
                title = "静音此串",
                subtitle = "不再检查和提醒本串新回复",
                icon = Icons.Outlined.NotificationsOff
            )
        )
    }

    AlertDialog(
        modifier = Modifier.graphicsLayer {
            scaleX = dialogScale
            scaleY = dialogScale
            alpha = dialogAlpha
        },
        shape = MaterialTheme.shapes.large,
        tonalElevation = 0.dp,
        containerColor = readingCardColor(),
        onDismissRequest = { closeWithAnimation() },
        properties = immersiveDialogProperties(),
        title = {
            ImmersiveDialogEffect()
            Column {
                Text(
                    text = "新回复提醒",
                    fontSize = readingTextStyle(17.5f, 20f).fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "No.$threadId",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    val selected = currentMode == option.mode
                    val containerColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                        label = "notifyOptionBg_${option.mode}"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                        label = "notifyOptionBorder_${option.mode}"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                closeWithAnimation { onSelectMode(option.mode) }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = containerColor,
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                )
                            }
                            AnimatedVisibility(
                                visible = selected,
                                enter = MiooMotion.softEnter(reducedMotion),
                                exit = MiooMotion.softExit(reducedMotion)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "已选中",
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { closeWithAnimation() }) {
                Text("关闭")
            }
        },
        dismissButton = if (onRemoveSubscription != null) {
            {
                TextButton(
                    onClick = { closeWithAnimation(onRemoveSubscription) }
                ) {
                    Text("移除订阅", color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            null
        }
    )
}

/**
 * 仅在存在单串覆盖且与当前收藏夹默认不一致（或为仅 PO）时显示的轻量状态胶囊。
 */
@Composable
fun ThreadNotifyOverrideBadge(
    overrideMode: Int?,
    folderDefaultEnabled: Boolean,
    notificationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!notificationsEnabled || overrideMode == null) return
    val spec = when (overrideMode) {
        SubscriptionNotifyMode.PO_ONLY -> Triple(
            Icons.Outlined.PersonOutline,
            "仅PO",
            MaterialTheme.colorScheme.primary
        )
        SubscriptionNotifyMode.ALL -> if (!folderDefaultEnabled) {
            Triple(
                Icons.Outlined.NotificationsActive,
                "提醒",
                MaterialTheme.colorScheme.primary
            )
        } else null
        SubscriptionNotifyMode.MUTE -> if (folderDefaultEnabled) {
            Triple(
                Icons.Outlined.NotificationsOff,
                "静音",
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else null
        else -> null
    } ?: return

    val (icon, label, tint) = spec
    val bgColor = if (tint == MaterialTheme.colorScheme.primary) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(20.dp)
            .background(bgColor, RoundedCornerShape(50))
            .padding(horizontal = 7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}
