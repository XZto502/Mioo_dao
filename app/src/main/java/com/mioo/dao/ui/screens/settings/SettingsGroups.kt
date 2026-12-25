package com.mioo.dao.ui.screens.settings


import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import kotlin.math.roundToInt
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
    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val systemDark = isSystemInDarkTheme()
    val schedule = settings.themeSchedule
    val context = LocalContext.current
    val store = remember(context) { com.mioo.dao.data.local.SettingsDataStore.getInstance(context) }
    val greenIslandUnlocked by store.shareCardGreenIslandUnlockedFlow.collectAsState(initial = false)
    val webClassicUnlocked by store.webClassicThemeUnlockedFlow.collectAsState(initial = false)
    val darkNow = if (schedule.enabled) {
        ThemeSchedulePolicy.isDarkNow(schedule)
    } else {
        when (settings.themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> systemDark
        }
    }
    val colors = remember(darkNow, greenIslandUnlocked, webClassicUnlocked, settings.themeColor) {
        availableThemeColorOptions(
            darkNow = darkNow,
            greenIslandUnlocked = greenIslandUnlocked,
            webClassicUnlocked = webClassicUnlocked,
            currentThemeColor = settings.themeColor
        )
    }

    if (isMiuix) {
        val themeModes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        val themeModeLabels = listOf("跟随系统", "浅色主题", "深色主题")
        val selectedModeIdx = themeModes.indexOf(settings.themeMode).coerceAtLeast(0)
        val selectedColorIdx = colors.indexOfFirst { it.first == settings.themeColor }.coerceAtLeast(0)
        val miuixColorLabels = remember(colors) {
            colors.map { (key, fallback) ->
                when (key) {
                    "dynamic" -> "动态取色"
                    "classic" -> "HyperOS 蓝"
                    "teal" -> "青蓝色"
                    "pink" -> "樱花粉"
                    "green" -> "森林绿"
                    "green_island" -> "早苗绿"
                    "web_classic" -> "经典网页"
                    "amoled" -> "纯黑"
                    else -> fallback
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().then(cardModifier), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                com.mioo.dao.ui.designsystem.DaoSmallTitle("外观与配色")
                SettingsGroupCard(Modifier.fillMaxWidth()) {
                    top.yukonga.miuix.kmp.extra.SuperDropdown(
                        title = "显示模式",
                        summary = if (schedule.enabled) "已启用定时切换" else null,
                        items = themeModeLabels,
                        selectedIndex = selectedModeIdx,
                        modifier = Modifier.then(optionHighlight(SettingsOptionIds.THEME_MODE, true)),
                        onSelectedIndexChange = { idx ->
                            val mode = themeModes[idx]
                            val newDark = when (mode) {
                                ThemeMode.DARK -> true
                                ThemeMode.LIGHT -> false
                                ThemeMode.SYSTEM -> systemDark
                            }
                            if (!newDark && settings.themeColor == "amoled") {
                                viewModel.updateThemeColor("dynamic")
                            }
                            viewModel.updateThemeMode(mode)
                        }
                    )
                    SettingsGroupDivider()
                    top.yukonga.miuix.kmp.extra.SuperDropdown(
                        title = "主题色选择",
                        items = miuixColorLabels,
                        selectedIndex = selectedColorIdx,
                        modifier = Modifier.then(optionHighlight(SettingsOptionIds.THEME_COLOR, true)),
                        onSelectedIndexChange = { idx ->
                            colors.getOrNull(idx)?.let { viewModel.updateThemeColor(it.first) }
                        }
                    )
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                com.mioo.dao.ui.designsystem.DaoSmallTitle("视觉与定时")
                SettingsGroupCard(Modifier.fillMaxWidth()) {
                    top.yukonga.miuix.kmp.extra.SuperSwitch(
                        title = "液态玻璃特效",
                        summary = "底栏、顶栏胶囊、悬浮按钮与回复栏启用 HyperOS 4 实时折射玻璃质感，关闭后使用纯色模式",
                        checked = settings.glassEffectEnabled,
                        onCheckedChange = { viewModel.updateGlassEffectEnabled(it) },
                        modifier = Modifier.then(optionHighlight(SettingsOptionIds.GLASS_EFFECT, true))
                    )
                    SettingsGroupDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(optionHighlight(SettingsOptionIds.THEME_SCHEDULE, true))
                    ) {
                        val haptics = LocalHapticFeedback.current
                        val reducedMotion = isReducedMotionEnabled()
                        top.yukonga.miuix.kmp.extra.SuperSwitch(
                            title = "定时切换",
                            summary = "按设定时段自动切换深浅色主题",
                            checked = schedule.enabled,
                            onCheckedChange = { viewModel.updateThemeScheduleEnabled(it) }
                        )
                        AnimatedVisibility(
                            visible = schedule.enabled,
                            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(MiooMotion.tweenOut(MiooMotion.DurationSmall)) + fadeIn(MiooMotion.tweenOut(MiooMotion.DurationSmall)),
                            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(MiooMotion.tweenExit()) + fadeOut(MiooMotion.tweenExit())
                        ) {
                            val focusManager = LocalFocusManager.current
                            var startHourInput by remember(schedule) { mutableStateOf("%02d".format(Locale.US, schedule.darkStartHour)) }
                            var startMinuteInput by remember(schedule) { mutableStateOf("%02d".format(Locale.US, schedule.darkStartMinute)) }
                            var endHourInput by remember(schedule) { mutableStateOf("%02d".format(Locale.US, schedule.darkEndHour)) }
                            var endMinuteInput by remember(schedule) { mutableStateOf("%02d".format(Locale.US, schedule.darkEndMinute)) }
                            val validation = remember(startHourInput, startMinuteInput, endHourInput, endMinuteInput) {
                                ThemeSchedulePolicy.validateInput(startHourInput, startMinuteInput, endHourInput, endMinuteInput)
                            }
                            val saveSchedule = {
                                val sh = validation.startHour
                                val sm = validation.startMinute
                                val eh = validation.endHour
                                val em = validation.endMinute
                                if (sh == null || sm == null || eh == null || em == null) {
                                    Toast.makeText(context, validation.error ?: "请输入有效的 24 小时制时间", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.updateThemeSchedule(sh, sm, eh, em)
                                    focusManager.clearFocus()
                                    Toast.makeText(context, "深色时段已设为 ${"%02d:%02d".format(Locale.US, sh, sm)}–${"%02d:%02d".format(Locale.US, eh, em)}", Toast.LENGTH_SHORT).show()
                                }
                            }
                            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiooTimeInputGroup("开始", startHourInput, startMinuteInput, { startHourInput = it }, { startMinuteInput = it }, validation.startHour == null, validation.startMinute == null, saveSchedule, Modifier.weight(1f))
                                    MiooTimeInputGroup("结束", endHourInput, endMinuteInput, { endHourInput = it }, { endMinuteInput = it }, validation.endHour == null, validation.endMinute == null, saveSchedule, Modifier.weight(1f))
                                }
                                com.mioo.dao.ui.designsystem.DaoActionButton(
                                    text = "应用时段",
                                    onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); saveSchedule() },
                                    primary = validation.error == null,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

        SettingsGroupCard(Modifier.fillMaxWidth().then(cardModifier)) {
        // 3. Dark Mode Toggle (显示模式)
        Column(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.THEME_MODE, true)).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.DarkMode, contentDescription = "显示模式")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "显示模式", style = settingsItemStyle())
                }
                Spacer(modifier = Modifier.height(8.dp))
                val systemDark = isSystemInDarkTheme()
                val schedule = settings.themeSchedule

                ThemeMode.values().forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val newDark = when (mode) {
                                    ThemeMode.DARK -> true
                                    ThemeMode.LIGHT -> false
                                    ThemeMode.SYSTEM -> systemDark
                                }
                                if (!newDark && settings.themeColor == "amoled") {
                                    viewModel.updateThemeColor("dynamic")
                                }
                                viewModel.updateThemeMode(mode)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = !schedule.enabled && settings.themeMode == mode,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (mode) {
                                ThemeMode.SYSTEM -> "跟随系统"
                                ThemeMode.LIGHT -> "浅色主题"
                                ThemeMode.DARK -> "深色主题"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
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
                val darkNow = if (settings.themeSchedule.enabled) {
                    ThemeSchedulePolicy.isDarkNow(settings.themeSchedule)
                } else {
                    when (settings.themeMode) {
                        ThemeMode.DARK -> true
                        ThemeMode.LIGHT -> false
                        ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    }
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
                    com.mioo.dao.ui.designsystem.DaoSwitch(
                        checked = settings.glassEffectEnabled,
                        onCheckedChange = { viewModel.updateGlassEffectEnabled(it) }
                    )
                }
            }

        SettingsGroupDivider()
        // 6. Scheduled Theme Switching (定时切换)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(optionHighlight(SettingsOptionIds.THEME_SCHEDULE, true))
                .padding(16.dp)
        ) {
            val schedule = settings.themeSchedule
            val haptics = LocalHapticFeedback.current
            val reducedMotion = isReducedMotionEnabled()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        viewModel.updateThemeScheduleEnabled(!schedule.enabled)
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsHeaderIcon(Icons.Outlined.Schedule, contentDescription = "定时切换")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "定时切换", style = settingsItemStyle())
                }
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = schedule.enabled,
                    onCheckedChange = { viewModel.updateThemeScheduleEnabled(it) }
                )
            }

            AnimatedVisibility(
                visible = schedule.enabled,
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
                                val errorText = validation.error
                                if (errorText != null) {
                                    Text(
                                        text = errorText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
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

        }
}

@Composable
internal fun OfflineAutoUpdateCard(
    viewModel: SettingsViewModel,
    cardModifier: Modifier = Modifier
) {
    val offlinePolicy by viewModel.offlineUpdatePolicy.collectAsState()
    val reducedMotion = isReducedMotionEnabled()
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
                com.mioo.dao.ui.designsystem.DaoSwitch(checked = offlinePolicy.first, onCheckedChange = viewModel::updateOfflineAutoUpdate)
            }
            AnimatedVisibility(
                visible = offlinePolicy.first,
                enter = MiooMotion.accordionEnter(reducedMotion),
                exit = MiooMotion.accordionExit(reducedMotion)
            ) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Text("更新网络条件", style = settingsDescriptionStyle())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.mioo.dao.ui.designsystem.DaoChoicePill(selected = offlinePolicy.second, onClick = { viewModel.updateOfflineWifiOnly(true) }, label = "仅 Wi-Fi")
                        com.mioo.dao.ui.designsystem.DaoChoicePill(selected = !offlinePolicy.second, onClick = { viewModel.updateOfflineWifiOnly(false) }, label = "所有网络")
                    }
                    AnimatedContent(
                        targetState = offlinePolicy.second,
                        transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                        label = "offlineNetworkHint"
                    ) { wifiOnly ->
                        Text(
                            if (wifiOnly) "仅使用非计费 Wi-Fi 更新" else "允许使用移动数据下载串内图片，可能消耗较多流量",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "清理缓存",
                        onClick = { pendingClearTarget = CacheClearConfirmTarget.DATA }
                    )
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
                            text = "$imageCacheSize / ${cacheLimitDraft.roundToInt()} MB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "清理图片",
                        onClick = { pendingClearTarget = CacheClearConfirmTarget.IMAGE }
                    )
                }

                pendingClearTarget?.let { target ->
                    val (title, message) = when (target) {
                        CacheClearConfirmTarget.DATA -> "确认清理缓存？" to "将清理本地串与列表缓存，已离线保存的串会保留。"
                        CacheClearConfirmTarget.IMAGE -> "确认清理图片？" to "将清理已缓存的图片文件，离线串图片会保留，需要时会重新加载。"
                    }
                    com.mioo.dao.ui.designsystem.DaoConfirmDialog(
                        title = title,
                        message = message,
                        confirmText = "清理",
                        destructive = true,
                        onDismiss = { pendingClearTarget = null },
                        onConfirm = {
                            when (target) {
                                CacheClearConfirmTarget.DATA -> viewModel.clearCache()
                                CacheClearConfirmTarget.IMAGE -> viewModel.clearImageCache(context)
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "图片缓存上限: ${cacheLimitDraft.roundToInt()} MB",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "只限制图片磁盘缓存，默认 1024 MB。超出后自动删掉最久没看的图片，松手后立即生效。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                com.mioo.dao.ui.designsystem.DaoSlider(
                    value = cacheLimitDraft,
                    onValueChange = { cacheLimitDraft = it },
                    onValueChangeFinished = { viewModel.updateCacheLimitMb(cacheLimitDraft.roundToInt()) },
                    valueRange = ImageCacheLimit.MIN_MB.toFloat()..ImageCacheLimit.MAX_MB.toFloat()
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
                        com.mioo.dao.ui.designsystem.DaoChoicePill(
                            selected = selected,
                            onClick = { viewModel.updateSmartPreloadMode(mode) },
                            label = label
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Preload Count Slider — 关闭预加载时无意义，隐藏
                val preloadReducedMotion = isReducedMotionEnabled()
                AnimatedVisibility(
                    visible = settings.smartPreloadMode != "DISABLED",
                    enter = MiooMotion.accordionEnter(preloadReducedMotion),
                    exit = MiooMotion.accordionExit(preloadReducedMotion)
                ) {
                    Column {
                        var preloadCountDraft by remember(settings.preloadCount) {
                            mutableFloatStateOf(settings.preloadCount.coerceIn(5, 30).toFloat())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "列表预加载数: ${preloadCountDraft.roundToInt().coerceIn(5, 30)} 串",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                        }
                        com.mioo.dao.ui.designsystem.DaoSlider(
                            value = preloadCountDraft,
                            onValueChange = { preloadCountDraft = it },
                            onValueChangeFinished = {
                                viewModel.updatePreloadCount(preloadCountDraft.roundToInt().coerceIn(5, 30))
                            },
                            valueRange = 5f..30f
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(16.dp))

                // Preload Bookmarks — 正式版屏蔽批量缓存，避免对岛服务器造成过大负担
                if (com.mioo.dao.BuildConfig.BETA || com.mioo.dao.BuildConfig.DEBUG) {
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = if (isPreloading) "正在缓存收藏夹..." else "一键缓存所有收藏串",
                        onClick = { viewModel.preloadBookmarks() },
                        primary = true,
                        enabled = !isPreloading,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val progress = preloadProgress
                    var lastProgress by remember { mutableStateOf(progress) }
                    if (progress != null) lastProgress = progress
                    AnimatedVisibility(
                        visible = isPreloading && progress != null,
                        enter = MiooMotion.accordionEnter(preloadReducedMotion),
                        exit = MiooMotion.accordionExit(preloadReducedMotion)
                    ) {
                        lastProgress?.let { (current, total) ->
                            val targetFraction = if (total > 0) current.toFloat() / total.toFloat() else 0f
                            val animatedFraction by animateFloatAsState(
                                targetValue = targetFraction,
                                animationSpec = if (preloadReducedMotion) snap() else MiooMotion.tweenOut(200),
                                label = "preloadBookmarksProgress"
                            )
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LinearProgressIndicator(
                                        progress = { animatedFraction },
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
