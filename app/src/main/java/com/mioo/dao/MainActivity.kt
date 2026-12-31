package com.mioo.dao

import com.mioo.dao.utils.isNewerVersion

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import android.os.Build
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.ThemeSchedule
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.repository.SettingsRepository
import com.mioo.dao.data.repository.UpdateRepository
import com.mioo.dao.ui.navigation.MiooDaoNavGraph
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.LocalReducedMotionEnabled
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.MiooDaoTheme
import com.mioo.dao.ui.theme.ThemeSchedulePolicy
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.installImmersiveBarGuard
import com.mioo.dao.ui.theme.isActivitySystemBarsOverridden
import com.mioo.dao.ui.theme.removeImmersiveBarGuard
import com.mioo.dao.utils.ThreadLinkParser
import com.mioo.dao.utils.UpdatePromptController
import com.mioo.dao.ui.components.LocalScrollTouchGuardEnabled
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

val LocalThirdPartyServicesAllowed = staticCompositionLocalOf { false }
val LocalPredictiveBackEnabled = staticCompositionLocalOf { false }
val LocalSwipeBackEnabled = staticCompositionLocalOf { true }
val LocalSwipeBackDirection = staticCompositionLocalOf { com.mioo.dao.data.model.SwipeBackDirection.RIGHT }

/** Lazy resolve of UpdateRepository so MainActivity cold create does not require it. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface UpdateRepositoryEntryPoint {
    fun updateRepository(): UpdateRepository
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    // ThreadRepository is NOT field-injected: avoids pulling the full network/Room graph
    // into Activity creation. Update-check resolves it lazily after cold list settles.

    private var initialExternalThreadIdState = mutableStateOf<String?>(null)
    private var pendingThreadIdState = mutableStateOf<String?>(null)
    private var pendingJumpToLatestState = mutableStateOf(false)
    private val pendingHomeTabState = mutableStateOf<Int?>(null)
    private val pendingSettingsSectionState = mutableStateOf<String?>(null)

    /** Clipboard-detected 8-digit thread id awaiting user confirmation. */
    private var clipboardThreadCandidate = mutableStateOf<String?>(null)
    private val reducedMotionState = mutableStateOf(false)
    private var suppressClipboardUntilNextBackground = false
    private val volumeKeyDispatcher = com.mioo.dao.ui.components.VolumeKeyDispatcher()

    /**
     * Fingerprint of clipboard content already handled (accept or dismiss).
     * Only suppress while the clipboard content is unchanged.
     * 进程级：Activity 重建（深浅色切换/语言切换/进程恢复）后不再对同一段剪贴板重复弹窗。
     */
    companion object {
        @Volatile private var lastPromptedClipboardHash: Int? = null

        fun markInternalClipboardCopy(text: String) {
            lastPromptedClipboardHash = text.hashCode()
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    /** Re-clears a white navigation scrim after IME / OEM layout passes. */
    private var immersiveBarGuard: android.view.ViewTreeObserver.OnGlobalLayoutListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Seamless launch: splash color matches Compose background and exits immediately.
        installSplashScreen()

        // Transparent scrims so the gesture "小白条" / nav bar area shows app content.
        applyImmersiveSystemBars(darkTheme = false)

        super.onCreate(savedInstanceState)
        immersiveBarGuard = installImmersiveBarGuard()
        suppressClipboardUntilNextBackground = savedInstanceState != null

        // Edge-to-edge + Compose-owned IME insets (manifest: adjustNothing).
        // Decor does not fit system windows so WindowInsets.ime animates smoothly into Compose.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyPreferredHighRefreshRate()

        val routing = resolveLaunchThreadRouting(
            isActionView = intent?.action == Intent.ACTION_VIEW,
            extraThreadId = intent?.getStringExtra(com.mioo.dao.notification.SubscriptionNotifier.EXTRA_THREAD_ID),
            parsedThreadId = parsePendingThreadId(intent),
            jumpToLatest = intent?.getBooleanExtra(
                com.mioo.dao.notification.SubscriptionNotifier.EXTRA_JUMP_TO_LATEST,
                false
            ) == true,
            isRecreated = savedInstanceState != null
        )
        initialExternalThreadIdState.value = routing.initialExternalThreadId
        pendingThreadIdState.value = routing.pendingThreadId
        pendingJumpToLatestState.value = routing.pendingJumpToLatest
        if (savedInstanceState == null) {
            applyWidgetDestinationExtras(intent)
        }
        reducedMotionState.value = isReducedMotionEnabled(this)

        // Clipboard after cold list is interactive — never compete with first paint.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(2500)
                checkClipboardForThreadId()
                delay(1000)
                checkClipboardForThreadId()
            }
        }

        setContent {
            val initialThemeConfig = remember {
                val boot = settingsRepository.startupBootstrap
                ThemeConfig(
                    themeMode = boot.themeMode,
                    themeColor = boot.themeColor,
                    fontSizeScale = boot.fontSizeScale,
                    lineHeightScale = boot.lineHeightScale,
                    chineseFont = boot.chineseFont,
                    englishFont = boot.englishFont,
                    dataSaverEnabled = boot.dataSaverEnabled,
                    glassEffectEnabled = boot.glassEffectEnabled
                )
            }
            val themeConfig by remember {
                settingsRepository.settings
                    .map {
                        ThemeConfig(
                            themeMode = it.themeMode,
                            themeColor = it.themeColor,
                            fontSizeScale = it.fontSizeScale,
                            lineHeightScale = it.lineHeightScale,
                            chineseFont = it.chineseFont,
                            englishFont = it.englishFont,
                            dataSaverEnabled = it.dataSaverEnabled,
                            glassEffectEnabled = it.glassEffectEnabled,
                            themeSchedule = it.themeSchedule
                        )
                    }
                    .distinctUntilChanged()
            }.collectAsState(initial = initialThemeConfig)

            val (themeMode, themeColor, fontSizeScale, lineHeightScale, chineseFont, englishFont, dataSaverEnabled, glassEffectEnabled, themeSchedule) = themeConfig
            var scheduledDark by remember(themeSchedule) {
                mutableStateOf(ThemeSchedulePolicy.isDarkNow(themeSchedule))
            }
            LaunchedEffect(themeSchedule) {
                if (!themeSchedule.enabled) return@LaunchedEffect
                while (true) {
                    scheduledDark = ThemeSchedulePolicy.isDarkNow(themeSchedule)
                    delay(ThemeSchedulePolicy.millisUntilNextBoundary(themeSchedule).coerceAtMost(60_000L))
                }
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, themeSchedule) {
                if (!themeSchedule.enabled) {
                    onDispose {}
                } else {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            scheduledDark = ThemeSchedulePolicy.isDarkNow(themeSchedule)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
            }
            val darkTheme = if (themeSchedule.enabled) {
                scheduledDark
            } else {
                when (themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            }

            // Keep system bars immersive when app theme changes (deduplicated to avoid redundant binder IPC).
            val targetLightStatusBars = com.mioo.dao.ui.theme.activeLightStatusBarsOverride ?: !darkTheme
            val lastSystemBarState = remember { arrayOfNulls<Boolean>(2) }
            DisposableEffect(darkTheme, targetLightStatusBars) {
                if (!isActivitySystemBarsOverridden &&
                    (lastSystemBarState[0] != darkTheme || lastSystemBarState[1] != targetLightStatusBars)
                ) {
                    applyImmersiveSystemBars(
                        darkTheme = darkTheme,
                        lightStatusBars = targetLightStatusBars
                    )
                    lastSystemBarState[0] = darkTheme
                    lastSystemBarState[1] = targetLightStatusBars
                }
                onDispose { }
            }

            val initialExternalThreadId by initialExternalThreadIdState
            val pendingThreadId by pendingThreadIdState
            val pendingJumpToLatest by pendingJumpToLatestState
            val clipboardThreadId by clipboardThreadCandidate

            val updateChannel by settingsRepository.updateChannel.collectAsState()
            val consent by settingsRepository.thirdPartyConsent.collectAsState()
            val predictiveBackEnabled by settingsRepository.predictiveBackEnabled.collectAsState()
            val swipeBackEnabled by settingsRepository.swipeBackEnabled.collectAsState()
            val swipeBackDirection by settingsRepository.swipeBackDirection.collectAsState()
            val scrollTouchGuardEnabled by settingsRepository.scrollTouchGuardEnabled.collectAsState()
            val uiStyle by settingsRepository.uiStyle.collectAsState()
            val errorFumoEasterEggEnabled by remember {
                settingsRepository.settings
                    .map { it.errorFumoEasterEggEnabled }
                    .distinctUntilChanged()
            }.collectAsState(initial = true)
            val allowThirdParty = consent?.allowThirdPartyServices == true
            // Restarting the effect cancels the startup check if consent is withdrawn.
            LaunchedEffect(allowThirdParty, updateChannel) {
                if (!allowThirdParty) {
                    if (UpdatePromptController.release != null) UpdatePromptController.dismiss()
                    if (consent != null) com.mioo.dao.utils.UpdateDownloader.cancelActiveDownload(applicationContext)
                    return@LaunchedEffect
                }
                UpdatePromptController.onChannelChanged(updateChannel)
                delay(10000)
                val updateRepo = runCatching {
                    EntryPointAccessors.fromApplication(
                        applicationContext,
                        UpdateRepositoryEntryPoint::class.java
                    ).updateRepository()
                }.getOrNull() ?: return@LaunchedEffect
                runCatching {
                    updateRepo.checkLatestRelease().collect { response ->
                        if (response is XdResponse.Success) {
                            val release = response.data
                            val currentVersion = getAppVersionName()
                            if (isNewerVersion(currentVersion, release.tagName)) {
                                // 剪贴板弹窗未处理完不叠加更新弹窗（两个模态会互相压盖）
                                while (clipboardThreadId != null) delay(800)
                                UpdatePromptController.offerAutomatic(release)
                            }
                        }
                    }
                }
            }

            val reducedMotion by reducedMotionState
            androidx.compose.runtime.CompositionLocalProvider(
                LocalReducedMotionEnabled provides reducedMotion
            ) {
            MiooDaoTheme(
                darkTheme = darkTheme,
                themeColor = themeColor,
                fontSizeScale = fontSizeScale,
                lineHeightScale = lineHeightScale,
                chineseFont = chineseFont,
                englishFont = englishFont,
                dataSaverEnabled = dataSaverEnabled,
                glassEffectEnabled = glassEffectEnabled,
                uiStyle = uiStyle
            ) {
                CompositionLocalProvider(
                    LocalThirdPartyServicesAllowed provides allowThirdParty,
                    LocalPredictiveBackEnabled provides predictiveBackEnabled,
                    LocalSwipeBackEnabled provides swipeBackEnabled,
                    LocalSwipeBackDirection provides swipeBackDirection,
                    LocalScrollTouchGuardEnabled provides scrollTouchGuardEnabled,
                    com.mioo.dao.ui.components.LocalVolumeKeyDispatcher provides volumeKeyDispatcher,
                    com.mioo.dao.ui.components.LocalNetworkErrorEasterEggProvider provides remember(errorFumoEasterEggEnabled, allowThirdParty) {
                        com.mioo.dao.ui.components.FumoNetworkErrorEasterEggProvider(
                            enabled = errorFumoEasterEggEnabled,
                            allowThirdPartyServices = allowThirdParty
                        )
                    },
                    com.mioo.dao.ui.components.LocalNetworkErrorFumoEnabled provides errorFumoEasterEggEnabled,
                    com.mioo.dao.ui.components.LocalNetworkErrorFumoToggle provides remember(settingsRepository) {
                        { enabled -> settingsRepository.updateErrorFumoEasterEggEnabled(enabled) }
                    },
                    com.mioo.dao.ui.components.LocalFumoSeenRecorder provides remember(settingsRepository) {
                        { code -> settingsRepository.recordSeenFumoCode(code) }
                    }
                ) {
                    MiooDaoNavGraph(
                        initialThreadId = initialExternalThreadId,
                        pendingThreadId = pendingThreadId,
                        pendingJumpToLatest = pendingJumpToLatest,
                        pendingHomeTab = pendingHomeTabState.value,
                        pendingSettingsSection = pendingSettingsSectionState.value,
                        onPendingThreadConsumed = {
                            pendingThreadIdState.value = null
                            pendingJumpToLatestState.value = false
                            intent?.removeExtra(com.mioo.dao.notification.SubscriptionNotifier.EXTRA_THREAD_ID)
                            intent?.removeExtra(com.mioo.dao.notification.SubscriptionNotifier.EXTRA_JUMP_TO_LATEST)
                            if (intent?.action == Intent.ACTION_SEND) {
                                intent?.removeExtra(Intent.EXTRA_TEXT)
                            }
                        },
                        onPendingWidgetDestinationConsumed = {
                            pendingHomeTabState.value = null
                            pendingSettingsSectionState.value = null
                            intent?.removeExtra(com.mioo.dao.notification.SubscriptionWidgetProvider.EXTRA_OPEN_TAB_INDEX)
                            intent?.removeExtra(com.mioo.dao.notification.SubscriptionWidgetProvider.EXTRA_OPEN_SETTINGS_SECTION)
                        }
                    )
                }

                if (consent?.hasShownComplianceDialog == false) {
                    com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog(
                        onDismissRequest = {},
                        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                        applyImmersiveEffect = false,
                        title = { Text("使用须知与第三方服务说明") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("本软件（喵岛）是由 Sanae-Koishi 开发的第三方客户端，不受 X 岛官方支持。使用时您的数据安全与数据泄露风险无法由 X 岛本身保证。",
                                    fontWeight = FontWeight.Bold)
                                Text("版块与串内容来自 X 岛（www.nmbxd.com）。饼干、浏览历史、本地收藏和草稿保存在手机上。发串或回复时，饼干和发言内容会发送给 X 岛。云端收藏通过 X 岛服务同步。")
                                Text("可选的第三方服务", fontWeight = FontWeight.Bold)
                                Text("更新检查和下载连接 GitHub、jsDelivr、ghproxy.net 或 ghfast.top 获取版本信息和安装包，不发送饼干、串内容或本地记录。")
                                Text("主动使用外部搜索时会将关键词交给所选搜索引擎。主动使用以图搜源时会将公开图片链接交给 SauceNAO、Ascii2d 或 Yandex。")
                                Text("网络兼容模式可能通过阿里 DNS 或腾讯 DNS 解析 X 岛 API 域名。解析服务只收到域名查询。")
                                Text("主动打开串内或关于页面中的链接时，浏览器会访问对应网站。")
                                Text("拒绝后仍可浏览 X 岛、发串、回复和使用收藏与饼干功能。你可以在设置中更改选择。")
                            }
                        },
                        confirmButton = { dismiss ->
                            Button(onClick = { dismiss { lifecycleScope.launch { settingsRepository.saveThirdPartyConsent(true) } } }) {
                                Text("同意并继续")
                            }
                        },
                        dismissButton = { dismiss ->
                            TextButton(onClick = { dismiss { lifecycleScope.launch { settingsRepository.saveThirdPartyConsent(false) } } }) {
                                Text("拒绝第三方服务")
                            }
                        }
                    )
                }

                clipboardThreadId?.takeIf { consent?.hasShownComplianceDialog == true }?.let { threadId ->
                    com.mioo.dao.ui.designsystem.DaoConfirmDialog(
                        title = "打开串？",
                        message = "剪贴板中检测到串号 No.$threadId，是否跳转打开？",
                        confirmText = "打开",
                        dismissText = "忽略",
                        onDismiss = { markClipboardPromptHandled() },
                        onConfirm = { pendingThreadIdState.value = threadId }
                    )
                }

                UpdatePromptController.release?.takeIf { allowThirdParty }?.let { release ->
                    com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog(
                        onDismissRequest = { UpdatePromptController.dismiss() },
                        title = { Text("发现新版本 (${release.tagName})") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                androidx.compose.material3.Surface(
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(if (release.prerelease) "测试版" else "正式版",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                if (!release.name.isNullOrBlank()) {
                                    Text(
                                        text = release.name,
                                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                if (!release.body.isNullOrBlank()) {
                                    Text(
                                        text = release.body,
                                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                                    )
                                } else {
                                    Text("没有提供更新说明。")
                                }
                            }
                        },
                        confirmButton = { dismiss ->
                            TextButton(
                                onClick = {
                                    if (settingsRepository.thirdPartyConsent.value?.allowThirdPartyServices != true) return@TextButton
                                    dismiss {
                                        UpdatePromptController.startDownload()
                                        com.mioo.dao.utils.UpdateDownloader.downloadAndInstall(this@MainActivity, release)
                                    }
                                }
                            ) {
                                Text("立即更新")
                            }
                        },
                        dismissButton = { dismiss ->
                            TextButton(onClick = { dismiss(null) }) {
                                Text("以后再说")
                            }
                        }
                    )
                }
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyPreferredHighRefreshRate()
        reducedMotionState.value = isReducedMotionEnabled(this)
    }

    private fun applyPreferredHighRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode
            val current = DisplayModeCandidate(
                modeId = currentMode.modeId,
                physicalWidth = currentMode.physicalWidth,
                physicalHeight = currentMode.physicalHeight,
                refreshRate = currentMode.refreshRate
            )
            val supported = activeDisplay.supportedModes.map { mode ->
                DisplayModeCandidate(
                    modeId = mode.modeId,
                    physicalWidth = mode.physicalWidth,
                    physicalHeight = mode.physicalHeight,
                    refreshRate = mode.refreshRate
                )
            }
            val best = selectHighestSameResolutionMode(current = current, supported = supported)
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != best.modeId || attrs.preferredRefreshRate != best.refreshRate) {
                attrs.preferredDisplayModeId = best.modeId
                attrs.preferredRefreshRate = best.refreshRate
                window.attributes = attrs
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // Most reliable moment to read the clipboard on modern Android
            mainHandler.post { checkClipboardForThreadId() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingThreadIdState.value = parsePendingThreadId(intent)
        pendingJumpToLatestState.value =
            intent.getBooleanExtra(com.mioo.dao.notification.SubscriptionNotifier.EXTRA_JUMP_TO_LATEST, false)
        applyWidgetDestinationExtras(intent)
        reducedMotionState.value = isReducedMotionEnabled(this)
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (event != null && volumeKeyDispatcher.dispatchAndroidKeyEvent(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (event != null && volumeKeyDispatcher.dispatchAndroidKeyEvent(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun applyWidgetDestinationExtras(intent: Intent?) {
        if (intent == null) return
        val section = intent.getStringExtra(
            com.mioo.dao.notification.SubscriptionWidgetProvider.EXTRA_OPEN_SETTINGS_SECTION
        )?.takeIf { it.isNotBlank() }
        if (section != null) {
            pendingSettingsSectionState.value = section
        }
        val tabIndex = intent.getIntExtra(
            com.mioo.dao.notification.SubscriptionWidgetProvider.EXTRA_OPEN_TAB_INDEX,
            -1
        )
        if (tabIndex in 0..3) {
            pendingHomeTabState.value = tabIndex
        }
    }

    private fun parsePendingThreadId(intent: Intent?): String? {
        if (intent == null) return null
        // Notification tap (X-island subscription / favorite updates)
        intent.getStringExtra(com.mioo.dao.notification.SubscriptionNotifier.EXTRA_THREAD_ID)
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return ThreadLinkParser.parseThreadId(intent)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            suppressClipboardUntilNextBackground = false
        }
    }

    override fun onDestroy() {
        removeImmersiveBarGuard(immersiveBarGuard)
        immersiveBarGuard = null
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun markClipboardPromptHandled() {
        lastPromptedClipboardHash = readClipboardText()?.hashCode()
        clipboardThreadCandidate.value = null
    }

    private var clipboardReadJob: kotlinx.coroutines.Job? = null

    private fun checkClipboardForThreadId() {
        if (isFinishing || isDestroyed) return
        // Do not re-prompt after configuration changes (e.g., screen rotation)
        if (suppressClipboardUntilNextBackground) return
        // Already showing a prompt
        if (clipboardThreadCandidate.value != null) return
        // Don't interrupt an in-flight deep-link / share navigation
        if (pendingThreadIdState.value != null) return
        // Need focus — Android blocks clipboard reads otherwise (returns empty / null)
        if (!hasWindowFocus()) return

        if (clipboardReadJob?.isActive == true) return
        clipboardReadJob = lifecycleScope.launch {
            val candidate = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val text = readClipboardText() ?: return@withContext null
                ThreadLinkParser.parseEightDigitThreadId(text)?.let { text.hashCode() to it }
            } ?: return@launch
            if (hasWindowFocus() && !isFinishing && !isDestroyed &&
                pendingThreadIdState.value == null && clipboardThreadCandidate.value == null &&
                candidate.first != lastPromptedClipboardHash) {
                clipboardThreadCandidate.value = candidate.second
            }
        }
    }

    private fun readClipboardText(): String? {
        return try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            // Avoid hasPrimaryClip() early-return quirks on some OEMs; go straight to primaryClip
            val clip = cm.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            val item = clip.getItemAt(0)
            // Prefer plain text; fall back to coerceToText (handles HTML / URI labels)
            val plain = item.text?.toString()
            if (!plain.isNullOrBlank()) return plain
            item.coerceToText(this)?.toString()
        } catch (_: Exception) {
            null
        }
    }
}

private data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeColor: String = "dynamic",
    val fontSizeScale: Float = 1.0f,
    val lineHeightScale: Float = 1.0f,
    val chineseFont: String = "",
    val englishFont: String = "",
    val dataSaverEnabled: Boolean = false,
    val glassEffectEnabled: Boolean = true,
    val themeSchedule: ThemeSchedule = ThemeSchedule()
)

/**
 * Fully transparent status / navigation bars so content and glow draw under the
 * gesture indicator (dark
 * ) and 3-button nav area.
 */
private fun ComponentActivity.applyImmersiveSystemBars(
    darkTheme: Boolean,
    lightStatusBars: Boolean = !darkTheme
) {
    val transparent = android.graphics.Color.TRANSPARENT
    enableEdgeToEdge(
        statusBarStyle = if (!lightStatusBars) {
            SystemBarStyle.dark(transparent)
        } else {
            SystemBarStyle.light(transparent, transparent)
        },
        navigationBarStyle = if (darkTheme) {
            // Transparent dark bar — no opaque scrim behind the gesture pill.
            SystemBarStyle.dark(transparent)
        } else {
            SystemBarStyle.light(transparent, transparent)
        }
    )

    window.statusBarColor = transparent
    window.navigationBarColor = transparent
    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.navigationBarDividerColor = transparent
    }
    WindowCompat.setDecorFitsSystemWindows(window, false)
}

private fun getAppVersionName(): String {
    return com.mioo.dao.BuildConfig.VERSION_NAME
}

internal data class LaunchThreadRouting(
    val initialExternalThreadId: String?,
    val pendingThreadId: String?,
    val pendingJumpToLatest: Boolean
)

internal fun resolveLaunchThreadRouting(
    isActionView: Boolean,
    extraThreadId: String?,
    parsedThreadId: String?,
    jumpToLatest: Boolean,
    isRecreated: Boolean = false
): LaunchThreadRouting {
    if (isRecreated) {
        if (isActionView && extraThreadId.isNullOrBlank() && !parsedThreadId.isNullOrBlank()) {
            return LaunchThreadRouting(
                initialExternalThreadId = parsedThreadId,
                pendingThreadId = null,
                pendingJumpToLatest = false
            )
        }
        return LaunchThreadRouting(
            initialExternalThreadId = null,
            pendingThreadId = null,
            pendingJumpToLatest = false
        )
    }
    if (parsedThreadId.isNullOrBlank()) {
        return LaunchThreadRouting(
            initialExternalThreadId = null,
            pendingThreadId = null,
            pendingJumpToLatest = false
        )
    }
    // Widget / subscription notification launches carry EXTRA_THREAD_ID: push on top of Home so Back returns to Home.
    if (!extraThreadId.isNullOrBlank()) {
        return LaunchThreadRouting(
            initialExternalThreadId = null,
            pendingThreadId = parsedThreadId,
            pendingJumpToLatest = jumpToLatest
        )
    }
    if (isActionView) {
        return LaunchThreadRouting(
            initialExternalThreadId = parsedThreadId,
            pendingThreadId = null,
            pendingJumpToLatest = false
        )
    }
    return LaunchThreadRouting(
        initialExternalThreadId = null,
        pendingThreadId = parsedThreadId,
        pendingJumpToLatest = jumpToLatest
    )
}

internal data class DisplayModeCandidate(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float
)

internal fun selectHighestSameResolutionMode(
    current: DisplayModeCandidate,
    supported: List<DisplayModeCandidate>
): DisplayModeCandidate {
    return supported
        .filter {
            it.physicalWidth == current.physicalWidth &&
                it.physicalHeight == current.physicalHeight &&
                it.refreshRate > 0f
        }
        .maxByOrNull { it.refreshRate }
        ?: current
}
