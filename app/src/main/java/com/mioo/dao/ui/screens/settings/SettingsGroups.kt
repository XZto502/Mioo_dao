package com.mioo.dao.ui.screens.settings


import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.ImageCacheLimit
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.ThemeScheduleField
import com.mioo.dao.ui.theme.ThemeSchedulePolicy
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale

private enum class CacheClearConfirmTarget {
    DATA,
    IMAGE
}


internal fun availableThemeColorOptions(
    darkNow: Boolean,
    greenIslandUnlocked: Boolean,
    webClassicUnlocked: Boolean = false,
    currentThemeColor: String = ""
): List<Pair<String, String>> = buildList {
    add("dynamic" to "动态取色 (Material You)")
    add("classic" to "经典紫色 (Classic M3)")
    add("teal" to "青蓝色 (Cyan)")
    add("pink" to "樱花粉 (Sakura Pink)")
    add("green" to "森林绿 (Forest Green)")
    if (greenIslandUnlocked || currentThemeColor == "green_island") {
        add("green_island" to "早苗绿 (Sanae Green)")
    }
    if (webClassicUnlocked || currentThemeColor == "web_classic") {
        add("web_classic" to "经典网页 (X岛网页端)")
    }
    if (darkNow) {
        add("amoled" to "纯黑 (AMOLED)")
    }
}

@Composable
internal fun AppearanceSettingsGroup(
    settings: com.mioo.dao.data.model.UserSettings,
    viewModel: SettingsViewModel,
    cardModifier: Modifier = Modifier,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
        SettingsGroupCard(Modifier.fillMaxWidth().then(cardModifier)) {
        // 3. Dark Mode Toggle (显示模式)
        Column(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THEME_MODE, true)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.DarkMode, contentDescription = "显示模式")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "显示模式", style = settingsItemStyle())
                }
                Spacer(modifier = Modifier.height(12.dp))
                val systemDark = isSystemInDarkTheme()
                val haptics = LocalHapticFeedback.current
                val reducedMotion = isReducedMotionEnabled()
                val animDuration = if (reducedMotion) 0 else 220

                val modeOptions = remember {
                    listOf(
                        Triple(ThemeMode.SYSTEM, "跟随系统", Icons.Outlined.BrightnessAuto),
                        Triple(ThemeMode.SCHEDULED, "定时切换", Icons.Outlined.Schedule),
                        Triple(ThemeMode.LIGHT, "浅色主题", Icons.Outlined.LightMode),
                        Triple(ThemeMode.DARK, "深色主题", Icons.Outlined.DarkMode)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modeOptions.chunked(2).forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowModes.forEach { (mode, label, icon) ->
                                val selected = settings.themeMode == mode
                                val pillBg by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    animationSpec = MiooMotion.tweenOut(animDuration),
                                    label = "themeModePillBg_${mode.name}"
                                )
                                val pillContent by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    animationSpec = MiooMotion.tweenOut(animDuration),
                                    label = "themeModePillText_${mode.name}"
                                )
                                val iconTint by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    animationSpec = MiooMotion.tweenOut(animDuration),
                                    label = "themeModePillIcon_${mode.name}"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .clip(CircleShape)
                                        .background(pillBg)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            // 纯黑 (AMOLED) 仅深色可用：切到浅色或跟随系统的浅色时回落动态取色；
                                            // 定时切换在深色时段仍可使用纯黑，浅色时段由 Theme.kt 自动回落。
                                            val shouldResetAmoled = when (mode) {
                                                ThemeMode.LIGHT -> true
                                                ThemeMode.SYSTEM -> !systemDark
                                                ThemeMode.DARK, ThemeMode.SCHEDULED -> false
                                            }
                                            if (shouldResetAmoled && settings.themeColor == "amoled") {
                                                viewModel.updateThemeColor("dynamic")
                                            }
                                            viewModel.updateThemeMode(mode)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = iconTint
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = pillContent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = settings.themeMode == ThemeMode.SCHEDULED,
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
                    val context = LocalContext.current
                    val focusManager = LocalFocusManager.current
                    val schedule = settings.themeSchedule
                    var startHourInput by remember(schedule) {
                        mutableStateOf("%02d".format(Locale.US, schedule.darkStartHour))
                    }
                    var startMinuteInput by remember(schedule) {
                        mutableStateOf("%02d".format(Locale.US, schedule.darkStartMinute))
                    }
                    var endHourInput by remember(schedule) {
                        mutableStateOf("%02d".format(Locale.US, schedule.darkEndHour))
                    }
                    var endMinuteInput by remember(schedule) {
                        mutableStateOf("%02d".format(Locale.US, schedule.darkEndMinute))
                    }
                    val validation = remember(startHourInput, startMinuteInput, endHourInput, endMinuteInput) {
                        ThemeSchedulePolicy.validateInput(
                            startHourRaw = startHourInput,
                            startMinuteRaw = startMinuteInput,
                            endHourRaw = endHourInput,
                            endMinuteRaw = endMinuteInput
                        )
                    }
                    val isDirty = validation.error == null && (
                        validation.startHour != schedule.darkStartHour ||
                            validation.startMinute != schedule.darkStartMinute ||
                            validation.endHour != schedule.darkEndHour ||
                            validation.endMinute != schedule.darkEndMinute
                        )
                    val saveSchedule = {
                        val sh = validation.startHour
                        val sm = validation.startMinute
                        val eh = validation.endHour
                        val em = validation.endMinute
                        if (sh == null || sm == null || eh == null || em == null) {
                            Toast.makeText(
                                context,
                                validation.error ?: "请输入有效的 24 小时制时间",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            viewModel.updateThemeSchedule(sh, sm, eh, em)
                            startHourInput = "%02d".format(Locale.US, sh)
                            startMinuteInput = "%02d".format(Locale.US, sm)
                            endHourInput = "%02d".format(Locale.US, eh)
                            endMinuteInput = "%02d".format(Locale.US, em)
                            focusManager.clearFocus()
                            val startStr = "%02d:%02d".format(Locale.US, sh, sm)
                            val endStr = "%02d:%02d".format(Locale.US, eh, em)
                            Toast.makeText(
                                context,
                                "深色时段已设为 $startStr–$endStr",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(10.dp))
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
                                        label = "深色开始",
                                        hourValue = startHourInput,
                                        minuteValue = startMinuteInput,
                                        onHourChange = { startHourInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                        onMinuteChange = { startMinuteInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                        isHourError = ThemeScheduleField.START_HOUR in validation.invalidFields ||
                                            ThemeScheduleField.RANGE in validation.invalidFields,
                                        isMinuteError = ThemeScheduleField.START_MINUTE in validation.invalidFields ||
                                            ThemeScheduleField.RANGE in validation.invalidFields,
                                        onDone = saveSchedule,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "至",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 16.dp)
                                    )
                                    MiooTimeInputGroup(
                                        label = "浅色恢复",
                                        hourValue = endHourInput,
                                        minuteValue = endMinuteInput,
                                        onHourChange = { endHourInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                        onMinuteChange = { endMinuteInput = it.filter { ch -> ch in '0'..'9' }.take(2) },
                                        isHourError = ThemeScheduleField.END_HOUR in validation.invalidFields ||
                                            ThemeScheduleField.RANGE in validation.invalidFields,
                                        isMinuteError = ThemeScheduleField.END_MINUTE in validation.invalidFields ||
                                            ThemeScheduleField.RANGE in validation.invalidFields,
                                        onDone = saveSchedule,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val sh = validation.startHour
                                    val sm = validation.startMinute
                                    val eh = validation.endHour
                                    val em = validation.endMinute
                                    val summaryText = when {
                                        validation.error != null -> validation.error
                                        sh != null && sm != null && eh != null && em != null -> {
                                            val startTotal = sh * 60 + sm
                                            val endTotal = eh * 60 + em
                                            val startStr = "%02d:%02d".format(Locale.US, sh, sm)
                                            val endStr = "%02d:%02d".format(Locale.US, eh, em)
                                            val currentLabel = if (ThemeSchedulePolicy.isDarkNow(schedule)) "当前深色" else "当前浅色"
                                            if (startTotal > endTotal) {
                                                "$currentLabel · $startStr 至次日 $endStr 为深色"
                                            } else {
                                                "$currentLabel · $startStr 至 $endStr 为深色"
                                            }
                                        }
                                        else -> ""
                                    }
                                    Text(
                                        text = summaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (validation.error != null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val applyEnabled = validation.error == null && isDirty
                                    val applyBg = if (applyEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    }
                                    val applyText = if (applyEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(applyBg)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                enabled = applyEnabled,
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    saveSchedule()
                                                }
                                            )
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "应用",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = applyText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

        SettingsGroupDivider()
        // 4. Theme Color Selection (主题颜色)
        Column(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THEME_COLOR, true)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "主题颜色"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "主题色选择", style = settingsItemStyle())
                }
                Spacer(modifier = Modifier.height(8.dp))

                // 纯黑 (AMOLED) 仅在深色模式（含跟随系统的深色）下提供
                val context = LocalContext.current
                val store = remember(context) { com.mioo.dao.data.local.SettingsDataStore.getInstance(context) }
                val greenIslandUnlocked by store.shareCardGreenIslandUnlockedFlow.collectAsState(initial = false)
                val webClassicUnlocked by store.webClassicThemeUnlockedFlow.collectAsState(initial = false)
                val darkNow = when (settings.themeMode) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.SCHEDULED -> ThemeSchedulePolicy.isDarkNow(settings.themeSchedule)
                }
                val colors = remember(darkNow, greenIslandUnlocked, webClassicUnlocked, settings.themeColor) {
                    availableThemeColorOptions(
                        darkNow = darkNow,
                        greenIslandUnlocked = greenIslandUnlocked,
                        webClassicUnlocked = webClassicUnlocked,
                        currentThemeColor = settings.themeColor
                    )
                }


                colors.forEach { (colorKey, colorLabel) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateThemeColor(colorKey) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.themeColor == colorKey,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = colorLabel,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

        SettingsGroupDivider()
        // 5. Glass effect (毛玻璃特效)
        Column(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.GLASS_EFFECT, true)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(
                        imageVector = Icons.Default.BlurOn,
                        contentDescription = "毛玻璃特效"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "毛玻璃特效",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "开启后顶栏、底栏与卡片使用半透明毛玻璃风格，并显示背景流光；关闭后使用实色界面，可略微提升性能。完整模糊效果需 Android 12+，更低版本会自动使用约 95% 不透明底色。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateGlassEffectEnabled(!settings.glassEffectEnabled)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.glassEffectEnabled) "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    androidx.compose.material3.Switch(
                        checked = settings.glassEffectEnabled,
                        onCheckedChange = { viewModel.updateGlassEffectEnabled(it) }
                    )
                }
            }

        }
}

@Composable
internal fun OfflineAutoUpdateCard(
    viewModel: SettingsViewModel,
    cardModifier: Modifier = Modifier
) {
    val offlinePolicy by viewModel.offlineUpdatePolicy.collectAsState()
    SettingsGroupCard(
        modifier = Modifier.fillMaxWidth().then(cardModifier),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("离线串自动更新", style = settingsItemStyle())
                    Text("后台定期更新已保存的串和图片，默认关闭。系统通常每小时检查一次，可能延后执行。",
                        style = settingsDescriptionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = offlinePolicy.first, onCheckedChange = viewModel::updateOfflineAutoUpdate)
            }
            if (offlinePolicy.first) {
                Spacer(Modifier.height(8.dp))
                Text("更新网络条件", style = settingsDescriptionStyle())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = offlinePolicy.second, onClick = { viewModel.updateOfflineWifiOnly(true) }, label = { Text("仅 Wi-Fi") })
                    FilterChip(selected = !offlinePolicy.second, onClick = { viewModel.updateOfflineWifiOnly(false) }, label = { Text("所有网络") })
                }
                Text(if (offlinePolicy.second) "仅使用非计费 Wi-Fi 更新" else "允许使用移动数据下载串内图片，可能消耗较多流量",
                    style = settingsDescriptionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun OfflineCacheAndPreloadCard(
    settings: com.mioo.dao.data.model.UserSettings,
    viewModel: SettingsViewModel,
    cardModifier: Modifier = Modifier,
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    // 6. Offline and Caching Settings (离线与缓存设置)
    val cacheSize by viewModel.cacheSizeState.collectAsState()
    val isPreloading by viewModel.isPreloadingState.collectAsState()
    val preloadProgress by viewModel.preloadProgressState.collectAsState()

    SettingsGroupCard(
        modifier = Modifier.fillMaxWidth().then(cardModifier),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(optionHighlight(SettingsOptionIds.OFFLINE_CACHE_CLEAR, true))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Save, contentDescription = "离线缓存")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "离线阅读与智能预加载",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "开启后会在网络连接可用时预先缓存串内容，方便在无网环境下阅读。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                var pendingClearTarget by remember { mutableStateOf<CacheClearConfirmTarget?>(null) }

                // Cache Size & Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "本地串与列表缓存大小",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Text(
                            text = cacheSize,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = { pendingClearTarget = CacheClearConfirmTarget.DATA }
                    ) {
                        Text("清理缓存")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Image Cache Size & Clear
                val imageCacheSize by viewModel.imageCacheSizeState.collectAsState()
                val context = LocalContext.current
                var cacheLimitDraft by remember(settings.cacheLimitMb) {
                    mutableFloatStateOf(settings.cacheLimitMb.toFloat())
                }
                var lastMeasuredLimitMb by remember { mutableIntStateOf(settings.cacheLimitMb) }
                LaunchedEffect(settings.cacheLimitMb) {
                    val limitChanged = settings.cacheLimitMb != lastMeasuredLimitMb
                    lastMeasuredLimitMb = settings.cacheLimitMb
                    viewModel.updateImageCacheSize(context)
                    if (limitChanged) {
                        kotlinx.coroutines.delay(700)
                        viewModel.updateImageCacheSize(context)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "图片缓存",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Text(
                            text = "$imageCacheSize / ${cacheLimitDraft.toInt()} MB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = { pendingClearTarget = CacheClearConfirmTarget.IMAGE }
                    ) {
                        Text("清理图片")
                    }
                }

                pendingClearTarget?.let { target ->
                    val (title, message) = when (target) {
                        CacheClearConfirmTarget.DATA -> "确认清理缓存？" to "将清理本地串与列表缓存，已离线保存的串会保留。"
                        CacheClearConfirmTarget.IMAGE -> "确认清理图片？" to "将清理已缓存的图片文件，离线串图片会保留，需要时会重新加载。"
                    }
                    AlertDialog(
                        onDismissRequest = { pendingClearTarget = null },
                        properties = immersiveDialogProperties(),
                        shape = MaterialTheme.shapes.large,
                        tonalElevation = 0.dp,
                        title = {
                            ImmersiveDialogEffect()
                            Text(title)
                        },
                        text = { Text(message) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    when (target) {
                                        CacheClearConfirmTarget.DATA -> viewModel.clearCache()
                                        CacheClearConfirmTarget.IMAGE -> viewModel.clearImageCache(context)
                                    }
                                    pendingClearTarget = null
                                }
                            ) {
                                Text("清理", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingClearTarget = null }) {
                                Text("取消")
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "图片缓存上限: ${cacheLimitDraft.toInt()} MB",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "只限制图片磁盘缓存，默认 1024 MB。超出后自动删掉最久没看的图片，松手后立即生效。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Slider(
                    value = cacheLimitDraft,
                    onValueChange = { cacheLimitDraft = it },
                    onValueChangeFinished = { viewModel.updateCacheLimitMb(cacheLimitDraft.toInt()) },
                    valueRange = ImageCacheLimit.MIN_MB.toFloat()..ImageCacheLimit.MAX_MB.toFloat(),
                    steps = ImageCacheLimit.SLIDER_STEPS
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${ImageCacheLimit.MIN_MB} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${ImageCacheLimit.MAX_MB} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(start = 62.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(optionHighlight(SettingsOptionIds.SMART_PRELOAD, true))
                    .padding(16.dp)
            ) {
                // Smart Preload Mode
                Text(
                    text = "自动预加载网络模式",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "WIFI_ONLY" to "仅限 WiFi",
                        "ALL_NETWORKS" to "所有网络",
                        "DISABLED" to "关闭"
                    ).forEach { (mode, label) ->
                        val selected = settings.smartPreloadMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.updateSmartPreloadMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Preload Count Slider — 关闭预加载时无意义，隐藏
                if (settings.smartPreloadMode != "DISABLED") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "列表预加载数: ${settings.preloadCount} 串",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                    }
                    Slider(
                        value = settings.preloadCount.toFloat(),
                        onValueChange = { viewModel.updatePreloadCount(it.toInt()) },
                        valueRange = 5f..30f,
                        steps = 4
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(16.dp))

                // Preload Bookmarks — 正式版屏蔽批量缓存，避免对岛服务器造成过大负担
                if (com.mioo.dao.BuildConfig.BETA || com.mioo.dao.BuildConfig.DEBUG) {
                    Button(
                        onClick = { viewModel.preloadBookmarks() },
                        enabled = !isPreloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isPreloading) "正在缓存收藏夹..." else "一键缓存所有收藏串")
                    }

                    val progress = preloadProgress
                    if (isPreloading && progress != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val (current, total) = progress
                        val progressFraction = if (total > 0) current.toFloat() / total.toFloat() else 0f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "$current / $total",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfflineSettingsGroup(
    settings: com.mioo.dao.data.model.UserSettings,
    viewModel: SettingsViewModel,
    cardModifier: Modifier = Modifier
) {
    OfflineAutoUpdateCard(viewModel = viewModel, cardModifier = cardModifier)
    OfflineCacheAndPreloadCard(settings = settings, viewModel = viewModel, cardModifier = cardModifier)
}
