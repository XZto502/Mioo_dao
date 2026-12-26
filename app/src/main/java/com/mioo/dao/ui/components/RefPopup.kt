package com.mioo.dao.ui.components

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import com.mioo.dao.ui.theme.readingBodyStyle
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTitleStyle
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.findDialogWindow
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled

private data class ReferenceContent(val id: String, val post: PostData?, val loading: Boolean, val error: String?)

private fun disableSystemDialogAnimAndDim(window: Window) {
    window.setWindowAnimations(0)
    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    window.setDimAmount(0f)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RefPopup(
    postId: String,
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
    // Quick popup: scale from 0.94 + fade (never scale 0); centered origin.
    val visibleState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }
    var closing by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    fun requestDismiss() {
        if (reducedMotion) {
            latestOnDismiss()
            return
        }
        if (!closing) {
            closing = true
            visibleState.targetState = false
        }
    }
    LaunchedEffect(closing, visibleState.isIdle, visibleState.currentState) {
        if (closing && visibleState.isIdle && !visibleState.currentState) {
            latestOnDismiss()
        }
    }
    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = immersiveDialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = true
        )
    ) {
        val dialogView = LocalView.current
        remember(dialogView) {
            dialogView.findDialogWindow()?.let(::disableSystemDialogAnimAndDim)
            true
        }
        SideEffect {
            dialogView.findDialogWindow()?.let(::disableSystemDialogAnimAndDim)
        }
        DisposableEffect(dialogView) {
            dialogView.findDialogWindow()?.let(::disableSystemDialogAnimAndDim)
            onDispose { }
        }
        ImmersiveDialogEffect()
        BackHandler {
            when {
                inlineCopyActive -> onExitInlineCopy?.invoke()
                canGoBack -> onBack()
                else -> requestDismiss()
            }
        }
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val scrimColor = Color.Black.copy(alpha = if (isDark) 0.56f else 0.38f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { requestDismiss() },
            contentAlignment = Alignment.Center
        ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(
                tween(
                    durationMillis = if (reducedMotion) 0 else MiooMotion.DurationPopupEnter,
                    easing = MiooMotion.EaseOut
                )
            ),
            exit = fadeOut(
                tween(
                    durationMillis = if (reducedMotion) 0 else MiooMotion.DurationPopupExit,
                    easing = MiooMotion.EaseOut
                )
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
            )
        }
        val maxCardHeight = minOf(LocalConfiguration.current.screenHeightDp.dp * 0.65f, 460.dp)
        AnimatedVisibility(
            visibleState = visibleState,
            enter = MiooMotion.popupEnter(reducedMotion),
            exit = MiooMotion.popupExit(reducedMotion)
        ) {
        AnimatedContent(
            targetState = ReferenceContent(postId, postData, isLoading, errorMessage),
            contentKey = { it.id },
            transitionSpec = { MiooMotion.popupSwapTransition(reducedMotion) },
            label = "referenceTransition"
        ) { reference ->
        val postData = reference.post
        val isLoading = reference.loading
        val errorMessage = reference.error
        val activePost = if (!isLoading && errorMessage == null) postData else null
        val handleCardLongClick: (() -> Unit)? = if (activePost != null && onCardLongClick != null) {
            { onCardLongClick(activePost) }
        } else null
        val contentScroll = remember(reference.id) { ScrollState(0) }
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = maxCardHeight)
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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
                                        targetState = Triple(isLoading, errorMessage != null, postData != null),
                                        transitionSpec = { MiooMotion.popupBodySwapTransition(reducedMotion) },
                                        label = "refPopupBody"
                                    ) { (loading, hasError, hasPost) ->
                                        when {
                                            loading -> {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(120.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        strokeWidth = 3.dp,
                                                        modifier = Modifier.size(36.dp)
                                                    )
                                                }
                                            }
                                            hasError -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 16.dp),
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
                                                        text = errorMessage.orEmpty(),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                            hasPost && postData != null -> {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    // Title if exists
                                                    if (!postData.title.isNullOrBlank()) {
                                                        Text(
                                                            text = postData.title,
                                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                            modifier = Modifier.padding(bottom = 6.dp)
                                                        )
                                                    }

                                                    // Content (HTML)
                                                    HtmlContent(
                                                        html = postData.content,
                                                        onQuoteClick = onQuoteClick,
                                                        style = readingBodyStyle(),
                                                        onLongClick = handleCardLongClick,
                                                        parentHandlesPlainGestures = true,
                                                        compactBlankLines = true,
                                                        trimOuterWhitespace = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )

                                                    // Attached Image
                                                    postData.imageUrl?.let { imageUrl ->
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
                val originalThreadId = if (!isLoading && errorMessage == null && postData != null) {
                    (postData.resto?.takeIf { it.isNotBlank() && it != "0" && it != "null" }
                        ?: postData.id.takeIf { it.isNotBlank() })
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
