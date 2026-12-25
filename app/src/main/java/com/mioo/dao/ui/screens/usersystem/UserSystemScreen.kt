package com.mioo.dao.ui.screens.usersystem

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mioo.dao.ui.screens.settings.SettingsGroupCard
import com.mioo.dao.ui.screens.settings.secondaryCardBackground
import com.mioo.dao.ui.screens.settings.secondaryPageBackground
import com.mioo.dao.ui.theme.DaoTheme
import kotlinx.coroutines.delay
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun UserSystemScreen(
    viewModel: UserSystemViewModel,
    onBackClick: () -> Unit,
    initialUrl: String = USER_SYSTEM_HOME_URL,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val density = LocalDensity.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageKind by remember { mutableStateOf(detectUserSystemPageKind(initialUrl)) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var activeSyncSessionId by remember { mutableIntStateOf(0) }
    var hasFirstPageReady by remember { mutableStateOf(false) }
    var isAuthRedirecting by remember { mutableStateOf(false) }
    var pendingClearHistory by remember { mutableStateOf(false) }

    val bridgeToken = remember { UUID.randomUUID().toString() }
    val latestImportedNamesJson = rememberUpdatedState(viewModel.encodeStringsToJson(uiState.importedCookieNames))
    val latestCurrentUrl = rememberUpdatedState(currentUrl)

    val pageBg = secondaryPageBackground()
    val cardBg = secondaryCardBackground()
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val webSurfaceBg = if (pageKind == UserSystemPageKind.LOGIN) Color(0xFF334054) else Color(0xFFE9ECF3)

    val detectedPayload = uiState.detectedExportCookie
    val isDetectedImported = detectedPayload != null && detectedPayload.cookie in uiState.importedCookieHashes
    val isDetectedActive = detectedPayload != null && detectedPayload.cookie == uiState.activeCookieHash

    val showExportDock = pageKind == UserSystemPageKind.COOKIE_EXPORT && detectedPayload != null
    val showListDock = pageKind == UserSystemPageKind.COOKIE_LIST &&
        (uiState.cookieListExportUrls.isNotEmpty() || uiState.batchSyncState !is BatchSyncState.Idle)
    val hasFloatingDock = showExportDock || showListDock

    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp().value.toInt() }
    val bottomSafePaddingDp = navBarBottomDp + if (hasFloatingDock) 116 else 24

    val webPalette = remember(colorScheme, isDark, bottomSafePaddingDp) {
        UserSystemWebPalette(
            primaryContainerHex = colorToCssHex(colorScheme.primaryContainer.toArgb()),
            onPrimaryContainerHex = colorToCssHex(colorScheme.onPrimaryContainer.toArgb()),
            borderHex = colorToCssRgba(colorScheme.outlineVariant.toArgb(), if (isDark) 0.34f else 0.45f),
            bottomSafePaddingDp = bottomSafePaddingDp
        )
    }
    val themeInjectScript = remember(webPalette) {
        buildInjectThemeStyleScript(buildUserSystemInjectedCss(webPalette))
    }
    val latestThemeScript = rememberUpdatedState(themeInjectScript)

    val bottomDockScrim = remember(webSurfaceBg) {
        Brush.verticalGradient(
            listOf(
                Color.Transparent,
                webSurfaceBg.copy(alpha = 0.92f),
                webSurfaceBg
            )
        )
    }

    val pageSubtitle = remember(currentUrl, uiState.importedCookiesCount) {
        val base = userSystemPageSubtitle(currentUrl)
        if (uiState.importedCookiesCount > 0) "$base · 已有 ${uiState.importedCookiesCount} 块饼干" else base
    }

    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = canGoBack)
    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    LaunchedEffect(uiState.banner?.id) {
        val banner = uiState.banner ?: return@LaunchedEffect
        delay(3500L)
        if (uiState.banner?.id == banner.id) {
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(themeInjectScript, webViewRef) {
        webViewRef?.evaluateJavascript(themeInjectScript, null)
    }

    LaunchedEffect(uiState.importedCookieNames, pageKind, webViewRef) {
        if (pageKind == UserSystemPageKind.COOKIE_LIST) {
            webViewRef?.evaluateJavascript(
                buildUpdateImportedBadgesScript(latestImportedNamesJson.value),
                null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("MiooUserSystem")
                webChromeClient = null
                destroy()
            }
            webViewRef = null
        }
    }

    val navigateTo: (String) -> Unit = { url ->
        errorMessage = null
        isAuthRedirecting = false
        webViewRef?.loadUrl(url)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBg,
        contentColor = colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(DaoTheme.colors.glassTopBar)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "X 岛用户系统",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pageSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回设置"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                errorMessage = null
                                webViewRef?.reload()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "刷新"
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "更多操作"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("网页上一页") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                                    },
                                    enabled = canGoBack,
                                    onClick = {
                                        menuExpanded = false
                                        webViewRef?.goBack()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("在浏览器中打开") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        val opened = runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                            )
                                        }.isSuccess
                                        if (!opened) {
                                            viewModel.showBanner("未找到可用的浏览器应用", isError = true)
                                        }
                                    }
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                DropdownMenuItem(
                                    text = { Text("清除网页登录态") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        errorMessage = null
                                        pendingClearHistory = true
                                        val cookieManager = CookieManager.getInstance()
                                        cookieManager.removeAllCookies {
                                            cookieManager.flush()
                                            webViewRef?.post {
                                                webViewRef?.loadUrl(USER_SYSTEM_LOGIN_URL)
                                            }
                                        }
                                        viewModel.showBanner("已清除网页登录态（不影响已导入的饼干）")
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DaoTheme.colors.glassTopBar
                    )
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = 0.3f)
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .imePadding()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(webSurfaceBg.toArgb())
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

                        val webView = this
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(webView, false)
                        }

                        val bridge = UserSystemJsBridge(
                            bridgeToken = bridgeToken,
                            isAllowedOrigin = {
                                classifyUserSystemUrl(webView.url ?: latestCurrentUrl.value) ==
                                    UserSystemUrlDecision.ALLOW_IN_WEBVIEW
                            },
                            onMain = { action -> webView.post(action) },
                            callbacks = object : UserSystemJsBridge.Callbacks {
                                override fun onExportQrFound(qrSrc: String) {
                                    viewModel.onExportQrDetected(qrSrc)
                                }

                                override fun onCookieListScanned(exportUrlsJson: String) {
                                    viewModel.onCookieListScanned(exportUrlsJson)
                                }

                                override fun onBatchSyncProgress(completed: Int, total: Int) {
                                    viewModel.onBatchSyncProgress(activeSyncSessionId, completed, total)
                                }

                                override fun onBatchSyncFinished(qrSrcsJson: String, failedCount: Int) {
                                    viewModel.onBatchSyncFinished(activeSyncSessionId, qrSrcsJson, failedCount)
                                }

                                override fun onSwitchCookieExportFetched(html: String, error: String) {
                                    viewModel.handleSwitchToExportResult(html, error)
                                }

                                override fun onAuthRedirectStarted() {
                                    isAuthRedirecting = true
                                    viewModel.onPageNavigated()
                                }
                            }
                        )
                        addJavascriptInterface(bridge, "MiooUserSystem")

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val targetUrl = request?.url?.toString()
                                val switchId = extractSwitchToCookieId(targetUrl)
                                if (switchId != null) {
                                    viewModel.markSwitchToLoading()
                                    val exportUrl = buildCookieExportUrl(targetUrl, switchId)
                                    view?.evaluateJavascript(
                                        buildFetchSingleExportScript(bridgeToken, exportUrl),
                                        null
                                    )
                                    return true
                                }
                                return when (classifyUserSystemUrl(targetUrl)) {
                                    UserSystemUrlDecision.ALLOW_IN_WEBVIEW -> false
                                    UserSystemUrlDecision.CLOSE_TO_APP -> {
                                        onBackClick()
                                        true
                                    }
                                    UserSystemUrlDecision.BLOCK_EXTERNAL -> {
                                        viewModel.showBanner("仅支持在 X 岛用户系统内浏览", isError = true)
                                        true
                                    }
                                }
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: android.graphics.Bitmap?
                            ) {
                                errorMessage = null
                                val nextKind = if (!url.isNullOrBlank()) detectUserSystemPageKind(url) else pageKind
                                if (!(isAuthRedirecting && nextKind == UserSystemPageKind.LOGIN)) {
                                    isAuthRedirecting = false
                                }
                                viewModel.onPageNavigated()
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    pageKind = nextKind
                                }
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                super.onPageCommitVisible(view, url)
                                view?.evaluateJavascript(latestThemeScript.value, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                CookieManager.getInstance().flush()
                                if (pendingClearHistory) {
                                    view?.clearHistory()
                                    pendingClearHistory = false
                                    canGoBack = false
                                }
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    pageKind = detectUserSystemPageKind(url)
                                }
                                canGoBack = view?.canGoBack() == true
                                view?.evaluateJavascript(latestThemeScript.value, null)
                                view?.evaluateJavascript(
                                    buildPageInspectAndEnhanceScript(
                                        bridgeToken = bridgeToken,
                                        importedNamesJson = latestImportedNamesJson.value
                                    )
                                ) { result ->
                                    if (result?.contains("redirecting") == true) {
                                        isAuthRedirecting = true
                                    } else {
                                        hasFirstPageReady = true
                                        isAuthRedirecting = false
                                    }
                                }
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    hasFirstPageReady = true
                                    isAuthRedirecting = false
                                    errorMessage = error?.description?.toString()
                                        ?.ifBlank { "页面加载失败" }
                                        ?: "页面加载失败"
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadingProgress = newProgress
                            }
                        }

                        webViewRef = this
                        loadUrl(initialUrl)
                    }
                },
                update = { view ->
                    webViewRef = view
                    view.setBackgroundColor(webSurfaceBg.toArgb())
                }
            )

            // Thin edge-to-edge top progress bar (also covers switchTo background fetch)
            val userSystemReducedMotion = isReducedMotionEnabled()
            val showTopProgress = uiState.isApplyingSwitchTo || loadingProgress in 1..99
            val animatedWebProgress by animateFloatAsState(
                targetValue = (loadingProgress / 100f).coerceIn(0f, 1f),
                animationSpec = if (userSystemReducedMotion) snap() else MiooMotion.tweenOut(200),
                label = "userSystemWebProgress"
            )
            AnimatedVisibility(
                visible = showTopProgress,
                enter = if (userSystemReducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(MiooMotion.tweenOut(160)),
                exit = if (userSystemReducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(MiooMotion.tweenExit(160)),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                if (uiState.isApplyingSwitchTo) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        trackColor = Color.Transparent
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { animatedWebProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        trackColor = Color.Transparent
                    )
                }
            }

            // Initial load / auth-redirect veil (hides raw white flash & ThinkPHP jump page)
            AnimatedVisibility(
                visible = (!hasFirstPageReady || isAuthRedirecting) && errorMessage == null,
                enter = if (userSystemReducedMotion) androidx.compose.animation.EnterTransition.None else fadeIn(MiooMotion.tweenOut(200)),
                exit = if (userSystemReducedMotion) androidx.compose.animation.ExitTransition.None else fadeOut(MiooMotion.tweenExit(180)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(pageBg),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 2.5.dp,
                            color = colorScheme.primary
                        )
                        Text(
                            text = if (isAuthRedirecting) "正在前往登录页…" else "正在连接 X 岛用户系统…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Expressive floating bottom dock extending edge-to-edge under gesture bar
            AnimatedVisibility(
                visible = hasFloatingDock && errorMessage == null && hasFirstPageReady && !isAuthRedirecting,
                enter = if (userSystemReducedMotion) androidx.compose.animation.EnterTransition.None
                    else slideInVertically(MiooMotion.bottomBarTween()) { it } + fadeIn(MiooMotion.tweenOut(220)),
                exit = if (userSystemReducedMotion) androidx.compose.animation.ExitTransition.None
                    else slideOutVertically(MiooMotion.bottomBarTween()) { it } + fadeOut(MiooMotion.tweenExit(160)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bottomDockScrim)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .animateContentSize(if (userSystemReducedMotion) snap() else MiooMotion.softSpring()),
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        shadowElevation = 6.dp,
                        tonalElevation = 0.dp,
                        border = BorderStroke(
                            width = 0.75.dp,
                            color = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.5f)
                        )
                    ) {
                        if (showExportDock) {
                            ExportCookieDockContent(
                                payload = checkNotNull(detectedPayload),
                                isImported = isDetectedImported,
                                isActive = isDetectedActive,
                                hasExistingCookies = uiState.importedCookiesCount > 0,
                                onImportOnly = { viewModel.importDetectedCookie(selectAsActive = false) },
                                onImportAndActivate = { viewModel.importDetectedCookie(selectAsActive = true) },
                                onSelectActive = { viewModel.selectDetectedCookieAsActive() }
                            )
                        } else if (showListDock) {
                            CookieListSyncDockContent(
                                exportUrlsCount = uiState.cookieListExportUrls.size,
                                syncState = uiState.batchSyncState,
                                onSyncAll = {
                                    val (sessionId, urls) = viewModel.beginBatchSync() ?: return@CookieListSyncDockContent
                                    activeSyncSessionId = sessionId
                                    val urlsJson = viewModel.encodeStringsToJson(urls)
                                    webViewRef?.evaluateJavascript(
                                        buildBatchSyncScript(bridgeToken, sessionId, urlsJson),
                                        null
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Floating auto-dismissing status pill
            val banner = uiState.banner
            val bannerBottomPadding by animateDpAsState(
                targetValue = if (hasFloatingDock && errorMessage == null && hasFirstPageReady && !isAuthRedirecting) 96.dp else 16.dp,
                animationSpec = if (userSystemReducedMotion) snap() else MiooMotion.tweenOut(240),
                label = "userSystemBannerPadding"
            )
            AnimatedVisibility(
                visible = banner != null,
                enter = if (userSystemReducedMotion) androidx.compose.animation.EnterTransition.None
                    else slideInVertically(MiooMotion.tweenOut(220)) { it / 2 } + fadeIn(MiooMotion.tweenOut(180)),
                exit = if (userSystemReducedMotion) androidx.compose.animation.ExitTransition.None
                    else slideOutVertically(MiooMotion.tweenExit(160)) { it / 2 } + fadeOut(MiooMotion.tweenExit(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                    .padding(start = 20.dp, end = 20.dp, bottom = bannerBottomPadding)
            ) {
                banner?.let { current ->
                    val pillBg = if (current.isError) colorScheme.errorContainer else colorScheme.inverseSurface
                    val pillFg = if (current.isError) colorScheme.onErrorContainer else colorScheme.inverseOnSurface
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        shadowElevation = 6.dp,
                        onClick = viewModel::dismissBanner
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (current.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.labelLarge,
                                color = pillFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Opaque styled error state
            var lastErrorMessage by remember { mutableStateOf(errorMessage) }
            if (errorMessage != null) lastErrorMessage = errorMessage
            AnimatedVisibility(
                visible = errorMessage != null,
                enter = MiooMotion.softEnter(userSystemReducedMotion),
                exit = MiooMotion.softExit(userSystemReducedMotion),
                modifier = Modifier.fillMaxSize()
            ) {
                lastErrorMessage?.let { message ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(pageBg)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SettingsGroupCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(colorScheme.errorContainer.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "无法加载用户系统",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { navigateTo(USER_SYSTEM_LOGIN_URL) },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape
                                ) {
                                    Text("前往登录页")
                                }
                                Button(
                                    onClick = {
                                        errorMessage = null
                                        webViewRef?.reload()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape
                                ) {
                                    Text("重试")
                                }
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
private fun ExportCookieDockContent(
    payload: ExportedCookiePayload,
    isImported: Boolean,
    isActive: Boolean,
    hasExistingCookies: Boolean,
    onImportOnly: () -> Unit,
    onImportAndActivate: () -> Unit,
    onSelectActive: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val displayName = payload.name.ifBlank { payload.cookie.take(8) }
    val statusText = when {
        isActive -> "当前使用"
        isImported -> "已导入"
        else -> "未导入"
    }
    val statusBg = when {
        isActive -> colorScheme.primaryContainer
        isImported -> colorScheme.secondaryContainer
        else -> colorScheme.surfaceContainerHighest
    }
    val statusFg = when {
        isActive -> colorScheme.onPrimaryContainer
        isImported -> colorScheme.onSecondaryContainer
        else -> colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Cookie,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "已自动解析导出的发言饼干",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Surface(shape = CircleShape, color = statusBg) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
        }

        when {
            isActive -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "已设为当前发言饼干",
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onPrimaryContainer
                    )
                }
            }
            isImported -> {
                Button(
                    onClick = onSelectActive,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape
                ) {
                    Text("设为当前发言饼干")
                }
            }
            !hasExistingCookies -> {
                Button(
                    onClick = onImportAndActivate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape
                ) {
                    Text("一键导入并启用")
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onImportOnly,
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Text("仅导入")
                    }
                    Button(
                        onClick = onImportAndActivate,
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Text("导入并启用")
                    }
                }
            }
        }
    }
}

@Composable
private fun CookieListSyncDockContent(
    exportUrlsCount: Int,
    syncState: BatchSyncState,
    onSyncAll: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isSyncing = syncState is BatchSyncState.Syncing

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "同步到喵岛",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when (syncState) {
                        is BatchSyncState.Syncing -> "正在同步 ${syncState.completed}/${syncState.total}…"
                        is BatchSyncState.Done -> {
                            if (syncState.failed > 0) {
                                "新增 ${syncState.added} · 跳过 ${syncState.skipped} · 失败 ${syncState.failed}"
                            } else {
                                "完成：新增 ${syncState.added} · 跳过重复 ${syncState.skipped}"
                            }
                        }
                        BatchSyncState.Idle -> {
                            if (exportUrlsCount == 0) "正在扫描饼干列表…"
                            else "已识别 $exportUrlsCount 块饼干"
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                enabled = !isSyncing && exportUrlsCount > 0,
                onClick = onSyncAll,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("同步中")
                } else {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("同步全部")
                }
            }
        }
        val syncReducedMotion = isReducedMotionEnabled()
        val syncProgressTarget = if (syncState is BatchSyncState.Syncing && syncState.total > 0) {
            (syncState.completed.toFloat() / syncState.total.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val animatedSyncProgress by animateFloatAsState(
            targetValue = syncProgressTarget,
            animationSpec = if (syncReducedMotion) snap() else MiooMotion.tweenOut(200),
            label = "batchSyncProgress"
        )
        AnimatedVisibility(
            visible = syncState is BatchSyncState.Syncing && syncState.total > 0,
            enter = MiooMotion.accordionEnter(syncReducedMotion),
            exit = MiooMotion.accordionExit(syncReducedMotion)
        ) {
            LinearProgressIndicator(
                progress = { animatedSyncProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
            )
        }
    }
}
