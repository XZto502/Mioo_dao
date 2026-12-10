package com.mioo.dao.ui.screens.settings

import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.local.CustomKaomoji
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.ui.components.CustomKaomojiDialog
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.utils.FontStore
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@Composable
internal fun SettingsReadingSection(
    settings: UserSettings,
    forumPreviewLines: Int,
    viewModel: SettingsViewModel,
    kaomojiModifier: Modifier = Modifier,
    readingModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val kaomojiStore = remember(context) { SettingsDataStore.getInstance(context) }
    val customKaomoji by kaomojiStore.customKaomojiFlow.collectAsState(initial = emptyList())
    val kaomojiScope = rememberCoroutineScope()
    var showKaomojiManager by remember { mutableStateOf(false) }
    var confirmResetQuickInputs by remember { mutableStateOf(false) }
    var editingKaomoji by remember { mutableStateOf<CustomKaomoji?>(null) }

    val importFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = viewModel.importFont(context, uri)
        Toast.makeText(
            context,
            if (ok) "字体已导入" else "字体导入失败，请换一个文件重试",
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "阅读与排版",
            style = settingsDescriptionStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsGroupCard(Modifier.fillMaxWidth()) {
            Column(modifier = kaomojiModifier) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("自定义颜文字", style = settingsItemStyle())
                        Text(
                            text = "已添加 ${customKaomoji.size} 个",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(onClick = { showKaomojiManager = true }) { Text("管理") }
                }
                SettingsGroupDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("创作快捷输入", style = settingsItemStyle())
                        Text(
                            text = "长按编辑器底部快捷项可编辑",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { confirmResetQuickInputs = true }) { Text("恢复默认") }
                }
            }
            SettingsGroupDivider()
            Column(modifier = readingModifier) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("板块列表预览行数", style = settingsItemStyle())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 8, 10, 15).forEach { lines ->
                            FilterChip(
                                selected = forumPreviewLines == lines,
                                onClick = { viewModel.updateForumPreviewLines(lines) },
                                label = { Text("${lines} 行") },
                                shape = CircleShape
                            )
                        }
                    }
                }
                SettingsGroupDivider()
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsHeaderIcon(Icons.Default.FormatSize, contentDescription = "字体大小")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "字体大小", style = settingsItemStyle())
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "滑动缩放以调整串与回复的正文字号大小。",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "最小", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${(settings.fontSizeScale * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = "最大", style = MaterialTheme.typography.bodySmall)
                        }
                        Slider(
                            value = settings.fontSizeScale,
                            onValueChange = { viewModel.updateFontSize(it) },
                            valueRange = 0.8f..1.5f,
                            steps = 6
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "预览文字：欢迎来到喵岛！",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                SettingsGroupDivider()
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsHeaderIcon(Icons.Default.FormatLineSpacing, contentDescription = "行间距")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "行间距", style = settingsItemStyle())
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "滑动调整行与行之间的距离，与字体大小独立生效，全应用即时应用。",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "最小", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${(settings.lineHeightScale * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = "最大", style = MaterialTheme.typography.bodySmall)
                        }
                        Slider(
                            value = settings.lineHeightScale,
                            onValueChange = { viewModel.updateLineHeight(it) },
                            valueRange = 0.8f..2.0f,
                            steps = 11
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "预览文字：欢迎来到喵岛！\n行间距越大，正文越舒展，阅读长串更轻松。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                SettingsGroupDivider()
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsHeaderIcon(Icons.Default.FontDownload, contentDescription = "自定义字体")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "自定义字体", style = settingsItemStyle())
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "导入手机存储中的 ttf、otf 或 ttc 字体文件，选择后应用于全局文字。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(onClick = {
                            importFontLauncher.launch(
                                arrayOf("font/ttf", "font/otf", "font/ttc", "application/octet-stream", "*/*")
                            )
                        }) { Text("导入字体文件") }

                        val fonts by viewModel.fontsState.collectAsState()
                        LaunchedEffect(Unit) { viewModel.refreshFonts(context) }

                        Spacer(modifier = Modifier.height(8.dp))
                        if (fonts.isEmpty()) {
                            Text(
                                text = "尚未导入字体，点上方按钮从文件管理器/网盘选择字体文件",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        fonts.forEach { name ->
                            val preview = remember(name) {
                                runCatching {
                                    FontFamily(Typeface.createFromFile(File(FontStore.dir(context), name)))
                                }.getOrNull()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "预览 Aa喵岛 $name",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = preview,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { viewModel.deleteFont(context, name) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "删除字体",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "全局字体",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        (listOf("" to "默认（系统）") + fonts.map { it to it }).forEach { (value, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.updateGlobalFont(value) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.chineseFont.ifBlank { settings.englishFont } == value,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                SettingsGroupDivider()
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsHeaderIcon(Icons.Default.FormatQuote, contentDescription = "引用自动显示")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "引用自动显示",
                                style = settingsItemStyle()
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "开启后，回复中的 >>No.xxx 引用以预览卡片形式显示在正文中，点击可弹窗查看详情；关闭后仅保留引用链接，点击弹出浮层查看所引用的内容",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateQuoteAutoDisplay(!settings.quoteAutoDisplayEnabled)
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (settings.quoteAutoDisplayEnabled) "已开启" else "已关闭",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = settings.quoteAutoDisplayEnabled,
                                onCheckedChange = { viewModel.updateQuoteAutoDisplay(it) }
                            )
                        }
                    }
                }
            }
        }
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Casino, contentDescription = "骰点高亮")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "骰点高亮（跑团/安科）",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "开启后串正文里的骰子出目将显示为统一颜色的高亮胶囊。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateDiceBadgesEnabled(!settings.diceBadgesEnabled)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.diceBadgesEnabled) "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = settings.diceBadgesEnabled,
                        onCheckedChange = { viewModel.updateDiceBadgesEnabled(it) }
                    )
                }
            }
        }
    }

    if (confirmResetQuickInputs) {
        AlertDialog(
            onDismissRequest = { confirmResetQuickInputs = false },
            title = { Text("恢复默认快捷输入") },
            text = { Text("恢复后，自定义的快捷输入项将被移除。") },
            dismissButton = {
                TextButton(onClick = { confirmResetQuickInputs = false }) { Text("取消") }
            },
            confirmButton = {
                TextButton(onClick = {
                    kaomojiScope.launch { kaomojiStore.resetQuickInputs() }
                    confirmResetQuickInputs = false
                }) { Text("恢复默认") }
            }
        )
    }
    if (showKaomojiManager) {
        AlertDialog(
            onDismissRequest = { showKaomojiManager = false },
            title = { Text("自定义颜文字") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    item {
                        TextButton(onClick = {
                            editingKaomoji = CustomKaomoji(UUID.randomUUID().toString(), "")
                        }) { Text("添加") }
                    }
                    items(customKaomoji.size) { index ->
                        val item = customKaomoji[index]
                        TextButton(onClick = { editingKaomoji = item }) {
                            Text(item.alias.trim().ifEmpty { item.text }, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showKaomojiManager = false }) { Text("完成") }
            }
        )
    }
    editingKaomoji?.let { item ->
        CustomKaomojiDialog(
            item,
            onDismiss = { editingKaomoji = null },
            onSave = { saved ->
                kaomojiScope.launch { kaomojiStore.updateCustomKaomoji(saved) }
                editingKaomoji = null
            },
            onDelete = { deleted ->
                kaomojiScope.launch { kaomojiStore.updateCustomKaomoji(deleted, delete = true) }
                editingKaomoji = null
            }
        )
    }
}
