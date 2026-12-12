package com.mioo.dao.ui.screens.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import com.mioo.dao.ui.components.FumoEasterEggDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.mioo.dao.data.local.CustomKaomoji
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.ui.components.rememberResponsiveListFling
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    var showKaomojiManager by remember { mutableStateOf(false) }
    var confirmResetQuickInputs by remember { mutableStateOf(false) }
    var editingKaomoji by remember { mutableStateOf<CustomKaomoji?>(null) }
    val feedFoldersDialogState = remember { SettingsFeedFoldersDialogState() }
    var showUpdateChannelDialog by remember { mutableStateOf(false) }
    var pendingBackupSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBackupPicker by remember { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<BackupRepository.ImportResult?>(null) }
    var partialImport by remember { mutableStateOf<PartialBackupRestoreException?>(null) }
    var fumoDialogCode by remember { mutableStateOf<Int?>(null) }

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

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ScanContract()
    ) { result ->
        if (result.contents == null) return@rememberLauncherForActivityResult
        val cookieToAdd = parseImportedCookie(result.contents)
        if (cookieToAdd == null) {
            Toast.makeText(context, "无效的饼干二维码", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        viewModel.addCookie(cookieToAdd)
        Toast.makeText(context, "导入成功", Toast.LENGTH_SHORT).show()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scanQrFromUri(context, uri) { decodedText ->
                if (decodedText == null) {
                    Toast.makeText(context, "未在图片中检测到二维码", Toast.LENGTH_LONG).show()
                    return@scanQrFromUri
                }
                val cookieToAdd = parseImportedCookie(decodedText)
                if (cookieToAdd == null) {
                    Toast.makeText(context, "无效的饼干二维码", Toast.LENGTH_SHORT).show()
                    return@scanQrFromUri
                }
                viewModel.addCookie(cookieToAdd)
                Toast.makeText(context, "导入成功", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateSubscriptionNotifications(true)
            Toast.makeText(context, "已开启订阅通知", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.updateSubscriptionNotifications(false)
            Toast.makeText(context, "需要通知权限才能提醒新回复", Toast.LENGTH_SHORT).show()
        }
    }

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
        resolveSettingsSectionScrollTarget(target)?.let { (index, offsetDp) ->
            val offsetPx = with(density) { offsetDp.dp.roundToPx() }
            listState.scrollToItem(index, offsetPx)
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
            val matchedEasterEggs = remember(searchQuery) {
                if (!effectiveQuery) emptyList() else matchSettingsSearchEasterEggs(searchQuery)
            }
            if (effectiveQuery && (matchedSections.size != 1 || matchedEasterEggs.isNotEmpty())) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(secondaryCardBackground())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (matchedSections.isEmpty() && matchedEasterEggs.isEmpty()) {
                        Text(
                            text = "没有找到相关设置",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (matchedSections.size != 1 && matchedSections.isNotEmpty()) {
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
                    matchedEasterEggs.forEach { egg ->
                        val eggShape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(eggShape)
                                .background(secondaryPageBackground(), eggShape)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                    eggShape
                                )
                                .then(
                                    when (val action = egg.action) {
                                        SettingsEasterEggAction.None -> Modifier
                                        is SettingsEasterEggAction.OpenFumo -> Modifier.clickable {
                                            focusManager.clearFocus(force = true)
                                            keyboard?.hide()
                                            fumoDialogCode = action.statusCode
                                        }
                                        is SettingsEasterEggAction.JumpToSection -> Modifier.clickable {
                                            focusManager.clearFocus(force = true)
                                            keyboard?.hide()
                                            triggerSectionJump(action.sectionId)
                                        }
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = egg.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                                            .padding(horizontal = 7.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "彩蛋",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                Text(
                                    text = egg.summary,
                                    style = settingsDescriptionStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            egg.actionLabel?.let { label ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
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
            val responsiveFling = rememberResponsiveListFling()
            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                LazyColumn(
                    state = listState,
                    flingBehavior = responsiveFling,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "appearance_header", contentType = "section_header") {
                        Text(
                            text = "外观与主题",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item(key = "appearance_group", contentType = "appearance_group") {
                        AppearanceSettingsGroup(
                            settings = settings,
                            viewModel = viewModel,
                            cardModifier = Modifier.sectionHighlight(SettingsSectionIds.APPEARANCE)
                        )
                    }
                    item(key = "appearance_header_image", contentType = "appearance_header_image") {
                        SettingsGroupCard(
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.APPEARANCE)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SettingsHeaderIcon(Icons.Outlined.Image, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("自定义顶栏背景", style = settingsItemStyle())
                                }
                                com.mioo.dao.ui.components.HeaderImageSettingsContent()
                            }
                        }
                    }
                    settingsReadingItems(
                        settingsProvider = { settings },
                        forumPreviewLinesProvider = { forumPreviewLines },
                        viewModel = viewModel,
                        onShowKaomojiManager = { showKaomojiManager = true },
                        onConfirmResetQuickInputs = { confirmResetQuickInputs = true },
                        onImportFontClick = {
                            importFontLauncher.launch(
                                arrayOf("font/ttf", "font/otf", "font/ttc", "application/octet-stream", "*/*")
                            )
                        },
                        kaomojiModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.KAOMOJI)
                        },
                        readingModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.READING)
                        }
                    )
                    settingsCookiesAndBlocksItems(
                        settingsProvider = { settings },
                        viewModel = viewModel,
                        onScanQrClick = {
                            val options = ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setPrompt("请扫描含有饼干的二维码")
                                setBeepEnabled(false)
                                setOrientationLocked(true)
                                setCaptureActivity(CustomCaptureActivity::class.java)
                                setBarcodeImageEnabled(false)
                            }
                            scanLauncher.launch(options)
                        },
                        onPickQrImageClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        cookiesModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.COOKIES)
                        },
                        blocksModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.BLOCKS)
                        }
                    )
                    settingsFeedFoldersItems(
                        settingsProvider = { settings },
                        defaultFeedFolderUuidProvider = { defaultFeedFolderUuid },
                        viewModel = viewModel,
                        dialogState = feedFoldersDialogState
                    )
                    settingsSubscriptionItems(
                        settingsProvider = { settings },
                        viewModel = viewModel,
                        onRequestNotificationPermission = {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        cardModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.SUBSCRIPTION)
                        }
                    )
                    settingsSystemItems(
                        settingsProvider = { settings },
                        updateChannelProvider = { updateChannel },
                        predictiveBackEnabledProvider = { predictiveBackEnabled },
                        scrollTouchGuardEnabledProvider = { scrollTouchGuardEnabled },
                        allowThirdPartyProvider = { allowThirdParty },
                        hasShownComplianceDialogProvider = { consent?.hasShownComplianceDialog == true },
                        viewModel = viewModel,
                        onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                        onOpenOpenSourceCredits = onOpenOpenSourceCredits,
                        onOpenUpdateChannelDialog = { showUpdateChannelDialog = true },
                        onOpenBackupExport = {
                            pendingBackupSections = BackupRepository.ALL_SECTIONS.toSet()
                            showBackupPicker = true
                        },
                        onOpenBackupImport = {
                            importBackupFileLauncher.launch(
                                arrayOf("application/json", "text/plain", "application/octet-stream")
                            )
                        },
                        gesturesModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.GESTURES)
                        },
                        networkModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.NETWORK)
                        },
                        backupModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.BACKUP)
                        },
                        offlineAnchorModifierProvider = {
                            Modifier.fillMaxWidth()
                        },
                        offlineHighlightModifierProvider = {
                            Modifier.sectionHighlight(SettingsSectionIds.OFFLINE)
                        },
                        openSourceModifierProvider = {
                            Modifier
                                .fillMaxWidth()
                                .sectionHighlight(SettingsSectionIds.OPEN_SOURCE)
                        }
                    )
                }
            }
        }
        SettingsReadingDialogs(
            showKaomojiManager = showKaomojiManager,
            confirmResetQuickInputs = confirmResetQuickInputs,
            editingKaomoji = editingKaomoji,
            onDismissKaomojiManager = { showKaomojiManager = false },
            onDismissResetQuickInputs = { confirmResetQuickInputs = false },
            onEditKaomoji = { editingKaomoji = it }
        )
        SettingsFeedFoldersDialogs(
            settings = settings,
            viewModel = viewModel,
            dialogState = feedFoldersDialogState
        )
        SettingsSystemDialogs(
            updateChannel = updateChannel,
            showUpdateChannelDialog = showUpdateChannelDialog,
            showBackupPicker = showBackupPicker,
            pendingBackupSections = pendingBackupSections,
            importResult = importResult,
            partialImport = partialImport,
            viewModel = viewModel,
            onDismissUpdateChannel = { showUpdateChannelDialog = false },
            onDismissBackupPicker = { showBackupPicker = false },
            onBackupSectionsChange = { pendingBackupSections = it },
            onLaunchBackupExport = { fileName -> backupExportLauncher.launch(fileName) },
            onClearImportResult = { importResult = null },
            onClearPartialImport = { partialImport = null }
        )
        fumoDialogCode?.let { code ->
            FumoEasterEggDialog(
                allowThirdParty = allowThirdParty,
                initialCode = code,
                onDismiss = { fumoDialogCode = null }
            )
        }
    }
}

internal fun toggleSection(current: Set<String>, key: String): Set<String> =
    if (key in current) current - key else current + key
