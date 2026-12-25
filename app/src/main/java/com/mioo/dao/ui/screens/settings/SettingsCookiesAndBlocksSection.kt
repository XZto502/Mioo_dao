package com.mioo.dao.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.ui.components.timelineFilterSummary
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import org.json.JSONObject

internal fun LazyListScope.settingsCookiesItems(
    settingsProvider: () -> UserSettings,
    viewModel: SettingsViewModel,
    onScanQrClick: () -> Unit,
    onPickQrImageClick: () -> Unit,
    onOpenUserSystem: () -> Unit = {},
    cookiesModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "cookies_manage", contentType = "cookies_manage") {
        val settings = settingsProvider()
        var authMenuExpanded by remember { mutableStateOf(false) }
        SettingsGroupCard(
            modifier = cookiesModifierProvider(),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.COOKIES_MANAGE, true))
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Cookie, contentDescription = "饼干设置")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "发言饼干管理 (User Hash)",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "在此添加并选择发串和回复时使用的发言饼干 (userhash)。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onScanQrClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("扫码添加")
                    }
                    OutlinedButton(
                        onClick = onPickQrImageClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("相册选图扫码")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenUserSystem)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsHeaderIcon(Icons.Default.Language, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "X 岛用户系统",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "登录账号、领取饼干与一键同步到喵岛",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "打开 X 岛用户系统",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                val cookiesReducedMotion = isReducedMotionEnabled()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(if (cookiesReducedMotion) snap() else MiooMotion.softSpring())
                ) {
                if (settings.cookiesList.isEmpty()) {
                    Text(
                        text = "暂无发言饼干，请在上方添加或扫码导入",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                    )
                } else {
                    settings.cookiesList.forEachIndexed { index, cookie ->
                        val isSelected = settings.selectedCookieIndex == index
                        var displayName = cookie
                        try {
                            if (cookie.startsWith("{")) {
                                val json = JSONObject(cookie)
                                displayName = json.optString("name", "")
                                if (displayName.isEmpty()) {
                                    displayName = json.optString("cookie", "")
                                }
                                if (displayName.isEmpty()) {
                                    displayName = json.optString("userhash", cookie)
                                }
                            }
                        } catch (_: Exception) {
                        }
                        if (!cookie.startsWith("{")) displayName = cookie.take(6)
                        val sixId = cookieSixCharId(cookie)
                        val note = settings.cookieNotes[cookie].orEmpty()
                        val label = if (note.isNotBlank()) "$note · $displayName" else displayName

                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectCookie(index) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { viewModel.deleteCookie(cookie) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "删除饼干",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (sixId.isNotEmpty()) {
                                Text(
                                    text = "ID: $sixId",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 48.dp, bottom = 2.dp)
                                )
                            }
                            OutlinedTextField(
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = secondaryCardBackground(),
                                    unfocusedContainerColor = secondaryCardBackground(),
                                    focusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                shape = RoundedCornerShape(16.dp),
                                value = note,
                                onValueChange = { viewModel.setCookieNote(cookie, it) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 48.dp, end = 8.dp),
                                singleLine = true,
                                placeholder = { Text("备注名（如：日常饼干）") },
                                textStyle = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f)
                )

                val authOptions = remember(settings.cookiesList) {
                    listOf("" to "无 (不使用鉴权)") + settings.cookiesList.map { cookieStr ->
                        var displayName = cookieStr
                        try {
                            if (cookieStr.startsWith("{")) {
                                val json = JSONObject(cookieStr)
                                displayName = json.optString("name", "")
                                if (displayName.isEmpty()) displayName = json.optString("cookie", "")
                                if (displayName.isEmpty()) displayName = json.optString("userhash", cookieStr)
                            }
                        } catch (_: Exception) {
                        }
                        cookieStr to displayName
                    }
                }
                val selectedAuthIndex = authOptions.indexOfFirst { it.first == settings.authCookie }.coerceAtLeast(0)
                val isMiuixCookies = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
                if (isMiuixCookies) {
                    top.yukonga.miuix.kmp.extra.SuperDropdown(
                        title = "高级：鉴权饼干 (Auth)",
                        items = authOptions.map { it.second },
                        selectedIndex = selectedAuthIndex,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(optionHighlight(SettingsOptionIds.AUTH_COOKIE, true)),
                        onSelectedIndexChange = { idx ->
                            authOptions.getOrNull(idx)?.let { viewModel.updateAuthCookie(it.first) }
                        }
                    )
                } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.AUTH_COOKIE, true))
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Cookie, contentDescription = "鉴权饼干")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "高级：鉴权饼干 (Auth)",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box {
                    val authDisplayName = authOptions.getOrNull(selectedAuthIndex)?.second ?: "无 (不使用鉴权)"

                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp),
                        value = authDisplayName,
                        onValueChange = {},
                        label = { Text("当前鉴权饼干") },
                        readOnly = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth().clickable { authMenuExpanded = true },
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = Color.Transparent,
                            disabledContainerColor = secondaryCardBackground(),
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        trailingIcon = {
                            val reducedMotion = isReducedMotionEnabled()
                            val arrowRotation by animateFloatAsState(
                                targetValue = if (authMenuExpanded) 180f else 0f,
                                animationSpec = if (reducedMotion) snap() else MiooMotion.tweenOut(MiooMotion.DurationPress),
                                label = "authCookieArrow"
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "展开",
                                modifier = Modifier.graphicsLayer { rotationZ = arrowRotation }
                            )
                        }
                    )
                    com.mioo.dao.ui.designsystem.DaoPopupMenu(
                        expanded = authMenuExpanded,
                        onDismissRequest = { authMenuExpanded = false }
                    ) {
                        authOptions.forEachIndexed { idx, (value, label) ->
                            com.mioo.dao.ui.designsystem.DaoPopupMenuItem(
                                label = label,
                                selected = idx == selectedAuthIndex,
                                onClick = {
                                    viewModel.updateAuthCookie(value)
                                    authMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                }
                }
            }
        }
    }
    item(key = "cookies_confirm", contentType = "switch_card") {
        val settings = settingsProvider()
        SettingsGroupCard(modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.CONFIRM_COOKIE, false))) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsHeaderIcon(Icons.Default.Cookie, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("发送前确认饼干", style = settingsItemStyle())
                    Text(
                        text = "发送回复或新串前选择饼干",
                        fontSize = readingTextStyle(12f, 20f).fontSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                    )
                }
                com.mioo.dao.ui.designsystem.DaoSwitch(
                    checked = settings.confirmCookieBeforeSend,
                    onCheckedChange = viewModel::updateConfirmCookieBeforeSend
                )
            }
        }
    }
    item(key = "cookies_draft", contentType = "switch_card") {
        val settings = settingsProvider()
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth().then(optionHighlight(SettingsOptionIds.DRAFT_BOX, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Default.Save, contentDescription = "草稿箱")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "草稿箱",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "关闭后，回复不再自动保存，发串界面不再提供保存草稿功能",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.updateDraftBoxEnabled(!settings.draftBoxEnabled)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (settings.draftBoxEnabled) "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    com.mioo.dao.ui.designsystem.DaoSwitch(
                        checked = settings.draftBoxEnabled,
                        onCheckedChange = { viewModel.updateDraftBoxEnabled(it) }
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.settingsBlocksItems(
    settingsProvider: () -> UserSettings,
    forumGroupsProvider: () -> List<ForumGroup> = { emptyList() },
    viewModel: SettingsViewModel,
    onOpenTimelineFilter: () -> Unit = {},
    blocksModifierProvider: () -> Modifier = { Modifier },
    optionHighlight: (optionId: String, inner: Boolean) -> Modifier = { _, _ -> Modifier }
) {
    item(key = "blocks_manage", contentType = "blocks_manage") {
        val settings = settingsProvider()
        val forumGroups = forumGroupsProvider()
        val forumNameMap = remember(forumGroups) {
            forumGroups.flatMap { it.forums }.associate { it.id to it.name }
        }
        val timelineFilter = settings.timelineForumFilter
        SettingsGroupCard(
            modifier = blocksModifierProvider().then(optionHighlight(SettingsOptionIds.BLOCKS_MANAGE, false)),
            elevation = CardDefaults.cardElevation(0.dp)
        ) {
            val blocksReducedMotion = isReducedMotionEnabled()
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .animateContentSize(if (blocksReducedMotion) snap() else MiooMotion.softSpring())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(
                        imageVector = Icons.Default.Block,
                        contentDescription = "屏蔽管理"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "屏蔽管理",
                        style = settingsItemStyle()
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "管理综合线板块筛选（创作线等官方分线按官方规则展示），以及已屏蔽的串、发言饼干 ID 与关键字，也可在板块或串内长按卡片直接屏蔽。",
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(optionHighlight(SettingsOptionIds.TIMELINE_FORUM_FILTER, true))
                ) {
                    Text(
                        text = "时间线板块筛选",
                        fontSize = readingTextStyle(13f, 20f).fontSize,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenTimelineFilter)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FilterAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val modeTitle = when {
                                    !timelineFilter.isActive -> "全部板块"
                                    timelineFilter.mode == TimelineForumFilterMode.INCLUDE ->
                                        "仅显示 ${timelineFilter.selectedCount} 个板块"
                                    else ->
                                        "不显示 ${timelineFilter.selectedCount} 个板块"
                                }
                                Text(
                                    text = modeTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = timelineFilterSummary(timelineFilter, forumNameMap),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val timelineReducedMotion = isReducedMotionEnabled()
                            AnimatedVisibility(
                                visible = timelineFilter.isActive,
                                enter = MiooMotion.softEnter(timelineReducedMotion),
                                exit = MiooMotion.softExit(timelineReducedMotion)
                            ) {
                                Text(
                                    text = "恢复全部",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.updateTimelineForumFilter(TimelineForumFilter.NONE) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "设置时间线板块筛选",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "已屏蔽的串",
                    fontSize = readingTextStyle(13f, 20f).fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                if (settings.blockedThreads.isEmpty()) {
                    Text(
                        text = "暂无被屏蔽的串",
                        fontSize = readingTextStyle(12.5f, 20f).fontSize,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    settings.blockedThreads.forEach { threadId ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No.$threadId",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { viewModel.removeBlockedThread(threadId) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "取消屏蔽",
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

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "已屏蔽的发言饼干 ID",
                    fontSize = readingTextStyle(13f, 20f).fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                if (settings.blockedUsers.isEmpty()) {
                    Text(
                        text = "暂无被屏蔽的 ID",
                        fontSize = readingTextStyle(12.5f, 20f).fontSize,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    settings.blockedUsers.forEach { userHash ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = userHash,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { viewModel.removeBlockedUser(userHash) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "取消屏蔽",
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

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "已屏蔽的关键字",
                    fontSize = readingTextStyle(13f, 20f).fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(6.dp))

                var newKeyword by remember { mutableStateOf("") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp),
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        placeholder = { Text("输入要屏蔽的关键字...", style = MaterialTheme.typography.bodyMedium) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = secondaryCardBackground(),
                            unfocusedContainerColor = secondaryCardBackground()
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (newKeyword.isNotBlank()) {
                                viewModel.addBlockedKeyword(newKeyword.trim())
                                newKeyword = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "添加",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (settings.blockedKeywords.isEmpty()) {
                    Text(
                        text = "暂无屏蔽的关键字",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    settings.blockedKeywords.forEach { keyword ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = keyword,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { viewModel.removeBlockedKeyword(keyword) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "取消屏蔽",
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
}
