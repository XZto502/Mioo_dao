package com.mioo.dao.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.ui.components.FumoEasterEggDialog
import com.mioo.dao.ui.components.rememberResponsiveListFling
import com.mioo.dao.ui.designsystem.HyperGlassIconBadge
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.theme.CustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalCustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.rememberPressScale
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.ArrowBack
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit,
    onOpenCategory: (categoryId: String, highlightOptionId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsState()
    val consent by viewModel.thirdPartyConsent.collectAsState()
    val allowThirdParty = consent?.allowThirdPartyServices == true

    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var suggestionsExpanded by remember { mutableStateOf(false) }
    var fumoDialogCode by remember { mutableStateOf<Int?>(null) }

    val searchFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val reducedMotion = isReducedMotionEnabled()

    val showSearch = isSearchFocused || searchQuery.isNotEmpty()
    val effectiveQuery = isEffectiveSettingsQuery(searchQuery)
    val matchedOptions = remember(searchQuery, effectiveQuery) {
        if (!effectiveQuery) emptyList() else matchSettingOptions(searchQuery)
    }
    val matchedEasterEggs = remember(searchQuery, effectiveQuery) {
        if (!effectiveQuery) emptyList() else matchSettingsSearchEasterEggs(searchQuery)
    }

    fun closeSearch() {
        suggestionsExpanded = false
        searchQuery = ""
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = showSearch)
    BackHandler(enabled = showSearch) {
        closeSearch()
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val customSurfaceTheme = LocalCustomSurfaceTheme.current
    val cardBorder = if (!isDark && customSurfaceTheme != CustomSurfaceTheme.NONE) {
        readingCardBorder()
    } else {
        null
    }
    val searchBarShape = remember(isMiuix) {
        if (isMiuix) SmoothRoundedCornerShape(24.dp) else RoundedCornerShape(28.dp)
    }

    val miuixScrollBehavior = if (isMiuix) MiuixScrollBehavior() else null

    Box(modifier = modifier.fillMaxSize().background(secondaryPageBackground())) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isMiuix) Modifier else Modifier.statusBarsPadding())
        ) {
            if (isMiuix) {
                MiuixTopAppBar(
                    title = "设置",
                    largeTitle = "设置",
                    color = MiuixTheme.colorScheme.background,
                    scrollBehavior = miuixScrollBehavior,
                    horizontalPadding = 20.dp,
                    navigationIcon = {
                        MiuixIconButton(
                            modifier = Modifier.padding(start = 12.dp),
                            onClick = {
                                if (showSearch) closeSearch() else onBackClick()
                            }
                        ) {
                            Icon(
                                imageVector = MiuixIcons.ArrowBack,
                                contentDescription = if (showSearch) "关闭搜索" else "返回",
                                modifier = Modifier.size(22.dp),
                                tint = MiuixTheme.colorScheme.onBackground
                            )
                        }
                    }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = if (isMiuix) 6.dp else 10.dp, bottom = 8.dp)
            ) {
                val searchBorderColor by animateColorAsState(
                    targetValue = when {
                        isMiuix && !isSearchFocused -> Color.Transparent
                        isSearchFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    },
                    animationSpec = MiooMotion.colorTween(reducedMotion),
                    label = "settingsSearchBorder"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isMiuix) 46.dp else 54.dp),
                    shape = searchBarShape,
                    color = if (isMiuix) MiuixTheme.colorScheme.surface else secondaryCardBackground(),
                    shadowElevation = 0.dp,
                    border = if (searchBorderColor.alpha <= 0.001f) null else BorderStroke(1.dp, searchBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isMiuix) 12.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isMiuix) {
                            IconButton(
                                onClick = {
                                    if (showSearch) {
                                        closeSearch()
                                    } else {
                                        onBackClick()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (showSearch) "关闭搜索" else "返回",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Icon(
                                imageVector = HyperIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp).padding(end = 0.dp),
                                tint = MiuixTheme.colorScheme.onBackgroundVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    searchFocus.requestFocus()
                                    keyboard?.show()
                                }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索设置",
                                    style = readingTextStyle(16f, 22f),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    suggestionsExpanded = it.isNotBlank()
                                },
                                singleLine = true,
                                textStyle = readingTextStyle(16f, 22f).copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus(force = true)
                                        keyboard?.hide()
                                        matchSettingOptions(searchQuery).firstOrNull()?.let { match ->
                                            suggestionsExpanded = false
                                            settingsCategoryForOption(match.option.id)?.let { category ->
                                                onOpenCategory(category.id, match.option.id)
                                            }
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocus)
                                    .onFocusChanged { focusState ->
                                        isSearchFocused = focusState.isFocused
                                        if (focusState.isFocused && searchQuery.isNotBlank()) {
                                            suggestionsExpanded = true
                                        }
                                    }
                            )
                        }
                        if (isMiuix) {
                            AnimatedVisibility(
                                visible = searchQuery.isNotEmpty(),
                                enter = MiooMotion.softEnter(reducedMotion),
                                exit = MiooMotion.softExit(reducedMotion)
                            ) {
                                IconButton(
                                    onClick = {
                                        searchQuery = ""
                                        suggestionsExpanded = false
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "清除搜索",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Crossfade(
                                targetState = searchQuery.isNotEmpty(),
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "settingsSearchAction"
                            ) { hasQuery ->
                                if (hasQuery) {
                                    IconButton(
                                        onClick = {
                                            searchQuery = ""
                                            suggestionsExpanded = false
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "清除搜索",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            searchFocus.requestFocus()
                                            keyboard?.show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "搜索设置",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                val responsiveFling = rememberResponsiveListFling()
                val cookiesSubtitle = remember(
                    settings.cookiesList,
                    settings.selectedCookieIndex,
                    settings.cookieNotes
                ) {
                    formatCookiesCategorySubtitle(settings)
                }

                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    LazyColumn(
                        flingBehavior = responsiveFling,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                                else Modifier
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isMiuix) 8.dp else 14.dp)
                    ) {
                        items(
                            items = SETTINGS_CATEGORY_GROUPS,
                            key = { group -> group.first().id }
                        ) { group ->
                            if (isMiuix) {
                                val groupHeader = when (group.first().groupIndex) {
                                    0 -> "账号与发言"
                                    1 -> "外观与阅读"
                                    2 -> "筛选与订阅"
                                    else -> "网络与系统"
                                }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    MiuixSmallTitle(
                                        text = groupHeader,
                                        insideMargin = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp)
                                    )
                                    MiuixCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 16.dp,
                                        color = secondaryCardBackground()
                                    ) {
                                        group.forEachIndexed { index, category ->
                                            val subtitle = if (category == SettingsCategory.COOKIES) {
                                                cookiesSubtitle
                                            } else {
                                                category.defaultSubtitle
                                            }
                                            val (hyperIcon, hyperTint) = category.toHyperIconAndTint()
                                            SuperArrow(
                                                title = category.title,
                                                summary = subtitle,
                                                leftAction = {
                                                    HyperGlassIconBadge(
                                                        icon = hyperIcon,
                                                        tint = hyperTint,
                                                        isDark = isDark,
                                                        modifier = Modifier.padding(end = 12.dp)
                                                    )
                                                },
                                                onClick = { onOpenCategory(category.id, null) }
                                            )
                                            if (index < group.lastIndex) {
                                                MiuixHorizontalDivider(
                                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                                    thickness = 0.5.dp,
                                                    color = MiuixTheme.colorScheme.dividerLine
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    group.forEachIndexed { index, category ->
                                        val shape = expressiveGroupItemShape(index, group.size)
                                        val subtitle = if (category == SettingsCategory.COOKIES) {
                                            cookiesSubtitle
                                        } else {
                                            category.defaultSubtitle
                                        }
                                        SettingsCategoryRowCard(
                                            icon = category.toIcon(),
                                            title = category.title,
                                            subtitle = subtitle,
                                            shape = shape,
                                            isDark = isDark,
                                            border = cardBorder,
                                            onClick = { onOpenCategory(category.id, null) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (effectiveQuery && suggestionsExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                suggestionsExpanded = false
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                            }
                    )
                }

                SettingsSearchSuggestionsPanel(
                    visible = effectiveQuery && suggestionsExpanded,
                    query = searchQuery,
                    matchedOptions = matchedOptions,
                    matchedEasterEggs = matchedEasterEggs,
                    activeHighlightOptionId = null,
                    reducedMotion = reducedMotion,
                    onSelectOption = { option ->
                        suggestionsExpanded = false
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                        settingsCategoryForOption(option.id)?.let { category ->
                            onOpenCategory(category.id, option.id)
                        }
                    },
                    onSelectEasterEgg = { egg ->
                        when (val action = egg.action) {
                            SettingsEasterEggAction.None -> Unit
                            is SettingsEasterEggAction.OpenFumo -> {
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                                fumoDialogCode = action.statusCode
                            }
                            is SettingsEasterEggAction.JumpToSection -> {
                                suggestionsExpanded = false
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                                val targetCategory = settingsCategoryForSection(action.sectionId)
                                val targetOption = defaultOptionIdForSection(action.sectionId)
                                if (targetCategory != null) {
                                    onOpenCategory(targetCategory.id, targetOption)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(2f)
                )
            }
        }

        fumoDialogCode?.let { code ->
            FumoEasterEggDialog(
                allowThirdParty = allowThirdParty,
                initialCode = code,
                onDismiss = { fumoDialogCode = null }
            )
        }
    }
}

private fun expressiveGroupItemShape(index: Int, size: Int): RoundedCornerShape = when {
    size <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == size - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

@Composable
private fun SettingsCategoryRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    isDark: Boolean,
    border: BorderStroke?,
    onClick: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, MiooMotion.ScaleCardPress)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsPressScale(pressScale)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            ),
        shape = shape,
        color = secondaryCardBackground(),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        color = primaryColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = primaryColor
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = readingTextStyle(16f, 22f, FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = readingTextStyle(13f, 18f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun SettingsCategory.toIcon(): ImageVector = when (this) {
    SettingsCategory.COOKIES -> Icons.Default.Cookie
    SettingsCategory.APPEARANCE -> Icons.Default.Palette
    SettingsCategory.READING -> Icons.Default.MenuBook
    SettingsCategory.CREATION -> Icons.Default.Mood
    SettingsCategory.BLOCKS -> Icons.Default.Block
    SettingsCategory.SUBSCRIPTION -> Icons.Outlined.Notifications
    SettingsCategory.NETWORK -> Icons.Default.Wifi
    SettingsCategory.STORAGE -> Icons.Default.Backup
    SettingsCategory.SYSTEM -> Icons.Default.Gesture
}

private fun SettingsCategory.toHyperIconAndTint(): Pair<ImageVector, Color> = when (this) {
    SettingsCategory.COOKIES -> HyperIcons.Cookie to Color(0xFFE68A2E)
    SettingsCategory.APPEARANCE -> HyperIcons.Palette to Color(0xFF3482FF)
    SettingsCategory.READING -> HyperIcons.ReadingBook to Color(0xFF1FB86A)
    SettingsCategory.CREATION -> HyperIcons.ComposePen to Color(0xFF7C5CFF)
    SettingsCategory.BLOCKS -> HyperIcons.ShieldBlock to Color(0xFFF04E58)
    SettingsCategory.SUBSCRIPTION -> HyperIcons.BellOn to Color(0xFFEC4899)
    SettingsCategory.NETWORK -> HyperIcons.WifiSignal to Color(0xFF0EA5E9)
    SettingsCategory.STORAGE -> HyperIcons.StorageBox to Color(0xFF14B8A6)
    SettingsCategory.SYSTEM -> HyperIcons.SystemTune to Color(0xFF6366F1)
}

private fun formatCookiesCategorySubtitle(settings: UserSettings): String {
    val cookies = settings.cookiesList
    if (cookies.isEmpty()) return SettingsCategory.COOKIES.defaultSubtitle
    val selected = cookies.getOrNull(settings.selectedCookieIndex) ?: cookies.first()
    val note = settings.cookieNotes[selected].orEmpty().trim()
    val display = if (note.isNotBlank()) {
        note
    } else {
        extractCookieDisplayName(selected)
    }
    return if (display.isNotBlank()) {
        "当前：$display · 发送确认、草稿箱"
    } else {
        "已添加 ${cookies.size} 块饼干 · 发送确认、草稿箱"
    }
}

private fun extractCookieDisplayName(cookie: String): String {
    if (cookie.startsWith("{")) {
        return runCatching {
            val json = JSONObject(cookie)
            json.optString("name", "")
                .ifBlank { json.optString("cookie", "") }
                .ifBlank { json.optString("userhash", "") }
        }.getOrDefault("")
    }
    return cookie.take(6)
}
