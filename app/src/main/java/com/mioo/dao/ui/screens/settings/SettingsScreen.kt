package com.mioo.dao.ui.screens.settings

import com.mioo.dao.ui.screens.search.openAppDefaultLinksSettings

import androidx.compose.foundation.layout.heightIn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.TextField
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Image
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.ImageCacheLimit
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import kotlinx.coroutines.CancellationException
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit,
    onOpenNetworkDiagnostics: () -> Unit = {},
    onOpenOpenSourceCredits: () -> Unit = {},
    highlightSection: String? = null,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsState()
    val updateChannel by viewModel.updateChannel.collectAsState()
    val predictiveBackEnabled by viewModel.predictiveBackEnabled.collectAsState()
    val scrollTouchGuardEnabled by viewModel.scrollTouchGuardEnabled.collectAsState()
    val defaultFeedFolderUuid by viewModel.defaultFeedFolderUuid.collectAsState()
    val consent by viewModel.thirdPartyConsent.collectAsState()
    val allowThirdParty = consent?.allowThirdPartyServices == true
    val forumPreviewLines by viewModel.forumPreviewLines.collectAsState()

    val scrollState = rememberScrollState()
    val sectionPositions = remember { HashMap<String, Int>() }
    val contentOriginY = remember { floatArrayOf(0f) }

    var searching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val showSearch = searching || searchQuery.isNotEmpty()
    val searchFocus = remember { FocusRequester() }
    var searchFocusPending by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val reducedMotion = isReducedMotionEnabled()

    var activeHighlightSection by remember { mutableStateOf<String?>(null) }
    var highlightNonce by remember { mutableIntStateOf(0) }
    val highlightAlpha = remember { Animatable(0f) }
    val highlightPrimaryColor = MaterialTheme.colorScheme.primary
    val highlightShape = MaterialTheme.shapes.medium
    val scrollTopOffsetPx = with(LocalDensity.current) { 12.dp.roundToPx() }

    fun closeSearch() {
        searchFocusPending = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        searchQuery = ""
        searching = false
    }

    fun triggerSectionJump(sectionId: String) {
        activeHighlightSection = sectionId
        highlightNonce += 1
    }

    LaunchedEffect(highlightSection) {
        if (!highlightSection.isNullOrBlank()) {
            triggerSectionJump(highlightSection)
        }
    }

    LaunchedEffect(searchQuery) {
        if (!isEffectiveSettingsQuery(searchQuery)) return@LaunchedEffect
        kotlinx.coroutines.delay(180L)
        val firstMatch = matchSettingSectionMetas(searchQuery).firstOrNull() ?: return@LaunchedEffect
        triggerSectionJump(firstMatch.id)
    }

    LaunchedEffect(activeHighlightSection, highlightNonce) {
        val target = activeHighlightSection ?: return@LaunchedEffect
        withFrameNanos {}
        var targetY = sectionPositions[target]
        var attempts = 0
        while (targetY == null && attempts < 15) {
            withFrameNanos {}
            targetY = sectionPositions[target]
            attempts++
        }
        if (targetY != null) {
            val dest = (targetY - scrollTopOffsetPx).coerceAtLeast(0)
            scrollState.scrollTo(dest)
        }
        highlightAlpha.snapTo(0f)
        if (reducedMotion) {
            highlightAlpha.snapTo(1f)
            kotlinx.coroutines.delay(850L)
            highlightAlpha.snapTo(0f)
        } else {
            highlightAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180)
            )
            kotlinx.coroutines.delay(850L)
            highlightAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 600)
            )
        }
        activeHighlightSection = null
    }

    BackHandler(enabled = showSearch) {
        closeSearch()
    }

    fun Modifier.sectionAnchor(sectionId: String): Modifier = this.onGloballyPositioned { coords ->
        sectionPositions[sectionId] = (coords.positionInRoot().y - contentOriginY[0]).toInt()
    }

    fun Modifier.sectionHighlight(sectionId: String): Modifier = this.settingsSectionHighlight(
        isHighlighted = activeHighlightSection == sectionId,
        alphaProvider = { highlightAlpha.value },
        primaryColor = highlightPrimaryColor,
        shape = highlightShape
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AnimatedContent(
                        targetState = showSearch,
                        transitionSpec = {
                            fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                                fadeOut(tween(if (reducedMotion) 0 else 130))
                        },
                        label = "settingsSearch"
                    ) { active ->
                        if (active) {
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocus)
                                    .onGloballyPositioned {
                                        if (searchFocusPending) {
                                            searchFocusPending = false
                                            searchFocus.requestFocus()
                                        }
                                    },
                                singleLine = true,
                                placeholder = { Text("搜索设置", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus(force = true)
                                        keyboard?.hide()
                                        matchSettingSectionMetas(searchQuery).firstOrNull()?.let {
                                            triggerSectionJump(it.id)
                                        }
                                    }
                                ),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        } else {
                            Text("应用设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (showSearch) {
                            closeSearch()
                        } else {
                            searchFocusPending = true
                            searching = true
                        }
                    }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (showSearch) "关闭搜索" else "搜索设置"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DaoTheme.colors.glassTopBar
                )
            )
        },
        modifier = modifier.fillMaxSize(),
        containerColor = secondaryPageBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
        ) {
            val effectiveQuery = isEffectiveSettingsQuery(searchQuery)
            val matchedSections = remember(searchQuery) {
                if (!effectiveQuery) emptyList() else matchSettingSectionMetas(searchQuery)
            }
            if (effectiveQuery && matchedSections.size != 1) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(secondaryCardBackground())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (matchedSections.isEmpty()) {
                        Text(
                            text = "没有找到相关设置",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            matchedSections.forEach { section ->
                                val selected = activeHighlightSection == section.id
                                val pillShape = RoundedCornerShape(10.dp)
                                Box(
                                    modifier = Modifier
                                        .clip(pillShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else secondaryPageBackground(),
                                            pillShape
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                            pillShape
                                        )
                                        .clickable(
                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            focusManager.clearFocus(force = true)
                                            keyboard?.hide()
                                            triggerSectionJump(section.id)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            contentOriginY[0] = coords.positionInRoot().y
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

        Text(
            text = "外观与主题",
            style = settingsDescriptionStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.sectionAnchor(SettingsSectionIds.APPEARANCE)
        )
        AppearanceSettingsGroup(
            settings = settings,
            viewModel = viewModel,
            cardModifier = Modifier.sectionHighlight(SettingsSectionIds.APPEARANCE)
        )
        SettingsGroupCard(
            Modifier
                .fillMaxWidth()
                .sectionHighlight(SettingsSectionIds.APPEARANCE)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingsHeaderIcon(Icons.Outlined.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("自定义顶栏背景", style = settingsItemStyle())
                }
                com.mioo.dao.ui.components.HeaderImageSettingsContent()
            }
        }
        SettingsReadingSection(
            settings = settings,
            forumPreviewLines = forumPreviewLines,
            viewModel = viewModel,
            kaomojiModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.KAOMOJI)
                .sectionHighlight(SettingsSectionIds.KAOMOJI),
            readingModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.READING)
                .sectionHighlight(SettingsSectionIds.READING)
        )
        SettingsCookiesAndBlocksSection(
            settings = settings,
            viewModel = viewModel,
            cookiesModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.COOKIES)
                .sectionHighlight(SettingsSectionIds.COOKIES),
            blocksModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.BLOCKS)
                .sectionHighlight(SettingsSectionIds.BLOCKS)
        )
        SettingsFeedFoldersSection(
            settings = settings,
            defaultFeedFolderUuid = defaultFeedFolderUuid,
            viewModel = viewModel
        )
        SettingsSubscriptionSection(
            settings = settings,
            viewModel = viewModel,
            cardModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.SUBSCRIPTION)
                .sectionHighlight(SettingsSectionIds.SUBSCRIPTION)
        )
        SettingsSystemSection(
            settings = settings,
            updateChannel = updateChannel,
            predictiveBackEnabled = predictiveBackEnabled,
            scrollTouchGuardEnabled = scrollTouchGuardEnabled,
            allowThirdParty = allowThirdParty,
            hasShownComplianceDialog = consent?.hasShownComplianceDialog == true,
            viewModel = viewModel,
            onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
            onOpenOpenSourceCredits = onOpenOpenSourceCredits,
            gesturesModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.GESTURES)
                .sectionHighlight(SettingsSectionIds.GESTURES),
            networkModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.NETWORK)
                .sectionHighlight(SettingsSectionIds.NETWORK),
            backupModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.BACKUP)
                .sectionHighlight(SettingsSectionIds.BACKUP),
            offlineAnchorModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.OFFLINE),
            offlineHighlightModifier = Modifier.sectionHighlight(SettingsSectionIds.OFFLINE),
            openSourceModifier = Modifier
                .fillMaxWidth()
                .sectionAnchor(SettingsSectionIds.OPEN_SOURCE)
                .sectionHighlight(SettingsSectionIds.OPEN_SOURCE)
        )

        Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }
}

internal fun toggleSection(current: Set<String>, key: String): Set<String> =
    if (key in current) current - key else current + key
