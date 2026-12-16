package com.mioo.dao.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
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
    val icon: ImageVector
)

/**
 * 收藏界面长按订阅串弹出的统一操作菜单：新回复提醒模式、置顶/取消置顶、移除订阅。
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

    val notifySpecs = remember {
        listOf(
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.FOLLOW_FOLDER,
                label = "跟随收藏夹",
                icon = Icons.Outlined.Folder
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.ALL,
                label = "全部新回复",
                icon = Icons.Outlined.NotificationsActive
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.PO_ONLY,
                label = "仅 PO 主",
                icon = Icons.Outlined.PersonOutline
            ),
            FeedNotifyChipSpec(
                mode = SubscriptionNotifyMode.MUTE,
                label = "静音此串",
                icon = Icons.Outlined.NotificationsOff
            )
        )
    }
    val cleanTitle = remember(threadTitle) {
        threadTitle?.trim()?.takeIf { it.isNotEmpty() && it != "无标题" }
    }
    val animDuration = if (reducedMotion) 0 else 220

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
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "新回复提醒",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$folderLabel 默认${if (folderDefaultNotifyEnabled) "开启" else "关闭"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        animationSpec = MiooMotion.tweenOut(animDuration),
                                        label = "notifyPillBg_${spec.mode}"
                                    )
                                    val pillContent by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        animationSpec = MiooMotion.tweenOut(animDuration),
                                        label = "notifyPillContent_${spec.mode}"
                                    )
                                    val iconTint by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        animationSpec = MiooMotion.tweenOut(animDuration),
                                        label = "notifyPillIcon_${spec.mode}"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .clip(CircleShape)
                                            .background(pillBg)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                closeWithAnimation { onSelectNotifyMode(spec.mode) }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = spec.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = iconTint
                                            )
                                            Text(
                                                text = spec.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = pillContent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val pinBg by animateColorAsState(
                        targetValue = if (isPinned) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        animationSpec = MiooMotion.tweenOut(animDuration),
                        label = "pinPillBg"
                    )
                    val pinContent by animateColorAsState(
                        targetValue = if (isPinned) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = MiooMotion.tweenOut(animDuration),
                        label = "pinPillContent"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(pinBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                closeWithAnimation(onTogglePin)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = pinContent
                            )
                            Text(
                                text = if (isPinned) "取消置顶" else "置顶此串",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Medium,
                                color = pinContent,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                closeWithAnimation(onRemoveSubscription)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "移除订阅",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1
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
