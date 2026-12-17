package com.mioo.dao.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.model.filterSelectableTimelineForumGroups
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

fun timelineFilterShortLabel(filter: TimelineForumFilter): String {
    if (!filter.isActive) return ""
    return when (filter.mode) {
        TimelineForumFilterMode.ALL -> ""
        TimelineForumFilterMode.INCLUDE -> "仅看 ${filter.selectedCount}"
        TimelineForumFilterMode.EXCLUDE -> "屏蔽 ${filter.selectedCount}"
    }
}

fun timelineFilterSummary(
    filter: TimelineForumFilter,
    forumNameMap: Map<String, String>,
    maxNames: Int = 6
): String {
    if (!filter.isActive) return "当前显示全部板块的串"
    val limit = maxNames.coerceAtLeast(1)
    val resolvedNames = filter.forumIds.take(limit).map { id ->
        forumNameMap[id]?.takeIf { it.isNotBlank() } ?: "板块 $id"
    }
    val prefix = when (filter.mode) {
        TimelineForumFilterMode.ALL -> return "当前显示全部板块的串"
        TimelineForumFilterMode.INCLUDE -> "仅显示："
        TimelineForumFilterMode.EXCLUDE -> "不显示："
    }
    val body = resolvedNames.joinToString("、")
    val suffix = if (filter.selectedCount > limit) " 等 ${filter.selectedCount} 个板块" else ""
    return "$prefix$body$suffix"
}

internal fun filterGroupsByQuery(
    groups: List<ForumGroup>,
    query: String
): List<ForumGroup> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return groups
    return groups.mapNotNull { group ->
        if (group.name.lowercase().contains(needle)) {
            group
        } else {
            val matchedForums = group.forums.filter { forum ->
                forum.name.lowercase().contains(needle) ||
                    forum.showName?.lowercase()?.contains(needle) == true ||
                    forum.id.lowercase().contains(needle)
            }
            if (matchedForums.isEmpty()) null else group.copy(forums = matchedForums)
        }
    }
}

internal fun resolveOrphanSelectedForums(
    selectedIds: Set<String>,
    knownIds: Set<String>
): List<String> {
    if (selectedIds.isEmpty()) return emptyList()
    return selectedIds.filter { it !in knownIds }
}

internal fun resolveOrphanSelectedForums(
    selectedIds: Set<String>,
    selectableGroups: List<ForumGroup>
): List<String> {
    if (selectedIds.isEmpty()) return emptyList()
    val knownIds = selectableGroups.asSequence()
        .flatMap { it.forums.asSequence() }
        .map { it.id }
        .toHashSet()
    return resolveOrphanSelectedForums(selectedIds, knownIds)
}

internal fun toggleGroupSelection(
    selected: Set<String>,
    groupForumIds: List<String>
): Set<String> {
    if (groupForumIds.isEmpty()) return selected
    val allSelected = groupForumIds.all { it in selected }
    return if (allSelected) {
        selected - groupForumIds.toSet()
    } else {
        selected + groupForumIds
    }
}

internal fun buildDraftFilter(
    mode: TimelineForumFilterMode,
    includeIds: Set<String>,
    excludeIds: Set<String>,
    canonicalOrder: List<String>
): TimelineForumFilter {
    val rawIds = when (mode) {
        TimelineForumFilterMode.ALL -> return TimelineForumFilter.NONE
        TimelineForumFilterMode.INCLUDE -> includeIds
        TimelineForumFilterMode.EXCLUDE -> excludeIds
    }
    if (rawIds.isEmpty()) return TimelineForumFilter.NONE
    val ordered = LinkedHashSet<String>(rawIds.size)
    for (id in canonicalOrder) {
        if (id in rawIds) ordered.add(id)
    }
    ordered.addAll(rawIds)
    return TimelineForumFilter(mode = mode, forumIds = ordered.toList()).normalized()
}

internal fun shouldDismissFilterSheetByDrag(
    offsetPx: Float,
    velocityPxPerSec: Float,
    sheetHeightPx: Float,
    maxDistanceThresholdPx: Float,
    velocityThresholdPxPerSec: Float
): Boolean {
    val distanceThreshold = if (sheetHeightPx > 0f) {
        minOf(sheetHeightPx * 0.25f, maxDistanceThresholdPx)
    } else {
        maxDistanceThresholdPx
    }
    return offsetPx >= distanceThreshold || velocityPxPerSec >= velocityThresholdPxPerSec
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineForumFilterSheet(
    currentFilter: TimelineForumFilter,
    forumGroups: List<ForumGroup>,
    pinnedForums: List<String>,
    onRetryLoadForums: () -> Unit,
    onApply: (TimelineForumFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val normalizedCurrent = remember(currentFilter) { currentFilter.normalized() }
    val selectableGroups = remember(forumGroups) { filterSelectableTimelineForumGroups(forumGroups) }
    val allSelectableForums = remember(selectableGroups) { selectableGroups.flatMap { it.forums } }
    val canonicalOrder = remember(allSelectableForums) { allSelectableForums.map { it.id } }
    val knownForumIds = remember(allSelectableForums) {
        allSelectableForums.mapTo(HashSet(allSelectableForums.size)) { it.id }
    }
    val forumById = remember(allSelectableForums) { allSelectableForums.associateBy { it.id } }
    val pinnedSelectableForums = remember(pinnedForums, forumById) {
        pinnedForums.asSequence()
            .mapNotNull { forumById[it.trim()] }
            .distinctBy { it.id }
            .toList()
    }

    var mode by remember(normalizedCurrent) { mutableStateOf(normalizedCurrent.mode) }
    var includeDraftIds by remember(normalizedCurrent) {
        mutableStateOf(
            if (normalizedCurrent.mode == TimelineForumFilterMode.INCLUDE) normalizedCurrent.forumIds.toSet()
            else emptySet()
        )
    }
    var excludeDraftIds by remember(normalizedCurrent) {
        mutableStateOf(
            if (normalizedCurrent.mode == TimelineForumFilterMode.EXCLUDE) normalizedCurrent.forumIds.toSet()
            else emptySet()
        )
    }
    var searchQuery by remember { mutableStateOf("") }

    val activeIds = when (mode) {
        TimelineForumFilterMode.ALL -> emptySet()
        TimelineForumFilterMode.INCLUDE -> includeDraftIds
        TimelineForumFilterMode.EXCLUDE -> excludeDraftIds
    }
    fun updateActiveIds(next: Set<String>) {
        when (mode) {
            TimelineForumFilterMode.ALL -> Unit
            TimelineForumFilterMode.INCLUDE -> includeDraftIds = next
            TimelineForumFilterMode.EXCLUDE -> excludeDraftIds = next
        }
    }

    val filteredGroups = remember(selectableGroups, searchQuery) {
        filterGroupsByQuery(selectableGroups, searchQuery)
    }
    val orphanSelectedIds = remember(activeIds, knownForumIds, searchQuery) {
        val orphans = resolveOrphanSelectedForums(activeIds, knownForumIds)
        val needle = searchQuery.trim().lowercase()
        if (needle.isEmpty()) orphans else orphans.filter { it.lowercase().contains(needle) }
    }

    val reducedMotion = isReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    var scrimVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { scrimVisible = true }
    var closing by remember { mutableStateOf(false) }
    var dismissByDrag by remember { mutableStateOf(false) }
    var pendingResult by remember { mutableStateOf<TimelineForumFilter?>(null) }
    val sheetHeightRef = remember { FloatArray(1) }
    val dragOffsetY = remember { Animatable(0f) }
    val maxDistanceThresholdPx = with(density) { 112.dp.toPx() }
    val velocityThresholdPxPerSec = with(density) { 850.dp.toPx() }
    val fallbackExitOffsetPx = with(density) { 360.dp.toPx() }
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f

    fun close(applyResult: TimelineForumFilter? = null) {
        if (closing) return
        pendingResult = applyResult
        dismissByDrag = false
        closing = true
        scrimVisible = false
        visibleState.targetState = false
    }

    fun closeByDrag() {
        if (closing) return
        pendingResult = null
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
            val result = pendingResult
            if (result != null) onApply(result) else onDismiss()
        }
    }

    BackHandler(enabled = !closing) {
        close()
    }

    val currentModeState = rememberUpdatedState(mode)
    val currentIncludeState = rememberUpdatedState(includeDraftIds)
    val currentExcludeState = rememberUpdatedState(excludeDraftIds)

    val onToggleForum = remember(haptics) {
        { id: String ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            when (currentModeState.value) {
                TimelineForumFilterMode.ALL -> Unit
                TimelineForumFilterMode.INCLUDE -> {
                    val cur = currentIncludeState.value
                    includeDraftIds = if (id in cur) cur - id else cur + id
                }
                TimelineForumFilterMode.EXCLUDE -> {
                    val cur = currentExcludeState.value
                    excludeDraftIds = if (id in cur) cur - id else cur + id
                }
            }
        }
    }

    val onToggleGroup = remember(haptics) {
        { groupIds: List<String> ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            when (currentModeState.value) {
                TimelineForumFilterMode.ALL -> Unit
                TimelineForumFilterMode.INCLUDE ->
                    includeDraftIds = toggleGroupSelection(currentIncludeState.value, groupIds)
                TimelineForumFilterMode.EXCLUDE ->
                    excludeDraftIds = toggleGroupSelection(currentExcludeState.value, groupIds)
            }
        }
    }

    val isExcludeMode = mode == TimelineForumFilterMode.EXCLUDE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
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
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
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
                        // Drag pill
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

                        // Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 10.dp, top = 2.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                        RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "时间线板块筛选",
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

                        // 3-way Mode Pill Track
                        TimelineFilterModeTrack(
                            selectedMode = mode,
                            reducedMotion = reducedMotion,
                            onSelectMode = { nextMode ->
                                if (mode != nextMode) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    mode = nextMode
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    AnimatedVisibility(
                        visible = mode != TimelineForumFilterMode.ALL,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        enter = if (reducedMotion) {
                            EnterTransition.None
                        } else {
                            expandVertically(
                                animationSpec = tween(320, easing = MiooMotion.EaseOut),
                                expandFrom = Alignment.Top
                            ) + fadeIn(tween(240, easing = MiooMotion.EaseOut))
                        },
                        exit = if (reducedMotion) {
                            ExitTransition.None
                        } else {
                            shrinkVertically(
                                animationSpec = tween(260, easing = MiooMotion.EaseOut),
                                shrinkTowards = Alignment.Top
                            ) + fadeOut(tween(180, easing = MiooMotion.EaseOut))
                        }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TimelineBoardSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            AnimatedVisibility(
                                visible = activeIds.isNotEmpty(),
                                enter = MiooMotion.softExpandEnter(reducedMotion),
                                exit = MiooMotion.softExpandExit(reducedMotion)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "已选 ${activeIds.size} 个",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "清空",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                updateActiveIds(emptySet())
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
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
                                        top = 8.dp,
                                        bottom = 14.dp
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
                                        if (orphanSelectedIds.isNotEmpty()) {
                                            item(key = "orphan_selected") {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        text = "已保存的板块 ID",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        orphanSelectedIds.forEach { orphanId ->
                                                            TimelineBoardChip(
                                                                forumId = orphanId,
                                                                label = "板块 $orphanId",
                                                                selected = true,
                                                                isExcludeMode = isExcludeMode,
                                                                reducedMotion = reducedMotion,
                                                                onToggle = onToggleForum
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (pinnedSelectableForums.isNotEmpty() && searchQuery.isBlank()) {
                                            item(key = "pinned_forums") {
                                                TimelineBoardGroupSection(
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
                                                    selectedIds = activeIds,
                                                    isExcludeMode = isExcludeMode,
                                                    reducedMotion = reducedMotion,
                                                    onToggleGroup = onToggleGroup,
                                                    onToggleForum = onToggleForum
                                                )
                                            }
                                        }

                                        if (filteredGroups.isEmpty() && orphanSelectedIds.isEmpty()) {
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
                                                TimelineBoardGroupSection(
                                                    title = group.name,
                                                    forums = group.forums,
                                                    selectedIds = activeIds,
                                                    isExcludeMode = isExcludeMode,
                                                    reducedMotion = reducedMotion,
                                                    onToggleGroup = onToggleGroup,
                                                    onToggleForum = onToggleForum
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TimelineFilterFooter(
                        mode = mode,
                        selectedCount = activeIds.size,
                        closing = closing,
                        reducedMotion = reducedMotion,
                        onCancel = { close() },
                        onConfirm = {
                            val draft = buildDraftFilter(
                                mode = mode,
                                includeIds = includeDraftIds,
                                excludeIds = excludeDraftIds,
                                canonicalOrder = canonicalOrder
                            )
                            close(applyResult = draft)
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun TimelineFilterScrim(
    visible: Boolean,
    reducedMotion: Boolean,
    enabled: Boolean,
    sheetHeightPxProvider: () -> Float,
    dragOffsetProvider: () -> Float,
    onDismiss: () -> Unit
) {
    val scrimColor = MaterialTheme.colorScheme.scrim
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = if (reducedMotion) 0 else 320, easing = MiooMotion.EaseOut)),
        exit = fadeOut(tween(durationMillis = if (reducedMotion) 0 else 260, easing = MiooMotion.EaseOut))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val sheetHeight = sheetHeightPxProvider()
                    val dragProgress = if (sheetHeight > 0f) {
                        (dragOffsetProvider() / sheetHeight).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    drawRect(scrimColor.copy(alpha = 0.42f * (1f - dragProgress * 0.7f)))
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled,
                    onClick = onDismiss
                )
        )
    }
}

@Composable
private fun TimelineFilterFooter(
    mode: TimelineForumFilterMode,
    selectedCount: Int,
    closing: Boolean,
    reducedMotion: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onCancel,
            enabled = !closing
        ) {
            Text("取消")
        }
        Spacer(modifier = Modifier.width(8.dp))
        val applyEnabled = !closing && (mode != TimelineForumFilterMode.INCLUDE || selectedCount > 0)
        val applyLabel = when (mode) {
            TimelineForumFilterMode.ALL -> "显示全部"
            TimelineForumFilterMode.INCLUDE -> "仅显示 ($selectedCount)"
            TimelineForumFilterMode.EXCLUDE ->
                if (selectedCount > 0) "隐藏所选 ($selectedCount)" else "显示全部"
        }
        val buttonContainerColor by animateColorAsState(
            targetValue = if (applyEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            },
            animationSpec = tween(
                durationMillis = if (reducedMotion) 0 else 220,
                easing = MiooMotion.EaseOut
            ),
            label = "confirmBtnContainer"
        )
        val buttonContentColor by animateColorAsState(
            targetValue = if (applyEnabled) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
            animationSpec = tween(
                durationMillis = if (reducedMotion) 0 else 220,
                easing = MiooMotion.EaseOut
            ),
            label = "confirmBtnContent"
        )
        Button(
            onClick = onConfirm,
            enabled = applyEnabled,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = buttonContainerColor,
                contentColor = buttonContentColor,
                disabledContainerColor = buttonContainerColor,
                disabledContentColor = buttonContentColor
            ),
            modifier = Modifier
                .widthIn(min = 112.dp)
                .animateContentSize(
                    animationSpec = if (reducedMotion) {
                        snap()
                    } else {
                        tween(durationMillis = 220, easing = MiooMotion.EaseOut)
                    }
                )
        ) {
            AnimatedContent(
                targetState = applyLabel,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(150, delayMillis = 70, easing = MiooMotion.EaseOut)) togetherWith
                            fadeOut(tween(100, easing = MiooMotion.EaseOut)))
                            .using(
                                SizeTransform(clip = false) { _, _ ->
                                    tween(220, easing = MiooMotion.EaseOut)
                                }
                            )
                    }
                },
                label = "applyLabelAnim"
            ) { labelText ->
                Text(
                    text = labelText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TimelineFilterModeTrack(
    selectedMode: TimelineForumFilterMode,
    reducedMotion: Boolean,
    onSelectMode: (TimelineForumFilterMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = remember {
        listOf(
            TimelineForumFilterMode.ALL to "全部",
            TimelineForumFilterMode.INCLUDE to "仅显示",
            TimelineForumFilterMode.EXCLUDE to "不显示"
        )
    }
    val selectedIndex = when (selectedMode) {
        TimelineForumFilterMode.ALL -> 0
        TimelineForumFilterMode.INCLUDE -> 1
        TimelineForumFilterMode.EXCLUDE -> 2
    }
    val indicatorProgress by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(dampingRatio = 0.88f, stiffness = 420f)
        },
        label = "modeIndicatorProgress"
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .height(36.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f / 3f)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = size.width * indicatorProgress }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { (optionMode, label) ->
                    val selected = selectedMode == optionMode
                    val textColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 0 else 220,
                            easing = MiooMotion.EaseOut
                        ),
                        label = "modeTextColor_${optionMode.name}"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectMode(optionMode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimelineBoardSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索板块",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "清空搜索",
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineBoardGroupSection(
    title: String,
    forums: List<Forum>,
    selectedIds: Set<String>,
    isExcludeMode: Boolean,
    reducedMotion: Boolean,
    onToggleGroup: (List<String>) -> Unit,
    onToggleForum: (String) -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val groupIds = remember(forums) { forums.map { it.id } }
    val selectedInGroup = remember(groupIds, selectedIds) { groupIds.count { it in selectedIds } }
    val allSelected = groupIds.isNotEmpty() && selectedInGroup == groupIds.size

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
            if (selectedInGroup > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$selectedInGroup/${forums.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (allSelected) "取消全选" else "全选",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = remember(groupIds, onToggleGroup) { { onToggleGroup(groupIds) } }
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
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
                    selected = forum.id in selectedIds,
                    isExcludeMode = isExcludeMode,
                    reducedMotion = reducedMotion,
                    onToggle = onToggleForum
                )
            }
        }
    }
}

@Composable
internal fun TimelineBoardChip(
    forumId: String,
    label: String,
    selected: Boolean,
    isExcludeMode: Boolean,
    reducedMotion: Boolean,
    onToggle: (String) -> Unit
) {
    val targetBg = when {
        !selected -> MaterialTheme.colorScheme.surfaceContainer
        isExcludeMode -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val targetContentColor = when {
        !selected -> MaterialTheme.colorScheme.onSurface
        isExcludeMode -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val animDuration = if (reducedMotion) 0 else 220
    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = MiooMotion.tweenOut(animDuration),
        label = "chipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = MiooMotion.tweenOut(animDuration),
        label = "chipContent"
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .drawBehind { drawRect(bg) }
            .clickable(onClick = remember(forumId, onToggle) { { onToggle(forumId) } })
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
