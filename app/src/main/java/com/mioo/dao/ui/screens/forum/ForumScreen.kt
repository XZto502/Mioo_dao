package com.mioo.dao.ui.screens.forum

import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.MutatePriority
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.derivedStateOf
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.designsystem.DaoLargeTopBar
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.designsystem.LocalLiquidGlassHazeState
import com.mioo.dao.ui.designsystem.liquidGlassSurface
import com.mioo.dao.ui.theme.CustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalCustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.Check
import top.yukonga.miuix.kmp.icon.icons.NavigatorSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalViewConfiguration
import com.mioo.dao.ui.components.rememberResponsiveListConfiguration
import com.mioo.dao.ui.components.rememberResponsiveListFling
import com.mioo.dao.ui.components.catchRunningFling
import com.mioo.dao.ui.components.ResponsiveListFling
import com.mioo.dao.ui.components.slowFlingClick
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import com.mioo.dao.ui.components.NetworkErrorScene
import com.mioo.dao.ui.components.NetworkErrorStateCard
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.local.PostDraftContent
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.TIMELINE_GROUP_ID
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.model.isTimelineForumId
import com.mioo.dao.data.model.isTimelinePseudoBoardId
import com.mioo.dao.data.model.supportsCustomTimelineFilter
import kotlinx.coroutines.flow.first
import com.mioo.dao.ui.components.FreeCopyDialog
import com.mioo.dao.ui.components.ImageViewer
import com.mioo.dao.ui.components.InlineCopyBanner
import com.mioo.dao.ui.components.InlineCopyClipboardExitEffect
import com.mioo.dao.ui.components.LocalInlineFreeCopy
import com.mioo.dao.ui.components.OptionalSelectionContainer
import com.mioo.dao.ui.components.ListThumbImage
import com.mioo.dao.ui.components.PrefetchListImages
import com.mioo.dao.ui.components.rememberInitialListViewport
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.components.ThreadCard
import com.mioo.dao.ui.components.ThreadListItem
import com.mioo.dao.ui.components.TimelineForumFilterSheet
import com.mioo.dao.ui.components.compressImageUnder2MB
import com.mioo.dao.ui.components.resolveDraftStorageTarget
import com.mioo.dao.ui.components.resolveInitialPostBoard
import com.mioo.dao.ui.components.timelineFilterShortLabel
import com.mioo.dao.ui.screens.settings.SettingsViewModel
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingTopBarColor
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.immersiveDialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf

internal val BoardDrawerWidth = 300.dp
private const val FORUM_SCROLL_TO_TOP_PRE_JUMP_INDEX = 12

internal fun forumScrollToTopPreJumpIndex(firstVisibleItemIndex: Int): Int? =
    if (firstVisibleItemIndex > FORUM_SCROLL_TO_TOP_PRE_JUMP_INDEX) {
        FORUM_SCROLL_TO_TOP_PRE_JUMP_INDEX
    } else {
        null
    }

class BoardDrawerSlot {
    var content by mutableStateOf<@Composable () -> Unit>({ })
    var gesturesEnabled by mutableStateOf(true)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ForumScreen(
    viewModel: ForumViewModel,
    isPageActive: () -> Boolean = { true },
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onNavigateToThread: (threadId: String) -> Unit,
    /** 底部 dock 栏下沉进度 0f(可见)→1f(隐藏)；发串按钮随之向内缩小淡出。 */
    dockSinkFraction: () -> Float = { 0f },
    onImageViewerOpenChange: (Boolean) -> Unit = {},
    onComposerOpenChange: (Boolean) -> Unit = {},
    onBottomSheetOpenChange: (Boolean) -> Unit = {},
    /** 与主框架共用，使抽屉盖在底部导航之上。 */
    drawerState: DrawerState,
    boardDrawerSlot: BoardDrawerSlot,
    scrollToTopEvents: SharedFlow<Unit>? = null,
    onScrollInProgressChange: (Boolean) -> Unit = {},
    onOpenNetworkDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier,

    headerData: com.mioo.dao.ui.components.CustomHeaderData = com.mioo.dao.ui.components.CustomHeaderData(),
    headerModifier: Modifier = Modifier,
    bodyModifier: Modifier = Modifier,

) {
    val uiState by viewModel.uiState.collectAsState()
    // Pins + cookies only — theme/font changes must not recompose the board list
    val forumSettings by settingsViewModel.forumScreenSettings.collectAsState()
    val previewMaxLines by settingsViewModel.forumPreviewLines.collectAsState()
    val context = LocalContext.current
    // Per-board scroll: rememberSaveable survives navigate→thread→back so position is restored.
    val currentForumId = viewModel.forumId
    val displayedForumId = uiState.displayedForumId
    val isBoardSwitchPending = displayedForumId != currentForumId && uiState.isRefreshing
    val prefetchStrategy = remember(displayedForumId, uiState.boardSwitchGeneration) {
        com.mioo.dao.ui.components.ListPrefetchStrategy(aheadCount = 2, warmFirstViewport = true)
    }
    val listState = rememberSaveable(
        displayedForumId,
        uiState.boardSwitchGeneration,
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
    val latestScrollChange = rememberUpdatedState(onScrollInProgressChange)
    LaunchedEffect(listState, viewModel) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                viewModel.setUserScrolling(scrolling)
                latestScrollChange.value(scrolling)
            }
    }
    androidx.compose.runtime.DisposableEffect(viewModel) {
        onDispose {
            viewModel.setUserScrolling(false)
            latestScrollChange.value(false)
        }
    }
    val drawerListState = rememberLazyListState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingPostDraft by remember {
        mutableStateOf<com.mioo.dao.data.local.DraftEntity?>(null)
    }
    var composerSession by remember { mutableIntStateOf(0) }
    var showTimelineFilterSheet by remember { mutableStateOf(false) }
    val composerVisibility = remember { MutableTransitionState(false) }
    composerVisibility.targetState = showCreateDialog
    val reducedComposerMotion = isReducedMotionEnabled()
    val composerCoversNavigation = composerVisibility.currentState || composerVisibility.targetState
    SideEffect { onComposerOpenChange(composerCoversNavigation) }
    SideEffect { onBottomSheetOpenChange(showTimelineFilterSheet) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onComposerOpenChange(false)
            onBottomSheetOpenChange(false)
        }
    }
    var isPostingThread by remember { mutableStateOf(false) }
    var freeCopyText by remember { mutableStateOf<String?>(null) }
    var inlineCopyActive by remember { mutableStateOf(false) }
    InlineCopyClipboardExitEffect(active = inlineCopyActive) {
        inlineCopyActive = false
    }
    var activeImageUrl by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val switchingBoardState = remember { mutableStateOf(false) }
    var switchingBoard by switchingBoardState
    val emptyStringLambda = remember { { _: String -> } }
    var handledRefreshGeneration by rememberSaveable(displayedForumId) { mutableLongStateOf(0L) }
    var alignAfterManualRefresh by remember(displayedForumId) { mutableStateOf(false) }
    val refreshScrollObserver = remember(displayedForumId, listState, viewModel) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Observe only; never consume motion or interrupt the list's fling.
                // The pull that starts a refresh is not a move away from its top.
                if (source == NestedScrollSource.Drag && available.y != 0f &&
                    (available.y < 0f || listState.canScrollBackward) &&
                    alignAfterManualRefresh) {
                    alignAfterManualRefresh = false
                }
                return Offset.Zero
            }
        }
    }

    val previousForumId = rememberSaveable { mutableStateOf(displayedForumId) }
    // True for a short window after board switch — pause prefetch/prewarm during swap
    var boardSwitchQuiet by remember { mutableStateOf(false) }

    suspend fun refreshFromTop() {
        if (listState.layoutInfo.totalItemsCount > 0) {
            listState.scrollToItem(0)
        }
        alignAfterManualRefresh = true
        viewModel.refresh()
    }

    val drawerBlocksMainList =
        drawerState.currentValue != DrawerValue.Closed ||
            drawerState.targetValue != DrawerValue.Closed

    LaunchedEffect(activeImageUrl) { onImageViewerOpenChange(activeImageUrl != null) }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val pullThresholdPx = with(density) { 80.dp.toPx() }
    val pullActivationSlopPx = with(density) { 8.dp.toPx() }
    val pullToRefreshState = remember(currentForumId, pullThresholdPx, pullActivationSlopPx) {
        ForumPullRefreshState(pullThresholdPx, pullActivationSlopPx)
    }
    val reducedBoardSwitchMotion = isReducedMotionEnabled()
    LaunchedEffect(scrollToTopEvents, listState, reducedBoardSwitchMotion) {
        scrollToTopEvents?.collectLatest {
            if (listState.layoutInfo.totalItemsCount <= 0) return@collectLatest
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                return@collectLatest
            }
            if (reducedBoardSwitchMotion) {
                listState.scrollToItem(0)
            } else {
                forumScrollToTopPreJumpIndex(listState.firstVisibleItemIndex)?.let { jumpIndex ->
                    listState.scrollToItem(jumpIndex)
                }
                listState.animateScrollToItem(0)
            }
        }
    }
    val boardSwitchCoverAlpha = remember { Animatable(0f) }
    val coverVisible by remember { derivedStateOf { boardSwitchCoverAlpha.value > 0.001f } }
    // Only split a new board's first measure under the existing opaque cover. Restoring
    // a list (including back navigation) must always measure the full viewport.
    val splitBoardLayout = remember(listState) {
        previousForumId.value != displayedForumId && !reducedBoardSwitchMotion &&
            boardSwitchCoverAlpha.value == 1f && uiState.displayItems.isNotEmpty()
    }
    LaunchedEffect(isBoardSwitchPending, displayedForumId, uiState.boardSwitchGeneration, reducedBoardSwitchMotion) {
        if (isBoardSwitchPending) {
            boardSwitchCoverAlpha.snapTo(1f)
        } else if (boardSwitchCoverAlpha.value > 0f) {
            // Hold the opaque readingBackground cover for one frame while the newly
            // committed board lays out its prewarmed cards, then reveal smoothly on GPU.
            withFrameNanos { }
            if (reducedBoardSwitchMotion) {
                boardSwitchCoverAlpha.snapTo(0f)
            } else {
                boardSwitchCoverAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                )
            }
        }
    }
    var showDelayedSwitchLoading by remember { mutableStateOf(false) }
    LaunchedEffect(isBoardSwitchPending, drawerBlocksMainList) {
        if (!isBoardSwitchPending || drawerBlocksMainList) {
            showDelayedSwitchLoading = false
            return@LaunchedEffect
        }
        delay(60)
        showDelayedSwitchLoading = true
    }
    // Top pull circle is the sole full-list loading indicator (initial / board switch / refresh).
    val showTopLoading = if (isBoardSwitchPending) {
        showDelayedSwitchLoading
    } else {
        uiState.isRefreshing || (uiState.isLoading && uiState.threads.isEmpty())
    }

    // User pull: fire refresh only when the VM is not already refreshing.
    LaunchedEffect(pullToRefreshState, pullToRefreshState.isRefreshing) {
        if (pullToRefreshState.isRefreshing && !uiState.isRefreshing) {
            // A pull can only trigger at the top; don't start another list scroll
            // mutation while the release gesture is dispatching its fling.
            alignAfterManualRefresh = true
            viewModel.refresh()
        }
    }
    // Drive the pull indicator from VM state (one-way after user or toolbar starts refresh).
    LaunchedEffect(pullToRefreshState, showTopLoading) {
        if (showTopLoading) {
            if (!pullToRefreshState.isRefreshing) {
                pullToRefreshState.startRefresh()
            }
        } else if (pullToRefreshState.isRefreshing) {
            pullToRefreshState.endRefresh()
        }
    }

    // Align a refreshed top only if the user has not started reading meanwhile.
    // A slow SWR response must not jump an already scrolling list back to item 0.
    LaunchedEffect(
        uiState.completedRefreshGeneration,
        uiState.completedRefreshForumId,
        displayedForumId
    ) {
        val generation = uiState.completedRefreshGeneration
        if (uiState.completedRefreshForumId != displayedForumId || generation <= handledRefreshGeneration) {
            return@LaunchedEffect
        }
        withFrameNanos { }
        if (alignAfterManualRefresh && !listState.isScrollInProgress) {
            listState.scrollToItem(0)
        }
        alignAfterManualRefresh = false
        handledRefreshGeneration = generation
    }

    // Paging via snapshotFlow — does not recompose the whole screen on every scroll frame
    // (derivedStateOf + LaunchedEffect(.value) used to restart the effect on flag churn).
    val latestItemCount = rememberUpdatedState(uiState.displayItems.size)
    LaunchedEffect(listState, displayedForumId) {
        snapshotFlow {
            val count = latestItemCount.value
            if (count <= 0 || listState.firstVisibleItemIndex + 10 < count) {
                return@snapshotFlow -1
            }
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow -1
            // The stable footer occupies one slot even while idle.
            if (last >= info.totalItemsCount - 3) count else -1
        }
            .distinctUntilChanged()
            .collect { triggerCount ->
                if (triggerCount <= 0) return@collect
                val s = viewModel.uiState.value
                if (!s.isLoading && !s.isRefreshing && !s.isLastPage) {
                    viewModel.loadNextPage()
                }
            }
    }

    // Board change: quiet heavy work briefly (no overlapping list transition).
    // Keep short — high-frequency board switches should not feel delayed (Emil: tens/day → reduce).
    LaunchedEffect(displayedForumId) {
        if (displayedForumId != previousForumId.value) {
            boardSwitchQuiet = true
            previousForumId.value = displayedForumId
            delay(160)
            boardSwitchQuiet = false
        }
    }

    LaunchedEffect(drawerState.currentValue, drawerState.targetValue) {
        val visible = drawerState.currentValue != DrawerValue.Closed ||
            drawerState.targetValue != DrawerValue.Closed
        if (visible && viewModel.forumGroups.value.isEmpty()) {
            viewModel.loadForumGroups()
        }
    }

    // Reset while the drawer is fully off-screen, so the first visible frame is already at the top.
    LaunchedEffect(drawerState, drawerListState) {
        snapshotFlow { drawerState.currentValue == DrawerValue.Closed && !drawerState.isAnimationRunning }
            .collect { closed ->
                if (closed && (drawerListState.canScrollBackward || drawerListState.isScrollInProgress)) {
                    drawerListState.scrollToItem(0, 0)
                }
            }
    }

    // Only the warmup effects need to observe navigation and the post-switch quiet window.
    val allowBackgroundWarm = remember(drawerState, isPageActive) {
        {
            drawerState.currentValue == DrawerValue.Closed && drawerState.targetValue == DrawerValue.Closed &&
                !boardSwitchQuiet && activeImageUrl == null && !showCreateDialog && isPageActive()
        }
    }
    val drawerWarmedState = remember { mutableStateOf(false) }
    val drawerVisibleState = rememberUpdatedState(drawerBlocksMainList)
    LaunchedEffect(drawerBlocksMainList) {
        if (drawerBlocksMainList) {
            drawerWarmedState.value = true
        }
    }

    val selectBoard = remember(viewModel, drawerState, scope, switchingBoardState) {
        { id: String, name: String ->
            if (!switchingBoardState.value) {
                switchingBoardState.value = true
                scope.launch {
                    val drawerClosed = kotlinx.coroutines.CompletableDeferred<Unit>()
                    try {
                        // Start fetching the new board in parallel with drawer close,
                        // but gate UI commit until the drawer finishes closing.
                        if (id != viewModel.forumId) {
                            viewModel.selectForum(id, name, readyGate = drawerClosed)
                        }
                        drawerState.close()
                    } finally {
                        drawerClosed.complete(Unit)
                        switchingBoardState.value = false
                    }
                }
            }
        }
    }
    val boardDrawerSheet: @Composable () -> Unit = remember(
        viewModel,
        settingsViewModel,
        drawerListState,
        selectBoard
    ) {
        {
            ForumBoardDrawer(
                viewModel = viewModel,
                settingsViewModel = settingsViewModel,
                drawerListState = drawerListState,
                populateList = { drawerVisibleState.value || drawerWarmedState.value },
                onSelectBoard = selectBoard
            )
        }
    }
    SideEffect {
        boardDrawerSlot.content = boardDrawerSheet
        boardDrawerSlot.gesturesEnabled = !switchingBoard
    }

    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val isDarkForum = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassEnabledForum = com.mioo.dao.ui.theme.LocalGlassEffectEnabled.current
    val miuixScrollBehavior = if (isMiuix && !headerData.enabled) MiuixScrollBehavior() else null
    val openBoardDrawer = remember(scope, drawerState, drawerListState) {
        {
            scope.launch {
                if (drawerState.isClosed) {
                    if (drawerListState.firstVisibleItemIndex > 0 ||
                        drawerListState.firstVisibleItemScrollOffset > 0
                    ) {
                        drawerListState.scrollToItem(0, 0)
                    }
                    drawerState.open()
                } else {
                    drawerState.close()
                }
            }
            Unit
        }
    }

    Box(Modifier.fillMaxSize()) {
            Scaffold(
            topBar = {
                if (isMiuix && !headerData.enabled) {
                    DaoLargeTopBar(
                        title = uiState.currentForumName,
                        scrollBehavior = miuixScrollBehavior,
                        navigationIcon = {
                            MiuixIconButton(
                                modifier = Modifier.padding(start = 12.dp),
                                onClick = openBoardDrawer
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.NavigatorSwitch,
                                    contentDescription = "切换板块",
                                    modifier = Modifier.size(22.dp),
                                    tint = MiuixTheme.colorScheme.onBackground
                                )
                            }
                        },
                        actions = {
                            if (supportsCustomTimelineFilter(currentForumId)) {
                                MiuixIconButton(
                                    onClick = {
                                        if (viewModel.forumGroups.value.isEmpty()) {
                                            viewModel.loadForumGroups()
                                        }
                                        showTimelineFilterSheet = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = HyperIcons.Filter,
                                        contentDescription = "时间线板块筛选",
                                        modifier = Modifier.size(22.dp),
                                        tint = if (forumSettings.timelineForumFilter.isActive) {
                                            MiuixTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MiuixTheme.colorScheme.onBackground
                                        }
                                    )
                                }
                            }
                            MiuixIconButton(
                                onClick = { scope.launch { refreshFromTop() } },
                                enabled = !uiState.isRefreshing
                            ) {
                                Icon(
                                    imageVector = HyperIcons.Refresh,
                                    contentDescription = "刷新",
                                    modifier = Modifier.size(22.dp),
                                    tint = MiuixTheme.colorScheme.onBackground
                                )
                            }
                        }
                    )
                } else {
                com.mioo.dao.ui.components.CustomHeaderBar(headerData, headerModifier) { headerStyle ->
                val navButtonColors = IconButtonDefaults.iconButtonColors(
                    contentColor = headerStyle.navigationContentColor,
                    disabledContentColor = headerStyle.navigationDisabledColor
                )
                val refreshColors = headerStyle.trailingActionAt(0)
                val refreshButtonColors = IconButtonDefaults.iconButtonColors(
                    contentColor = refreshColors.contentColor,
                    disabledContentColor = refreshColors.disabledContentColor
                )
                val headerHaze = LocalLiquidGlassHazeState.current
                val miuixHeaderPillFg = if (isMiuix && headerStyle.enabled) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    headerStyle.titleContentColor
                }
                TopAppBar(

                    title = {
                        var subtitleTapCount by remember { mutableIntStateOf(0) }
                        var lastSubtitleTapMs by remember { mutableLongStateOf(0L) }
                        val titleHaptics = LocalHapticFeedback.current
                        val titleCapsuleModifier = if (isMiuix && headerStyle.enabled) {
                            Modifier
                                .padding(start = 4.dp)
                                .liquidGlassSurface(
                                    shape = com.mioo.dao.ui.theme.MiuixCardShapes.radius16,
                                    hazeState = headerHaze,
                                    isDark = isDarkForum,
                                    blurRadius = 18.dp,
                                    shadowElevation = 6.dp,
                                    borderWidth = 0.85.dp
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        } else {
                            Modifier
                        }
                        Column(modifier = titleCapsuleModifier) {
                            // Instant title swap — no AnimatedContent tax on board change
                            Text(
                                text = uiState.currentForumName,
                                style = MaterialTheme.typography.titleMedium,
                                color = miuixHeaderPillFg,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "X岛 · nmbxd.com",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMiuix && headerStyle.enabled) {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                } else if (headerStyle.enabled) {
                                    headerStyle.subtitleContentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                },
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        val nextCount = if (now - lastSubtitleTapMs > 1500L) 1 else subtitleTapCount + 1
                                        lastSubtitleTapMs = now
                                        if (nextCount >= 5) {
                                            subtitleTapCount = 0
                                            titleHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            scope.launch {
                                                val store = SettingsDataStore.getInstance(context)
                                                val wasUnlocked = store.webClassicThemeUnlockedFlow.first()
                                                if (!wasUnlocked) {
                                                    store.saveWebClassicThemeUnlocked(true)
                                                }
                                                settingsViewModel.updateThemeColor("web_classic")
                                                Toast.makeText(
                                                    context,
                                                    if (!wasUnlocked) {
                                                        "已解锁并切换「经典网页」主题与分享配色（可在外观设置切回）( ´_ゝ`)旦"
                                                    } else {
                                                        "已切换「经典网页」主题 ( ´_ゝ`)旦"
                                                    },
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } else {
                                            subtitleTapCount = nextCount
                                        }
                                    }
                                    .padding(end = 12.dp, bottom = 2.dp)
                            )
                        }
                    },
                    navigationIcon = {
                        com.mioo.dao.ui.components.HeaderActionRow {
                        if (isMiuix && headerStyle.enabled) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .size(38.dp)
                                    .liquidGlassSurface(
                                        shape = CircleShape,
                                        hazeState = headerHaze,
                                        isDark = isDarkForum,
                                        blurRadius = 18.dp,
                                        shadowElevation = 6.dp,
                                        borderWidth = 0.85.dp
                                    )
                                    .clickable(onClick = openBoardDrawer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.NavigatorSwitch,
                                    contentDescription = "切换板块",
                                    modifier = Modifier.size(20.dp),
                                    tint = miuixHeaderPillFg
                                )
                            }
                        } else {
                        IconButton(
                            onClick = openBoardDrawer,
                            colors = navButtonColors
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "切换板块")
                        }
                        }
                        }
                    },
                    actions = {
                        com.mioo.dao.ui.components.HeaderActionRow {
                        if (supportsCustomTimelineFilter(currentForumId)) {
                            val filterColors = headerStyle.trailingActionAt(1)
                            if (isMiuix && headerStyle.enabled) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(38.dp)
                                        .liquidGlassSurface(
                                            shape = CircleShape,
                                            hazeState = headerHaze,
                                            isDark = isDarkForum,
                                            blurRadius = 18.dp,
                                            shadowElevation = 6.dp,
                                            borderWidth = 0.85.dp
                                        )
                                        .clickable {
                                            if (viewModel.forumGroups.value.isEmpty()) {
                                                viewModel.loadForumGroups()
                                            }
                                            showTimelineFilterSheet = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = HyperIcons.Filter,
                                        contentDescription = "时间线板块筛选",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (forumSettings.timelineForumFilter.isActive) {
                                            MiuixTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            miuixHeaderPillFg
                                        }
                                    )
                                }
                            } else {
                            IconButton(
                                onClick = {
                                    if (viewModel.forumGroups.value.isEmpty()) {
                                        viewModel.loadForumGroups()
                                    }
                                    showTimelineFilterSheet = true
                                },
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = filterColors.contentColor,
                                    disabledContentColor = filterColors.disabledContentColor
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterAlt,
                                    contentDescription = "时间线板块筛选"
                                )
                            }
                            }
                        }
                        if (isMiuix && headerStyle.enabled) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(38.dp)
                                    .liquidGlassSurface(
                                        shape = CircleShape,
                                        hazeState = headerHaze,
                                        isDark = isDarkForum,
                                        blurRadius = 18.dp,
                                        shadowElevation = 6.dp,
                                        borderWidth = 0.85.dp
                                    )
                                    .clickable(enabled = !uiState.isRefreshing) {
                                        scope.launch { refreshFromTop() }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = HyperIcons.Refresh,
                                    contentDescription = "刷新",
                                    modifier = Modifier.size(20.dp),
                                    tint = miuixHeaderPillFg
                                )
                            }
                        } else {
                        IconButton(
                            onClick = {
                                scope.launch { refreshFromTop() }
                            },
                            enabled = !uiState.isRefreshing,
                            colors = refreshButtonColors
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新")
                        }
                        }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (headerStyle.enabled) Color.Transparent else readingTopBarColor(),
                        titleContentColor = headerStyle.titleContentColor,
                        navigationIconContentColor = headerStyle.navigationContentColor,
                        actionIconContentColor = refreshColors.contentColor
                    )
                )
                }
                }
            },
            floatingActionButton = {
                if (isMiuix) {
                    ForumCreateFab(
                        isDark = isDarkForum,
                        dockSinkFraction = dockSinkFraction,
                        onClick = {
                            composerSession++
                            if (viewModel.forumGroups.value.isEmpty()) {
                                viewModel.loadForumGroups()
                            }
                            showCreateDialog = true
                        },
                        modifier = bodyModifier
                    )
                } else {
                FloatingActionButton(
                    onClick = {
                        composerSession++
                        if (viewModel.forumGroups.value.isEmpty()) {
                            viewModel.loadForumGroups()
                        }
                        showCreateDialog = true
                    },
                    modifier = Modifier
                        .then(bodyModifier)
                        .padding(bottom = 120.dp)
                        // dock 下沉时同步向内缩小 + 淡出 + 轻微下沉（绘制时读取，不触发重组）
                        .graphicsLayer {
                            val f = dockSinkFraction().coerceIn(0f, 1f)
                            val shrink = 1f - 0.5f * f
                            scaleX = shrink
                            scaleY = shrink
                            alpha = 1f - f
                            translationY = 24.dp.toPx() * f
                        },
                    // 去掉默认投影：elevation 阴影不随 graphicsLayer 缩放/淡出，
                    // 动画期间会残留成一块黑影
                    elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp
                    ),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "发串"
                    )
                }
                }
            },
            modifier = modifier,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (headerData.enabled) Color.Transparent else readingBackground()
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .then(bodyModifier)
                    // Only a custom header makes the Scaffold transparent. In that case
                    // the background must move with the body during the split transition.
                    .then(if (headerData.enabled) Modifier.background(readingBackground()) else Modifier)
                    .pointerInput(drawerState, listState, switchingBoard) {
                        // A flinging LazyColumn starts dragging immediately and may consume
                        // the horizontal touch before the parent drawer sees its slop.
                        // Observe Initial even when consumed, but claim only a clear right drag.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (switchingBoard ||
                                drawerState.currentValue != DrawerValue.Closed ||
                                drawerState.targetValue != DrawerValue.Closed
                            ) {
                                return@awaitEachGesture
                            }
                            val intent = BoardSwipeIntent(viewConfiguration.touchSlop)
                            var claimed = false
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.size != 1) return@awaitEachGesture
                                val change = event.changes.first()
                                if (claimed) {
                                    change.consume()
                                } else if (change.pressed) {
                                    when (intent.add(
                                        change.position.x - change.previousPosition.x,
                                        change.position.y - change.previousPosition.y
                                    )) {
                                        BoardSwipeIntent.Result.VERTICAL -> return@awaitEachGesture
                                        BoardSwipeIntent.Result.OPEN -> {
                                            claimed = true
                                            change.consume()
                                            scope.launch {
                                                // An active drag owns UserInput priority; Default
                                                // stopScroll can be cancelled before open() runs.
                                                listState.stopScroll(MutatePriority.PreventUserInput)
                                            }
                                            scope.launch {
                                                drawerState.open()
                                            }
                                        }
                                        BoardSwipeIntent.Result.WAIT -> Unit
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .nestedScroll(pullToRefreshState.nestedScrollConnection)
                    .then(
                        if (miuixScrollBehavior != null) {
                            Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .nestedScroll(refreshScrollObserver)
            ) {
                // Single list instance — pass only list fields so chrome/drawer flags
                // do not force every row to recompose.
                val onContinuePastBlocks = remember(viewModel) { { viewModel.continuePastBlockedPages() } }
                val onImageClick = remember { { url: String -> activeImageUrl = url } }
                val onBlockThread = remember(settingsViewModel) { { id: String -> settingsViewModel.addBlockedThread(id) } }
                val onBlockUser = remember(settingsViewModel) { { id: String -> settingsViewModel.addBlockedUser(id) } }
                val onHideBoardFromTimeline = remember(settingsViewModel, context, forumSettings.timelineForumFilter.mode) {
                    { boardId: String, boardLabel: String ->
                        val wasInclude = forumSettings.timelineForumFilter.mode == TimelineForumFilterMode.INCLUDE
                        settingsViewModel.hideBoardFromTimeline(boardId)
                        Toast.makeText(
                            context,
                            if (wasInclude) "已从时间线移出「$boardLabel」" else "已从时间线隐藏「$boardLabel」",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                val onOpenTimelineFilter = remember(viewModel) {
                    {
                        if (viewModel.forumGroups.value.isEmpty()) {
                            viewModel.loadForumGroups()
                        }
                        showTimelineFilterSheet = true
                    }
                }
                val onResetTimelineFilter = remember(settingsViewModel, context) {
                    {
                        settingsViewModel.updateTimelineForumFilter(TimelineForumFilter.NONE)
                        Toast.makeText(context, "已恢复显示全部时间线板块", Toast.LENGTH_SHORT).show()
                    }
                }
                val onFreeCopy = remember(forumSettings.inlineFreeCopyEnabled, context) {
                    { _: String, text: String ->
                        if (forumSettings.inlineFreeCopyEnabled) {
                            inlineCopyActive = true
                            android.widget.Toast.makeText(
                                context,
                                "自由复制已开启，返回手势退出",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            freeCopyText = text
                        }
                    }
                }
                val timelineForumNames = rememberTimelineForumNames(displayedForumId, viewModel)
                ForumListWarmup(displayedForumId, listState, uiState.displayItems, allowBackgroundWarm)
                ForumThreadListPane(
                    forumKey = displayedForumId,
                    forumNames = timelineForumNames,
                    previewMaxLines = previewMaxLines,
                    displayItems = uiState.displayItems,
                    isLoading = uiState.isLoading,
                    isRefreshing = uiState.isRefreshing,
                    isLastPage = uiState.isLastPage,
                    emptyHint = uiState.emptyHint,
                    timelineFilterActive = forumSettings.timelineForumFilter.isActive,
                    timelineFilterMode = forumSettings.timelineForumFilter.mode,
                    onContinuePastBlocks = onContinuePastBlocks,
                    onHideBoardFromTimeline = onHideBoardFromTimeline,
                    onOpenTimelineFilter = onOpenTimelineFilter,
                    onResetTimelineFilter = onResetTimelineFilter,
                    listState = listState,
                    emptyStringLambda = emptyStringLambda,
                    onNavigateToThread = onNavigateToThread,
                    onImageClick = onImageClick,
                    onBlockThread = onBlockThread,
                    onBlockUser = onBlockUser,
                    onFreeCopy = onFreeCopy,
                    inlineCopyActive = inlineCopyActive,
                    splitBoardLayout = splitBoardLayout
                )

                if (isBoardSwitchPending || coverVisible) {
                    val coverColor = readingBackground()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = if (isBoardSwitchPending) 1f else boardSwitchCoverAlpha.value
                            }
                            .background(coverColor)
                            .then(
                                if (isBoardSwitchPending) {
                                    Modifier.pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent().changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }

                var lastErrorMessage by remember { mutableStateOf<String?>(null) }
                if (uiState.errorMessage != null) {
                    lastErrorMessage = uiState.errorMessage
                }
                val errorModifier = if (uiState.displayItems.isEmpty()) {
                    Modifier
                        .align(Alignment.Center)
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 72.dp)
                } else {
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                }
                AnimatedVisibility(
                    visible = uiState.errorMessage != null,
                    enter = MiooMotion.softEnter(reducedComposerMotion),
                    exit = MiooMotion.softExit(reducedComposerMotion),
                    modifier = errorModifier
                ) {
                    lastErrorMessage?.let { error ->
                        NetworkErrorStateCard(
                            errorMessage = error,
                            onRetry = { viewModel.refresh() },
                            onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                            scene = NetworkErrorScene.FORUM
                        )
                    }
                }

                // Unified loading indicator: only the top pull-to-refresh circle.
                ForumPullRefreshOverlay(
                    state = pullToRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                AnimatedVisibility(
                    visible = inlineCopyActive,
                    enter = MiooMotion.bannerEnter(reducedComposerMotion),
                    exit = MiooMotion.bannerExit(reducedComposerMotion),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(2f)
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                ) {
                    InlineCopyBanner(
                        onExit = { inlineCopyActive = false }
                    )
                }
            }
        }

    freeCopyText?.let { text ->
        FreeCopyDialog(
            text = text,
            onDismiss = { freeCopyText = null }
        )
    }

    // Explicit saves keep the selected draft id. Recovery writes use a separate id.
    fun selectPostDraft(draft: DraftEntity) {
        pendingPostDraft = draft
        composerSession++
    }
    // 草稿箱 → 发串：总线收到草稿后打开对话框并预填
    val postDraftPrefill by viewModel.postDraftPrefill.collectAsState()
    LaunchedEffect(postDraftPrefill) {
        postDraftPrefill?.let { draft ->
            selectPostDraft(draft)
            if (viewModel.forumGroups.value.isEmpty()) {
                viewModel.loadForumGroups()
            }
            showCreateDialog = true
            viewModel.consumePostDraftPrefill()
        }
    }

    AnimatedVisibility(visibleState = composerVisibility,
        enter = fadeIn(tween(if (reducedComposerMotion) 0 else 220)) + slideInVertically(tween(if (reducedComposerMotion) 0 else 220)) { it / 12 },
        exit = fadeOut(tween(if (reducedComposerMotion) 0 else 180)) + slideOutVertically(tween(if (reducedComposerMotion) 0 else 180)) { it / 12 }) {
        val postDrafts by viewModel.postDrafts.collectAsState()
        val forumGroups by viewModel.forumGroups.collectAsState()
        key(composerSession) {
        val recovery = remember(viewModel) { viewModel.newPostDraftRecovery() }
        val recoveryId = recovery.id
        val selectableDrafts = remember(postDrafts, recoveryId) {
            if (recoveryId == null) postDrafts else postDrafts.filterNot { it.id == recoveryId }
        }
        val initialDraft = pendingPostDraft?.let { PostDraftContent.from(it) } ?: PostDraftContent("", "", "")
        val initialBoard = remember(pendingPostDraft, currentForumId, uiState.currentForumName) {
            resolveInitialPostBoard(
                draft = pendingPostDraft,
                currentForumId = currentForumId,
                currentForumName = uiState.currentForumName,
                forumGroups = forumGroups
            )
        }
        CreateThreadEditor(
            cookies = forumSettings.cookiesList,
            selectedCookieIndex = forumSettings.selectedCookieIndex,
            confirmCookieBeforeSend = forumSettings.confirmCookieBeforeSend,
            cookieNotes = forumSettings.cookieNotes,
            initialBoardId = initialBoard?.id.orEmpty(),
            initialBoardName = initialBoard?.name.orEmpty(),
            forumGroups = forumGroups,
            pinnedForums = forumSettings.pinnedForums,
            onRetryLoadForums = { viewModel.loadForumGroups() },
            initialContent = initialDraft.content,
            initialTitle = initialDraft.title,
            initialName = initialDraft.name,
            drafts = selectableDrafts,
            onRecoverySnapshot = recovery::update,
            onSelectDraft = {
                recovery.finish()
                selectPostDraft(it)
            },
            // 草稿箱开关关闭时不提供「存草稿」按钮（参数为 null 时对话框隐藏该入口）
            onSaveDraft = if (forumSettings.draftBoxEnabled) {
                { targetBoardId: String, targetBoardName: String, draftTitle: String, draftAuthor: String, draftContent: String, onDone: (Boolean) -> Unit ->
                    val storageTarget = resolveDraftStorageTarget(targetBoardId, targetBoardName)
                    viewModel.savePostDraft(
                        title = draftTitle,
                        author = draftAuthor,
                        content = draftContent,
                        draftId = pendingPostDraft?.id ?: 0,
                        targetForumId = storageTarget.id,
                        targetForumName = storageTarget.name
                    ) { id ->
                        if (id != null) {
                            pendingPostDraft = PostDraftContent(draftTitle, draftAuthor, draftContent)
                                .toDraft(storageTarget.id, storageTarget.name)
                                .copy(id = id)
                            settingsViewModel.clearNewThreadDraft()
                        }
                        Toast.makeText(context, if (id != null) "已存入草稿箱" else "草稿保存失败，请重试", Toast.LENGTH_SHORT).show()
                        onDone(id != null)
                    }
                }
            } else null,
            onCookieSelect = { settingsViewModel.selectCookie(it) },
            isSubmitting = isPostingThread,
            onDismiss = {
                if (!isPostingThread) {
                    recovery.finish()
                    showCreateDialog = false
                    pendingPostDraft = null
                    settingsViewModel.clearNewThreadDraft()
                }
            },
            onSubmit = { targetBoardId, targetBoardName, title, author, content, imageUri, cookie ->
                if (!isPostingThread) {
                    isPostingThread = true
                    scope.launch {
                        val imageFile = try {
                            imageUri?.let { compressImageUnder2MB(context, it) }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            isPostingThread = false
                            throw e
                        } catch (_: Exception) {
                            isPostingThread = false
                            Toast.makeText(context, "图片处理失败", Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        viewModel.createThread(
                            title = title,
                            author = author,
                            content = content,
                            imageFile = imageFile,
                            cookie = cookie,
                            targetForumId = targetBoardId,
                            targetForumName = targetBoardName
                        ) { ok, message ->
                            imageFile?.delete()
                            isPostingThread = false
                            if (ok) {
                                recovery.finish()
                                settingsViewModel.clearNewThreadDraft()
                                pendingPostDraft?.let { viewModel.deleteDraft(it.id) }
                                pendingPostDraft = null
                                showCreateDialog = false
                                val toastText = if (targetBoardId == currentForumId) {
                                    "新串发送成功"
                                } else {
                                    "已发送至「$targetBoardName」"
                                }
                                Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "发串失败: $message", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        )
        }
    }

    activeImageUrl?.let { imageUrl ->
        ImageViewer(
            imageUrl = imageUrl,
            onDismiss = { activeImageUrl = null }
        )
    }

    if (showTimelineFilterSheet) {
        val forumGroups by viewModel.forumGroups.collectAsState()
        TimelineForumFilterSheet(
            currentFilter = forumSettings.timelineForumFilter,
            forumGroups = forumGroups,
            pinnedForums = forumSettings.pinnedForums,
            onRetryLoadForums = { viewModel.loadForumGroups() },
            onApply = { next ->
                val previous = forumSettings.timelineForumFilter
                showTimelineFilterSheet = false
                settingsViewModel.updateTimelineForumFilter(next)
                if (next != previous) {
                    if (listState.layoutInfo.totalItemsCount > 0) {
                        scope.launch { listState.scrollToItem(0) }
                    }
                    val toastMsg = if (next.isActive) {
                        "已应用时间线筛选（${timelineFilterShortLabel(next)}）"
                    } else {
                        "已恢复显示全部时间线板块"
                    }
                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showTimelineFilterSheet = false }
        )
    }
    }
}

@Composable
private fun ForumCreateFab(
    isDark: Boolean,
    dockSinkFraction: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fabInteraction = remember { MutableInteractionSource() }
    val pressed by fabInteraction.collectIsPressedAsState()
    val reduced = isReducedMotionEnabled()
    val pressScaleState = animateFloatAsState(
        targetValue = if (pressed && !reduced) MiooMotion.ScalePress else 1f,
        animationSpec = if (reduced) {
            tween(0)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "pressScale"
    )
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 86.dp)
            .size(56.dp)
            .graphicsLayer {
                val f = dockSinkFraction().coerceIn(0f, 1f)
                val shrink = (1f - 0.5f * f) * pressScaleState.value
                scaleX = shrink
                scaleY = shrink
                alpha = 1f - f
                translationY = 24.dp.toPx() * f
            }
            .liquidGlassSurface(
                shape = CircleShape,
                hazeState = null,
                isDark = isDark,
                accentTint = MiuixTheme.colorScheme.primary,
                blurRadius = 18.dp,
                shadowElevation = 12.dp,
                borderWidth = 1.dp
            )
            .clickable(
                interactionSource = fabInteraction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = HyperIcons.Add,
            contentDescription = "发串",
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForumPullRefreshOverlay(
    state: ForumPullRefreshState,
    modifier: Modifier = Modifier
) {
    // Defer initial cold-start spinner by one frame so the first window draw
    // does not compile PullToRefresh shadow/arc shaders alongside root chrome.
    var settledFirstFrame by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        settledFirstFrame = true
    }
    val showIndicator by remember(state) {
        derivedStateOf { state.isRefreshing || state.progress > 0f }
    }
    LaunchedEffect(state) {
        snapshotFlow {
            if (state.isRefreshing) 1f else state.progress.coerceIn(0f, 1.5f)
        }.collectLatest { fraction ->
            state.indicatorState.snapTo(fraction)
        }
    }
    if (settledFirstFrame && showIndicator) {
        PullToRefreshDefaults.Indicator(
            state = state.indicatorState,
            isRefreshing = state.isRefreshing,
            modifier = modifier
        )
    }
}

@Composable
private fun rememberTimelineForumNames(
    forumKey: String,
    viewModel: ForumViewModel
): Map<String, String> {
    if (!isTimelineForumId(forumKey)) return emptyMap()
    val forumGroups by viewModel.forumGroups.collectAsState()
    return remember(forumGroups) {
        forumGroups.flatMap { it.forums }.associate { it.id to it.name }
    }
}

@Composable
private fun ForumBoardDrawer(
    viewModel: ForumViewModel,
    settingsViewModel: SettingsViewModel,
    drawerListState: LazyListState,
    populateList: () -> Boolean,
    onSelectBoard: (String, String) -> Unit
) {
    val context = LocalContext.current
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val isDark = if (isMiuix) MiuixTheme.colorScheme.background.luminance() < 0.5f else false
    val customSurface = LocalCustomSurfaceTheme.current
    val drawerShape = remember(isMiuix) {
        if (isMiuix) MiuixCardShapes.drawerSheetEnd24
        else RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    }
    val drawerContainerColor = if (isMiuix) {
        if (isDark && customSurface == CustomSurfaceTheme.NONE) Color(0xFF0C0C0E)
        else MiuixTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surface
    }
    val drawerBorderColor = if (isMiuix) {
        MiuixTheme.colorScheme.dividerLine.copy(alpha = if (isDark) 0.75f else 0.55f)
    } else {
        Color.Transparent
    }
    val drawerModifier = if (isMiuix) {
        Modifier
            .width(BoardDrawerWidth)
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                val outline = drawerShape.createOutline(size, layoutDirection, this)
                clipRect(left = 1.dp.toPx()) {
                    drawOutline(
                        outline = outline,
                        color = drawerBorderColor,
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
            }
    } else {
        Modifier
            .width(BoardDrawerWidth)
            .fillMaxSize()
    }
    ModalDrawerSheet(
        modifier = drawerModifier,
        drawerShape = drawerShape,
        drawerContainerColor = drawerContainerColor,
        drawerTonalElevation = 0.dp,
        // Sheet color runs under the gesture pill; content is padded inside.
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        if (isMiuix) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "切换板块",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                MiuixIconButton(
                    onClick = {
                        viewModel.loadForumGroups()
                        Toast.makeText(context, "正在刷新板块列表...", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .border(0.5.dp, MiuixTheme.colorScheme.dividerLine, CircleShape),
                    backgroundColor = MiuixTheme.colorScheme.surface,
                    minHeight = 36.dp,
                    minWidth = 36.dp,
                    cornerRadius = 18.dp
                ) {
                    Icon(
                        imageVector = HyperIcons.Refresh,
                        contentDescription = "刷新板块列表",
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.statusBarsPadding())
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "切换板块",
                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = {
                        // Ensure groups load even if cold-start deferral skipped them
                        viewModel.loadForumGroups()
                        Toast.makeText(context, "正在刷新板块列表...", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "刷新板块列表",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (populateList()) {
            ForumBoardDrawerList(
                viewModel = viewModel,
                settingsViewModel = settingsViewModel,
                drawerListState = drawerListState,
                onSelectBoard = onSelectBoard
            )
        }
    }
}

internal fun isForumGroupExpanded(
    groupId: String,
    timelineGroupExpanded: Boolean,
    expandedForumGroups: List<String>
): Boolean = if (groupId == TIMELINE_GROUP_ID) {
    timelineGroupExpanded
} else {
    expandedForumGroups.contains(groupId)
}

@Composable
private fun ForumBoardDrawerList(
    viewModel: ForumViewModel,
    settingsViewModel: SettingsViewModel,
    drawerListState: LazyListState,
    onSelectBoard: (String, String) -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val reducedMotion = isReducedMotionEnabled()
    val forumGroups by viewModel.forumGroups.collectAsState()
    val timelineItems by viewModel.timelineItems.collectAsState()
    val forumSettings by settingsViewModel.forumScreenSettings.collectAsState()
    val context = LocalContext.current
    val timelineForums = remember(timelineItems) {
        timelineItems.map { item ->
            com.mioo.dao.data.model.Forum(
                id = item.forumId,
                name = item.label,
                msg = item.notice
            )
        }
    }
    val displayForumGroups = remember(forumGroups, timelineForums) {
        val timelineGroup = com.mioo.dao.data.model.ForumGroup(
            id = TIMELINE_GROUP_ID,
            name = "时间线",
            forums = timelineForums
        )
        val filtered = forumGroups.mapNotNull { group ->
            val normalForums = group.forums.filterNot { isTimelinePseudoBoardId(it.id) }
            if (normalForums.isEmpty()) null else group.copy(forums = normalForums)
        }
        listOf(timelineGroup) + filtered
    }
    val initialViewport = rememberInitialListViewport(
        hasContent = displayForumGroups.isNotEmpty(),
        steps = 10,
        deferFirstRow = true
    )
    val pinnedForumsList = remember(displayForumGroups, forumSettings.pinnedForums) {
        displayForumGroups.flatMap { it.forums }
            .filter { forumSettings.pinnedForums.contains(it.id) }
            .distinctBy { it.id }
    }
    val drawerConfiguration = rememberResponsiveListConfiguration()
    val drawerFling = rememberResponsiveListFling()
    val starPainter = rememberVectorPainter(if (isMiuix) HyperIcons.StarFilled else Icons.Default.Star)
    val expandMorePainter = rememberVectorPainter(
        if (isMiuix) Icons.Rounded.KeyboardArrowDown else Icons.Default.ExpandMore
    )
    CompositionLocalProvider(LocalViewConfiguration provides drawerConfiguration) {
    LazyColumn(
        state = drawerListState,
        flingBehavior = drawerFling,
        modifier = Modifier.fillMaxSize().then(initialViewport.modifier),
        // 抽屉盖住底栏后，只留系统导航条安全区，滚到底仍能看全板块
        contentPadding = PaddingValues(
            top = if (isMiuix) 4.dp else 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding() + 16.dp,
            start = if (isMiuix) 16.dp else 12.dp,
            end = if (isMiuix) 16.dp else 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isMiuix) 0.dp else 4.dp)
    ) {
        if (pinnedForumsList.isNotEmpty()) {
            item(key = "header_pinned", contentType = "drawer_header") {
                if (isMiuix) {
                    MiuixSmallTitle(
                        text = "置顶版块",
                        insideMargin = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)
                    )
                } else {
                    Text(
                        text = "置顶版块",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
            }
            itemsIndexed(
                items = pinnedForumsList,
                key = { _, it -> "pinned_${it.id}" },
                contentType = { _, _ -> "drawer_forum" }
            ) { idx, forum ->
                val timelineBadge = if (supportsCustomTimelineFilter(forum.id) && forumSettings.timelineForumFilter.isActive) {
                    timelineFilterShortLabel(forumSettings.timelineForumFilter)
                } else {
                    null
                }
                ForumDrawerItem(
                    modifier = if (reducedMotion) {
                        Modifier
                    } else {
                        Modifier.animateItem(
                            fadeInSpec = MiooMotion.tweenOut(200),
                            fadeOutSpec = MiooMotion.tweenExit(160),
                            placementSpec = MiooMotion.softSpring()
                        )
                    },
                    name = forum.name,
                    selected = { forum.id == viewModel.forumId },
                    showStar = true,
                    starPainter = starPainter,
                    starTint = if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary,
                    badgeText = timelineBadge,
                    isFirstInGroup = idx == 0,
                    isLastInGroup = idx == pinnedForumsList.lastIndex,
                    onClick = { onSelectBoard(forum.id, forum.name) },
                    onLongClick = {
                        val wasPinned = forumSettings.pinnedForums.contains(forum.id)
                        settingsViewModel.togglePinForum(forum.id)
                        Toast.makeText(
                            context,
                            if (wasPinned) "已取消置顶" else "已将版块置顶",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
            item(key = "divider_pinned", contentType = "drawer_divider") {
                if (isMiuix) {
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }

        // Normal Forum Groups — each group stays collapsed with AnimatedVisibility
        // (0 forum rows composed while collapsed) and expands with a smooth accordion transition.
        displayForumGroups.forEach { group ->
            val groupExpanded = isForumGroupExpanded(
                groupId = group.id,
                timelineGroupExpanded = forumSettings.timelineGroupExpanded,
                expandedForumGroups = forumSettings.expandedForumGroups
            )
            item(key = "group_${group.id}", contentType = "drawer_group") {
                val chevronRotation by animateFloatAsState(
                    targetValue = if (groupExpanded) 180f else 0f,
                    animationSpec = if (reducedMotion) {
                        snap()
                    } else {
                        tween(
                            durationMillis = if (groupExpanded) 240 else 200,
                            easing = FastOutSlowInEasing
                        )
                    },
                    label = "drawerGroupChevron"
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isMiuix) {
                        val colors = MiuixTheme.colorScheme
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(MiuixCardShapes.radius12)
                                .clickable { settingsViewModel.toggleForumGroupExpand(group.id) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onBackgroundVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.secondaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${group.forums.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onBackgroundVariant,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                painter = expandMorePainter,
                                contentDescription = if (groupExpanded) "收起分类" else "展开分类",
                                tint = colors.onBackgroundVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = chevronRotation }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { settingsViewModel.toggleForumGroupExpand(group.id) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.name,
                                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${group.forums.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Icon(
                                painter = expandMorePainter,
                                contentDescription = if (groupExpanded) "收起分类" else "展开分类",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = chevronRotation }
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = groupExpanded,
                        enter = MiooMotion.accordionEnter(reducedMotion),
                        exit = MiooMotion.accordionExit(reducedMotion)
                    ) {
                        Column(
                            modifier = if (isMiuix) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            },
                            verticalArrangement = if (isMiuix) Arrangement.Top else Arrangement.spacedBy(4.dp)
                        ) {
                            group.forums.forEachIndexed { idx, forum ->
                                val isPinned = forumSettings.pinnedForums.contains(forum.id)
                                val timelineBadge = if (supportsCustomTimelineFilter(forum.id) && forumSettings.timelineForumFilter.isActive) {
                                    timelineFilterShortLabel(forumSettings.timelineForumFilter)
                                } else {
                                    null
                                }
                                ForumDrawerItem(
                                    name = forum.name,
                                    selected = { forum.id == viewModel.forumId },
                                    showStar = isPinned,
                                    starPainter = starPainter,
                                    starTint = if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    badgeText = timelineBadge,
                                    isFirstInGroup = idx == 0,
                                    isLastInGroup = idx == group.forums.lastIndex,
                                    onClick = { onSelectBoard(forum.id, forum.name) },
                                    onLongClick = {
                                        settingsViewModel.togglePinForum(forum.id)
                                        Toast.makeText(
                                            context,
                                            if (isPinned) "已取消置顶" else "已将版块置顶",
                                            Toast.LENGTH_SHORT
                                        ).show()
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
}

private val DrawerItemShape = RoundedCornerShape(10.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumDrawerItem(
    name: String,
    selected: () -> Boolean,
    showStar: Boolean,
    starPainter: Painter,
    starTint: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badgeText: String? = null,
    isFirstInGroup: Boolean = false,
    isLastInGroup: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isSelected by remember(selected) { derivedStateOf(selected) }
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    if (isMiuix) {
        val groupShape = when {
            isFirstInGroup && isLastInGroup -> MiuixCardShapes.radius16
            isFirstInGroup -> MiuixCardShapes.drawerTop16
            isLastInGroup -> MiuixCardShapes.drawerBottom16
            else -> androidx.compose.ui.graphics.RectangleShape
        }
        val colors = MiuixTheme.colorScheme
        val rowBg = if (isSelected) colors.tertiaryContainer else colors.surface
        val textColor = if (isSelected) colors.onTertiaryContainer else colors.onSurface
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(groupShape)
                .background(rowBg)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                if (showStar) {
                    Icon(
                        painter = starPainter,
                        contentDescription = "已置顶",
                        tint = starTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = name,
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = textColor,
                    modifier = Modifier.weight(1f)
                )
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(SmoothRoundedCornerShape(6.dp))
                            .background(
                                if (isSelected) colors.primary.copy(alpha = 0.14f)
                                else colors.secondaryContainer
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelected) colors.onTertiaryContainer else colors.onSurfaceVariantSummary,
                            maxLines = 1
                        )
                    }
                }
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = MiuixIcons.Check,
                        contentDescription = "当前板块",
                        tint = colors.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (!isLastInGroup) {
                MiuixHorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.5.dp,
                    color = colors.dividerLine
                )
            }
        }
        return
    }
    // Instant selection colors — no per-item animateColorAsState or Surface wrapper overhead
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier
                        .clip(DrawerItemShape)
                        .background(containerColor)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        if (showStar) {
            Icon(
                painter = starPainter,
                contentDescription = "已置顶",
                tint = starTint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) {
                androidx.compose.ui.text.font.FontWeight.Bold
            } else {
                androidx.compose.ui.text.font.FontWeight.Normal
            },
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badgeText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ForumListWarmup(
    forumKey: String,
    listState: LazyListState,
    displayItems: List<ThreadListItem>,
    enabled: () -> Boolean
) {
    if (!enabled() || displayItems.isEmpty()) return
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val quoteLinkColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
    val prewarmDarkTheme = sharedStyles?.darkTheme ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val previewDicePreset = com.mioo.dao.ui.components.LocalDicePreset.current
    val latestDisplayItems = rememberUpdatedState(displayItems)
    LaunchedEffect(forumKey, listState, quoteLinkColor, prewarmDarkTheme, previewDicePreset) {
        snapshotFlow {
            val size = latestDisplayItems.value.size
            if (size == 0) null else (listState.firstVisibleItemIndex / 4) to size
        }
            .distinctUntilChanged()
            .collectLatest { state ->
                val (batch, _) = state ?: return@collectLatest
                val items = latestDisplayItems.value
                val start = (batch * 4 - 8).coerceAtLeast(0)
                val end = (batch * 4 + 20).coerceAtMost(items.size)
                if (start >= end) return@collectLatest
                val htmls = ArrayList<String>(end - start)
                val createdAts = ArrayList<String>(end - start)
                for (index in start until end) {
                    val post = items[index].postData
                    htmls.add(post.content)
                    createdAts.add(post.createdAt)
                }
                withContext(Dispatchers.Default) {
                    for (createdAt in createdAts) {
                        kotlinx.coroutines.yield()
                        com.mioo.dao.ui.components.formatReadingHeaderTime(createdAt)
                    }
                    kotlinx.coroutines.yield()
                    com.mioo.dao.ui.components.HtmlParseCache.prewarm(
                        htmlList = htmls,
                        quoteLinkColor = quoteLinkColor,
                        darkTheme = prewarmDarkTheme,
                        dicePreset = previewDicePreset,
                        compactBlankLines = true
                    )
                }
            }
    }

    // Prefetch only when not flinging (see PrefetchListImages).
    val prefetchUrls = remember(displayItems) {
        // Paging appends can leave thousands of old rows. Read only the settled window.
        object : AbstractList<String?>() {
            override val size: Int get() = displayItems.size
            override fun get(index: Int): String? = displayItems[index].postData.imageUrl
        }
    }
    PrefetchListImages(
        imageUrls = prefetchUrls,
        listState = listState,
        sizePx = ListThumbImage.SIZE_PX,
        ahead = 2,
        initialDelayMs = 450
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumThreadListPane(
    forumKey: String,
    forumNames: Map<String, String>,
    previewMaxLines: Int,
    displayItems: List<ThreadListItem>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    isLastPage: Boolean,
    emptyHint: String? = null,
    timelineFilterActive: Boolean = false,
    timelineFilterMode: TimelineForumFilterMode = TimelineForumFilterMode.ALL,
    onContinuePastBlocks: () -> Unit = {},
    onHideBoardFromTimeline: (String, String) -> Unit = { _, _ -> },
    onOpenTimelineFilter: () -> Unit = {},
    onResetTimelineFilter: () -> Unit = {},
    listState: LazyListState,
    emptyStringLambda: (String) -> Unit,
    onNavigateToThread: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onBlockThread: (String) -> Unit,
    onBlockUser: (String) -> Unit,
    onFreeCopy: (String, String) -> Unit,
    inlineCopyActive: Boolean = false,
    splitBoardLayout: Boolean
) {
    val isEmptyLoading = displayItems.isEmpty() && (isLoading || isRefreshing)
    val isEmptyIdle = displayItems.isEmpty() && !isLoading && !isRefreshing

    var blockTarget by remember { mutableStateOf<ThreadListItem?>(null) }
    val haptics = LocalHapticFeedback.current
    val initialViewport = rememberInitialListViewport(
        hasContent = splitBoardLayout,
        resetKey = listState,
        steps = 2
    )

    // A single dialog is shared by all visible rows.
    blockTarget?.let { target ->
        val actions = buildList {
            add(com.mioo.dao.ui.components.PostAction("屏蔽此串 (No.${target.idStr})", com.mioo.dao.ui.components.PostActionIcons.block, true) { onBlockThread(target.idStr) })
            add(com.mioo.dao.ui.components.PostAction("屏蔽该饼干 (ID: ${target.userHash})", com.mioo.dao.ui.components.PostActionIcons.blockUser, true) { onBlockUser(target.userHash) })
            val targetForumId = target.forumId
            if (supportsCustomTimelineFilter(forumKey) && targetForumId != null && !isTimelinePseudoBoardId(targetForumId)) {
                val boardLabel = forumNames[targetForumId] ?: "板块 $targetForumId"
                val hideLabel = if (timelineFilterMode == TimelineForumFilterMode.INCLUDE) {
                    "从时间线移出「$boardLabel」"
                } else {
                    "在时间线隐藏「$boardLabel」"
                }
                add(
                    com.mioo.dao.ui.components.PostAction(
                        label = hideLabel,
                        icon = com.mioo.dao.ui.components.PostActionIcons.hideBoard,
                        destructive = true
                    ) { onHideBoardFromTimeline(targetForumId, boardLabel) }
                )
            }
            add(com.mioo.dao.ui.components.PostAction("复制文本", com.mioo.dao.ui.components.PostActionIcons.copy) { onFreeCopy(target.idStr, target.rawContent) })
        }
        com.mioo.dao.ui.components.PostActionSheet(
            title = "内容操作 No.${target.idStr}",
            onDismiss = { blockTarget = null },
            actions = actions
        )
    }
    // The platform edge stretch can consume the first pull while unwinding a
    // fling at the top. The refresh indicator owns this edge interaction instead.
    val responsiveConfiguration = rememberResponsiveListConfiguration()
    val responsiveFling = rememberResponsiveListFling()
    val onItemLongClick = remember(haptics) {
        { item: ThreadListItem ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            blockTarget = item
        }
    }
    CompositionLocalProvider(
        LocalOverscrollConfiguration provides null,
        LocalViewConfiguration provides responsiveConfiguration,
        LocalInlineFreeCopy provides inlineCopyActive
    ) {
    OptionalSelectionContainer(enabled = inlineCopyActive) {
    // Always keep a LazyColumn so pull-to-refresh has a scrollable child.
    LazyColumn(
        state = listState,
        flingBehavior = responsiveFling,
        // ModalNavigationDrawer already owns its scrim/gestures. Disabling this child
        // as targetValue changes can cancel a diagonal drag before the drawer settles.
        modifier = Modifier.fillMaxSize()
            .then(initialViewport.modifier)
            .catchRunningFling(responsiveFling)
            .semantics {
                @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                testTagsAsResourceId = true
            }
            .testTag("forum_board_list"),
        verticalArrangement = Arrangement.spacedBy(
            if (LocalUiStyle.current == UiStyle.MIUIX) 10.dp else 8.dp
        ),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 12.dp,
            // Move the existing bottom breathing room into a stable footer.
            // 8 dp item spacing + its 92 dp height preserve the idle layout.
            bottom = if (displayItems.isEmpty()) 100.dp else 0.dp
        )
    ) {
        // Only show the empty/loading placeholder when there is truly no data.
        // Never swap a full item list for a 1-row spacer — that clamps scroll to top
        // (especially on navigate → thread → popBackStack recomposition).
        if (isEmptyLoading) {
            item(key = "empty_loading", contentType = "loading") {
                Spacer(modifier = Modifier.height(1.dp))
            }
            return@LazyColumn
        }
        if (isEmptyIdle) {
            item(key = "empty_idle", contentType = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            emptyHint ?: "该板块下暂无串。",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!emptyHint.isNullOrBlank() && !isLastPage) {
                            TextButton(onClick = onContinuePastBlocks) {
                                Text("继续加载下一页")
                            }
                        }
                        if (supportsCustomTimelineFilter(forumKey) && timelineFilterActive) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onOpenTimelineFilter) {
                                    Text("调整筛选")
                                }
                                TextButton(onClick = onResetTimelineFilter) {
                                    Text("显示全部")
                                }
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }
        items(
            items = displayItems,
            key = { it.id },
            contentType = { item -> if (item.hasImage) "thread_image" else "thread_text" }
        ) { item ->
            ForumThreadRow(
                item = item,
                forumName = if (isTimelineForumId(forumKey)) item.forumId?.let {
                    forumNames[it] ?: "板块 $it"
                } else null,
                fling = responsiveFling,
                previewMaxLines = previewMaxLines,
                emptyStringLambda = emptyStringLambda,
                onNavigateToThread = onNavigateToThread,
                onImageClick = onImageClick,
                onItemLongClick = onItemLongClick
            )
        }

        if (!emptyHint.isNullOrBlank() && displayItems.isNotEmpty() && !isLoading) {
            item(key = "blocked_hint", contentType = "hint") {
                DisableSelection {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = emptyHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isLastPage) {
                            TextButton(onClick = onContinuePastBlocks) {
                                Text("继续加载下一页")
                            }
                        }
                        if (supportsCustomTimelineFilter(forumKey) && timelineFilterActive) {
                            TextButton(onClick = onOpenTimelineFilter) {
                                Text("调整筛选")
                            }
                        }
                    }
                }
            }
        }

        if (displayItems.isNotEmpty()) {
            // Removing a loading item at the scroll boundary clamps the list
            // immediately upward. Change only its contents, never its geometry.
            item(key = "paging_footer", contentType = "paging_footer") {
                DisableSelection {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator()
                        } else if (isLastPage) {
                            Text(
                                text = "已加载全部串。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

/**
 * Isolated list row so parent list chrome / image-gate toggles only recompose rows
 * whose inputs actually change ([ThreadListItem] is @Immutable).
 */
@Composable
private fun ForumThreadRow(
    item: ThreadListItem,
    forumName: String?,
    fling: ResponsiveListFling,
    previewMaxLines: Int,
    emptyStringLambda: (String) -> Unit,
    onNavigateToThread: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onItemLongClick: (ThreadListItem) -> Unit
) {
    val inlineFreeCopy = LocalInlineFreeCopy.current
    val onThreadClick = remember(item.idStr, onNavigateToThread) {
        { onNavigateToThread(item.idStr) }
    }
    val onLongClick = remember(item, onItemLongClick) {
        { onItemLongClick(item) }
    }
    ThreadCard(
        modifier = Modifier.testTag(if (item.replyCount >= 20) "forum_long_thread_card" else "forum_thread_card")
            .let { if (inlineFreeCopy) it else it.slowFlingClick(fling, onThreadClick) },
        postData = item.postData,
        forumName = forumName,
        replyCount = item.replyCount,
        onThreadClick = onThreadClick,
        onQuoteClick = emptyStringLambda,
        onImageClick = onImageClick,
        onLongClick = onLongClick,
        contentMaxLines = previewMaxLines,
        compactPreviewBlankLines = true
    )
}

