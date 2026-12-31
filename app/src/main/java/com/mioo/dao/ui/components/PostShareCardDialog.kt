package com.mioo.dao.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTopBarColor
import com.mioo.dao.utils.DiceRulePreset
import com.mioo.dao.utils.PostShareCardExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal fun resolveRememberedShareCardTheme(
    storedName: String?,
    greenIslandUnlocked: Boolean,
    webClassicUnlocked: Boolean
): ShareCardTheme {
    val parsed = storedName?.let { name -> ShareCardTheme.entries.firstOrNull { it.name == name } }
        ?: return ShareCardTheme.PAPER
    val visible = visibleShareCardThemes(
        greenIslandUnlocked = greenIslandUnlocked,
        webClassicUnlocked = webClassicUnlocked
    )
    return if (parsed in visible) parsed else ShareCardTheme.PAPER
}

internal fun quotedInThreadPostIds(
    selectedPosts: List<PostData>,
    availablePosts: List<PostData>,
    selectedIds: List<String>,
    maxCount: Int = 8
): List<String> {
    val remaining = (maxCount - selectedIds.size).coerceAtLeast(0)
    if (remaining == 0) return emptyList()
    val availableIds = availablePosts.asSequence().map { it.id }.toSet()
    val selectedSet = selectedIds.toSet()
    return selectedPosts
        .asSequence()
        .flatMap { shareContextIds(it, include = true).asSequence() }
        .filter { it in availableIds && it !in selectedSet }
        .distinct()
        .take(remaining)
        .toList()
}

@Composable
fun PostShareCardDialog(
    initialPostId: String, posts: List<PostData>, threadId: String, title: String,
    boardName: String, mainPost: PostData?,
    resolveContexts: suspend (List<PostData>) -> Map<String, PostData>,
    showBranding: Boolean,
    dicePreset: DiceRulePreset?, onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { SettingsDataStore.getInstance(context) }
    val greenIslandUnlocked by store.shareCardGreenIslandUnlockedFlow.collectAsState(initial = false)
    val webClassicUnlocked by store.webClassicThemeUnlockedFlow.collectAsState(initial = false)
    var titleTapCount by remember { mutableIntStateOf(0) }
    var lastTitleTapMs by remember { mutableLongStateOf(0L) }
    val parent = rememberCompositionContext()
    var selectedIds by rememberSaveable(initialPostId) { mutableStateOf(listOf(initialPostId)) }
    var theme by remember { mutableStateOf(ShareCardTheme.PAPER) }
    var hideCookie by rememberSaveable { mutableStateOf(false) }
    var includeContext by rememberSaveable { mutableStateOf(true) }
    var includeImages by rememberSaveable { mutableStateOf(true) }
    var branding by rememberSaveable { mutableStateOf(showBranding) }
    var showSelection by rememberSaveable { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    var userChangedTheme by remember { mutableStateOf(false) }
    var userChangedHideCookie by remember { mutableStateOf(false) }
    var userChangedIncludeContext by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val savedThemeName = store.shareCardThemeFlow.first()
        val savedHideCookie = store.shareCardHideCookieFlow.first()
        val savedIncludeContext = store.shareCardIncludeContextFlow.first()
        val savedGreenIsland = store.shareCardGreenIslandUnlockedFlow.first()
        val savedWebClassic = store.webClassicThemeUnlockedFlow.first()
        if (!userChangedTheme) {
            theme = resolveRememberedShareCardTheme(savedThemeName, savedGreenIsland, savedWebClassic)
        }
        if (!userChangedHideCookie) {
            hideCookie = savedHideCookie
        }
        if (!userChangedIncludeContext) {
            includeContext = savedIncludeContext
        }
    }

    fun selectTheme(option: ShareCardTheme) {
        userChangedTheme = true
        theme = option
        scope.launch { store.saveShareCardTheme(option.name) }
    }

    fun toggleHideCookie(next: Boolean) {
        userChangedHideCookie = true
        hideCookie = next
        scope.launch { store.saveShareCardHideCookie(next) }
    }

    fun toggleIncludeContext(next: Boolean) {
        userChangedIncludeContext = true
        includeContext = next
        scope.launch { store.saveShareCardIncludeContext(next) }
    }

    val selectedPosts = remember(posts, selectedIds) { posts.filter { it.id in selectedIds } }
    val hasAttachedImages = remember(selectedPosts) { selectedPosts.any { !it.imageUrl.isNullOrBlank() } }
    var contextPosts by remember { mutableStateOf(posts.associateBy { it.id }) }
    var contextLoading by remember { mutableStateOf(true) }
    LaunchedEffect(selectedPosts, includeContext) {
        contextLoading = true
        try {
            contextPosts = if (includeContext) resolveContexts(selectedPosts) else emptyMap()
        } finally { contextLoading = false }
    }
    val qr = remember(threadId) { PostShareCardExporter.qrCode(threadId) }

    var imageUrlCache by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var imagesLoading by remember { mutableStateOf(false) }
    var failedImagePostIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var imageRetry by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedPosts, includeImages, imageRetry) {
        if (!includeImages || selectedPosts.none { !it.imageUrl.isNullOrBlank() }) {
            imagesLoading = false
            failedImagePostIds = emptyList()
            return@LaunchedEffect
        }
        imagesLoading = true
        try {
            val (updatedCache, loaded) = PostShareCardExporter.loadImagesBestEffort(
                context = context,
                posts = selectedPosts,
                cachedByUrl = imageUrlCache
            )
            imageUrlCache = updatedCache
            failedImagePostIds = loaded.failedPostIds
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            imagesLoading = false
        }
    }

    val previewImages = remember(selectedPosts, includeImages, imageUrlCache) {
        if (!includeImages) emptyMap()
        else selectedPosts.mapNotNull { post ->
            val url = post.imageUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            imageUrlCache[url]?.let { post.id to it }
        }.toMap()
    }

    val reducedMotion = isReducedMotionEnabled()
    val visibility = remember { MutableTransitionState(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }
    LaunchedEffect(closing, visibility.isIdle, visibility.currentState) {
        if (closing && visibility.isIdle && !visibility.currentState) onDismiss()
    }
    fun requestDismiss() {
        if (!exporting && !closing) {
            closing = true
            visibility.targetState = false
        }
    }

    fun export(save: Boolean) {
        if (exporting || (includeContext && contextLoading) || selectedPosts.isEmpty()) return
        exporting = true
        // Capture one immutable export configuration; later UI changes cannot change the image midway.
        val exportPosts = selectedPosts
        val exportTheme = theme
        val exportHide = hideCookie
        val exportContext = includeContext
        val exportBranding = branding
        val exportIncludeImages = includeImages
        val exportContexts = contextPosts
        val cachedUrls = imageUrlCache
        scope.launch {
            var bitmap: android.graphics.Bitmap? = null
            var completed = false
            try {
                val images = if (exportIncludeImages) {
                    val missingPosts = exportPosts.filter { post ->
                        val url = post.imageUrl?.takeIf { it.isNotBlank() }
                        url != null && url !in cachedUrls
                    }
                    val fetchedMissing = if (missingPosts.isNotEmpty()) {
                        PostShareCardExporter.loadImages(context, missingPosts)
                    } else emptyMap()
                    exportPosts.mapNotNull { post ->
                        val url = post.imageUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val resolved = cachedUrls[url] ?: fetchedMissing[post.id]
                        resolved?.let { post.id to it }
                    }.toMap()
                } else emptyMap()
                bitmap = PostShareCardExporter.render(context, parent) {
                    PostShareCardContent(exportPosts, threadId, boardName, title, exportTheme,
                        exportHide, exportContext, exportBranding, exportContexts,
                        mainPost, qr, dicePreset, Modifier.width(360.dp), imageBitmaps = images)
                }
                val savedUri = PostShareCardExporter.saveToAlbum(context, bitmap)
                Toast.makeText(context, "已保存至 Pictures/MiooDao", Toast.LENGTH_LONG).show()
                if (!save) PostShareCardExporter.shareImage(context, savedUri)
                completed = true
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (error: Exception) {
                Toast.makeText(context, error.message ?: "生成失败，请重试", Toast.LENGTH_LONG).show()
            } catch (_: OutOfMemoryError) {
                Toast.makeText(context, "图片过大，请减少勾选楼层后重试", Toast.LENGTH_LONG).show()
            } finally {
                bitmap?.recycle()
                exporting = false
            }
            if (completed) requestDismiss()
        }
    }
    var pendingSaveOnly by remember { mutableStateOf(true) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) export(pendingSaveOnly) else Toast.makeText(context, "保存和分享图片需要存储权限，仍可分享文本链接", Toast.LENGTH_LONG).show()
    }
    fun requestExport(saveOnly: Boolean) {
        pendingSaveOnly = saveOnly
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else export(saveOnly)
    }
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = true)
    BackHandler {
        if (showSelection) showSelection = false else requestDismiss()
    }
    val pageBackground = readingBackground()
    val topBarColor = readingTopBarColor()
    val sheetCardColor = readingCardColor()
    AnimatedVisibility(visibleState = visibility,
        enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 12 },
        exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 12 },
        modifier = Modifier.fillMaxSize().zIndex(100f)) {
        Box(Modifier.fillMaxSize().zIndex(100f).background(pageBackground)
            .clickable(interactionSource = remember { MutableInteractionSource() },
                indication = null) { }) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(topBarColor)
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "生成分享卡片",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val now = System.currentTimeMillis()
                                val nextCount = if (now - lastTitleTapMs > 1500L) 1 else titleTapCount + 1
                                lastTitleTapMs = now
                                if (nextCount >= 5) {
                                    titleTapCount = 0
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectTheme(ShareCardTheme.GREEN_ISLAND)
                                    if (!greenIslandUnlocked) {
                                        scope.launch { store.saveShareCardGreenIslandUnlocked(true) }
                                        Toast.makeText(context, "已解锁「早苗绿」分享卡片与应用主题 ( ´_ゝ`)旦", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "已切换隐藏配色「早苗绿」( ´_ゝ`)旦", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    titleTapCount = nextCount
                                }
                            }
                    )
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (showSelection) 180f else 0f,
                        animationSpec = if (reducedMotion) snap() else MiooMotion.tweenOut(220),
                        label = "floorPickerArrow"
                    )
                    val floorPillBg by animateColorAsState(
                        targetValue = if (showSelection) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
                        label = "floorPickerBg"
                    )
                    val floorPillFg by animateColorAsState(
                        targetValue = if (showSelection) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
                        label = "floorPickerFg"
                    )
                    Surface(
                        onClick = { showSelection = !showSelection },
                        enabled = !exporting,
                        shape = CircleShape,
                        color = floorPillBg
                    ) {
                        Row(
                            Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "选楼 ${selectedPosts.size}/8",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = floorPillFg,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = floorPillFg,
                                modifier = Modifier.size(18.dp).rotate(arrowRotation)
                            )
                        }
                    }
                    IconButton(onClick = { requestDismiss() }, enabled = !exporting && !closing) {
                        Icon(Icons.Default.Close, "关闭")
                    }
                }

                // Pinned loading indicator outside the scroll area so progress is always visible.
                AnimatedVisibility(
                    visible = imagesLoading || (includeContext && contextLoading) || exporting,
                    enter = MiooMotion.accordionEnter(reducedMotion),
                    exit = MiooMotion.accordionExit(reducedMotion)
                ) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                AnimatedVisibility(
                    visible = selectedPosts.size > 1,
                    enter = MiooMotion.accordionEnter(reducedMotion),
                    exit = MiooMotion.accordionExit(reducedMotion)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(topBarColor)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        selectedPosts.forEach { post ->
                            val chipLabel = if (post.id == threadId) "串首" else "No.${post.id}"
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                onClick = { if (!exporting && selectedIds.size > 1) selectedIds = selectedIds - post.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        chipLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "移除 $chipLabel",
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = includeImages && failedImagePostIds.isNotEmpty(),
                    enter = MiooMotion.accordionEnter(reducedMotion),
                    exit = MiooMotion.accordionExit(reducedMotion)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "部分附图加载失败 (${failedImagePostIds.size})",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { imageRetry++ },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("重试", fontSize = 12.sp) }
                        TextButton(
                            onClick = { includeImages = false },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("仅文字", fontSize = 12.sp) }
                    }
                }

                val isAppDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(pageBackground)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val currentDensity = LocalDensity.current
                    val previewBorder = if (theme == ShareCardTheme.GREEN_ISLAND || theme == ShareCardTheme.WEB_CLASSIC) {
                        null
                    } else {
                        BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isAppDark) 0.16f else 0.30f)
                        )
                    }
                    CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, 1f)) {
                        Surface(
                            shape = RoundedCornerShape((56f / 3f).dp),
                            color = Color.Transparent,
                            shadowElevation = 0.dp,
                            border = previewBorder,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
                        ) {
                            PostShareCardContent(
                                selectedPosts = selectedPosts,
                                threadId = threadId,
                                boardName = boardName,
                                title = title,
                                cardTheme = theme,
                                hideCookie = hideCookie,
                                includeContext = includeContext,
                                showBranding = branding,
                                contextPosts = contextPosts,
                                mainPost = mainPost,
                                qrBitmap = qr,
                                dicePreset = dicePreset,
                                modifier = Modifier.fillMaxWidth(),
                                imageBitmaps = previewImages
                            )
                        }
                    }
                }

                Surface(
                    color = sheetCardColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                        )
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                Modifier.fillMaxWidth().height(38.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                val visibleThemes = remember(greenIslandUnlocked, webClassicUnlocked) {
                                    visibleShareCardThemes(greenIslandUnlocked, webClassicUnlocked)
                                }
                                val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    visibleThemes.forEach { option ->
                                        val selected = theme == option
                                        val pillBg by animateColorAsState(
                                            targetValue = when {
                                                !selected -> Color.Transparent
                                                option == ShareCardTheme.GREEN_ISLAND -> if (isDarkTheme) Color(0xFF23472E) else Color(0xFFD2ECD7)
                                                option == ShareCardTheme.WEB_CLASSIC -> if (isDarkTheme) Color(0xFF563226) else Color(0xFFEBD0C1)
                                                else -> MaterialTheme.colorScheme.primaryContainer
                                            },
                                            animationSpec = MiooMotion.colorTween(reducedMotion, 220),
                                            label = "shareThemePillBg"
                                        )
                                        val pillContent by animateColorAsState(
                                            targetValue = when {
                                                selected && option == ShareCardTheme.GREEN_ISLAND -> if (isDarkTheme) Color(0xFFA7E8B6) else Color(0xFF14451E)
                                                selected && option == ShareCardTheme.WEB_CLASSIC -> if (isDarkTheme) Color(0xFFFFD8C8) else Color(0xFF6B1A15)
                                                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = MiooMotion.colorTween(reducedMotion, 220),
                                            label = "shareThemePillFg"
                                        )
                                        val itemWeight = if (visibleThemes.size >= 5 && option.label.length <= 3) 0.86f else 1f
                                        Surface(
                                            modifier = Modifier.weight(itemWeight).fillMaxHeight(),
                                            shape = CircleShape,
                                            color = pillBg
                                        ) {
                                            Box(
                                                Modifier.fillMaxSize()
                                                    .clickable(enabled = !exporting, role = Role.RadioButton) { selectTheme(option) }
                                                    .padding(horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    option.label,
                                                    fontSize = if (visibleThemes.size >= 5) 11.5.sp else 12.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = pillContent,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ShareOption("隐藏饼干", hideCookie, !exporting, Modifier.weight(1f)) { toggleHideCookie(it) }
                                ShareOption("喵岛水印", branding, !exporting, Modifier.weight(1f)) { branding = it }
                                ShareOption("附带引用", includeContext, !exporting, Modifier.weight(1f)) { toggleIncludeContext(it) }
                                AnimatedVisibility(
                                    visible = hasAttachedImages,
                                    enter = MiooMotion.softEnter(reducedMotion),
                                    exit = MiooMotion.softExit(reducedMotion),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ShareOption("显示附图", includeImages, !exporting, Modifier.fillMaxWidth()) { includeImages = it }
                                }
                            }
                        }

                        val canExport = !exporting && selectedPosts.isNotEmpty() && (!includeContext || !contextLoading)
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { PostShareCardExporter.shareLink(context, threadId, title); requestDismiss() },
                                enabled = !exporting
                            ) {
                                Text("分享链接", maxLines = 1, softWrap = false)
                            }
                            FilledTonalButton(
                                onClick = { requestExport(true) },
                                enabled = canExport,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("保存相册", maxLines = 1, softWrap = false)
                            }
                            Button(
                                onClick = { requestExport(false) },
                                enabled = canExport,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("分享卡片", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // In-overlay animated bottom-sheet floor picker.
            AnimatedVisibility(
                visible = showSelection,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(180)),
                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(150)),
                modifier = Modifier.fillMaxSize().zIndex(10f)
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showSelection = false }
                )
            }
            AnimatedVisibility(
                visible = showSelection,
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(tween(240)) { it },
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(tween(200)) { it },
                modifier = Modifier.align(Alignment.BottomCenter).zIndex(11f)
            ) {
                ShareFloorPickerSheet(
                    initialPostId = initialPostId,
                    threadId = threadId,
                    posts = posts,
                    selectedPosts = selectedPosts,
                    selectedIds = selectedIds,
                    mainPost = mainPost,
                    hideCookie = hideCookie,
                    exporting = exporting,
                    onSelectedIdsChange = { selectedIds = it },
                    onDismiss = { showSelection = false }
                )
            }
        }
    }
}

@Composable
private fun ShareFloorPickerSheet(
    initialPostId: String,
    threadId: String,
    posts: List<PostData>,
    selectedPosts: List<PostData>,
    selectedIds: List<String>,
    mainPost: PostData?,
    hideCookie: Boolean,
    exporting: Boolean,
    onSelectedIdsChange: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var poOnlyFilter by remember { mutableStateOf(false) }
    val hasMixedPo = remember(posts) { posts.any { it.isPo } && posts.any { !it.isPo } }
    val displayedPosts = remember(posts, poOnlyFilter) {
        if (poOnlyFilter) posts.filter { it.isPo } else posts
    }
    val quotedAddableIds = remember(selectedPosts, posts, selectedIds) {
        quotedInThreadPostIds(selectedPosts, posts, selectedIds, maxCount = 8)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(poOnlyFilter) {
        val targetIndex = displayedPosts.indexOfFirst { it.id == initialPostId }
        if (targetIndex >= 0) {
            listState.scrollToItem((targetIndex - 1).coerceAtLeast(0))
        }
    }

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val dismissVelocityPx = with(density) { 900.dp.toPx() }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    val animatedDragY by animateFloatAsState(
        targetValue = if (isDragging || dismissed) rawDragY else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "floorSheetDragY"
    )
    fun finishDrag(velocityY: Float) {
        if (!dismissed && (rawDragY > dismissThresholdPx || velocityY > dismissVelocityPx)) {
            dismissed = true
            isDragging = false
            onDismiss()
        } else {
            isDragging = false
            rawDragY = 0f
        }
    }
    val sheetNestedScroll = remember(dismissThresholdPx, dismissVelocityPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (rawDragY > 0f && available.y < 0f && !dismissed) {
                    val prev = rawDragY
                    rawDragY = (rawDragY + available.y).coerceAtLeast(0f)
                    return Offset(0f, rawDragY - prev)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !dismissed) {
                    isDragging = true
                    rawDragY += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawDragY > 0f) {
                    finishDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (isDragging || rawDragY > 0f) {
                    finishDrag(available.y)
                }
                return Velocity.Zero
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.68f)
            .graphicsLayer { translationY = animatedDragY.coerceAtLeast(0f) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {},
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = readingCardColor()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .nestedScroll(sheetNestedScroll)
                .navigationBarsPadding()
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            if (!dismissed) {
                                isDragging = true
                                rawDragY = (rawDragY + delta).coerceAtLeast(0f)
                            }
                        },
                        onDragStarted = { if (!dismissed) isDragging = true },
                        onDragStopped = { velocity -> finishDrag(velocity) }
                    )
            ) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .size(width = 32.dp, height = 3.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        .align(Alignment.CenterHorizontally)
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "选楼 · ${selectedIds.size}/8",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSelectedIdsChange(listOf(initialPostId)) },
                        enabled = !exporting && selectedIds != listOf(initialPostId)
                    ) { Text("重置") }
                    TextButton(onClick = onDismiss) { Text("完成") }
                }

                if (hasMixedPo || (mainPost != null && mainPost.id != initialPostId) || quotedAddableIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasMixedPo) {
                            SharePickerPill(
                                label = "只看 PO",
                                selected = poOnlyFilter,
                                onClick = { poOnlyFilter = !poOnlyFilter }
                            )
                        }
                        if (mainPost != null && mainPost.id != initialPostId) {
                            val mainSelected = mainPost.id in selectedIds
                            val canToggleMain = mainSelected && selectedIds.size > 1 || !mainSelected && selectedIds.size < 8
                            SharePickerPill(
                                label = "串首",
                                selected = mainSelected,
                                enabled = canToggleMain && !exporting,
                                onClick = {
                                    onSelectedIdsChange(if (mainSelected) selectedIds - mainPost.id else selectedIds + mainPost.id)
                                }
                            )
                        }
                        val reducedMotion = isReducedMotionEnabled()
                        AnimatedVisibility(
                            visible = quotedAddableIds.isNotEmpty(),
                            enter = MiooMotion.softEnter(reducedMotion),
                            exit = MiooMotion.softExit(reducedMotion)
                        ) {
                            SharePickerPill(
                                label = "附带引用 +${quotedAddableIds.size}",
                                selected = false,
                                enabled = !exporting,
                                onClick = {
                                    onSelectedIdsChange((selectedIds + quotedAddableIds).distinct().take(8))
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(displayedPosts, key = { it.id }) { post ->
                    val checked = post.id in selectedIds
                    val enabled = !exporting && (checked && selectedIds.size > 1 || !checked && selectedIds.size < 8)
                    val summary = remember(post.content, post.imageUrl) {
                        val plain = post.content
                            .replace(Regex("<[^>]*>"), " ")
                            .decodeHtmlEntities()
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (plain.isNotEmpty()) plain else if (!post.imageUrl.isNullOrBlank()) "（附图）" else ""
                    }
                    val pickerReducedMotion = isReducedMotionEnabled()
                    val rowBg by animateColorAsState(
                        targetValue = if (checked) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                        animationSpec = MiooMotion.colorTween(pickerReducedMotion, 220),
                        label = "sharePickerRowBg"
                    )
                    Surface(
                        onClick = { onSelectedIdsChange(if (checked) selectedIds - post.id else selectedIds + post.id) },
                        enabled = enabled,
                        shape = RoundedCornerShape(12.dp),
                        color = rowBg
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (post.id == threadId) "串首" else "No.${post.id}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (checked) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (hideCookie) "匿名岛民" else post.userId,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (post.isPo) FontWeight.Bold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (post.isPo) {
                                        BasicText(
                                            text = "PO",
                                            style = TextStyle(
                                                fontSize = 10.sp,
                                                lineHeight = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            maxLines = 1,
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .background(MaterialTheme.colorScheme.secondaryContainer, PoBadgeShape)
                                                .padding(horizontal = PoBadgeHorizontalPadding, vertical = PoBadgeVerticalPadding)
                                        )
                                    }
                                    if (!post.imageUrl.isNullOrBlank()) {
                                        Spacer(Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Outlined.Image,
                                            contentDescription = "附图",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                if (summary.isNotEmpty()) {
                                    Text(
                                        text = summary,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                if (checked) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (checked) "已选" else "未选",
                                tint = if (checked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharePickerPill(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val reducedMotion = isReducedMotionEnabled()
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
        label = "sharePickerPillBg"
    )
    val pillFg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
        label = "sharePickerPillFg"
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = pillBg
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = pillFg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable private fun ShareOption(
    label: String, checked: Boolean, enabled: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val reducedMotion = isReducedMotionEnabled()
    val contentColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
        label = "shareOptionFg"
    )
    val borderlessContainerColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.72f else 0.78f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = MiooMotion.colorTween(reducedMotion, 220),
        label = "shareOptionBg"
    )
    Surface(
        modifier.height(34.dp),
        shape = CircleShape,
        color = borderlessContainerColor
    ) {
        Box(
            Modifier.fillMaxSize().clickable(enabled = enabled, role = Role.Checkbox) { onChange(!checked) }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
