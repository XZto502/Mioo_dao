package com.mioo.dao.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.designsystem.DaoSuperDialog
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

data class PostAction(val label: String, val icon: ImageVector, val destructive: Boolean = false, val onClick: () -> Unit)

object PostActionIcons {
    val quote = Icons.Outlined.Reply
    val share = Icons.Outlined.Share
    val block = Icons.Outlined.Block
    val blockUser = Icons.Outlined.PersonOff
    val hideBoard = Icons.Outlined.VisibilityOff
    val copy = Icons.Outlined.ContentCopy
    val report = Icons.Outlined.Flag
}

@Composable
fun PostActionSheet(title: String, onDismiss: () -> Unit, actions: List<PostAction>) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialog(
            title = title,
            onDismiss = onDismiss
        ) { dismiss ->
            val groupShape = remember { SmoothRoundedCornerShape(16.dp) }
            val colors = MiuixTheme.colorScheme
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(colors.secondaryContainer)
            ) {
                actions.forEachIndexed { index, action ->
                    val contentColor = if (action.destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        colors.onSurface
                    }
                    val hyperActionIcon = when (action.icon) {
                        PostActionIcons.quote -> HyperIcons.Quote
                        PostActionIcons.share -> HyperIcons.Share
                        PostActionIcons.block -> HyperIcons.Block
                        PostActionIcons.blockUser -> HyperIcons.BlockUser
                        PostActionIcons.hideBoard -> HyperIcons.HideBoard
                        PostActionIcons.copy -> HyperIcons.Copy
                        PostActionIcons.report -> HyperIcons.FlagReport
                        else -> action.icon
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable {
                                dismiss()
                                action.onClick()
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = hyperActionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp),
                            tint = contentColor
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = action.label,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = contentColor
                        )
                    }
                    if (index < actions.lastIndex) {
                        MiuixHorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = colors.dividerLine
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            MiuixTextButton(
                text = "取消",
                onClick = dismiss,
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                insideMargin = PaddingValues(vertical = 13.dp),
                colors = MiuixButtonDefaults.textButtonColors()
            )
        }
        return
    }
    val reducedMotion = isReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    var dialogVisible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { dialogVisible = true }
    val dialogScale by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else MiooMotion.ScaleEnterFrom,
        animationSpec = MiooMotion.softSpring(),
        label = "postActionScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (dialogVisible || reducedMotion) 1f else 0f,
        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationTooltip),
        label = "postActionAlpha"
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
    AlertDialog(
        modifier = Modifier.graphicsLayer {
            scaleX = dialogScale
            scaleY = dialogScale
            alpha = dialogAlpha
        },
        onDismissRequest = { closeWithAnimation() },
        properties = immersiveDialogProperties(),
        title = { ImmersiveDialogEffect(); Text(title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                actions.forEach { action ->
                    val color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    TextButton(onClick = { closeWithAnimation(action.onClick) }, modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(action.icon, null, Modifier.size(20.dp), tint = color)
                            Spacer(Modifier.width(12.dp))
                            Text(action.label, color = color)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { closeWithAnimation() }) { Text("取消") } }
    )
}
