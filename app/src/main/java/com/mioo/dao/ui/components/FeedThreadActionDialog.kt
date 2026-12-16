package com.mioo.dao.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PushPin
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
import androidx.compose.ui.text.style.TextOverflow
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

private data class FeedNotifyChipSpec(
    val mode: Int,
    val label: String,
    val description: String,
    val icon: ImageVector
)

/**
 * 收藏界面长按订阅串弹出的统一操作菜单：置顶/取消置顶、新回复提醒模式、移除订阅。
 */
@Composable
fun FeedThreadActionDialog(
    threadId: String,
    threadTitle: String?,
    folderLabel: String,
    isPinned: Boolean,
    currentNotifyMode: Int,
    folderDefaultNotifyEnabled: Boolean,
    onTogglePin: () -> Unit,
    onSelectNotifyMode: (Int) -> Unit,
    onRemoveSubscription: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reducedMotion = isReducedMotionEnabled()
    var dialogVisible by remember(threadId) { mutableStateOf(false) }
    var closing by remember(threadId) { mutableStateOf(false) }
    LaunchedEffect(threadId) { dialogVisible = true }

    val dialogScale by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else MiooMotion.ScaleEnterFrom,
        animationSpec = MiooMotion.softSpring(),
        label = "feedActionDialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else 0f,
        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationTooltip),
        label = "feedActionDialogAlpha"
    )

    fun closeWithAnimation(after: (() -> Unit)? = null) {
        if (closing) return
        closing = true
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

    val notifySpecs = remember(folderDefaultNotifyEnabled, folderLabel) {
        val defaultDesc = if (folderDefaultNotifyEnabled) "开启提醒" else "不提醒"
        listOf(
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.FOLLOW_FOLDER,
                label = "跟随收藏夹",
                description = "$folderLabel 默认：$defaultDesc",
                icon = Icons.Outlined.Folder
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.ALL,
                label = "全部新回复",
                description = "新回复都提醒，不受收藏夹关闭影响",
                icon = Icons.Outlined.NotificationsActive
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.PO_ONLY,
                label = "仅 PO 主",
                description = "仅 PO 主发言时提醒，不受收藏夹关闭影响",
                icon = Icons.Outlined.PersonOutline
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.MUTE,
                label = "静音此串",
                description = "不再检查和提醒本串新回复",
                icon = Icons.Outlined.NotificationsOff
            )
        )
    }
    val activeNotifySpec = remember(currentNotifyMode, notifySpecs) {
        notifySpecs.firstOrNull { it.mode == currentNotifyMode } ?: notifySpecs.first()
    }
    val cleanTitle = remember(threadTitle) {
        threadTitle?.trim()?.takeIf { it.isNotEmpty() && it != "无标题" }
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
                    text = cleanTitle ?: "No.$threadId",
                    fontSize = readingTextStyle(17.5f, 20f).fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (cleanTitle != null) "No.$threadId · $folderLabel" else folderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val pinBg by animateColorAsState(
                    targetValue = if (isPinned) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                    label = "pinOptionBg"
                )
                val pinBorder by animateColorAsState(
                    targetValue = if (isPinned) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                    label = "pinOptionBorder"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            closeWithAnimation(onTogglePin)
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = pinBg,
                    border = BorderStroke(1.dp, pinBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPinned) "取消置顶" else "置顶此串",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isPinned) {
                                    "已固定在「$folderLabel」顶部"
                                } else {
                                    "固定在「$folderLabel」顶部显示"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "新回复提醒",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = activeNotifySpec.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            notifySpecs.chunked(2).forEach { rowSpecs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSpecs.forEach { spec ->
                                        val selected = currentNotifyMode == spec.mode
                                        val chipBg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                                            label = "notifyChipBg_${spec.mode}"
                                        )
                                        val chipBorder by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                                            label = "notifyChipBorder_${spec.mode}"
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    closeWithAnimation { onSelectNotifyMode(spec.mode) }
                                                },
                                            shape = RoundedCornerShape(10.dp),
                                            color = chipBg,
                                            border = BorderStroke(1.dp, chipBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = spec.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                    tint = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Text(
                                                    text = spec.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = activeNotifySpec.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            closeWithAnimation(onRemoveSubscription)
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.24f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "移除订阅",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "从「$folderLabel」移除 No.$threadId",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { closeWithAnimation() }) {
                Text("关闭")
            }
        }
    )
}

/**
 * 收藏卡片上显示的置顶状态胶囊。
 */
@Composable
fun PinnedThreadBadge(modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(20.dp)
            .background(bgColor, RoundedCornerShape(50))
            .padding(horizontal = 7.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.PushPin,
            contentDescription = "已置顶",
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "置顶",
            fontSize = 10.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}
