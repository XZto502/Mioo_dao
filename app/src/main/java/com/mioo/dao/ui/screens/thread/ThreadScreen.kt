package com.mioo.dao.ui.screens.thread

import androidx.compose.ui.draw.drawWithContent
import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.repository.FloorDestination
import com.mioo.dao.ui.components.FloorBookmarkDialog
import com.mioo.dao.ui.components.DoodlePadSheet
import com.mioo.dao.ui.components.NetworkErrorScene
import com.mioo.dao.ui.components.NetworkErrorStateCard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.rememberPressScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import androidx.compose.foundation.lazy.layout.NestedPrefetchScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.Image
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.Intent
import android.os.Build
import android.view.View
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.mioo.dao.data.model.CreatorReplyStyle
import com.mioo.dao.data.model.ThreadTopBarSubtitleMode
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.designsystem.DaoConfirmDialog
import com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog
import com.mioo.dao.ui.designsystem.DaoSuperDialogHost
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.designsystem.LocalLiquidGlassHazeState
import com.mioo.dao.ui.designsystem.liquidGlassSurface
import com.mioo.dao.ui.designsystem.miuixLiquidPopupBorder
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.ArrowBack
import top.yukonga.miuix.kmp.icon.icons.Check
import top.yukonga.miuix.kmp.icon.icons.ImmersionMore
import top.yukonga.miuix.kmp.icon.icons.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import com.mioo.dao.ui.components.CookieSelector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.mioo.dao.ui.components.FreeCopyDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import kotlinx.coroutines.flow.onEach
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingComposerColor
import com.mioo.dao.ui.theme.readingTopBarColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.hilt.navigation.compose.hiltViewModel
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.XdWebSearch
import com.mioo.dao.ui.components.HtmlParseCache
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.PrefetchListImages
import com.mioo.dao.ui.components.rememberInitialListViewport
import com.mioo.dao.ui.components.ReplyDisplayItem
import com.mioo.dao.ui.components.StablePostList
import com.mioo.dao.ui.components.ReplyCard
import com.mioo.dao.ui.components.ThreadCard
import com.mioo.dao.ui.components.ImageViewer
import com.mioo.dao.ui.components.RefPopup
import com.mioo.dao.ui.components.ViewerImage
import com.mioo.dao.ui.components.IslandImage
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.ui.screens.settings.SettingsViewModel
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.components.LocalDicePreset
import com.mioo.dao.ui.components.InlineCopyBanner
import com.mioo.dao.ui.components.InlineCopyClipboardExitEffect
import com.mioo.dao.ui.components.LocalInlineFreeCopy
import com.mioo.dao.ui.components.OptionalSelectionContainer
import com.mioo.dao.utils.DiceRulePreset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalViewConfiguration
import com.mioo.dao.ui.components.catchRunningFling
import com.mioo.dao.ui.components.rememberResponsiveListConfiguration
import com.mioo.dao.ui.components.rememberResponsiveListFling
import androidx.compose.runtime.CompositionLocalProvider
import com.mioo.dao.ui.screens.offline.OfflineQuietButton
import com.mioo.dao.ui.screens.offline.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, kotlinx.coroutines.FlowPreview::class)
@Composable
fun ThreadScreen(
    viewModel: ThreadViewModel,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onBackClick: () -> Unit,
    onNavigateToThread: (String) -> Unit = {},
    onNavigateToFloor: (FloorDestination) -> Unit = {},
    onOpenNetworkDiagnostics: () -> Unit = {},
    modifier: Modifier = Modifier,
    registerSystemBack: (((() -> Unit)?) -> Unit)? = null,
    retireReadingListStage: () -> Int = { 0 }
) {
    // List-only slice — bookmark / download / ref-popup use separate collectors below
    val listUi by viewModel.listUiState.collectAsState()
    // Slice only cookies + blocked — ignore theme/font/preload churn
    val threadSettings by settingsViewModel.threadScreenSettings.collectAsState()
    val topBarSubtitleMode by settingsViewModel.threadTopBarSubtitleMode.collectAsState()
    // Replace the list state only when a complete jump/resume window is ready.
    // Its very first measure starts at the saved floor and pixel offset; incremental
    // pagination retains the state and stable item keys.
    val prefetchStrategy = remember(viewModel.threadId, listUi.contentRevision) {
        com.mioo.dao.ui.components.ListPrefetchStrategy(aheadCount = 2)
    }
    val listState = key(viewModel.threadId, listUi.contentRevision) {
        rememberSaveable(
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
            // pendingScrollIndex: 0=OP, 1..=replies; later pages omit the OP row.
            val seeded = (listUi.pendingScrollIndex ?: 0).coerceAtLeast(0)
            val lazyIndex = readingLazyIndex(seeded, listUi.startPage <= 1)
            LazyListState(
                firstVisibleItemIndex = lazyIndex,
                firstVisibleItemScrollOffset = listUi.pendingScrollOffset,
                prefetchStrategy = prefetchStrategy
            )
        }
    }
    DisposableEffect(viewModel, listState) {
        viewModel.registerPrependAnchorProvider { ids, hasMain ->
            if (listState.canScrollBackward) null else resolvePrependReadingAnchor(
                listState.layoutInfo.visibleItemsInfo.map { it.key.toString() to it.offset },
                ids, viewModel.threadId, hasMain
            )
        }
        onDispose { viewModel.registerPrependAnchorProvider(null) }
    }
    val resolveQuotePost = remember(viewModel) { viewModel::quotePostState }
    // Must re-read startPage when it changes (e.g. prepend earlier pages after resume).
    val listStartPage = listUi.startPage
    val totalPages = viewModel.totalPages
    // Kept for progress save & isolated top-bar hosts — do NOT read .value in ThreadScreen scope.
    val currentScrollPage = remember(listState, listStartPage, totalPages) {
        derivedStateOf {
            viewModel.readingPageForIndex(listState.firstVisibleItemIndex, listStartPage <= 1)
                .coerceIn(1, totalPages.coerceAtLeast(1))
        }
    }
    var activeImageUrl by remember { mutableStateOf<String?>(null) }
    var referenceImageOpen by remember { mutableStateOf(false) }
    var novelReaderOpen by rememberSaveable { mutableStateOf(false) }
    var novelInitialPostId by remember { mutableStateOf<String?>(null) }
    var novelCurrentAnchorPostId by remember(viewModel.threadId) { mutableStateOf<String?>(null) }
    var showBookmarkMenu by remember { mutableStateOf(false) }
    var freeCopyText by remember { mutableStateOf<String?>(null) }
    var freeCopyId by remember { mutableStateOf("") }
    var inlineCopyActive by remember { mutableStateOf(false) }
    var inlineCopyInRefPopup by remember { mutableStateOf(false) }
    var actionDialogReply by remember { mutableStateOf<ReplyDisplayItem?>(null) }
    var actionDialogRefPost by remember { mutableStateOf<PostData?>(null) }
    // 串内举报：目标楼层 id（该楼自身），null = 对话框关闭
    var sharePostId by remember { mutableStateOf<String?>(null) }
    var shareExtraPost by remember { mutableStateOf<PostData?>(null) }
    var reportTargetNo by remember { mutableStateOf<String?>(null) }
    // 提交状态放屏幕层：失败留在对话框时可再次点发送重试
    var isReportSubmitting by remember { mutableStateOf(false) }
    var showPageJumpDialog by remember { mutableStateOf(false) }
    var showJumpBubble by remember { mutableStateOf(false) }
    var isSearchMode by remember { mutableStateOf(false) }
    // Local text field value — do not write listUi on every keystroke
    var searchFieldText by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val dicePreset = DiceRulePreset.NEUTRAL_DEFAULT
    val context = LocalContext.current
    var editingFloor by remember { mutableStateOf<FloorBookmarkEntity?>(null) }
    fun showFloorMessage(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun bookmarkFloor(post: PostData) {
        viewModel.bookmarkFloor(post) { bookmark, created ->
            if (bookmark == null) showFloorMessage("收藏失败，请重试")
            else {
                if (created) showFloorMessage("已收藏这一楼，可添加备注")
                editingFloor = bookmark
            }
        }
    }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val emptyLambda = remember { {} }
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val quoteLinkColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
    // Keep the opening frame light while the detail page enters.
    val reducedMotion = isReducedMotionEnabled()
    val pageTransitionSettled = com.mioo.dao.ui.navigation.LocalPageTransitionSettled.current
    var allowHeavyList by remember { mutableStateOf(reducedMotion || pageTransitionSettled()) }
    LaunchedEffect(reducedMotion, pageTransitionSettled) {
        if (allowHeavyList) return@LaunchedEffect
        if (!reducedMotion) {
            snapshotFlow { pageTransitionSettled() }.first { it }
            androidx.compose.runtime.withFrameNanos { }
        }
        allowHeavyList = true
    }
    val initialViewport = rememberInitialListViewport(
        hasContent = allowHeavyList && listUi.thread != null,
        resetKey = listUi.contentRevision,
        steps = 5,
        deferFirstRow = true
    )
    val readingListReady = allowHeavyList && initialViewport.ready
    var userMovedDuringRestore by remember(viewModel, listUi.contentRevision) { mutableStateOf(false) }
    var hasRevealedCurrentContent by remember(viewModel.threadId, listUi.contentRevision) {
        mutableStateOf(false)
    }
    val canRevealCurrentContent = shouldRevealReadingList(
        readingListReady = readingListReady,
        hasRevealedCurrentContent = false,
        pendingScrollIndex = listUi.pendingScrollIndex,
        userMovedDuringRestore = userMovedDuringRestore
    )
    LaunchedEffect(canRevealCurrentContent) {
        if (canRevealCurrentContent) {
            hasRevealedCurrentContent = true
        }
    }
    val readingListVisible = shouldRevealReadingList(
        readingListReady = readingListReady,
        hasRevealedCurrentContent = hasRevealedCurrentContent,
        pendingScrollIndex = listUi.pendingScrollIndex,
        userMovedDuringRestore = userMovedDuringRestore
    )
    var topActionsReady by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion) {
        if (topActionsReady) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        topActionsReady = true
    }
    val lastVisibleProgress = remember(viewModel, listUi.contentRevision) {
        LastVisibleReadingPosition()
    }
    var leavingThread by remember(viewModel) { mutableStateOf(false) }
    fun recordLastVisible() {
        val layout = listState.layoutInfo
        val last = layout.visibleItemsInfo.lastOrNull {
            it.key is Long && it.key != 9999999L &&
                it.offset + minOf(it.size / 2, 100) <= layout.viewportEndOffset - layout.afterContentPadding
        }
        viewModel.recordVisibleFloor(last?.key)
    }
    fun saveVisibleProgress() {
        if (leavingThread) return
        if (novelReaderOpen) {
            viewModel.saveReadingProgressFromReader(novelCurrentAnchorPostId)
            return
        }
        val state = viewModel.listUiState.value
        if (!readingListReady || state.isReplacing || state.pendingScrollIndex != null) return
        recordLastVisible()
        val anchor = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == listState.firstVisibleItemIndex }
        val position = lastVisibleProgress.resolve(anchor?.key, listState.firstVisibleItemScrollOffset)
            ?: return
        viewModel.saveReadingProgress(position.second, position.first)
    }
    val saveProgressNow by rememberUpdatedState(newValue = { saveVisibleProgress() })
    val prepareToLeave = {
        if (!leavingThread) {
            viewModel.flushReplyDraft()
            saveVisibleProgress()
            // Freeze the exit anchor: an ongoing fling can otherwise overwrite
            // it during the navigation transition after the user pressed Back.
            leavingThread = true
        }
    }
    val leaveThread = { prepareToLeave(); onBackClick() }
    val currentLeaveThread by rememberUpdatedState(prepareToLeave)
    DisposableEffect(registerSystemBack) {
        registerSystemBack?.invoke { currentLeaveThread() }
        onDispose { registerSystemBack?.invoke(null) }
    }
    BackHandler(enabled = registerSystemBack == null) { leaveThread() }
    var originWasReader by rememberSaveable { mutableStateOf(false) }
    var originWasSearch by rememberSaveable { mutableStateOf(false) }
    var readerOrigin by rememberSaveable { mutableStateOf<String?>(null) }
    fun returnToOrigin() {
        viewModel.returnFromFloor()
        isSearchMode = originWasSearch
        searchFieldText = viewModel.listUiState.value.searchQuery
        if (originWasReader) {
            novelInitialPostId = readerOrigin
            novelCurrentAnchorPostId = readerOrigin
            novelReaderOpen = true
        }
    }
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = listUi.hasOrigin)
    BackHandler(enabled = listUi.hasOrigin) { returnToOrigin() }
    LaunchedEffect(listUi.highlightPostId, readingListVisible, listUi.isReplacing, listUi.pendingScrollIndex) {
        val highlight = listUi.highlightPostId ?: return@LaunchedEffect
        if (readingListVisible && !listUi.isReplacing && listUi.pendingScrollIndex == null) {
            delay(1900)
            viewModel.clearHighlight(highlight)
        }
    }
    fun closeThreadSearch() {
        isSearchMode = false
        searchFieldText = ""
        viewModel.updateSearchQuery("")
    }
    val creatorModeState = rememberUpdatedState(threadSettings.enableCreatorMode)
    val creatorReplyStyleState = rememberUpdatedState(threadSettings.creatorReplyStyle)
    val novelReaderOpenState = rememberUpdatedState(novelReaderOpen)
    val replyBarAutoHideState = rememberUpdatedState(threadSettings.replyBarAutoHide)
    val isLastPageState = rememberUpdatedState(listUi.isLastPage)
    // A short last page (or an empty page) cannot move at all. Observe the user's
    // drag before consumption, rather than requiring a changed list position.
    var creatorButtonVisible by remember(viewModel) { mutableStateOf(true) }
    val bottomBarVisibleFlow = remember(viewModel) { MutableStateFlow(true) }
    val creatorScrollDensity = androidx.compose.ui.platform.LocalDensity.current
    val hideCreatorDistance = with(creatorScrollDensity) { 36.dp.toPx() }
    val showCreatorDistance = with(creatorScrollDensity) { 16.dp.toPx() }
    val tailClearanceGapPx = with(creatorScrollDensity) { 8.dp.roundToPx() }
    val creatorTracker = remember(viewModel, hideCreatorDistance, showCreatorDistance) {
        CreatorButtonScrollTracker(hideCreatorDistance, showCreatorDistance)
    }
    val bottomBarTracker = remember(viewModel, hideCreatorDistance, showCreatorDistance) {
        CreatorButtonScrollTracker(hideCreatorDistance, showCreatorDistance)
    }
    val currentView = LocalView.current
    val replyBarHeightRef = remember(viewModel) { intArrayOf(0) }
    val adjustingForReplyBar = remember(viewModel) { booleanArrayOf(false) }
    val restoreBottomBar = remember(bottomBarTracker, bottomBarVisibleFlow) {
        {
            bottomBarTracker.reset()
            bottomBarVisibleFlow.value = true
        }
    }
    suspend fun ensureTailClearanceAboveReplyBar() {
        val layoutInfo = listState.layoutInfo
        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull() ?: return
        val overlap = computeTailClearanceScrollPx(
            lastVisibleIndex = lastVisible.index,
            totalItemsCount = layoutInfo.totalItemsCount,
            lastItemBottomPx = lastVisible.offset + lastVisible.size,
            viewportEndOffsetPx = layoutInfo.viewportEndOffset,
            replyBarHeightPx = replyBarHeightRef[0],
            clearanceGapPx = tailClearanceGapPx,
            isLastPage = listUi.isLastPage,
            canScrollForward = listState.canScrollForward
        )
        if (overlap > 1f) {
            adjustingForReplyBar[0] = true
            try {
                listState.animateScrollBy(
                    value = overlap,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 440,
                        easing = FastOutSlowInEasing
                    )
                )
            } finally {
                adjustingForReplyBar[0] = false
            }
        }
    }
    val creatorSinkState = animateFloatAsState(
        targetValue = if (creatorButtonVisible) 0f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 340),
        label = "写作按钮"
    )
    LaunchedEffect(listState, creatorButtonVisible, creatorTracker, threadSettings.enableCreatorMode) {
        if (threadSettings.enableCreatorMode && !creatorButtonVisible) {
            snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
                if (!scrolling) {
                    delay(1500)
                    creatorTracker.reset()
                    creatorButtonVisible = true
                }
            }
        }
    }
    LaunchedEffect(threadSettings.replyBarAutoHide, threadSettings.enableCreatorMode) {
        if (!threadSettings.replyBarAutoHide || threadSettings.enableCreatorMode) {
            restoreBottomBar()
        }
    }
    LaunchedEffect(
        listState,
        listUi.isLastPage,
        listUi.isLoading,
        threadSettings.enableCreatorMode,
        threadSettings.replyBarAutoHide
    ) {
        if (threadSettings.enableCreatorMode || !threadSettings.replyBarAutoHide) return@LaunchedEffect
        if (!listUi.isLastPage || listUi.isLoading) return@LaunchedEffect
        snapshotFlow {
            val isScrolling = listState.isScrollInProgress
            val canForward = listState.canScrollForward
            val tailVisible = !isScrolling &&
                (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.key == "thread_tail")
            Triple(canForward, isScrolling, tailVisible)
        }.distinctUntilChanged().collectLatest { (canScrollForward, isScrolling, tailVisible) ->
            if (listUi.isLastPage && !listUi.isLoading) {
                if (!canScrollForward) {
                    restoreBottomBar()
                } else if (!isScrolling && tailVisible && !bottomBarVisibleFlow.value) {
                    delay(120)
                    if (!bottomBarVisibleFlow.value) {
                        restoreBottomBar()
                        ensureTailClearanceAboveReplyBar()
                    }
                }
            }
        }
    }
    LaunchedEffect(
        listState,
        bottomBarVisibleFlow,
        threadSettings.enableCreatorMode,
        threadSettings.replyBarAutoHide
    ) {
        if (threadSettings.enableCreatorMode || !threadSettings.replyBarAutoHide) return@LaunchedEffect
        bottomBarVisibleFlow.collectLatest { visible ->
            if (!visible) {
                snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
                    if (!scrolling) {
                        delay(2200)
                        if (!bottomBarVisibleFlow.value) {
                            restoreBottomBar()
                            ensureTailClearanceAboveReplyBar()
                        }
                    }
                }
            }
        }
    }
    val expectedItemCountState = rememberUpdatedState(
        listUi.displayItems.size + (if (listUi.startPage <= 1) 1 else 0)
    )
    fun isCurrentlyInTailZone(): Boolean {
        if (!isLastPageState.value) return false
        if (!listState.canScrollForward) return true
        val expected = expectedItemCountState.value
        if (expected > 0 && listState.firstVisibleItemIndex + 12 < expected) return false
        val tailVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.key == "thread_tail"
        return isInReplyBarTailZone(
            isLastPage = true,
            canScrollForward = true,
            tailItemVisible = tailVisible
        )
    }
    val imeVisibleRef = remember(viewModel) { booleanArrayOf(false) }
    val highSpeedFlingSkipPx = with(creatorScrollDensity) { 28.dp.toPx() }
    val lastBarToggleMsRef = remember(viewModel) { longArrayOf(0L) }
    val replyEditor = remember(viewModel) { ReplyEditorState() }
    val edgePaging = remember(listState, viewModel, listUi.contentRevision, creatorTracker, bottomBarTracker, replyEditor, highSpeedFlingSkipPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y != 0f) {
                    if (creatorModeState.value) {
                        creatorButtonVisible = creatorTracker.onDrag(
                            deltaY = available.y,
                            currentVisible = creatorButtonVisible,
                            atTop = !listState.canScrollBackward,
                            atBottom = !listState.canScrollForward
                        )
                    } else if (replyBarAutoHideState.value && !adjustingForReplyBar[0]) {
                        val scrollable = listState.canScrollBackward || listState.canScrollForward
                        if (scrollable && !replyEditor.isToolPanelOpen.value && !imeVisibleRef[0]) {
                            val nextVisible = bottomBarTracker.onDrag(
                                deltaY = available.y,
                                currentVisible = bottomBarVisibleFlow.value,
                                atTop = !listState.canScrollBackward,
                                atBottom = isCurrentlyInTailZone()
                            )
                            if (nextVisible != bottomBarVisibleFlow.value) {
                                bottomBarVisibleFlow.value = nextVisible
                                lastBarToggleMsRef[0] = android.os.SystemClock.uptimeMillis()
                            }
                        }
                    }
                    val state = viewModel.listUiState.value
                    if (state.pendingScrollIndex != null && !state.isReplacing && state.thread != null) {
                        userMovedDuringRestore = true
                    }
                }
                val state = viewModel.listUiState.value
                if (shouldLoadPreviousAtEdge(
                        available.y, source == NestedScrollSource.Drag,
                        listState.canScrollBackward, state.startPage,
                        state.isLoading, state.pendingScrollIndex != null
                    )) {
                    saveProgressNow()
                    viewModel.allowPreviousLoad()
                    viewModel.loadPreviousPage()
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!creatorModeState.value && replyBarAutoHideState.value &&
                    !adjustingForReplyBar[0] && source == NestedScrollSource.Fling
                ) {
                    val scrollable = listState.canScrollBackward || listState.canScrollForward
                    if (scrollable && !replyEditor.isToolPanelOpen.value && !imeVisibleRef[0]) {
                        if (available.y > 0f && consumed.y == 0f) {
                            restoreBottomBar()
                        } else if (consumed.y != 0f && kotlin.math.abs(consumed.y) <= highSpeedFlingSkipPx) {
                            val nextVisible = bottomBarTracker.onDrag(
                                deltaY = consumed.y,
                                currentVisible = bottomBarVisibleFlow.value,
                                atTop = !listState.canScrollBackward,
                                atBottom = isCurrentlyInTailZone()
                            )
                            if (nextVisible != bottomBarVisibleFlow.value) {
                                val nowMs = android.os.SystemClock.uptimeMillis()
                                if (nowMs - lastBarToggleMsRef[0] >= 260L) {
                                    bottomBarVisibleFlow.value = nextVisible
                                    lastBarToggleMsRef[0] = nowMs
                                }
                            }
                        }
                    }
                }
                return Offset.Zero
            }
        }
    }
    // 像素偏移也参与保存；加载与恢复期间不采集临时占位位置。
    // 仅在滚动停止后读取一次可视位置，避免短滑/长滑每一帧都分配 Triple 并重启 debounce。
    LaunchedEffect(listState, novelReaderOpen, listUi.isReplacing, listUi.pendingScrollIndex, readingListReady) {
        if (novelReaderOpen || !readingListReady || listUi.isReplacing || listUi.pendingScrollIndex != null) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) return@collectLatest
            val index = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            val key = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key
            lastVisibleProgress.record(key, offset)
            delay(600)
            if (!leavingThread && !novelReaderOpen) {
                recordLastVisible()
                viewModel.saveReadingProgress(offset, key)
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(viewModel, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushReplyDraft()
                saveProgressNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            saveProgressNow()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 等实际布局就绪再恢复，不能在入场动画仍隐藏列表时把目标钳制成第 0 项。
    LaunchedEffect(listUi.pendingScrollIndex, listUi.displayItems.size, listUi.isLoading, listUi.isReplacing,
        listState, readingListReady, userMovedDuringRestore) {
        val index = listUi.pendingScrollIndex ?: return@LaunchedEffect
        if (listUi.thread == null || !readingListReady) return@LaunchedEffect
        if (userMovedDuringRestore) {
            viewModel.consumePendingScrollIndex()
            return@LaunchedEffect
        }
        val hasMain = listUi.startPage <= 1
        val count = listUi.displayItems.size + if (hasMain) 1 else 0
        if (count > 0) {
            val target = readingLazyIndex(index, hasMain).coerceIn(0, count - 1) +
                if (listUi.isLoading && listUi.pagingDirection < 0) 1 else 0
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > target }
            // An ongoing edge drag/fling must not reject the anchor restoration or
            // carry its accumulated motion into the freshly prepended page.
            listState.stopScroll(MutatePriority.PreventUserInput)
            listState.scrollToItem(target, listUi.pendingScrollOffset)
            // A saved floor near the end of this API page may need the following
            // page to fill the viewport. Do not save the bottom-clamped position
            // over the original anchor before that context has been loaded.
            if (!listUi.isLastPage && listUi.nextPageError == null &&
                (listState.firstVisibleItemIndex < target ||
                    (listState.firstVisibleItemIndex == target &&
                        listState.firstVisibleItemScrollOffset < listUi.pendingScrollOffset))) {
                if (!listUi.isLoading && !listUi.isReplacing) {
                    viewModel.loadNextPage()
                }
                return@LaunchedEffect
            }
        }
        viewModel.consumePendingScrollIndex()
    }

    // HTML prewarm: key on content signature, not the list instance (avoids restart on
    // every StateFlow emission that rebuilds an equal list). Head first, then bulk.
    // darkTheme 必须与 HtmlContent 消费端一致，否则暗色下缓存 key 永远不命中，预热全白做
    val prewarmDarkTheme = sharedStyles?.darkTheme ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val threadPrewarmSig = remember(
        listUi.displayItems.size,
        listUi.displayItems.firstOrNull()?.id,
        listUi.displayItems.lastOrNull()?.id,
        listUi.mainPostData?.content,
        prewarmDarkTheme
    ) {
        "${listUi.displayItems.size}:${listUi.displayItems.firstOrNull()?.id}:" +
            "${listUi.displayItems.lastOrNull()?.id}:${listUi.mainPostData?.content?.length ?: 0}"
    }
    val prewarmDicePreset = if (threadSettings.diceBadgesEnabled) dicePreset else null
    androidx.compose.runtime.SideEffect {
        com.mioo.dao.ui.components.HtmlPrewarmBridge.updateThreadDicePreset(prewarmDicePreset)
    }
    val inlineQuotesEnabledForPrewarm = threadSettings.quoteAutoDisplayEnabled
    LaunchedEffect(threadPrewarmSig, quoteLinkColor, prewarmDarkTheme, prewarmDicePreset, inlineQuotesEnabledForPrewarm, novelReaderOpen) {
        if (novelReaderOpen || listUi.displayItems.isEmpty()) return@LaunchedEffect
        val anchor = (listUi.pendingScrollIndex ?: listState.firstVisibleItemIndex)
            .coerceIn(0, listUi.displayItems.size)
        val start = (anchor - 4).coerceAtLeast(0)
        val end = (anchor + 24).coerceAtMost(listUi.displayItems.size)
        val window = listUi.displayItems.subList(start, end)
        val headCount = minOf(10, window.size)
        val headWindow = window.subList(0, headCount)
        val headQuotes = viewModel.resolvedQuoteSnapshot(headWindow, inlineQuotesEnabledForPrewarm)
        val mainBody = listUi.mainPostData?.content
        withContext(Dispatchers.Default) {
            if (!mainBody.isNullOrBlank()) {
                HtmlParseCache.prewarm(listOf(mainBody), quoteLinkColor, prewarmDarkTheme, prewarmDicePreset)
            }
            prewarmThreadWindow(
                window = headWindow,
                resolvedQuotesPerItem = headQuotes,
                inlineQuotesEnabled = inlineQuotesEnabledForPrewarm,
                quoteLinkColor = quoteLinkColor,
                darkTheme = prewarmDarkTheme,
                dicePreset = prewarmDicePreset
            )
        }
        if (window.size > headCount) {
            delay(250)
            val tailWindow = window.subList(headCount, window.size)
            val tailQuotes = viewModel.resolvedQuoteSnapshot(tailWindow, inlineQuotesEnabledForPrewarm)
            withContext(Dispatchers.Default) {
                prewarmThreadWindow(
                    window = tailWindow,
                    resolvedQuotesPerItem = tailQuotes,
                    inlineQuotesEnabled = inlineQuotesEnabledForPrewarm,
                    quoteLinkColor = quoteLinkColor,
                    darkTheme = prewarmDarkTheme,
                    dicePreset = prewarmDicePreset
                )
            }
        }
    }

    // Settled-scroll near-viewport warm only (no mid-fling restart)
    LaunchedEffect(
        listState,
        listUi.displayItems,
        quoteLinkColor,
        prewarmDarkTheme,
        prewarmDicePreset,
        inlineQuotesEnabledForPrewarm,
        novelReaderOpen
    ) {
        if (novelReaderOpen || listUi.displayItems.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            if (listState.isScrollInProgress) null else listState.firstVisibleItemIndex
        }
            .distinctUntilChanged()
            .collectLatest { focus ->
                if (focus == null) return@collectLatest
                val start = (focus - 6).coerceIn(0, listUi.displayItems.size)
                val end = (focus + 24).coerceAtMost(listUi.displayItems.size)
                if (start >= end) return@collectLatest
                val window = listUi.displayItems.subList(start, end)
                val resolvedQuotesPerItem = viewModel.resolvedQuoteSnapshot(window, inlineQuotesEnabledForPrewarm)
                withContext(Dispatchers.Default) {
                    prewarmThreadWindow(
                        window = window,
                        resolvedQuotesPerItem = resolvedQuotesPerItem,
                        inlineQuotesEnabled = inlineQuotesEnabledForPrewarm,
                        quoteLinkColor = quoteLinkColor,
                        darkTheme = prewarmDarkTheme,
                        dicePreset = prewarmDicePreset
                    )
                }
            }
    }

    LaunchedEffect(threadSettings.blockedThreads) {
        if (threadSettings.blockedThreads.contains(viewModel.threadId)) {
            Toast.makeText(context, "该串已被屏蔽", Toast.LENGTH_SHORT).show()
            onBackClick()
        }
    }

    // Debounce filter into VM — keystrokes only recompose the top bar TextField
    LaunchedEffect(searchFieldText, isSearchMode) {
        if (!isSearchMode) return@LaunchedEffect
        delay(220)
        viewModel.updateSearchQuery(searchFieldText)
    }

    val replySheetState = rememberSaveable(viewModel.threadId) {
        mutableStateOf(
            if (viewModel.requestedReplyDraftId != null) ThreadReplySheet.FULLSCREEN
            else ThreadReplySheet.NONE
        )
    }
    val openFullscreenEditor = remember(viewModel, replySheetState) {
        {
            viewModel.beginReplyEditing()
            replySheetState.value = ThreadReplySheet.FULLSCREEN
        }
    }
    val openCreatorReply = remember(viewModel, replySheetState, creatorReplyStyleState) {
        {
            viewModel.beginReplyEditing()
            replySheetState.value = if (creatorReplyStyleState.value == CreatorReplyStyle.COMPACT_BAR) {
                ThreadReplySheet.COMPACT
            } else {
                ThreadReplySheet.FULLSCREEN
            }
        }
    }
    val openNovelReply = remember(viewModel, replySheetState, creatorModeState, creatorReplyStyleState) {
        {
            viewModel.beginReplyEditing()
            replySheetState.value = if (
                creatorModeState.value && creatorReplyStyleState.value == CreatorReplyStyle.FULLSCREEN
            ) {
                ThreadReplySheet.FULLSCREEN
            } else {
                ThreadReplySheet.COMPACT
            }
        }
    }
    LaunchedEffect(threadSettings.enableCreatorMode, novelReaderOpen) {
        if (!shouldAllowCompactReplyOverlay(threadSettings.enableCreatorMode, novelReaderOpen) &&
            replySheetState.value == ThreadReplySheet.COMPACT
        ) {
            replySheetState.value = ThreadReplySheet.NONE
        }
    }
    LaunchedEffect(replyEditor.isToolPanelOpen.value) {
        if (replyEditor.isToolPanelOpen.value) {
            restoreBottomBar()
        }
    }
    LaunchedEffect(viewModel, replySheetState, creatorTracker, restoreBottomBar) {
        snapshotFlow { replySheetState.value }.distinctUntilChanged().collect { sheet ->
            if (sheet != ThreadReplySheet.NONE) {
                viewModel.beginReplyEditing()
            } else {
                creatorTracker.reset()
                creatorButtonVisible = true
                restoreBottomBar()
            }
        }
    }
    val selectedReplyCookie = viewModel.threadCookieIndex.collectAsState().value
        ?.takeIf { it in threadSettings.cookiesList.indices } ?: threadSettings.selectedCookieIndex
    var checkingTail by remember(viewModel) { mutableStateOf(false) }
    var tailMessage by remember(viewModel) { mutableStateOf<String?>(null) }
    LaunchedEffect(tailMessage) {
        if (tailMessage != null) {
            delay(1200)
            tailMessage = null
        }
    }

    val isMiuixThread = LocalUiStyle.current == UiStyle.MIUIX
    val isDarkThread = MaterialTheme.colorScheme.background.luminance() < 0.5f

    ThreadSearchBackHandler(
        isSearchMode = isSearchMode,
        hasModalOverlay = activeImageUrl != null ||
            referenceImageOpen ||
            novelReaderOpen ||
            freeCopyText != null ||
            inlineCopyActive ||
            inlineCopyInRefPopup ||
            actionDialogReply != null ||
            actionDialogRefPost != null ||
            sharePostId != null ||
            reportTargetNo != null ||
            showPageJumpDialog ||
            showBookmarkMenu ||
            showOverflowMenu ||
            showJumpBubble,
        replySheetState = replySheetState,
        replyEditor = replyEditor,
        viewModel = viewModel,
        onCloseSearch = { closeThreadSearch() }
    )

    // The full-size Scaffold below paints readingBackground even while replies are loading.
    Box(Modifier.fillMaxSize()) {
    ImeVisibilityTracker { imeVisibleRef[0] = it }
    val clipboard = LocalClipboardManager.current
    val onRequestQuoteId = remember(
        viewModel,
        context,
        creatorModeState,
        novelReaderOpenState,
        openCreatorReply,
        openNovelReply,
        restoreBottomBar
    ) {
        { postId: String ->
            viewModel.setQuotedPost(postId)
            when {
                novelReaderOpenState.value -> openNovelReply()
                creatorModeState.value -> openCreatorReply()
                else -> restoreBottomBar()
            }
            Toast.makeText(context, "已引用 No.$postId", Toast.LENGTH_SHORT).show()
        }
    }
    val onNumberQuoteWithHaptics = remember(onRequestQuoteId, haptics) {
        { postId: String ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onRequestQuoteId(postId)
        }
    }
    val onCopyPostNumber = remember(clipboard, context, haptics) {
        { postId: String ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val copiedNo = "No.$postId"
            com.mioo.dao.MainActivity.markInternalClipboardCopy(copiedNo)
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(copiedNo))
            Toast.makeText(context, "串号已复制", Toast.LENGTH_SHORT).show()
        }
    }
    val enterInlineCopy = remember(context) {
        { inRefPopup: Boolean ->
            inlineCopyInRefPopup = inRefPopup
            inlineCopyActive = true
            Toast.makeText(context, "自由复制已开启，返回手势退出", Toast.LENGTH_SHORT).show()
        }
    }
    CompositionLocalProvider(LocalLiquidGlassHazeState provides null) {
    Scaffold(
        topBar = {
            com.mioo.dao.ui.components.CustomHeaderBar(thread = true) { rawHeaderStyle ->
            val isMiuixTopBar = LocalUiStyle.current == UiStyle.MIUIX
            val useMiuixHeaderPills = isMiuixTopBar && rawHeaderStyle.enabled
            val headerHaze = LocalLiquidGlassHazeState.current
            val headerStyle = if (useMiuixHeaderPills) {
                com.mioo.dao.ui.components.resolveHeaderBarStyle(
                    enabled = false,
                    luminanceMap = null,
                    colorScheme = MaterialTheme.colorScheme,
                    containerWidthPx = 0f,
                    containerHeightPx = 0f,
                    statusBarHeightPx = 0f
                )
            } else {
                rawHeaderStyle
            }
            val navIconButtonColors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                contentColor = headerStyle.navigationContentColor,
                disabledContentColor = headerStyle.navigationDisabledColor
            )
            val closeActionColors = headerStyle.trailingActionAt(0)
            val searchActionColors = headerStyle.trailingActionAt(if (totalPages > 1) 4 else 3)
            val defaultBarBg = if (isMiuixTopBar) {
                MiuixTheme.colorScheme.background
            } else {
                MaterialTheme.colorScheme.surface.copy(
                    alpha = if (com.mioo.dao.ui.theme.LocalGlassEffectEnabled.current) 0.98f else 1f
                )
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        val titleWrapper = if (useMiuixHeaderPills) {
                            Modifier
                                .padding(horizontal = 4.dp)
                                .liquidGlassSurface(
                                    shape = MiuixCardShapes.radius16,
                                    hazeState = headerHaze,
                                    isDark = isDarkThread,
                                    blurRadius = 18.dp,
                                    shadowElevation = 6.dp,
                                    borderWidth = 0.85.dp
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        } else {
                            Modifier
                        }
                        AnimatedContent(
                            targetState = isSearchMode,
                            transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                            label = "threadTopBarTitle"
                        ) { searchActive ->
                            if (searchActive) {
                                androidx.compose.material3.TextField(
                                    value = searchFieldText,
                                    onValueChange = { query ->
                                        searchFieldText = query
                                    },
                                    placeholder = {
                                        Text(
                                            "搜索文本或ID...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = headerStyle.subtitleContentColor
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().then(titleWrapper),
                                    singleLine = true,
                                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                                        focusedTextColor = headerStyle.titleContentColor,
                                        unfocusedTextColor = headerStyle.titleContentColor,
                                        cursorColor = headerStyle.titleContentColor,
                                        focusedPlaceholderColor = headerStyle.subtitleContentColor,
                                        unfocusedPlaceholderColor = headerStyle.subtitleContentColor,
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        disabledContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = headerStyle.titleContentColor)
                                )
                            } else {
                                // 上下双行：副标题按设置显示所属板块或当前页数，不再与主标题争抢横向宽度
                                Column(
                                    modifier = titleWrapper,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    val baseTitleStyle = readingTextStyle(16.5f, 22f, FontWeight.SemiBold)
                                    val titleStyle = remember(baseTitleStyle) {
                                        baseTitleStyle.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        )
                                    }
                                    Text(
                                        text = listUi.thread?.title.effectiveTitle() ?: "详情",
                                        style = titleStyle,
                                        color = headerStyle.titleContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    when (topBarSubtitleMode) {
                                        ThreadTopBarSubtitleMode.FORUM_NAME -> {
                                            ThreadForumSubtitle(
                                                fid = listUi.thread?.fidStr,
                                                resolveForumName = viewModel::resolveForumName,
                                                subtitleColor = headerStyle.subtitleContentColor
                                            )
                                        }
                                        ThreadTopBarSubtitleMode.PAGE_NUMBER -> {
                                            if (totalPages > 1) {
                                                ThreadPageSubtitle(
                                                    currentScrollPage = currentScrollPage,
                                                    totalPages = totalPages,
                                                    reducedMotion = reducedMotion,
                                                    subtitleColor = headerStyle.subtitleContentColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        com.mioo.dao.ui.components.HeaderActionRow {
                            val backIcon = if (isMiuixTopBar) MiuixIcons.ArrowBack else Icons.Default.ArrowBack
                            val onBackTap: () -> Unit = if (isSearchMode) {
                                { closeThreadSearch() }
                            } else if (listUi.hasOrigin) {
                                { returnToOrigin() }
                            } else {
                                leaveThread
                            }
                            if (useMiuixHeaderPills) {
                                Box(
                                    modifier = Modifier
                                        .padding(start = 10.dp)
                                        .size(38.dp)
                                        .liquidGlassSurface(
                                            shape = CircleShape,
                                            hazeState = headerHaze,
                                            isDark = isDarkThread,
                                            blurRadius = 18.dp,
                                            shadowElevation = 6.dp,
                                            borderWidth = 0.85.dp
                                        )
                                        .clickable(onClick = onBackTap),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        backIcon,
                                        contentDescription = "返回",
                                        modifier = Modifier.size(20.dp),
                                        tint = headerStyle.navigationContentColor
                                    )
                                }
                            } else {
                                IconButton(onClick = onBackTap, colors = navIconButtonColors) {
                                    Icon(
                                        backIcon,
                                        contentDescription = "返回",
                                        modifier = if (isMiuixTopBar) Modifier.size(22.dp) else Modifier
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        val actionPillModifier = if (useMiuixHeaderPills) {
                            Modifier
                                .padding(end = 8.dp)
                                .height(38.dp)
                                .liquidGlassSurface(
                                    shape = CircleShape,
                                    hazeState = headerHaze,
                                    isDark = isDarkThread,
                                    blurRadius = 18.dp,
                                    shadowElevation = 6.dp,
                                    borderWidth = 0.85.dp
                                )
                                .padding(horizontal = 2.dp)
                        } else {
                            Modifier
                        }
                        com.mioo.dao.ui.components.HeaderActionRow(modifier = actionPillModifier) {
                            AnimatedContent(
                                targetState = isSearchMode,
                                transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                                label = "threadTopBarActions"
                            ) { searchActive ->
                                if (searchActive) {
                                    AnimatedVisibility(
                                        visible = searchFieldText.isNotEmpty(),
                                        enter = MiooMotion.softEnter(reducedMotion),
                                        exit = MiooMotion.softExit(reducedMotion)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                searchFieldText = ""
                                                viewModel.updateSearchQuery("")
                                            },
                                            colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                                                contentColor = closeActionColors.contentColor,
                                                disabledContentColor = closeActionColors.disabledContentColor
                                            )
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "清除搜索")
                                        }
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                isSearchMode = true
                                                searchFieldText = listUi.searchQuery
                                            },
                                            modifier = Modifier.size(if (useMiuixHeaderPills) 36.dp else 40.dp),
                                            colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                                                contentColor = searchActionColors.contentColor,
                                                disabledContentColor = searchActionColors.disabledContentColor
                                            )
                                        ) {
                                            Icon(
                                                imageVector = if (isMiuixTopBar) HyperIcons.Search else Icons.Default.Search,
                                                contentDescription = "串内搜索",
                                                modifier = if (isMiuixTopBar) Modifier.size(21.dp) else Modifier
                                            )
                                        }
                                        if (topActionsReady) {
                                            if (totalPages > 1) {
                                                ThreadPageJumpButtonHost(
                                                    totalPages = totalPages,
                                                    currentScrollPage = currentScrollPage,
                                                    expanded = showJumpBubble,
                                                    onExpandedChange = { showJumpBubble = it },
                                                    onJumpToPage = { viewModel.jumpToPage(it) },
                                                    onOpenInputDialog = {
                                                        showJumpBubble = false
                                                        showPageJumpDialog = true
                                                    },
                                                    actionColors = headerStyle.trailingActionAt(3)
                                                )
                                            }
                                            // Chrome (Po filter / bookmark / folders / download) collected inside — not listUi
                                            ThreadChromeActions(
                                                viewModel = viewModel,
                                                isLoading = listUi.isLoading,
                                                onTogglePoOnly = {
                                                    saveVisibleProgress()
                                                    viewModel.togglePoOnly { message ->
                                                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onRefresh = {
                                                    saveVisibleProgress()
                                                    viewModel.refreshThread { message ->
                                                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                onOpenNovelReader = {
                                                    val visibleKey = listState.layoutInfo.visibleItemsInfo
                                                        .firstOrNull { it.index == listState.firstVisibleItemIndex }?.key
                                                        ?: listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key
                                                    val resolvedPostId = when (visibleKey) {
                                                        is Long -> visibleKey.toString()
                                                        is String -> when {
                                                            visibleKey == "main_${viewModel.threadId}" -> viewModel.threadId
                                                            visibleKey.startsWith("main_") -> visibleKey.removePrefix("main_")
                                                            visibleKey.startsWith("reply_") -> visibleKey.removePrefix("reply_")
                                                            visibleKey.all { it.isDigit() } -> visibleKey
                                                            else -> listUi.mainPostData?.id ?: listUi.displayItems.firstOrNull()?.idStr
                                                        }
                                                        else -> listUi.mainPostData?.id ?: listUi.displayItems.firstOrNull()?.idStr
                                                    }
                                                    if (isSearchMode) closeThreadSearch()
                                                    saveVisibleProgress()
                                                    novelInitialPostId = resolvedPostId
                                                    novelCurrentAnchorPostId = resolvedPostId
                                                    novelReaderOpen = true
                                                },
                                                showPoOnly = listUi.showPoOnly,
                                                showImagesOnly = listUi.showImagesOnly,
                                                onShare = {
                                                    sharePostId = listUi.thread?.idStr
                                                },
                                                showBookmarkMenu = showBookmarkMenu,
                                                onShowBookmarkMenuChange = { showBookmarkMenu = it },
                                                showOverflowMenu = showOverflowMenu,
                                                onShowOverflowMenuChange = { showOverflowMenu = it },
                                                headerStyle = headerStyle
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (rawHeaderStyle.enabled) Color.Transparent else defaultBarBg,
                        scrolledContainerColor = if (rawHeaderStyle.enabled) Color.Transparent else defaultBarBg,
                        titleContentColor = headerStyle.titleContentColor,
                        navigationIconContentColor = headerStyle.navigationContentColor,
                        actionIconContentColor = closeActionColors.contentColor
                    )
                )
                if (isMiuixTopBar && !rawHeaderStyle.enabled) {
                    MiuixHorizontalDivider(
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.7f)
                    )
                }
            }
            }
        },
        bottomBar = {
            if (!threadSettings.enableCreatorMode && retireReadingListStage() < 1) {
                ThreadBottomReplyBarHost(
                    visibleFlow = bottomBarVisibleFlow,
                    reducedMotion = reducedMotion,
                    onHeightChanged = { replyBarHeightRef[0] = it },
                    viewModel = viewModel,
                    cookies = threadSettings.cookiesList,
                    confirmCookieBeforeSend = threadSettings.confirmCookieBeforeSend,
                    cookieNotes = threadSettings.cookieNotes,
                    selectedCookieIndex = selectedReplyCookie,
                    onCookieSelect = viewModel::selectThreadCookie,
                    editor = replyEditor,
                    onOpen = openFullscreenEditor
                )
            }
        },
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = readingBackground()
    ) { paddingValues ->
        CompositionLocalProvider(
            // 设置里的骰点高亮开关：关闭时不向渲染层下发规则（正文恢复纯文本）
            LocalDicePreset provides if (threadSettings.diceBadgesEnabled) dicePreset else null
        ) {
        InlineCopyClipboardExitEffect(
            active = inlineCopyActive,
            handleBack = !inlineCopyInRefPopup
        ) {
            inlineCopyActive = false
            inlineCopyInRefPopup = false
        }
        Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val retireListRemoved by remember(retireReadingListStage) {
                derivedStateOf { retireReadingListStage() >= 4 }
            }
            if (retireListRemoved) {
                // The off-screen list is released before its navigation entry.
            } else if (listUi.canRetryOpening) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    if (listUi.failedFloorLookup) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(listUi.errorMessage.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                            Row {
                                TextButton(onClick = viewModel::retryOpening) { Text("重试") }
                                TextButton(onClick = viewModel::openOriginalInstead) { Text("按原进度打开") }
                            }
                        }
                    } else NetworkErrorStateCard(
                        errorMessage = listUi.errorMessage ?: "发生错误",
                        onRetry = viewModel::retryOpening,
                        onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                        scene = NetworkErrorScene.THREAD,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else if (allowHeavyList && listUi.thread != null) {
                val displayItems = listUi.displayItems
                val poUserHash = listUi.thread?.userHash
                val mainThread = listUi.thread
                val mainPostData = listUi.mainPostData

                // Align image URL list with LazyColumn indices (optional main item at 0)
                val header = mainPostData.takeIf { listUi.startPage <= 1 }
                val loadingPrevious = listUi.isLoading && listUi.pagingDirection < 0
                val prefetchUrls = remember(header, displayItems, loadingPrevious) {
                    ThreadImageUrls(header, displayItems, loadingPrevious)
                }
                PrefetchListImages(
                    imageUrls = prefetchUrls,
                    listState = listState,
                    sizePx = com.mioo.dao.ui.components.ListThumbImage.SIZE_PX,
                    ahead = 8,
                    initialDelayMs = 300,
                    enabled = readingListVisible && !novelReaderOpen &&
                        activeImageUrl == null && retireReadingListStage() == 0
                )

                // 一个观察器协调前后分页，避免恢复定位、加载状态和滚动各自发请求。
                LaunchedEffect(listState, listUi.isLoading, listUi.pendingScrollIndex,
                    listUi.startPage, listUi.isLastPage, readingListReady, novelReaderOpen) {
                    if (novelReaderOpen || !readingListReady || listUi.isLoading || listUi.pendingScrollIndex != null) return@LaunchedEffect
                    if (listUi.startPage <= 1 && listUi.isLastPage) return@LaunchedEffect
                    var previousIndex = listState.firstVisibleItemIndex
                    var previousOffset = listState.firstVisibleItemScrollOffset
                    snapshotFlow {
                        val index = listState.firstVisibleItemIndex
                        val total = expectedItemCountState.value
                        val nearBottom = !listUi.isLastPage && listUi.nextPageError == null &&
                            total > 0 && index + 10 >= total
                        val lastVisible = if (nearBottom) {
                            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        } else -1
                        val checkPrev = listUi.startPage > 1 && listUi.previousPageError == null
                        val scrolling = if (checkPrev) listState.isScrollInProgress else false
                        val offset = if (checkPrev && scrolling && index <= 30) listState.firstVisibleItemScrollOffset else 0
                        ((index.toLong() shl 32) or (offset.toLong() and 0xFFFFFFFFL)) to
                            ((lastVisible.toLong() shl 1) or (if (scrolling) 1L else 0L))
                    }.distinctUntilChanged().collect { (posPacked, tailPacked) ->
                        val index = (posPacked ushr 32).toInt()
                        val offset = posPacked.toInt()
                        val last = (tailPacked shr 1).toInt()
                        val scrolling = (tailPacked and 1L) != 0L
                        val movingUp = index < previousIndex ||
                            (index == previousIndex && offset < previousOffset)
                        previousIndex = index
                        previousOffset = offset
                        if (index > 3 || (scrolling && movingUp)) viewModel.allowPreviousLoad()
                        if (scrolling && movingUp && index <= 30 && listUi.startPage > 1 && listUi.previousPageError == null) {
                            saveProgressNow()
                            viewModel.loadPreviousPage()
                        } else if (last >= 0 && last >= listState.layoutInfo.totalItemsCount - 6 && !listUi.isLastPage && listUi.nextPageError == null) {
                            saveProgressNow()
                            viewModel.loadNextPage()
                        }
                    }
                }
                // Stable callbacks shared across all list items
                val onQuoteClick = remember(viewModel) {
                    { quoteNo: String -> viewModel.showRefPopup(quoteNo) }
                }
                val onImageClick = remember {
                    { url: String -> referenceImageOpen = false; activeImageUrl = IslandImage.fullSize(url) }
                }
                val onViewThreadClick = remember(onNavigateToThread) {
                    { tid: String -> onNavigateToThread(tid) }
                }
                val onBlockCurrentThread = remember(settingsViewModel, viewModel) {
                    { settingsViewModel.addBlockedThread(viewModel.threadId) }
                }
                val onBlockUserHash = remember(settingsViewModel) {
                    { userHash: String -> settingsViewModel.addBlockedUser(userHash) }
                }
                val onFreeCopyPost = remember(threadSettings.inlineFreeCopyEnabled, enterInlineCopy) {
                    { postId: String, raw: String ->
                        if (threadSettings.inlineFreeCopyEnabled) {
                            enterInlineCopy(false)
                        } else {
                            freeCopyId = postId
                            freeCopyText = raw
                        }
                    }
                }
                val onReportPost = remember {
                    { postId: String -> reportTargetNo = postId }
                }
                val onSharePost = remember {
                    { postId: String -> sharePostId = postId }
                }
                val onOpenReplyActions = remember(haptics) {
                    { reply: ReplyDisplayItem ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actionDialogReply = reply
                    }
                }
                val mainPostDataPo = remember(mainPostData) {
                    mainPostData?.copy(isPo = true)
                }

                // The list draws behind the Scaffold bars. The bottom padding must
                // therefore include the measured bottom bar height exactly once.
                val responsiveConfiguration = rememberResponsiveListConfiguration()
                val responsiveFling = rememberResponsiveListFling()
                val listInlineCopy = inlineCopyActive && !inlineCopyInRefPopup
                CompositionLocalProvider(
                    LocalOverscrollConfiguration provides null,
                    LocalViewConfiguration provides responsiveConfiguration,
                    LocalInlineFreeCopy provides listInlineCopy
                ) {
                OptionalSelectionContainer(enabled = listInlineCopy) {
                LazyColumn(
                    state = listState,
                    flingBehavior = responsiveFling,
                    userScrollEnabled = readingListVisible,
                    modifier = Modifier.fillMaxSize().then(initialViewport.modifier)
                        .catchRunningFling(responsiveFling)
                        .semantics {
                            @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
                            testTagsAsResourceId = true
                        }
                        .testTag("thread_reading_list")
                        .layout { measurable, constraints ->
                            // Once off-screen retirement begins (stage >= 1), freeze LazyColumn
                            // layout so emptying existing card slots never triggers new item
                            // compositions to fill freed viewport height.
                            if (retireReadingListStage() >= 1) {
                                val w = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
                                val h = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
                                layout(w, h) { }
                            } else {
                                val child = measurable.measure(constraints)
                                layout(child.width, child.height) { child.place(0, 0) }
                            }
                        }
                        .then(if (readingListVisible) Modifier else Modifier.graphicsLayer { alpha = 0f })
                        .nestedScroll(edgePaging),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = paddingValues.calculateTopPadding() + 12.dp,
                        // Match the normal mode's 8 dp list inset plus the 10 dp
                        // feather and 8 dp inset above its reply field.
                        bottom = if (threadSettings.enableCreatorMode)
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 26.dp
                        else paddingValues.calculateBottomPadding() + 8.dp
                    )
                ) {
                    if (listUi.isLoading && listUi.pagingDirection < 0) {
                        item(key = "previous_page_loading", contentType = "loading") {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    // 跳页/续读落在第 2 页及以上时不再重复展示串首卡片，列表直接以该页回复开头；
                    // 向上翻回第 1 页时串首卡片随 startPage==1 重新出现
                    if (mainThread != null && mainPostDataPo != null && listUi.startPage <= 1) {
                        item(key = "main_${mainThread.id}", contentType = "main_thread") {
                            if (retireReadingListStage() >= 3) return@item
                            var showBlockDialog by remember { mutableStateOf(false) }

                            if (showBlockDialog) {
                                PostActionDialog(
                                    title = "内容操作 No.${mainThread.idStr}",
                                    onDismiss = { showBlockDialog = false },
                                    onQuote = { onRequestQuoteId(mainThread.idStr) },
                                    onBlockThread = { settingsViewModel.addBlockedThread(mainThread.idStr) },
                                    onBlockUser = { onBlockUserHash(mainThread.userHash) },
                                    onCopy = { onFreeCopyPost(mainThread.idStr, mainThread.content) },
                                    blockThreadLabel = "屏蔽此串 (No.${mainThread.idStr})",
                                    blockUserLabel = "屏蔽该饼干 (ID: ${mainThread.userHash})",
                                    onReport = { onReportPost(mainThread.idStr) },
                                    onShareCard = { onSharePost(mainPostDataPo.id) }
                                )
                            }

                            ThreadCard(
                                postData = mainPostDataPo,
                                modifier = Modifier.floorHighlight(listUi.highlightPostId == mainThread.idStr),
                                onNumberClick = remember(mainThread.idStr, viewModel, creatorModeState, openCreatorReply, restoreBottomBar) {
                                    {
                                        viewModel.setQuotedPost(mainThread.idStr)
                                        if (creatorModeState.value) openCreatorReply() else restoreBottomBar()
                                    }
                                },
                                replyCount = mainThread.replyCount ?: 0,
                                showReplyCount = false,
                                onThreadClick = emptyLambda,
                                onQuoteClick = onQuoteClick,
                                onImageClick = onImageClick,
                                onLongClick = remember(haptics) {
                                    {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showBlockDialog = true
                                    }
                                },
                                // 详情页主楼：完整正文 + 引用链接可点（列表预览才截断/关手势）
                                contentMaxLines = Int.MAX_VALUE,
                                enableHtmlGestures = true
                            )
                        }
                    }

                    items(
                        items = displayItems,
                        key = { it.id },
                        contentType = { item ->
                            // Finer slots improve Lazy reuse for quote-heavy replies
                            val q = if (item.quoteIds.isNotEmpty()) "q" else "n"
                            val i = if (item.hasImage) "i" else "t"
                            "reply_${q}_$i"
                        }
                    ) { item ->
                        ThreadReplyRow(
                            item = item,
                            highlighted = listUi.highlightPostId == item.idStr,
                            resolveQuotePost = resolveQuotePost,
                            inlineQuotesEnabled = threadSettings.quoteAutoDisplayEnabled,
                            currentThreadId = viewModel.threadId,
                            onQuoteClick = onQuoteClick,
                            onImageClick = onImageClick,
                            onViewThreadClick = onViewThreadClick,
                            onCardClick = emptyLambda,
                            onRequestQuote = onNumberQuoteWithHaptics,
                            onCopyNumber = onCopyPostNumber,
                            onOpenActions = onOpenReplyActions,
                            retireStage = retireReadingListStage
                        )
                    }

                    val filterHint = listUi.filterHint
                    if (mainThread != null) {
                        val showNextLoading = listUi.isLoading && listUi.pagingDirection > 0
                        val showThreadTail = listUi.isLastPage && !listUi.isReplacing &&
                            (listUi.currentPage >= totalPages || listUi.showPoOnly)
                        val showNextError = !listUi.isLoading && listUi.nextPageError != null
                        if (showNextLoading || showNextError || showThreadTail || filterHint.isNullOrBlank()) {
                            item(key = "thread_tail", contentType = "thread_tail") {
                                DisableSelection {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            showNextLoading -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(28.dp),
                                                    strokeWidth = 2.5.dp
                                                )
                                            }
                                            showNextError -> {
                                                TextButton(onClick = { viewModel.loadNextPage(resetFilterSkip = true) }) {
                                                    Text("下一页加载失败，点击重试")
                                                }
                                            }
                                            showThreadTail -> {
                                                ThreadTail(
                                                    checking = checkingTail,
                                                    message = tailMessage,
                                                    enabled = !listUi.isLoading && !checkingTail,
                                                    reducedMotion = reducedMotion,
                                                    onRefresh = {
                                                        checkingTail = true
                                                        tailMessage = null
                                                        viewModel.refreshThread(tailOnly = true) { result ->
                                                            checkingTail = false
                                                            if (result.isNotBlank() && result != "已刷新，阅读位置已保留") {
                                                                tailMessage = result
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!filterHint.isNullOrBlank() && !listUi.isLoading) {
                        item(key = "filter_hint", contentType = "hint") {
                            DisableSelection {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = filterHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!listUi.isLastPage) {
                                        TextButton(onClick = { viewModel.loadNextPage(resetFilterSkip = true) }) {
                                            Text("继续加载下一页")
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
            if (listUi.visitingFloor && listUi.thread != null && !novelReaderOpen && !listUi.isReplacing) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = maxOf(paddingValues.calculateBottomPadding(),
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()) + 14.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 5.dp
                ) {
                    Row(Modifier.padding(horizontal = 10.dp)) {
                        TextButton(onClick = { if (listUi.hasOrigin) returnToOrigin() else leaveThread() }) {
                            Text(if (listUi.hasOrigin) "返回刚才的位置" else "返回")
                        }
                        TextButton(onClick = {
                            viewModel.continueReadingHere()
                            saveVisibleProgress()
                        }, enabled = listUi.pendingScrollIndex == null) { Text("从这里继续") }
                    }
                }
            }
            if (shouldShowThreadLoadingSpinner(
                    retireListRemoved = retireListRemoved,
                    hasThread = listUi.thread != null,
                    isLoading = listUi.isLoading,
                    hasError = listUi.errorMessage != null,
                    readingListReady = readingListVisible
                )
            ) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }

            // 跳页气泡的空白点击层：点任意处带动画收起（气泡本体在顶栏层，不受影响）
            AnimatedVisibility(
                visible = showJumpBubble,
                enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(120)),
                exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showJumpBubble = false }
                )
            }

            AnimatedVisibility(
                visible = inlineCopyActive && !inlineCopyInRefPopup,
                enter = MiooMotion.bannerEnter(reducedMotion),
                exit = MiooMotion.bannerExit(reducedMotion),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
                    .padding(
                        top = paddingValues.calculateTopPadding() + 8.dp,
                        start = 16.dp,
                        end = 16.dp
                    )
            ) {
                InlineCopyBanner(
                    onExit = {
                        inlineCopyActive = false
                        inlineCopyInRefPopup = false
                    }
                )
            }
            if (threadSettings.enableCreatorMode) {
                ThreadCreatorFabHost(
                    replySheetState = replySheetState,
                    modifier = Modifier.align(Alignment.BottomEnd).zIndex(1f).navigationBarsPadding()
                        .padding(end = 18.dp, bottom = 22.dp)
                        .offset {
                            val fraction = creatorSinkState.value.coerceIn(0f, 1f)
                            IntOffset(0, (120.dp.toPx() * fraction).toInt())
                        },
                    enabled = creatorButtonVisible,
                    onOpen = openCreatorReply
                )
            }
        }
        }
        freeCopyText?.let { text ->
            FreeCopyDialog(
                text = text,
                postId = freeCopyId,
                onDismiss = { freeCopyText = null }
            )
        }
        editingFloor?.let { floor ->
            FloorBookmarkDialog(
                bookmark = floor,
                onSave = { editingFloor = null; viewModel.editFloor(floor, it, ::showFloorMessage) },
                onRemove = { editingFloor = null; viewModel.editFloor(floor, null, ::showFloorMessage) },
                onDismiss = { editingFloor = null }
            )
        }
        actionDialogReply?.let { item ->
            PostActionDialog(
                title = "内容操作 No.${item.idStr}",
                onDismiss = { actionDialogReply = null },
                onSaveFloor = if (item.id != 9999999L) ({ bookmarkFloor(item.postData) }) else null,
                onQuote = {
                    viewModel.setQuotedPost(item.idStr)
                    if (creatorModeState.value) openCreatorReply() else restoreBottomBar()
                    Toast.makeText(context, "已引用 No.${item.idStr}", Toast.LENGTH_SHORT).show()
                },
                onBlockThread = { settingsViewModel.addBlockedThread(viewModel.threadId) },
                onBlockUser = { settingsViewModel.addBlockedUser(item.userHash) },
                onCopy = {
                    if (threadSettings.inlineFreeCopyEnabled) {
                        enterInlineCopy(false)
                    } else {
                        freeCopyId = item.idStr
                        freeCopyText = item.rawContent
                    }
                },
                blockThreadLabel = "屏蔽此串 (No.${viewModel.threadId})",
                blockUserLabel = "屏蔽该饼干 (ID: ${item.userHash})",
                onReport = { reportTargetNo = item.idStr },
                onShareCard = { sharePostId = item.idStr }
            )
        }
        actionDialogRefPost?.let { post ->
            val targetThreadId = post.resto?.takeIf { it.isNotBlank() && it != "0" && it != "null" }
                ?: post.id.takeIf { it.isNotBlank() }
                ?: viewModel.threadId
            val isSameThread = targetThreadId == viewModel.threadId
            PostActionDialog(
                title = "内容操作 No.${post.id}",
                onDismiss = { actionDialogRefPost = null },
                onSaveFloor = if (isSameThread && post.id != viewModel.threadId &&
                    post.id != "9999999" && !post.isQuotePlaceholder) ({ bookmarkFloor(post) }) else null,
                onQuote = {
                    viewModel.dismissRefPopup()
                    onRequestQuoteId(post.id)
                },
                onBlockThread = {
                    viewModel.dismissRefPopup()
                    settingsViewModel.addBlockedThread(targetThreadId)
                },
                onBlockUser = {
                    viewModel.dismissRefPopup()
                    settingsViewModel.addBlockedUser(post.userId)
                },
                onCopy = {
                    if (threadSettings.inlineFreeCopyEnabled) {
                        enterInlineCopy(true)
                    } else {
                        viewModel.dismissRefPopup()
                        freeCopyId = post.id
                        freeCopyText = post.content
                    }
                },
                blockThreadLabel = "屏蔽此串 (No.$targetThreadId)",
                blockUserLabel = "屏蔽该饼干 (ID: ${post.userId})",
                onReport = {
                    viewModel.dismissRefPopup()
                    reportTargetNo = post.id
                },
                onShareCard = if (isSameThread) {
                    {
                        viewModel.dismissRefPopup()
                        shareExtraPost = post
                        sharePostId = post.id
                    }
                } else null
            )
        }
    }

    sharePostId?.let { initialId ->
        val brandingDefault by settingsViewModel.shareCardBrandingDefault.collectAsState()
        val posts by produceState<List<PostData>?>(
            initialValue = null,
            listUi.thread,
            listUi.displayItems,
            shareExtraPost
        ) {
            value = viewModel.buildSharePosts(shareExtraPost)
        }
        var board by remember { mutableStateOf("板块") }
        LaunchedEffect(listUi.thread?.fidStr) { board = viewModel.shareForumName() }
        val resolvedPosts = posts
        val defaultBranding = brandingDefault
        if (resolvedPosts != null && defaultBranding != null) {
            com.mioo.dao.ui.components.PostShareCardDialog(
                initialPostId = initialId, posts = resolvedPosts, threadId = viewModel.threadId,
                title = listUi.thread?.title.effectiveTitle() ?: "No.${viewModel.threadId}",
                boardName = board, mainPost = resolvedPosts.firstOrNull { it.id == viewModel.threadId },
                resolveContexts = viewModel::loadShareContexts,
                showBranding = defaultBranding,
                dicePreset = if (threadSettings.diceBadgesEnabled) dicePreset else null,
                onDismiss = {
                    sharePostId = null
                    shareExtraPost = null
                }
            )
        }
    }

    }

    if (novelReaderOpen) {
        NovelReaderOverlayHost(
            viewModel = viewModel,
            listUi = listUi,
            totalServerPages = viewModel.totalPages,
            initialPostId = novelInitialPostId,
            activeImageUrl = activeImageUrl,
            referenceImageOpen = referenceImageOpen,
            replySheetState = replySheetState,
            showDoodlePad = replyEditor.showDoodlePad.value,
            onOpenReply = openNovelReply,
            onQuoteClick = { quoteNo -> viewModel.showRefPopup(quoteNo) },
            onImageClick = { url ->
                referenceImageOpen = false
                activeImageUrl = IslandImage.fullSize(url)
            },
            onAnchorChanged = { postId ->
                if (!postId.isNullOrBlank()) {
                    novelCurrentAnchorPostId = postId
                }
            },
            onDismiss = { anchorPostId ->
                val resolvedAnchor = anchorPostId?.takeIf { it.isNotBlank() && it != "9999999" }
                    ?: novelCurrentAnchorPostId
                novelReaderOpen = false
                if (!resolvedAnchor.isNullOrBlank()) {
                    userMovedDuringRestore = false
                    val syncedKey: Any = if (resolvedAnchor == viewModel.threadId) {
                        "main_${viewModel.threadId}"
                    } else {
                        resolvedAnchor.toLongOrNull() ?: resolvedAnchor
                    }
                    lastVisibleProgress.record(syncedKey, 0)
                    viewModel.syncReadingAnchorFromReader(resolvedAnchor)
                }
            }
        )
    }

    CompositionLocalProvider(
        LocalDicePreset provides if (threadSettings.diceBadgesEnabled) dicePreset else null
    ) {
        ThreadRefPopupHost(
            viewModel = viewModel,
            onLocateFloor = locate@{ post ->
                val parent = post.resto ?: return@locate
                val id = post.id.toLongOrNull() ?: return@locate
                if (parent != viewModel.threadId) {
                    saveVisibleProgress()
                    viewModel.dismissRefPopup()
                    onNavigateToFloor(FloorDestination(parent, id))
                } else {
                    val anchor = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == listState.firstVisibleItemIndex }
                    val position = lastVisibleProgress.resolve(anchor?.key, listState.firstVisibleItemScrollOffset)
                    val key = if (novelReaderOpen) novelCurrentAnchorPostId else position?.first
                    val offset = if (novelReaderOpen) 0 else position?.second ?: 0
                    saveVisibleProgress()
                    viewModel.locateReference(post, key, offset) { replacesFilters ->
                        if (!listUi.hasOrigin) {
                            originWasReader = novelReaderOpen
                            readerOrigin = novelCurrentAnchorPostId
                            originWasSearch = isSearchMode
                        }
                        novelReaderOpen = false
                        if (replacesFilters) isSearchMode = false
                    }
                }
            },
            onImageClick = { url ->
                inlineCopyActive = false
                inlineCopyInRefPopup = false
                viewModel.dismissRefPopup()
                referenceImageOpen = true
                activeImageUrl = IslandImage.fullSize(url)
            },
            onNavigateToThread = onNavigateToThread,
            onNumberClick = remember(viewModel, onNumberQuoteWithHaptics) {
                { post ->
                    inlineCopyActive = false
                    inlineCopyInRefPopup = false
                    viewModel.dismissRefPopup()
                    onNumberQuoteWithHaptics(post.id)
                }
            },
            onNumberLongClick = remember(onCopyPostNumber) {
                { post -> onCopyPostNumber(post.id) }
            },
            onCardLongClick = remember(haptics) {
                { post ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actionDialogRefPost = post
                }
            },
            inlineCopyActive = inlineCopyActive && inlineCopyInRefPopup,
            onExitInlineCopy = {
                inlineCopyActive = false
                inlineCopyInRefPopup = false
            }
        )
    }

    ThreadCompactReplyOverlayHost(
        allowCompactReply = shouldAllowCompactReplyOverlay(threadSettings.enableCreatorMode, novelReaderOpen),
        replySheetState = replySheetState,
        reducedMotion = reducedMotion,
        viewModel = viewModel,
        cookies = threadSettings.cookiesList,
        selectedCookieIndex = selectedReplyCookie,
        confirmCookieBeforeSend = threadSettings.confirmCookieBeforeSend,
        cookieNotes = threadSettings.cookieNotes,
        editor = replyEditor,
        onExpandFullscreen = openFullscreenEditor,
        onClose = {
            viewModel.flushReplyDraft()
            replySheetState.value = ThreadReplySheet.NONE
        }
    )
    ThreadReplyOverlayHost(
        replySheetState = replySheetState,
        reducedMotion = reducedMotion,
        viewModel = viewModel,
        cookies = threadSettings.cookiesList,
        selectedCookieIndex = selectedReplyCookie,
        confirmCookieBeforeSend = threadSettings.confirmCookieBeforeSend,
        cookieNotes = threadSettings.cookieNotes,
        editor = replyEditor
    )
    if (replyEditor.showDoodlePad.value) DoodlePadSheet(
        baseImageUri = replyEditor.attachment.value,
        onDismiss = { replyEditor.showDoodlePad.value = false },
        onExport = { replyEditor.attachment.value = it }
    )

    activeImageUrl?.let { imageUrl ->
        val viewerImages = remember(listUi.displayItems, listUi.mainPostData, listUi.thread, listUi.startPage, referenceImageOpen) {
            if (referenceImageOpen) {
                emptyList()
            } else {
                val list = mutableListOf<ViewerImage>()
                listUi.mainPostData?.imageUrl?.takeIf { listUi.startPage <= 1 }?.let { url ->
                    list.add(
                        ViewerImage(
                            url = url,
                            postId = listUi.thread?.idStr,
                            postHtml = listUi.thread?.content
                        )
                    )
                }
                listUi.displayItems.forEach { item ->
                    item.postData.imageUrl?.let { url ->
                        list.add(
                            ViewerImage(
                                url = url,
                                postId = item.idStr,
                                postHtml = item.rawContent
                            )
                        )
                    }
                }
                list // ImageViewer normalizes and deduplicates once per snapshot.
            }
        }
        ImageViewer(
            initialImageUrl = imageUrl,
            imageMeta = viewerImages,
            onDismiss = { activeImageUrl = null; referenceImageOpen = false },
            onRequestMorePages = { viewModel.loadNextPage(resetFilterSkip = true) },
            hasMorePages = !referenceImageOpen && !listUi.isLastPage,
            isLoadingMore = listUi.isLoading,
            loadedPage = listUi.currentPage,
            pageLoadError = listUi.nextPageError,
            firstLoadedPage = listUi.startPage,
            previousPageError = listUi.previousPageError,
            onRequestPreviousPages = {
                viewModel.allowPreviousLoad()
                viewModel.loadPreviousPage()
            },
            onLocateFloor = { postId ->
                activeImageUrl = null
                novelReaderOpen = false
                val mainId = listUi.thread?.idStr
                val replyIdx = listUi.displayItems.indexOfFirst { it.idStr == postId }
                val index = when {
                    postId == mainId && listUi.startPage <= 1 -> 0
                    replyIdx >= 0 -> replyIdx + if (listUi.startPage <= 1) 1 else 0
                    else -> -1
                }
                if (index >= 0) {
                    scope.launch { listState.animateScrollToItem(index) }
                } else {
                    Toast.makeText(context, "该楼层不在已加载的页里，翻到对应页再定位", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    }

    // Page Jump Dialog
    if (showPageJumpDialog) {
        PageJumpDialog(
            currentPage = currentScrollPage.value,
            totalPages = viewModel.totalPages,
            onDismiss = { showPageJumpDialog = false },
            onJump = { page ->
                viewModel.jumpToPage(page)
                showPageJumpDialog = false
            }
        )
    }

    // 串内举报：饼干取值复用传给 ReplyInputBar 的同一组值（串级覆盖优先，其次全局选中）
    reportTargetNo?.let { target ->
        ReportDialog(
            cookies = threadSettings.cookiesList,
            selectedCookieIndex = viewModel.threadCookieIndex.collectAsState().value
                ?.takeIf { it < threadSettings.cookiesList.size }
                ?: threadSettings.selectedCookieIndex,
            targetNo = target,
            isSubmitting = isReportSubmitting,
            onDismiss = { reportTargetNo = null },
            onSubmit = { title, content, cookie ->
                isReportSubmitting = true
                viewModel.submitReport(title, content, cookie) { success, errorMessage ->
                    isReportSubmitting = false
                    if (success) {
                        Toast.makeText(context, "已发到值班室，感谢反馈", Toast.LENGTH_SHORT).show()
                        reportTargetNo = null
                    } else {
                        Toast.makeText(context, errorMessage ?: "举报发送失败", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun ThreadSearchBackHandler(
    isSearchMode: Boolean,
    hasModalOverlay: Boolean,
    replySheetState: androidx.compose.runtime.State<ThreadReplySheet>,
    replyEditor: ReplyEditorState,
    viewModel: ThreadViewModel,
    onCloseSearch: () -> Unit
) {
    val refPopupState by viewModel.refPopupUiState.collectAsState()
    val hasBlockingOverlay = hasModalOverlay ||
        replySheetState.value != ThreadReplySheet.NONE ||
        replyEditor.showDoodlePad.value ||
        replyEditor.isToolPanelOpen.value ||
        refPopupState.refPostId != null
    val threadSearchBackEnabled = shouldHandleThreadSearchBack(
        isSearchMode = isSearchMode,
        hasBlockingOverlay = hasBlockingOverlay
    )
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = threadSearchBackEnabled)
    BackHandler(enabled = threadSearchBackEnabled) { onCloseSearch() }
}

/**
 * M3 1.2.x 兼容的 18dp 圆角胶囊菜单容器。
 * 原生 DropdownMenu 的落点由 provider 按窗口钳制：右缘图标下的窄菜单会被推到
 * 屏幕边上，看起来"错位"。这里改用自绘 Popup 确定性定位——菜单挂在锚点图标
 * 正下方、右缘与图标右缘对齐（与官方版行为一致），进出场与饼干菜单同款缩放淡入。
 * 底色/描边直接给 Surface，无需再主题覆写。
 */
@Composable
private fun PopupSystemBackHandler(
    enabled: Boolean,
    onBack: () -> Unit
) {
    val currentOnBack by rememberUpdatedState(onBack)
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = enabled)
    BackHandler(enabled = enabled) { currentOnBack() }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && enabled) {
        val view = LocalView.current
        DisposableEffect(view, enabled) {
            var registeredDispatcher: OnBackInvokedDispatcher? = null
            val callback = OnBackInvokedCallback { currentOnBack() }
            fun attach() {
                if (registeredDispatcher != null) return
                val dispatcher = view.findOnBackInvokedDispatcher() ?: return
                dispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                    callback
                )
                registeredDispatcher = dispatcher
            }
            fun detach() {
                registeredDispatcher?.unregisterOnBackInvokedCallback(callback)
                registeredDispatcher = null
            }
            val attachListener = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = attach()
                override fun onViewDetachedFromWindow(v: View) = detach()
            }
            view.addOnAttachStateChangeListener(attachListener)
            if (view.isAttachedToWindow) attach()
            onDispose {
                view.removeOnAttachStateChangeListener(attachListener)
                detach()
            }
        }
    }
}

@Composable
private fun Md3DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offsetY: Dp = 6.dp,
    cornerRadius: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // 与底部回复栏胶囊保持一致的深邃炭黑/清爽浅白底色；Miuix 下采用 ListPopup 风格纯表面
    val menuBgColor = if (isMiuix) MiuixTheme.colorScheme.surface else if (isDark) Color(0xFF17191E) else Color(0xFFF6F7F9)
    val menuBorderColor = if (isMiuix) {
        MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
    }
    // 菜单挂载状态：收起动画播完才卸载 Popup（isIdle 前不能走 if）
    val menuState = remember { MutableTransitionState(false) }
    menuState.targetState = expanded
    if (menuState.currentState || menuState.targetState || !menuState.isIdle) {
        val density = LocalDensity.current
        // 锚点 IconButton 固定 40dp：菜单顶边 = 图标底边 + offsetY
        val topRightOffset = IntOffset(0, with(density) { (40.dp + offsetY).roundToPx() })
        Popup(
            alignment = Alignment.TopEnd,
            offset = topRightOffset,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            PopupSystemBackHandler(enabled = expanded, onBack = onDismissRequest)
            val reducedMotion = isReducedMotionEnabled()
            AnimatedVisibility(
                visibleState = menuState,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    scaleIn(
                        initialScale = 0.9f,
                        animationSpec = tween(160),
                        transformOrigin = TransformOrigin(1f, 0f)
                    ) + fadeIn(tween(120))
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    scaleOut(
                        targetScale = 0.94f,
                        animationSpec = tween(140),
                        transformOrigin = TransformOrigin(1f, 0f)
                    ) + fadeOut(tween(120))
                }
            ) {
                Surface(
                    shape = if (isMiuix) MiuixCardShapes.radius16 else RoundedCornerShape(cornerRadius),
                    color = menuBgColor,
                    shadowElevation = if (isMiuix) 12.dp else 6.dp,
                    border = if (isMiuix) BorderStroke(0.85.dp, miuixLiquidPopupBorder(isDark)) else BorderStroke(1.dp, menuBorderColor),
                    // Popup 的约束是全屏：fillMaxWidth 的胶囊项会把菜单撑满屏，
                    // 用 IntrinsicSize.Max 收缩到最宽子项的自然宽度（= 之前 DropdownMenu 的 wrap 尺寸）
                    modifier = modifier
                        .widthIn(min = if (isMiuix) 168.dp else 144.dp, max = 304.dp)
                        .width(IntrinsicSize.Max)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = if (isMiuix) 6.dp else 8.dp, vertical = 8.dp)
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * 选中项用末尾对号标记，移除操作用警示文字和图标。
 */
@Composable
private fun Md3ThreadMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val reducedMotion = isReducedMotionEnabled()
    val colors = MaterialTheme.colorScheme
    val rowBg by animateColorAsState(
        targetValue = if (isMiuix && selected) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent,
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "threadMenuItemBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            destructive -> colors.error
            isMiuix && selected -> MiuixTheme.colorScheme.onTertiaryContainer
            else -> colors.onSurface
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "threadMenuItemText"
    )
    val leadingTint by animateColorAsState(
        targetValue = when {
            destructive -> colors.error
            selected -> if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else colors.primary
            else -> colors.onSurfaceVariant
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "threadMenuItemIcon"
    )
    val alpha = if (enabled) 1f else 0.5f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(if (isMiuix) MiuixCardShapes.radius12 else RoundedCornerShape(10.dp))
            .background(rowBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        leadingIcon?.let { icon ->
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = leadingTint.copy(alpha = alpha)
            )
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = readingTextStyle(
                if (isMiuix) 14f else 13.5f,
                19f,
                if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = contentColor.copy(alpha = alpha)
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            enter = MiooMotion.softEnter(reducedMotion),
            exit = MiooMotion.softExit(reducedMotion)
        ) {
            Icon(
                imageVector = if (isMiuix) MiuixIcons.Check else Icons.Default.Check,
                contentDescription = "已选中",
                modifier = Modifier.size(if (isMiuix) 18.dp else 16.dp),
                tint = (if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else colors.primary).copy(alpha = alpha)
            )
        }
    }
}

/**
 * Collects [ThreadViewModel.chromeUiState] so bookmark / download toggles do not
 * recompose the list body (which only watches [ThreadViewModel.listUiState]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThreadChromeActions(
    viewModel: ThreadViewModel,
    isLoading: Boolean,
    onTogglePoOnly: () -> Unit,
    onRefresh: () -> Unit,
    onOpenNovelReader: () -> Unit,
    showPoOnly: Boolean,
    showImagesOnly: Boolean,
    onShare: () -> Unit,
    showBookmarkMenu: Boolean,
    onShowBookmarkMenuChange: (Boolean) -> Unit,
    showOverflowMenu: Boolean,
    onShowOverflowMenuChange: (Boolean) -> Unit,
    headerStyle: com.mioo.dao.ui.components.HeaderBarStyle
) {
    val chrome by viewModel.chromeUiState.collectAsState()
    val transfers by viewModel.offlineTransfers.collectAsState()
    val transfer = transfers[viewModel.threadId]
    val downloading = chrome.isDownloading || (transfer != null && transfer.error == null)
    val context = LocalContext.current
    // 「删除离线缓存」二次确认（三点菜单触发）
    var showRemoveOffline by remember { mutableStateOf(false) }
    var showNotifyModeDialog by remember { mutableStateOf(false) }

    val poActionColors = headerStyle.trailingActionAt(2)
    val bookmarkActionColors = headerStyle.trailingActionAt(1)
    val overflowActionColors = headerStyle.trailingActionAt(0)

    val isMiuixChrome = LocalUiStyle.current == UiStyle.MIUIX
    // 只看 Po：[HD]/[CC] 式线性徽章；高亮色只代表已激活的过滤/收藏状态
    IconButton(
        onClick = onTogglePoOnly,
        modifier = Modifier.size(48.dp)
    ) {
        val reducedMotion = isReducedMotionEnabled()
        val poInactiveColor = if (isMiuixChrome) {
            poActionColors.contentColor.copy(alpha = 0.85f)
        } else {
            poActionColors.secondaryContentColor
        }
        val poBadgeShape = if (isMiuixChrome) MiuixCardShapes.radius6 else RoundedCornerShape(4.dp)
        val poBg by animateColorAsState(
            targetValue = if (showPoOnly) poActionColors.activeBadgeContainerColor else Color.Transparent,
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "poBadgeBg"
        )
        val poBorder by animateColorAsState(
            targetValue = if (showPoOnly) Color.Transparent else poInactiveColor,
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "poBadgeBorder"
        )
        val poTextColor by animateColorAsState(
            targetValue = if (showPoOnly) poActionColors.activeBadgeContentColor else poInactiveColor,
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "poBadgeText"
        )
        Box(
            modifier = Modifier
                .size(width = if (isMiuixChrome) 24.dp else 22.dp, height = if (isMiuixChrome) 19.dp else 18.dp)
                .background(poBg, poBadgeShape)
                .border(
                    if (isMiuixChrome) 1.5.dp else 1.8.dp,
                    poBorder,
                    poBadgeShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "PO",
                color = poTextColor,
                textAlign = TextAlign.Center,
                style = readingTextStyle(9.5f, 9.5f, FontWeight.Bold).copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both
                    )
                )
            )
        }
    }

    Box {
        val reducedMotion = isReducedMotionEnabled()
        val bookmarked = chrome.isCloudSubscribed || chrome.isSubscribed
        val haptics = LocalHapticFeedback.current
        val bookmarkInteraction = remember { MutableInteractionSource() }
        val bookmarkPressScale = rememberPressScale(bookmarkInteraction, MiooMotion.ScalePress)
        val bookmarkTint by animateColorAsState(
            targetValue = if (bookmarked) {
                bookmarkActionColors.activeAccentColor
            } else {
                bookmarkActionColors.contentColor
            },
            animationSpec = MiooMotion.colorTween(reducedMotion),
            label = "threadBookmarkTint"
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsPressScale(bookmarkPressScale)
                .clip(CircleShape)
                .combinedClickable(
                    interactionSource = bookmarkInteraction,
                    indication = null,
                    onClick = {
                        if (downloading) {
                            onShowOverflowMenuChange(true)
                        } else {
                            when (
                                val action = resolveQuickBookmarkAction(
                                    feedFolders = chrome.feedFolders,
                                    cloudFolderUuids = chrome.cloudFolderUuids,
                                    defaultFolderUuid = chrome.defaultFeedFolderUuid,
                                    hasFailedRemovals = chrome.failedRemovalFolders.isNotEmpty()
                                )
                            ) {
                                QuickBookmarkAction.PromptAddSubscription ->
                                    Toast.makeText(context, "请先在收藏页或设置中添加订阅 ID", Toast.LENGTH_SHORT).show()
                                QuickBookmarkAction.OpenMenu ->
                                    onShowBookmarkMenuChange(true)
                                is QuickBookmarkAction.SaveToFolder ->
                                    viewModel.toggleBookmark(action.folder.uuid) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                is QuickBookmarkAction.RemoveFromFolder ->
                                    viewModel.toggleBookmark(action.folder.uuid) { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                            }
                        }
                    },
                    onLongClick = {
                        if (chrome.feedFolders.isNotEmpty() || chrome.isCloudSubscribed || chrome.failedRemovalFolders.isNotEmpty()) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onShowBookmarkMenuChange(true)
                        } else {
                            Toast.makeText(context, "请先在收藏页或设置中添加订阅 ID", Toast.LENGTH_SHORT).show()
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = bookmarked,
                animationSpec = MiooMotion.colorTween(reducedMotion),
                label = "threadBookmarkIcon"
            ) { isSaved ->
                Icon(
                    imageVector = if (isMiuixChrome) {
                        if (isSaved) HyperIcons.BookmarkActive else HyperIcons.BookmarkOutline
                    } else {
                        if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder
                    },
                    contentDescription = if (chrome.isCloudSubscribed) "已加入订阅" else "加入订阅",
                    modifier = if (isMiuixChrome) Modifier.size(21.dp) else Modifier,
                    tint = bookmarkTint
                )
            }
        }

        Md3DropdownMenu(
            expanded = showBookmarkMenu,
            onDismissRequest = { onShowBookmarkMenuChange(false) }
        ) {
            if (!chrome.isCloudSubscribed && chrome.failedRemovalFolders.isEmpty() && chrome.feedFolders.isEmpty()) {
                Md3ThreadMenuItem(
                    label = "暂未添加订阅 ID",
                    leadingIcon = Icons.Outlined.Folder,
                    enabled = false,
                    onClick = {}
                )
            }
            if (chrome.failedRemovalFolders.isNotEmpty()) {
                Md3ThreadMenuItem(
                    label = "重试移除失败的订阅",
                    leadingIcon = Icons.Outlined.CloudOff,
                    destructive = true,
                    onClick = {
                        onShowBookmarkMenuChange(false)
                        viewModel.removeCloudSubscription { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            val showDefaultToggle = chrome.feedFolders.size > 1
            val hasAnyChecked = chrome.feedFolders.any { it.uuid in chrome.cloudFolderUuids }
            chrome.feedFolders.forEach { folder ->
                val inFolder = folder.uuid in chrome.cloudFolderUuids
                val isDefault = showDefaultToggle && folder.uuid == chrome.defaultFeedFolderUuid
                if (showDefaultToggle) {
                    val colors = MaterialTheme.colorScheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onShowBookmarkMenuChange(false)
                                viewModel.toggleBookmark(folder.uuid) { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (inFolder) Icons.Default.Folder else Icons.Outlined.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = if (inFolder) colors.primary else colors.onSurfaceVariant
                        )
                        Text(
                            text = folder.name,
                            modifier = Modifier.weight(1f),
                            style = readingTextStyle(13.5f, 19f, if (inFolder) FontWeight.Medium else FontWeight.Normal),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    val next = if (isDefault) null else folder.uuid
                                    viewModel.setDefaultFeedFolder(next)
                                    val tip = if (next == null) "已取消默认订阅夹" else "已将「${folder.name}」设为默认，单击快存、长按选夹"
                                    Toast.makeText(context, tip, Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val pillShape = RoundedCornerShape(50)
                            val pillBg by animateColorAsState(
                                targetValue = if (isDefault) colors.primary.copy(alpha = 0.12f) else Color.Transparent,
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "threadDefaultPillBg"
                            )
                            val pillBorder by animateColorAsState(
                                targetValue = if (isDefault) Color.Transparent else colors.outlineVariant.copy(alpha = 0.45f),
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "threadDefaultPillBorder"
                            )
                            val pillText by animateColorAsState(
                                targetValue = if (isDefault) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.72f),
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "threadDefaultPillFg"
                            )
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(pillBg)
                                    .border(1.dp, pillBorder, pillShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isDefault) "默认" else "设为默认",
                                    style = readingTextStyle(11f, 14f, if (isDefault) FontWeight.Medium else FontWeight.Normal),
                                    color = pillText,
                                    maxLines = 1
                                )
                            }
                        }
                        if (hasAnyChecked) {
                            Box(
                                modifier = Modifier.size(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (inFolder) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "已选中",
                                        modifier = Modifier.size(16.dp),
                                        tint = colors.primary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Md3ThreadMenuItem(
                        label = folder.name,
                        leadingIcon = if (inFolder) Icons.Default.Folder else Icons.Outlined.Folder,
                        selected = inFolder,
                        onClick = {
                            onShowBookmarkMenuChange(false)
                            viewModel.toggleBookmark(folder.uuid) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    Box {
        IconButton(
            onClick = { onShowOverflowMenuChange(true) },
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (isMiuixChrome) MiuixIcons.ImmersionMore else Icons.Default.MoreVert,
                contentDescription = "更多选项",
                modifier = if (isMiuixChrome) Modifier.size(22.dp) else Modifier,
                tint = overflowActionColors.contentColor
            )
        }

        Md3DropdownMenu(
            expanded = showOverflowMenu,
            onDismissRequest = { onShowOverflowMenuChange(false) }
        ) {
            Md3ThreadMenuItem(
                label = if (isLoading) "正在加载…" else "刷新",
                leadingIcon = if (isMiuixChrome) HyperIcons.Refresh else Icons.Default.Refresh,
                enabled = !isLoading,
                onClick = {
                    onShowOverflowMenuChange(false)
                    onRefresh()
                }
            )
            Md3ThreadMenuItem(
                label = "阅读模式",
                leadingIcon = if (isMiuixChrome) HyperIcons.ReadingBook else Icons.AutoMirrored.Outlined.MenuBook,
                onClick = {
                    onShowOverflowMenuChange(false)
                    onOpenNovelReader()
                }
            )
            Md3ThreadMenuItem(
                label = "分享",
                leadingIcon = if (isMiuixChrome) HyperIcons.Share else Icons.Outlined.Share,
                onClick = {
                    onShowOverflowMenuChange(false)
                    onShare()
                }
            )
            Md3ThreadMenuItem(
                label = "只看图片",
                leadingIcon = if (isMiuixChrome) HyperIcons.Photo else Icons.Outlined.Image,
                selected = showImagesOnly,
                onClick = {
                    onShowOverflowMenuChange(false)
                    viewModel.toggleShowImagesOnly()
                }
            )
            if (chrome.isSubscribed || chrome.isCloudSubscribed) {
                val notifyModeLabel = when (chrome.watchNotifyMode) {
                    com.mioo.dao.data.local.SubscriptionNotifyMode.PO_ONLY -> "仅 PO"
                    com.mioo.dao.data.local.SubscriptionNotifyMode.MUTE -> "静音"
                    com.mioo.dao.data.local.SubscriptionNotifyMode.ALL -> "全部"
                    else -> if (chrome.folderDefaultNotifyEnabled) "跟随·开" else "跟随·关"
                }
                Md3ThreadMenuItem(
                    label = "新回复提醒 ($notifyModeLabel)",
                    leadingIcon = if (isMiuixChrome) HyperIcons.BellOn else Icons.Outlined.Notifications,
                    onClick = {
                        onShowOverflowMenuChange(false)
                        showNotifyModeDialog = true
                    }
                )
            }
            when {
                downloading -> Md3ThreadMenuItem(
                    label = transfer?.label() ?: "等待下载",
                    leadingIcon = if (isMiuixChrome) HyperIcons.Download else Icons.Default.Download,
                    enabled = false,
                    onClick = {}
                )
                chrome.isOfflineSaved -> {
                    Md3ThreadMenuItem(
                        label = "更新离线缓存 (已保存)",
                        leadingIcon = if (isMiuixChrome) HyperIcons.DownloadDone else Icons.Default.DownloadDone,
                        onClick = {
                            onShowOverflowMenuChange(false)
                            Toast.makeText(context, "正在下载该串至本地...", Toast.LENGTH_SHORT).show()
                            viewModel.downloadThread { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Md3ThreadMenuItem(
                        label = "删除离线缓存",
                        leadingIcon = if (isMiuixChrome) HyperIcons.Trash else Icons.Outlined.DeleteOutline,
                        destructive = true,
                        onClick = {
                            onShowOverflowMenuChange(false)
                            showRemoveOffline = true
                        }
                    )
                }
                else -> Md3ThreadMenuItem(
                    label = "离线下载本串",
                    leadingIcon = if (isMiuixChrome) HyperIcons.Download else Icons.Default.Download,
                    onClick = {
                        onShowOverflowMenuChange(false)
                        Toast.makeText(context, "正在下载该串至本地...", Toast.LENGTH_SHORT).show()
                        viewModel.downloadThread { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        if (showNotifyModeDialog) {
            val folderLabel = when {
                chrome.isSubscribed && chrome.cloudFolderUuids.isEmpty() -> "本地收藏"
                chrome.cloudFolderUuids.size == 1 -> chrome.feedFolders
                    .firstOrNull { it.uuid in chrome.cloudFolderUuids }
                    ?.name?.ifBlank { "所属收藏夹" } ?: "所属收藏夹"
                else -> "所属收藏夹"
            }
            com.mioo.dao.ui.components.ThreadNotifyModeDialog(
                threadId = viewModel.threadId,
                currentMode = chrome.watchNotifyMode,
                folderDefaultEnabled = chrome.folderDefaultNotifyEnabled,
                folderLabel = folderLabel,
                onSelectMode = { mode ->
                    viewModel.updateThreadNotifyMode(mode)
                    val label = when (mode) {
                        com.mioo.dao.data.local.SubscriptionNotifyMode.FOLLOW_FOLDER -> "跟随收藏夹"
                        com.mioo.dao.data.local.SubscriptionNotifyMode.PO_ONLY -> "仅 PO 主更新"
                        com.mioo.dao.data.local.SubscriptionNotifyMode.MUTE -> "静音此串"
                        else -> "全部新回复"
                    }
                    Toast.makeText(context, "已设为「$label」", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showNotifyModeDialog = false }
            )
        }

        if (showRemoveOffline) {
            DaoConfirmDialog(
                title = "删除离线缓存？",
                message = "将移除本串的本地收藏与离线数据（含图片），不可恢复。",
                confirmText = "删除",
                destructive = true,
                onDismiss = { showRemoveOffline = false },
                onConfirm = {
                    viewModel.removeOffline { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

/**
 * Isolated ref-popup collector — filling / dismissing never touches list composition.
 */
private enum class ThreadReplySheet { NONE, COMPACT, FULLSCREEN }

private val CompactMiuixSheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val CompactMd3SheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreadCompactReplyOverlayHost(
    allowCompactReply: Boolean,
    replySheetState: androidx.compose.runtime.State<ThreadReplySheet>,
    reducedMotion: Boolean,
    viewModel: ThreadViewModel,
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean,
    cookieNotes: Map<String, String>,
    editor: ReplyEditorState,
    onExpandFullscreen: () -> Unit,
    onClose: () -> Unit
) {
    val visible = allowCompactReply && replySheetState.value == ThreadReplySheet.COMPACT
    val view = LocalView.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val imeTarget = WindowInsets.imeAnimationTarget
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val latestVisible = rememberUpdatedState(visible)
    val latestOnClose = rememberUpdatedState(onClose)
    val latestOnExpandFullscreen = rememberUpdatedState(onExpandFullscreen)
    val shouldClearFocusOnDispose = remember { booleanArrayOf(true) }
    val sheetHasFocus = remember { booleanArrayOf(false) }
    val useFullSlide = remember { booleanArrayOf(false) }
    val reopenedWhileMounted = remember { booleanArrayOf(false) }
    val wasVisible = remember { booleanArrayOf(visible) }
    var keepMountedForIme by remember { mutableStateOf(false) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    val sheetTransition = updateTransition(targetState = visible, label = "compactReplySheet")
    val sheetAlpha = sheetTransition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> snap()
                targetState -> tween(160, easing = MiooMotion.EaseOut)
                else -> tween(180, easing = FastOutLinearInEasing)
            }
        },
        label = "compactReplyAlpha"
    ) { isShown -> if (isShown) 1f else 0f }
    val sheetOffset = sheetTransition.animateFloat(
        transitionSpec = {
            when {
                reducedMotion -> snap()
                targetState -> tween(200, easing = MiooMotion.EaseOut)
                else -> tween(220, easing = FastOutLinearInEasing)
            }
        },
        label = "compactReplyOffset"
    ) { isShown -> if (isShown) 0f else 1f }
    val sheetMounted = visible || sheetTransition.currentState || keepMountedForIme

    androidx.compose.runtime.SideEffect {
        if (visible) {
            shouldClearFocusOnDispose[0] = true
        } else if (!sheetMounted) {
            useFullSlide[0] = false
            reopenedWhileMounted[0] = false
            sheetHasFocus[0] = false
        } else {
            useFullSlide[0] = true
        }
    }

    LaunchedEffect(visible) {
        val previousVisible = wasVisible[0]
        wasVisible[0] = visible
        if (visible) {
            keepMountedForIme = false
            if (reopenedWhileMounted[0]) {
                reopenedWhileMounted[0] = false
                if (sheetHasFocus[0]) {
                    com.mioo.dao.ui.components.showSystemIme(view, keyboardController)
                }
            }
            return@LaunchedEffect
        }
        if (!previousVisible && !keepMountedForIme) return@LaunchedEffect
        val imeWasOpen = keepMountedForIme || ime.getBottom(density) > 0 || imeTarget.getBottom(density) > 0
        if (!shouldClearFocusOnDispose[0] || !imeWasOpen) {
            keepMountedForIme = false
            return@LaunchedEffect
        }
        keepMountedForIme = true
        try {
            // Wait briefly for InsetsController to publish target=0 after hide(ime)
            // so a stale pre-hide target is not treated as another editor opening the IME.
            kotlinx.coroutines.withTimeoutOrNull(200) {
                snapshotFlow { imeTarget.getBottom(density) <= 0 || ime.getBottom(density) <= 0 }
                    .first { it }
            }
            var sawTargetZero = imeTarget.getBottom(density) <= 0
            val settled = kotlinx.coroutines.withTimeoutOrNull(1_500) {
                snapshotFlow {
                    val bottom = ime.getBottom(density)
                    val target = imeTarget.getBottom(density)
                    if (target <= 0) sawTargetZero = true
                    com.mioo.dao.ui.components.resolveImeDismissWaitState(bottom, target, sawTargetZero)
                }.first { it != com.mioo.dao.ui.components.ImeDismissWaitState.PENDING }
            }
            if (settled == com.mioo.dao.ui.components.ImeDismissWaitState.REOPENED) {
                shouldClearFocusOnDispose[0] = false
                return@LaunchedEffect
            }
            if (settled == com.mioo.dao.ui.components.ImeDismissWaitState.HIDDEN) {
                // Keep the TextField mounted past the OEM IME animation tail and async
                // WMS -> IMMS -> Gboard onWindowHidden() round-trip; detaching earlier
                // triggers restartInput(TYPE_NULL) and pops Gboard's disabled toolbar back up.
                val reopened = kotlinx.coroutines.withTimeoutOrNull(400) {
                    snapshotFlow { imeTarget.getBottom(density) > 0 || ime.getBottom(density) > 0 }
                        .first { it }
                }
                if (reopened == true) {
                    shouldClearFocusOnDispose[0] = false
                    return@LaunchedEffect
                }
            }
        } finally {
            keepMountedForIme = false
        }
    }

    val dismissSheet = remember(view, keyboardController, ime, imeTarget, density) {
        {
            if (latestVisible.value) {
                shouldClearFocusOnDispose[0] = true
                useFullSlide[0] = true
                reopenedWhileMounted[0] = true
                if (ime.getBottom(density) > 0 || imeTarget.getBottom(density) > 0) {
                    keepMountedForIme = true
                }
                // Keep focus and the TextField alive until the IME hide finishes above.
                com.mioo.dao.ui.components.hideSystemImeKeepingFocus(view, keyboardController)
                latestOnClose.value()
            }
        }
    }
    val expandFullscreen = remember {
        {
            shouldClearFocusOnDispose[0] = false
            reopenedWhileMounted[0] = false
            keepMountedForIme = false
            latestOnExpandFullscreen.value()
        }
    }
    val compactSlidePx = with(density) { 56.dp.roundToPx() }
    Box(Modifier.fillMaxSize().zIndex(1f)) {
        if (sheetMounted) {
            Box(
                Modifier.fillMaxSize()
                    .drawBehind {
                        val a = 0.24f * sheetAlpha.value
                        if (a > 0.001f) drawRect(Color.Black.copy(alpha = a))
                    }
                    .then(
                        if (visible) {
                            Modifier.clickable(
                                interactionSource = scrimInteraction,
                                indication = null,
                                onClick = dismissSheet
                            )
                        } else {
                            Modifier
                        }
                    )
            )
            androidx.compose.runtime.DisposableEffect(focusManager) {
                onDispose {
                    if (shouldClearFocusOnDispose[0] && sheetHasFocus[0]) {
                        focusManager.clearFocus(force = true)
                    }
                    sheetHasFocus[0] = false
                }
            }
            val isMiuixSheet = LocalUiStyle.current == UiStyle.MIUIX
            val useReplyAreaSurface = isMiuixSheet &&
                com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current == com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE
            val sheetModifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val slideDistance = if (useFullSlide[0]) {
                        size.height
                    } else {
                        minOf(size.height, compactSlidePx.toFloat())
                    }
                    alpha = sheetAlpha.value
                    translationY = slideDistance * sheetOffset.value
                }
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = sheetInteraction,
                            indication = null,
                            onClick = {}
                        )
                    } else {
                        Modifier
                    }
                )
                .onFocusChanged { sheetHasFocus[0] = it.hasFocus }
            if (useReplyAreaSurface) {
                Box(modifier = sheetModifier) {
                    ReplyInputBar(
                        viewModel = viewModel,
                        cookies = cookies,
                        selectedCookieIndex = selectedCookieIndex,
                        confirmCookieBeforeSend = confirmCookieBeforeSend,
                        cookieNotes = cookieNotes,
                        onCookieSelect = viewModel::selectThreadCookie,
                        editor = editor,
                        fullScreen = false,
                        compactSheet = true,
                        dismissible = visible,
                        autoFocus = visible,
                        onOpen = expandFullscreen,
                        onClose = onClose
                    )
                }
            } else {
                Surface(
                    shape = if (isMiuixSheet) CompactMiuixSheetShape else CompactMd3SheetShape,
                    color = readingComposerColor(),
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                    modifier = sheetModifier
                ) {
                    ReplyInputBar(
                        viewModel = viewModel,
                        cookies = cookies,
                        selectedCookieIndex = selectedCookieIndex,
                        confirmCookieBeforeSend = confirmCookieBeforeSend,
                        cookieNotes = cookieNotes,
                        onCookieSelect = viewModel::selectThreadCookie,
                        editor = editor,
                        fullScreen = false,
                        compactSheet = true,
                        dismissible = visible,
                        autoFocus = visible,
                        onOpen = expandFullscreen,
                        onClose = onClose
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreadBottomReplyBarHost(
    visibleFlow: MutableStateFlow<Boolean>,
    reducedMotion: Boolean,
    onHeightChanged: (Int) -> Unit,
    viewModel: ThreadViewModel,
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean,
    cookieNotes: Map<String, String>,
    onCookieSelect: (Int) -> Unit,
    editor: ReplyEditorState,
    onOpen: () -> Unit
) {
    // A pushed layer is still fully off-screen for its first layout and the following
    // frame. Mount the editor on that second frame, before the first visible translation.
    val transitionSettled = com.mioo.dao.ui.navigation.LocalPageTransitionSettled.current
    var mounted by remember { mutableStateOf(reducedMotion || transitionSettled()) }
    if (!mounted && !reducedMotion && !transitionSettled()) {
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            mounted = true
        }
        return
    }
    val density = LocalDensity.current
    var barHeightPx by remember { mutableIntStateOf(0) }
    val slideExtraPx = with(density) { 12.dp.roundToPx() }
    val slide = remember { Animatable(0f) }
    LaunchedEffect(visibleFlow, reducedMotion) {
        visibleFlow.collectLatest { visible ->
            val target = if (visible) 0f else 1f
            val durationMs = if (reducedMotion) 0 else replyBarSlideDurationMs(slide.value, target)
            if (durationMs <= 0) {
                slide.snapTo(target)
            } else {
                slide.animateTo(target, tween(durationMillis = durationMs, easing = FastOutSlowInEasing))
            }
        }
    }
    val offscreenState = remember { derivedStateOf { slide.value >= 0.998f } }
    val slidePx = barHeightPx + slideExtraPx
    val composerColor = readingComposerColor()
    val featherBrush = remember(composerColor) {
        Brush.verticalGradient(listOf(composerColor.copy(alpha = 0f), composerColor))
    }
    Column(
        modifier = Modifier
            .onSizeChanged {
                barHeightPx = it.height
                onHeightChanged(it.height)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, if (offscreenState.value) slidePx else 0)
                }
            }
            .graphicsLayer {
                val progress = slide.value.coerceIn(0f, 1f)
                translationY = if (offscreenState.value) 0f else slidePx * progress
            }
    ) {
        // Feather only the seam above the solid composer, never the input/tools.
        Box(
            Modifier.fillMaxWidth().height(10.dp).background(featherBrush)
        )
        // 底栏自己处理 ime / 导航条间距，避免整页 Scaffold 再垫一次。
        ReplyInputBar(
            viewModel = viewModel,
            cookies = cookies,
            confirmCookieBeforeSend = confirmCookieBeforeSend,
            cookieNotes = cookieNotes,
            selectedCookieIndex = selectedCookieIndex,
            onCookieSelect = onCookieSelect,
            editor = editor,
            onOpen = onOpen
        )
    }
}

@Composable
private fun ThreadCreatorFabHost(
    replySheetState: androidx.compose.runtime.State<ThreadReplySheet>,
    modifier: Modifier,
    enabled: Boolean,
    onOpen: () -> Unit
) {
    val reducedMotion = isReducedMotionEnabled()
    AnimatedVisibility(
        visible = replySheetState.value == ThreadReplySheet.NONE,
        enter = MiooMotion.softEnter(reducedMotion),
        exit = MiooMotion.softExit(reducedMotion),
        modifier = modifier
    ) {
        ReplyCreatorButton(modifier = Modifier, enabled = enabled, onOpen = onOpen)
    }
}

@Composable
private fun ThreadReplyOverlayHost(
    replySheetState: androidx.compose.runtime.MutableState<ThreadReplySheet>,
    reducedMotion: Boolean,
    viewModel: ThreadViewModel,
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean,
    cookieNotes: Map<String, String>,
    editor: ReplyEditorState
) {
    val isOpen = replySheetState.value == ThreadReplySheet.FULLSCREEN
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val page = if (dark) Color(0xFF0E1015) else Color(0xFFF0F1F4)
    AnimatedVisibility(
        visible = isOpen,
        modifier = Modifier.fillMaxSize().zIndex(1f),
        enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 12 },
        exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 12 }
    ) {
        // Keep the tap frame to a single solid backdrop; mount the composer tree on the next frame
        // while the sheet is still fading in so open_reply_editor stays under a 90Hz budget.
        var contentMounted by remember { mutableStateOf(reducedMotion) }
        LaunchedEffect(reducedMotion) {
            if (!contentMounted) {
                androidx.compose.runtime.withFrameNanos { }
                contentMounted = true
            }
        }
        if (contentMounted) {
            ReplyInputBar(
                viewModel = viewModel,
                cookies = cookies,
                selectedCookieIndex = selectedCookieIndex,
                confirmCookieBeforeSend = confirmCookieBeforeSend,
                cookieNotes = cookieNotes,
                onCookieSelect = viewModel::selectThreadCookie,
                editor = editor,
                fullScreen = true,
                onClose = {
                    viewModel.flushReplyDraft()
                    replySheetState.value = ThreadReplySheet.NONE
                }
            )
        } else {
            Box(Modifier.fillMaxSize().background(page))
        }
    }
}

@Composable
private fun NovelReaderOverlayHost(
    viewModel: ThreadViewModel,
    listUi: ThreadListUiState,
    totalServerPages: Int,
    initialPostId: String?,
    activeImageUrl: String?,
    referenceImageOpen: Boolean,
    replySheetState: androidx.compose.runtime.State<ThreadReplySheet>,
    showDoodlePad: Boolean,
    onOpenReply: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onAnchorChanged: (String?) -> Unit,
    onDismiss: (anchorPostId: String?) -> Unit
) {
    val refPopupState by viewModel.refPopupUiState.collectAsState()
    val hasOverlayOnTop = hasNovelReaderTopOverlay(
        hasActiveImage = activeImageUrl != null,
        referenceImageOpen = referenceImageOpen,
        hasRefPopup = refPopupState.refPostId != null,
        replySheetOpen = replySheetState.value != ThreadReplySheet.NONE,
        showDoodlePad = showDoodlePad
    )
    com.mioo.dao.ui.screens.thread.reader.NovelReaderOverlay(
        viewModel = viewModel,
        listUi = listUi,
        totalServerPages = totalServerPages,
        initialPostId = initialPostId,
        hasOverlayOnTop = hasOverlayOnTop,
        onOpenReply = onOpenReply,
        onQuoteClick = onQuoteClick,
        onImageClick = onImageClick,
        onAnchorChanged = onAnchorChanged,
        onDismiss = onDismiss
    )
}

@Composable
private fun ThreadRefPopupHost(
    viewModel: ThreadViewModel,
    onLocateFloor: (PostData) -> Unit,
    onImageClick: (String) -> Unit,
    onNavigateToThread: (String) -> Unit,
    onNumberClick: (PostData) -> Unit,
    onNumberLongClick: (PostData) -> Unit,
    onCardLongClick: (PostData) -> Unit,
    inlineCopyActive: Boolean,
    onExitInlineCopy: () -> Unit
) {
    val ref by viewModel.refPopupUiState.collectAsState()
    var pending by remember(ref.refPostId) { mutableStateOf<PostData?>(null) }
    RefPopup(
        postId = ref.refPostId,
        postData = ref.refPostData,
        isLoading = ref.isRefLoading,
        errorMessage = ref.refError,
        onLocateFloor = { post ->
            onExitInlineCopy()
            if (viewModel.needsUnfilteredLookup(post)) pending = post else onLocateFloor(post)
        },
        locating = ref.locating,
        locationError = ref.locationError,
        onCancelLocate = viewModel::cancelFloorLookup,
        onDismiss = remember(viewModel, onExitInlineCopy) {
            {
                onExitInlineCopy()
                viewModel.dismissRefPopup()
            }
        },
        canGoBack = ref.canGoBack,
        onBack = remember(viewModel, onExitInlineCopy) {
            {
                onExitInlineCopy()
                viewModel.popRefPopup()
            }
        },
        onQuoteClick = remember(viewModel, onExitInlineCopy) {
            { quoteNo: String ->
                onExitInlineCopy()
                viewModel.showRefPopup(quoteNo)
            }
        },
        onImageClick = onImageClick,
        onViewThreadClick = remember(viewModel, onNavigateToThread, onExitInlineCopy) {
            { threadId: String ->
                onExitInlineCopy()
                viewModel.dismissRefPopup()
                onNavigateToThread(threadId)
            }
        },
        currentThreadId = viewModel.threadId,
        onNumberClick = onNumberClick,
        onNumberLongClick = onNumberLongClick,
        onCardLongClick = onCardLongClick,
        inlineCopyActive = inlineCopyActive,
        onExitInlineCopy = onExitInlineCopy
    )
    pending?.let { target ->
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "临时查看完整讨论？",
            message = "当前筛选中没有这一楼。定位时会暂时取消筛选，返回原位置后恢复。屏蔽规则仍然生效。",
            confirmText = "定位原楼",
            onConfirm = { pending = null; onLocateFloor(target) },
            onDismiss = { pending = null }
        )
    }
}

/** Read only the thumbnail URLs requested by the prefetch window. */
internal class ThreadImageUrls(
    private val header: PostData?,
    private val rows: List<ReplyDisplayItem>,
    private val loading: Boolean
) : AbstractList<String?>() {
    private val offset = (if (loading) 1 else 0) + (if (header != null) 1 else 0)
    override val size: Int get() = rows.size + offset
    override fun get(index: Int): String? {
        if (index !in indices) throw IndexOutOfBoundsException()
        if (loading && index == 0) return null
        if (index < offset) return header?.imageUrl
        return rows[index - offset].postData.imageUrl
    }
}

private suspend fun prewarmThreadWindow(
    window: List<ReplyDisplayItem>,
    resolvedQuotesPerItem: List<List<PostData>>,
    inlineQuotesEnabled: Boolean,
    quoteLinkColor: Color,
    darkTheme: Boolean,
    dicePreset: DiceRulePreset?
) {
    for (i in window.indices) {
        kotlinx.coroutines.yield()
        val item = window[i]
        com.mioo.dao.ui.components.formatReadingHeaderTime(item.postData.createdAt)
        val quotes = resolvedQuotesPerItem.getOrNull(i).orEmpty()
        if (!inlineQuotesEnabled || quotes.isEmpty()) {
            HtmlParseCache.prewarm(
                listOf(item.postData.content),
                quoteLinkColor,
                darkTheme,
                dicePreset
            )
        } else {
            val blocks = com.mioo.dao.ui.components.ContentBlockSplitter.split(
                item.postData.content,
                quotes
            )
            val bodyChunks = ArrayList<String>(blocks.size)
            val quotePreviews = ArrayList<String>(quotes.size)
            for (block in blocks) {
                when (block) {
                    is com.mioo.dao.ui.components.PostContentBlock.Text -> {
                        bodyChunks.add(block.html)
                    }
                    is com.mioo.dao.ui.components.PostContentBlock.Quote -> {
                        val preview = com.mioo.dao.ui.components.trimQuotePreviewHtml(block.quote.content)
                        if (preview.isNotBlank()) quotePreviews.add(preview)
                    }
                }
            }
            if (bodyChunks.isNotEmpty()) {
                HtmlParseCache.prewarm(
                    bodyChunks,
                    quoteLinkColor,
                    darkTheme,
                    dicePreset
                )
            }
            if (quotePreviews.isNotEmpty()) {
                HtmlParseCache.prewarm(
                    quotePreviews,
                    quoteLinkColor,
                    darkTheme,
                    dicePreset,
                    compactBlankLines = true,
                    trimOuterWhitespace = true
                )
            }
        }
    }
}

@Composable
private fun ImeVisibilityTracker(onChanged: (Boolean) -> Unit) {
    val visible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    androidx.compose.runtime.SideEffect { onChanged(visible) }
}

@Composable
private fun ThreadForumSubtitle(
    fid: String?,
    resolveForumName: suspend (String?) -> String,
    subtitleColor: Color
) {
    if (fid.isNullOrBlank()) return
    val forumName by produceState<String?>(initialValue = null, key1 = fid) {
        value = resolveForumName(fid).takeIf { it.isNotBlank() }
    }
    val text = forumName ?: return
    val baseSubStyle = readingTextStyle(10f, 11f)
    val subStyle = remember(baseSubStyle) {
        baseSubStyle.copy(
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }
    Text(
        text = text,
        style = subStyle,
        color = subtitleColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ThreadPageSubtitle(
    currentScrollPage: androidx.compose.runtime.State<Int>,
    totalPages: Int,
    reducedMotion: Boolean,
    subtitleColor: Color
) {
    val baseSubStyle = readingTextStyle(10f, 11f)
    val subStyle = remember(baseSubStyle) {
        baseSubStyle.copy(
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }
    AnimatedContent(
        targetState = currentScrollPage.value to totalPages,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(1)) togetherWith fadeOut(tween(1))
            } else {
                val forward = targetState.first >= initialState.first
                val enter = slideInVertically(tween(280)) { it / 2 } +
                    fadeIn(tween(280))
                val exit = slideOutVertically(tween(280)) { -it / 2 } +
                    fadeOut(tween(280))
                val enterBack = slideInVertically(tween(280)) { -it / 2 } +
                    fadeIn(tween(280))
                val exitBack = slideOutVertically(tween(280)) { it / 2 } +
                    fadeOut(tween(280))
                if (forward) enter.togetherWith(exit) else enterBack.togetherWith(exitBack)
            }
        },
        label = "pageSubtitle"
    ) { (page, total) ->
        Text(
            text = "第 $page / $total 页",
            style = subStyle,
            color = subtitleColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ThreadPageJumpButtonHost(
    totalPages: Int,
    currentScrollPage: androidx.compose.runtime.State<Int>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onOpenInputDialog: () -> Unit,
    actionColors: com.mioo.dao.ui.components.HeaderActionColors
) {
    ThreadPageJumpButton(
        totalPages = totalPages,
        currentPage = currentScrollPage.value,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        onJumpToPage = onJumpToPage,
        onOpenInputDialog = onOpenInputDialog,
        actionColors = actionColors
    )
}

/**
 * 跳页入口：24dp 图标与搜索/收藏图标同基线；点击弹出滑块快捷跳页气泡。
 * 当前页常驻展示在顶栏 title 侧（currentScrollPage），不在此处堆叠文字。
 */
@Composable
private fun ThreadPageJumpButton(
    totalPages: Int,
    currentPage: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onOpenInputDialog: () -> Unit,
    actionColors: com.mioo.dao.ui.components.HeaderActionColors
) {
    // 拖动预览页码；每次打开气泡时重置为当前页
    var sliderPage by remember { mutableFloatStateOf(1f) }
    var anchorBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // 气泡进出场状态：关闭（点空白/返回/跳页）时保持 Popup 在组合里播完退场动画再卸载。
    // targetState 必须在组合期同步赋值——放进 LaunchedEffect 会晚一帧，重开时
    // currentState 残留 true 导致首帧满透明度闪现
    val bubbleVisible = remember { MutableTransitionState(false) }
    bubbleVisible.targetState = expanded
    val keepComposed = expanded || bubbleVisible.currentState != expanded
    LaunchedEffect(expanded) {
        if (expanded) sliderPage = currentPage.toFloat()
    }
    val previewPage = sliderPage.toInt().coerceIn(1, totalPages.coerceAtLeast(1))
    val reducedMotion = isReducedMotionEnabled()
    BackHandler(enabled = expanded) { onExpandedChange(false) }

    Box(modifier = Modifier.size(40.dp)) {
        IconButton(
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier
                .size(40.dp)
                .onGloballyPositioned { anchorBounds = it.boundsInWindow() }
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoStories,
                contentDescription = "跳转页码",
                modifier = Modifier.size(24.dp),
                tint = if (expanded) actionColors.activeAccentColor else actionColors.contentColor
            )
        }

        // Popup 独立窗口：不会被顶栏裁剪；位置按图标窗口坐标精确计算——
        // 右缘贴屏幕右边距、顶边在图标下方 8dp（与最初 DropdownMenu 的落点一致）
        if (keepComposed) {
            val density = LocalDensity.current
            val bounds = anchorBounds
            val marginPx = with(density) { 12.dp.roundToPx() }
            val bubbleWidthPx = with(density) { 244.dp.roundToPx() }
            val gapPx = with(density) { 8.dp.roundToPx() }
            val windowWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
            val desiredLeft = windowWidthPx - marginPx - bubbleWidthPx
            val desiredTop = (bounds?.bottom?.toInt() ?: 0) + gapPx
            val anchorOffset = if (bounds != null) {
                IntOffset(desiredLeft - bounds.left.toInt(), desiredTop - bounds.top.toInt())
            } else {
                IntOffset.Zero
            }
            Popup(
                alignment = Alignment.TopStart,
                offset = anchorOffset,
                onDismissRequest = { onExpandedChange(false) },
                properties = PopupProperties(focusable = true)
            ) {
                PopupSystemBackHandler(enabled = expanded, onBack = { onExpandedChange(false) })
                AnimatedVisibility(
                    visibleState = bubbleVisible,
                    enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.9f,
                        animationSpec = tween(180),
                        transformOrigin = TransformOrigin(1f, 0f)
                    ),
                    exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(180)) + scaleOut(
                        targetScale = 0.9f,
                        animationSpec = tween(180),
                        transformOrigin = TransformOrigin(1f, 0f)
                    )
                ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 6.dp,
                modifier = Modifier.width(244.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    // 第 1 行：步进器 + 可点击页码胶囊（点胶囊 = 精确输入）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                onJumpToPage(1)
                                sliderPage = 1f
                            },
                            enabled = currentPage > 1,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.FirstPage, contentDescription = "首页", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = {
                                onJumpToPage(currentPage - 1)
                                sliderPage = (currentPage - 1).toFloat()
                            },
                            enabled = currentPage > 1,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一页", modifier = Modifier.size(18.dp))
                        }
                        val highlight = previewPage != currentPage
                        Surface(
                            shape = CircleShape,
                            color = if (highlight) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            onClick = {
                                onExpandedChange(false)
                                onOpenInputDialog()
                            },
                            modifier = Modifier.height(32.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                AnimatedContent(
                                    targetState = previewPage,
                                    transitionSpec = {
                                        if (reducedMotion) {
                                            fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                                        } else {
                                            val forward = targetState >= initialState
                                            val enter = slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180))
                                            val exit = slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(180))
                                            val enterBack = slideInVertically(tween(180)) { -it / 2 } + fadeIn(tween(180))
                                            val exitBack = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(180))
                                            if (forward) enter.togetherWith(exit) else enterBack.togetherWith(exitBack)
                                        }
                                    },
                                    label = "capsulePage"
                                ) { page ->
                                    Text(
                                        text = "$page/$totalPages",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = if (highlight) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "手动输入页码",
                                    modifier = Modifier.size(11.dp),
                                    tint = if (highlight) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        FilledTonalIconButton(
                            onClick = {
                                onJumpToPage(currentPage + 1)
                                sliderPage = (currentPage + 1).toFloat()
                            },
                            enabled = currentPage < totalPages,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一页", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = {
                                onJumpToPage(totalPages)
                                sliderPage = totalPages.toFloat()
                            },
                            enabled = currentPage < totalPages,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.LastPage, contentDescription = "末页", modifier = Modifier.size(18.dp))
                        }
                    }

                    // 第 2 行：紧凑滑块（拖动预览，松手跳页并收起）
                    Slider(
                        value = sliderPage,
                        onValueChange = { sliderPage = it },
                    onValueChangeFinished = {
                        onExpandedChange(false)
                        val target = sliderPage.toInt().coerceIn(1, totalPages)
                        if (target != currentPage) {
                            onJumpToPage(target)
                        }
                    },
                        valueRange = 1f..totalPages.toFloat().coerceAtLeast(1f),
                        steps = if (totalPages in 3..20) totalPages - 2 else 0,
                        modifier = Modifier.height(32.dp)
                    )
                }
            }
                }
            }
        }
    }
}


/**
 * Single reply row: only recomposes when this item's data or its observed quote keys change.
 */
private class ReplyRowActionHolder(var item: ReplyDisplayItem)

private val EmptyStablePostList = StablePostList(emptyList())

@Composable
private fun Modifier.floorHighlight(visible: Boolean): Modifier {
    if (!visible) return this
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    return drawWithContent {
        drawContent()
        drawRoundRect(tint, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()))
    }
}

@Composable
private fun ThreadReplyRow(
    item: ReplyDisplayItem,
    highlighted: Boolean,
    resolveQuotePost: (String) -> androidx.compose.runtime.State<com.mioo.dao.ui.components.PostData?>,
    inlineQuotesEnabled: Boolean,
    currentThreadId: String,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onViewThreadClick: (String) -> Unit,
    onCardClick: () -> Unit,
    onRequestQuote: (String) -> Unit,
    onCopyNumber: (String) -> Unit,
    onOpenActions: (ReplyDisplayItem) -> Unit,
    retireStage: () -> Int
) {
    val retireThreshold = when (Math.floorMod(item.id, 3L).toInt()) {
        0 -> 2
        1 -> 3
        else -> 4
    }
    if (retireStage() >= retireThreshold) return
    val quotedPostsData = when {
        !inlineQuotesEnabled || item.quoteIds.isEmpty() -> EmptyStablePostList
        item.quoteIds.size == 1 -> {
            val quoteId = item.quoteIds[0]
            val slot = remember(quoteId, resolveQuotePost) { resolveQuotePost(quoteId) }
            val resolved = slot.value ?: remember(quoteId) { com.mioo.dao.ui.components.pendingInlineQuote(quoteId) }
            remember(resolved) { StablePostList(listOf(resolved)) }
        }
        else -> {
            val quoteIds = item.quoteIds
            val slots = remember(quoteIds, resolveQuotePost) {
                Array(quoteIds.size) { idx -> resolveQuotePost(quoteIds[idx]) }
            }
            val placeholders = remember(quoteIds) {
                Array(quoteIds.size) { idx -> com.mioo.dao.ui.components.pendingInlineQuote(quoteIds[idx]) }
            }
            val derived by remember(slots, placeholders) {
                derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) {
                    StablePostList(
                        List(slots.size) { idx ->
                            slots[idx].value ?: placeholders[idx]
                        }
                    )
                }
            }
            derived
        }
    }

    val actionHolder = remember { ReplyRowActionHolder(item) }
    actionHolder.item = item
    val onQuoteThis = remember(actionHolder, onRequestQuote) { { onRequestQuote(actionHolder.item.idStr) } }
    val onCopyNumberThis = remember(actionHolder, onCopyNumber) { { onCopyNumber(actionHolder.item.idStr) } }
    val onLongClickThis = remember(actionHolder, onOpenActions) { { onOpenActions(actionHolder.item) } }

    ReplyCard(
        postData = item.postData,
        modifier = Modifier.floorHighlight(highlighted),
        onQuoteClick = onQuoteClick,
        onImageClick = onImageClick,
        onCardClick = onCardClick,
        onCardLongClick = onLongClickThis,
        onNumberClick = onQuoteThis,
        onNumberLongClick = onCopyNumberThis,
        quotedPosts = quotedPostsData,
        onViewThreadClick = onViewThreadClick,
        currentThreadId = currentThreadId
    )
}

@Composable
private fun PostActionDialog(
    title: String,
    onDismiss: () -> Unit,
    onQuote: () -> Unit,
    onBlockThread: () -> Unit,
    onBlockUser: () -> Unit,
    onCopy: () -> Unit,
    onReport: () -> Unit,
    blockThreadLabel: String,
    blockUserLabel: String,
    onSaveFloor: (() -> Unit)? = null,
    onShareCard: (() -> Unit)? = null
) {
    com.mioo.dao.ui.components.PostActionSheet(
        title = title,
        onDismiss = onDismiss,
        actions = buildList {
            add(com.mioo.dao.ui.components.PostAction("引用回复", com.mioo.dao.ui.components.PostActionIcons.quote, onClick = onQuote))
            if (onSaveFloor != null) add(com.mioo.dao.ui.components.PostAction("收藏这一楼", Icons.Default.BookmarkBorder, onClick = onSaveFloor))
            if (onShareCard != null) add(com.mioo.dao.ui.components.PostAction("生成分享卡片", com.mioo.dao.ui.components.PostActionIcons.share, onClick = onShareCard))
            add(com.mioo.dao.ui.components.PostAction(blockThreadLabel, com.mioo.dao.ui.components.PostActionIcons.block, true, onBlockThread))
            add(com.mioo.dao.ui.components.PostAction(blockUserLabel, com.mioo.dao.ui.components.PostActionIcons.blockUser, true, onBlockUser))
            add(com.mioo.dao.ui.components.PostAction("复制文本", com.mioo.dao.ui.components.PostActionIcons.copy, onClick = onCopy))
            add(com.mioo.dao.ui.components.PostAction("举报", com.mioo.dao.ui.components.PostActionIcons.report, true, onReport))
        }
    )
}

/**
 * 串内举报对话框：把 >>No.<被举报楼层> 的引用 + 说明文字作为新串发到值班室（fid=18）。
 */
@Composable
private fun ReportDialog(
    cookies: List<String>,
    selectedCookieIndex: Int,
    targetNo: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (title: String, content: String, cookie: String?) -> Unit
) {
    var titleText by remember { mutableStateOf("") }
    // 预填对被举报楼层的引用；换目标楼层时重置预填内容
    var contentText by remember(targetNo) { mutableStateOf(">>No.$targetNo\n") }
    // 对话框局部饼干选择：不改串级/全局选中
    var reportCookieIndex by remember(selectedCookieIndex) { mutableIntStateOf(selectedCookieIndex) }
    var cookieMenuExpanded by remember { mutableStateOf(false) }

    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialogHost(
            title = "举报",
            onDismiss = onDismiss
        ) { dismiss, dismissThen ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("标题") },
                    singleLine = true,
                    shape = MiuixCardShapes.radius12,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contentText,
                    onValueChange = { contentText = it },
                    label = { Text("内容") },
                    minLines = 4,
                    shape = MiuixCardShapes.radius12,
                    modifier = Modifier.fillMaxWidth()
                )
                CookieSelector(
                    cookies = cookies,
                    selectedIndex = reportCookieIndex,
                    expanded = cookieMenuExpanded,
                    onExpandedChange = { cookieMenuExpanded = it },
                    onSelect = { reportCookieIndex = it }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MiuixTextButton(
                        text = "取消",
                        onClick = dismiss,
                        modifier = Modifier.weight(1f),
                        cornerRadius = 16.dp,
                        insideMargin = PaddingValues(vertical = 13.dp),
                        colors = MiuixButtonDefaults.textButtonColors()
                    )
                    MiuixTextButton(
                        text = "发送",
                        onClick = {
                            dismissThen {
                                onSubmit(titleText, contentText, cookies.getOrNull(reportCookieIndex))
                            }
                        },
                        enabled = contentText.isNotBlank() && !isSubmitting,
                        modifier = Modifier.weight(1f),
                        cornerRadius = 16.dp,
                        insideMargin = PaddingValues(vertical = 13.dp),
                        colors = MiuixButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
        return
    }

    DaoAnimatedAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("举报") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contentText,
                    onValueChange = { contentText = it },
                    label = { Text("内容") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                // Cookie selector
                CookieSelector(
                    cookies = cookies,
                    selectedIndex = reportCookieIndex,
                    expanded = cookieMenuExpanded,
                    onExpandedChange = { cookieMenuExpanded = it },
                    onSelect = { reportCookieIndex = it }
                )
            }
        },
        confirmButton = { dismiss ->
            Button(
                onClick = { dismiss { onSubmit(titleText, contentText, cookies.getOrNull(reportCookieIndex)) } },
                enabled = contentText.isNotBlank() && !isSubmitting
            ) {
                Text("发送")
            }
        },
        dismissButton = { dismiss ->
            TextButton(onClick = { dismiss(null) }) {
                Text("取消")
            }
        }
    )
}

/**
 * Owns [ThreadViewModel.composerState] collection so keystrokes never invalidate
 * the parent [ThreadScreen] composition scope / LazyColumn.
 */
internal sealed interface QuickBookmarkAction {
    data object PromptAddSubscription : QuickBookmarkAction
    data object OpenMenu : QuickBookmarkAction
    data class SaveToFolder(val folder: com.mioo.dao.data.model.FeedFolder) : QuickBookmarkAction
    data class RemoveFromFolder(val folder: com.mioo.dao.data.model.FeedFolder) : QuickBookmarkAction
}

internal fun resolveQuickBookmarkAction(
    feedFolders: List<com.mioo.dao.data.model.FeedFolder>,
    cloudFolderUuids: Set<String>,
    defaultFolderUuid: String?,
    hasFailedRemovals: Boolean
): QuickBookmarkAction {
    if (hasFailedRemovals) return QuickBookmarkAction.OpenMenu
    if (feedFolders.isEmpty()) {
        return if (cloudFolderUuids.isNotEmpty()) QuickBookmarkAction.OpenMenu
        else QuickBookmarkAction.PromptAddSubscription
    }
    if (feedFolders.size == 1) {
        val only = feedFolders.first()
        return if (only.uuid in cloudFolderUuids) QuickBookmarkAction.RemoveFromFolder(only)
        else QuickBookmarkAction.SaveToFolder(only)
    }
    val defaultFolder = defaultFolderUuid?.let { id -> feedFolders.firstOrNull { it.uuid == id } }
        ?: return QuickBookmarkAction.OpenMenu
    return when {
        cloudFolderUuids.isEmpty() -> QuickBookmarkAction.SaveToFolder(defaultFolder)
        cloudFolderUuids == setOf(defaultFolder.uuid) -> QuickBookmarkAction.RemoveFromFolder(defaultFolder)
        else -> QuickBookmarkAction.OpenMenu
    }
}

internal fun shouldRevealReadingList(
    readingListReady: Boolean,
    hasRevealedCurrentContent: Boolean,
    pendingScrollIndex: Int?,
    userMovedDuringRestore: Boolean
): Boolean = readingListReady && (
    hasRevealedCurrentContent || pendingScrollIndex == null || userMovedDuringRestore
)

internal fun shouldShowThreadLoadingSpinner(
    retireListRemoved: Boolean,
    hasThread: Boolean,
    isLoading: Boolean,
    hasError: Boolean,
    readingListReady: Boolean
): Boolean {
    if (retireListRemoved) return false
    if (!hasThread) return isLoading && !hasError
    return !readingListReady
}

internal fun shouldHandleThreadSearchBack(
    isSearchMode: Boolean,
    hasBlockingOverlay: Boolean
): Boolean = isSearchMode && !hasBlockingOverlay

internal fun shouldAllowCompactReplyOverlay(
    enableCreatorMode: Boolean,
    novelReaderOpen: Boolean
): Boolean = enableCreatorMode || novelReaderOpen

internal fun hasNovelReaderTopOverlay(
    hasActiveImage: Boolean,
    referenceImageOpen: Boolean,
    hasRefPopup: Boolean,
    replySheetOpen: Boolean,
    showDoodlePad: Boolean
): Boolean = hasActiveImage || referenceImageOpen || hasRefPopup || replySheetOpen || showDoodlePad

@Composable
private fun ReplyInputBar(
    viewModel: ThreadViewModel,
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean,
    cookieNotes: Map<String, String>,
    onCookieSelect: (Int) -> Unit,
    editor: ReplyEditorState,
    fullScreen: Boolean = false,
    compactSheet: Boolean = false,
    dismissible: Boolean = false,
    autoFocus: Boolean = false,
    onOpen: () -> Unit = {},
    onClose: () -> Unit = {}
) {
    val composerState by viewModel.composerState.collectAsState()
    val context = LocalContext.current
    ReplyInputArea(
        replyText = composerState.replyText,
        quotedPostNo = composerState.quotedPostNo,
        cookies = cookies,
        selectedCookieIndex = selectedCookieIndex,
        confirmCookieBeforeSend = confirmCookieBeforeSend,
        cookieNotes = cookieNotes,
        isReplying = composerState.isReplying,
        replyError = composerState.replyError,
        onCookieSelect = onCookieSelect,
        onReplyTextChange = remember(viewModel) { { text: String -> viewModel.updateReplyText(text) } },
        onCancelQuote = remember(viewModel) { { viewModel.setQuotedPost(null) } },
        editorState = editor,
        fullScreen = fullScreen,
        compactSheet = compactSheet,
        dismissible = dismissible,
        autoFocus = autoFocus,
        onOpen = onOpen,
        onClose = onClose,
        title = composerState.title,
        name = composerState.name,
        threadId = viewModel.threadId,
        onIdentityChange = viewModel::updateReplyIdentity,
        loadingDraft = composerState.loadingDraft,
        onBeginEditing = viewModel::beginReplyEditing,
        onSend = { file, cookie ->
            viewModel.submitReply(imageFile = file, cookieOverride = cookie) {
                Toast.makeText(context, "回复发送成功", Toast.LENGTH_SHORT).show()
                editor.attachment.value = null
                editor.text.value = TextFieldValue()
                editor.clearHistory()
                if (fullScreen || dismissible) onClose()
            }
        }
    )
}

@Composable
private fun ReplyCreatorButton(
    modifier: Modifier,
    enabled: Boolean,
    onOpen: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, MiooMotion.ScalePress, enabled = enabled)
    if (isMiuix) {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Box(
            modifier = modifier
                .size(56.dp)
                .graphicsPressScale(pressScale)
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
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onOpen
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = HyperIcons.ComposePen,
                contentDescription = "写回复",
                tint = Color.White,
                modifier = Modifier.size(23.dp)
            )
        }
        return
    }
    Surface(
        onClick = onOpen,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.size(56.dp).graphicsPressScale(pressScale),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Edit, contentDescription = "写回复", modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun ThreadTail(
    checking: Boolean,
    message: String?,
    enabled: Boolean,
    reducedMotion: Boolean,
    onRefresh: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val haptic = LocalHapticFeedback.current
    val rotation = if (checking && !reducedMotion) {
        val angle by rememberInfiniteTransition(label = "追更")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart),
                label = "刷新图标")
        angle
    } else 0f
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val lineColor = if (isMiuix) MiuixTheme.colorScheme.dividerLine else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        HorizontalDivider(Modifier.weight(1f), thickness = 0.5.dp, color = lineColor)
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRefresh()
            },
            enabled = enabled,
            shape = if (isMiuix) MiuixCardShapes.radius14 else RoundedCornerShape(24.dp),
            color = if (isMiuix) MiuixTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Row(
                Modifier
                    .animateContentSize(if (reducedMotion) snap() else MiooMotion.softSpring())
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Refresh, null, Modifier.size(14.dp).rotate(rotation))
                Text(if (checking) "正在检查新回复" else message ?: "没有更多了 · 点击刷新",
                    style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        HorizontalDivider(Modifier.weight(1f), thickness = 0.5.dp, color = lineColor)
    }
}
