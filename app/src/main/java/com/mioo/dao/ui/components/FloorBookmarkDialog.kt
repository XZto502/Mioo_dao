package com.mioo.dao.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.data.model.UiStyle

@Composable
fun FloorBookmarkDialog(
    bookmark: FloorBookmarkEntity,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember(bookmark.threadId, bookmark.postId) { mutableStateOf(bookmark.note) }
    var confirmingRemove by remember(bookmark.threadId, bookmark.postId) { mutableStateOf(false) }
    val title = "编辑楼层收藏 · No.${bookmark.postId}"
    val body: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (confirmingRemove) {
                Text("确定取消收藏这一楼吗？保存的备注也会删除。")
            } else {
                Text(bookmark.threadTitle.ifBlank { "No.${bookmark.threadId}" }, style = MaterialTheme.typography.titleSmall)
                Text(bookmark.excerpt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注") },
                    placeholder = { Text("写下这楼的备注") },
                    minLines = 3,
                    maxLines = 6
                )
            }
        }
    }
    val dismiss: @Composable (((() -> Unit)?) -> Unit) -> Unit = { closeWith ->
        if (confirmingRemove) {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = { closeWith(null) }) { Text("返回") }
                TextButton(onClick = { closeWith(onRemove) }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            }
        } else {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = { confirmingRemove = true }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { closeWith(null) }) { Text("取消") }
            }
        }
    }
    val confirm: @Composable (((() -> Unit)?) -> Unit) -> Unit = { closeWith ->
        if (!confirmingRemove) TextButton(onClick = { closeWith { onSave(note.trim()) } }) { Text("保存") }
    }
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoAnimatedAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (confirmingRemove) "取消楼层收藏" else title) },
            text = body,
            dismissButton = dismiss,
            confirmButton = confirm
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (confirmingRemove) "取消楼层收藏" else title) },
            text = body,
            dismissButton = { dismiss { action -> action?.invoke() ?: onDismiss() } },
            confirmButton = { confirm { action -> action?.invoke() } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}
