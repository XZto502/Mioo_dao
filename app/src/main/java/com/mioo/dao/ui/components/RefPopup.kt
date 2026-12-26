package com.mioo.dao.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mioo.dao.ui.navigation.BlockPageSwipeBack
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingBodyStyle
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.readingCardColor

private data class ReferenceContent(val id: String, val post: PostData?, val loading: Boolean, val error: String?)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RefPopup(
    postId: String?,
    postData: PostData?,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onViewThreadClick: (String) -> Unit = {},
    canGoBack: Boolean = false,
    onBack: () -> Unit = onDismiss,
    modifier: Modifier = Modifier,
    currentThreadId: String? = null,
    onNumberClick: ((PostData) -> Unit)? = null,
    onNumberLongClick: ((PostData) -> Unit)? = null,
    onCardLongClick: ((PostData) -> Unit)? = null,
    inlineCopyActive: Boolean = false,
    onExitInlineCopy: (() -> Unit)? = null
) {
    val reducedMotion = isReducedMotionEnabled()
    val isOpen = postId != null
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    var activeSnapshot by remember { mutableStateOf<ReferenceContent?>(null) }
    var activeCanGoBack by remember { mutableStateOf(false) }
    if (postId != null) {
        activeSnapshot = ReferenceContent(postId, postData, isLoading, errorMessage)
        activeCanGoBack = canGoBack
    }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(isOpen, reducedMotion) {
        if (isOpen) {
            if (reducedMotion) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = MiooMotion.DurationPopupEnter,
                        easing = MiooMotion.EaseDrawer
                    )
                )
            }
        } else {
            if (reducedMotion) {
                progress.snapTo(0f)
            } else if (progress.value > 0f) {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = MiooMotion.DurationPopupExit,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            if (progress.value <= 0.001f) {
                activeSnapshot = null
                activeCanGoBack = false
            }
        }
    }

    BlockPageSwipeBack(enabled = isOpen)
    BackHandler(enabled = isOpen) {
        when {
            inlineCopyActive -> onExitInlineCopy?.invoke()
            activeCanGoBack -> onBack()
            else -> latestOnDismiss()
        }
    }

    val snapshot = activeSnapshot
    val hasExitFrames by remember(reducedMotion) {
        derivedStateOf { !reducedMotion && progress.value > 0.001f }
    }
    if (snapshot == null || (!isOpen && !hasExitFrames)) return

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrimColor = Color.Black.copy(alpha = if (isDark) 0.56f else 0.38f)
    val scrimPointerModifier = remember {
        Modifier.pointerInput(Unit) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val downPosition = down.position
                val pointerId = down.id
                var primaryReleasedCleanly = false
                var exceededSlop = false
                var multiTouch = false
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.size > 1) {
                        multiTouch = true
                    }
                    for (change in event.changes) {
                        if (change.id == pointerId) {
                            if ((change.position - downPosition).getDistance() > touchSlop) {
                                exceededSlop = true
                            }
                            if (change.changedToUp()) {
                                primaryReleasedCleanly = true
                            }
                        }
                        change.consume()
                    }
                    if (event.changes.all { !it.pressed }) {
                        break
                    }
                }
                if (primaryReleasedCleanly && !exceededSlop && !multiTouch) {
                    latestOnDismiss()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = (if (reducedMotion) (if (isOpen) 1f else 0f) else progress.value).coerceIn(0f, 1f)
                    if (p > 0.001f) {
                        drawRect(scrimColor.copy(alpha = scrimColor.alpha * p))
                    }
                }
                .then(if (isOpen) scrimPointerModifier else Modifier)
        )

        val maxCardHeight = minOf(LocalConfiguration.current.screenHeightDp.dp * 0.65f, 460.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    val p = (if (reducedMotion) (if (isOpen) 1f else 0f) else progress.value).coerceIn(0f, 1f)
                    val from = if (isOpen) MiooMotion.ScalePopupEnterFrom else MiooMotion.ScalePopupExitTo
                    val s = from + (1f - from) * p
                    alpha = if (isOpen) (p * 1.35f).coerceAtMost(1f) else p
                    scaleX = s
                    scaleY = s
                }
            ) {
                AnimatedContent(
                    targetState = snapshot,
                    contentKey = { it.id },
                    transitionSpec = { MiooMotion.popupSwapTransition(reducedMotion) },
                    label = "referenceTransition"
                ) { reference ->
                    val refPostData = reference.post
                    val refIsLoading = reference.loading
                    val refErrorMessage = reference.error
                    val activePost = if (!refIsLoading && refErrorMessage == null) refPostData else null
                    val handleCardLongClick: (() -> Unit)? = if (activePost != null && onCardLongClick != null) {
                        { onCardLongClick(activePost) }
                    } else null
                    val contentScroll = remember(reference.id) { ScrollState(0) }
                    Card(
                        modifier = modifier
                            .fillMaxWidth()
                            .heightIn(max = maxCardHeight)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                                onLongClick = if (inlineCopyActive) null else handleCardLongClick
                            ),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = readingCardColor()),
                        border = readingCardBorder(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(MiooMotion.popupSizeTween(reducedMotion))
                                .padding(16.dp)
                        ) {
                            AnimatedVisibility(
                                visible = inlineCopyActive && activePost != null,
                                enter = MiooMotion.accordionEnter(reducedMotion),
                                exit = MiooMotion.accordionExit(reducedMotion)
                            ) {
                                InlineCopyBanner(
                                    onExit = { onExitInlineCopy?.invoke() },
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                            ) {
                                CompositionLocalProvider(LocalInlineFreeCopy provides inlineCopyActive) {
                                    OptionalSelectionContainer(enabled = inlineCopyActive) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            // Keep the identity visible while the body and image scroll independently.
                                            if (activePost != null) {
                                                ReadingPostHeader(
                                                    post = activePost,
                                                    onNumberClick = if (inlineCopyActive) null else onNumberClick?.let { cb -> { cb(activePost) } },
                                                    onNumberLongClick = if (inlineCopyActive) null else onNumberLongClick?.let { cb -> { cb(activePost) } }
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f, fill = false)
                                                    .verticalScroll(contentScroll)
                                            ) {
                                                // Content State Machine
                                                AnimatedContent(
                                                    targetState = Triple(refIsLoading, refErrorMessage != null, refPostData != null),
                                                    transitionSpec = { MiooMotion.popupBodySwapTransition(reducedMotion) },
                                                    label = "refPopupBody"
                                                ) { (loading, hasError, hasPost) ->
                                                    when {
                                                        loading -> {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(min = 56.dp),
                                                                horizontalArrangement = Arrangement.Center,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                CircularProgressIndicator(
                                                                    strokeWidth = 2.5.dp,
                                                                    modifier = Modifier.size(20.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(10.dp))
                                                                Text(
                                                                    text = "正在加载引用…",
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                        hasError -> {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(min = 56.dp)
                                                                    .padding(vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Warning,
                                                                    contentDescription = "加载失败",
                                                                    tint = MaterialTheme.colorScheme.error,
                                                                    modifier = Modifier.size(24.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text(
                                                                    text = refErrorMessage.orEmpty(),
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = MaterialTheme.colorScheme.error
                                                                )
                                                            }
                                                        }
                                                        hasPost && refPostData != null -> {
                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(min = 56.dp)
                                                            ) {
                                                                // Title if exists
                                                                if (!refPostData.title.isNullOrBlank()) {
                                                                    Text(
                                                                        text = refPostData.title,
                                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                                        modifier = Modifier.padding(bottom = 6.dp)
                                                                    )
                                                                }

                                                                // Content (HTML)
                                                                HtmlContent(
                                                                    html = refPostData.content,
                                                                    onQuoteClick = onQuoteClick,
                                                                    style = readingBodyStyle(),
                                                                    onLongClick = handleCardLongClick,
                                                                    parentHandlesPlainGestures = true,
                                                                    compactBlankLines = true,
                                                                    trimOuterWhitespace = true,
                                                                    modifier = Modifier.fillMaxWidth()
                                                                )

                                                                // Attached Image
                                                                refPostData.imageUrl?.let { imageUrl ->
                                                                    Spacer(modifier = Modifier.height(12.dp))
                                                                    ListThumbAsyncImage(
                                                                        imageUrl = imageUrl,
                                                                        contentDescription = "引用附图",
                                                                        preserveRatio = true,
                                                                        modifier = if (inlineCopyActive) {
                                                                            Modifier
                                                                        } else {
                                                                            Modifier.combinedClickable(
                                                                                interactionSource = null,
                                                                                indication = null,
                                                                                onClick = { onImageClick(imageUrl) },
                                                                                onLongClick = handleCardLongClick
                                                                            )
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
                            }
                            val originalThreadId = if (!refIsLoading && refErrorMessage == null && refPostData != null) {
                                (refPostData.resto?.takeIf { it.isNotBlank() && it != "0" && it != "null" }
                                    ?: refPostData.id.takeIf { it.isNotBlank() })
                                    ?.takeIf { it != currentThreadId }
                            } else null
                            var lastOriginalThreadId by remember(reference.id) { mutableStateOf<String?>(null) }
                            if (originalThreadId != null) {
                                lastOriginalThreadId = originalThreadId
                            }
                            AnimatedVisibility(
                                visible = originalThreadId != null,
                                enter = expandVertically(tween(if (reducedMotion) 0 else 140, easing = FastOutSlowInEasing)) +
                                    fadeIn(tween(if (reducedMotion) 0 else 120, easing = MiooMotion.EaseOut)),
                                exit = shrinkVertically(tween(if (reducedMotion) 0 else 110, easing = FastOutSlowInEasing)) +
                                    fadeOut(tween(if (reducedMotion) 0 else 90, easing = MiooMotion.EaseOut))
                            ) {
                                lastOriginalThreadId?.let { targetId ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { onViewThreadClick(targetId) }) { Text("跳转原串") }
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
