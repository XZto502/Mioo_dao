package com.mioo.dao.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.CreatorReplyStyle
import com.mioo.dao.data.model.SwipeBackDirection
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.ui.screens.search.openAppDefaultLinksSettings
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.utils.UpdateChannel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun LazyListScope.settingsShareWatermarkItem(
    settingsProvider: () -> UserSettings,
    viewModel: SettingsViewModel,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_watermark", contentType = "switch_card") {
        val settings = settingsProvider()
        SettingsGroupCard(Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.SHARE_WATERMARK, false))) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("分享卡片显示喵岛水印", style = settingsItemStyle())
                    Text(
                        text = "在分享图底部附加喵岛标识与原串二维码",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = settings.showShareCardBranding,
                    onCheckedChange = viewModel::setShowShareCardBranding
                )
            }
        }
    }
}

internal fun LazyListScope.settingsCreatorModeItem(
    settingsProvider: () -> UserSettings,
    viewModel: SettingsViewModel,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_creator", contentType = "system_creator") {
        val settings = settingsProvider()
        SettingsGroupCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(optionHighlight(SettingsOptionIds.CREATOR_MODE, true))
                    .padding(16.dp),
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
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = settings.enableCreatorMode,
                    onCheckedChange = viewModel::updateCreatorMode
                )
            }
            SettingsGroupDivider()
            val creatorSubOptionMotion = isReducedMotionEnabled()
            AnimatedContent(
                modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.CREATOR_SUB_OPTION, true)),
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
                            com.mioo.dao.ui.designsystem.DaoChoicePill(
                                selected = settings.creatorReplyStyle == CreatorReplyStyle.FULLSCREEN,
                                onClick = { viewModel.updateCreatorReplyStyle(CreatorReplyStyle.FULLSCREEN) },
                                label = "全屏编辑卡片"
                            )
                            com.mioo.dao.ui.designsystem.DaoChoicePill(
                                selected = settings.creatorReplyStyle == CreatorReplyStyle.COMPACT_BAR,
                                onClick = { viewModel.updateCreatorReplyStyle(CreatorReplyStyle.COMPACT_BAR) },
                                label = "底部回复栏"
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
                        com.mioo.dao.ui.designsystem.DaoSwitch(
                            checked = settings.replyBarAutoHide,
                            onCheckedChange = viewModel::updateReplyBarAutoHide
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.settingsSystemCoreItems(
    updateChannelProvider: () -> UpdateChannel,
    swipeBackEnabledProvider: () -> Boolean,
    swipeBackDirectionProvider: () -> SwipeBackDirection,
    predictiveBackEnabledProvider: () -> Boolean,
    scrollTouchGuardEnabledProvider: () -> Boolean,
    viewModel: SettingsViewModel,
    onOpenUpdateChannelDialog: () -> Unit,
    gesturesModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_swipe_back", contentType = "system_swipe_back") {
        val swipeBackEnabled = swipeBackEnabledProvider()
        val swipeBackDirection = swipeBackDirectionProvider()
        val reducedMotion = isReducedMotionEnabled()
        SettingsGroupCard(
            Modifier
                .fillMaxWidth()
                .then(optionHighlight(SettingsOptionIds.SWIPE_BACK, false))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("手势返回", style = settingsItemStyle())
                    val swipeDesc = if (!swipeBackEnabled) {
                        "关闭后仅使用系统返回或顶部返回按钮"
                    } else when (swipeBackDirection) {
                        SwipeBackDirection.RIGHT -> "在页面内向右滑动，松手后返回上一页"
                        SwipeBackDirection.LEFT -> "在页面内向左滑动，松手后返回上一页"
                        SwipeBackDirection.BOTH -> "在页面内向左或向右滑动，松手后均可返回上一页"
                    }
                    AnimatedContent(
                        targetState = swipeDesc,
                        transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                        label = "swipeBackDesc"
                    ) { text ->
                        Text(
                            text = text,
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = swipeBackEnabled,
                    onCheckedChange = viewModel::setSwipeBackEnabled
                )
            }
            AnimatedVisibility(
                visible = swipeBackEnabled,
                enter = if (reducedMotion) {
                    fadeIn(tween(0))
                } else {
                    expandVertically(MiooMotion.tweenOut(MiooMotion.DurationSmall)) +
                        fadeIn(MiooMotion.tweenOut(MiooMotion.DurationSmall))
                },
                exit = if (reducedMotion) {
                    fadeOut(tween(0))
                } else {
                    shrinkVertically(MiooMotion.tweenExit()) + fadeOut(MiooMotion.tweenExit())
                }
            ) {
                Column(Modifier.fillMaxWidth()) {
                    SettingsGroupDivider()
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("滑动方向", style = settingsItemStyle())
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "自动避让滑块、看图、涂鸦和文字选择等横向操作",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                SwipeBackDirection.RIGHT to "向右滑",
                                SwipeBackDirection.LEFT to "向左滑",
                                SwipeBackDirection.BOTH to "左右双向"
                            ).forEach { (direction, label) ->
                                com.mioo.dao.ui.designsystem.DaoChoicePill(
                                    selected = swipeBackDirection == direction,
                                    onClick = { viewModel.setSwipeBackDirection(direction) },
                                    label = label
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    item(key = "system_gestures", contentType = "system_gestures") {
        val predictiveBackEnabled = predictiveBackEnabledProvider()
        SettingsGroupCard(
            Modifier
                .fillMaxWidth()
                .then(gesturesModifierProvider())
                .then(optionHighlight(SettingsOptionIds.PREDICTIVE_BACK, false))
        ) {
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
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = predictiveBackEnabled,
                    onCheckedChange = viewModel::setPredictiveBackEnabled
                )
            }
        }
    }
    item(key = "system_scroll_touch_guard", contentType = "switch_card") {
        val scrollTouchGuardEnabled = scrollTouchGuardEnabledProvider()
        SettingsGroupCard(
            Modifier
                .fillMaxWidth()
                .then(optionHighlight(SettingsOptionIds.SCROLL_TOUCH_GUARD, false))
        ) {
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
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = scrollTouchGuardEnabled,
                    onCheckedChange = viewModel::setScrollTouchGuardEnabled
                )
            }
        }
    }
    item(key = "system_update_channel", contentType = "click_card") {
        val updateChannel = updateChannelProvider()
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.UPDATE_CHANNEL, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(Modifier.fillMaxWidth().clickable { onOpenUpdateChannelDialog() }.padding(16.dp)) {
                Text("更新通道", style = settingsItemStyle())
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (updateChannel == UpdateChannel.STABLE) "正式版" else "测试版",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal fun LazyListScope.settingsNetworkItems(
    settingsProvider: () -> UserSettings,
    allowThirdPartyProvider: () -> Boolean,
    hasShownComplianceDialogProvider: () -> Boolean,
    viewModel: SettingsViewModel,
    onOpenNetworkDiagnostics: () -> Unit,
    networkModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_default_links", contentType = "click_card") {
        val context = LocalContext.current
        SettingsGroupCard(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.DEFAULT_LINKS, false))) {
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
    }
    item(key = "system_third_party", contentType = "switch_card") {
        val allowThirdParty = allowThirdPartyProvider()
        val hasShownComplianceDialog = hasShownComplianceDialogProvider()
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THIRD_PARTY_SERVICES, false)),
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
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = allowThirdParty,
                    enabled = hasShownComplianceDialog,
                    onCheckedChange = viewModel::updateThirdPartyServices
                )
            }
        }
    }
    item(key = "system_network", contentType = "system_network") {
        val settings = settingsProvider()
        val allowThirdParty = allowThirdPartyProvider()
        SettingsGroupCard(
            modifier = Modifier
                .fillMaxWidth()
                .then(networkModifierProvider())
                .then(optionHighlight(SettingsOptionIds.NETWORK_COMPATIBILITY, false)),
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
                    com.mioo.dao.ui.designsystem.DaoSwitch(
                        checked = allowThirdParty && settings.networkCompatibilityEnabled,
                        enabled = allowThirdParty,
                        onCheckedChange = { viewModel.updateNetworkCompatibility(it) }
                    )
                }
            }
        }
    }
    item(key = "system_network_diagnostics", contentType = "click_card") {
        SettingsGroupCard(
            modifier = Modifier
                .fillMaxWidth()
                .then(optionHighlight(SettingsOptionIds.NETWORK_DIAGNOSTICS, false)),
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
    }
    item(key = "system_data_saver", contentType = "switch_card") {
        val settings = settingsProvider()
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.DATA_SAVER, false)),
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
                    com.mioo.dao.ui.designsystem.DaoSwitch(
                        checked = settings.dataSaverEnabled,
                        onCheckedChange = { viewModel.updateDataSaverEnabled(it) }
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.settingsStorageItems(
    settingsProvider: () -> UserSettings,
    viewModel: SettingsViewModel,
    onOpenBackupExport: () -> Unit,
    onOpenBackupImport: () -> Unit,
    backupModifierProvider: () -> Modifier = { Modifier },
    offlineAnchorModifierProvider: () -> Modifier = { Modifier },
    offlineHighlightModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_backup", contentType = "system_backup") {
        SettingsGroupCard(
            modifier = backupModifierProvider().then(optionHighlight(SettingsOptionIds.BACKUP_RESTORE, false)),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "备份",
                        onClick = onOpenBackupExport,
                        primary = true,
                        modifier = Modifier.weight(1f)
                    )
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "恢复",
                        onClick = onOpenBackupImport,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
    item(key = "system_offline", contentType = "system_offline") {
        OfflineAutoUpdateCard(
            viewModel = viewModel,
            cardModifier = offlineHighlightModifierProvider().then(optionHighlight(SettingsOptionIds.OFFLINE_AUTO_UPDATE, false))
        )
    }
    item(key = "system_offline_cache", contentType = "system_offline_cache") {
        val settings = settingsProvider()
        OfflineCacheAndPreloadCard(
            settings = settings,
            viewModel = viewModel,
            cardModifier = offlineAnchorModifierProvider(),
            optionHighlight = optionHighlight
        )
    }
}

internal fun LazyListScope.settingsOpenSourceItem(
    openSourceModifierProvider: () -> Modifier = { Modifier },
    onOpenOpenSourceCredits: () -> Unit,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "system_open_source", contentType = "click_card") {
        SettingsGroupCard(
            modifier = openSourceModifierProvider().then(optionHighlight(SettingsOptionIds.OPEN_SOURCE_CREDITS, false)),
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
}

@Composable
internal fun SettingsSystemDialogs(
    updateChannel: UpdateChannel,
    showUpdateChannelDialog: Boolean,
    showBackupPicker: Boolean,
    pendingBackupSections: Set<String>,
    importResult: BackupRepository.ImportResult?,
    partialImport: PartialBackupRestoreException?,
    viewModel: SettingsViewModel,
    onDismissUpdateChannel: () -> Unit,
    onDismissBackupPicker: () -> Unit,
    onBackupSectionsChange: (Set<String>) -> Unit,
    onLaunchBackupExport: (String) -> Unit,
    onClearImportResult: () -> Unit,
    onClearPartialImport: () -> Unit
) {
    if (showUpdateChannelDialog) {
        val channelReducedMotion = isReducedMotionEnabled()
        if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
            com.mioo.dao.ui.designsystem.DaoSuperDialogHost(
                title = "更新通道",
                onDismiss = onDismissUpdateChannel
            ) { dismiss, _ ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UpdateChannel.values().forEach { channel ->
                        val selected = updateChannel == channel
                        val rowBg by androidx.compose.animation.animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            animationSpec = MiooMotion.colorTween(channelReducedMotion),
                            label = "updateChannelBg_${channel.name}"
                        )
                        androidx.compose.material3.Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                            color = rowBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setUpdateChannel(channel) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null
                                )
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(
                                        text = if (channel == UpdateChannel.STABLE) "正式版" else "测试版",
                                        style = settingsItemStyle()
                                    )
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
                    }
                    AnimatedVisibility(
                        visible = updateChannel == UpdateChannel.BETA,
                        enter = MiooMotion.accordionEnter(channelReducedMotion),
                        exit = MiooMotion.accordionExit(channelReducedMotion)
                    ) {
                        Text(
                            text = "切回正式版后，将在下个更高版本正式版发布时覆盖升级",
                            fontSize = readingTextStyle(12f, 20f).fontSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "完成",
                        onClick = dismiss,
                        primary = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog(
                onDismissRequest = onDismissUpdateChannel,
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
                        AnimatedVisibility(
                            visible = updateChannel == UpdateChannel.BETA,
                            enter = MiooMotion.accordionEnter(channelReducedMotion),
                            exit = MiooMotion.accordionExit(channelReducedMotion)
                        ) {
                            Text(
                                text = "切回正式版后，将在下个更高版本正式版发布时覆盖升级",
                                fontSize = readingTextStyle(12f, 20f).fontSize,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                },
                confirmButton = { dismiss ->
                    TextButton(onClick = { dismiss(null) }) { Text("完成") }
                }
            )
        }
    }

    if (showBackupPicker) {
        BackupPickerDialog(
            pendingBackupSections = pendingBackupSections,
            onSectionsChange = onBackupSectionsChange,
            onDismiss = onDismissBackupPicker,
            onCancel = {
                onDismissBackupPicker()
                onBackupSectionsChange(emptySet())
            },
            onExport = {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                onLaunchBackupExport("mioo-backup-$stamp.json")
            }
        )
    }

    importResult?.let { BackupResultDialog(it, onClearImportResult) }
    partialImport?.let { PartialBackupResultDialog(it, onClearPartialImport) }
}
