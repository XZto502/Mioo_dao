package com.mioo.dao.ui.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import com.mioo.dao.LocalPredictiveBackEnabled
import com.mioo.dao.LocalSwipeBackDirection
import com.mioo.dao.LocalSwipeBackEnabled
import com.mioo.dao.data.model.SwipeBackDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.BackHandler
import androidx.activity.OnBackPressedCallback
import androidx.activity.BackEventCompat
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.layout
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.createGraph
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.Spring
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import com.mioo.dao.ui.designsystem.liquidGlassSource
import com.mioo.dao.ui.designsystem.liquidGlassSurface
import com.mioo.dao.ui.theme.readingBackground
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.findActivity
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mioo.dao.ui.screens.feed.FeedScreen
import com.mioo.dao.data.repository.FloorDestination
import com.mioo.dao.ui.screens.feed.FeedViewModel
import com.mioo.dao.ui.screens.forum.BoardDrawerSlot
import com.mioo.dao.ui.screens.forum.BoardDrawerWidth
import com.mioo.dao.ui.screens.forum.ForumScreen
import com.mioo.dao.ui.screens.forum.ForumViewModel
import com.mioo.dao.ui.screens.search.SearchScreen
import com.mioo.dao.ui.screens.search.SearchViewModel
import com.mioo.dao.ui.screens.settings.FeatureGuideScreen
import com.mioo.dao.ui.screens.settings.NetworkDiagnosticsScreen
import com.mioo.dao.ui.screens.settings.NetworkDiagnosticsViewModel
import com.mioo.dao.ui.screens.settings.OpenSourceCreditsScreen
import com.mioo.dao.ui.screens.settings.SettingsCategory
import com.mioo.dao.ui.screens.settings.SettingsCategoryScreen
import com.mioo.dao.ui.screens.settings.SettingsScreen
import com.mioo.dao.ui.screens.settings.SettingsViewModel
import com.mioo.dao.ui.screens.settings.defaultOptionIdForSection
import com.mioo.dao.ui.screens.settings.settingsCategoryForSection
import com.mioo.dao.ui.screens.settings.MoreScreen
import com.mioo.dao.ui.screens.settings.HistoryScreen
import com.mioo.dao.ui.screens.thread.ThreadScreen
import com.mioo.dao.ui.screens.thread.ThreadViewModel


sealed class Screen(val route: String) {
    object Home : Screen("home")
    object SettingsDetail : Screen("settings_detail?section={section}") {
        fun createRoute(section: String? = null): String =
            if (section.isNullOrBlank()) "settings_detail"
            else "settings_detail?section=$section"
    }
    object SettingsCategoryRoute : Screen("settings_category/{category}?option={option}") {
        fun createRoute(category: String, option: String? = null): String =
            if (option.isNullOrBlank()) "settings_category/$category"
            else "settings_category/$category?option=$option"
    }
    object FeatureGuide : Screen("feature_guide")
    object NetworkDiagnostics : Screen("network_diagnostics")
    object OpenSourceCredits : Screen("open_source_credits")
    object UserSystem : Screen("user_system")
    object DraftBox : Screen("draft_box")
    object Search : Screen("search")
    object Thread : Screen("thread/{threadId}?replyDraftId={replyDraftId}&offline={offline}&jumpToLatest={jumpToLatest}&floorId={floorId}&floorPage={floorPage}&readThrough={readThrough}") {
        fun floorRoute(target: FloorDestination) =
            "thread/${target.threadId}?floorId=${target.postId}&floorPage=${target.page}&readThrough=${target.readCount}&offline=${target.offline}"

        fun createRoute(
            threadId: String,
            replyDraftId: Long? = null,
            offline: Boolean = false,
            jumpToLatest: Boolean = false
        ) = when {
            offline -> "thread/$threadId?offline=true"
            jumpToLatest -> "thread/$threadId?jumpToLatest=true"
            replyDraftId != null -> "thread/$threadId?replyDraftId=$replyDraftId"
            else -> "thread/$threadId"
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiooDaoNavGraph(
    modifier: Modifier = Modifier,
    initialThreadId: String? = null,
    pendingThreadId: String? = null,
    pendingJumpToLatest: Boolean = false,
    pendingHomeTab: Int? = null,
    pendingSettingsSection: String? = null,
    onPendingThreadConsumed: () -> Unit = {},
    onPendingWidgetDestinationConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val threadLeaveHandlers = remember { mutableMapOf<String, () -> Unit>() }
    var requestPageBack by remember { mutableStateOf<(() -> Unit)?>(null) }
    var flushPendingBack by remember { mutableStateOf<(() -> Unit)?>(null) }
    val isHomeRoute = remember(navController) { mutableStateOf(initialThreadId.isNullOrBlank()) }
    val visibleTopRoute = remember(navController) {
        mutableStateOf<String?>(if (!initialThreadId.isNullOrBlank()) Screen.Thread.route else Screen.Home.route)
    }
    val hostActivity = LocalContext.current as? android.app.Activity

    // A second tap can land while the detail page is still sliding over the list.
    // The list stays hit-testable until the cover finishes, so ignore that repeat.
    // No launchSingleTop here: thread→thread (跳转原串) targets the same route
    // pattern, and singleTop would reuse the top entry instead of stacking a new
    // one — the screen then never leaves the old thread (threadId is read once
    // in ThreadViewModel).
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val openThread: (String, Boolean) -> Unit = remember(navController, keyboardController, focusManager) {
        { id, offline ->
            if (id.isNotBlank()) {
                flushPendingBack?.invoke()
                val top = navController.currentBackStackEntry
                val topIsThread = top?.destination?.route == Screen.Thread.route
                val topId = top?.arguments?.getString("threadId")
                val alreadyOpen = topIsThread && topId == id
                if (!alreadyOpen) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    navController.navigate(Screen.Thread.createRoute(id, offline = offline))
                }
            }
        }
    }

    val navigateToThread: (String) -> Unit = remember(openThread) { { openThread(it, false) } }
    val navigateToOfflineThread: (String) -> Unit = remember(openThread) { { openThread(it, true) } }
    val navigateToFloor: (FloorDestination) -> Unit = remember(navController, keyboardController, focusManager) {
        { target ->
            flushPendingBack?.invoke()
            val top = navController.currentBackStackEntry
            if (target.threadId.toLongOrNull() != null && top?.arguments?.getString("threadId") != target.threadId) {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                navController.navigate(Screen.Thread.floorRoute(target))
            }
        }
    }

    var instantThreadTarget by remember { mutableStateOf<String?>(null) }
    val latestRepliesViewModel = if (pendingJumpToLatest && pendingThreadId != null) {
        val topEntry by navController.currentBackStackEntryAsState()
        topEntry?.takeIf { entry ->
            entry.destination.route == Screen.Thread.route &&
                entry.arguments?.getString("threadId") == pendingThreadId &&
                entry.arguments?.getBoolean("offline") != true
        }?.let { entry -> hiltViewModel<ThreadViewModel>(entry) }
    } else null
    LaunchedEffect(pendingThreadId, pendingJumpToLatest, latestRepliesViewModel) {
        val id = pendingThreadId ?: return@LaunchedEffect
        if (id.isNotBlank()) {
            flushPendingBack?.invoke()
            // Plain push (see navigateToThread): singleTop breaks thread→thread.
            // 与 navigateToThread 相同的去重：同一串已在栈顶时不重复入栈（连点通知场景）
            val top = navController.currentBackStackEntry
            val sameThread = top?.arguments?.getString("threadId") == id
            val needsOnlineEntry = pendingJumpToLatest && top?.arguments?.getBoolean("offline") == true
            val alreadyOpen = top?.destination?.route == Screen.Thread.route && sameThread && !needsOnlineEntry
            if (!alreadyOpen) {
                instantThreadTarget = id
                navController.navigate(Screen.Thread.createRoute(id, jumpToLatest = pendingJumpToLatest))
            } else if (pendingJumpToLatest) {
                // The back stack can update before this composition sees its new top entry.
                val viewModel = latestRepliesViewModel ?: return@LaunchedEffect
                viewModel.openLatestReplies()
            }
            onPendingThreadConsumed()
        }
    }

    // Read once per activity. Querying animator scale on every navigation janks the first frame.
    val reducedMotion = isReducedMotionEnabled()
    val predictiveBackEnabled = LocalPredictiveBackEnabled.current
    val swipeBackEnabled = LocalSwipeBackEnabled.current
    val swipeBackDirection = LocalSwipeBackDirection.current
    val latestPredictiveBack = rememberUpdatedState(predictiveBackEnabled)

    val density = LocalDensity.current
    var currentTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val forumScrollToTopEvents = remember {
        kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    }

    val bottomBarItems = remember {
        listOf(
            Triple(0, Icons.Default.Home, "板块"),
            Triple(1, Icons.Default.Bookmark, "收藏"),
            Triple(2, Icons.Default.History, "历史"),
            Triple(3, Icons.Default.Settings, "更多")
        )
    }

    // 板块抽屉包在底栏外层：底栏留在抽屉 content 里，由 scrim 压暗，不再滑出隐藏
    val boardDrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    LaunchedEffect(pendingHomeTab, pendingSettingsSection) {
        if (!pendingSettingsSection.isNullOrBlank()) {
            flushPendingBack?.invoke()
            if (boardDrawerState.currentValue != DrawerValue.Closed) {
                boardDrawerState.close()
            }
            val top = navController.currentBackStackEntry
            val targetCategory = settingsCategoryForSection(pendingSettingsSection)
            if (targetCategory != null) {
                val targetOption = defaultOptionIdForSection(pendingSettingsSection)
                val alreadyInCategory = top?.destination?.route == Screen.SettingsCategoryRoute.route &&
                    top.arguments?.getString("category") == targetCategory.id &&
                    top.arguments?.getString("option") == targetOption
                if (!alreadyInCategory) {
                    navController.navigate(
                        Screen.SettingsCategoryRoute.createRoute(targetCategory.id, targetOption)
                    )
                }
            } else {
                val alreadyInSettings = top?.destination?.route == Screen.SettingsDetail.route
                if (!alreadyInSettings) {
                    navController.navigate(Screen.SettingsDetail.createRoute())
                }
            }
            onPendingWidgetDestinationConsumed()
        } else if (pendingHomeTab != null) {
            flushPendingBack?.invoke()
            if (boardDrawerState.currentValue != DrawerValue.Closed) {
                boardDrawerState.close()
            }
            if (navController.currentBackStackEntry?.destination?.route != Screen.Home.route) {
                navController.popBackStack(Screen.Home.route, inclusive = false)
            }
            currentTabIndex = pendingHomeTab.coerceIn(0, 3)
            onPendingWidgetDestinationConsumed()
        }
    }
    val boardDrawerSlot = remember { BoardDrawerSlot() }
    val drawerBackProgress = remember { Animatable(0f) }
    val drawerScope = rememberCoroutineScope()
    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            val route = entry.destination.route
            isHomeRoute.value = route == Screen.Home.route
            if (route != Screen.Home.route && boardDrawerState.currentValue != DrawerValue.Closed) {
                boardDrawerState.close()
            }
        }
    }
    // 大图查看器打开时收起悬浮 dock：不遮查看器底部药丸、不拦点击
    var isImageViewerOpen by remember { mutableStateOf(false) }
    var isComposerOpen by remember { mutableStateOf(false) }
    var isBottomSheetOpen by remember { mutableStateOf(false) }
    // Scroll the feed downward (finger up) and the tab capsule slides off the bottom.
    // A short reverse drag, or hitting the top, brings it back.
    val bottomBarVisibleFlow = remember { kotlinx.coroutines.flow.MutableStateFlow(true) }
    val bottomBarSlide = remember { Animatable(0f) }
    val hideAfterPx = with(density) { 36.dp.toPx() }
    val showAfterPx = with(density) { 16.dp.toPx() }
    val composerOpenState = rememberUpdatedState(isComposerOpen)
    val bottomBarScrollAway = remember { floatArrayOf(0f) }
    LaunchedEffect(isComposerOpen) {
        bottomBarScrollAway[0] = 0f
        bottomBarVisibleFlow.value = true
    }
    val bottomBarScroll = remember(hideAfterPx, showAfterPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // Scrolling the composer or its picker must not hide the home navigation.
                if (composerOpenState.value) return Offset.Zero
                // Compose 1.6 only reports Drag and Fling. Both should move the bar.
                if (source != NestedScrollSource.Drag && source != NestedScrollSource.Fling) {
                    return Offset.Zero
                }
                // Overscroll at the top: the list did not consume a downward drag.
                if (available.y > 0f && consumed.y == 0f) {
                    bottomBarScrollAway[0] = 0f
                    bottomBarVisibleFlow.value = true
                    return Offset.Zero
                }
                val dy = consumed.y
                if (dy < 0f) {
                    if (bottomBarScrollAway[0] < 0f) bottomBarScrollAway[0] = 0f
                    bottomBarScrollAway[0] += -dy
                    if (bottomBarScrollAway[0] >= hideAfterPx) {
                        bottomBarScrollAway[0] = 0f
                        bottomBarVisibleFlow.value = false
                    }
                } else if (dy > 0f) {
                    if (bottomBarScrollAway[0] > 0f) bottomBarScrollAway[0] = 0f
                    bottomBarScrollAway[0] -= dy
                    if (-bottomBarScrollAway[0] >= showAfterPx) {
                        bottomBarScrollAway[0] = 0f
                        bottomBarVisibleFlow.value = true
                    }
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(currentTabIndex) {
        bottomBarVisibleFlow.value = true
    }
    // 260ms EaseOut dumped the travel into the first frames. 560ms felt slow.
    // 340ms FastOutSlowIn keeps the slide visible without dragging.
    val bottomBarSlideSpec = remember {
        MiooMotion.bottomBarTween<Float>()
    }
    LaunchedEffect(bottomBarVisibleFlow, reducedMotion) {
        bottomBarVisibleFlow.collectLatest { visible ->
            val target = if (visible) 0f else 1f
            if (reducedMotion) {
                bottomBarSlide.snapTo(target)
            } else {
                bottomBarSlide.animateTo(target, bottomBarSlideSpec)
            }
        }
    }

    val homeBusyFlow = remember { kotlinx.coroutines.flow.MutableStateFlow(false) }
    val homeScrolling = remember { BooleanArray(1) }
    val homeTouching = remember { BooleanArray(1) }
    val updateHomeBusy = remember(homeBusyFlow, homeScrolling, homeTouching) {
        { scrolling: Boolean?, touching: Boolean? ->
            scrolling?.let { homeScrolling[0] = it }
            touching?.let { homeTouching[0] = it }
            homeBusyFlow.value = homeScrolling[0] || homeTouching[0]
        }
    }

    val boardHeaderData = com.mioo.dao.ui.components.rememberCustomHeaderData()
    SyncCustomHeaderStatusBar(
        visibleTopRoute = { visibleTopRoute.value },
        currentTabIndex = currentTabIndex,
        drawerState = boardDrawerState,
        isOverlayOpen = isImageViewerOpen || isComposerOpen,
        headerData = boardHeaderData
    )

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = boardDrawerState,
        // Closed-state opening is direction-arbitrated by the board list. Having
        // both draggable handlers compete cancels opening while the list flings.
        gesturesEnabled = (boardDrawerState.currentValue == DrawerValue.Open ||
            boardDrawerState.targetValue == DrawerValue.Open) &&
            boardDrawerSlot.gesturesEnabled &&
            isHomeRoute.value &&
            currentTabIndex == 0 &&
            !isImageViewerOpen &&
            !isComposerOpen &&
            !isBottomSheetOpen,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(
            alpha = 0.42f * (1f - drawerBackProgress.value)
        ),
        drawerContent = {
            // Material 3 1.3+ computes drawer anchors from drawerContent width on first layout;
            // keep width fixed before ForumScreen populates boardDrawerSlot.content so Closed != 0f.
            Box(
                Modifier
                    .width(BoardDrawerWidth)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -drawerBackProgress.value * size.width }
            ) {
                boardDrawerSlot.content()
            }
            val backOwner = LocalOnBackPressedDispatcherOwner.current
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(backOwner, lifecycleOwner, boardDrawerState.currentValue) {
                val callback = object : OnBackPressedCallback(boardDrawerState.currentValue == DrawerValue.Open) {
                    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                        if (!latestPredictiveBack.value) return
                        drawerScope.launch { drawerBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f)) }
                    }
                    override fun handleOnBackCancelled() {
                        if (!latestPredictiveBack.value) return
                        drawerScope.launch { drawerBackProgress.animateTo(0f, spring()) }
                    }
                    override fun handleOnBackPressed() {
                        drawerScope.launch {
                            if (drawerBackProgress.value > 0f) {
                                drawerBackProgress.animateTo(1f, tween(if (reducedMotion) 0 else 180))
                                boardDrawerState.snapTo(DrawerValue.Closed)
                                drawerBackProgress.snapTo(0f)
                            } else {
                                boardDrawerState.close()
                            }
                        }
                    }
                }
                backOwner?.onBackPressedDispatcher?.addCallback(lifecycleOwner, callback)
                onDispose { callback.remove() }
            }
        }
    ) {
        ParallaxPageHost(
            navController,
            reducedMotion,
            predictiveBackEnabled,
            swipeBackEnabled,
            swipeBackDirection,
            homeBusyFlow = homeBusyFlow,
            initialThreadId = initialThreadId,
            consumeInstantOpen = { entry ->
                val target = instantThreadTarget
                val match = target != null &&
                    entry.destination.route == Screen.Thread.route &&
                    entry.arguments?.getString("threadId") == target
                if (match) instantThreadTarget = null
                match
            },
            registerBackRequest = { requestPageBack = it },
            registerFlushPendingBack = { flushPendingBack = it },
            onPrepareBack = { entry -> threadLeaveHandlers[entry.id]?.invoke() },
            onCommitBack = { entry ->
                navController.currentBackStackEntry != entry || navController.popBackStack()
            },
            onVisibleRouteChange = { route ->
                if (route != null) visibleTopRoute.value = route
            }
        ) { entry ->
            when (entry.destination.route) {
            Screen.Home.route -> {
                BackHandler(enabled = isHomeRoute.value && currentTabIndex != 0 &&
                    boardDrawerState.currentValue == DrawerValue.Closed && !isImageViewerOpen && !isComposerOpen && !isBottomSheetOpen) {
                    currentTabIndex = 0
                }
                DisposableEffect(updateHomeBusy) {
                    onDispose { updateHomeBusy(false, false) }
                }
                val isMiuixHome = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
                val glassHome = com.mioo.dao.ui.theme.LocalGlassEffectEnabled.current
                val homeHazeState = remember { dev.chrisbanes.haze.HazeState() }
                val homeDockVisible = !isImageViewerOpen && !isComposerOpen && !isBottomSheetOpen
                val homeGlassSourceActive by remember(isMiuixHome, glassHome, homeDockVisible, visibleTopRoute) {
                    derivedStateOf {
                        shouldKeepHomeGlassSource(
                            isMiuixHome = isMiuixHome,
                            glassEnabled = glassHome,
                            homeDockVisible = homeDockVisible,
                            isHomeTopRoute = visibleTopRoute.value == Screen.Home.route
                        )
                    }
                }
                val activeHomeHaze = if (homeGlassSourceActive) homeHazeState else null
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(updateHomeBusy) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    updateHomeBusy(null, event.changes.any { it.pressed })
                                }
                            }
                        }
                        .nestedScroll(bottomBarScroll)
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .zIndex(if (isBottomSheetOpen) 2f else 0f)
                            .liquidGlassSource(homeHazeState, enabled = homeGlassSourceActive)
                            .then(
                                if (homeGlassSourceActive && android.os.Build.VERSION.SDK_INT >= 31) {
                                    // Reuse the same live frame for the screen and the dock's Haze pass.
                                    Modifier.graphicsLayer {
                                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                    }
                                } else Modifier
                            )
                    ) {
                    MainTabs(
                        currentTabIndex = currentTabIndex,
                        isHomeVisible = remember(visibleTopRoute) { { visibleTopRoute.value == Screen.Home.route } },
                        reducedMotion = reducedMotion,
                        boardHeader = boardHeaderData,
                        forumScrollToTopEvents = forumScrollToTopEvents,
                        onNavigateToThread = navigateToThread,
                        onNavigateToOfflineThread = navigateToOfflineThread,
                        onNavigateToFloor = navigateToFloor,
                        dockSinkFraction = { bottomBarSlide.value },
                        drawerState = boardDrawerState,
                        boardDrawerSlot = boardDrawerSlot,
                        onForumScrollInProgressChange = remember(updateHomeBusy) {
                            { scrolling -> updateHomeBusy(scrolling, null) }
                        },
                        onImageViewerOpenChange = { isImageViewerOpen = it },
                        onComposerOpenChange = { isComposerOpen = it },
                        onBottomSheetOpenChange = { isBottomSheetOpen = it },
                        onNavigateToSettings = {
                            flushPendingBack?.invoke()
                            navController.navigate(Screen.SettingsDetail.createRoute())
                        },
                        onNavigateToDrafts = {
                            flushPendingBack?.invoke()
                            navController.navigate(Screen.DraftBox.route)
                        },
                        onNavigateToSearch = {
                            flushPendingBack?.invoke()
                            navController.navigate(Screen.Search.route)
                        },
                        onNavigateToGuide = {
                            flushPendingBack?.invoke()
                            navController.navigate(Screen.FeatureGuide.route)
                        },
                        onOpenNetworkDiagnostics = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route != Screen.NetworkDiagnostics.route) {
                                navController.navigate(Screen.NetworkDiagnostics.route)
                            }
                        },
                        onOpenOpenSourceCredits = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route != Screen.OpenSourceCredits.route) {
                                navController.navigate(Screen.OpenSourceCredits.route)
                            }
                        }
                    )
                    }
                    // Keep the dock on the home layer so incoming destinations cover it.
                    // FloatingBottomDock stays mounted and hides via render-layer slide/fade
                    // so ImageViewer / Composer open-close never tears down & rebuilds NavigationBar.
                    FloatingBottomDock(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        visible = homeDockVisible,
                        reducedMotion = reducedMotion,
                        bottomBarSlide = { bottomBarSlide.value },
                        bottomBarItems = bottomBarItems,
                        currentTabIndex = currentTabIndex,
                        hazeState = activeHomeHaze,
                        onTabSelect = { index ->
                            flushPendingBack?.invoke()
                            val drawerClosed =
                                boardDrawerState.currentValue == DrawerValue.Closed &&
                                    boardDrawerState.targetValue == DrawerValue.Closed
                            when (resolveHomeTabTap(currentTabIndex, index, drawerClosed)) {
                                HomeTabTapAction.SwitchTab -> currentTabIndex = index
                                HomeTabTapAction.ScrollForumToTop -> {
                                    bottomBarVisibleFlow.value = true
                                    forumScrollToTopEvents.tryEmit(Unit)
                                }
                                HomeTabTapAction.Ignore -> Unit
                            }
                        }
                    )
                }
            }

            Screen.Search.route -> {
                PageBackdrop {
                    val viewModel: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        viewModel = viewModel,
                        onBackClick = { requestPageBack?.invoke() },
                        onNavigateToThread = navigateToThread
                    )
                }
            }

            Screen.SettingsDetail.route -> {
                PageBackdrop {
                    val viewModel: SettingsViewModel = hiltViewModel()
                    val legacySection = entry.arguments?.getString("section")
                    LaunchedEffect(legacySection) {
                        val targetCategory = settingsCategoryForSection(legacySection)
                        if (targetCategory != null &&
                            navController.currentBackStackEntry?.destination?.route == Screen.SettingsDetail.route
                        ) {
                            navController.navigate(
                                Screen.SettingsCategoryRoute.createRoute(
                                    targetCategory.id,
                                    defaultOptionIdForSection(legacySection.orEmpty())
                                )
                            )
                        }
                    }
                    SettingsScreen(
                        viewModel = viewModel,
                        onBackClick = {
                            requestPageBack?.invoke()
                        },
                        onOpenCategory = { categoryId, optionId ->
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.SettingsDetail.route) {
                                navController.navigate(
                                    Screen.SettingsCategoryRoute.createRoute(categoryId, optionId)
                                )
                            }
                        }
                    )
                }
            }

            Screen.SettingsCategoryRoute.route -> {
                PageBackdrop {
                    val viewModel: SettingsViewModel = hiltViewModel()
                    val category = SettingsCategory.fromId(entry.arguments?.getString("category"))
                        ?: SettingsCategory.APPEARANCE
                    SettingsCategoryScreen(
                        category = category,
                        viewModel = viewModel,
                        onBackClick = {
                            requestPageBack?.invoke()
                        },
                        onOpenNetworkDiagnostics = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.SettingsCategoryRoute.route) {
                                navController.navigate(Screen.NetworkDiagnostics.route)
                            }
                        },
                        onOpenOpenSourceCredits = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.SettingsCategoryRoute.route) {
                                navController.navigate(Screen.OpenSourceCredits.route)
                            }
                        },
                        onOpenUserSystem = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.SettingsCategoryRoute.route) {
                                navController.navigate(Screen.UserSystem.route)
                            }
                        },
                        highlightOptionId = entry.arguments?.getString("option")
                    )
                }
            }

            Screen.FeatureGuide.route -> {
                PageBackdrop {
                    FeatureGuideScreen(
                        onBackClick = {
                            requestPageBack?.invoke()
                        },
                        onNavigateToSettingsSection = { section ->
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.FeatureGuide.route) {
                                val targetCategory = settingsCategoryForSection(section)
                                if (targetCategory != null) {
                                    navController.navigate(
                                        Screen.SettingsCategoryRoute.createRoute(
                                            targetCategory.id,
                                            defaultOptionIdForSection(section.orEmpty())
                                        )
                                    )
                                } else {
                                    navController.navigate(Screen.SettingsDetail.createRoute())
                                }
                            }
                        },
                        onNavigateToNetworkDiagnostics = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.FeatureGuide.route) {
                                navController.navigate(Screen.NetworkDiagnostics.route)
                            }
                        },
                        onNavigateToDrafts = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.FeatureGuide.route) {
                                navController.navigate(Screen.DraftBox.route)
                            }
                        },
                        onNavigateToSearch = {
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.FeatureGuide.route) {
                                navController.navigate(Screen.Search.route)
                            }
                        }
                    )
                }
            }

            Screen.NetworkDiagnostics.route -> {
                PageBackdrop {
                    val viewModel: NetworkDiagnosticsViewModel = hiltViewModel(entry)
                    NetworkDiagnosticsScreen(
                        viewModel = viewModel,
                        onBackClick = {
                            requestPageBack?.invoke()
                        }
                    )
                }
            }

            Screen.OpenSourceCredits.route -> {
                PageBackdrop {
                    OpenSourceCreditsScreen(
                        onBackClick = {
                            requestPageBack?.invoke()
                        }
                    )
                }
            }

            Screen.UserSystem.route -> {
                PageBackdrop {
                    val viewModel: com.mioo.dao.ui.screens.usersystem.UserSystemViewModel = hiltViewModel(entry)
                    com.mioo.dao.ui.screens.usersystem.UserSystemScreen(
                        viewModel = viewModel,
                        onBackClick = {
                            requestPageBack?.invoke()
                        }
                    )
                }
            }

            Screen.DraftBox.route -> {
                PageBackdrop {
                    val viewModel: com.mioo.dao.ui.screens.drafts.DraftViewModel = hiltViewModel()
                    com.mioo.dao.ui.screens.drafts.DraftBoxScreen(
                        viewModel = viewModel,
                        onBackClick = {
                            requestPageBack?.invoke()
                        },
                        onUseReplyDraft = { draft ->
                            flushPendingBack?.invoke()
                            if (navController.currentBackStackEntry?.destination?.route == Screen.DraftBox.route) {
                                navController.navigate(Screen.Thread.createRoute(draft.targetId, draft.id))
                            }
                        },
                        onUsePostDraft = {
                            // 回到主界面并切到板块 tab，ForumScreen 会从总线取草稿打开发串框
                            requestPageBack?.invoke()
                            currentTabIndex = 0
                        }
                    )
                }
            }

            Screen.Thread.route -> {
                // ThreadScreen fills the page with its opaque Scaffold, including during a slide.
                val viewModel: ThreadViewModel = hiltViewModel(entry)
                val isRootExternalThread = !initialThreadId.isNullOrBlank() &&
                    navController.previousBackStackEntry == null &&
                    navController.currentBackStackEntry?.id == entry.id
                ThreadScreen(
                    viewModel = viewModel,
                    onBackClick = {
                        if (navController.previousBackStackEntry == null) {
                            hostActivity?.finish()
                        } else {
                            requestPageBack?.invoke()
                        }
                    },
                    onNavigateToThread = navigateToThread,
                    onOpenNetworkDiagnostics = {
                        flushPendingBack?.invoke()
                        if (navController.currentBackStackEntry?.destination?.route != Screen.NetworkDiagnostics.route) {
                            navController.navigate(Screen.NetworkDiagnostics.route)
                        }
                    },
                    registerSystemBack = if (isRootExternalThread) null else remember(entry.id) {
                        { handler ->
                            if (handler == null) threadLeaveHandlers.remove(entry.id)
                            else threadLeaveHandlers[entry.id] = handler
                            Unit
                        }
                    },
                    retireReadingListStage = LocalRetireReadingListStage.current
                )
            }
            }
        }
    }
}

@Composable
private fun FloatingBottomDock(
    modifier: Modifier = Modifier,
    visible: Boolean,
    reducedMotion: Boolean,
    bottomBarSlide: () -> Float,
    bottomBarItems: List<Triple<Int, androidx.compose.ui.graphics.vector.ImageVector, String>>,
    currentTabIndex: Int,
    hazeState: dev.chrisbanes.haze.HazeState? = null,
    onTabSelect: (Int) -> Unit
) {
    val density = LocalDensity.current
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val slideExtraPx = with(density) { 12.dp.roundToPx() }
    val pageBgColor = readingBackground()
    val backdropBrush = remember(pageBgColor) {
        Brush.verticalGradient(
            0.00f to pageBgColor.copy(alpha = 0f),
            0.26f to pageBgColor.copy(alpha = 0.78f),
            0.44f to pageBgColor.copy(alpha = 0.96f),
            0.56f to pageBgColor,
            1.00f to pageBgColor
        )
    }
    val overlayHide = remember { Animatable(if (visible) 0f else 1f) }
    val overlaySpec = remember { tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing) }
    LaunchedEffect(visible, reducedMotion) {
        val target = if (visible) 0f else 1f
        if (reducedMotion) {
            overlayHide.snapTo(target)
        } else {
            overlayHide.animateTo(target, overlaySpec)
        }
    }
    val dockOffscreen by remember(bottomBarSlide, overlayHide) {
        derivedStateOf { maxOf(bottomBarSlide(), overlayHide.value) >= 0.995f }
    }
    // Outer box draws into the gesture nav area so the 小白条 is immersive;
    // capsule itself stays above the system inset.
    // Translate on the render layer during motion, then park off-screen once settled.
    // Never unmount NavigationBar on overlay open/close — avoids full Material3 rebuild jank.
    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val slidePx = bottomBarHeightPx + slideExtraPx
    Box(
        modifier = modifier
            .onSizeChanged { bottomBarHeightPx = it.height }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, if (dockOffscreen) slidePx else 0)
                }
            }
            .graphicsLayer {
                val combined = maxOf(bottomBarSlide(), overlayHide.value).coerceIn(0f, 1f)
                translationY = if (dockOffscreen) 0f else slidePx * combined
                alpha = (1f - overlayHide.value).coerceIn(0f, 1f)
            }
            .fillMaxWidth()
            .then(
                if (isMiuix) {
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 10.dp)
                } else {
                    Modifier
                        .background(backdropBrush)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp)
                }
            )
    ) {
        if (isMiuix) {
            HyperLiquidGlassDock(
                items = bottomBarItems,
                currentTabIndex = currentTabIndex,
                isDark = isDark,
                reducedMotion = reducedMotion,
                hazeState = hazeState,
                blurEnabled = !dockOffscreen,
                onTabSelect = onTabSelect
            )
        } else {
            NavigationBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = DaoTheme.colors.glassNavBar.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                    .border(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
                    )
            ) {
                bottomBarItems.forEach { (index, icon, label) ->
                    NavigationBarItem(
                        icon = {
                            val displayIcon = if (currentTabIndex == index) icon else when (index) {
                                0 -> Icons.Outlined.Home
                                1 -> Icons.Outlined.BookmarkBorder
                                3 -> Icons.Outlined.Settings
                                else -> icon
                            }
                            Icon(displayIcon, contentDescription = label)
                        },
                        label = { Text(label) },
                        selected = currentTabIndex == index,
                        onClick = { onTabSelect(index) }
                    )
                }
            }
        }
    }
}

/**
 * HyperOS 4.0 Floating Liquid Glass Dock:
 * - Real-time GPU frosted backdrop refraction behind a 30dp squircle capsule
 * - Spring-driven sliding inner glass lens pill highlighting the active tab
 * - Bespoke dual-state 2.5D [HyperIcons] distinct from Material 3
 */
@Composable
private fun HyperLiquidGlassDock(
    items: List<Triple<Int, androidx.compose.ui.graphics.vector.ImageVector, String>>,
    currentTabIndex: Int,
    isDark: Boolean,
    reducedMotion: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?,
    blurEnabled: Boolean = true,
    onTabSelect: (Int) -> Unit
) {
    val dockShape = com.mioo.dao.ui.theme.MiuixCardShapes.radius30
    val lensShape = com.mioo.dao.ui.theme.MiuixCardShapes.radius24
    val colors = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
    val accent = colors.primary
    val glassEnabled = com.mioo.dao.ui.theme.LocalGlassEffectEnabled.current
    val customSurface = com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current
    val inactiveTint = if (glassEnabled) {
        if (isDark) Color(0xFFB4B4BE) else Color(0xFF5C5C66)
    } else {
        if (isDark) Color(0xFFA8A8B2) else Color(0xFF666670)
    }

    val animatedIndex by androidx.compose.animation.core.animateFloatAsState(
        targetValue = currentTabIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)).toFloat(),
        animationSpec = if (reducedMotion) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.spring(dampingRatio = 0.76f, stiffness = 420f)
        },
        label = "liquidGlassTabLens"
    )
    val lensFillBrush = remember(isDark, accent, glassEnabled, colors.tertiaryContainer, customSurface, colors.surface) {
        if (!glassEnabled) {
            if (isDark) {
                val dockDarkBase = if (customSurface == com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE) {
                    Color(0xFF222226)
                } else {
                    Color.White.copy(alpha = 0.045f).compositeOver(colors.surface)
                }
                SolidColor(accent.copy(alpha = 0.22f).compositeOver(dockDarkBase))
            } else {
                SolidColor(colors.tertiaryContainer)
            }
        } else if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.20f),
                    accent.copy(alpha = 0.22f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    accent.copy(alpha = 0.12f)
                )
            )
        }
    }
    val lensBorderBrush = remember(isDark, accent, glassEnabled) {
        if (!glassEnabled) {
            SolidColor(accent.copy(alpha = if (isDark) 0.24f else 0.14f))
        } else if (isDark) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.36f),
                0.5f to accent.copy(alpha = 0.24f),
                1f to Color.White.copy(alpha = 0.16f)
            )
        } else {
            Brush.linearGradient(
                0f to Color.White,
                0.55f to accent.copy(alpha = 0.18f),
                1f to Color.White.copy(alpha = 0.85f)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .liquidGlassSurface(
                shape = dockShape,
                hazeState = hazeState,
                isDark = isDark,
                blurRadius = 22.dp,
                shadowElevation = 14.dp,
                borderWidth = 1.dp,
                blurEnabled = blurEnabled
            )
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        var innerWidthPx by remember { mutableIntStateOf(0) }
        val count = items.size.coerceAtLeast(1)
        val slotWidthDp = with(LocalDensity.current) { (innerWidthPx.toFloat() / count).toDp() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { innerWidthPx = it.width }
        ) {
            // Sliding Liquid Glass Active Lens
            if (innerWidthPx > 0) {
                val slotWidthPx = innerWidthPx.toFloat() / count
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(slotWidthDp)
                        .graphicsLayer {
                            translationX = animatedIndex * slotWidthPx
                        }
                        .clip(lensShape)
                        .background(lensFillBrush, lensShape)
                        .border(if (glassEnabled) 0.75.dp else 0.5.dp, lensBorderBrush, lensShape)
                )
            }

            // Tab Buttons with bespoke HyperOS 4.0 2.5D HyperIcons
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { (index, _, label) ->
                    val selected = currentTabIndex == index
                    val hyperIcon = when (index) {
                        0 -> if (selected) com.mioo.dao.ui.designsystem.HyperIcons.ForumActive
                        else com.mioo.dao.ui.designsystem.HyperIcons.ForumOutline
                        1 -> if (selected) com.mioo.dao.ui.designsystem.HyperIcons.BookmarkActive
                        else com.mioo.dao.ui.designsystem.HyperIcons.BookmarkOutline
                        2 -> if (selected) com.mioo.dao.ui.designsystem.HyperIcons.HistoryActive
                        else com.mioo.dao.ui.designsystem.HyperIcons.HistoryOutline
                        else -> if (selected) com.mioo.dao.ui.designsystem.HyperIcons.MoreActive
                        else com.mioo.dao.ui.designsystem.HyperIcons.MoreOutline
                    }
                    val iconScale by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1.0f,
                        animationSpec = if (reducedMotion) {
                            androidx.compose.animation.core.snap()
                        } else {
                            androidx.compose.animation.core.spring(dampingRatio = 0.65f, stiffness = 500f)
                        },
                        label = "hyperTabScale_$index"
                    )
                    val itemColor = if (selected) colors.onTertiaryContainer else inactiveTint
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(lensShape)
                            .selectable(
                                selected = selected,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onTabSelect(index) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = hyperIcon,
                            contentDescription = null,
                            tint = itemColor,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = itemColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

val LocalPageTransitionSettled = androidx.compose.runtime.staticCompositionLocalOf<() -> Boolean> { { true } }
private val LocalRetireReadingListStage = androidx.compose.runtime.staticCompositionLocalOf<() -> Int> { { 0 } }

internal fun predictiveBackFinishDurationMs(progress: Float): Int =
    (220f * progress.coerceIn(0f, 1f)).toInt().coerceIn(65, 220)

internal fun computePredictiveLayerProgress(startProgress: Float, gestureProgress: Float): Float =
    (startProgress.coerceIn(0f, 1f) * (1f - 0.9f * gestureProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)

internal fun shouldDeferPageRetirement(
    route: String?,
    remainingActiveLayers: Int
): Boolean = route == Screen.Thread.route || remainingActiveLayers <= 1

internal fun shouldFlushFinishingBackGesture(
    hasActiveGesture: Boolean,
    activeGestureFinishing: Boolean
): Boolean = hasActiveGesture && activeGestureFinishing

internal fun shouldKeepHomeGlassSource(
    isMiuixHome: Boolean,
    glassEnabled: Boolean,
    homeDockVisible: Boolean,
    isHomeTopRoute: Boolean
): Boolean = isMiuixHome && glassEnabled && homeDockVisible && isHomeTopRoute

private class PageLayer(val entry: NavBackStackEntry, initiallyOpen: Boolean) {
    var progress by mutableFloatStateOf(if (initiallyOpen) 1f else 0f)
    var settled by mutableStateOf(initiallyOpen)
    var exitDirection by mutableIntStateOf(1)
    var coverLayer by mutableStateOf<PageLayer?>(null)
    var pendingRetirement by mutableStateOf(false)
    var readingListRetireStage by mutableIntStateOf(0)
    var committed = false
    val firstLayout = CompletableDeferred<Unit>()
    var animation: kotlinx.coroutines.Job? = null
    val swipeBackBlocker = PageSwipeBackBlocker()

    suspend fun animateTo(
        target: Float,
        spec: androidx.compose.animation.core.AnimationSpec<Float>,
        initialVelocity: Float = 0f
    ) {
        animate(progress, target, initialVelocity, spec) { value, _ -> progress = value }
        progress = target
    }
}

private class PageBackGesture(
    val layer: PageLayer,
    val predictive: Boolean
) {
    var finishing = false
    private var startProgress: Float? = null
    val hasMoved: Boolean get() = startProgress != null

    fun update(progress: Float) {
        if (!predictive || finishing || (progress <= 0f && !hasMoved)) return
        val start = startProgress ?: layer.progress.also {
            layer.animation?.cancel()
            layer.exitDirection = 1
            startProgress = it
        }
        layer.progress = computePredictiveLayerProgress(start, progress)
    }
}
private class BackGestureHolder(var active: PageBackGesture? = null)

private fun findPointerChange(
    changes: List<androidx.compose.ui.input.pointer.PointerInputChange>,
    id: androidx.compose.ui.input.pointer.PointerId
): androidx.compose.ui.input.pointer.PointerInputChange? {
    for (i in 0 until changes.size) {
        val candidate = changes[i]
        if (candidate.id == id) return candidate
    }
    return null
}

@Composable
private fun ParallaxPageHost(
    controller: NavHostController,
    reducedMotion: Boolean,
    predictiveBackEnabled: Boolean,
    swipeBackEnabled: Boolean,
    swipeBackDirection: SwipeBackDirection,
    homeBusyFlow: kotlinx.coroutines.flow.StateFlow<Boolean>,
    initialThreadId: String? = null,
    consumeInstantOpen: (NavBackStackEntry) -> Boolean = { false },
    registerBackRequest: ((() -> Unit)?) -> Unit,
    registerFlushPendingBack: ((() -> Unit)?) -> Unit,
    onPrepareBack: (NavBackStackEntry) -> Unit,
    onCommitBack: (NavBackStackEntry) -> Boolean,
    onVisibleRouteChange: (String?) -> Unit = {},
    content: @Composable (NavBackStackEntry) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val storeOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val startDestination = if (!initialThreadId.isNullOrBlank()) Screen.Thread.route else Screen.Home.route
    val graph = remember(controller, startDestination, initialThreadId) {
        controller.createGraph(startDestination = startDestination) {
            composable(Screen.Home.route) {}
            composable(Screen.Search.route) {}
            composable(
                Screen.SettingsDetail.route,
                arguments = listOf(
                    navArgument("section") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) {}
            composable(
                Screen.SettingsCategoryRoute.route,
                arguments = listOf(
                    navArgument("category") {
                        type = NavType.StringType
                    },
                    navArgument("option") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) {}
            composable(Screen.FeatureGuide.route) {}
            composable(Screen.NetworkDiagnostics.route) {}
            composable(Screen.OpenSourceCredits.route) {}
            composable(Screen.UserSystem.route) {}
            composable(Screen.DraftBox.route) {}
            composable(
                Screen.Thread.route,
                arguments = listOf(
                    navArgument("threadId") {
                        type = NavType.StringType
                        if (!initialThreadId.isNullOrBlank()) defaultValue = initialThreadId
                    },
                    navArgument("replyDraftId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                    navArgument("offline") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                    navArgument("jumpToLatest") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                    navArgument("floorId") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("floorPage") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("readThrough") { type = NavType.IntType; defaultValue = -1 }
                )
            ) {}
        }
    }
    val configuredController = remember(controller, storeOwner, graph) {
        controller.setViewModelStore(storeOwner.viewModelStore)
        controller.graph = graph
        controller
    }
    val navigator = remember(configuredController) {
        configuredController.navigatorProvider.getNavigator(ComposeNavigator::class.java)
    }
    DisposableEffect(controller, lifecycleOwner) {
        controller.setLifecycleOwner(lifecycleOwner)
        onDispose {
            controller.visibleEntries.value.forEach { navigator.onTransitionComplete(it) }
        }
    }

    val entries by navigator.backStack.collectAsState()
    val latestEntries = rememberUpdatedState(entries)
    val stateHolder = rememberSaveableStateHolder()
    val layers = remember { androidx.compose.runtime.mutableStateListOf<PageLayer>() }
    val topVisibleRoute by remember {
        derivedStateOf {
            layers.lastOrNull { !it.pendingRetirement }?.entry?.destination?.route
        }
    }
    LaunchedEffect(topVisibleRoute) {
        onVisibleRouteChange(topVisibleRoute)
    }
    val scope = rememberCoroutineScope()
    val latestReducedMotion = rememberUpdatedState(reducedMotion)
    val latestPredictiveBack = rememberUpdatedState(predictiveBackEnabled)
    val latestSwipeBackEnabled = rememberUpdatedState(swipeBackEnabled)
    val latestSwipeBackDirection = rememberUpdatedState(swipeBackDirection)
    val latestCommitBack = rememberUpdatedState(onCommitBack)
    val latestPrepareBack = rememberUpdatedState(onPrepareBack)
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val gestureHolder = remember { BackGestureHolder() }
    val backOwner = LocalOnBackPressedDispatcherOwner.current

    fun finishTransitions() {
        controller.visibleEntries.value.forEach { navigator.onTransitionComplete(it) }
    }

    fun syncCoverLayers() {
        for (i in layers.indices) {
            var nextActive: PageLayer? = null
            for (j in i + 1 until layers.size) {
                if (!layers[j].pendingRetirement) {
                    nextActive = layers[j]
                    break
                }
            }
            layers[i].coverLayer = nextActive
        }
    }

    fun commitRetiredLayer(layer: PageLayer): Boolean {
        if (layer.committed) return true
        if (controller.currentBackStackEntry?.id != layer.entry.id) {
            layers.remove(layer)
            syncCoverLayers()
            if (gestureHolder.active?.layer === layer) gestureHolder.active = null
            return true
        }
        latestPrepareBack.value(layer.entry)
        val ok = latestCommitBack.value(layer.entry)
        if (ok) {
            layer.committed = true
            layers.remove(layer)
            syncCoverLayers()
            if (gestureHolder.active?.layer === layer) gestureHolder.active = null
        }
        return ok
    }

    fun flushPendingRetirements() {
        val active = gestureHolder.active
        if (active != null && shouldFlushFinishingBackGesture(true, active.finishing)) {
            active.layer.animation?.cancel()
            commitRetiredLayer(active.layer)
        }
        val pending = layers.filter { it.pendingRetirement }.asReversed()
        if (pending.isEmpty()) return
        for (layer in pending) {
            layer.animation?.cancel()
            commitRetiredLayer(layer)
        }
    }

    LaunchedEffect(entries) {
        val activeIds = entries.map { it.id }.toSet()
        entries.forEachIndexed { index, entry ->
            if (layers.none { it.entry.id == entry.id }) {
                val instant = index == 0 || reducedMotion || consumeInstantOpen(entry)
                val layer = PageLayer(entry, initiallyOpen = instant)
                layers.add(layer)
                if (!instant) {
                    layer.animation = scope.launch {
                        layer.firstLayout.await()
                        withFrameNanos { }
                        layer.animateTo(1f, tween(380, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)))
                        layer.settled = true
                        finishTransitions()
                    }
                }
            }
        }
        val removed = layers.filter { it.entry.id !in activeIds }
        for (layer in removed) {
            layer.animation?.cancel()
            layers.remove(layer)
        }
        syncCoverLayers()
        gestureHolder.active?.takeIf { it.layer in removed }?.let {
            gestureHolder.active = null
        }
        if (layers.none { it.animation?.isActive == true }) finishTransitions()
    }

    fun activeSwipeableLayer(): PageLayer? {
        if (!latestSwipeBackEnabled.value || gestureHolder.active != null) return null
        var count = 0
        var top: PageLayer? = null
        for (i in 0 until layers.size) {
            val layer = layers[i]
            if (!layer.pendingRetirement) {
                count++
                top = layer
            }
        }
        if (count < 2 || top == null || top.swipeBackBlocker.isBlocked) return null
        return top
    }

    fun beginBack(predictive: Boolean, exitDirection: Int = 1): PageBackGesture? {
        flushPendingRetirements()
        if (gestureHolder.active != null) return null
        var activeCount = 0
        var topLayer: PageLayer? = null
        for (i in 0 until layers.size) {
            val candidate = layers[i]
            if (!candidate.pendingRetirement) {
                activeCount++
                topLayer = candidate
            }
        }
        if (activeCount < 2 || topLayer == null) return null
        if (!predictive) {
            topLayer.animation?.cancel()
            topLayer.exitDirection = if (exitDirection < 0) -1 else 1
        }
        return PageBackGesture(
            layer = topLayer,
            predictive = predictive && !latestReducedMotion.value
        ).also { gestureHolder.active = it }
    }

    fun cancelBack(active: PageBackGesture) {
        if (active.finishing) return
        if (gestureHolder.active === active) gestureHolder.active = null
        if (!active.hasMoved) {
            active.layer.exitDirection = 1
            return
        }
        active.layer.animation = scope.launch {
            if (latestReducedMotion.value) {
                active.layer.progress = 1f
            } else {
                active.layer.animateTo(
                    1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f)
                )
            }
            active.layer.exitDirection = 1
            active.layer.settled = true
            finishTransitions()
        }
    }

    fun finishBack(active: PageBackGesture) {
        if (active.finishing) return
        active.finishing = true
        active.layer.animation?.cancel()
        active.layer.animation = scope.launch {
            if (active.predictive) {
                val duration = if (latestReducedMotion.value) 0
                else predictiveBackFinishDurationMs(active.layer.progress)
                active.layer.animateTo(
                    0f,
                    tween(duration, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f))
                )
            } else {
                active.layer.animateTo(0f, tween(if (latestReducedMotion.value) 0 else 340, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)))
            }
            // Reveal the destination immediately. Give the next touch time to
            // arrive before releasing the off-screen composition.
            active.layer.pendingRetirement = true
            syncCoverLayers()
            if (gestureHolder.active === active) gestureHolder.active = null
            val remainingActiveLayers = layers.count { !it.pendingRetirement }
            if (active.layer.entry.destination.route == Screen.Thread.route) {
                com.mioo.dao.ui.components.awaitContinuousIdle(homeBusyFlow, 180L)
                latestPrepareBack.value(active.layer.entry)
                // The user can start another drag between any two disposal frames.
                // Keep the hidden page pending until those frames can run on idle.
                for (stage in 1..4) {
                    if (homeBusyFlow.value) {
                        com.mioo.dao.ui.components.awaitContinuousIdle(homeBusyFlow, 180L)
                    }
                    active.layer.readingListRetireStage = stage
                    withFrameNanos { }
                }
                withFrameNanos { }
                if (homeBusyFlow.value) {
                    com.mioo.dao.ui.components.awaitContinuousIdle(homeBusyFlow, 180L)
                }
            } else if (shouldDeferPageRetirement(active.layer.entry.destination.route, remainingActiveLayers)) {
                kotlinx.coroutines.withTimeoutOrNull(4000L) {
                    com.mioo.dao.ui.components.awaitContinuousIdle(homeBusyFlow, 180L)
                }
            } else {
                withFrameNanos { }
            }
            if (!commitRetiredLayer(active.layer)) {
                active.layer.readingListRetireStage = 0
                active.layer.pendingRetirement = false
                active.layer.exitDirection = 1
                syncCoverLayers()
                active.layer.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
                finishTransitions()
            }
            if (gestureHolder.active === active) gestureHolder.active = null
        }
    }

    val hasSwipeableStack by remember {
        derivedStateOf { layers.count { !it.pendingRetirement } > 1 }
    }
    val latestBeginBack = rememberUpdatedState<(Boolean) -> PageBackGesture?> { beginBack(it, 1) }
    val latestCommitSwipeBack = rememberUpdatedState<(Int) -> Unit> { exitSign ->
        beginBack(false, exitSign)?.let { finishBack(it) }
    }
    val latestCancelBack = rememberUpdatedState<(PageBackGesture) -> Unit> { cancelBack(it) }
    val latestFinishBack = rememberUpdatedState<(PageBackGesture) -> Unit> { finishBack(it) }
    val latestActiveSwipeableLayer = rememberUpdatedState<() -> PageLayer?> { activeSwipeableLayer() }
    val latestFlushPending = rememberUpdatedState { flushPendingRetirements() }
    val callback = remember(controller, scope) {
        object : OnBackPressedCallback(false) {
            override fun handleOnBackStarted(backEvent: BackEventCompat) {
                if (latestPredictiveBack.value) latestBeginBack.value(true)?.update(backEvent.progress)
            }

            override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                val active = gestureHolder.active ?: return
                if (active.predictive && !active.finishing) active.update(backEvent.progress)
            }

            override fun handleOnBackCancelled() {
                val active = gestureHolder.active ?: return
                latestCancelBack.value(active)
            }

            override fun handleOnBackPressed() {
                val existing = gestureHolder.active
                val active = if (existing == null || shouldFlushFinishingBackGesture(true, existing.finishing)) {
                    latestBeginBack.value(false)
                } else {
                    existing
                } ?: return
                latestFinishBack.value(active)
            }
        }
    }
    // Register without lifecycleOwner so ON_STOP -> ON_START does not re-add this host
    // callback above child NavBackStackEntry BackHandlers (e.g. ImageViewer).
    DisposableEffect(backOwner, callback) {
        backOwner?.onBackPressedDispatcher?.addCallback(callback)
        onDispose { callback.remove() }
    }
    LaunchedEffect(hasSwipeableStack, callback) {
        callback.isEnabled = hasSwipeableStack
    }
    val requestBack = remember {
        { latestBeginBack.value(false)?.let { latestFinishBack.value(it) }; Unit }
    }
    val flushBack = remember { { latestFlushPending.value() } }
    DisposableEffect(registerBackRequest, requestBack) {
        registerBackRequest(requestBack)
        onDispose { registerBackRequest(null) }
    }
    DisposableEffect(registerFlushPendingBack, flushBack) {
        registerFlushPendingBack(flushBack)
        onDispose { registerFlushPendingBack(null) }
    }

    val leftEdgeShadowBrush = remember {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f)))
    }
    val rightEdgeShadowBrush = remember {
        Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent))
    }

    val swipeBackModifier = if (swipeBackEnabled && hasSwipeableStack) {
        Modifier.pointerInput(controller, scope) {
            val intent = PageSwipeBackIntent()
            val velocityTracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val candidateLayer = latestActiveSwipeableLayer.value() ?: return@awaitEachGesture
                val edgeOnly = candidateLayer.swipeBackBlocker.edgeOnlyTokens.isNotEmpty()
                val direction = if (edgeOnly) {
                    edgeBackDirection(down.position.x, size.width.toFloat(), 24.dp.toPx(), latestSwipeBackDirection.value)
                        ?: return@awaitEachGesture
                } else latestSwipeBackDirection.value
                // Only on a reserved reader edge, claim before HorizontalPager takes the drag.
                val pass = if (edgeOnly) PointerEventPass.Initial else PointerEventPass.Main
                intent.reset(if (edgeOnly) viewConfiguration.touchSlop * 0.8f else viewConfiguration.touchSlop, direction)
                velocityTracker.resetTracking()
                velocityTracker.addPosition(down.uptimeMillis, down.position)
                var claimed = false
                var exitSign = 1
                val downX = down.position.x
                var lastX = downX
                var releasedNormally = false
                while (true) {
                    if (!claimed) {
                        val event = awaitPointerEvent(pass)
                        if (event.changes.size != 1) break
                        val change = findPointerChange(event.changes, down.id) ?: break
                        if (change.isConsumed ||
                            candidateLayer.pendingRetirement ||
                            candidateLayer.swipeBackBlocker.isBlocked ||
                            gestureHolder.active != null
                        ) {
                            break
                        }
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        lastX = change.position.x
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        when (val result = intent.add(dx, dy)) {
                            PageSwipeBackIntent.Result.WAIT -> {
                                if (!change.pressed) break
                            }
                            PageSwipeBackIntent.Result.REJECT -> break
                            PageSwipeBackIntent.Result.CLAIM_RIGHT,
                            PageSwipeBackIntent.Result.CLAIM_LEFT -> {
                                if (latestActiveSwipeableLayer.value() !== candidateLayer) break
                                exitSign = if (result == PageSwipeBackIntent.Result.CLAIM_LEFT) -1 else 1
                                claimed = true
                                change.consume()
                                if (!change.pressed) {
                                    releasedNormally = true
                                    break
                                }
                            }
                        }
                    } else {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = findPointerChange(event.changes, down.id) ?: break
                        val wasConsumedExternally = change.isConsumed
                        if (!change.pressed) {
                            if (!wasConsumedExternally) {
                                lastX = change.position.x
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                                releasedNormally = true
                            }
                            break
                        }
                        if (event.changes.size != 1 || wasConsumedExternally) {
                            change.consume()
                            break
                        }
                        change.consume()
                        lastX = change.position.x
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                    }
                }
                if (claimed && releasedNormally) {
                    val netDistancePx = ((lastX - downX) * exitSign).coerceAtLeast(0f)
                    val signedVelocity = velocityTracker.calculateVelocity().x * exitSign
                    if (shouldCommitSwipeBack(netDistancePx, size.width.toFloat(), signedVelocity, density) &&
                        latestActiveSwipeableLayer.value() === candidateLayer &&
                        gestureHolder.active == null
                    ) {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        latestCommitSwipeBack.value(exitSign)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    // Keep the gap fill for moving layers. A settled Home or Thread already
    // paints the full viewport. Read this in draw, not on every composition.
    val needsGapFill = remember {
        derivedStateOf {
            val top = layers.lastOrNull { !it.pendingRetirement }
            val route = top?.entry?.destination?.route
            top == null || top.progress < 1f ||
                (route != Screen.Home.route && route != Screen.Thread.route)
        }
    }
    val gapColor = readingBackground()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(androidx.compose.ui.graphics.RectangleShape)
            .drawWithContent {
                if (needsGapFill.value || gapColor.alpha < 1f) drawRect(gapColor)
                drawContent()
            }
            .then(swipeBackModifier),
        contentAlignment = Alignment.TopStart
    ) {
        layers.forEachIndexed { index, layer ->
            key(layer.entry.id) {
                val isSettled = remember(layer) { { layer.settled } }
                val retireReadingListStage = remember(layer) { { layer.readingListRetireStage } }
                Box(Modifier.fillMaxSize().zIndex(index.toFloat()).onSizeChanged {
                    if (it.width > 0 && it.height > 0) layer.firstLayout.complete(Unit)
                }.graphicsLayer {
                    val currentProgress = if (layer.pendingRetirement) 0f else layer.progress.coerceIn(0f, 1f)
                    val coverLayer = layer.coverLayer
                    val coverProgress = coverLayer?.progress?.coerceIn(0f, 1f) ?: 0f
                    val coverExitDir = coverLayer?.exitDirection ?: 1
                    translationY = 0f
                    scaleX = 1f
                    scaleY = 1f
                    shape = androidx.compose.ui.graphics.RectangleShape
                    clip = false
                    translationX = kotlin.math.round(
                        size.width * ((1f - currentProgress) * layer.exitDirection - 0.25f * coverProgress * coverExitDir)
                    )
                    // Keep Home's display list cached behind opaque layers instead of dropping drawContent().
                    alpha = if (coverProgress >= 0.999f || layer.pendingRetirement || (index > 0 && currentProgress <= 0.001f)) 0f else 1f
                }.pointerInput(Unit) {
                    // This modifier must be inside the translated layer so its hit area
                    // follows the page instead of covering the revealed destination.
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalPageTransitionSettled provides isSettled,
                        LocalRetireReadingListStage provides retireReadingListStage,
                        LocalPageSwipeBackBlocker provides layer.swipeBackBlocker
                    ) {
                        layer.entry.LocalOwnersProvider(stateHolder) { content(layer.entry) }
                    }
                    Box(Modifier.matchParentSize().graphicsLayer {
                        val c = layer.coverLayer?.progress?.coerceIn(0f, 1f) ?: 0f
                        alpha = if (c > 0.001f && c < 0.999f) 0.12f * c else 0f
                    }.background(Color.Black))
                    if (index > 0) {
                        Box(
                            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(12.dp).graphicsLayer {
                                translationX = -size.width
                                val p = if (layer.pendingRetirement) 0f else layer.progress.coerceIn(0f, 1f)
                                alpha = if (layer.exitDirection >= 0 && p > 0.001f && p < 0.999f) 1f else 0f
                            }.background(leftEdgeShadowBrush)
                        )
                        Box(
                            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(12.dp).graphicsLayer {
                                translationX = size.width
                                val p = if (layer.pendingRetirement) 0f else layer.progress.coerceIn(0f, 1f)
                                alpha = if (layer.exitDirection < 0 && p > 0.001f && p < 0.999f) 1f else 0f
                            }.background(rightEdgeShadowBrush)
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun SyncCustomHeaderStatusBar(
    visibleTopRoute: () -> String?,
    currentTabIndex: Int,
    drawerState: androidx.compose.material3.DrawerState,
    isOverlayOpen: Boolean,
    headerData: com.mioo.dao.ui.components.CustomHeaderData
) {
    val view = androidx.compose.ui.platform.LocalView.current
    val context = LocalContext.current
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isDrawerClosed by remember(drawerState) {
        derivedStateOf {
            drawerState.currentValue == DrawerValue.Closed &&
                drawerState.targetValue == DrawerValue.Closed
        }
    }
    val route = visibleTopRoute()
    val isHome = route == Screen.Home.route
    val isThread = route == Screen.Thread.route
    val hasHeader = headerData.enabled
    val density = LocalDensity.current
    val screenWidthPx = with(density) { androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val statusBarHeightPx = WindowInsets.statusBars.getTop(density).toFloat()
    val estimatedBarHeightPx = statusBarHeightPx + with(density) { 64.dp.toPx() }
    val applyToThread = headerData.settings.applyToThread
    val useLightStatusBarIcons = headerData.useLightStatusBarIcons(
        containerWidthPx = screenWidthPx,
        containerHeightPx = estimatedBarHeightPx,
        statusBarHeightPx = statusBarHeightPx
    )
    val customHeaderVisible = hasHeader && when {
        isHome -> currentTabIndex == 0 && isDrawerClosed
        isThread -> applyToThread
        else -> false
    }
    val effectiveLightStatusBars = com.mioo.dao.ui.components.resolveEffectiveLightStatusBars(
        darkTheme = darkTheme,
        isHomeRoute = isHome,
        isThreadRoute = isThread,
        currentTabIndex = currentTabIndex,
        isDrawerClosed = isDrawerClosed,
        isOverlayOpen = false,
        hasCustomHeaderImage = hasHeader,
        applyHeaderToThread = applyToThread,
        useLightStatusBarIcons = useLightStatusBarIcons
    )
    val overrideValue: Boolean? = if (customHeaderVisible) effectiveLightStatusBars else null
    val lastApplied = remember { arrayOfNulls<Boolean>(2) }

    DisposableEffect(view, context, overrideValue, effectiveLightStatusBars, isOverlayOpen) {
        com.mioo.dao.ui.theme.activeLightStatusBarsOverride = overrideValue
        // Only write to WindowInsetsController when custom header is active or when clearing a
        // previously applied custom-header polarity override (avoids redundant IPC on overlay close).
        val hadOverride = lastApplied[0] != null
        val changed = overrideValue != lastApplied[0] || effectiveLightStatusBars != lastApplied[1]
        val shouldSyncWindow = (overrideValue != null || hadOverride) && changed
        if (shouldSyncWindow && !isOverlayOpen && !com.mioo.dao.ui.theme.isActivitySystemBarsOverridden) {
            val window = context.findActivity()?.window
            if (window != null) {
                androidx.core.view.WindowCompat.getInsetsController(window, view)
                    .isAppearanceLightStatusBars = effectiveLightStatusBars
                lastApplied[0] = overrideValue
                lastApplied[1] = effectiveLightStatusBars
            }
        }
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            com.mioo.dao.ui.theme.activeLightStatusBarsOverride = null
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainTabs(
    currentTabIndex: Int,
    isHomeVisible: () -> Boolean = { true },
    reducedMotion: Boolean,
    boardHeader: com.mioo.dao.ui.components.CustomHeaderData,
    forumScrollToTopEvents: kotlinx.coroutines.flow.SharedFlow<Unit>,
    onNavigateToThread: (String) -> Unit,
    onNavigateToOfflineThread: (String) -> Unit,
    onNavigateToFloor: (FloorDestination) -> Unit,
    dockSinkFraction: () -> Float = { 0f },
    drawerState: androidx.compose.material3.DrawerState,
    boardDrawerSlot: BoardDrawerSlot,
    onForumScrollInProgressChange: (Boolean) -> Unit = {},
    onImageViewerOpenChange: (Boolean) -> Unit = {},
    onComposerOpenChange: (Boolean) -> Unit = {},
    onBottomSheetOpenChange: (Boolean) -> Unit = {},
    onNavigateToSettings: () -> Unit,
    onNavigateToDrafts: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onOpenNetworkDiagnostics: () -> Unit,
    onOpenOpenSourceCredits: () -> Unit
) {
    val tabState = rememberSaveableStateHolder()
    val slidePx = with(LocalDensity.current) { 20.dp.roundToPx() }
    var mountedTabs by remember { mutableStateOf(setOf(currentTabIndex)) }
    var activeTab by remember { mutableIntStateOf(currentTabIndex) }
    var outgoingTab by remember { mutableStateOf<Int?>(null) }
    var transitionDirection by remember { mutableIntStateOf(1) }
    val enterProgress = remember { Animatable(1f) }
    val exitAlpha = remember { Animatable(0f) }

    val boardHeaderState = rememberUpdatedState(boardHeader)
    val activeTabState = rememberUpdatedState(activeTab)
    val isHomeVisibleState = rememberUpdatedState(isHomeVisible)
    val outgoingTabState = rememberUpdatedState(outgoingTab)
    val reducedMotionState = rememberUpdatedState(reducedMotion)

    // Keep modifier instances stable across tab switches so ForumScreen never recomposes
    // or detaches hardware layers mid-transition.
    val boardHeaderMod = remember(slidePx) {
        Modifier.graphicsLayer {
            val splitEnter = activeTabState.value == 0 &&
                outgoingTabState.value != null &&
                boardHeaderState.value.enabled &&
                !reducedMotionState.value
            translationX = if (splitEnter) -slidePx * (1f - enterProgress.value) else 0f
        }
    }
    val boardBodyMod = remember(slidePx) {
        Modifier.graphicsLayer {
            val splitEnter = activeTabState.value == 0 &&
                outgoingTabState.value != null &&
                boardHeaderState.value.enabled &&
                !reducedMotionState.value
            if (splitEnter) {
                val p = enterProgress.value
                alpha = p
                translationX = -slidePx * (1f - p)
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            } else {
                alpha = 1f
                translationX = 0f
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
            }
        }
    }

    LaunchedEffect(currentTabIndex, reducedMotion) {
        if (currentTabIndex !in mountedTabs) {
            mountedTabs = mountedTabs + currentTabIndex
        }
        if (currentTabIndex == activeTab) return@LaunchedEffect
        transitionDirection = if (currentTabIndex >= activeTab) 1 else -1
        if (reducedMotion) {
            outgoingTab = null
            activeTab = currentTabIndex
            enterProgress.snapTo(1f)
            exitAlpha.snapTo(0f)
        } else {
            outgoingTab = activeTab
            activeTab = currentTabIndex
            enterProgress.snapTo(0f)
            exitAlpha.snapTo(1f)
            val enterEasing = if (activeTab == 0 && boardHeader.enabled) {
                androidx.compose.animation.core.LinearOutSlowInEasing
            } else {
                FastOutSlowInEasing
            }
            kotlinx.coroutines.coroutineScope {
                launch { enterProgress.animateTo(1f, tween(160, easing = enterEasing)) }
                launch { exitAlpha.animateTo(0f, tween(70, easing = LinearEasing)) }
            }
            outgoingTab = null
        }
    }

    Box(Modifier.fillMaxSize().background(readingBackground())) {
        for (page in 0..3) {
            if (page !in mountedTabs) continue
            key(page) {
                val isActive = page == activeTab
                val isOutgoing = page == outgoingTab && outgoingTab != activeTab
                val isVisible = isActive || isOutgoing
                val isTransitioning = outgoingTab != null
                val splitBoardEnter = isActive && isTransitioning && page == 0 && boardHeader.enabled && !reducedMotion
                val isPageActive = remember(page) {
                    { activeTabState.value == page && (page == 1 || page == 3 || isHomeVisibleState.value()) }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(
                            when {
                                isActive -> 2f
                                isOutgoing -> 1f
                                else -> -1f
                            }
                        )
                        .drawWithContent {
                            if (isVisible) drawContent()
                        }
                        .pointerInput(isVisible) {
                            if (!isVisible) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                            .changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                        .graphicsLayer {
                            when {
                                isOutgoing -> {
                                    alpha = exitAlpha.value
                                    translationX = 0f
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                }
                                isActive && isTransitioning && !splitBoardEnter -> {
                                    val p = enterProgress.value
                                    alpha = p
                                    translationX = transitionDirection * slidePx * (1f - p)
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                }
                                isActive -> {
                                    alpha = 1f
                                    translationX = 0f
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                                }
                                else -> {
                                    alpha = 0f
                                    translationX = 0f
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Auto
                                }
                            }
                        }
                ) {
                    TabPageContent(
                        page = page,
                        tabState = tabState,
                        forumScrollToTopEvents = forumScrollToTopEvents,
                        onNavigateToThread = onNavigateToThread,
                        onNavigateToOfflineThread = onNavigateToOfflineThread,
                        onNavigateToFloor = onNavigateToFloor,
                        dockSinkFraction = dockSinkFraction,
                        drawerState = drawerState,
                        boardDrawerSlot = boardDrawerSlot,
                        onImageViewerOpenChange = onImageViewerOpenChange,
                        onComposerOpenChange = onComposerOpenChange,
                        onBottomSheetOpenChange = onBottomSheetOpenChange,
                        reducedMotion = reducedMotion,
                        boardHeader = boardHeader,
                        boardHeaderMod = boardHeaderMod,
                        boardBodyMod = boardBodyMod,
                        isPageActive = isPageActive,
                        onForumScrollInProgressChange = onForumScrollInProgressChange,
                        onNavigateToSettings = onNavigateToSettings,
                        onNavigateToDrafts = onNavigateToDrafts,
                        onNavigateToSearch = onNavigateToSearch,
                        onNavigateToGuide = onNavigateToGuide,
                        onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                        onOpenOpenSourceCredits = onOpenOpenSourceCredits
                    )
                }
            }
        }
    }
}

@Composable
private fun TabPageContent(
    page: Int,
    tabState: androidx.compose.runtime.saveable.SaveableStateHolder,
    forumScrollToTopEvents: kotlinx.coroutines.flow.SharedFlow<Unit>,
    onNavigateToThread: (String) -> Unit,
    onNavigateToOfflineThread: (String) -> Unit,
    onNavigateToFloor: (FloorDestination) -> Unit,
    dockSinkFraction: () -> Float,
    drawerState: androidx.compose.material3.DrawerState,
    boardDrawerSlot: BoardDrawerSlot,
    onImageViewerOpenChange: (Boolean) -> Unit,
    onComposerOpenChange: (Boolean) -> Unit,
    onBottomSheetOpenChange: (Boolean) -> Unit,
    reducedMotion: Boolean,
    boardHeader: com.mioo.dao.ui.components.CustomHeaderData,
    boardHeaderMod: Modifier,
    boardBodyMod: Modifier,
    isPageActive: () -> Boolean,
    onForumScrollInProgressChange: (Boolean) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToDrafts: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onOpenNetworkDiagnostics: () -> Unit,
    onOpenOpenSourceCredits: () -> Unit
) {
    tabState.SaveableStateProvider(page) {
        when (page) {
            0 -> {
                val viewModel: ForumViewModel = hiltViewModel()
                ForumScreen(
                    viewModel = viewModel,
                    isPageActive = isPageActive,
                    onNavigateToThread = onNavigateToThread,
                    dockSinkFraction = dockSinkFraction,
                    drawerState = drawerState,
                    boardDrawerSlot = boardDrawerSlot,
                    scrollToTopEvents = forumScrollToTopEvents,
                    onScrollInProgressChange = onForumScrollInProgressChange,
                    onImageViewerOpenChange = onImageViewerOpenChange,
                    onComposerOpenChange = onComposerOpenChange,
                    onBottomSheetOpenChange = onBottomSheetOpenChange,
                    onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                    headerData = boardHeader,
                    headerModifier = boardHeaderMod,
                    bodyModifier = boardBodyMod
                )
            }
            1 -> PageBackdrop {
                val viewModel: FeedViewModel = hiltViewModel()
                FeedScreen(
                    viewModel = viewModel,
                    onOpenFloor = { saved ->
                        saved.postId.toLongOrNull()?.let { id ->
                            onNavigateToFloor(FloorDestination(saved.threadId, id, if (saved.poOnly) 0 else saved.page))
                        }
                    },
                    onOpenUpdate = { row ->
                        onNavigateToFloor(FloorDestination(row.threadId, row.lastReadPostId, row.lastReadPage, row.readCount))
                    },
                    onNavigateToThread = onNavigateToThread,
                    onNavigateToOfflineThread = onNavigateToOfflineThread,
                    onImageViewerOpenChange = onImageViewerOpenChange,
                    isActiveTab = isPageActive
                )
            }
            2 -> PageBackdrop {
                HistoryScreen(
                    onNavigateToThread = onNavigateToThread,
                    onImageViewerOpenChange = onImageViewerOpenChange,
                    isActiveTab = isPageActive,
                    reducedMotion = reducedMotion
                )
            }
            else -> PageBackdrop {
                val viewModel: SettingsViewModel = hiltViewModel()
                MoreScreen(
                    viewModel = viewModel,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToDrafts = onNavigateToDrafts,
                    onNavigateToSearch = onNavigateToSearch,
                    onNavigateToGuide = onNavigateToGuide,
                    onOpenOpenSourceCredits = onOpenOpenSourceCredits
                )
            }
        }
    }
}
