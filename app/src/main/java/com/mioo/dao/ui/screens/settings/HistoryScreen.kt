package com.mioo.dao.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mioo.dao.data.local.HistoryType
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.components.HtmlContent
import com.mioo.dao.ui.components.HtmlParseCache
import com.mioo.dao.ui.components.LocalDicePreset
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.ReadingIdentity
import com.mioo.dao.ui.components.ImageViewer
import androidx.compose.foundation.border
import com.mioo.dao.ui.components.ListThumbAsyncImage
import com.mioo.dao.ui.components.ListThumbImage
import com.mioo.dao.ui.components.PrefetchListImages
import com.mioo.dao.ui.components.formatReadingTimestamp
import com.mioo.dao.ui.components.catchRunningFling
import com.mioo.dao.ui.components.elasticEdgeBounce
import com.mioo.dao.ui.components.pagerHorizontalSwipeArbitration
import com.mioo.dao.ui.components.slowFlingClick
import com.mioo.dao.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    onNavigateToThread: (String) -> Unit,
    onImageViewerOpenChange: (Boolean) -> Unit = {},
    isActiveTab: () -> Boolean = { true },
    reducedMotion: Boolean = isReducedMotionEnabled(),
    viewModel: HistoryViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val types = remember { HistoryType.values() }
    val initialType by viewModel.initialType.collectAsState()
    val restoredType = initialType ?: return
    val pager = rememberPagerState(initialPage = types.indexOf(restoredType).coerceAtLeast(0)) { types.size }
    val listStates = types.associateWith { entry ->
        val prefetchStrategy = remember(entry) {
            com.mioo.dao.ui.components.ListPrefetchStrategy(aheadCount = 2)
        }
        rememberSaveable(
            entry.name,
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
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { viewModel.saveSelectedType(types[it]) }
    }
    val type = types[pager.targetPage]
    val query by viewModel.query(type).collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    val showSearch = searching || query.isNotEmpty()
    var clearType by remember { mutableStateOf<HistoryType?>(null) }
    var deleteItem by remember { mutableStateOf<HistoryItem?>(null) }
    var image by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var pageSwitchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val searchFocus = remember { FocusRequester() }
    var searchFocusPending by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun closeSearch() {
        searchFocusPending = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        viewModel.setQuery(type, "")
        searching = false
    }
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(image) { onImageViewerOpenChange(image != null) }
    DisposableEffect(Unit) { onDispose { onImageViewerOpenChange(false) } }
    BackHandler(enabled = showSearch && image == null && clearType == null && deleteItem == null && isActiveTab()) {
        closeSearch()
    }

    Box(modifier.fillMaxSize().background(readingBackground())) {
        val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
        val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null
        Scaffold(
            containerColor = readingBackground(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (isMiuix) {
                    AnimatedContent(
                        targetState = showSearch,
                        transitionSpec = {
                            fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                                fadeOut(tween(if (reducedMotion) 0 else 130))
                        },
                        label = "miuixHistoryTopBar"
                    ) { active ->
                        if (!active) {
                            com.mioo.dao.ui.designsystem.DaoLargeTopBar(
                                title = "历史",
                                scrollBehavior = miuixScrollBehavior,
                                actions = {
                                    top.yukonga.miuix.kmp.basic.IconButton(onClick = {
                                        searchFocusPending = true
                                        searching = true
                                    }) {
                                        Icon(
                                            imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Search,
                                            contentDescription = "搜索历史",
                                            modifier = Modifier.size(21.dp),
                                            tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                        )
                                    }
                                    top.yukonga.miuix.kmp.basic.IconButton(onClick = {
                                        viewModel.refresh(type)
                                        scope.launch { listStates[type]?.scrollToItem(0) }
                                    }) {
                                        Icon(
                                            imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Refresh,
                                            contentDescription = "刷新${type.label}",
                                            modifier = Modifier.size(21.dp),
                                            tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                        )
                                    }
                                    top.yukonga.miuix.kmp.basic.IconButton(onClick = { clearType = type }) {
                                        Icon(
                                            imageVector = com.mioo.dao.ui.designsystem.HyperIcons.Trash,
                                            contentDescription = "清空${type.label}",
                                            modifier = Modifier.size(21.dp),
                                            tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                        )
                                    }
                                },
                                materialContainerColor = readingTopBarColor(),
                                largeMaterialTitle = true
                            )
                        } else {
                            com.mioo.dao.ui.designsystem.DaoMiuixSearchTopBar(
                                value = query,
                                onValueChange = { viewModel.setQuery(type, it) },
                                placeholder = "搜索${type.label}",
                                onCancel = { closeSearch() },
                                focusRequester = searchFocus,
                                onInputPositioned = {
                                    if (searchFocusPending) {
                                        searchFocusPending = false
                                        searchFocus.requestFocus()
                                    }
                                },
                                onSearch = {
                                    focusManager.clearFocus(force = true)
                                    keyboard?.hide()
                                },
                                containerColor = readingTopBarColor()
                            )
                        }
                    }
                } else {
                TopAppBar(
                    title = {
                        AnimatedContent(targetState = showSearch, transitionSpec = {
                            fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith fadeOut(tween(if (reducedMotion) 0 else 130))
                        }, label = "historySearch") { active ->
                        if (active) TextField(
                            value = query, onValueChange = { viewModel.setQuery(type, it) },
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                                .onGloballyPositioned {
                                    // Scaffold subcomposes its top bar during layout. Request
                                    // focus only after this TextField and its target are attached.
                                    if (searchFocusPending) {
                                        searchFocusPending = false
                                        searchFocus.requestFocus()
                                    }
                                }, singleLine = true,
                            placeholder = { Text("搜索${type.label}") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                            )
                        ) else Text("历史", style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.125f), fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            if (showSearch) closeSearch()
                            else {
                                searchFocusPending = true
                                searching = true
                            }
                        }) {
                            Crossfade(
                                targetState = showSearch,
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "historySearchToggle"
                            ) { active ->
                                Icon(if (active) Icons.Default.Close else Icons.Default.Search, contentDescription = if (active) "关闭搜索" else "搜索历史")
                            }
                        }
                        AnimatedVisibility(
                            visible = !showSearch,
                            enter = MiooMotion.softEnter(reducedMotion),
                            exit = MiooMotion.softExit(reducedMotion)
                        ) {
                            IconButton(onClick = {
                                viewModel.refresh(type)
                                scope.launch { listStates[type]?.scrollToItem(0) }
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = "刷新${type.label}")
                            }
                        }
                        IconButton(onClick = { clearType = type }) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "清空${type.label}")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = readingTopBarColor())
                )
                }
            },
            snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding().padding(bottom = 104.dp)) }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                if (isMiuix) {
                    val capsuleShape = remember { top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape(17.dp) }
                    val indicatorShape = remember { top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape(14.dp) }
                    val activePageState by viewModel.pageState(type).collectAsState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp)
                            .height(34.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(198.dp)
                                .height(34.dp)
                                .clip(capsuleShape)
                                .background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f))
                                .padding(3.dp)
                        ) {
                            val pageOffset = (pager.currentPage + pager.currentPageOffsetFraction)
                                .coerceIn(0f, (types.size - 1).toFloat())
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .fillMaxHeight()
                                    .graphicsLayer { translationX = pageOffset * 64.dp.toPx() }
                                    .clip(indicatorShape)
                                    .background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface)
                                    .border(
                                        0.5.dp,
                                        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.65f),
                                        indicatorShape
                                    )
                            )
                            Row(modifier = Modifier.fillMaxSize()) {
                                types.forEachIndexed { index, entry ->
                                    val selected = pager.targetPage == index
                                    val slotInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val shortLabel = when (entry) {
                                        HistoryType.BROWSE -> "浏览"
                                        HistoryType.REPLY -> "发言"
                                        HistoryType.NEW_THREAD -> "发串"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .fillMaxHeight()
                                            .semantics { contentDescription = entry.label }
                                            .clickable(
                                                interactionSource = slotInteraction,
                                                indication = null
                                            ) {
                                                if (!selected) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    pageSwitchJob?.cancel()
                                                    pageSwitchJob = scope.launch {
                                                        pager.animateScrollToPage(
                                                            index,
                                                            animationSpec = if (reducedMotion) {
                                                                snap()
                                                            } else {
                                                                tween(260, easing = FastOutSlowInEasing)
                                                            }
                                                        )
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val tabTextColor by animateColorAsState(
                                            targetValue = if (selected) {
                                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant
                                            },
                                            animationSpec = MiooMotion.colorTween(reducedMotion),
                                            label = "miuixHistoryTabText"
                                        )
                                        Text(
                                            text = shortLabel,
                                            color = tabTextColor,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (activePageState.loaded && activePageState.items.isNotEmpty()) {
                            Text(
                                text = "${activePageState.items.size} 条",
                                fontSize = 12.sp,
                                color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEachIndexed { index, entry ->
                        val selected = pager.targetPage == index
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "md3HistoryTabBg"
                        )
                        val chipLabel by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "md3HistoryTabLabel"
                        )
                        Surface(onClick = {
                            if (!selected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pageSwitchJob?.cancel()
                                pageSwitchJob = scope.launch {
                                    pager.animateScrollToPage(
                                        index,
                                        animationSpec = if (reducedMotion) snap() else tween(260, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }, shape = CircleShape, color = chipBg) {
                            Text(entry.label, Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                color = chipLabel,
                                fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false)
                        }
                    }
                }
                }

                val pagerTouchGuard = com.mioo.dao.ui.components.rememberTouchGuardConfiguration(
                    com.mioo.dao.ui.components.LocalScrollTouchGuardEnabled.current
                )
                CompositionLocalProvider(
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
                            currentListState = { listStates[types.getOrNull(pager.currentPage)] },
                            scope = scope
                        ),
                    key = { types[it].name }
                ) { page ->
                    val category = types[page]
                    val sharedStyles = LocalReadingCardStyles.current
                    val quoteColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
                    val dark = sharedStyles?.darkTheme ?: (MaterialTheme.colorScheme.background.luminance() < 0.5f)
                    val dicePreset = LocalDicePreset.current
                    val pageState by viewModel.pageState(category).collectAsState()
                    val list = listStates.getValue(category)
                    val latestIsActiveTab = rememberUpdatedState(isActiveTab)
                    LaunchedEffect(category) {
                        viewModel.ensureLoaded(category)
                    }
                    LaunchedEffect(category, pager, page, list) {
                        snapshotFlow { latestIsActiveTab.value() && pager.settledPage == page }
                            .distinctUntilChanged()
                            .collectLatest { active ->
                                if (!active) return@collectLatest
                                val wasAtTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
                                val prevTopId = viewModel.pageState(category).value.items.firstOrNull()?.id
                                viewModel.refreshOnVisible(category)
                                if (wasAtTop && prevTopId != null) {
                                    val updated = withTimeoutOrNull(1_500) {
                                        viewModel.pageState(category).first { state ->
                                            state.loaded && !state.isRefreshing && shouldScrollHistoryToTop(prevTopId, state.items)
                                        }
                                    }
                                    val prevIndexAfter = updated?.items?.indexOfFirst { it.id == prevTopId } ?: -1
                                    if (prevIndexAfter > 0) {
                                        val shifted = withTimeoutOrNull(500) {
                                            snapshotFlow {
                                                list.firstVisibleItemIndex == prevIndexAfter &&
                                                    list.firstVisibleItemScrollOffset == 0
                                            }.first { it }
                                        }
                                        if (shifted == true && !list.isScrollInProgress) {
                                            list.scrollToItem(0)
                                        }
                                    }
                                }
                            }
                    }
                    LaunchedEffect(category, pageState.loaded, pageState.items, list, quoteColor, dark, dicePreset) {
                        if (category != HistoryType.BROWSE || !pageState.loaded || pageState.items.isEmpty()) {
                            return@LaunchedEffect
                        }
                        snapshotFlow {
                            (list.firstVisibleItemIndex / 4) to pageState.items.size
                        }
                            .distinctUntilChanged()
                            .collectLatest { (batch, _) ->
                                val items = pageState.items
                                val start = (batch * 4 - 2).coerceAtLeast(0)
                                val end = (start + 24).coerceAtMost(items.size)
                                if (start >= end) return@collectLatest
                                val htmls = items.subList(start, end).map { it.content }
                                withContext(Dispatchers.Default) {
                                    HtmlParseCache.prewarm(
                                        htmlList = htmls,
                                        quoteLinkColor = quoteColor,
                                        darkTheme = dark,
                                        dicePreset = dicePreset,
                                        compactBlankLines = true
                                    )
                                }
                            }
                    }
                    val recordsLoaded = pageState.loaded
                    val readyRecords = pageState.items
                    val categoryQuery by viewModel.query(category).collectAsState()
                    var previousQuery by rememberSaveable(category.name) { mutableStateOf(categoryQuery) }
                    LaunchedEffect(categoryQuery) {
                        if (previousQuery != categoryQuery) { list.scrollToItem(0); previousQuery = categoryQuery }
                    }
                    if (!recordsLoaded) {
                        Box(
                            Modifier.fillMaxSize().padding(bottom = 104.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.2.dp,
                                color = if (isMiuix) {
                                    top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    } else if (readyRecords.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(bottom = 104.dp), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                if (isMiuix) {
                                    val (emptyIcon, emptyTint) = when (category) {
                                        HistoryType.BROWSE -> com.mioo.dao.ui.designsystem.HyperIcons.HistoryOutline to
                                            top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer
                                        HistoryType.REPLY -> com.mioo.dao.ui.designsystem.HyperIcons.CommentBubble to Color(0xFF1FB86A)
                                        HistoryType.NEW_THREAD -> com.mioo.dao.ui.designsystem.HyperIcons.ComposePen to Color(0xFF5856D6)
                                    }
                                    com.mioo.dao.ui.designsystem.HyperGlassIconBadge(
                                        icon = emptyIcon,
                                        tint = emptyTint,
                                        isDark = dark,
                                        badgeSize = 52.dp,
                                        iconSize = 26.dp
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = when {
                                            categoryQuery.isNotBlank() -> "没有匹配的记录"
                                            category == HistoryType.BROWSE -> "一张白纸，去岛上逛逛吧 ( ﾟ∀。)"
                                            else -> "暂无${category.label}"
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                    if (categoryQuery.isBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (category == HistoryType.BROWSE) {
                                                "看过的串会自动记在这里，长按可删除"
                                            } else {
                                                "发出的回复与新串会记在这里，长按可删除"
                                            },
                                            fontSize = 13.sp,
                                            color = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackgroundVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                } else {
                                    Text(
                                        when {
                                            categoryQuery.isNotBlank() -> "没有匹配的记录"
                                            category == HistoryType.BROWSE -> "一张白纸，去岛上逛逛吧 ( ﾟ∀。)"
                                            else -> "暂无${category.label}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (categoryQuery.isBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (category == HistoryType.BROWSE) {
                                                "看过的串会自动记在这里，长按可删除"
                                            } else {
                                                "发出的回复与新串会记在这里，长按可删除"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    } else if (readyRecords.isNotEmpty()) {
                        val initialViewport = com.mioo.dao.ui.components.rememberInitialListViewport(true)
                        val responsiveFling = com.mioo.dao.ui.components.rememberResponsiveListFling()
                        val emptyQuoteClick = remember { { _: String -> } }
                        val openImage = remember { { url: String -> image = url } }
                        val prefetchUrls = remember(readyRecords) { readyRecords.map { it.image } }
                        PrefetchListImages(
                            imageUrls = prefetchUrls,
                            listState = list,
                            sizePx = ListThumbImage.SIZE_PX,
                            ahead = 2,
                            initialDelayMs = 450,
                            enabled = isActiveTab() && page == pager.currentPage
                        )
                        LazyColumn(
                            state = list,
                            flingBehavior = responsiveFling,
                            userScrollEnabled = initialViewport.ready,
                            modifier = Modifier
                                .fillMaxSize()
                                .catchRunningFling(responsiveFling)
                                .then(
                                    if (miuixScrollBehavior != null) {
                                        Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                                    } else {
                                        Modifier
                                    }
                                )
                                .elasticEdgeBounce(listState = list, enableTop = true, enableBottom = true)
                                .then(initialViewport.modifier),
                            contentPadding = PaddingValues(
                                start = if (isMiuix) 16.dp else 12.dp,
                                end = if (isMiuix) 16.dp else 12.dp,
                                top = 4.dp,
                                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                readyRecords,
                                key = { it.id },
                                contentType = { if (it.image != null) "${it.type.name}_IMG" else it.type.name }
                            ) { entry ->
                                val onClick = remember(entry, viewModel, onNavigateToThread) {
                                    { viewModel.open(entry, onNavigateToThread) }
                                }
                                val onLongClick = remember(entry) { { deleteItem = entry } }
                                HistoryCard(
                                    entry,
                                    onClick = onClick,
                                    onLongClick = onLongClick,
                                    onImageClick = openImage,
                                    emptyQuoteClick = emptyQuoteClick,
                                    showImage = initialViewport.ready,
                                    modifier = Modifier.slowFlingClick(responsiveFling, onClick)
                                )
                            }
                        }
                    }
                }
                }
            }
        }
        image?.let { ImageViewer(imageUrl = it, onDismiss = { image = null }) }
    }

    clearType?.let { category ->
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "清空${category.label}？",
            message = "将删除这一分类下的全部记录，其他历史分类不受影响。",
            confirmText = "清空",
            destructive = true,
            onDismiss = { clearType = null },
            onConfirm = { viewModel.clear(category) }
        )
    }
    deleteItem?.let { entry ->
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "删除这条历史？",
            message = "仅删除本地记录，原串和已发送的内容会保留。",
            confirmText = "删除",
            destructive = true,
            onDismiss = { deleteItem = null },
            onConfirm = { viewModel.delete(entry) }
        )
    }
}

private val collapseBlankLinesRegex = Regex("(\\r?\\n\\s*){2,}")
private val HistoryCardShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryCard(
    item: HistoryItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onImageClick: (String) -> Unit,
    emptyQuoteClick: (String) -> Unit,
    showImage: Boolean = true,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val cardBg = sharedStyles?.cardColor ?: readingCardColor()
    val border = sharedStyles?.cardBorder ?: com.mioo.dao.ui.theme.readingCardBorder()
    val meta = sharedStyles?.metaStyle ?: readingMetaStyle()
    val bodyStyle = sharedStyles?.compactBodyMediumStyle ?: com.mioo.dao.ui.theme.readingCompactBodyStyle()
    val date = remember(item.timestamp) { formatReadingTimestamp(item.timestamp, includeSeconds = false) }
    val identityPost = remember(item.threadId, item.cookieHash) {
        PostData(
            id = item.threadId.orEmpty(),
            userId = item.cookieHash.ifBlank { "未记录饼干" },
            createdAt = "",
            content = "",
            isPo = false,
            isAdmin = item.cookieHash.equals("Admin", ignoreCase = true)
        )
    }
    val isMiuixHistory = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val cardShape = if (isMiuixHistory) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else HistoryCardShape
    val cardInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(cardBg, cardShape)
            .let { if (border != null) it.border(border, cardShape) else it }
            .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ReadingIdentity(identityPost)
                if (item.type == HistoryType.NEW_THREAD) { Spacer(Modifier.width(4.dp)); HistoryPill("PO") }
                Spacer(Modifier.width(6.dp))
                HistoryPill(item.forumName)
                Text(" · $date", modifier = Modifier.weight(1f), style = meta,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.6f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Text(item.threadId?.let { "No.$it" } ?: "串号确认中", style = meta, maxLines = 1, softWrap = false,
                    color = if (item.threadId == null) scheme.primary else scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            item.title.effectiveTitle()?.let { title ->
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
            }
            if (item.type == HistoryType.BROWSE) HtmlContent(item.content, onQuoteClick = emptyQuoteClick, style = bodyStyle,
                maxLines = 5, overflow = TextOverflow.Ellipsis, enableGestures = false, compactBlankLines = true)
            else {
                val preview = remember(item.content) { item.content.replace(collapseBlankLinesRegex, "\n") }
                Text(preview, style = bodyStyle, maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
            item.image?.let { image ->
                Spacer(Modifier.height(10.dp))
                if (showImage) {
                    val onThumbClick = remember(image, onImageClick) { { onImageClick(image) } }
                    ListThumbAsyncImage(
                        imageUrl = image,
                        contentDescription = "历史附图",
                        preserveRatio = true,
                        modifier = Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = onThumbClick
                        )
                    )
                } else {
                    Spacer(Modifier.height(116.dp))
                }
            }
        }
    }
}

@Composable
private fun HistoryPill(text: String, secondary: Boolean = false, maxWidth: Int = 92) {
    com.mioo.dao.ui.components.ReadingPill(text, maxWidth = maxWidth)
}
