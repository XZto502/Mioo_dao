package com.mioo.dao.ui.screens.settings

import android.graphics.Typeface
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.local.CustomKaomoji
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.ThreadTopBarSubtitleMode
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.ui.components.CustomKaomojiDialog
import com.mioo.dao.ui.designsystem.DaoActionButton
import com.mioo.dao.ui.designsystem.DaoChoicePill
import com.mioo.dao.ui.designsystem.DaoSlider
import com.mioo.dao.ui.designsystem.DaoSmallTitle
import com.mioo.dao.ui.designsystem.DaoSwitch
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.readingBodyStyle
import top.yukonga.miuix.kmp.extra.SuperDropdown
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.utils.FontStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val ForumPreviewLineOptions = listOf(5, 8, 10, 15)
private val ForumPreviewLineLabels = listOf("5 行", "8 行", "10 行", "15 行")
private val ThreadSubtitleModeOptions = listOf(
    ThreadTopBarSubtitleMode.FORUM_NAME,
    ThreadTopBarSubtitleMode.PAGE_NUMBER
)
private val ThreadSubtitleModeLabels = listOf("所属板块", "当前页数")

internal fun LazyListScope.settingsCreationKaomojiItem(
    onShowKaomojiManager: () -> Unit,
    onConfirmResetQuickInputs: () -> Unit,
    kaomojiModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "creation_kaomoji", contentType = "creation_kaomoji") {
        val context = LocalContext.current
        val kaomojiStore = remember(context) { SettingsDataStore.getInstance(context) }
        val customKaomoji by kaomojiStore.customKaomojiFlow.collectAsState(initial = emptyList())
        SettingsGroupCard(Modifier.fillMaxWidth().then(kaomojiModifierProvider())) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.CUSTOM_KAOMOJI, true))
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
                    FilledTonalButton(onClick = onShowKaomojiManager) { Text("管理") }
                }
                SettingsGroupDivider(hasLeadingIcon = false)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.QUICK_INPUTS, true))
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
                    TextButton(onClick = onConfirmResetQuickInputs) { Text("恢复默认") }
                }
            }
        }
    }
}

internal fun LazyListScope.settingsReadingItems(
    settingsProvider: () -> UserSettings,
    forumPreviewLinesProvider: () -> Int,
    threadTopBarSubtitleModeProvider: () -> ThreadTopBarSubtitleMode,
    viewModel: SettingsViewModel,
    onImportFontClick: () -> Unit,
    readingModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "reading_main", contentType = "reading_main") {
        val context = LocalContext.current
        val settings = settingsProvider()
        val forumPreviewLines = forumPreviewLinesProvider()
        val isMiuix = LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
        if (isMiuix) {
            val previewIdx = ForumPreviewLineOptions.indexOf(forumPreviewLines).takeIf { it >= 0 } ?: 2
            val fonts by viewModel.fontsState.collectAsState()
            LaunchedEffect(Unit) { viewModel.refreshFonts(context) }
            val fontOptions = remember(fonts) { listOf("" to "默认（系统）") + fonts.map { it to it } }
            val fontOptionLabels = remember(fontOptions) { fontOptions.map { it.second } }
            val currentFont = settings.chineseFont.ifBlank { settings.englishFont }
            val fontIdx = fontOptions.indexOfFirst { it.first == currentFont }.coerceAtLeast(0)

            Column(
                modifier = Modifier.fillMaxWidth().then(readingModifierProvider()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DaoSmallTitle("列表预览")
                    SettingsGroupCard(Modifier.fillMaxWidth()) {
                        SuperDropdown(
                            title = "板块列表预览行数",
                            items = ForumPreviewLineLabels,
                            selectedIndex = previewIdx,
                            modifier = Modifier.then(optionHighlight(SettingsOptionIds.FORUM_PREVIEW_LINES, true)),
                            onSelectedIndexChange = { idx -> viewModel.updateForumPreviewLines(ForumPreviewLineOptions[idx]) }
                        )
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    DaoSmallTitle("排版与字号")
                    var fontSizeDraft by remember(settings.fontSizeScale) {
                        mutableFloatStateOf(settings.fontSizeScale)
                    }
                    var lineHeightDraft by remember(settings.lineHeightScale) {
                        mutableFloatStateOf(settings.lineHeightScale)
                    }
                    SettingsGroupCard(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(optionHighlight(SettingsOptionIds.FONT_SIZE, true))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SettingsHeaderIcon(Icons.Default.FormatSize, contentDescription = "字体大小")
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(text = "字体大小", style = settingsItemStyle())
                                }
                                Text(
                                    text = "${(fontSizeDraft * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MiuixTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            DaoSlider(
                                value = fontSizeDraft,
                                onValueChange = { fontSizeDraft = it },
                                onValueChangeFinished = { viewModel.updateFontSize(fontSizeDraft) },
                                valueRange = 0.8f..1.5f
                            )
                            val basePreview = MaterialTheme.typography.bodyMedium
                            val fontRatio = fontSizeDraft / settings.fontSizeScale.coerceAtLeast(0.1f)
                            Text(
                                text = "预览文字：欢迎来到喵岛！",
                                style = basePreview.copy(
                                    fontSize = basePreview.fontSize * fontRatio,
                                    lineHeight = if (basePreview.lineHeight != TextUnit.Unspecified) {
                                        basePreview.lineHeight * fontRatio
                                    } else {
                                        basePreview.lineHeight
                                    }
                                )
                            )
                        }
                        SettingsGroupDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(optionHighlight(SettingsOptionIds.LINE_HEIGHT, true))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SettingsHeaderIcon(Icons.Default.FormatLineSpacing, contentDescription = "行间距")
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(text = "行间距", style = settingsItemStyle())
                                }
                                Text(
                                    text = "${(lineHeightDraft * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MiuixTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            DaoSlider(
                                value = lineHeightDraft,
                                onValueChange = { lineHeightDraft = it },
                                onValueChangeFinished = { viewModel.updateLineHeight(lineHeightDraft) },
                                valueRange = 0.8f..2.0f
                            )
                            val baseReading = readingBodyStyle()
                            val sizeRatio = fontSizeDraft / settings.fontSizeScale.coerceAtLeast(0.1f)
                            val lineRatio = (fontSizeDraft * lineHeightDraft) /
                                (settings.fontSizeScale * settings.lineHeightScale).coerceAtLeast(0.1f)
                            Text(
                                text = "预览文字：欢迎来到喵岛！\n行间距越大，正文越舒展，阅读长串更轻松。",
                                style = baseReading.copy(
                                    fontSize = baseReading.fontSize * sizeRatio,
                                    lineHeight = if (baseReading.lineHeight != TextUnit.Unspecified) {
                                        baseReading.lineHeight * lineRatio
                                    } else {
                                        baseReading.lineHeight
                                    }
                                )
                            )
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    DaoSmallTitle("全局字体")
                    SettingsGroupCard(Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.CUSTOM_FONT, true))) {
                        SuperDropdown(
                            title = "全局字体",
                            summary = "支持 ttf / otf / ttc 字体文件",
                            items = fontOptionLabels,
                            selectedIndex = fontIdx,
                            onSelectedIndexChange = { idx -> viewModel.updateGlobalFont(fontOptions[idx].first) }
                        )
                        SettingsGroupDivider(hasLeadingIcon = false)
                        val fontListReducedMotion = isReducedMotionEnabled()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(if (fontListReducedMotion) snap() else MiooMotion.softSpring())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DaoActionButton(
                                text = "导入字体文件",
                                onClick = onImportFontClick,
                                modifier = Modifier.fillMaxWidth()
                            )
                            fonts.forEach { name ->
                                val preview by produceState<FontFamily?>(initialValue = null, key1 = name) {
                                    value = withContext(Dispatchers.IO) {
                                        runCatching { FontFamily(Typeface.createFromFile(File(FontStore.dir(context), name))) }.getOrNull()
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "预览 Aa喵岛 $name",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = preview,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(onClick = { viewModel.deleteFont(context, name) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "删除字体", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    DaoSmallTitle("阅读增强")
                    SettingsGroupCard(Modifier.fillMaxWidth()) {
                        SuperSwitch(
                            title = "引用自动显示",
                            summary = "正文内直接展开 >>No.xxx 预览卡片",
                            checked = settings.quoteAutoDisplayEnabled,
                            onCheckedChange = { viewModel.updateQuoteAutoDisplay(it) },
                            modifier = Modifier.then(optionHighlight(SettingsOptionIds.QUOTE_AUTO_DISPLAY, true))
                        )
                    }
                }
            }
        } else {
        SettingsGroupCard(Modifier.fillMaxWidth()) {
            Column(modifier = readingModifierProvider()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.FORUM_PREVIEW_LINES, true))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text("板块列表预览行数", style = settingsItemStyle())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForumPreviewLineOptions.forEachIndexed { idx, lines ->
                            DaoChoicePill(
                                selected = forumPreviewLines == lines,
                                onClick = { viewModel.updateForumPreviewLines(lines) },
                                label = ForumPreviewLineLabels[idx]
                            )
                        }
                    }
                }
                val fontSizeDraftState = remember(settings.fontSizeScale) {
                    mutableFloatStateOf(settings.fontSizeScale)
                }
                val lineHeightDraftState = remember(settings.lineHeightScale) {
                    mutableFloatStateOf(settings.lineHeightScale)
                }
                var fontSizeDraft by fontSizeDraftState
                var lineHeightDraft by lineHeightDraftState
                SettingsGroupDivider(hasLeadingIcon = false)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.FONT_SIZE, true))
                        .padding(16.dp)
                ) {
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
                                text = "${(fontSizeDraft * 100).roundToInt()}%",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = "最大", style = MaterialTheme.typography.bodySmall)
                        }
                        DaoSlider(
                            value = fontSizeDraft,
                            onValueChange = { fontSizeDraft = it },
                            onValueChangeFinished = { viewModel.updateFontSize(fontSizeDraft) },
                            valueRange = 0.8f..1.5f
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val basePreview = MaterialTheme.typography.bodyMedium
                        val fontRatio = fontSizeDraft / settings.fontSizeScale.coerceAtLeast(0.1f)
                        Text(
                            text = "预览文字：欢迎来到喵岛！",
                            style = basePreview.copy(
                                fontSize = basePreview.fontSize * fontRatio,
                                lineHeight = if (basePreview.lineHeight != TextUnit.Unspecified) {
                                    basePreview.lineHeight * fontRatio
                                } else {
                                    basePreview.lineHeight
                                }
                            )
                        )
                }
                SettingsGroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.LINE_HEIGHT, true))
                        .padding(16.dp)
                ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsHeaderIcon(Icons.Default.FormatLineSpacing, contentDescription = "行间距")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "行间距", style = settingsItemStyle())
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "滑动调整串与回复正文的行间距，与字体大小独立生效，不影响其他界面排版。",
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
                                text = "${(lineHeightDraft * 100).roundToInt()}%",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = "最大", style = MaterialTheme.typography.bodySmall)
                        }
                        DaoSlider(
                            value = lineHeightDraft,
                            onValueChange = { lineHeightDraft = it },
                            onValueChangeFinished = { viewModel.updateLineHeight(lineHeightDraft) },
                            valueRange = 0.8f..2.0f
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val baseReading = readingBodyStyle()
                        val sizeRatio = fontSizeDraft / settings.fontSizeScale.coerceAtLeast(0.1f)
                        val lineRatio = (fontSizeDraft * lineHeightDraft) /
                            (settings.fontSizeScale * settings.lineHeightScale).coerceAtLeast(0.1f)
                        Text(
                            text = "预览文字：欢迎来到喵岛！\n行间距越大，正文越舒展，阅读长串更轻松。",
                            style = baseReading.copy(
                                fontSize = baseReading.fontSize * sizeRatio,
                                lineHeight = if (baseReading.lineHeight != TextUnit.Unspecified) {
                                    baseReading.lineHeight * lineRatio
                                } else {
                                    baseReading.lineHeight
                                }
                            )
                        )
                }
                SettingsGroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.CUSTOM_FONT, true))
                        .padding(16.dp)
                ) {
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

                        OutlinedButton(onClick = onImportFontClick) { Text("导入字体文件") }

                        val fonts by viewModel.fontsState.collectAsState()
                        LaunchedEffect(Unit) { viewModel.refreshFonts(context) }
                        val fontReducedMotion = isReducedMotionEnabled()

                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(if (fontReducedMotion) snap() else MiooMotion.softSpring())
                        ) {
                        if (fonts.isEmpty()) {
                            Text(
                                text = "尚未导入字体，点上方按钮从文件管理器/网盘选择字体文件",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        fonts.forEach { name ->
                            val preview by produceState<FontFamily?>(initialValue = null, key1 = name) {
                                value = withContext(Dispatchers.IO) {
                                    runCatching {
                                        FontFamily(Typeface.createFromFile(File(FontStore.dir(context), name)))
                                    }.getOrNull()
                                }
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
                        val fontOptions = remember(fonts) { listOf("" to "默认（系统）") + fonts.map { it to it } }
                        fontOptions.forEach { (value, label) ->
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
                SettingsGroupDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.QUOTE_AUTO_DISPLAY, true))
                        .padding(16.dp)
                ) {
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
                            DaoSwitch(
                                checked = settings.quoteAutoDisplayEnabled,
                                onCheckedChange = { viewModel.updateQuoteAutoDisplay(it) }
                            )
                        }
                }
            }
        }
        }
    }
    item(key = "reading_dice", contentType = "switch_card") {
        val settings = settingsProvider()
        val isMiuix = LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.DICE_BADGES, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            if (isMiuix) {
                SuperSwitch(
                    title = "骰点高亮（跑团/安科）",
                    summary = "串正文里的骰子出目显示为统一颜色的高亮胶囊",
                    checked = settings.diceBadgesEnabled,
                    onCheckedChange = { viewModel.updateDiceBadgesEnabled(it) }
                )
            } else {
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
                    DaoSwitch(
                        checked = settings.diceBadgesEnabled,
                        onCheckedChange = { viewModel.updateDiceBadgesEnabled(it) }
                    )
                }
            }
            }
        }
    }
    item(key = "reading_free_copy", contentType = "switch_card") {
        val settings = settingsProvider()
        val isMiuix = LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.INLINE_FREE_COPY, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            if (isMiuix) {
                SuperSwitch(
                    title = "界面自由复制",
                    summary = "长按「复制文本」后直接在当前页面跨卡片拖选文字",
                    checked = settings.inlineFreeCopyEnabled,
                    onCheckedChange = { viewModel.updateInlineFreeCopyEnabled(it) }
                )
            } else {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.ContentCopy, contentDescription = "界面自由复制")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "界面自由复制",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "开启后，长按卡片点击「复制文本」将直接在当前界面进入自由复制模式，可跨卡片拖选文字且不触发菜单；完成复制或使用返回手势即可退出。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateInlineFreeCopyEnabled(!settings.inlineFreeCopyEnabled)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.inlineFreeCopyEnabled) "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    DaoSwitch(
                        checked = settings.inlineFreeCopyEnabled,
                        onCheckedChange = { viewModel.updateInlineFreeCopyEnabled(it) }
                    )
                }
            }
            }
        }
    }
    item(key = "reading_thread_top_bar_subtitle", contentType = "choice_card") {
        val subtitleMode = threadTopBarSubtitleModeProvider()
        val isMiuix = LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
        if (isMiuix) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DaoSmallTitle("详情页顶栏")
                SettingsGroupCard(
                    modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE, false)),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    SuperDropdown(
                        title = "顶栏副标题显示",
                        summary = "标题下方显示所属板块还是当前页数",
                        items = ThreadSubtitleModeLabels,
                        selectedIndex = ThreadSubtitleModeOptions.indexOf(subtitleMode).coerceAtLeast(0),
                        onSelectedIndexChange = { idx -> viewModel.updateThreadTopBarSubtitleMode(ThreadSubtitleModeOptions[idx]) }
                    )
                }
            }
        } else {
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THREAD_TOP_BAR_SUBTITLE, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "详情页顶栏副标题",
                    style = settingsItemStyle()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "选择串详情页顶栏标题下方显示所属板块还是当前页数。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThreadSubtitleModeOptions.forEachIndexed { idx, mode ->
                        DaoChoicePill(
                            selected = subtitleMode == mode,
                            onClick = { viewModel.updateThreadTopBarSubtitleMode(mode) },
                            label = ThreadSubtitleModeLabels[idx]
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
internal fun SettingsReadingDialogs(
    showKaomojiManager: Boolean,
    confirmResetQuickInputs: Boolean,
    editingKaomoji: CustomKaomoji?,
    onDismissKaomojiManager: () -> Unit,
    onDismissResetQuickInputs: () -> Unit,
    onEditKaomoji: (CustomKaomoji?) -> Unit
) {
    val context = LocalContext.current
    val kaomojiStore = remember(context) { SettingsDataStore.getInstance(context) }
    val customKaomoji by kaomojiStore.customKaomojiFlow.collectAsState(initial = emptyList())
    val kaomojiScope = rememberCoroutineScope()

    if (confirmResetQuickInputs) {
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "恢复默认快捷输入",
            message = "恢复后，自定义的快捷输入项将被移除。",
            confirmText = "恢复默认",
            destructive = true,
            onDismiss = onDismissResetQuickInputs,
            onConfirm = {
                kaomojiScope.launch { kaomojiStore.resetQuickInputs() }
            }
        )
    }
    if (showKaomojiManager) {
        if (LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
            com.mioo.dao.ui.designsystem.DaoSuperDialogHost(
                title = "自定义颜文字",
                onDismiss = onDismissKaomojiManager
            ) { dismiss, _ ->
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    item {
                        DaoActionButton(
                            text = "添加",
                            onClick = {
                                onEditKaomoji(CustomKaomoji(UUID.randomUUID().toString(), ""))
                            },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                    }
                    items(customKaomoji.size) { index ->
                        val item = customKaomoji[index]
                        TextButton(
                            onClick = { onEditKaomoji(item) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(item.alias.trim().ifEmpty { item.text }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                DaoActionButton(
                    text = "完成",
                    onClick = dismiss,
                    primary = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog(
                onDismissRequest = onDismissKaomojiManager,
                title = { Text("自定义颜文字") },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        item {
                            TextButton(onClick = {
                                onEditKaomoji(CustomKaomoji(UUID.randomUUID().toString(), ""))
                            }) { Text("添加") }
                        }
                        items(customKaomoji.size) { index ->
                            val item = customKaomoji[index]
                            TextButton(onClick = { onEditKaomoji(item) }) {
                                Text(item.alias.trim().ifEmpty { item.text }, maxLines = 1)
                            }
                        }
                    }
                },
                confirmButton = { dismiss ->
                    TextButton(onClick = { dismiss(null) }) { Text("完成") }
                }
            )
        }
    }
    editingKaomoji?.let { item ->
        CustomKaomojiDialog(
            item,
            onDismiss = { onEditKaomoji(null) },
            onSave = { saved ->
                kaomojiScope.launch { kaomojiStore.updateCustomKaomoji(saved) }
                onEditKaomoji(null)
            },
            onDelete = { deleted ->
                kaomojiScope.launch { kaomojiStore.updateCustomKaomoji(deleted, delete = true) }
                onEditKaomoji(null)
            }
        )
    }
}
