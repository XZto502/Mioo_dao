package com.mioo.dao.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.notification.QuietTimeField
import com.mioo.dao.notification.SubscriptionPollPolicy
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun LazyListScope.settingsSubscriptionItems(
    settingsProvider: () -> UserSettings,
    viewModel: SettingsViewModel,
    onRequestNotificationPermission: () -> Unit,
    cardModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "subscription", contentType = "subscription") {
        val context = LocalContext.current
        val settings = settingsProvider()
        val subscriptionQuietHoursConfig by viewModel.subscriptionQuietHoursConfig.collectAsState()
        val subscriptionCheckStatus by viewModel.subscriptionCheckStatus.collectAsState()

        SettingsGroupCard(
            modifier = cardModifierProvider(),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(optionHighlight(SettingsOptionIds.SUBSCRIPTION_NOTIFY, true))
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsHeaderIcon(Icons.Default.Info, contentDescription = "订阅通知")
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "X岛订阅新回复通知",
                    style = settingsItemStyle()
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "后台定期向 X 岛官方接口查询订阅（订阅 ID）与本地收藏串是否有新回复，有更新时发送系统通知。\n" +
                    "说明：岛方未开放实时推送通道，第三方客户端均通过本地定时轮询获取订阅更新。",
                style = settingsDescriptionStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val enable = !settings.subscriptionNotificationsEnabled
                        if (enable && Build.VERSION.SDK_INT >= 33) {
                            onRequestNotificationPermission()
                        } else {
                            viewModel.updateSubscriptionNotifications(enable)
                        }
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (settings.subscriptionNotificationsEnabled) "已开启" else "已关闭",
                    style = MaterialTheme.typography.bodyMedium
                )
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = settings.subscriptionNotificationsEnabled,
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= 33) {
                            onRequestNotificationPermission()
                        } else {
                            viewModel.updateSubscriptionNotifications(enable)
                        }
                    }
                )
            }
            }
            Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            val reducedMotion = isReducedMotionEnabled()
            AnimatedVisibility(
                visible = settings.subscriptionNotificationsEnabled,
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    val focusManager = LocalFocusManager.current
                    var intervalInput by remember(settings.notificationIntervalMinutes) {
                        mutableStateOf(settings.notificationIntervalMinutes.toString())
                    }
                    val intervalValidation = remember(intervalInput) {
                        SubscriptionPollPolicy.validateIntervalMinutes(intervalInput)
                    }
                    val applyInterval = {
                        val parsed = intervalValidation.minutes
                        if (parsed == null) {
                            Toast.makeText(
                                context,
                                intervalValidation.error ?: "请输入 15–180 之间的整数",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            viewModel.updateNotificationIntervalMinutes(parsed)
                            intervalInput = parsed.toString()
                            focusManager.clearFocus()
                            Toast.makeText(context, "已设为每 $parsed 分钟检查", Toast.LENGTH_SHORT).show()
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.NOTIFICATION_INTERVAL, true)),
                        shape = RoundedCornerShape(14.dp),
                        color = secondaryPageBackground()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "基准检查间隔",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "冷门串自动降频 · 15–180 分钟",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                    )
                                }
                                MiooCompactNumberField(
                                    value = intervalInput,
                                    onValueChange = { raw ->
                                        intervalInput = raw.filter { it in '0'..'9' }.take(3)
                                    },
                                    isError = intervalValidation.error != null,
                                    suffix = "分钟",
                                    imeAction = ImeAction.Done,
                                    onImeAction = applyInterval,
                                    modifier = Modifier.width(92.dp)
                                )
                                MiooTonalApplyChip(
                                    text = "应用",
                                    enabled = intervalValidation.minutes != null &&
                                        intervalValidation.minutes != settings.notificationIntervalMinutes,
                                    onClick = applyInterval
                                )
                            }
                            var lastIntervalError by remember { mutableStateOf(intervalValidation.error) }
                            if (intervalValidation.error != null) lastIntervalError = intervalValidation.error
                            AnimatedVisibility(
                                visible = intervalValidation.error != null,
                                enter = MiooMotion.accordionEnter(reducedMotion),
                                exit = MiooMotion.accordionExit(reducedMotion)
                            ) {
                                lastIntervalError?.let { err ->
                                    Column {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            var intervalSliderDraft by remember(settings.notificationIntervalMinutes) {
                                mutableFloatStateOf(settings.notificationIntervalMinutes.coerceIn(15, 180).toFloat())
                            }
                            com.mioo.dao.ui.designsystem.DaoSlider(
                                value = intervalSliderDraft,
                                onValueChange = { raw ->
                                    intervalSliderDraft = raw
                                    intervalInput = raw.roundToInt().coerceIn(15, 180).toString()
                                },
                                onValueChangeFinished = {
                                    val rounded = intervalSliderDraft.roundToInt().coerceIn(15, 180)
                                    intervalInput = rounded.toString()
                                    viewModel.updateNotificationIntervalMinutes(rounded)
                                },
                                valueRange = 15f..180f
                            )
                        }
                    }

                    val enabledScopeCount = (if (settings.localBookmarksNotifyEnabled) 1 else 0) +
                        settings.feedFolders.count { it.notifyEnabled }
                    val totalScopeCount = 1 + settings.feedFolders.size
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.NOTIFICATION_SCOPE, true)),
                        shape = RoundedCornerShape(14.dp),
                        color = secondaryPageBackground()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "通知范围",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "已开 $enabledScopeCount/$totalScopeCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        viewModel.updateLocalBookmarksNotifyEnabled(!settings.localBookmarksNotifyEnabled)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("本地收藏", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (settings.localBookmarksNotifyEnabled) "默认检查最近 100 条新回复" else "默认不提醒，可对单个串开启",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                                    )
                                }
                                com.mioo.dao.ui.designsystem.DaoSwitch(
                                    checked = settings.localBookmarksNotifyEnabled,
                                    onCheckedChange = viewModel::updateLocalBookmarksNotifyEnabled
                                )
                            }
                            settings.feedFolders.forEach { folder ->
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            viewModel.updateFeedFolderNotifyEnabled(folder.uuid, !folder.notifyEnabled)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = if (folder.notifyEnabled) "新回复默认提醒" else "默认不提醒，可对单个串开启",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                                        )
                                    }
                                    com.mioo.dao.ui.designsystem.DaoSwitch(
                                        checked = folder.notifyEnabled,
                                        onCheckedChange = { enabled ->
                                            viewModel.updateFeedFolderNotifyEnabled(folder.uuid, enabled)
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "关闭某个订阅后，仍可在串内或长按收藏卡片单独开启提醒。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.QUIET_HOURS, true))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                viewModel.updateSubscriptionQuietHours(!subscriptionQuietHoursConfig.enabled)
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "免打扰",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "开启后在设定时段内暂停后台检查",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }
                        com.mioo.dao.ui.designsystem.DaoSwitch(
                            checked = subscriptionQuietHoursConfig.enabled,
                            onCheckedChange = { viewModel.updateSubscriptionQuietHours(it) }
                        )
                    }
                    AnimatedVisibility(
                        visible = subscriptionQuietHoursConfig.enabled,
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
                        Column(modifier = Modifier.fillMaxWidth()) {
                            var startHourInput by remember(subscriptionQuietHoursConfig) {
                                mutableStateOf("%02d".format(Locale.US, subscriptionQuietHoursConfig.startHour))
                            }
                            var startMinuteInput by remember(subscriptionQuietHoursConfig) {
                                mutableStateOf("%02d".format(Locale.US, subscriptionQuietHoursConfig.startMinute))
                            }
                            var endHourInput by remember(subscriptionQuietHoursConfig) {
                                mutableStateOf("%02d".format(Locale.US, subscriptionQuietHoursConfig.endHour))
                            }
                            var endMinuteInput by remember(subscriptionQuietHoursConfig) {
                                mutableStateOf("%02d".format(Locale.US, subscriptionQuietHoursConfig.endMinute))
                            }
                            val quietValidation = remember(
                                startHourInput,
                                startMinuteInput,
                                endHourInput,
                                endMinuteInput
                            ) {
                                SubscriptionPollPolicy.validateQuietHoursInput(
                                    startHourRaw = startHourInput,
                                    startMinuteRaw = startMinuteInput,
                                    endHourRaw = endHourInput,
                                    endMinuteRaw = endMinuteInput
                                )
                            }
                            val isQuietDirty = quietValidation.error == null && (
                                quietValidation.startHour != subscriptionQuietHoursConfig.startHour ||
                                    quietValidation.startMinute != subscriptionQuietHoursConfig.startMinute ||
                                    quietValidation.endHour != subscriptionQuietHoursConfig.endHour ||
                                    quietValidation.endMinute != subscriptionQuietHoursConfig.endMinute
                                )
                            val saveQuietHours = {
                                val sh = quietValidation.startHour
                                val sm = quietValidation.startMinute
                                val eh = quietValidation.endHour
                                val em = quietValidation.endMinute
                                if (sh == null || sm == null || eh == null || em == null) {
                                    Toast.makeText(
                                        context,
                                        quietValidation.error ?: "请输入有效的 24 小时制时间",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    viewModel.updateSubscriptionQuietHoursRange(sh, eh, sm, em)
                                    startHourInput = "%02d".format(Locale.US, sh)
                                    startMinuteInput = "%02d".format(Locale.US, sm)
                                    endHourInput = "%02d".format(Locale.US, eh)
                                    endMinuteInput = "%02d".format(Locale.US, em)
                                    focusManager.clearFocus()
                                    val startStr = "%02d:%02d".format(Locale.US, sh, sm)
                                    val endStr = "%02d:%02d".format(Locale.US, eh, em)
                                    Toast.makeText(
                                        context,
                                        "免打扰时段已设为 $startStr–$endStr",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = secondaryPageBackground()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        MiooTimeInputGroup(
                                            label = "开始时间",
                                            hourValue = startHourInput,
                                            minuteValue = startMinuteInput,
                                            onHourChange = { startHourInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                            onMinuteChange = { startMinuteInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                            isHourError = QuietTimeField.START_HOUR in quietValidation.invalidFields ||
                                                QuietTimeField.RANGE in quietValidation.invalidFields,
                                            isMinuteError = QuietTimeField.START_MINUTE in quietValidation.invalidFields ||
                                                QuietTimeField.RANGE in quietValidation.invalidFields,
                                            onDone = saveQuietHours,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "至",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 16.dp)
                                        )
                                        MiooTimeInputGroup(
                                            label = "结束时间",
                                            hourValue = endHourInput,
                                            minuteValue = endMinuteInput,
                                            onHourChange = { endHourInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                            onMinuteChange = { endMinuteInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                            isHourError = QuietTimeField.END_HOUR in quietValidation.invalidFields ||
                                                QuietTimeField.RANGE in quietValidation.invalidFields,
                                            isMinuteError = QuietTimeField.END_MINUTE in quietValidation.invalidFields ||
                                                QuietTimeField.RANGE in quietValidation.invalidFields,
                                            onDone = saveQuietHours,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val sh = quietValidation.startHour
                                        val sm = quietValidation.startMinute
                                        val eh = quietValidation.endHour
                                        val em = quietValidation.endMinute
                                        val summaryText = when {
                                            quietValidation.error != null -> quietValidation.error
                                            sh != null && sm != null && eh != null && em != null -> {
                                                val startTotal = sh * 60 + sm
                                                val endTotal = eh * 60 + em
                                                val startStr = "%02d:%02d".format(Locale.US, sh, sm)
                                                val endStr = "%02d:%02d".format(Locale.US, eh, em)
                                                if (startTotal > endTotal) {
                                                    "跨夜时段 · $startStr 至次日 $endStr"
                                                } else {
                                                    "当日时段 · $startStr 至 $endStr"
                                                }
                                            }
                                            else -> ""
                                        }
                                        Text(
                                            text = summaryText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (quietValidation.error != null) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        MiooTonalApplyChip(
                                            text = "保存",
                                            enabled = isQuietDirty,
                                            onClick = saveQuietHours
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                    if (subscriptionCheckStatus.lastCheckAt > 0L) {
                        val timeText = remember(subscriptionCheckStatus.lastCheckAt) {
                            SimpleDateFormat("HH:mm", Locale.getDefault())
                                .format(Date(subscriptionCheckStatus.lastCheckAt))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "上次检查 $timeText · ${subscriptionCheckStatus.summary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (viewModel.runSubscriptionCheckNow()) {
                                    Toast.makeText(context, "已开始检查订阅更新", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "检查过于频繁，请稍后再试", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text("立即检查一次")
                        }
                        TextButton(
                            onClick = {
                                val appSettingsIntent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                runCatching { context.startActivity(appSettingsIntent) }
                            }
                        ) {
                            Text("前往应用设置")
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "提示：小米等国产系统可能会限制后台定时检查；如收不到通知，请在系统设置中允许喵岛自启动并将省电策略设为「无限制」。",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                    )
                }
            }

            SettingsWidgetPreviewCard(
                settings = settings,
                subscriptionCheckStatus = subscriptionCheckStatus,
                cardModifier = optionHighlight(SettingsOptionIds.DESKTOP_WIDGET, true)
            )
            }
        }
    }
    }
}
