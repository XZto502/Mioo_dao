package com.mioo.dao.ui.screens.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import top.yukonga.miuix.kmp.icon.icons.Search
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mioo.dao.ui.components.NetworkErrorScene
import com.mioo.dao.ui.components.NetworkErrorStateCard
import com.mioo.dao.ui.screens.forum.ForumViewModel
import com.mioo.dao.ui.theme.readingBackground
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mioo.dao.ui.components.BookmarkListItem
import com.mioo.dao.data.local.CloudFeedThreadEntity
import com.mioo.dao.ui.components.HtmlParseCache
import com.mioo.dao.ui.components.ImageViewer
import com.mioo.dao.ui.components.ListThumbImage
import com.mioo.dao.ui.components.PrefetchListImages
import com.mioo.dao.ui.components.ResponsiveListFling
import com.mioo.dao.ui.components.ThreadCard
import com.mioo.dao.ui.components.ThreadListItem
import com.mioo.dao.ui.components.catchRunningFling
import com.mioo.dao.ui.components.elasticEdgeBounce
import com.mioo.dao.ui.components.pagerHorizontalSwipeArbitration
import com.mioo.dao.ui.components.slowFlingClick
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.readingTopBarColor
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.immersiveDialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    onNavigateToThread: (threadId: String) -> Unit,
    onOpenFloor: (com.mioo.dao.data.local.FloorBookmarkEntity) -> Unit,
    onOpenUpdate: (com.mioo.dao.data.repository.ThreadUpdate) -> Unit,
    onNavigateToOfflineThread: (String) -> Unit = onNavigateToThread,
    onImageViewerOpenChange: (Boolean) -> Unit = {},
    isActiveTab: () -> Boolean = { true },
    modifier: Modifier = Modifier
) {
    var activeImageUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeImageUrl) { onImageViewerOpenChange(activeImageUrl != null) }
    val uiState by viewModel.uiState.collectAsState()
    val floorBookmarks by viewModel.floorBookmarks.collectAsState()
    val threadUpdates by viewModel.threadUpdates.collectAsState()
    var specialPage by rememberSaveable { mutableStateOf(0) }
    var onlyPoUpdates by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val visibleThreadUpdates = remember(threadUpdates, onlyPoUpdates, query) {
        val q = query.trim().lowercase()
        threadUpdates.filter { update ->
            (!onlyPoUpdates || update.hasPoUpdate) &&
                (q.isBlank() || update.title.lowercase().contains(q) || update.threadId.contains(q) ||
                    update.preview.orEmpty().lowercase().contains(q) || update.sources.any { it.lowercase().contains(q) })
        }
    }
    var editingFloor by remember { mutableStateOf<com.mioo.dao.data.local.FloorBookmarkEntity?>(null) }
    var markReadSnapshot by remember { mutableStateOf<List<com.mioo.dao.data.repository.ThreadUpdate>?>(null) }
    if (!uiState.selectionReady) return
    val browseState = rememberSaveableStateHolder()
    val forumViewModel: ForumViewModel = hiltViewModel()
    val forumGroups by forumViewModel.forumGroups.collectAsState()
    LaunchedEffect(forumGroups.isEmpty()) {
        if (forumGroups.isEmpty()) forumViewModel.loadForumGroups()
    }
    val forumNames = remember(forumGroups) {
        forumGroups.flatMap { it.forums }.associate { it.id to it.name }
    }
    val cachedFolderPreviews by viewModel.cachedFolderPreviews.collectAsState()
    val folderIds = remember(uiState.feedFolders) { listOf(null) + uiState.feedFolders.map { it.uuid } }
    val latestFolderIds by rememberUpdatedState(folderIds)
    val pager = rememberPagerState(initialPage = folderIds.indexOf(uiState.selectedFolderId).coerceAtLeast(0)) { latestFolderIds.size }
    val listStates = remember { HashMap<String, LazyListState>() }
    val pageSnapshots = remember { mutableStateMapOf<String, FeedUiState>() }
    fun pageKey(id: String?) = id ?: "__offline__"
    SideEffect {
        if (!uiState.isLoading || uiState.remoteDisplayItems.isNotEmpty()) {
            val key = pageKey(uiState.selectedFolderId)
            if (pageSnapshots[key] !== uiState) {
                pageSnapshots[key] = uiState
            }
        }
    }
    LaunchedEffect(folderIds, uiState.selectedFolderId) {
        val targetIndex = folderIds.indexOf(uiState.selectedFolderId).takeIf { it >= 0 } ?: 0
        val pageCount = pager.pageCount
        if (pageCount > 0) {
            val safeTarget = targetIndex.coerceIn(0, pageCount - 1)
            if (pager.currentPage != safeTarget) {
                pager.scrollToPage(safeTarget)
            }
        }
    }
    LaunchedEffect(pager) {
        var previousSettledPage = pager.settledPage
        snapshotFlow { pager.settledPage }.collect { index ->
            val ids = latestFolderIds
            if (index in ids.indices) {
                val id = ids[index]
                if (index != previousSettledPage) specialPage = 0
                previousSettledPage = index
                if (id != viewModel.uiState.value.selectedFolderId) {
                    viewModel.selectFolder(id)
                }
            }
        }
    }
    val scope = rememberCoroutineScope()
    var pageSwitchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val haptics = LocalHapticFeedback.current
    val emptyStringLambda = remember { { _: String -> } }
    val openImage = remember { { url: String -> activeImageUrl = url } }
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val quoteLinkColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
    // 长按/删除按钮弹出的离线串删除确认
    var pendingOfflineDelete by remember {
        mutableStateOf<com.mioo.dao.data.local.OfflineThreadSummary?>(null)
    }
    val notificationsEnabled by viewModel.subscriptionNotificationsEnabled.collectAsState()
    val localBookmarksNotifyEnabled by viewModel.localBookmarksNotifyEnabled.collectAsState()
    val manualNotifyOverrides by viewModel.manualNotifyOverrides.collectAsState()
    val pinnedFeedThreads by viewModel.pinnedFeedThreads.collectAsState()
    val currentFolderNotifyEnabled = remember(uiState.selectedFolderId, uiState.feedFolders, localBookmarksNotifyEnabled) {
        val fid = uiState.selectedFolderId
        if (fid == null) localBookmarksNotifyEnabled
        else uiState.feedFolders.firstOrNull { it.uuid == fid }?.notifyEnabled ?: true
    }
    val currentFolderLabel = remember(uiState.selectedFolderId, uiState.feedFolders) {
        val fid = uiState.selectedFolderId
        if (fid == null) "本地收藏"
        else uiState.feedFolders.firstOrNull { it.uuid == fid }?.name?.ifBlank { "该收藏夹" } ?: "该收藏夹"
    }
    var actionDialogTarget by remember { mutableStateOf<FeedActionDialogTarget?>(null) }
    var showAddFolderDialog by rememberSaveable { mutableStateOf(false) }
    var newFolderName by rememberSaveable { mutableStateOf("") }
    var newFolderUuid by rememberSaveable { mutableStateOf("") }
    var newFolderNotifyEnabled by rememberSaveable { mutableStateOf(true) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    var requestSearchFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val navigateToThread by rememberUpdatedState(onNavigateToThread)
    fun hideSearchKeyboard() {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
    fun closeSearch() {
        requestSearchFocus = false
        hideSearchKeyboard()
        searching = false
        query = ""
    }
    val openThread: (String) -> Unit = remember(focusManager, keyboard) {
        { id ->
            if (searching) hideSearchKeyboard()
            navigateToThread(id)
        }
    }
    BackHandler(enabled = searching && activeImageUrl == null && pendingOfflineDelete == null && isActiveTab()) {
        closeSearch()
    }

    // 订阅操作失败等一次性错误提示
    val context = androidx.compose.ui.platform.LocalContext.current
    fun refreshUpdatesManually() {
        viewModel.refreshUpdates { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(specialPage) {
        if (specialPage == 2) viewModel.refreshUpdates()
    }
    val offlineImageDir = remember(context) { java.io.File(context.filesDir, "offline_images") }
    LaunchedEffect(Unit) {
        viewModel.errorEvents.collect { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // 已离线串删除确认（卡片删除按钮触发）
    pendingOfflineDelete?.let { target ->
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "删除离线缓存？",
            message = "将移除 No.${target.threadId} 的本地收藏与离线数据（含图片，" +
                com.mioo.dao.ui.screens.offline.formatOfflineBytes(target.totalBytes) + "），不可恢复。",
            confirmText = "删除",
            destructive = true,
            onDismiss = { pendingOfflineDelete = null },
            onConfirm = { viewModel.deleteOffline(target.threadId) }
        )
    }

    // Pre-parse HTML for currently visible feed list
    val prewarmDarkTheme = sharedStyles?.darkTheme ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val dicePreset = com.mioo.dao.ui.components.LocalDicePreset.current
    LaunchedEffect(
        uiState.selectedFolderId,
        uiState.localDisplayItems,
        uiState.remoteDisplayItems,
        quoteLinkColor,
        prewarmDarkTheme,
        dicePreset
    ) {
        val htmls = if (uiState.selectedFolderId == null) {
            uiState.localDisplayItems.map { it.postData.content }
        } else {
            uiState.remoteDisplayItems.map { it.postData.content }
        }
        val rawTimes = if (uiState.selectedFolderId == null) {
            uiState.localDisplayItems.map { it.postData.createdAt }
        } else {
            uiState.remoteDisplayItems.map { it.postData.createdAt }
        }
        if (htmls.isNotEmpty() || rawTimes.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                if (rawTimes.isNotEmpty()) {
                    com.mioo.dao.ui.components.prewarmFormattedReadingTimes(rawTimes)
                }
                if (htmls.isNotEmpty()) {
                    HtmlParseCache.prewarm(
                        htmlList = htmls,
                        quoteLinkColor = quoteLinkColor,
                        darkTheme = prewarmDarkTheme,
                        dicePreset = dicePreset,
                        compactBlankLines = true
                    )
                }
            }
        }
    }

    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null
    val pageBg = readingBackground()
    val reducedMotion = com.mioo.dao.ui.theme.isReducedMotionEnabled()
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier = modifier.fillMaxSize().background(pageBg)) {
    Scaffold(
        topBar = {
            if (isMiuix) {
                AnimatedContent(
                    targetState = searching,
                    transitionSpec = {
                        fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                            fadeOut(tween(if (reducedMotion) 0 else 130))
                    },
                    label = "feedMiuixTopBar"
                ) { active ->
                    if (!active) {
                        com.mioo.dao.ui.designsystem.DaoLargeTopBar(
                            title = "我的收藏",
                            scrollBehavior = miuixScrollBehavior,
                            actions = {
                                top.yukonga.miuix.kmp.basic.IconButton(onClick = {
                                    requestSearchFocus = true
                                    searching = true
                                }) {
                                    Icon(
                                        imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Search,
                                        contentDescription = "搜索收藏",
                                        modifier = Modifier.size(21.dp),
                                        tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                    )
                                }
                                if (notificationsEnabled && specialPage == 0) {
                                    top.yukonga.miuix.kmp.basic.IconButton(onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = !currentFolderNotifyEnabled
                                        viewModel.toggleFolderNotifyEnabled(uiState.selectedFolderId)
                                        android.widget.Toast.makeText(
                                            context,
                                            if (next) "已开启「$currentFolderLabel」默认提醒" else "已关闭「$currentFolderLabel」默认提醒",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }) {
                                        val bellTint by animateColorAsState(
                                            targetValue = if (currentFolderNotifyEnabled) {
                                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant
                                            },
                                            animationSpec = MiooMotion.colorTween(reducedMotion),
                                            label = "miuixFolderNotifyTint"
                                        )
                                        Crossfade(
                                            targetState = currentFolderNotifyEnabled,
                                            animationSpec = MiooMotion.colorTween(reducedMotion),
                                            label = "miuixFolderNotifyToggle"
                                        ) { enabled ->
                                            Icon(
                                                imageVector = if (enabled) com.mioo.dao.ui.designsystem.HyperIcons.BellOn
                                                else com.mioo.dao.ui.designsystem.HyperIcons.BellOff,
                                                contentDescription = if (enabled) "当前收藏夹通知已开启" else "当前收藏夹通知已关闭",
                                                modifier = Modifier.size(21.dp),
                                                tint = bellTint
                                            )
                                        }
                                    }
                                }
                                top.yukonga.miuix.kmp.basic.IconButton(onClick = {
                                    scope.launch { listStates[pageKey(uiState.selectedFolderId)]?.animateScrollToItem(0) }
                                    when (specialPage) {
                                        1 -> android.widget.Toast.makeText(context, "楼层收藏已是最新", android.widget.Toast.LENGTH_SHORT).show()
                                        2 -> refreshUpdatesManually()
                                        else -> if (uiState.selectedFolderId != null) viewModel.refreshRemote() else viewModel.refreshReplyBadges()
                                    }
                                }) {
                                    Icon(
                                        imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Refresh,
                                        contentDescription = "刷新",
                                        modifier = Modifier.size(21.dp),
                                        tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                    )
                                }
                            },
                            materialContainerColor = readingTopBarColor(),
                            miuixContainerColor = readingTopBarColor(),
                            largeMaterialTitle = true
                        )
                    } else {
                        com.mioo.dao.ui.designsystem.DaoMiuixSearchTopBar(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "搜索收藏标题或内容",
                            onCancel = { closeSearch() },
                            focusRequester = searchFocus,
                            onInputPositioned = {
                                if (requestSearchFocus) {
                                    requestSearchFocus = false
                                    searchFocus.requestFocus()
                                }
                            },
                            onSearch = { hideSearchKeyboard() },
                            containerColor = readingTopBarColor()
                        )
                    }
                }
            } else {
            TopAppBar(
                title = {
                    AnimatedContent(
                        targetState = searching,
                        transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                        label = "feedMd3TopBarTitle"
                    ) { active ->
                        if (active) {
                            TextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                                    .onGloballyPositioned {
                                        if (requestSearchFocus) {
                                            requestSearchFocus = false
                                            searchFocus.requestFocus()
                                        }
                                    },
                                singleLine = true,
                                placeholder = { Text("搜索收藏标题或内容") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { hideSearchKeyboard() }),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        } else {
                            Text("我的收藏", style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.125f), fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (searching) closeSearch()
                        else {
                            requestSearchFocus = true
                            searching = true
                        }
                    }) {
                        Crossfade(
                            targetState = searching,
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "feedSearchToggleIcon"
                        ) { active ->
                            Icon(
                                if (active) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (active) "关闭搜索" else "搜索收藏"
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = !searching,
                        enter = MiooMotion.softEnter(reducedMotion),
                        exit = MiooMotion.softExit(reducedMotion)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (notificationsEnabled && specialPage == 0) {
                                IconButton(onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val next = !currentFolderNotifyEnabled
                                    viewModel.toggleFolderNotifyEnabled(uiState.selectedFolderId)
                                    android.widget.Toast.makeText(
                                        context,
                                        if (next) "已开启「$currentFolderLabel」默认提醒" else "已关闭「$currentFolderLabel」默认提醒",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }) {
                                    androidx.compose.animation.Crossfade(
                                        targetState = currentFolderNotifyEnabled,
                                        animationSpec = MiooMotion.colorTween(reducedMotion),
                                        label = "folderNotifyToggle"
                                    ) { enabled ->
                                        Icon(
                                            imageVector = if (enabled) Icons.Outlined.NotificationsActive
                                            else Icons.Outlined.NotificationsOff,
                                            contentDescription = if (enabled) "当前收藏夹通知已开启" else "当前收藏夹通知已关闭",
                                            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = {
                        scope.launch { listStates[pageKey(uiState.selectedFolderId)]?.animateScrollToItem(0) }
                        if (specialPage == 1) {
                            android.widget.Toast.makeText(context, "楼层收藏已是最新", android.widget.Toast.LENGTH_SHORT).show()
                        } else if (specialPage == 2) {
                            refreshUpdatesManually()
                        } else if (uiState.selectedFolderId != null) {
                            viewModel.refreshRemote()
                        } else {
                            viewModel.refreshReplyBadges()
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新")
                    }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = readingTopBarColor()
                )
            )
            }
        },
        modifier = modifier,
        containerColor = readingBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val searchQuery = query.trim()
            AnimatedContent(
                targetState = searchQuery.isNotEmpty(),
                transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "feedSearchVsBrowse"
            ) { isSearching ->
            if (isSearching && specialPage == 1) {
                FloorBookmarksPage(floorBookmarks, searchQuery, onOpenFloor) { editingFloor = it }
            } else if (isSearching && specialPage == 2) {
                UpdatesPage(
                    updates = visibleThreadUpdates,
                    onlyPo = onlyPoUpdates,
                    onOnlyPoChange = { onlyPoUpdates = it },
                    onOpen = onOpenUpdate,
                    onMarkRead = { viewModel.markUpdatesRead(listOf(it)) },
                    onMarkAllRead = { markReadSnapshot = visibleThreadUpdates }
                )
            } else if (isSearching) {
                FeedTitleSearch(
                    query = searchQuery,
                    viewModel = viewModel,
                    state = uiState,
                    onOpenThread = openThread,
                    onImageClick = { activeImageUrl = it },
                    listModifier = if (miuixScrollBehavior != null) {
                        Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                    } else {
                        Modifier
                    }
                )
            } else browseState.SaveableStateProvider("browse") {
            Column(modifier = Modifier.fillMaxSize()) {
            if (isMiuix) {
                val folderTabScroll = rememberScrollState()
                val miuixChipShape = remember { top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape(17.dp) }
                val miuixColors = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp, bottom = 8.dp)
                        .drawWithContent {
                            drawContent()
                            if (folderTabScroll.canScrollForward) {
                                val fadeWidth = 24.dp.toPx().coerceAtMost(size.width)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, pageBg),
                                        startX = size.width - fadeWidth,
                                        endX = size.width
                                    ),
                                    topLeft = Offset(size.width - fadeWidth, 0f),
                                    size = Size(fadeWidth, size.height)
                                )
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(folderTabScroll)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        folderIds.forEachIndexed { index, id ->
                            val selected = specialPage == 0 && pager.targetPage == index
                            val folderNotifyOn = if (id == null) localBookmarksNotifyEnabled
                            else uiState.feedFolders.firstOrNull { it.uuid == id }?.notifyEnabled ?: true
                        val labelColor by animateColorAsState(
                            targetValue = if (selected) miuixColors.onTertiaryContainer else miuixColors.onBackgroundVariant,
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "miuixFeedTabLabel"
                        )
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) {
                                miuixColors.surface
                            } else {
                                miuixColors.secondaryContainer.copy(alpha = 0.55f)
                            },
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "miuixFeedTabBg"
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (selected) {
                                miuixColors.dividerLine.copy(alpha = 0.65f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "miuixFeedTabBorder"
                        )
                        Surface(
                            onClick = {
                                specialPage = 0
                                if (!selected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pageSwitchJob?.cancel()
                                    pageSwitchJob = scope.launch {
                                        pager.animateScrollToPage(
                                            index,
                                            animationSpec = if (reducedMotion) snap() else tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.height(34.dp),
                            shape = miuixChipShape,
                            color = chipBg,
                            border = BorderStroke(0.5.dp, chipBorder),
                            shadowElevation = 0.dp
                        ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (id == null) "已离线" else uiState.feedFolders.firstOrNull { it.uuid == id }?.name.orEmpty(),
                                        color = labelColor,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (notificationsEnabled && !folderNotifyOn) {
                                        Icon(
                                            imageVector = com.mioo.dao.ui.designsystem.HyperIcons.BellOff,
                                            contentDescription = "已关闭默认通知",
                                            tint = labelColor.copy(alpha = 0.72f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                        listOf("楼层" to 1, "有更新" to 2).forEach { (label, specialIndex) ->
                            val selected = specialPage == specialIndex
                            Surface(
                                onClick = {
                                    if (!selected) {
                                        specialPage = specialIndex
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                modifier = Modifier.height(34.dp),
                                shape = miuixChipShape,
                                color = if (selected) miuixColors.surface else miuixColors.secondaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(0.5.dp, if (selected) miuixColors.dividerLine.copy(alpha = 0.65f) else Color.Transparent),
                                shadowElevation = 0.dp
                            ) {
                                Box(Modifier.fillMaxHeight().padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (selected) miuixColors.onTertiaryContainer else miuixColors.onBackgroundVariant,
                                        fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                newFolderName = ""
                                newFolderUuid = ""
                                newFolderNotifyEnabled = true
                                showAddFolderDialog = true
                            },
                            modifier = Modifier.size(34.dp),
                            shape = CircleShape,
                            color = miuixColors.secondaryContainer,
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Add,
                                    contentDescription = "添加订阅",
                                    tint = miuixColors.onTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    folderIds.forEachIndexed { index, id ->
                        val selected = specialPage == 0 && pager.targetPage == index
                        val chipColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "md3FeedTabBg"
                        )
                        Surface(onClick = {
                            specialPage = 0
                            if (!selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pageSwitchJob?.cancel()
                                pageSwitchJob = scope.launch {
                                    pager.animateScrollToPage(
                                        index,
                                        animationSpec = if (reducedMotion) snap() else tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                    )
                                }
                            }
                        }, shape = CircleShape, color = chipColor) {
                            val folderNotifyOn = if (id == null) localBookmarksNotifyEnabled
                            else uiState.feedFolders.firstOrNull { it.uuid == id }?.notifyEnabled ?: true
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "md3FeedTabLabel"
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (id == null) "已离线" else uiState.feedFolders.firstOrNull { it.uuid == id }?.name.orEmpty(),
                                    color = labelColor,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (notificationsEnabled && !folderNotifyOn) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsOff,
                                        contentDescription = "已关闭默认通知",
                                        tint = labelColor.copy(alpha = 0.72f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                    listOf("楼层" to 1, "有更新" to 2).forEach { (label, specialIndex) ->
                        val selected = specialPage == specialIndex
                        Surface(
                            onClick = {
                                if (!selected) {
                                    specialPage = specialIndex
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                        ) {
                            Text(
                                label,
                                Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            newFolderName = ""
                            newFolderUuid = ""
                            newFolderNotifyEnabled = true
                            showAddFolderDialog = true
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "添加订阅",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            val pagerTouchGuard = com.mioo.dao.ui.components.rememberTouchGuardConfiguration(
                com.mioo.dao.ui.components.LocalScrollTouchGuardEnabled.current
            )
            if (specialPage == 1) {
                FloorBookmarksPage(floorBookmarks, query, onOpenFloor, { editingFloor = it })
            } else if (specialPage == 2) {
                UpdatesPage(
                    updates = visibleThreadUpdates,
                    onlyPo = onlyPoUpdates,
                    onOnlyPoChange = { onlyPoUpdates = it },
                    onOpen = onOpenUpdate,
                    onMarkRead = { viewModel.markUpdatesRead(listOf(it)) },
                    onMarkAllRead = { markReadSnapshot = visibleThreadUpdates }
                )
            } else androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.foundation.LocalOverscrollConfiguration provides null,
                androidx.compose.ui.platform.LocalViewConfiguration provides pagerTouchGuard
            ) {
            HorizontalPager(
                state = pager,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .pagerHorizontalSwipeArbitration(
                        pagerState = pager,
                        currentListState = { listStates[pageKey(latestFolderIds.getOrNull(pager.currentPage))] },
                        scope = scope
                    ),
                key = { index -> if (index in latestFolderIds.indices) pageKey(latestFolderIds[index]) else "page_$index" }
            ) { page ->
                val ids = latestFolderIds
                if (page !in ids.indices) return@HorizontalPager
                val folderId = ids[page]
                val current = folderId == uiState.selectedFolderId
                val initialCachedRows = remember(viewModel, folderId) {
                    viewModel.currentCloudFolderRows(folderId)
                }
                val cachedRows by remember(viewModel, folderId) {
                    if (folderId == null) flowOf(emptyList())
                    else viewModel.cloudIndex.map { it.byFolder[folderId].orEmpty() }.distinctUntilChanged()
                }.collectAsState(initial = initialCachedRows)
                val pageState = when {
                    folderId == null -> uiState.copy(selectedFolderId = null)
                    current -> uiState
                    else -> pageSnapshots[pageKey(folderId)] ?: run {
                        val preview = cachedFolderPreviews[folderId].orEmpty()
                        FeedUiState(
                            selectedFolderId = folderId,
                            remoteDisplayItems = preview,
                            isLoading = preview.isEmpty()
                        )
                    }
                }
                val listPageKey = pageKey(folderId)
                val prefetchStrategy = remember(listPageKey) {
                    com.mioo.dao.ui.components.ListPrefetchStrategy(aheadCount = 2)
                }
                val listState = rememberSaveable(
                    listPageKey,
                    saver = listSaver(
                        save = { listOf(it.firstVisibleItemIndex, it.firstVisibleItemScrollOffset) },
                        restore = {
                            LazyListState(
                                firstVisibleItemIndex = it[0],
                                firstVisibleItemScrollOffset = it[1],
                                prefetchStrategy = prefetchStrategy
                            )
                        }
                    )
                ) {
                    LazyListState(prefetchStrategy = prefetchStrategy)
                }
                SideEffect {
                    val key = pageKey(folderId)
                    if (listStates[key] !== listState) {
                        listStates[key] = listState
                    }
                }
                val uiState = pageState
                val offlineTransfers by remember(viewModel, folderId) {
                    if (folderId == null) viewModel.offlineTransfers else flowOf(emptyMap())
                }.collectAsState(initial = emptyMap())
                val offlineItems = uiState.offlineSummaries
                val localItems = uiState.localDisplayItems
                val remoteItems = uiState.remoteDisplayItems
                val cachedById = remember(cachedRows) { cachedRows.associateBy { it.threadId } }
            when {
                uiState.isLoading && remoteItems.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.selectedFolderId == null &&
                    !uiState.offlineLoaded &&
                    uiState.offlineSummaries.isEmpty() && offlineTransfers.isEmpty() &&
                    uiState.localDisplayItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize())
                }
                uiState.selectedFolderId == null &&
                    uiState.offlineLoaded &&
                    uiState.offlineSummaries.isEmpty() && offlineTransfers.isEmpty() &&
                    uiState.localDisplayItems.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isMiuix) {
                            MiuixFeedEmptyState(
                                icon = com.mioo.dao.ui.designsystem.HyperIcons.StorageBox,
                                tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer,
                                isDark = prewarmDarkTheme,
                                title = "暂无离线串",
                                summary = "在串详情页右上角「⋮ → 离线下载本串」即可离线保存。"
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "暂无离线串",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "在串详情页右上角「⋮ → 离线下载本串」即可离线保存。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                uiState.remoteLoadFailed && remoteItems.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NetworkErrorStateCard(
                            errorMessage = "请检查网络连接后重试",
                            title = "收藏夹加载失败",
                            onRetry = { viewModel.refreshRemote() },
                            retryEnabled = current,
                            scene = NetworkErrorScene.FEED,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
                uiState.selectedFolderId != null && !uiState.isLoading && remoteItems.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isMiuix) {
                            MiuixFeedEmptyState(
                                icon = com.mioo.dao.ui.designsystem.HyperIcons.BookmarkOutline,
                                tint = Color(0xFFF59E0B),
                                isDark = prewarmDarkTheme,
                                title = "该订阅为空",
                                summary = "在串详情页点星标加入订阅，可在设置中开启新回复提醒。"
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "该订阅为空",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "在串详情页点星标加入订阅，可在设置中开启新回复提醒。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                else -> {
                    val feedImageUrls by produceState<List<String?>>(
                        emptyList(),
                        uiState.selectedFolderId,
                        localItems,
                        remoteItems
                    ) {
                        value = withContext(Dispatchers.Default) {
                            if (uiState.selectedFolderId == null) {
                                localItems.map { it.postData.imageUrl }
                            } else {
                                remoteItems.map { it.postData.imageUrl }
                            }
                        }
                    }
                    PrefetchListImages(
                        imageUrls = feedImageUrls,
                        listState = listState,
                        sizePx = ListThumbImage.SIZE_PX,
                        ahead = 2,
                        initialDelayMs = 450,
                        enabled = current && isActiveTab()
                    )

                    // 触底加载更多（本地收藏为全量数据，loadMoreRemote 在 VM 里对 null 夹直接返回）
                    LaunchedEffect(current, listState, remoteItems.size, uiState.loadedRemotePage) {
                        if (!current || folderId == null || remoteItems.isEmpty()) return@LaunchedEffect
                        snapshotFlow {
                            if (listState.firstVisibleItemIndex + 6 < remoteItems.size) {
                                return@snapshotFlow false
                            }
                            val lastLoadedRow = remoteItems.size - 1
                            lastLoadedRow >= 0 && listState.layoutInfo.visibleItemsInfo.any {
                                it.index in (lastLoadedRow - 2)..lastLoadedRow
                            }
                        }.distinctUntilChanged().collect { nearEnd ->
                            if (nearEnd) viewModel.loadMoreRemote()
                        }
                    }

                    val responsiveFling = com.mioo.dao.ui.components.rememberResponsiveListFling()
                    val localPinnedIds = if (uiState.selectedFolderId == null) {
                        pinnedFeedThreads[LOCAL_PINNED_FOLDER_KEY].orEmpty()
                    } else emptyList()
                    val localPinnedSet = remember(localPinnedIds) { localPinnedIds.toHashSet() }
                    val orderedLocalItems = remember(localItems, localPinnedIds) {
                        applyPinnedOrder(localItems, localPinnedIds) { it.id }
                    }
                    val activeFolderId = uiState.selectedFolderId
                    val remotePinnedIds = if (activeFolderId != null) {
                        pinnedFeedThreads[activeFolderId].orEmpty()
                    } else emptyList()
                    val remotePinnedSet = remember(remotePinnedIds) { remotePinnedIds.toHashSet() }
                    val orderedRemoteItems = remember(remoteItems, remotePinnedIds) {
                        applyPinnedOrder(remoteItems, remotePinnedIds) { it.idStr }
                    }
                    LazyColumn(
                        state = listState,
                        flingBehavior = responsiveFling,
                        modifier = Modifier
                            .fillMaxSize()
                            .catchRunningFling(responsiveFling)
                            .then(
                                if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                                else Modifier
                            )
                            .elasticEdgeBounce(listState = listState, enableTop = true, enableBottom = true),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = if (isMiuix) 16.dp else 12.dp,
                            end = if (isMiuix) 16.dp else 12.dp,
                            top = if (isMiuix) 4.dp else 12.dp,
                            bottom = navBottomPadding + 104.dp
                        )
                    ) {
                        if (uiState.selectedFolderId == null) {
                            items(offlineTransfers.entries.toList(), key = { "transfer_${it.key}" }) { (id, transfer) ->
                                com.mioo.dao.ui.screens.offline.OfflineTransferRow(id, transfer) { onNavigateToOfflineThread(id) }
                            }
                            items(
                                items = offlineItems,
                                key = { "o_${it.threadId}" },
                                contentType = { "offline_thread" }
                            ) { summary ->
                                val resolvedForumName = remember(summary.forumName, forumNames) {
                                    if (summary.forumName.startsWith("板块")) {
                                        FALLBACK_FORUM_NAME_REGEX.matchEntire(summary.forumName)
                                            ?.groupValues?.get(1)?.let { forumNames[it] } ?: summary.forumName
                                    } else {
                                        summary.forumName
                                    }
                                }
                                OfflineFeedRow(
                                    summary = summary,
                                    forumName = resolvedForumName,
                                    offlineImageDir = offlineImageDir,
                                    isUpdating = offlineTransfers[summary.threadId]?.let { it.error == null } == true,
                                    onNavigateToThread = onNavigateToOfflineThread,
                                    onUpdate = {
                                        viewModel.updateOffline(summary) { msg ->
                                            android.widget.Toast.makeText(
                                                context, msg, android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    onDelete = { pendingOfflineDelete = summary }
                                )
                            }
                            items(
                                items = orderedLocalItems,
                                key = { it.id },
                                contentType = { item ->
                                    if (item.postData.imageUrl != null) "bookmark_image" else "bookmark_text"
                                }
                            ) { item ->
                                val forumName = item.forumId
                                    ?.takeIf { it.isNotBlank() && it != "0" }
                                    ?.let { fid -> forumNames[fid] ?: "板块 $fid" }
                                LocalBookmarkRow(
                                    item = item,
                                    forumName = forumName,
                                    fling = responsiveFling,
                                    isPinned = item.id in localPinnedSet,
                                    notificationsEnabled = notificationsEnabled,
                                    folderNotifyEnabled = localBookmarksNotifyEnabled,
                                    notifyOverrideMode = manualNotifyOverrides[item.id],
                                    onNavigateToThread = openThread,
                                    onLongPressMenu = {
                                        actionDialogTarget = FeedActionDialogTarget(
                                            folderId = null,
                                            folderLabel = "本地收藏",
                                            folderNotifyEnabled = localBookmarksNotifyEnabled,
                                            postData = item.postData,
                                            replyCount = item.replyCount,
                                            onRemove = { viewModel.unsubscribe(item.id) }
                                        )
                                    },
                                    onUnsubscribe = { viewModel.unsubscribe(item.id) },
                                    onImageClick = openImage,
                                    emptyStringLambda = emptyStringLambda
                                )
                            }
                        } else {
                            uiState.selectedFolderId?.let { folderId ->
                                val folder = uiState.feedFolders.firstOrNull { it.uuid == folderId }
                                val folderNotifyOn = folder?.notifyEnabled ?: true
                                val folderLabel = folder?.name?.ifBlank { "该收藏夹" } ?: "该收藏夹"
                                items(
                                    items = orderedRemoteItems,
                                    key = { it.idStr },
                                    contentType = { item ->
                                        if (item.hasImage) "remote_image" else "remote_text"
                                    }
                                ) { item ->
                                    val cachedCount = cachedById[item.idStr]?.replyCount ?: 0
                                    val forumName = item.forumId
                                        ?.takeIf { it.isNotBlank() && it != "0" }
                                        ?.let { fid -> forumNames[fid] ?: "板块 $fid" }
                                    val displayItem = if (cachedCount > 0 && cachedCount != item.replyCount) {
                                        item.copy(replyCount = cachedCount)
                                    } else {
                                        item
                                    }
                                    RemoteBookmarkRow(
                                        item = displayItem,
                                        forumName = forumName,
                                        fling = responsiveFling,
                                        isPinned = item.idStr in remotePinnedSet,
                                        notificationsEnabled = notificationsEnabled,
                                        folderNotifyEnabled = folderNotifyOn,
                                        notifyOverrideMode = manualNotifyOverrides[item.idStr],
                                        onNavigateToThread = openThread,
                                        onLongPressMenu = {
                                            actionDialogTarget = FeedActionDialogTarget(
                                                folderId = folderId,
                                                folderLabel = folderLabel,
                                                folderNotifyEnabled = folderNotifyOn,
                                                postData = displayItem.postData,
                                                replyCount = displayItem.replyCount,
                                                onRemove = { viewModel.unsubscribeRemote(folderId, item.idStr) }
                                            )
                                        },
                                        onUnsubscribe = {
                                            viewModel.unsubscribeRemote(folderId, item.idStr)
                                        },
                                        onImageClick = openImage,
                                        emptyStringLambda = emptyStringLambda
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
            }
            }
        }
        }
    if (showAddFolderDialog) {
        com.mioo.dao.ui.screens.settings.FolderInputDialog(
            values = com.mioo.dao.ui.screens.settings.FolderInputValues(
                editingFolderUuid = null,
                newFolderName = newFolderName,
                newFolderUuid = newFolderUuid,
                folders = uiState.feedFolders,
                notifyEnabled = newFolderNotifyEnabled
            ),
            onNameChange = { newFolderName = it },
            onUuidChange = { newFolderUuid = it },
            onNotifyEnabledChange = { newFolderNotifyEnabled = it },
            onDismiss = { showAddFolderDialog = false },
            onAdd = { name, uuid, notifyEnabled ->
                viewModel.addFeedFolder(name, uuid, notifyEnabled)
                android.widget.Toast.makeText(context, "已添加订阅「$name」", android.widget.Toast.LENGTH_SHORT).show()
            },
            onUpdate = { _, _, _, _ -> }
        )
    }
    editingFloor?.let { bookmark ->
        com.mioo.dao.ui.components.FloorBookmarkDialog(
            bookmark = bookmark,
            onSave = { note -> viewModel.saveFloorNote(bookmark, note); editingFloor = null },
            onRemove = { viewModel.removeFloorBookmark(bookmark); editingFloor = null },
            onDismiss = { editingFloor = null }
        )
    }
    markReadSnapshot?.let { shown ->
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "全部标为已读？",
            message = "将当前「有更新」列表中的 ${shown.size} 个串标为已读。",
            confirmText = "全部已读",
            onDismiss = { markReadSnapshot = null },
            onConfirm = { viewModel.markUpdatesRead(shown); markReadSnapshot = null }
        )
    }
    actionDialogTarget?.let { target ->
        val postData = target.postData
        val currentMode = manualNotifyOverrides[postData.id]
            ?: com.mioo.dao.data.local.SubscriptionNotifyMode.FOLLOW_FOLDER
        val isPinned = postData.id in pinnedFeedThreads[feedPinnedFolderKey(target.folderId)].orEmpty()
        com.mioo.dao.ui.components.FeedThreadActionDialog(
            threadId = postData.id,
            threadTitle = postData.title,
            folderLabel = target.folderLabel,
            isPinned = isPinned,
            currentNotifyMode = currentMode,
            folderDefaultNotifyEnabled = target.folderNotifyEnabled,
            onTogglePin = {
                viewModel.togglePinThread(target.folderId, postData.id) { pinned ->
                    android.widget.Toast.makeText(
                        context,
                        if (pinned) "已置顶" else "已取消置顶",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onSelectNotifyMode = { mode ->
                viewModel.updateThreadNotifyMode(
                    threadId = postData.id,
                    mode = mode,
                    title = postData.title,
                    poUserHash = postData.userId,
                    replyCount = target.replyCount
                )
                val label = when (mode) {
                    com.mioo.dao.data.local.SubscriptionNotifyMode.FOLLOW_FOLDER -> "跟随收藏夹"
                    com.mioo.dao.data.local.SubscriptionNotifyMode.PO_ONLY -> "仅 PO 主更新"
                    com.mioo.dao.data.local.SubscriptionNotifyMode.MUTE -> "静音此串"
                    else -> "全部新回复"
                }
                android.widget.Toast.makeText(context, "已设为「$label」", android.widget.Toast.LENGTH_SHORT).show()
            },
            onRemoveSubscription = target.onRemove,
            onDismiss = { actionDialogTarget = null }
        )
    }
    activeImageUrl?.let { imageUrl ->
        ImageViewer(
            imageUrl = imageUrl,
            onDismiss = { activeImageUrl = null }
        )
    }
    }
}
private data class FeedActionDialogTarget(
    val folderId: String?,
    val folderLabel: String,
    val folderNotifyEnabled: Boolean,
    val postData: com.mioo.dao.ui.components.PostData,
    val replyCount: Int,
    val onRemove: () -> Unit
)
private val FALLBACK_FORUM_NAME_REGEX = Regex("^板块\\s*(\\d+)$")
private val FeedCardShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloorBookmarksPage(
    bookmarks: List<com.mioo.dao.data.local.FloorBookmarkEntity>, query: String,
    onOpen: (com.mioo.dao.data.local.FloorBookmarkEntity) -> Unit,
    onEdit: (com.mioo.dao.data.local.FloorBookmarkEntity) -> Unit
) {
    val filtered = remember(bookmarks, query) {
        val q = query.trim().lowercase()
        bookmarks.filter { q.isBlank() || it.note.lowercase().contains(q) || it.excerpt.lowercase().contains(q) || it.threadTitle.lowercase().contains(q) || it.postId.contains(q) }
    }
    if (filtered.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (query.isBlank()) "还没有收藏楼层" else "没有匹配的楼层", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(filtered, key = { "${it.threadId}_${it.postId}" }) { bookmark ->
            val shape = if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else FeedCardShape
            Card(Modifier.fillMaxWidth().combinedClickable(onClick = { onOpen(bookmark) }, onLongClick = { onEdit(bookmark) }), shape = shape, colors = CardDefaults.cardColors(containerColor = com.mioo.dao.ui.theme.readingCardColor())) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bookmark.threadTitle.ifBlank { "No.${bookmark.threadId}" }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("#${bookmark.postId}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                    if (bookmark.excerpt.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(bookmark.excerpt, maxLines = 4, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) }
                    bookmark.imageUrl?.takeIf(String::isNotBlank)?.let { image -> Spacer(Modifier.height(8.dp)); com.mioo.dao.ui.components.ListThumbAsyncImage(imageUrl = image, contentDescription = "楼层附图", preserveRatio = true) }
                    if (bookmark.note.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text("备注：${bookmark.note}", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    Text("第 ${bookmark.page} 页${if (bookmark.poOnly) " · 仅 PO" else ""} · 长按编辑备注", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdatesPage(
    updates: List<com.mioo.dao.data.repository.ThreadUpdate>, onlyPo: Boolean,
    onOnlyPoChange: (Boolean) -> Unit, onOpen: (com.mioo.dao.data.repository.ThreadUpdate) -> Unit,
    onMarkRead: (com.mioo.dao.data.repository.ThreadUpdate) -> Unit, onMarkAllRead: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(onClick = { onOnlyPoChange(!onlyPo) }, shape = CircleShape, color = if (onlyPo) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(if (onlyPo) "✓ 仅 PO 更新" else "仅 PO 更新", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.weight(1f)); TextButton(onClick = onMarkAllRead, enabled = updates.isNotEmpty()) { Text("全部已读") }
        }
        val rows = updates
        if (rows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (onlyPo) "暂无 PO 更新" else "暂时没有未读更新", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rows, key = { it.threadId }) { update ->
                val unread = (update.knownCount - update.readCount).coerceAtLeast(0)
                Card(Modifier.fillMaxWidth().combinedClickable(onClick = { onOpen(update) }, onLongClick = { onMarkRead(update) }), shape = if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else FeedCardShape, colors = CardDefaults.cardColors(containerColor = com.mioo.dao.ui.theme.readingCardColor())) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(update.title.ifBlank { "No.${update.threadId}" }, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis); if (unread > 0) Badge { Text("+$unread") } }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(update.sources.joinToString(" · ").ifBlank { "订阅" }, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(com.mioo.dao.ui.components.formatReadingTimestamp(update.updatedAt, includeSeconds = false), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        update.preview?.takeIf(String::isNotBlank)?.let { Spacer(Modifier.height(8.dp)); Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) }
                        Text("No.${update.threadId}${if (update.hasPoUpdate) " · PO 有更新" else ""} · 长按标为已读", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineFeedRow(
    summary: com.mioo.dao.data.local.OfflineThreadSummary,
    forumName: String,
    offlineImageDir: java.io.File,
    isUpdating: Boolean,
    onNavigateToThread: (String) -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit
) {
    com.mioo.dao.ui.screens.offline.OfflineThreadCard(
        summary = summary,
        forumName = forumName,
        isUpdating = isUpdating,
        offlineImageDir = offlineImageDir,
        onClick = { onNavigateToThread(summary.threadId) },
        onUpdate = onUpdate,
        onDelete = onDelete
    )
}

@Composable
private fun MiuixFeedEmptyState(
    icon: ImageVector,
    tint: Color,
    isDark: Boolean,
    title: String,
    summary: String
) {
    val colors = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 104.dp)
    ) {
        com.mioo.dao.ui.designsystem.HyperGlassIconBadge(
            icon = icon,
            tint = tint,
            isDark = isDark,
            badgeSize = 52.dp,
            iconSize = 26.dp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = summary,
            fontSize = 13.sp,
            color = colors.onBackgroundVariant,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeedTitleSearch(
    query: String,
    viewModel: FeedViewModel,
    state: FeedUiState,
    onOpenThread: (String) -> Unit,
    onImageClick: (String) -> Unit,
    listModifier: Modifier = Modifier
) {
    val cloudIndexSnapshot by viewModel.cloudIndex.collectAsState()
    val fullyIndexedCloudFolders by viewModel.fullyIndexedCloudFolders.collectAsState()
    val cachedThreads by viewModel.cachedFeedPosts.collectAsState()
    val cloudIndex = cloudIndexSnapshot.entries
    val indexingIncomplete = state.feedFolders.any { it.uuid !in fullyIndexedCloudFolders }
    val titleIndex by produceState<FeedTitleIndex?>(
        null, cloudIndex, state.feedFolders, state.offlineSummaries, state.bookmarkedThreads, cachedThreads
    ) {
        value = withContext(Dispatchers.Default) {
            buildFeedTitleIndex(
                cloudIndex,
                state.feedFolders,
                state.offlineSummaries,
                state.bookmarkedThreads,
                cachedThreads
            )
        }
    }
    val results by produceState<Pair<String, List<FeedTitleMatch>>?>(
        null, query, titleIndex
    ) {
        val index = titleIndex ?: return@produceState
        if (value?.first != query) delay(150)
        value = query to withContext(Dispatchers.Default) {
            index.search(query)
        }
    }
    val rows = results?.takeIf { it.first == query }?.second
    val prefetchStrategy = remember(query) {
        com.mioo.dao.ui.components.ListPrefetchStrategy(aheadCount = 2)
    }
    val listState = remember(query, prefetchStrategy) {
        LazyListState(prefetchStrategy = prefetchStrategy)
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val offlineImageDir = remember { java.io.File(context.filesDir, "offline_images") }
    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val responsiveConfiguration = com.mioo.dao.ui.components.rememberResponsiveListConfiguration()
    val responsiveFling = com.mioo.dao.ui.components.rememberResponsiveListFling()
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalViewConfiguration provides responsiveConfiguration
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .catchRunningFling(responsiveFling)
                .then(listModifier)
                .elasticEdgeBounce(listState = listState, enableTop = true, enableBottom = true),
            state = listState,
            flingBehavior = responsiveFling,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = if (isMiuix) 16.dp else 12.dp,
                end = if (isMiuix) 16.dp else 12.dp,
                top = if (isMiuix) 4.dp else 12.dp,
                bottom = navBottomPadding + 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (rows?.isEmpty() == true) {
                item {
                    Text(
                        if (indexingIncomplete) "暂未找到匹配的收藏，部分云端收藏尚未同步"
                        else "没有匹配的收藏",
                        Modifier.fillMaxWidth().padding(top = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            items(rows.orEmpty(), key = { it.threadId }) { row ->
                FeedSearchResultCard(
                    match = row,
                    fling = responsiveFling,
                    offlineImageDir = offlineImageDir,
                    onClick = { onOpenThread(row.threadId) },
                    onImageClick = onImageClick
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeedSearchResultCard(
    match: FeedTitleMatch,
    fling: ResponsiveListFling,
    offlineImageDir: java.io.File,
    onClick: () -> Unit,
    onImageClick: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val cardBg = sharedStyles?.cardColor ?: com.mioo.dao.ui.theme.readingCardColor()
    val border = sharedStyles?.cardBorder ?: com.mioo.dao.ui.theme.readingCardBorder()
    val meta = sharedStyles?.metaStyle ?: com.mioo.dao.ui.theme.readingMetaStyle()
    val bodyStyle = sharedStyles?.compactBodyMediumStyle ?: com.mioo.dao.ui.theme.readingCompactBodyStyle()
    val onOpen = remember(match.threadId, onClick) { onClick }
    val sourceLabel = remember(match.sources) { match.sources.joinToString(" · ") }
    val dateLabel = remember(match.createdAt, match.timestamp) {
        when {
            match.createdAt.isNotBlank() -> com.mioo.dao.ui.components.formatReadingTimeCached(match.createdAt)
            match.timestamp > 0L -> com.mioo.dao.ui.components.formatReadingTimestamp(match.timestamp, includeSeconds = false)
            else -> ""
        }
    }
    val isMiuixSearchCard = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val cardShape = if (isMiuixSearchCard) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else FeedCardShape
    val cardInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, cardShape)
            .let { if (border != null) it.border(border, cardShape) else it }
            .slowFlingClick(fling, onOpen)
            .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onOpen
            )
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                com.mioo.dao.ui.components.ReadingIdentity(
                    com.mioo.dao.ui.components.PostData(
                        id = match.threadId,
                        userId = match.userId.ifBlank { "无名氏" },
                        createdAt = "",
                        content = "",
                        isPo = false,
                        isAdmin = match.userId.equals("Admin", ignoreCase = true)
                    )
                )
                if (sourceLabel.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    com.mioo.dao.ui.components.ReadingPill(sourceLabel, maxWidth = 140)
                }
                if (dateLabel.isNotBlank()) {
                    Text(
                        " · $dateLabel",
                        modifier = Modifier.weight(1f),
                        style = meta.copy(fontWeight = FontWeight.Normal),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    "No.${match.threadId}",
                    style = meta.copy(fontWeight = FontWeight.Normal),
                    maxLines = 1,
                    softWrap = false,
                    color = scheme.onSurfaceVariant
                )
            }
            if (match.title != null || !match.htmlContent.isNullOrBlank() || !match.plainContent.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
            }
            match.title?.let { title ->
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!match.htmlContent.isNullOrBlank() || !match.plainContent.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (!match.htmlContent.isNullOrBlank()) {
                com.mioo.dao.ui.components.HtmlContent(
                    match.htmlContent,
                    onQuoteClick = {},
                    style = bodyStyle,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    enableGestures = false,
                    compactBlankLines = true
                )
            } else if (!match.plainContent.isNullOrBlank()) {
                Text(
                    match.plainContent,
                    style = bodyStyle,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val remoteImage = match.imageUrl
            if (!remoteImage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                com.mioo.dao.ui.components.ListThumbAsyncImage(
                    imageUrl = remoteImage,
                    contentDescription = "串附图",
                    preserveRatio = true,
                    modifier = Modifier.clickable { onImageClick(remoteImage) }
                )
            } else if (!match.coverFile.isNullOrBlank()) {
                val coverFile = remember(match.coverFile, offlineImageDir) {
                    java.io.File(offlineImageDir, match.coverFile)
                }
                var coverFailed by remember(match.coverFile, offlineImageDir) { mutableStateOf(false) }
                if (!coverFailed) {
                    Spacer(Modifier.height(10.dp))
                    com.mioo.dao.ui.components.LocalImagePreview(
                        coverFile,
                        onError = { coverFailed = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalBookmarkRow(
    item: BookmarkListItem,
    forumName: String?,
    fling: ResponsiveListFling,
    isPinned: Boolean,
    notificationsEnabled: Boolean,
    folderNotifyEnabled: Boolean,
    notifyOverrideMode: Int?,
    onNavigateToThread: (String) -> Unit,
    onLongPressMenu: () -> Unit,
    onUnsubscribe: () -> Unit,
    onImageClick: (String) -> Unit,
    emptyStringLambda: (String) -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val onClick = remember(item.id) { { onNavigateToThread(item.id) } }
    val hasHeaderBadges = isPinned || item.newReplyCount > 0 || (notificationsEnabled && notifyOverrideMode != null)

    Box {
        ThreadCard(
            modifier = Modifier.slowFlingClick(fling, onClick),
            postData = item.postData,
            replyCount = item.replyCount,
            forumName = forumName,
            onThreadClick = onClick,
            onQuoteClick = emptyStringLambda,
            onImageClick = onImageClick,
            onLongClick = onLongPressMenu,
            compactPreviewBlankLines = true,
            showReplyCount = false,
            headerBadges = if (hasHeaderBadges) {
                {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPinned) {
                            com.mioo.dao.ui.components.PinnedThreadBadge()
                        }
                        com.mioo.dao.ui.components.ThreadNotifyOverrideBadge(
                            overrideMode = notifyOverrideMode,
                            folderDefaultEnabled = folderNotifyEnabled,
                            notificationsEnabled = notificationsEnabled
                        )
                        if (item.newReplyCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.error) {
                                Text("+${item.newReplyCount}")
                            }
                        }
                    }
                }
            } else null
        )
        if (confirmDelete) {
            com.mioo.dao.ui.designsystem.DaoConfirmDialog(
                title = "取消订阅？",
                message = "将从订阅列表移除 No.${item.id}",
                confirmText = "移除",
                destructive = true,
                onDismiss = { confirmDelete = false },
                onConfirm = onUnsubscribe
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RemoteBookmarkRow(
    item: ThreadListItem,
    forumName: String?,
    fling: ResponsiveListFling,
    isPinned: Boolean,
    notificationsEnabled: Boolean,
    folderNotifyEnabled: Boolean,
    notifyOverrideMode: Int?,
    onNavigateToThread: (String) -> Unit,
    onLongPressMenu: () -> Unit,
    onUnsubscribe: () -> Unit,
    onImageClick: (String) -> Unit,
    emptyStringLambda: (String) -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val onClick = remember(item.idStr) { { onNavigateToThread(item.idStr) } }
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val cardBg = sharedStyles?.cardColor ?: com.mioo.dao.ui.theme.readingCardColor()
    val metaStyle = sharedStyles?.metaStyle ?: com.mioo.dao.ui.theme.readingMetaStyle()
    val bodyStyle = sharedStyles?.compactBodyMediumStyle ?: com.mioo.dao.ui.theme.readingCompactBodyStyle()
    val baseTitleMedium = MaterialTheme.typography.titleMedium
    val titleStyle = remember(baseTitleMedium) { baseTitleMedium.copy(fontWeight = FontWeight.Bold) }
    val baseLabelSmall = MaterialTheme.typography.labelSmall
    val timeStyle = remember(baseLabelSmall) { baseLabelSmall.copy(fontFeatureSettings = "tnum") }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                cardBg,
                if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
                    com.mioo.dao.ui.theme.MiuixCardShapes.radius16
                } else {
                    FeedCardShape
                }
            )
            .slowFlingClick(fling, onClick)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPressMenu
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.mioo.dao.ui.components.ReadingIdentity(item.postData)
                if (!forumName.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    com.mioo.dao.ui.components.ReadingPill(forumName)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "No.${item.idStr}",
                    style = metaStyle,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            item.postData.title?.takeIf { it.isNotBlank() && it != "无标题" }?.let { title ->
                Text(
                    text = title,
                    style = titleStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            com.mioo.dao.ui.components.HtmlContent(
                html = item.postData.content,
                onQuoteClick = emptyStringLambda,
                style = bodyStyle,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                enableGestures = false,
                compactBlankLines = true
            )

            item.postData.imageUrl?.let { imageUrl ->
                Spacer(modifier = Modifier.height(10.dp))
                val onThumbClick = remember(imageUrl, onImageClick) { { onImageClick(imageUrl) } }
                com.mioo.dao.ui.components.ListThumbAsyncImage(
                    imageUrl = imageUrl,
                    contentDescription = "串附图",
                    preserveRatio = true,
                    modifier = Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onThumbClick
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                val formattedTime = remember(item.postData.createdAt) {
                    com.mioo.dao.ui.components.formatReadingTimeCached(item.postData.createdAt)
                }
                if (formattedTime.isNotBlank()) {
                    Text(
                        text = formattedTime,
                        style = timeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isPinned) {
                    com.mioo.dao.ui.components.PinnedThreadBadge(
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                com.mioo.dao.ui.components.ThreadNotifyOverrideBadge(
                    overrideMode = notifyOverrideMode,
                    folderDefaultEnabled = folderNotifyEnabled,
                    notificationsEnabled = notificationsEnabled,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = { confirmDelete = true }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
                            com.mioo.dao.ui.designsystem.HyperIcons.Trash
                        } else {
                            Icons.Outlined.DeleteOutline
                        },
                        contentDescription = "取消云端订阅",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        RemoteUnsubscribeDialog(item.idStr, onDismiss = { confirmDelete = false }, onUnsubscribe = onUnsubscribe)
    }
}

@Composable
private fun RemoteUnsubscribeDialog(threadId: String, onDismiss: () -> Unit, onUnsubscribe: () -> Unit) {
    com.mioo.dao.ui.designsystem.DaoConfirmDialog(
        title = "取消订阅？",
        message = "将从订阅列表移除 No.$threadId",
        confirmText = "移除",
        destructive = true,
        onDismiss = onDismiss,
        onConfirm = onUnsubscribe
    )
}
