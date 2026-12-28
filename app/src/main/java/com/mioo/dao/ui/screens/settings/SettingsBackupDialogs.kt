package com.mioo.dao.ui.screens.settings


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.ui.designsystem.DaoActionButton
import com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog
import com.mioo.dao.ui.designsystem.DaoSuperDialogHost
import com.mioo.dao.ui.theme.LocalUiStyle


@Composable
internal fun BackupPickerDialog(
    pendingBackupSections: Set<String>,
    onSectionsChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
    onExport: () -> Unit
) {
    val sectionLabels = listOf(
        "cookies" to "发言饼干（含备注/鉴权/选中）",
        "history" to "浏览历史（含阅读位置）",
        "replyHistory" to "发言历史（含附图）",
        "newThreadHistory" to "发串历史（含附图）",
        "bookmarks" to "本地收藏",
        BackupRepository.SECTION_FLOOR_BOOKMARKS to "楼层收藏（含备注和摘录）",
        BackupRepository.SECTION_CLOUD_FOLDERS to "订阅（名称与订阅 ID）",
        "drafts" to "草稿箱",
        "settings" to "应用设置（主题/字体/开关等）",
        "blocks" to "屏蔽与板块（串/饼干/关键词/时间线筛选/置顶）"
    )
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialogHost(
            title = "选择备份内容",
            onDismiss = onDismiss
        ) { dismiss, dismissThen ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                sectionLabels.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSectionsChange(toggleSection(pendingBackupSections, key)) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = key in pendingBackupSections,
                            onCheckedChange = { onSectionsChange(toggleSection(pendingBackupSections, key)) }
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DaoActionButton(
                    text = "取消",
                    onClick = { dismissThen(onCancel) },
                    modifier = Modifier.weight(1f)
                )
                DaoActionButton(
                    text = "导出",
                    onClick = { dismissThen(onExport) },
                    primary = true,
                    enabled = pendingBackupSections.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        DaoAnimatedAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("选择备份内容") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    sectionLabels.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSectionsChange(toggleSection(pendingBackupSections, key)) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = key in pendingBackupSections,
                                onCheckedChange = { onSectionsChange(toggleSection(pendingBackupSections, key)) }
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = { dismiss ->
                Button(
                    onClick = { dismiss(onExport) },
                    enabled = pendingBackupSections.isNotEmpty()
                ) { Text("导出") }
            },
            dismissButton = { dismiss ->
                TextButton(onClick = { dismiss(onCancel) }) { Text("取消") }
            }
        )
    }

}

@Composable
internal fun BackupResultDialog(r: BackupRepository.ImportResult, onDismiss: () -> Unit) {
    val lines = buildList {
        if (r.legacyCookiesOnly) add("旧版饼干备份：已导入 ${r.cookies} 个饼干")
        else {
            if (r.cookies >= 0) add("发言饼干：${r.cookies} 个")
            if (r.history >= 0) add("浏览历史：${r.history} 条")
            if (r.replyHistory >= 0) add("发言历史：${r.replyHistory} 条")
            if (r.newThreadHistory >= 0) add("发串历史：${r.newThreadHistory} 条")
            if (r.bookmarks >= 0) add("本地收藏：${r.bookmarks} 条")
            if (r.floorBookmarks >= 0) add("楼层收藏：${r.floorBookmarks} 条")
            if (r.cloudFolders >= 0) add("订阅：${r.cloudFolders} 个")
            if (r.drafts >= 0) add("草稿箱：${r.drafts} 条")
            if (r.settings) add("应用设置：已恢复")
            if (r.blocks) add("屏蔽与板块：已恢复")
        }
    }
    val summary = lines.joinToString("\n")
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialogHost(
            title = "恢复完成",
            summary = summary,
            onDismiss = onDismiss
        ) { dismiss, _ ->
            Spacer(Modifier.height(6.dp))
            DaoActionButton(
                text = "好",
                onClick = dismiss,
                primary = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        DaoAnimatedAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("恢复完成") },
            text = { Text(summary) },
            confirmButton = { dismiss ->
                TextButton(onClick = { dismiss(null) }) { Text("好") }
            }
        )
    }
}


@Composable
internal fun PartialBackupResultDialog(failure: PartialBackupRestoreException, onDismiss: () -> Unit) {
    val completed = failure.completedSections.joinToString("、").ifEmpty { "无" }
    val message = "已完成：$completed\n中断于：${failure.interruptedSection}\n中断的部分可能已写入一部分数据，之后的部分未处理。请检查后再重试。"
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialogHost(
            title = "恢复未完成",
            summary = message,
            onDismiss = onDismiss
        ) { dismiss, _ ->
            Spacer(Modifier.height(6.dp))
            DaoActionButton(
                text = "好",
                onClick = dismiss,
                primary = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    } else {
        DaoAnimatedAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("恢复未完成") },
            text = { Text(message) },
            confirmButton = { dismiss ->
                TextButton(onClick = { dismiss(null) }) { Text("好") }
            }
        )
    }
}
