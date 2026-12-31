package com.mioo.dao.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.filterSelectableTimelineForumGroups
import com.mioo.dao.data.model.isTimelinePseudoBoardId
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

internal const val LEGACY_POST_DRAFT_TARGET_ID = "new_thread"
internal const val UNASSIGNED_POST_DRAFT_BOARD_NAME = "未选板块"

@Immutable
internal data class PostBoardTarget(
    val id: String,
    val name: String
)

internal fun isPostableBoardId(forumId: String?): Boolean {
    val trimmed = forumId?.trim().orEmpty()
    return trimmed.isNotEmpty() &&
        trimmed != LEGACY_POST_DRAFT_TARGET_ID &&
        !isTimelinePseudoBoardId(trimmed)
}

internal fun resolvePostableBoardPinnedForums(
    pinnedForums: List<String>,
    forumById: Map<String, Forum>
): List<Forum> = pinnedForums.asSequence()
    .mapNotNull { forumById[it.trim()] }
    .distinctBy { it.id }
    .toList()

internal fun resolvePostBoardDisplayName(
    boardId: String,
    fallbackName: String,
    selectableGroups: List<ForumGroup>
): String {
    val trimmedId = boardId.trim()
    if (!isPostableBoardId(trimmedId)) return ""
    val catalogName = selectableGroups.asSequence()
        .flatMap { it.forums.asSequence() }
        .firstOrNull { it.id == trimmedId }
        ?.name
        ?.takeIf { it.isNotBlank() }
    return catalogName ?: fallbackName.trim().ifBlank { "板块 $trimmedId" }
}

internal fun resolveInitialPostBoard(
    draft: DraftEntity?,
    currentForumId: String,
    currentForumName: String,
    forumGroups: List<ForumGroup>
): PostBoardTarget? {
    val selectableGroups = filterSelectableTimelineForumGroups(forumGroups)
    if (draft != null && isPostableBoardId(draft.targetId)) {
        val id = draft.targetId.trim()
        return PostBoardTarget(
            id = id,
            name = resolvePostBoardDisplayName(id, draft.targetName, selectableGroups)
        )
    }
    if (isPostableBoardId(currentForumId)) {
        val id = currentForumId.trim()
        return PostBoardTarget(
            id = id,
            name = resolvePostBoardDisplayName(id, currentForumName, selectableGroups)
        )
    }
    return null
}

internal fun resolveDraftStorageTarget(boardId: String, boardName: String): PostBoardTarget {
    val trimmedId = boardId.trim()
    return if (isPostableBoardId(trimmedId)) {
        PostBoardTarget(
            id = trimmedId,
            name = boardName.trim().ifBlank { "板块 $trimmedId" }
        )
    } else {
        PostBoardTarget(
            id = LEGACY_POST_DRAFT_TARGET_ID,
            name = UNASSIGNED_POST_DRAFT_BOARD_NAME
        )
    }
}

internal fun filterPostDraftsForBoard(
    drafts: List<DraftEntity>,
    selectedBoardId: String
): List<DraftEntity> {
    val trimmedId = selectedBoardId.trim()
    return if (isPostableBoardId(trimmedId)) {
        drafts.filter { it.targetId == trimmedId }
    } else {
        drafts
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun PostBoardPickerSheet(
    selectedBoardId: String,
    forumGroups: List<ForumGroup>,
    pinnedForums: List<String>,
    onRetryLoadForums: () -> Unit,
    onSelect: (Forum) -> Unit,
    onDismiss: () -> Unit
) {
    val selectableGroups = remember(forumGroups) { filterSelectableTimelineForumGroups(forumGroups) }
    val allSelectableForums = remember(selectableGroups) { selectableGroups.flatMap { it.forums } }
    val forumById = remember(allSelectableForums) { allSelectableForums.associateBy { it.id } }
    val pinnedSelectableForums = remember(pinnedForums, forumById) {
        resolvePostableBoardPinnedForums(pinnedForums, forumById)
    }

    var searchQuery by remember { mutableStateOf("") }
    val filteredGroups = remember(selectableGroups, searchQuery) {
        filterGroupsByQuery(selectableGroups, searchQuery)
    }
    var selectedIdPreview by remember(selectedBoardId) { mutableStateOf(selectedBoardId) }

    val reducedMotion = isReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    var scrimVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { scrimVisible = true }
    var closing by remember { mutableStateOf(false) }
    var dismissByDrag by remember { mutableStateOf(false) }
    var pendingSelection by remember { mutableStateOf<Forum?>(null) }
    val sheetHeightRef = remember { FloatArray(1) }
    val dragOffsetY = remember { Animatable(0f) }
    val maxDistanceThresholdPx = with(density) { 112.dp.toPx() }
    val velocityThresholdPxPerSec = with(density) { 850.dp.toPx() }
    val fallbackExitOffsetPx = with(density) { 360.dp.toPx() }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.84f

    fun close(selectedForum: Forum? = null) {
        if (closing) return
        focus.clearFocus(force = true)
        keyboard?.hide()
        pendingSelection = selectedForum
        dismissByDrag = false
        closing = true
        scrimVisible = false
        visibleState.targetState = false
    }

    fun closeByDrag() {
        if (closing) return
        focus.clearFocus(force = true)
        keyboard?.hide()
        pendingSelection = null
        dismissByDrag = true
        closing = true
        scrimVisible = false
        scope.launch {
            val targetOffset = sheetHeightRef[0].coerceAtLeast(fallbackExitOffsetPx)
            if (!reducedMotion) {
                dragOffsetY.animateTo(
                    targetValue = targetOffset,
                    animationSpec = tween(durationMillis = 240, easing = MiooMotion.EaseOut)
                )
            } else {
                dragOffsetY.snapTo(targetOffset)
            }
            onDismiss()
        }
    }

    LaunchedEffect(closing, dismissByDrag, visibleState.isIdle, visibleState.currentState) {
        if (closing && !dismissByDrag && visibleState.isIdle && !visibleState.currentState) {
            pendingSelection?.let(onSelect) ?: onDismiss()
        }
    }

    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = !closing)
    BackHandler(enabled = !closing) {
        close()
    }

    val forumByIdState = rememberUpdatedState(forumById)
    val onSelectForumId = remember(haptics) {
        { id: String ->
            val forum = forumByIdState.value[id]
            if (forum != null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedIdPreview = forum.id
                close(selectedForum = forum)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(200f)
    ) {
        TimelineFilterScrim(
            visible = scrimVisible,
            reducedMotion = reducedMotion,
            enabled = !closing,
            sheetHeightPxProvider = { sheetHeightRef[0] },
            dragOffsetProvider = { dragOffsetY.value },
            onDismiss = { close() }
        )

        AnimatedVisibility(
            visibleState = visibleState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { translationY = dragOffsetY.value },
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInVertically(
                    animationSpec = tween(
                        durationMillis = 380,
                        easing = MiooMotion.EaseOut
                    )
                ) { it }
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutVertically(
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = FastOutSlowInEasing
                    )
                ) { it }
            }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = maxSheetHeight)
                    .onSizeChanged { sheetHeightRef[0] = it.height.toFloat() }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* consume click inside sheet */ },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = readingCardColor(),
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                orientation = Orientation.Vertical,
                                enabled = !closing,
                                state = rememberDraggableState { delta ->
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                                    }
                                },
                                onDragStopped = { velocity ->
                                    if (shouldDismissFilterSheetByDrag(
                                            offsetPx = dragOffsetY.value,
                                            velocityPxPerSec = velocity,
                                            sheetHeightPx = sheetHeightRef[0],
                                            maxDistanceThresholdPx = maxDistanceThresholdPx,
                                            velocityThresholdPxPerSec = velocityThresholdPxPerSec
                                        )
                                    ) {
                                        closeByDrag()
                                    } else {
                                        scope.launch {
                                            dragOffsetY.animateTo(
                                                targetValue = 0f,
                                                animationSpec = if (reducedMotion) tween(0) else MiooMotion.softSpring()
                                            )
                                        }
                                    }
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 10.dp, top = 2.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "选择发布板块",
                                style = readingTextStyle(17f, 22f, FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { close() },
                                enabled = !closing
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "关闭",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        TimelineBoardSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    val listFling = rememberResponsiveListFling()
                    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            flingBehavior = listFling,
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 6.dp,
                                bottom = 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (selectableGroups.isEmpty()) {
                                item(key = "empty_catalog") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        tonalElevation = 0.dp
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "板块列表尚未加载",
                                                style = readingTextStyle(14f, 20f, FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                                    .clickable(onClick = onRetryLoadForums)
                                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "重试加载",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                if (pinnedSelectableForums.isNotEmpty() && searchQuery.isBlank()) {
                                    item(key = "pinned_forums") {
                                        PostBoardGroupSection(
                                            title = "置顶版块",
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            forums = pinnedSelectableForums,
                                            selectedBoardId = selectedIdPreview,
                                            reducedMotion = reducedMotion,
                                            onSelectForumId = onSelectForumId
                                        )
                                    }
                                }

                                if (filteredGroups.isEmpty()) {
                                    item(key = "empty_search") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "没有找到匹配的板块",
                                                style = readingTextStyle(14f, 20f, FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = { searchQuery = "" }) {
                                                Text("清空搜索")
                                            }
                                        }
                                    }
                                } else {
                                    items(filteredGroups, key = { "group_${it.id}" }) { group ->
                                        PostBoardGroupSection(
                                            title = group.name,
                                            forums = group.forums,
                                            selectedBoardId = selectedIdPreview,
                                            reducedMotion = reducedMotion,
                                            onSelectForumId = onSelectForumId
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostBoardGroupSection(
    title: String,
    forums: List<Forum>,
    selectedBoardId: String,
    reducedMotion: Boolean,
    onSelectForumId: (String) -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            forums.forEach { forum ->
                TimelineBoardChip(
                    forumId = forum.id,
                    label = forum.name,
                    selected = forum.id == selectedBoardId,
                    isExcludeMode = false,
                    reducedMotion = reducedMotion,
                    onToggle = onSelectForumId
                )
            }
        }
    }
}
