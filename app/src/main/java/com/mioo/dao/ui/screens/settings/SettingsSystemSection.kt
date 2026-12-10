package com.mioo.dao.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.CreatorReplyStyle
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.ui.screens.search.openAppDefaultLinksSettings
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.utils.UpdateChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsSystemSection(
    settings: UserSettings,
    updateChannel: UpdateChannel,
    predictiveBackEnabled: Boolean,
    scrollTouchGuardEnabled: Boolean,
    allowThirdParty: Boolean,
    hasShownComplianceDialog: Boolean,
    viewModel: SettingsViewModel,
    onOpenNetworkDiagnostics: () -> Unit,
    onOpenOpenSourceCredits: () -> Unit,
    gesturesModifier: Modifier = Modifier,
    networkModifier: Modifier = Modifier,
    backupModifier: Modifier = Modifier,
    offlineAnchorModifier: Modifier = Modifier,
    offlineHighlightModifier: Modifier = Modifier,
    openSourceModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showUpdateChannelDialog by remember { mutableStateOf(false) }
    var pendingBackupSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBackupPicker by remember { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<BackupRepository.ImportResult?>(null) }
    var partialImport by remember { mutableStateOf<PartialBackupRestoreException?>(null) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val sections = pendingBackupSections
        scope.launch {
            runCatching {
                val json = viewModel.buildBackup(sections)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                Toast.makeText(context, "备份已导出（${sections.size} 部分）", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "导出失败: ${it.message}", Toast.LENGTH_SHORT).show()
            }
            pendingBackupSections = emptySet()
        }
    }

    val importBackupFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IOException("无法打开备份文件")
                }
                importResult = viewModel.restoreBackup(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: PartialBackupRestoreException) {
                partialImport = e
            } catch (e: Exception) {
                Toast.makeText(context, "恢复失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsGroupCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("分享卡片显示喵岛水印", style = settingsItemStyle())
                    Text(
                        text = "在分享图底部附加喵岛标识与原串二维码",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.showShareCardBranding,
                    onCheckedChange = viewModel::setShowShareCardBranding
                )
            }
        }
        SettingsGroupCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("创作模式", style = settingsItemStyle())
                    Text(
                        text = "收起底部常驻回复栏，改用右下角悬浮按钮",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.enableCreatorMode,
                    onCheckedChange = viewModel::updateCreatorMode
                )
            }
            SettingsGroupDivider()
            val creatorSubOptionMotion = isReducedMotionEnabled()
            AnimatedContent(
                targetState = settings.enableCreatorMode,
                transitionSpec = {
                    val transform = if (creatorSubOptionMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(260, easing = FastOutSlowInEasing)) {
                                if (targetState) it / 6 else -it / 6
                            }) togetherWith
                            (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                slideOutVertically(tween(200, easing = FastOutSlowInEasing)) {
                                    if (targetState) -it / 6 else it / 6
                                })
                    }
                    transform using SizeTransform(clip = true) { _, _ ->
                        tween(if (creatorSubOptionMotion) 0 else 260, easing = FastOutSlowInEasing)
                    }
                },
                label = "creatorSubOption"
            ) { creatorEnabled ->
                if (creatorEnabled) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("悬浮按钮点击方式", style = settingsItemStyle())
                        Spacer(Modifier.height(4.dp))
                        AnimatedContent(
                            targetState = settings.creatorReplyStyle,
                            transitionSpec = {
                                val t = if (creatorSubOptionMotion) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                }
                                t using SizeTransform(clip = false)
                            },
                            label = "creatorReplyStyleDesc"
                        ) { style ->
                            Text(
                                text = when (style) {
                                    CreatorReplyStyle.FULLSCREEN ->
                                        "打开全屏写作台，支持标题、名称与快捷输入"
                                    CreatorReplyStyle.COMPACT_BAR ->
                                        "从底部呼出普通回复栏，点击空白处或返回即可收起"
                                },
                                style = settingsDescriptionStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.creatorReplyStyle == CreatorReplyStyle.FULLSCREEN,
                                onClick = { viewModel.updateCreatorReplyStyle(CreatorReplyStyle.FULLSCREEN) },
                                label = { Text("全屏编辑卡片") },
                                shape = CircleShape
                            )
                            FilterChip(
                                selected = settings.creatorReplyStyle == CreatorReplyStyle.COMPACT_BAR,
                                onClick = { viewModel.updateCreatorReplyStyle(CreatorReplyStyle.COMPACT_BAR) },
                                label = { Text("底部回复栏") },
                                shape = CircleShape
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("滑动时自动收起回复栏", style = settingsItemStyle())
                            Text(
                                text = "向下浏览时平滑隐藏底部回复栏，上滑、停稳或到达串尾时自动恢复",
                                style = settingsDescriptionStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.replyBarAutoHide,
                            onCheckedChange = viewModel::updateReplyBarAutoHide
                        )
                    }
                }
            }
        }
        Column(
            modifier = gesturesModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsGroupCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("预测性返回", style = settingsItemStyle())
                        Text(
                            text = "侧滑返回时跟手预览上一级页面",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = predictiveBackEnabled,
                        onCheckedChange = viewModel::setPredictiveBackEnabled
                    )
                }
            }
            SettingsGroupCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("滑动防误触", style = settingsItemStyle())
                        Text(
                            text = "提高起滑判定阈值，减少点击或斜滑时的误滑动",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = scrollTouchGuardEnabled,
                        onCheckedChange = viewModel::setScrollTouchGuardEnabled
                    )
                }
            }
        }
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(Modifier.fillMaxWidth().clickable { showUpdateChannelDialog = true }.padding(16.dp)) {
                Text("更新通道", style = settingsItemStyle())
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (updateChannel == UpdateChannel.STABLE) "正式版" else "测试版",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "网络、备份与缓存",
            style = settingsDescriptionStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsGroupCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { openAppDefaultLinksSettings(context) }
                    .padding(16.dp)
            ) {
                Text("默认打开", style = settingsItemStyle())
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "在系统设置中允许喵岛打开 X 岛链接",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("第三方服务", style = settingsItemStyle())
                    Text(
                        text = "允许检查更新、外部搜索、以图搜源及网络兼容的第三方 DNS",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = allowThirdParty,
                    enabled = hasShownComplianceDialog,
                    onCheckedChange = viewModel::updateThirdPartyServices
                )
            }
        }
        Column(
            modifier = networkModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsGroupCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("网络兼容模式", style = settingsItemStyle())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "发串、回复或加载串内容经常超时、连接重置时可尝试开启。使用加密解析改善连接，开启后对新连接生效。",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (allowThirdParty && settings.networkCompatibilityEnabled) "已开启" else "已关闭",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = allowThirdParty && settings.networkCompatibilityEnabled,
                            enabled = allowThirdParty,
                            onCheckedChange = { viewModel.updateNetworkCompatibility(it) }
                        )
                    }
                }
            }
            SettingsGroupCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenNetworkDiagnostics
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsHeaderIcon(Icons.Default.NetworkCheck, contentDescription = "X 岛通信诊断")
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("X 岛通信诊断", style = settingsItemStyle())
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "检测 API、图床、网页域名连通性、阻塞环节与延迟",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            SettingsGroupCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("断网与报错 Fumo 彩蛋", style = settingsItemStyle())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "加载失败或断网时在报错卡片中直接展开对应状态的 Fumo 图片（也可随时在重试栏右上角菜单中收起或关闭）",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.updateErrorFumoEasterEggEnabled(!settings.errorFumoEasterEggEnabled)
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (settings.errorFumoEasterEggEnabled) "已开启" else "已关闭",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = settings.errorFumoEasterEggEnabled,
                            onCheckedChange = { viewModel.updateErrorFumoEasterEggEnabled(it) }
                        )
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
                    SettingsHeaderIcon(Icons.Default.CloudOff, contentDescription = "省流量模式")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "省流量模式",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "开启后串内与列表附图不再自动加载，仅显示占位，点击单张加载；点开大图不受影响",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateDataSaverEnabled(!settings.dataSaverEnabled)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.dataSaverEnabled) "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = settings.dataSaverEnabled,
                        onCheckedChange = { viewModel.updateDataSaverEnabled(it) }
                    )
                }
            }
        }
        SettingsGroupCard(
            modifier = backupModifier,
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Backup, contentDescription = "备份与恢复")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "备份与恢复",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "自选内容导出为一个 JSON 文件，可在此设备或另一台设备恢复；旧版纯饼干备份文件也可恢复",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        pendingBackupSections = BackupRepository.ALL_SECTIONS.toSet()
                        showBackupPicker = true
                    }) { Text("备份") }
                    OutlinedButton(onClick = {
                        importBackupFileLauncher.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream")
                        )
                    }) { Text("恢复") }
                }
            }
        }
        Column(
            modifier = offlineAnchorModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OfflineSettingsGroup(
                settings = settings,
                viewModel = viewModel,
                cardModifier = offlineHighlightModifier
            )
        }
        SettingsGroupCard(
            modifier = openSourceModifier,
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenOpenSourceCredits
                    )
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsHeaderIcon(Icons.Default.Info, contentDescription = "开源致谢")
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("开源致谢", style = settingsItemStyle())
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "查看 HTTP Fumos 及核心开源库致谢与协议（共 ${OPEN_SOURCE_CREDITS.size} 项）",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }

    if (showUpdateChannelDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateChannelDialog = false },
            shape = MaterialTheme.shapes.large,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "更新通道",
                    fontSize = readingTextStyle(17.5f, 20f).fontSize,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column {
                    UpdateChannel.values().forEach { channel ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setUpdateChannel(channel) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = updateChannel == channel,
                                onClick = { viewModel.setUpdateChannel(channel) }
                            )
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(if (channel == UpdateChannel.STABLE) "正式版" else "测试版")
                                Text(
                                    text = if (channel == UpdateChannel.STABLE) {
                                        "稳定版本，适合日常使用"
                                    } else {
                                        "抢先体验新功能，可能存在未知问题"
                                    },
                                    fontSize = readingTextStyle(12f, 20f).fontSize,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (updateChannel == UpdateChannel.BETA) {
                        Text(
                            text = "切回正式版后，将在下个更高版本正式版发布时覆盖升级",
                            fontSize = readingTextStyle(12f, 20f).fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUpdateChannelDialog = false }) { Text("完成") }
            }
        )
    }

    if (showBackupPicker) {
        BackupPickerDialog(
            pendingBackupSections = pendingBackupSections,
            onSectionsChange = { pendingBackupSections = it },
            onDismiss = { showBackupPicker = false },
            onCancel = {
                showBackupPicker = false
                pendingBackupSections = emptySet()
            },
            onExport = {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                backupExportLauncher.launch("mioo-backup-$stamp.json")
            }
        )
    }

    importResult?.let { BackupResultDialog(it) { importResult = null } }
    partialImport?.let { PartialBackupResultDialog(it) { partialImport = null } }
}
