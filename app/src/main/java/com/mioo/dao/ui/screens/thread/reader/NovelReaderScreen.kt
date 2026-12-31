package com.mioo.dao.ui.screens.thread.reader

import android.content.Context
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.mioo.dao.data.model.NovelPageTurnMode
import com.mioo.dao.data.model.NovelPaperTheme
import com.mioo.dao.data.model.NovelReaderSettings
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.ui.components.IslandImage
import com.mioo.dao.ui.components.ListThumbImage
import com.mioo.dao.ui.components.VolumeKeyPageHandler
import com.mioo.dao.ui.designsystem.DaoSwitch
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.navigation.BlockPageSwipeBack
import com.mioo.dao.ui.navigation.EdgeOnlyPageSwipeBack
import com.mioo.dao.ui.screens.thread.ThreadListUiState
import com.mioo.dao.ui.screens.thread.ThreadViewModel
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.findActivity
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.rememberPressScale
import com.mioo.dao.utils.openUrlWithCustomTabs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.icons.ArrowBack
import top.yukonga.miuix.kmp.icon.icons.Check
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class ReaderControlPanel {
    NONE,
    JUMP,
    PAPER,
    TYPOGRAPHY,
    PAGING
}

internal fun resolveStableAnchorPostId(page: NovelPage?, fallbackPostId: String?): String? =
    page?.items?.firstOrNull { it.postId.isNotBlank() && it.postId != "9999999" }?.postId
        ?: page?.anchorPostId?.takeIf { it.isNotBlank() && it != "9999999" }
        ?: fallbackPostId?.takeIf { it.isNotBlank() && it != "9999999" }

@Composable
internal fun NovelReaderOverlay(
    viewModel: ThreadViewModel,
    listUi: ThreadListUiState,
    totalServerPages: Int,
    onBack: () -> Unit,
    hasOverlayOnTop: Boolean,
    onOpenReply: () -> Unit = {},
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onExitReader: (anchorPostId: String?) -> Unit
) {
    val settings by viewModel.novelReaderSettings.collectAsState()
    val appDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val palette = remember(settings.paperTheme, appDarkTheme) {
        resolveNovelPaperPalette(settings.paperTheme, appDarkTheme)
    }
    val reducedMotion = isReducedMotionEnabled()
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val context = LocalContext.current
    val view = LocalView.current
    val window = (context.findActivity() ?: view.context.findActivity())?.window
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    EdgeOnlyPageSwipeBack()

    DisposableEffect(window, view, palette.isDark) {
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        val oldStatus = controller?.isAppearanceLightStatusBars
        val oldNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !palette.isDark
        controller?.isAppearanceLightNavigationBars = !palette.isDark
        onDispose {
            val restoredStatus = com.mioo.dao.ui.theme.activeLightStatusBarsOverride ?: oldStatus
            if (restoredStatus != null) controller?.isAppearanceLightStatusBars = restoredStatus
            if (oldNavigation != null) controller?.isAppearanceLightNavigationBars = oldNavigation
        }
    }

    var hudVisible by remember { mutableStateOf(false) }
    var activePanel by remember { mutableStateOf(ReaderControlPanel.NONE) }
    fun dismissHud() {
        hudVisible = false
    }
    fun openHud() {
        activePanel = ReaderControlPanel.NONE
        hudVisible = true
    }
    LaunchedEffect(hudVisible) {
        if (!hudVisible) {
            delay(240L)
            activePanel = ReaderControlPanel.NONE
        }
    }
    var revealedSpoilers by remember(viewModel.threadId) { mutableStateOf(emptySet<String>()) }

    // The hidden list can consume its pending index before pagination finishes. The
    // reader's persisted floor and character offset remain authoritative across that race.
    val initialAnchor = remember(viewModel, listUi.showPoOnly) {
        viewModel.readerAnchor(listUi.showPoOnly)
    }
    var anchorPostId by remember(viewModel.threadId, listUi.showPoOnly) {
        val target = listUi.pendingScrollIndex
        mutableStateOf(initialAnchor?.postId ?: when {
            target == null -> null
            target == 0 -> listUi.mainPostData?.id
            else -> listUi.displayItems.getOrNull(target - 1)?.idStr
        })
    }
    var anchorCharOffset by remember(viewModel.threadId, listUi.showPoOnly) {
        mutableIntStateOf(initialAnchor?.charOffset ?: 0)
    }
    var currentPageIdx by remember(viewModel.threadId, listUi.showPoOnly) { mutableIntStateOf(0) }
    var pendingTurn by remember(viewModel, listUi.showPoOnly) { mutableIntStateOf(0) }
    var pendingJump by remember(viewModel, listUi.showPoOnly) { mutableStateOf<ReaderPageTarget?>(null) }
    var pageNumbers by remember(viewModel, listUi.showPoOnly) { mutableStateOf<ReaderPageNumbers?>(null) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusTick by remember { mutableIntStateOf(0) }
    fun showStatus(message: String) {
        statusMessage = message
        statusTick++
    }

    LaunchedEffect(statusTick) {
        if (statusMessage != null) {
            delay(1800)
            statusMessage = null
        }
    }

    LaunchedEffect(Unit) {
        if (settings.volumeKeyPagingEnabled) {
            showStatus("按音量键可上下翻页")
        }
    }

    val threadTitle = remember(listUi.thread?.title, viewModel.threadId) {
        listUi.thread?.title?.effectiveTitle()?.takeIf { it.isNotBlank() && it != "无标题" }
            ?: "No.${viewModel.threadId}"
    }

    // Assemble ordered NovelSourcePost list from loaded thread state.
    val rawSourcePosts = remember(listUi.mainPostData, listUi.displayItems, listUi.startPage) {
        buildList(listUi.displayItems.size + 1) {
            var floor = 0
            if (listUi.startPage <= 1) {
                listUi.mainPostData?.let { mainPost ->
                    add(
                        NovelSourcePost(
                            post = mainPost.copy(isPo = true),
                            floorIndex = floor++,
                            pageNumber = 1,
                            isMainPost = true
                        )
                    )
                }
            }
            for (item in listUi.displayItems) {
                // The same promotional row is repeated by the API on every server page.
                // Keep it with the opening page so resuming a later page cannot insert it.
                if (item.idStr == "9999999" && listUi.startPage > 1) continue
                add(
                    NovelSourcePost(
                        post = item.postData,
                        floorIndex = floor++,
                        pageNumber = if (item.idStr == "9999999") 1 else viewModel.pageNumberForPost(item.idStr),
                        isMainPost = false
                    )
                )
            }
        }
    }

    var directorySourcePosts by remember(viewModel.threadId) {
        mutableStateOf<List<NovelSourcePost>>(emptyList())
    }
    var blocks by remember(listUi.showPoOnly) { mutableStateOf<List<NovelBlock>>(emptyList()) }
    LaunchedEffect(
        listUi.showPoOnly,
        rawSourcePosts,
        palette.accent,
        palette.greenText,
        palette.isDark,
        settings.indentFirstLine,
        settings.showFloorMeta
    ) {
        val (built, warmedPosts) = withContext(Dispatchers.Default) {
            val warmed = rawSourcePosts.map { src ->
                val snippet = DefaultNovelFloorPreviewCache.getOrCompute(src.post)
                if (src.previewSnippet == snippet) src else src.copy(previewSnippet = snippet)
            }
            val builtBlocks = buildNovelBlocks(
                posts = warmed,
                quoteLinkColor = palette.accent,
                greenTextColor = palette.greenText,
                darkTheme = palette.isDark,
                indentFirstLine = settings.indentFirstLine,
                showFloorMeta = settings.showFloorMeta,
                dicePreset = null
            )
            builtBlocks to warmed
        }
        directorySourcePosts = warmedPosts
        blocks = built
    }

    val defaultBodyFontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val fontFamily = if (settings.useSerifFont) FontFamily.Serif else defaultBodyFontFamily
    val typographyKey = remember(
        settings.fontSizeSp,
        settings.lineHeightMultiplier,
        settings.useSerifFont,
        density.density,
        density.fontScale
    ) {
        NovelTypographyKey(
            fontSizeSp = settings.fontSizeSp,
            lineHeightMultiplier = settings.lineHeightMultiplier,
            useSerifFont = settings.useSerifFont,
            density = density.density,
            fontScale = density.fontScale
        )
    }
    val measureBodyStyle = remember(settings.fontSizeSp, settings.lineHeightMultiplier, fontFamily) {
        TextStyle(
            fontSize = settings.fontSizeSp.sp,
            lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
            letterSpacing = 0.02.em,
            fontFamily = fontFamily,
            color = Color.Unspecified
        )
    }
    val measureCoverTitleStyle = remember(settings.fontSizeSp, fontFamily) {
        val titleSize = (settings.fontSizeSp + 3.5f).coerceAtMost(28f)
        TextStyle(
            fontSize = titleSize.sp,
            lineHeight = (titleSize * 1.35f).sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            color = Color.Unspecified
        )
    }
    val measureQuoteStyle = remember(settings.fontSizeSp, settings.lineHeightMultiplier, fontFamily) {
        val quoteSize = (settings.fontSizeSp - 1.5f).coerceAtLeast(13f)
        TextStyle(
            fontSize = quoteSize.sp,
            lineHeight = (quoteSize * settings.lineHeightMultiplier).sp,
            fontFamily = fontFamily,
            color = Color.Unspecified
        )
    }
    val renderBodyStyle = remember(measureBodyStyle, palette.text) {
        measureBodyStyle.copy(color = palette.text)
    }
    val renderCoverTitleStyle = remember(measureCoverTitleStyle, palette.text) {
        measureCoverTitleStyle.copy(color = palette.text)
    }
    val renderQuoteStyle = remember(measureQuoteStyle, palette.quoteText) {
        measureQuoteStyle.copy(color = palette.quoteText)
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 512)
    val quoteBarInsetPx = with(density) { 10.dp.roundToPx() }
    val rawMeasurer = remember(textMeasurer, measureBodyStyle, measureCoverTitleStyle, measureQuoteStyle) {
        composeNovelTextMeasurer(textMeasurer, measureBodyStyle, measureCoverTitleStyle, measureQuoteStyle)
    }
    val measurer = remember(rawMeasurer, quoteBarInsetPx, typographyKey) {
        val insetAware = NovelTextMeasurer { text, maxWidthPx, isCoverTitle, isQuoteLine ->
            val effectiveWidth = if (isQuoteLine) {
                (maxWidthPx - quoteBarInsetPx).coerceAtLeast(1)
            } else {
                maxWidthPx
            }
            rawMeasurer.measure(text, effectiveWidth, isCoverTitle, isQuoteLine)
        }
        CachingNovelTextMeasurer(insetAware, typographyKey)
    }

    var pagesState by remember(listUi.showPoOnly) { mutableStateOf<List<NovelPage>>(emptyList()) }
    val pages = pagesState

    // With no modal controls open, system and predictive Back belong to the thread host.
    val panelOpen = hudVisible && activePanel != ReaderControlPanel.NONE
    BlockPageSwipeBack(enabled = hasOverlayOnTop || panelOpen)
    BackHandler(enabled = !hasOverlayOnTop && panelOpen) {
        activePanel = ReaderControlPanel.NONE
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = palette.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        val currentPage = pages.getOrNull(currentPageIdx)
        val currentServerPage = (currentPage?.serverPageNumber ?: initialAnchor?.page ?: listUi.currentPage).coerceAtLeast(1)
        val serverTotal = totalServerPages.coerceAtLeast(currentServerPage)
        val readingIndex = (pageNumbers?.beforeLoaded ?: 0) + currentPageIdx
        val readingTotal = pageNumbers?.total ?: pages.size
        val pageLabel = readerPageLabel(readingIndex, readingTotal, (pageNumbers?.lastServerPage ?: 0) < serverTotal)

        // Never restore a pager index from a different loaded window. A visible pager
        // is created at the already resolved text anchor, including after a PO switch.
        val slidePagerState = if (settings.pageTurnMode == NovelPageTurnMode.SLIDE && pages.isNotEmpty()) {
            remember(viewModel, listUi.showPoOnly) {
                PagerState(currentPage = currentPageIdx) { pagesState.size.coerceAtLeast(1) }
            }
        } else null
        val livePager by rememberUpdatedState(slidePagerState)
        var pagerAnimJob by remember { mutableStateOf<Job?>(null) }

        fun updateSettledPage(targetIdx: Int, preserveAnchor: Boolean = false) {
            val page = pagesState.getOrNull(targetIdx) ?: return
            currentPageIdx = targetIdx
            val position = if (preserveAnchor) page.restoredReaderAnchor(anchorPostId, anchorCharOffset)
                else page.readerAnchor()
            if (position == null) return
            anchorPostId = position.first
            anchorCharOffset = position.second
            viewModel.saveReadingProgressFromReader(
                position.first, position.second, listUi.showPoOnly, pageNumbers?.encoded.orEmpty()
            )
        }

        fun navigateToLocalPage(targetIdx: Int, animate: Boolean) {
            val clamped = targetIdx.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
            pendingTurn = 0
            pendingJump = null
            updateSettledPage(clamped)
            if (slidePagerState != null) {
                pagerAnimJob?.cancel()
                pagerAnimJob = scope.launch {
                    if (animate && !reducedMotion) {
                        slidePagerState.animateScrollToPage(clamped)
                    } else {
                        slidePagerState.scrollToPage(clamped)
                    }
                }
            }
        }

        fun goNextPage() {
            if (pages.isEmpty()) return
            if (currentPageIdx < pages.lastIndex) {
                navigateToLocalPage(currentPageIdx + 1, animate = true)
            } else if (!listUi.isLastPage) {
                pendingTurn = 1
                showStatus("正在翻到下一页…")
                if (!listUi.isLoading) {
                    viewModel.loadNextPage(resetFilterSkip = false)
                }
            } else {
                showStatus("已是本串最后一页")
            }
        }

        fun goPreviousPage() {
            if (pages.isEmpty()) return
            if (currentPageIdx > 0) {
                navigateToLocalPage(currentPageIdx - 1, animate = true)
            } else if (listUi.startPage > 1) {
                pendingTurn = -1
                showStatus("正在加载上一页…")
                if (!listUi.isLoading) {
                    viewModel.allowPreviousLoad()
                    viewModel.loadPreviousPage()
                }
            } else {
                showStatus("已是第一页")
            }
        }

        VolumeKeyPageHandler(
            enabled = settings.volumeKeyPagingEnabled && !hasOverlayOnTop,
            reversed = settings.volumeKeyReversed,
            onNextPage = {
                dismissHud()
                goNextPage()
            },
            onPreviousPage = {
                dismissHud()
                goPreviousPage()
            }
        )

        // A stale settle from the old window, or a transient page during an animation,
        // must never overwrite the text position published by the paginator.
        LaunchedEffect(slidePagerState, pages) {
            val pager = slidePagerState ?: return@LaunchedEffect
            snapshotFlow { if (pager.isScrollInProgress) null else pager.settledPage }
                .collect { settled ->
                    if (settled != null && pages === pagesState && settled in pages.indices &&
                        settled != currentPageIdx && pagerAnimJob?.isActive != true
                    ) {
                        pendingTurn = 0
                        updateSettledPage(settled)
                    }
                }
        }

        LaunchedEffect(listUi.nextPageError, listUi.previousPageError, listUi.errorMessage) {
            val error = when (pendingTurn) {
                1 -> listUi.nextPageError
                -1 -> listUi.previousPageError
                else -> null
            }
            if (error != null) {
                pendingTurn = 0
                showStatus(error)
            }
            if (listUi.errorMessage != null) pendingJump = null
        }

        // Network completion can precede text measurement. Don't request another
        // server page from the old book's tail while the new text is still wrapping.
        val windowReady = pages.lastOrNull()?.serverPageNumber == listUi.currentPage &&
            pages.firstOrNull()?.serverPageNumber == listUi.startPage
        LaunchedEffect(currentPageIdx, pages.size, windowReady, listUi.isLastPage, listUi.isLoading, listUi.nextPageError) {
            if (windowReady && pages.isNotEmpty() &&
                currentPageIdx >= pages.lastIndex - 2 &&
                !listUi.isLastPage &&
                !listUi.isLoading &&
                listUi.nextPageError == null
            ) {
                viewModel.loadNextPage(resetFilterSkip = false)
            }
        }

        // Mark a floor read only after the restored page has actually stayed visible.
        LaunchedEffect(currentPageIdx, pages, listUi.isReplacing, hasOverlayOnTop) {
            if (listUi.isReplacing || hasOverlayOnTop || pages !== pagesState) return@LaunchedEffect
            val settled = pages.getOrNull(currentPageIdx) ?: return@LaunchedEffect
            delay(350)
            viewModel.recordVisibleFloor(settled.items.lastOrNull { it.postId != "9999999" }?.postId)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top quiet running header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (hudVisible) dismissHud() else openHud()
                        }
                    }
                    .padding(horizontal = settings.horizontalPaddingDp.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = threadTitle,
                    modifier = Modifier.weight(1f),
                    fontSize = 11.5.sp,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (listUi.showPoOnly) {
                    Text(
                        text = "只看PO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.accent.copy(alpha = 0.12f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = "串页 $currentServerPage/$serverTotal",
                    style = TextStyle(
                        fontSize = 11.5.sp,
                        color = palette.secondaryText,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
            }

            // Center paginated viewport
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            ) {
                val horizontalPaddingPx = with(density) { settings.horizontalPaddingDp.dp.roundToPx() }
                val contentWidthPx = (constraints.maxWidth - horizontalPaddingPx * 2).coerceAtLeast(1)
                val contentHeightPx = constraints.maxHeight.coerceAtLeast(1)
                val spec = remember(contentWidthPx, contentHeightPx, settings.paragraphSpacingDp, density) {
                    NovelPaginationSpec(
                        contentWidthPx = contentWidthPx,
                        contentHeightPx = contentHeightPx,
                        paragraphSpacingPx = with(density) { settings.paragraphSpacingDp.dp.toPx() },
                        coverHeaderHeightPx = with(density) { 76.dp.toPx() },
                        floorDividerHeightPx = with(density) { 30.dp.toPx() },
                        imagePlateHeightPx = with(density) { 158.dp.toPx() }
                    )
                }

                var lastPaginatedBlocks by remember(viewModel.threadId) {
                    mutableStateOf<List<NovelBlock>>(emptyList())
                }
                var lastPaginatedSpec by remember(viewModel.threadId) {
                    mutableStateOf<NovelPaginationSpec?>(null)
                }
                var lastPaginatedTypography by remember(viewModel.threadId) {
                    mutableStateOf<NovelTypographyKey?>(null)
                }
                LaunchedEffect(listUi.showPoOnly, blocks, spec, typographyKey, measurer) {
                    if (blocks.isEmpty()) {
                        lastPaginatedBlocks = emptyList()
                        lastPaginatedSpec = spec
                        lastPaginatedTypography = typographyKey
                        pagesState = emptyList()
                        currentPageIdx = 0
                        pageNumbers = null
                        return@LaunchedEffect
                    }
                    val nextPages = paginateNovelBlocksCancellable(
                        blocks = blocks,
                        spec = spec,
                        measurer = measurer,
                        previousBlocks = lastPaginatedBlocks,
                        previousPages = pagesState,
                        previousSpec = lastPaginatedSpec,
                        typographyUnchanged = (lastPaginatedTypography == typographyKey),
                        yieldEveryUncached = 16
                    )
                    lastPaginatedBlocks = blocks
                    lastPaginatedSpec = spec
                    lastPaginatedTypography = typographyKey
                    if (nextPages.isEmpty()) {
                        pagesState = emptyList()
                        currentPageIdx = 0
                        pageNumbers = null
                        return@LaunchedEffect
                    }
                    val layout = listOf(spec, typographyKey, settings.indentFirstLine,
                        settings.showFloorMeta, listUi.showPoOnly).hashCode()
                    val numbers = ReaderPageNumbers.measure(
                        nextPages, layout, pageNumbers?.encoded ?: initialAnchor?.pageCounts.orEmpty(),
                        totalServerPages.coerceAtLeast(1)
                    )
                    val jump = pendingJump
                    val target = readerLanding(
                        nextPages, anchorPostId, anchorCharOffset, initialAnchor?.page, jump, pendingTurn
                    )
                    if (target.consumedTurn) pendingTurn = 0
                    if (target.consumedJump) pendingJump = null
                    // Publish pages, footer and landing as one change, before the first
                    // frame of the new window. Do not save its temporary page zero.
                    pagerAnimJob?.cancel()
                    pagesState = nextPages
                    pageNumbers = numbers
                    updateSettledPage(target.index, preserveAnchor = target.preserveAnchor)
                    livePager?.requestScrollToPage(target.index)
                }

                var viewportCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val viewportWidthPx = constraints.maxWidth.toFloat()

                val handleZoneTap: (Float) -> Unit = { xPx ->
                    if (hudVisible) {
                        dismissHud()
                    } else {
                        when {
                            xPx < viewportWidthPx * 0.30f -> goPreviousPage()
                            xPx > viewportWidthPx * 0.70f -> goNextPage()
                            else -> openHud()
                        }
                    }
                }
                val currentHandleZoneTap by rememberUpdatedState(handleZoneTap)
                val currentGoNext by rememberUpdatedState(::goNextPage)
                val currentGoPrev by rememberUpdatedState(::goPreviousPage)
                val hudVisibleProvider: () -> Boolean = remember { { hudVisible } }
                val isSpoilerRevealed: (String) -> Boolean = remember(viewModel.threadId) {
                    { key -> key in revealedSpoilers }
                }

                val pageContent: @Composable (NovelPage) -> Unit = { page ->
                    NovelBookPage(
                        page = page,
                        palette = palette,
                        horizontalPaddingDp = settings.horizontalPaddingDp,
                        bodyStyle = renderBodyStyle,
                        coverTitleStyle = renderCoverTitleStyle,
                        quoteStyle = renderQuoteStyle,
                        hudVisibleProvider = hudVisibleProvider,
                        onDismissHud = { dismissHud() },
                        isSpoilerRevealed = isSpoilerRevealed,
                        onToggleSpoiler = { key ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            revealedSpoilers = if (key in revealedSpoilers) {
                                revealedSpoilers - key
                            } else {
                                revealedSpoilers + key
                            }
                        },
                        onQuoteClick = onQuoteClick,
                        onLinkClick = { url ->
                            openUrlWithCustomTabs(
                                context = context,
                                rawUrl = url,
                                toolbarColorArgb = palette.hudContainer.toArgb(),
                                isDarkTheme = palette.isDark
                            )
                        },
                        onImageClick = onImageClick,
                        viewportCoordsProvider = { viewportCoords },
                        onZoneTap = { xInViewport -> currentHandleZoneTap(xInViewport) }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { viewportCoords = it }
                        .pointerInput(viewportWidthPx) {
                            detectTapGestures(
                                onTap = { offset -> currentHandleZoneTap(offset.x) }
                            )
                        }
                ) {
                    if (pages.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (rawSourcePosts.isNotEmpty() || listUi.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp,
                                    color = palette.accent
                                )
                            } else {
                                Text(
                                    text = "当前筛选下暂无可读内容",
                                    fontSize = 14.sp,
                                    color = palette.secondaryText
                                )
                            }
                        }
                    } else {
                        when (settings.pageTurnMode) {
                            NovelPageTurnMode.SLIDE -> {
                                val pager = slidePagerState!!
                                val pageKeys = remember(pages) { computeNovelPageKeys(pages) }
                                val boundaryTriggerPx = with(density) { 44.dp.toPx() }
                                val boundaryOverscroll = remember(pager, boundaryTriggerPx) {
                                    var accumX = 0f
                                    var fired = false
                                    object : NestedScrollConnection {
                                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                            if (source != NestedScrollSource.UserInput) {
                                                accumX = 0f
                                                fired = false
                                            }
                                            return Offset.Zero
                                        }

                                        override fun onPostScroll(
                                            consumed: Offset,
                                            available: Offset,
                                            source: NestedScrollSource
                                        ): Offset {
                                            if (source != NestedScrollSource.UserInput || available.x == 0f || fired) {
                                                return Offset.Zero
                                            }
                                            val atFirst = pager.currentPage == 0 && !pager.canScrollBackward
                                            val atLast = pager.currentPage >= pager.pageCount - 1 && !pager.canScrollForward
                                            if ((atFirst && available.x > 0f) || (atLast && available.x < 0f)) {
                                                if (accumX * available.x < 0f) accumX = 0f
                                                accumX += available.x
                                                if (accumX >= boundaryTriggerPx && atFirst) {
                                                    fired = true
                                                    accumX = 0f
                                                    currentGoPrev()
                                                } else if (accumX <= -boundaryTriggerPx && atLast) {
                                                    fired = true
                                                    accumX = 0f
                                                    currentGoNext()
                                                }
                                            }
                                            return Offset.Zero
                                        }

                                        override suspend fun onPostFling(
                                            consumed: Velocity,
                                            available: Velocity
                                        ): Velocity {
                                            accumX = 0f
                                            fired = false
                                            return Velocity.Zero
                                        }
                                    }
                                }
                                HorizontalPager(
                                    state = pager,
                                    beyondViewportPageCount = 1,
                                    key = { pageIdx -> pageKeys.getOrElse(pageIdx) { "empty_$pageIdx" } },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(boundaryOverscroll)
                                ) { pageIdx ->
                                    val page = pages.getOrNull(pageIdx) ?: return@HorizontalPager
                                    pageContent(page)
                                }
                            }

                            NovelPageTurnMode.FADE,
                            NovelPageTurnMode.NONE -> {
                                val swipeThresholdPx = with(density) { 40.dp.toPx() }
                                val displayIdx = currentPageIdx.coerceIn(0, pages.lastIndex)
                                val useFade = settings.pageTurnMode == NovelPageTurnMode.FADE && !reducedMotion
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(swipeThresholdPx) {
                                            var dragTotal = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { dragTotal = 0f },
                                                onDragCancel = { dragTotal = 0f },
                                                onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
                                                onDragEnd = {
                                                    if (dragTotal <= -swipeThresholdPx) {
                                                        if (hudVisible) {
                                                            dismissHud()
                                                        } else {
                                                            currentGoNext()
                                                        }
                                                    } else if (dragTotal >= swipeThresholdPx) {
                                                        if (hudVisible) {
                                                            dismissHud()
                                                        } else {
                                                            currentGoPrev()
                                                        }
                                                    }
                                                    dragTotal = 0f
                                                }
                                            )
                                        }
                                ) {
                                    AnimatedContent(
                                        targetState = displayIdx,
                                        transitionSpec = {
                                            if (useFade) {
                                                fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                                            } else {
                                                EnterTransition.None togetherWith ExitTransition.None
                                            }
                                        },
                                        label = "novelPageFade"
                                    ) { idx ->
                                        val page = pages.getOrNull(idx) ?: return@AnimatedContent
                                        pageContent(page)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom quiet running footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            if (hudVisible) dismissHud() else openHud()
                        }
                    }
                    .padding(horizontal = settings.horizontalPaddingDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "No.${currentPage?.anchorPostId ?: viewModel.threadId}",
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        fontSize = 11.sp,
                        color = palette.secondaryText,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = pageLabel,
                        style = TextStyle(
                            fontSize = 11.sp,
                            color = palette.secondaryText,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    if (listUi.isLoading) {
                        Spacer(modifier = Modifier.width(6.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(10.dp),
                            strokeWidth = 1.5.dp,
                            color = palette.accent
                        )
                    }
                }
                ReaderClockBatteryFooter(
                    textColor = palette.secondaryText,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Subtle boundary / volume-key feedback pill
        AnimatedVisibility(
            visible = statusMessage != null && !hudVisible,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(150)),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 42.dp)
        ) {
            statusMessage?.let { msg ->
                Surface(
                    shape = if (isMiuix) SmoothRoundedCornerShape(18.dp) else RoundedCornerShape(50),
                    color = palette.hudContainer.copy(alpha = 0.94f),
                    border = BorderStroke(0.5.dp, palette.divider),
                    shadowElevation = if (isMiuix) 0.dp else 2.dp
                ) {
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Subtle backdrop scrim behind HUD bars
        AnimatedVisibility(
            visible = hudVisible,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(220, easing = MiooMotion.EaseOut)),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.11f))
                    .pointerInput(Unit) {
                        detectTapGestures { dismissHud() }
                    }
            )
        }

        // Immersive HUD Top Bar
        AnimatedVisibility(
            visible = hudVisible,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInVertically(tween(240, easing = MiooMotion.EaseDrawer)) { -it } +
                    fadeIn(tween(180, easing = MiooMotion.EaseOut))
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutVertically(tween(190, easing = FastOutSlowInEasing)) { -it } +
                    fadeOut(tween(140))
            },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                color = palette.hudContainer,
                shadowElevation = if (isMiuix) 0.dp else 4.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isMiuix) {
                            MiuixIconButton(onClick = onBack) {
                                Icon(
                                    imageVector = MiuixIcons.ArrowBack,
                                    contentDescription = "返回",
                                    tint = palette.text,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "返回",
                                    tint = palette.text
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = threadTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$pageLabel · 串页 $currentServerPage/$serverTotal",
                                style = TextStyle(
                                    fontSize = 11.5.sp,
                                    color = palette.secondaryText,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val poSelected = listUi.showPoOnly
                        val poTextColor = if (poSelected) {
                            if (palette.isDark) Color(0xFF0E1116) else Color.White
                        } else {
                            palette.text
                        }
                        val poInteraction = remember { MutableInteractionSource() }
                        val poPressScale = rememberPressScale(poInteraction, MiooMotion.ScalePress)
                        val poShape = if (isMiuix) SmoothRoundedCornerShape(14.dp) else RoundedCornerShape(50)
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .graphicsPressScale(poPressScale)
                                .clip(poShape)
                                .background(if (poSelected) palette.accent else palette.surface)
                                .then(
                                    if (!poSelected && !isMiuix) {
                                        Modifier.border(0.5.dp, palette.divider, poShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(
                                    interactionSource = poInteraction,
                                    indication = LocalIndication.current
                                ) {
                                    viewModel.togglePoOnly { showStatus(it) }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "只看 PO",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = poTextColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(poShape)
                                .clickable {
                                    onExitReader(resolveStableAnchorPostId(currentPage, anchorPostId))
                                }
                                .heightIn(min = 44.dp)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "退出阅读模式",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.text,
                                maxLines = 1
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                }
            }
        }

        // Immersive HUD Bottom Control Dock
        AnimatedVisibility(
            visible = hudVisible,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInVertically(tween(240, easing = MiooMotion.EaseDrawer)) { it } +
                    fadeIn(tween(180, easing = MiooMotion.EaseOut))
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutVertically(tween(190, easing = FastOutSlowInEasing)) { it } +
                    fadeOut(tween(140))
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val composerState by viewModel.composerState.collectAsState()
            val hasReplyDraft = composerState.replyText.isNotBlank() ||
                !composerState.quotedPostNo.isNullOrBlank()
            ReaderBottomDock(
                palette = palette,
                isMiuix = isMiuix,
                settings = settings,
                activePanel = activePanel,
                onSelectPanel = { panel ->
                    activePanel = if (activePanel == panel) ReaderControlPanel.NONE else panel
                },
                currentPageIdx = readingIndex,
                totalLocalPages = readingTotal,
                currentServerPage = currentServerPage,
                totalServerPages = serverTotal,
                currentAnchorPostId = resolveStableAnchorPostId(currentPage, anchorPostId),
                sourcePosts = directorySourcePosts.ifEmpty { rawSourcePosts },
                hasReplyDraft = hasReplyDraft,
                reducedMotion = reducedMotion,
                onPreviousPage = ::goPreviousPage,
                onNextPage = ::goNextPage,
                onSelectLocalPage = { index ->
                    val local = index - (pageNumbers?.beforeLoaded ?: 0)
                    if (local in pages.indices) {
                        navigateToLocalPage(local, animate = false)
                    } else {
                        pageNumbers?.target(index)?.let { target ->
                            pendingJump = target
                            pendingTurn = 0
                            viewModel.jumpToPage(target.serverPage)
                        }
                    }
                },
                onJumpToServerPage = { targetServerPage ->
                    val localIdx = pages.indexOfFirst { it.serverPageNumber == targetServerPage }
                    if (localIdx >= 0) {
                        navigateToLocalPage(localIdx, animate = false)
                    } else {
                        pendingJump = ReaderPageTarget(targetServerPage, 0)
                        pendingTurn = 0
                        viewModel.jumpToPage(targetServerPage)
                    }
                    dismissHud()
                },
                onJumpToPost = { postId ->
                    val targetIdx = findPageIndexForAnchor(pages, postId, 0)
                    navigateToLocalPage(targetIdx, animate = false)
                    dismissHud()
                },
                onOpenReply = {
                    dismissHud()
                    onOpenReply()
                },
                onUpdateSettings = viewModel::updateNovelReaderSettings
            )
        }
        }
    }
}

@Composable
private fun ReaderClockBatteryFooter(
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var clockText by remember { mutableStateOf("") }
    var batteryText by remember { mutableStateOf("") }
    LaunchedEffect(context) {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = timeFormat.format(Date())
            val pct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            batteryText = if (pct in 0..100) "$pct%" else ""
            delay(30_000L)
        }
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterEnd
    ) {
        val rightInfo = listOf(clockText, batteryText).filter { it.isNotEmpty() }.joinToString("  ")
        Text(
            text = rightInfo,
            style = TextStyle(
                fontSize = 11.sp,
                color = textColor,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun NovelBookPage(
    page: NovelPage,
    palette: NovelPaperPalette,
    horizontalPaddingDp: Int,
    bodyStyle: TextStyle,
    coverTitleStyle: TextStyle,
    quoteStyle: TextStyle,
    hudVisibleProvider: () -> Boolean,
    onDismissHud: () -> Unit,
    isSpoilerRevealed: (String) -> Boolean,
    onToggleSpoiler: (String) -> Unit,
    onQuoteClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    viewportCoordsProvider: () -> LayoutCoordinates?,
    onZoneTap: (Float) -> Unit
) {
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPaddingDp.dp)
    ) {
        for (itemIdx in page.items.indices) {
            val item = page.items[itemIdx]
            val itemKey = when (item) {
                is PageCoverHeader -> "cover_${item.postId}_$itemIdx"
                is PageFloorDivider -> "div_${item.postId}_$itemIdx"
                is PageImagePlate -> "img_${item.postId}_$itemIdx"
                is PageTextSlice -> "txt_${item.postId}_${item.charOffsetInPost}_$itemIdx"
            }
            key(itemKey) {
                when (item) {
                    is PageCoverHeader -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(with(density) { item.heightPx.toDp() }),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = item.header.title,
                                style = coverTitleStyle
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.header.metaLine,
                                fontSize = 12.sp,
                                color = palette.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                        }
                    }

                    is PageFloorDivider -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(with(density) { item.heightPx.toDp() }),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 0.5.dp,
                                color = palette.divider
                            )
                            Text(
                                text = item.divider.label,
                                fontSize = 11.5.sp,
                                color = if (item.divider.isPo) palette.accent else palette.secondaryText,
                                fontWeight = if (item.divider.isPo) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                thickness = 0.5.dp,
                                color = palette.divider
                            )
                        }
                    }

                    is PageImagePlate -> {
                        val plateContext = LocalContext.current
                        val plateUrl = item.plate.imageUrl
                        val thumbUrl = remember(plateUrl) { IslandImage.listUrl(plateUrl) }
                        var useFullPlateUrl by remember(plateUrl) { mutableStateOf(false) }
                        val displayUrl = if (useFullPlateUrl) plateUrl else thumbUrl
                        val imageRequest = remember(displayUrl) {
                            ListThumbImage.request(plateContext, displayUrl)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(with(density) { item.heightPx.toDp() })
                                .padding(vertical = 5.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        if (hudVisibleProvider()) onDismissHud()
                                        else onImageClick(plateUrl)
                                    },
                                shape = MiuixCardShapes.radius12,
                                color = palette.surface,
                                border = BorderStroke(0.5.dp, palette.divider)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = imageRequest,
                                        contentDescription = item.plate.caption,
                                        contentScale = ContentScale.Crop,
                                        onError = {
                                            if (!useFullPlateUrl && plateUrl != thumbUrl) {
                                                useFullPlateUrl = true
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "${item.plate.caption} · 点击查看大图",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is PageTextSlice -> {
                        NovelTextSliceView(
                            slice = item,
                            palette = palette,
                            style = if (item.isQuoteLine) quoteStyle else bodyStyle,
                            hudVisibleProvider = hudVisibleProvider,
                            onDismissHud = onDismissHud,
                            isSpoilerRevealed = isSpoilerRevealed,
                            onToggleSpoiler = onToggleSpoiler,
                            onQuoteClick = onQuoteClick,
                            onLinkClick = onLinkClick,
                            viewportCoordsProvider = viewportCoordsProvider,
                            onZoneTap = onZoneTap
                        )
                        if (item.spaceAfterPx > 0f) {
                            Spacer(modifier = Modifier.height(with(density) { item.spaceAfterPx.toDp() }))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelTextSliceView(
    slice: PageTextSlice,
    palette: NovelPaperPalette,
    style: TextStyle,
    hudVisibleProvider: () -> Boolean,
    onDismissHud: () -> Unit,
    isSpoilerRevealed: (String) -> Boolean,
    onToggleSpoiler: (String) -> Unit,
    onQuoteClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    viewportCoordsProvider: () -> LayoutCoordinates?,
    onZoneTap: (Float) -> Unit
) {
    if (slice.text.isEmpty()) {
        BasicText(
            text = AnnotatedString(""),
            style = style,
            modifier = Modifier.fillMaxWidth()
        )
        return
    }

    val spoilerAnns = remember(slice.text) {
        slice.text.getStringAnnotations("SPOILER", 0, slice.text.length)
    }
    val hasInteractive = remember(slice.text, spoilerAnns) {
        spoilerAnns.isNotEmpty() ||
            slice.text.hasStringAnnotations("QUOTE_CLICK", 0, slice.text.length) ||
            slice.text.hasStringAnnotations("BARE_THREAD", 0, slice.text.length) ||
            slice.text.hasStringAnnotations("LINK_CLICK", 0, slice.text.length)
    }

    val sliceRevealedFlags = if (spoilerAnns.isEmpty()) {
        emptyList()
    } else {
        List(spoilerAnns.size) { i ->
            isSpoilerRevealed("${slice.postId}_${spoilerAnns[i].item}")
        }
    }

    val displayText = remember(slice.text, spoilerAnns, sliceRevealedFlags, palette) {
        if (spoilerAnns.isEmpty()) {
            slice.text
        } else {
            buildAnnotatedString {
                append(slice.text)
                for (i in spoilerAnns.indices) {
                    val ann = spoilerAnns[i]
                    if (sliceRevealedFlags[i]) {
                        addStyle(
                            SpanStyle(background = palette.surface.copy(alpha = 0.7f)),
                            ann.start,
                            ann.end
                        )
                    } else {
                        addStyle(
                            SpanStyle(
                                color = Color.Transparent,
                                background = palette.divider.copy(alpha = 0.9f)
                            ),
                            ann.start,
                            ann.end
                        )
                    }
                }
            }
        }
    }

    val quoteModifier = if (slice.isQuoteLine) {
        Modifier
            .drawBehind {
                val barWidth = 2.dp.toPx()
                drawRect(
                    color = palette.quoteBar,
                    topLeft = Offset.Zero,
                    size = androidx.compose.ui.geometry.Size(barWidth, size.height)
                )
            }
            .padding(start = 10.dp)
    } else {
        Modifier
    }

    if (!hasInteractive) {
        BasicText(
            text = displayText,
            style = style,
            modifier = Modifier
                .fillMaxWidth()
                .then(quoteModifier)
        )
        return
    }

    var layoutResult by remember(slice.text) { mutableStateOf<TextLayoutResult?>(null) }
    var sliceCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val hitSlopPx = with(density) { 6.dp.toPx() }
    val latestHudVisibleProvider by rememberUpdatedState(hudVisibleProvider)
    val latestOnDismissHud by rememberUpdatedState(onDismissHud)
    val latestIsSpoilerRevealed by rememberUpdatedState(isSpoilerRevealed)
    val latestOnToggleSpoiler by rememberUpdatedState(onToggleSpoiler)
    val latestOnQuoteClick by rememberUpdatedState(onQuoteClick)
    val latestOnLinkClick by rememberUpdatedState(onLinkClick)
    val latestOnZoneTap by rememberUpdatedState(onZoneTap)

    BasicText(
        text = displayText,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .then(quoteModifier)
            .onGloballyPositioned { sliceCoords = it }
            .pointerInput(slice.text, slice.postId, hitSlopPx) {
                detectTapGestures { pos ->
                    if (latestHudVisibleProvider()) {
                        latestOnDismissHud()
                        return@detectTapGestures
                    }
                    val layout = layoutResult
                    if (layout != null && layout.lineCount > 0 && slice.text.isNotEmpty()) {
                        val offset = layout.getOffsetForPosition(pos)
                            .coerceIn(0, (slice.text.length - 1).coerceAtLeast(0))
                        val bounds = layout.getBoundingBox(offset)
                        val hitGlyph = pos.x >= bounds.left - hitSlopPx &&
                            pos.x <= bounds.right + hitSlopPx &&
                            pos.y >= bounds.top - hitSlopPx &&
                            pos.y <= bounds.bottom + hitSlopPx
                        if (hitGlyph) {
                            val hiddenSpoiler = spoilerAnns.firstOrNull { ann ->
                                offset in ann.start until ann.end &&
                                    !latestIsSpoilerRevealed("${slice.postId}_${ann.item}")
                            }
                            if (hiddenSpoiler != null) {
                                latestOnToggleSpoiler("${slice.postId}_${hiddenSpoiler.item}")
                                return@detectTapGestures
                            }
                            val quoteAnn = slice.text.getStringAnnotations("QUOTE_CLICK", offset, offset)
                                .firstOrNull()
                                ?: slice.text.getStringAnnotations("BARE_THREAD", offset, offset)
                                    .firstOrNull()
                            if (quoteAnn != null) {
                                latestOnQuoteClick(quoteAnn.item)
                                return@detectTapGestures
                            }
                            val linkAnn = slice.text.getStringAnnotations("LINK_CLICK", offset, offset)
                                .firstOrNull()
                            if (linkAnn != null) {
                                latestOnLinkClick(linkAnn.item)
                                return@detectTapGestures
                            }
                            val revealedSpoiler = spoilerAnns.firstOrNull { ann ->
                                offset in ann.start until ann.end
                            }
                            if (revealedSpoiler != null) {
                                latestOnToggleSpoiler("${slice.postId}_${revealedSpoiler.item}")
                                return@detectTapGestures
                            }
                        }
                    }
                    val xInViewport = sliceCoords?.let { sc ->
                        val vc = viewportCoordsProvider()
                        if (vc != null && sc.isAttached && vc.isAttached) {
                            vc.localPositionOf(sc, pos).x
                        } else {
                            null
                        }
                    } ?: pos.x
                    latestOnZoneTap(xInViewport)
                }
            }
    )
}

@Composable
private fun ReaderBottomDock(
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    settings: NovelReaderSettings,
    activePanel: ReaderControlPanel,
    onSelectPanel: (ReaderControlPanel) -> Unit,
    currentPageIdx: Int,
    totalLocalPages: Int,
    currentServerPage: Int,
    totalServerPages: Int,
    currentAnchorPostId: String?,
    sourcePosts: List<NovelSourcePost>,
    hasReplyDraft: Boolean,
    reducedMotion: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onSelectLocalPage: (Int) -> Unit,
    onJumpToServerPage: (Int) -> Unit,
    onJumpToPost: (String) -> Unit,
    onOpenReply: () -> Unit,
    onUpdateSettings: (NovelReaderSettings) -> Unit
) {
    val dockShape = if (isMiuix) {
        SmoothRoundedCornerShape(26.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }
    val dockBorder = if (isMiuix) {
        BorderStroke(
            0.85.dp,
            if (palette.isDark) Color.White.copy(alpha = 0.09f) else palette.divider.copy(alpha = 0.75f)
        )
    } else {
        BorderStroke(0.5.dp, palette.divider)
    }
    val dockOuterModifier = if (isMiuix) {
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    } else {
        Modifier.fillMaxWidth()
    }

    var displayPanel by remember { mutableStateOf(ReaderControlPanel.PAPER) }
    if (activePanel != ReaderControlPanel.NONE && displayPanel != activePanel) {
        displayPanel = activePanel
    }

    Surface(
        modifier = dockOuterModifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {},
        shape = dockShape,
        color = palette.hudContainer,
        border = dockBorder,
        shadowElevation = if (isMiuix) 6.dp else 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isMiuix) Modifier else Modifier.navigationBarsPadding())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (isMiuix) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp)
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(palette.divider.copy(alpha = 0.85f))
                )
            }

            AnimatedVisibility(
                visible = activePanel != ReaderControlPanel.NONE,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    expandVertically(
                        tween(220, easing = MiooMotion.EaseDrawer),
                        expandFrom = Alignment.Bottom
                    ) + fadeIn(tween(180, easing = MiooMotion.EaseOut))
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    shrinkVertically(
                        tween(180, easing = FastOutSlowInEasing),
                        shrinkTowards = Alignment.Bottom
                    ) + fadeOut(tween(120))
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedContent(
                        targetState = displayPanel,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(tween(160, delayMillis = 30, easing = MiooMotion.EaseOut)) togetherWith
                                    fadeOut(tween(100))) using
                                    SizeTransform(clip = true) { _, _ ->
                                        tween(220, easing = MiooMotion.EaseDrawer)
                                    }
                            }
                        },
                        label = "readerControlPanel"
                    ) { panel ->
                        when (panel) {
                            ReaderControlPanel.JUMP -> JumpControlPanel(
                                palette = palette,
                                isMiuix = isMiuix,
                                currentServerPage = currentServerPage,
                                totalServerPages = totalServerPages,
                                currentAnchorPostId = currentAnchorPostId,
                                sourcePosts = sourcePosts,
                                onJumpToServerPage = onJumpToServerPage,
                                onJumpToPost = onJumpToPost
                            )
                            ReaderControlPanel.PAPER -> PaperThemePanel(
                                palette = palette,
                                isMiuix = isMiuix,
                                selectedTheme = settings.paperTheme,
                                onSelectTheme = { theme ->
                                    onUpdateSettings(settings.copy(paperTheme = theme))
                                }
                            )
                            ReaderControlPanel.TYPOGRAPHY -> TypographyPanel(
                                palette = palette,
                                isMiuix = isMiuix,
                                settings = settings,
                                onUpdateSettings = onUpdateSettings
                            )
                            ReaderControlPanel.PAGING -> PagingPanel(
                                palette = palette,
                                isMiuix = isMiuix,
                                settings = settings,
                                onUpdateSettings = onUpdateSettings
                            )
                            ReaderControlPanel.NONE -> Unit
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Local page progress slider row
            var sliderDraftIdx by remember(currentPageIdx, totalLocalPages) {
                mutableStateOf<Int?>(null)
            }
            val displayPageIdx = sliderDraftIdx ?: currentPageIdx
            val maxIdx = (totalLocalPages - 1).coerceAtLeast(1)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val navShape = if (isMiuix) SmoothRoundedCornerShape(10.dp) else RoundedCornerShape(8.dp)
                Row(
                    modifier = Modifier
                        .clip(navShape)
                        .clickable(onClick = onPreviousPage)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "上一页",
                        tint = palette.text,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "上一页",
                        fontSize = 12.sp,
                        color = palette.text
                    )
                }

                ReaderSlider(
                    value = if (totalLocalPages <= 1) 0f else displayPageIdx.toFloat(),
                    onValueChange = { raw ->
                        if (totalLocalPages > 1) {
                            sliderDraftIdx = raw.roundToInt().coerceIn(0, totalLocalPages - 1)
                        }
                    },
                    onValueChangeFinished = {
                        val target = sliderDraftIdx
                        sliderDraftIdx = null
                        if (target != null && totalLocalPages > 1) {
                            onSelectLocalPage(target)
                        }
                    },
                    enabled = totalLocalPages > 1,
                    valueRange = 0f..maxIdx.toFloat(),
                    palette = palette,
                    isMiuix = isMiuix,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier
                        .clip(navShape)
                        .clickable(onClick = onNextPage)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "下一页",
                        fontSize = 12.sp,
                        color = palette.text
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "下一页",
                        tint = palette.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (sliderDraftIdx != null && totalLocalPages > 0) {
                Text(
                    text = "松手跳至阅读页 ${(sliderDraftIdx ?: 0) + 1} / $totalLocalPages 页",
                    fontSize = 11.sp,
                    color = palette.accent,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 2.dp, bottom = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 5 bottom control tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DockTabButton(
                    icon = if (isMiuix) HyperIcons.ReadingBook else Icons.AutoMirrored.Outlined.FormatListBulleted,
                    label = "目录",
                    selected = activePanel == ReaderControlPanel.JUMP,
                    palette = palette,
                    isMiuix = isMiuix,
                    onClick = { onSelectPanel(ReaderControlPanel.JUMP) }
                )
                DockTabButton(
                    icon = if (isMiuix) HyperIcons.Palette else Icons.Outlined.Palette,
                    label = "纸张",
                    selected = activePanel == ReaderControlPanel.PAPER,
                    palette = palette,
                    isMiuix = isMiuix,
                    onClick = { onSelectPanel(ReaderControlPanel.PAPER) }
                )
                DockTabButton(
                    icon = Icons.Outlined.FormatSize,
                    label = "排版",
                    selected = activePanel == ReaderControlPanel.TYPOGRAPHY,
                    palette = palette,
                    isMiuix = isMiuix,
                    onClick = { onSelectPanel(ReaderControlPanel.TYPOGRAPHY) }
                )
                DockTabButton(
                    icon = if (isMiuix) HyperIcons.SystemTune else Icons.Outlined.Tune,
                    label = "翻页",
                    selected = activePanel == ReaderControlPanel.PAGING,
                    palette = palette,
                    isMiuix = isMiuix,
                    onClick = { onSelectPanel(ReaderControlPanel.PAGING) }
                )
                DockTabButton(
                    icon = if (isMiuix) HyperIcons.ComposePen else Icons.Outlined.Edit,
                    label = "回复",
                    selected = false,
                    showBadgeDot = hasReplyDraft,
                    palette = palette,
                    isMiuix = isMiuix,
                    onClick = onOpenReply
                )
            }
        }
    }
}

@Composable
private fun ReaderSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    if (isMiuix) {
        var isPointerDown by remember { mutableStateOf(false) }
        var hasPendingChange by remember { mutableStateOf(false) }
        val latestFinished by rememberUpdatedState(onValueChangeFinished)
        LaunchedEffect(isPointerDown, hasPendingChange) {
            if (!isPointerDown && hasPendingChange) {
                hasPendingChange = false
                latestFinished?.invoke()
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                if (hasPendingChange) {
                    hasPendingChange = false
                    latestFinished?.invoke()
                }
            }
        }
        val safeMax = if (valueRange.endInclusive > valueRange.start) {
            valueRange.endInclusive
        } else {
            valueRange.start + 1f
        }
        MiuixSlider(
            progress = value.coerceIn(valueRange.start, safeMax),
            minValue = valueRange.start,
            maxValue = safeMax,
            onProgressChange = { raw ->
                onValueChange(raw.coerceIn(valueRange.start, safeMax))
                if (latestFinished != null) {
                    hasPendingChange = true
                }
            },
            height = 24.dp,
            colors = MiuixSliderDefaults.sliderColors(
                foregroundColor = palette.accent,
                disabledForegroundColor = palette.secondaryText.copy(alpha = 0.45f),
                backgroundColor = palette.divider.copy(alpha = 0.55f)
            ),
            effect = true,
            enabled = enabled,
            modifier = modifier.pointerInput(enabled) {
                if (!enabled) {
                    isPointerDown = false
                    return@pointerInput
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        if (anyPressed != isPointerDown) {
                            isPointerDown = anyPressed
                        }
                    }
                }
            }
        )
    } else {
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.divider,
                disabledThumbColor = palette.secondaryText,
                disabledActiveTrackColor = palette.divider,
                disabledInactiveTrackColor = palette.divider
            ),
            modifier = modifier
        )
    }
}

@Composable
private fun DockTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    showBadgeDot: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (selected) palette.accent else palette.secondaryText
    val interaction = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interaction, MiooMotion.ScalePress)
    val shape = if (isMiuix) SmoothRoundedCornerShape(12.dp) else RoundedCornerShape(10.dp)
    val bgColor = if (isMiuix && selected) palette.accent.copy(alpha = 0.12f) else Color.Transparent
    Column(
        modifier = Modifier
            .graphicsPressScale(pressScale)
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint
        )
    }
}

@Composable
private fun JumpControlPanel(
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    currentServerPage: Int,
    totalServerPages: Int,
    currentAnchorPostId: String?,
    sourcePosts: List<NovelSourcePost>,
    onJumpToServerPage: (Int) -> Unit,
    onJumpToPost: (String) -> Unit
) {
    var targetPage by remember(currentServerPage, totalServerPages) {
        mutableIntStateOf(currentServerPage.coerceIn(1, totalServerPages))
    }
    val directoryPosts = remember(sourcePosts) {
        sourcePosts.filter { it.post.id != "9999999" }
    }
    val hasMultipleServerPages = totalServerPages > 1

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasMultipleServerPages) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "串页跳转",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.text
                    )
                    Text(
                        text = "串页 $currentServerPage / $totalServerPages",
                        style = TextStyle(
                            fontSize = 12.sp,
                            color = palette.secondaryText,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderChipButton(
                        label = "-1",
                        palette = palette,
                        isMiuix = isMiuix,
                        enabled = targetPage > 1,
                        onClick = { targetPage = (targetPage - 1).coerceAtLeast(1) }
                    )
                    ReaderSlider(
                        value = targetPage.toFloat(),
                        onValueChange = { targetPage = it.roundToInt().coerceIn(1, totalServerPages) },
                        valueRange = 1f..totalServerPages.toFloat(),
                        palette = palette,
                        isMiuix = isMiuix,
                        modifier = Modifier.weight(1f)
                    )
                    ReaderChipButton(
                        label = "+1",
                        palette = palette,
                        isMiuix = isMiuix,
                        enabled = targetPage < totalServerPages,
                        onClick = { targetPage = (targetPage + 1).coerceAtMost(totalServerPages) }
                    )
                    val accentTextColor = if (palette.isDark) Color(0xFF0E1116) else Color.White
                    val jumpShape = if (isMiuix) SmoothRoundedCornerShape(12.dp) else RoundedCornerShape(8.dp)
                    val jumpInteraction = remember { MutableInteractionSource() }
                    val jumpPressScale = rememberPressScale(jumpInteraction, MiooMotion.ScalePress)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .graphicsPressScale(jumpPressScale)
                            .clip(jumpShape)
                            .background(palette.accent)
                            .clickable(
                                interactionSource = jumpInteraction,
                                indication = LocalIndication.current
                            ) { onJumpToServerPage(targetPage) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "跳转 $targetPage",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = accentTextColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "本段目录",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text
                )
                Text(
                    text = "已载入 ${directoryPosts.size} 层 · 点击直达",
                    fontSize = 11.5.sp,
                    color = palette.secondaryText
                )
            }

            if (directoryPosts.isEmpty()) {
                Text(
                    text = "暂无可跳转楼层",
                    fontSize = 12.sp,
                    color = palette.secondaryText,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val dirListState = rememberLazyListState()
                LaunchedEffect(currentAnchorPostId, directoryPosts) {
                    val idx = directoryPosts.indexOfFirst { it.post.id == currentAnchorPostId }
                    if (idx >= 0) {
                        dirListState.scrollToItem((idx - 1).coerceAtLeast(0))
                    }
                }

                val hasMainPost = directoryPosts.firstOrNull()?.isMainPost == true
                val cardShape = if (isMiuix) SmoothRoundedCornerShape(16.dp) else RoundedCornerShape(14.dp)
                val cardBorder = if (isMiuix) null else BorderStroke(0.5.dp, palette.divider)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = palette.surface,
                    border = cardBorder
                ) {
                    LazyColumn(
                        state = dirListState,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 188.dp)
                    ) {
                        itemsIndexed(
                            items = directoryPosts,
                            key = { _, src -> src.post.id }
                        ) { index, source ->
                            val isCurrent = source.post.id == currentAnchorPostId
                            val snippet = source.previewSnippet.ifEmpty {
                                DefaultNovelFloorPreviewCache.getOrCompute(source.post)
                            }
                            val floorBadge = when {
                                source.isMainPost -> "主楼"
                                hasMainPost -> "${source.floorIndex}楼"
                                else -> "#${index + 1}"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .background(
                                        if (isCurrent) palette.accent.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .clickable { onJumpToPost(source.post.id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = floorBadge,
                                    style = TextStyle(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isCurrent) palette.accent else palette.secondaryText,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1
                                )
                                if (source.post.isPo && !source.isMainPost) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "PO",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(palette.accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = snippet,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 13.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrent) palette.accent else palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (hasMultipleServerPages) "P${source.pageNumber}" else "No.${source.post.id}",
                                    style = TextStyle(
                                        fontSize = 10.5.sp,
                                        color = if (isCurrent) palette.accent else palette.secondaryText,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1
                                )
                            }
                            if (index < directoryPosts.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    thickness = 0.5.dp,
                                    color = palette.divider.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperThemePanel(
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    selectedTheme: NovelPaperTheme,
    onSelectTheme: (NovelPaperTheme) -> Unit
) {
    val checkIcon = if (isMiuix) MiuixIcons.Check else Icons.Outlined.Check
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "纸张配色",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (theme in NovelPaperTheme.entries) {
                val selected = theme == selectedTheme
                val label = when (theme) {
                    NovelPaperTheme.AUTO -> "跟随"
                    NovelPaperTheme.WARM_PAPER -> "暖纸"
                    NovelPaperTheme.PURE_PAPER -> "素白"
                    NovelPaperTheme.EYE_GREEN -> "护眼青"
                    NovelPaperTheme.NIGHT_INK -> "墨夜"
                    NovelPaperTheme.AMOLED_BLACK -> "纯黑"
                }
                Column(
                    modifier = Modifier
                        .clip(if (isMiuix) SmoothRoundedCornerShape(12.dp) else RoundedCornerShape(10.dp))
                        .clickable { onSelectTheme(theme) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, palette.accent, CircleShape)
                                } else {
                                    Modifier.border(0.75.dp, palette.divider, CircleShape)
                                }
                            )
                            .padding(2.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (theme == NovelPaperTheme.AUTO) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(resolveNovelPaperPalette(NovelPaperTheme.WARM_PAPER, false).swatchColor)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(resolveNovelPaperPalette(NovelPaperTheme.NIGHT_INK, true).swatchColor)
                                )
                            }
                        } else {
                            val swatchPalette = resolveNovelPaperPalette(theme, false)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(swatchPalette.swatchColor)
                            )
                        }
                        if (selected) {
                            if (theme == NovelPaperTheme.AUTO) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(palette.hudContainer.copy(alpha = 0.88f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = checkIcon,
                                        contentDescription = "已选中",
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = checkIcon,
                                    contentDescription = "已选中",
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) palette.accent else palette.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun TypographyPanel(
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    settings: NovelReaderSettings,
    onUpdateSettings: (NovelReaderSettings) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 字号
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("字号", fontSize = 13.sp, color = palette.text, modifier = Modifier.width(56.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderChipButton(
                    label = "A-",
                    palette = palette,
                    isMiuix = isMiuix,
                    enabled = settings.fontSizeSp > NovelReaderSettings.MIN_FONT_SIZE_SP,
                    onClick = {
                        val next = (settings.fontSizeSp - 0.5f)
                            .coerceAtLeast(NovelReaderSettings.MIN_FONT_SIZE_SP)
                        onUpdateSettings(settings.copy(fontSizeSp = next))
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%.1f", settings.fontSizeSp),
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.text,
                        fontFeatureSettings = "tnum"
                    )
                )
                ReaderChipButton(
                    label = "A+",
                    palette = palette,
                    isMiuix = isMiuix,
                    enabled = settings.fontSizeSp < NovelReaderSettings.MAX_FONT_SIZE_SP,
                    onClick = {
                        val next = (settings.fontSizeSp + 0.5f)
                            .coerceAtMost(NovelReaderSettings.MAX_FONT_SIZE_SP)
                        onUpdateSettings(settings.copy(fontSizeSp = next))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 行距
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("行距", fontSize = 13.sp, color = palette.text, modifier = Modifier.width(56.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderChipButton(
                    label = "-",
                    palette = palette,
                    isMiuix = isMiuix,
                    enabled = settings.lineHeightMultiplier > NovelReaderSettings.MIN_LINE_HEIGHT_MULTIPLIER + 0.001f,
                    onClick = {
                        val next = ((settings.lineHeightMultiplier - 0.05f) * 100f).roundToInt() / 100f
                        onUpdateSettings(
                            settings.copy(
                                lineHeightMultiplier = next.coerceAtLeast(NovelReaderSettings.MIN_LINE_HEIGHT_MULTIPLIER)
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%.2f×", settings.lineHeightMultiplier),
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.text,
                        fontFeatureSettings = "tnum"
                    )
                )
                ReaderChipButton(
                    label = "+",
                    palette = palette,
                    isMiuix = isMiuix,
                    enabled = settings.lineHeightMultiplier < NovelReaderSettings.MAX_LINE_HEIGHT_MULTIPLIER - 0.001f,
                    onClick = {
                        val next = ((settings.lineHeightMultiplier + 0.05f) * 100f).roundToInt() / 100f
                        onUpdateSettings(
                            settings.copy(
                                lineHeightMultiplier = next.coerceAtMost(NovelReaderSettings.MAX_LINE_HEIGHT_MULTIPLIER)
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 页边距
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("页边距", fontSize = 13.sp, color = palette.text, modifier = Modifier.width(56.dp))
            ReaderSegmentedControl(
                options = listOf(16 to "窄", 22 to "适中", 28 to "宽"),
                selected = settings.horizontalPaddingDp,
                palette = palette,
                isMiuix = isMiuix,
                onSelect = { dpValue ->
                    onUpdateSettings(settings.copy(horizontalPaddingDp = dpValue))
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 字体
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("字体", fontSize = 13.sp, color = palette.text, modifier = Modifier.width(56.dp))
            ReaderSegmentedControl(
                options = listOf(false to "默认", true to "衬线"),
                selected = settings.useSerifFont,
                palette = palette,
                isMiuix = isMiuix,
                onSelect = { serif ->
                    onUpdateSettings(settings.copy(useSerifFont = serif))
                },
                modifier = Modifier.weight(1f)
            )
        }

        // 首行缩进 + 显示楼层分隔
        if (isMiuix) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SmoothRoundedCornerShape(14.dp),
                color = palette.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("首行缩进", fontSize = 13.sp, color = palette.text)
                        DaoSwitch(
                            checked = settings.indentFirstLine,
                            onCheckedChange = { onUpdateSettings(settings.copy(indentFirstLine = it)) }
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider.copy(alpha = 0.7f))
                    ReaderSwitchRow(
                        title = "显示楼层分隔",
                        subtitle = "在每条回复前显示楼号与身份",
                        checked = settings.showFloorMeta,
                        palette = palette,
                        onCheckedChange = { onUpdateSettings(settings.copy(showFloorMeta = it)) }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("首行缩进", fontSize = 13.sp, color = palette.text)
                DaoSwitch(
                    checked = settings.indentFirstLine,
                    onCheckedChange = { onUpdateSettings(settings.copy(indentFirstLine = it)) }
                )
            }
            ReaderSwitchRow(
                title = "显示楼层分隔",
                subtitle = "在每条回复前显示楼号与身份",
                checked = settings.showFloorMeta,
                palette = palette,
                onCheckedChange = { onUpdateSettings(settings.copy(showFloorMeta = it)) }
            )
        }
    }
}

@Composable
private fun PagingPanel(
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    settings: NovelReaderSettings,
    onUpdateSettings: (NovelReaderSettings) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("翻页方式", fontSize = 13.sp, color = palette.text, modifier = Modifier.width(64.dp))
            ReaderSegmentedControl(
                options = listOf(
                    NovelPageTurnMode.SLIDE to "滑动",
                    NovelPageTurnMode.FADE to "淡入",
                    NovelPageTurnMode.NONE to "无动画"
                ),
                selected = settings.pageTurnMode,
                palette = palette,
                isMiuix = isMiuix,
                onSelect = { mode ->
                    onUpdateSettings(settings.copy(pageTurnMode = mode))
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (isMiuix) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SmoothRoundedCornerShape(16.dp),
                color = palette.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderSwitchRow(
                        title = "音量键翻页",
                        subtitle = "音量下键下一页，音量上键上一页",
                        checked = settings.volumeKeyPagingEnabled,
                        palette = palette,
                        onCheckedChange = { onUpdateSettings(settings.copy(volumeKeyPagingEnabled = it)) }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = palette.divider.copy(alpha = 0.7f))
                    ReaderSwitchRow(
                        title = "反转音量键",
                        subtitle = "音量上键下一页，音量下键上一页",
                        checked = settings.volumeKeyReversed,
                        enabled = settings.volumeKeyPagingEnabled,
                        palette = palette,
                        onCheckedChange = { onUpdateSettings(settings.copy(volumeKeyReversed = it)) }
                    )
                }
            }
        } else {
            ReaderSwitchRow(
                title = "音量键翻页",
                subtitle = "音量下键下一页，音量上键上一页",
                checked = settings.volumeKeyPagingEnabled,
                palette = palette,
                onCheckedChange = { onUpdateSettings(settings.copy(volumeKeyPagingEnabled = it)) }
            )
            ReaderSwitchRow(
                title = "反转音量键",
                subtitle = "音量上键下一页，音量下键上一页",
                checked = settings.volumeKeyReversed,
                enabled = settings.volumeKeyPagingEnabled,
                palette = palette,
                onCheckedChange = { onUpdateSettings(settings.copy(volumeKeyReversed = it)) }
            )
        }
    }
}

@Composable
private fun ReaderSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: NovelPaperPalette,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = palette.text.copy(alpha = alpha)
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = palette.secondaryText.copy(alpha = alpha)
            )
        }
        DaoSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun <T> ReaderSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isMiuix) {
        val trackShape = SmoothRoundedCornerShape(13.dp)
        val pillShape = SmoothRoundedCornerShape(10.dp)
        val activeFg = if (palette.isDark) Color(0xFF0E1116) else Color.White
        Row(
            modifier = modifier
                .clip(trackShape)
                .background(palette.surface)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val interaction = remember { MutableInteractionSource() }
                val pressScale = rememberPressScale(interaction, MiooMotion.ScalePress)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 32.dp)
                        .graphicsPressScale(pressScale)
                        .clip(pillShape)
                        .background(if (isSelected) palette.accent else Color.Transparent)
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current
                        ) { onSelect(value) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) activeFg else palette.text,
                        maxLines = 1
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                ReaderChipButton(
                    label = label,
                    palette = palette,
                    isMiuix = false,
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ReaderChipButton(
    label: String,
    palette: NovelPaperPalette,
    isMiuix: Boolean,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bgColor = when {
        selected -> palette.accent.copy(alpha = 0.16f)
        else -> palette.surface
    }
    val textColor = when {
        !enabled -> palette.secondaryText.copy(alpha = 0.45f)
        selected -> palette.accent
        else -> palette.text
    }
    val shape = if (isMiuix) SmoothRoundedCornerShape(12.dp) else RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interaction, MiooMotion.ScalePress, enabled = enabled)
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .graphicsPressScale(pressScale)
            .clip(shape)
            .background(bgColor)
            .then(
                if (isMiuix) {
                    Modifier
                } else {
                    val borderColor = if (selected) palette.accent else palette.divider
                    Modifier.border(0.75.dp, borderColor, shape)
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1
        )
    }
}
