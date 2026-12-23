package com.mioo.dao.ui.screens.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.mioo.dao.data.local.CustomKaomoji
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.PartialBackupRestoreException
import com.mioo.dao.ui.components.HeaderImageSettingsContent
import com.mioo.dao.ui.components.TimelineForumFilterSheet
import com.mioo.dao.ui.components.rememberResponsiveListFling
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.settingsItemStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsCategoryScreen(
    category: SettingsCategory,
    viewModel: SettingsViewModel,
    onBackClick: () -> Unit,
    onOpenNetworkDiagnostics: () -> Unit = {},
    onOpenOpenSourceCredits: () -> Unit = {},
    onOpenUserSystem: () -> Unit = {},
    highlightOptionId: String? = null,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsState()
    val updateChannel by viewModel.updateChannel.collectAsState()
    val predictiveBackEnabled by viewModel.predictiveBackEnabled.collectAsState()
    val swipeBackEnabled by viewModel.swipeBackEnabled.collectAsState()
    val swipeBackDirection by viewModel.swipeBackDirection.collectAsState()
    val scrollTouchGuardEnabled by viewModel.scrollTouchGuardEnabled.collectAsState()
    val defaultFeedFolderUuid by viewModel.defaultFeedFolderUuid.collectAsState()
    val consent by viewModel.thirdPartyConsent.collectAsState()
    val allowThirdParty = consent?.allowThirdPartyServices == true
    val forumPreviewLines by viewModel.forumPreviewLines.collectAsState()
    val threadTopBarSubtitleMode by viewModel.threadTopBarSubtitleMode.collectAsState()
    val uiStyle by viewModel.uiStyle.collectAsState()
    val forumGroups by viewModel.forumGroups.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val reducedMotion = isReducedMotionEnabled()

    var showKaomojiManager by remember { mutableStateOf(false) }
    var confirmResetQuickInputs by remember { mutableStateOf(false) }
    var editingKaomoji by remember { mutableStateOf<CustomKaomoji?>(null) }
    val feedFoldersDialogState = remember { SettingsFeedFoldersDialogState() }
    var showUpdateChannelDialog by remember { mutableStateOf(false) }
    var pendingBackupSections by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBackupPicker by remember { mutableStateOf(false) }
    var showTimelineFilterSheet by remember { mutableStateOf(false) }
    var importResult by remember { mutableStateOf<BackupRepository.ImportResult?>(null) }
    var partialImport by remember { mutableStateOf<PartialBackupRestoreException?>(null) }

    LaunchedEffect(category, settings.timelineForumFilter.isActive, showTimelineFilterSheet) {
        if (category == SettingsCategory.BLOCKS && (settings.timelineForumFilter.isActive || showTimelineFilterSheet)) {
            viewModel.ensureForumGroupsLoaded()
        }
    }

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

    var activeHighlightOptionId by remember { mutableStateOf<String?>(null) }
    var highlightNonce by remember { mutableIntStateOf(0) }
    val highlightAlpha = remember { Animatable(0f) }
    val highlightPrimaryColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(category, highlightOptionId) {
        if (!highlightOptionId.isNullOrBlank()) {
            val resolvedId = when (highlightOptionId) {
                SettingsOptionIds.NOTIFICATION_INTERVAL,
                SettingsOptionIds.NOTIFICATION_SCOPE,
                SettingsOptionIds.QUIET_HOURS ->
                    if (settings.subscriptionNotificationsEnabled) highlightOptionId else SettingsOptionIds.SUBSCRIPTION_NOTIFY
                else -> highlightOptionId
            }
            if (settingsCategoryForOption(resolvedId) == category) {
                activeHighlightOptionId = resolvedId
                highlightNonce += 1
            }
        }
    }

    LaunchedEffect(activeHighlightOptionId, highlightNonce, category) {
        val target = activeHighlightOptionId ?: return@LaunchedEffect
        resolveSettingsOptionScrollTargetInCategory(category, target)?.let { (index, defaultOffsetDp) ->
            val offsetDp = if (
                target == SettingsOptionIds.DESKTOP_WIDGET &&
                !settings.subscriptionNotificationsEnabled
            ) {
                120
            } else {
                defaultOffsetDp
            }
            val offsetPx = with(density) { offsetDp.dp.roundToPx() }
            if (reducedMotion) {
                listState.scrollToItem(index, offsetPx)
            } else {
                listState.animateScrollToItem(index, offsetPx)
            }
        }
        highlightAlpha.snapTo(0f)
        if (reducedMotion) {
            highlightAlpha.snapTo(1f)
            delay(1150L)
            highlightAlpha.snapTo(0f)
        } else {
            highlightAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = MiooMotion.EaseOut)
            )
            delay(1150L)
            highlightAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 850, easing = MiooMotion.EaseOut)
            )
        }
        activeHighlightOptionId = null
    }

    fun optionHighlightModifier(optionId: String, inner: Boolean): Modifier =
        Modifier.settingsOptionHighlight(
            isHighlighted = activeHighlightOptionId == optionId,
            alphaProvider = { highlightAlpha.value },
            primaryColor = highlightPrimaryColor,
            cornerRadiusDp = if (inner) 14.dp else 16.dp,
            insetDp = if (inner) 4.dp else 0.dp
        )

    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                com.mioo.dao.ui.designsystem.DaoLargeTopBar(
                    title = category.title,
                    scrollBehavior = miuixScrollBehavior,
                    onBackClick = onBackClick,
                    materialContainerColor = DaoTheme.colors.glassTopBar
                )
            },
            modifier = Modifier.fillMaxSize(),
            containerColor = secondaryPageBackground(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { paddingValues ->
            val responsiveFling = rememberResponsiveListFling()
            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                LazyColumn(
                    state = listState,
                    flingBehavior = responsiveFling,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .then(
                            if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                            else Modifier
                        )
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (category) {
                        SettingsCategory.COOKIES -> {
                            settingsCookiesItems(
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
                                onOpenUserSystem = onOpenUserSystem,
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.APPEARANCE -> {
                            item(key = "appearance_ui_style", contentType = "choice_card") {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    com.mioo.dao.ui.designsystem.DaoSmallTitle("界面风格")
                                    SettingsGroupCard(
                                        Modifier
                                            .fillMaxWidth()
                                            .then(optionHighlightModifier(SettingsOptionIds.UI_STYLE, false))
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!isMiuix) {
                                                Text("界面风格", style = settingsItemStyle())
                                            }
                                            Text(
                                                text = "切换界面组件与卡片风格，保留原有布局与手势习惯。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                com.mioo.dao.ui.designsystem.DaoChoicePill(
                                                    selected = uiStyle == com.mioo.dao.data.model.UiStyle.MATERIAL,
                                                    onClick = { viewModel.updateUiStyle(com.mioo.dao.data.model.UiStyle.MATERIAL) },
                                                    label = "默认 (Material)",
                                                    modifier = if (isMiuix) Modifier.weight(1f) else Modifier
                                                )
                                                com.mioo.dao.ui.designsystem.DaoChoicePill(
                                                    selected = uiStyle == com.mioo.dao.data.model.UiStyle.MIUIX,
                                                    onClick = { viewModel.updateUiStyle(com.mioo.dao.data.model.UiStyle.MIUIX) },
                                                    label = "HyperOS (Miuix)",
                                                    modifier = if (isMiuix) Modifier.weight(1f) else Modifier
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "appearance_group", contentType = "appearance_group") {
                                AppearanceSettingsGroup(
                                    settings = settings,
                                    viewModel = viewModel,
                                    optionHighlight = ::optionHighlightModifier
                                )
                            }
                            item(key = "appearance_header_image", contentType = "appearance_header_image") {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    com.mioo.dao.ui.designsystem.DaoSmallTitle("顶栏背景")
                                    SettingsGroupCard(
                                        Modifier
                                            .fillMaxWidth()
                                            .then(optionHighlightModifier(SettingsOptionIds.HEADER_IMAGE, false))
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
                                            HeaderImageSettingsContent()
                                        }
                                    }
                                }
                            }
                        }

                        SettingsCategory.READING -> {
                            settingsReadingItems(
                                settingsProvider = { settings },
                                forumPreviewLinesProvider = { forumPreviewLines },
                                threadTopBarSubtitleModeProvider = { threadTopBarSubtitleMode },
                                viewModel = viewModel,
                                onImportFontClick = {
                                    importFontLauncher.launch(
                                        arrayOf("font/ttf", "font/otf", "font/ttc", "application/octet-stream", "*/*")
                                    )
                                },
                                optionHighlight = ::optionHighlightModifier
                            )
                            settingsShareWatermarkItem(
                                settingsProvider = { settings },
                                viewModel = viewModel,
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.CREATION -> {
                            settingsCreationKaomojiItem(
                                onShowKaomojiManager = { showKaomojiManager = true },
                                onConfirmResetQuickInputs = { confirmResetQuickInputs = true },
                                optionHighlight = ::optionHighlightModifier
                            )
                            settingsCreatorModeItem(
                                settingsProvider = { settings },
                                viewModel = viewModel,
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.BLOCKS -> {
                            settingsBlocksItems(
                                settingsProvider = { settings },
                                forumGroupsProvider = { forumGroups },
                                viewModel = viewModel,
                                onOpenTimelineFilter = {
                                    viewModel.ensureForumGroupsLoaded()
                                    showTimelineFilterSheet = true
                                },
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.SUBSCRIPTION -> {
                            settingsFeedFoldersItems(
                                settingsProvider = { settings },
                                defaultFeedFolderUuidProvider = { defaultFeedFolderUuid },
                                viewModel = viewModel,
                                dialogState = feedFoldersDialogState,
                                optionHighlight = ::optionHighlightModifier
                            )
                            settingsSubscriptionItems(
                                settingsProvider = { settings },
                                viewModel = viewModel,
                                onRequestNotificationPermission = {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.NETWORK -> {
                            settingsNetworkItems(
                                settingsProvider = { settings },
                                allowThirdPartyProvider = { allowThirdParty },
                                hasShownComplianceDialogProvider = { consent?.hasShownComplianceDialog == true },
                                viewModel = viewModel,
                                onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.STORAGE -> {
                            settingsStorageItems(
                                settingsProvider = { settings },
                                viewModel = viewModel,
                                onOpenBackupExport = {
                                    pendingBackupSections = BackupRepository.ALL_SECTIONS.toSet()
                                    showBackupPicker = true
                                },
                                onOpenBackupImport = {
                                    importBackupFileLauncher.launch(
                                        arrayOf("application/json", "text/plain", "application/octet-stream")
                                    )
                                },
                                optionHighlight = ::optionHighlightModifier
                            )
                        }

                        SettingsCategory.SYSTEM -> {
                            settingsSystemCoreItems(
                                updateChannelProvider = { updateChannel },
                                swipeBackEnabledProvider = { swipeBackEnabled },
                                swipeBackDirectionProvider = { swipeBackDirection },
                                predictiveBackEnabledProvider = { predictiveBackEnabled },
                                scrollTouchGuardEnabledProvider = { scrollTouchGuardEnabled },
                                viewModel = viewModel,
                                onOpenUpdateChannelDialog = { showUpdateChannelDialog = true },
                                optionHighlight = ::optionHighlightModifier
                            )
                            settingsOpenSourceItem(
                                onOpenOpenSourceCredits = onOpenOpenSourceCredits,
                                optionHighlight = ::optionHighlightModifier
                            )
                        }
                    }
                }
            }

            if (category == SettingsCategory.CREATION) {
                SettingsReadingDialogs(
                    showKaomojiManager = showKaomojiManager,
                    confirmResetQuickInputs = confirmResetQuickInputs,
                    editingKaomoji = editingKaomoji,
                    onDismissKaomojiManager = { showKaomojiManager = false },
                    onDismissResetQuickInputs = { confirmResetQuickInputs = false },
                    onEditKaomoji = { editingKaomoji = it }
                )
            }
            if (category == SettingsCategory.SUBSCRIPTION) {
                SettingsFeedFoldersDialogs(
                    settings = settings,
                    viewModel = viewModel,
                    dialogState = feedFoldersDialogState
                )
            }
            if (category == SettingsCategory.STORAGE || category == SettingsCategory.SYSTEM) {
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
            }
        }

        if (category == SettingsCategory.BLOCKS && showTimelineFilterSheet) {
            TimelineForumFilterSheet(
                currentFilter = settings.timelineForumFilter,
                forumGroups = forumGroups,
                pinnedForums = settings.pinnedForums,
                onRetryLoadForums = { viewModel.ensureForumGroupsLoaded(forceRefresh = true) },
                onApply = { next ->
                    showTimelineFilterSheet = false
                    viewModel.updateTimelineForumFilter(next)
                },
                onDismiss = { showTimelineFilterSheet = false }
            )
        }
    }
}
