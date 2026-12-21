package com.mioo.dao.ui.screens.usersystem

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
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
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var pageKind by remember { mutableStateOf(detectUserSystemPageKind(initialUrl)) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadingProgress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var activeSyncSessionId by remember { mutableIntStateOf(0) }
    val bridgeToken = remember { UUID.randomUUID().toString() }
    val latestImportedNamesJson = rememberUpdatedState(viewModel.encodeStringsToJson(uiState.importedCookieNames))
    val latestCurrentUrl = rememberUpdatedState(currentUrl)

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    LaunchedEffect(uiState.banner?.id) {
        val banner = uiState.banner ?: return@LaunchedEffect
        Toast.makeText(context, banner.message, Toast.LENGTH_SHORT).show()
        viewModel.dismissBanner()
    }

    LaunchedEffect(uiState.importedCookieNames, pageKind) {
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

    val detectedPayload = uiState.detectedExportCookie
    val isDetectedImported = detectedPayload != null && detectedPayload.cookie in uiState.importedCookieHashes
    val isDetectedActive = detectedPayload != null && detectedPayload.cookie == uiState.activeCookieHash

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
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
                            text = userSystemPageSubtitle(currentUrl),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (wv != null && wv.canGoBack()) {
                                wv.goBack()
                            } else {
                                onBackClick()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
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
                                text = { Text("饼干列表") },
                                onClick = {
                                    menuExpanded = false
                                    errorMessage = null
                                    webViewRef?.loadUrl(USER_SYSTEM_COOKIE_LIST_URL)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("用户首页") },
                                onClick = {
                                    menuExpanded = false
                                    errorMessage = null
                                    webViewRef?.loadUrl(USER_SYSTEM_HOME_URL)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("清除登录态") },
                                onClick = {
                                    menuExpanded = false
                                    errorMessage = null
                                    val cookieManager = CookieManager.getInstance()
                                    cookieManager.removeAllCookies {
                                        cookieManager.flush()
                                        webViewRef?.post {
                                            webViewRef?.loadUrl(USER_SYSTEM_LOGIN_URL)
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        "已清除用户系统登录态（不影响已导入的饼干）",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("关闭") },
                                onClick = {
                                    menuExpanded = false
                                    onBackClick()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = false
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
                                viewModel.onPageNavigated()
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    pageKind = detectUserSystemPageKind(url)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                CookieManager.getInstance().flush()
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    pageKind = detectUserSystemPageKind(url)
                                }
                                canGoBack = view?.canGoBack() == true
                                view?.evaluateJavascript(
                                    buildPageInspectAndEnhanceScript(
                                        bridgeToken = bridgeToken,
                                        importedNamesJson = latestImportedNamesJson.value
                                    ),
                                    null
                                )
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
                }
            )

            if (loadingProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadingProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                )
            }

            if (pageKind == UserSystemPageKind.COOKIE_EXPORT && detectedPayload != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                    tonalElevation = 4.dp,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "检测到饼干：${detectedPayload.name.ifBlank { detectedPayload.cookie.take(8) }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        when {
                            isDetectedActive -> {
                                Text(
                                    text = "已设为当前发言饼干",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            isDetectedImported -> {
                                Button(
                                    onClick = { viewModel.selectDetectedCookieAsActive() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("设为当前发言饼干")
                                }
                            }
                            uiState.importedCookiesCount == 0 -> {
                                Button(
                                    onClick = { viewModel.importDetectedCookie(selectAsActive = true) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("一键导入并启用")
                                }
                            }
                            else -> {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { viewModel.importDetectedCookie(selectAsActive = false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("仅导入")
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { viewModel.importDetectedCookie(selectAsActive = true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("导入并启用")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (pageKind == UserSystemPageKind.COOKIE_LIST) {
                val syncState = uiState.batchSyncState
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                    tonalElevation = 4.dp,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                                    is BatchSyncState.Done -> "完成：新增 ${syncState.added}，跳过 ${syncState.skipped}"
                                    BatchSyncState.Idle ->
                                        if (uiState.cookieListExportUrls.isEmpty()) "正在扫描饼干…"
                                        else "识别到 ${uiState.cookieListExportUrls.size} 块饼干"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            enabled = syncState !is BatchSyncState.Syncing && uiState.cookieListExportUrls.isNotEmpty(),
                            onClick = {
                                val (sessionId, urls) = viewModel.beginBatchSync() ?: return@Button
                                activeSyncSessionId = sessionId
                                val urlsJson = viewModel.encodeStringsToJson(urls)
                                webViewRef?.evaluateJavascript(
                                    buildBatchSyncScript(bridgeToken, sessionId, urlsJson),
                                    null
                                )
                            }
                        ) {
                            Text(if (syncState is BatchSyncState.Syncing) "同步中…" else "一键同步全部")
                        }
                    }
                }
            }

            errorMessage?.let { message ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "加载失败：$message",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            errorMessage = null
                            webViewRef?.reload()
                        }
                    ) {
                        Text("重试")
                    }
                }
            }
        }
    }
}
