package com.mioo.dao.ui.screens.settings


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Column
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch


internal fun resolveSubscriptionFolderName(
    rawName: String,
    rawUuid: String,
    existingFolders: List<com.mioo.dao.data.model.FeedFolder>,
    editingFolderUuid: String? = null
): String {
    val trimmed = rawName.trim()
    if (trimmed.isNotEmpty()) return trimmed
    val usedNames = existingFolders
        .asSequence()
        .filter { it.uuid != editingFolderUuid }
        .map { it.name.trim() }
        .toHashSet()
    var index = 1
    while ("订阅 $index" in usedNames) index++
    return "订阅 $index"
}

internal data class FolderInputValues(
    val editingFolderUuid: String?,
    val newFolderName: String,
    val newFolderUuid: String,
    val folders: List<com.mioo.dao.data.model.FeedFolder>,
    val notifyEnabled: Boolean = true
)

@Composable
internal fun FolderInputDialog(
    values: FolderInputValues,
    onNameChange: (String) -> Unit,
    onUuidChange: (String) -> Unit,
    onNotifyEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onAdd: (String, String, Boolean) -> Unit,
    onUpdate: (String, String, String, Boolean) -> Unit
) {
    val (editingFolderUuid, newFolderName, newFolderUuid, folders, notifyEnabled) = values
    val defaultNameHint = remember(newFolderUuid, folders, editingFolderUuid) {
        resolveSubscriptionFolderName("", newFolderUuid, folders, editingFolderUuid)
    }
    val scope = rememberCoroutineScope()
    run {
        val reducedMotion = isReducedMotionEnabled()
        var dialogVisible by remember { mutableStateOf(false) }
        var closing by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { dialogVisible = true }
        val dialogScale by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (dialogVisible || reducedMotion) 1f else 0.96f,
            animationSpec = if (reducedMotion) snap() else androidx.compose.animation.core.tween(220),
            label = "folderDialog"
        )
        fun closeFolderDialog() {
            if (closing) return
            closing = true
            if (reducedMotion) {
                onDismiss()
                return
            }
            dialogVisible = false
            scope.launch { kotlinx.coroutines.delay(220); onDismiss() }
        }
        androidx.compose.material3.AlertDialog(
            modifier = Modifier.graphicsLayer { scaleX = dialogScale; scaleY = dialogScale; alpha = ((dialogScale - 0.96f) / 0.04f).coerceIn(0f, 1f) },
            shape = MaterialTheme.shapes.large,
            tonalElevation = 0.dp,
            containerColor = com.mioo.dao.ui.theme.readingCardColor(),
            onDismissRequest = { closeFolderDialog() },
            properties = com.mioo.dao.ui.theme.immersiveDialogProperties(),
            title = {
                com.mioo.dao.ui.theme.ImmersiveDialogEffect()
                Text(if (editingFolderUuid == null) "添加订阅" else "编辑订阅", fontSize = com.mioo.dao.ui.theme.readingTextStyle(17.5f, 20f).fontSize, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            },
            text = {
                Column {
                    val fieldColor = MaterialTheme.colorScheme.surfaceContainer
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldColor, unfocusedContainerColor = fieldColor,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.Transparent
                    )
                    Text("订阅名称", Modifier.padding(start = 2.dp, bottom = 6.dp), fontSize = com.mioo.dao.ui.theme.readingTextStyle(12f, 20f).fontSize,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = newFolderName, onValueChange = { onNameChange(it) },
                        placeholder = {
                            Text(
                                "留空自动命名为「$defaultNameHint」",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        },
                        shape = MaterialTheme.shapes.small, colors = fieldColors,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = com.mioo.dao.ui.theme.readingTextStyle(14.5f, 20f).fontSize),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("订阅 ID", Modifier.padding(start = 2.dp, bottom = 6.dp), fontSize = com.mioo.dao.ui.theme.readingTextStyle(12f, 20f).fontSize,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = newFolderUuid, onValueChange = { onUuidChange(it) },
                        shape = MaterialTheme.shapes.small, colors = fieldColors,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = com.mioo.dao.ui.theme.readingTextStyle(14.5f, 20f).fontSize),
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            Box(Modifier.size(48.dp).clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null
                            ) { onUuidChange(java.util.UUID.randomUUID().toString().replace("-", "").take(16)) },
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Refresh, "随机生成订阅 ID", Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    )
                    Text("可填入已有订阅 ID 多端同步，或点右侧图标随机生成",
                        Modifier.padding(start = 2.dp, top = 6.dp), fontSize = com.mioo.dao.ui.theme.readingTextStyle(11f, 20f).fontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                    val duplicateUuid = newFolderUuid.isNotBlank() && folders.any { it.uuid == newFolderUuid.trim() && it.uuid != editingFolderUuid }
                    AnimatedVisibility(
                        visible = duplicateUuid,
                        enter = MiooMotion.accordionEnter(reducedMotion),
                        exit = MiooMotion.accordionExit(reducedMotion)
                    ) {
                        Text("该订阅 ID 已存在", fontSize = com.mioo.dao.ui.theme.readingTextStyle(11f, 20f).fontSize, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.material3.Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null
                            ) { onNotifyEnabledChange(!notifyEnabled) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "新回复默认提醒",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "关闭后可仍对单个串手动开启提醒",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = notifyEnabled,
                                onCheckedChange = onNotifyEnabledChange
                            )
                        }
                    }
                }
            },
            confirmButton = {
                FolderActionButton(tonal = true,
                    onClick = {
                        val targetUuid = editingFolderUuid
                        val trimmedUuid = newFolderUuid.trim()
                        if (!closing && trimmedUuid.isNotEmpty() && folders.none { it.uuid == trimmedUuid && it.uuid != targetUuid }) {
                            val finalName = resolveSubscriptionFolderName(newFolderName, trimmedUuid, folders, targetUuid)
                            if (targetUuid == null) onAdd(finalName, trimmedUuid, notifyEnabled)
                            else onUpdate(targetUuid, finalName, trimmedUuid, notifyEnabled)
                            closeFolderDialog()
                            onNameChange("")
                            onUuidChange("")
                        }
                    }
                ) {
                    Text(if (editingFolderUuid == null) "添加" else "保存")
                }
            },
            dismissButton = {
                FolderActionButton(onClick = { closeFolderDialog() }) {
                    Text("取消")
                }
            }
        )
    }

}
