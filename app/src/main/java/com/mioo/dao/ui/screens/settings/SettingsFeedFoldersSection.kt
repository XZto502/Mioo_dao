package com.mioo.dao.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.FeedFolder
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class SettingsFeedFoldersDialogState {
    var showAddFolderDialog by mutableStateOf(false)
    var editingFolderUuid by mutableStateOf<String?>(null)
    var deletingFolder by mutableStateOf<FeedFolder?>(null)
    var newFolderName by mutableStateOf("")
    var newFolderUuid by mutableStateOf("")
    var newFolderNotifyEnabled by mutableStateOf(true)
}

internal fun LazyListScope.settingsFeedFoldersItems(
    settingsProvider: () -> UserSettings,
    defaultFeedFolderUuidProvider: () -> String?,
    viewModel: SettingsViewModel,
    dialogState: SettingsFeedFoldersDialogState,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "feed_folders", contentType = "feed_folders") {
        val context = LocalContext.current
        val settings = settingsProvider()
        val defaultFeedFolderUuid = defaultFeedFolderUuidProvider()
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.FEED_FOLDERS, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Save, contentDescription = "订阅")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "订阅",
                        style = settingsItemStyle()
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                dialogState.editingFolderUuid = null
                                dialogState.newFolderName = ""
                                dialogState.newFolderUuid = ""
                                dialogState.newFolderNotifyEnabled = true
                                dialogState.showAddFolderDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "添加订阅")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "添加额外的订阅 ID，可在收藏界面分页独立浏览。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(8.dp))

                val showDefaultToggle = settings.feedFolders.size > 1
                settings.feedFolders.forEach { folder ->
                    val isDefault = showDefaultToggle && folder.uuid == defaultFeedFolderUuid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                dialogState.editingFolderUuid = folder.uuid
                                dialogState.newFolderName = folder.name
                                dialogState.newFolderUuid = folder.uuid
                                dialogState.newFolderNotifyEnabled = folder.notifyEnabled
                                dialogState.showAddFolderDialog = true
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(text = folder.name, fontWeight = FontWeight.Bold)
                                if (!folder.notifyEnabled) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsOff,
                                        contentDescription = "已关闭默认通知",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                            Text(
                                text = folder.uuid,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (showDefaultToggle) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .heightIn(min = 36.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val next = if (isDefault) null else folder.uuid
                                        viewModel.setDefaultFeedFolder(next)
                                        val tip = if (next == null) {
                                            "已取消默认订阅夹"
                                        } else {
                                            "已将「${folder.name}」设为默认，单击快存、长按选夹"
                                        }
                                        Toast.makeText(context, tip, Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                val pillShape = RoundedCornerShape(50)
                                val pillReducedMotion = isReducedMotionEnabled()
                                val pillBg by animateColorAsState(
                                    targetValue = if (isDefault) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    else Color.Transparent,
                                    animationSpec = MiooMotion.colorTween(pillReducedMotion),
                                    label = "defaultFolderPillBg"
                                )
                                val pillBorder by animateColorAsState(
                                    targetValue = if (isDefault) Color.Transparent
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    animationSpec = MiooMotion.colorTween(pillReducedMotion),
                                    label = "defaultFolderPillBorder"
                                )
                                val pillFg by animateColorAsState(
                                    targetValue = if (isDefault) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    animationSpec = MiooMotion.colorTween(pillReducedMotion),
                                    label = "defaultFolderPillFg"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(pillShape)
                                        .background(pillBg)
                                        .border(1.dp, pillBorder, pillShape)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDefault) "默认" else "设为默认",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isDefault) FontWeight.Medium else FontWeight.Normal,
                                        color = pillFg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { dialogState.deletingFolder = folder },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsFeedFoldersDialogs(
    settings: UserSettings,
    viewModel: SettingsViewModel,
    dialogState: SettingsFeedFoldersDialogState,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    val scope = rememberCoroutineScope()
    if (dialogState.showAddFolderDialog) {
        FolderInputDialog(
            values = FolderInputValues(
                editingFolderUuid = dialogState.editingFolderUuid,
                newFolderName = dialogState.newFolderName,
                newFolderUuid = dialogState.newFolderUuid,
                folders = settings.feedFolders,
                notifyEnabled = dialogState.newFolderNotifyEnabled
            ),
            onNameChange = { dialogState.newFolderName = it },
            onUuidChange = { dialogState.newFolderUuid = it },
            onNotifyEnabledChange = { dialogState.newFolderNotifyEnabled = it },
            onDismiss = { dialogState.showAddFolderDialog = false },
            onAdd = viewModel::addFeedFolder,
            onUpdate = viewModel::updateFeedFolder
        )
    }

    dialogState.deletingFolder?.let { folder ->
        var dialogVisible by remember(folder.uuid) { mutableStateOf(false) }
        LaunchedEffect(folder.uuid) { dialogVisible = true }
        val dialogScale by animateFloatAsState(
            targetValue = if (dialogVisible) 1f else 0.96f,
            animationSpec = tween(220),
            label = "deleteFolderDialog"
        )
        fun closeDeleteDialog() {
            dialogVisible = false
            scope.launch {
                delay(220)
                dialogState.deletingFolder = null
            }
        }
        AlertDialog(
            modifier = Modifier.graphicsLayer {
                scaleX = dialogScale
                scaleY = dialogScale
                alpha = ((dialogScale - 0.96f) / 0.04f).coerceIn(0f, 1f)
            },
            onDismissRequest = { closeDeleteDialog() },
            title = { Text("删除订阅？") },
            text = { Text("确定删除“${folder.name}”吗？") },
            confirmButton = {
                FolderActionButton(onClick = {
                    viewModel.removeFeedFolder(folder.uuid)
                    closeDeleteDialog()
                }) { Text("删除") }
            },
            dismissButton = {
                FolderActionButton(onClick = { closeDeleteDialog() }) { Text("取消") }
            }
        )
    }
}
