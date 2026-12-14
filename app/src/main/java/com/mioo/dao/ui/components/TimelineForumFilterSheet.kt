package com.mioo.dao.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mioo.dao.data.model.Forum
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.model.filterSelectableTimelineForumGroups
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.immersiveDialogProperties
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle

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
    selectableGroups: List<ForumGroup>
): List<String> {
    if (selectedIds.isEmpty()) return emptyList()
    val knownIds = selectableGroups.asSequence()
        .flatMap { it.forums.asSequence() }
        .map { it.id }
        .toHashSet()
    return selectedIds.filter { it !in knownIds }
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
    val ordered = buildList {
        canonicalOrder.forEach { id ->
            if (id in rawIds) add(id)
        }
        rawIds.forEach { id ->
            if (id !in this) add(id)
        }
    }
    return TimelineForumFilter(mode = mode, forumIds = ordered).normalized()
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
    val orphanSelectedIds = remember(activeIds, selectableGroups, searchQuery) {
        val orphans = resolveOrphanSelectedForums(activeIds, selectableGroups)
        val needle = searchQuery.trim().lowercase()
        if (needle.isEmpty()) orphans else orphans.filter { it.lowercase().contains(needle) }
    }

    val reducedMotion = isReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    var pendingResult by remember { mutableStateOf<TimelineForumFilter?>(null) }

    fun close(applyResult: TimelineForumFilter? = null) {
        if (closing) return
        pendingResult = applyResult
        closing = true
        visibleState.targetState = false
    }

    LaunchedEffect(closing, visibleState.isIdle, visibleState.currentState) {
        if (closing && visibleState.isIdle && !visibleState.currentState) {
            val result = pendingResult
            if (result != null) onApply(result) else onDismiss()
        }
    }

    BackHandler(enabled = !closing) {
        close()
    }

    val lightAppearance = MaterialTheme.colorScheme.background.luminance() >= 0.5f

    Dialog(
        onDismissRequest = { close() },
        properties = immersiveDialogProperties(usePlatformDefaultWidth = false)
    ) {
        ImmersiveDialogEffect(lightAppearance = lightAppearance)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxSheetHeight = maxHeight * 0.86f
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 160))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = !closing
                        ) { close() }
                )
            }

            AnimatedVisibility(
                visibleState = visibleState,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else MiooMotion.DurationTooltip,
                        easing = MiooMotion.EaseOut
                    )
                ) { it / 4 } + fadeIn(tween(if (reducedMotion) 0 else 180)),
                exit = slideOutVertically(
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else 180,
                        easing = MiooMotion.EaseInOut
                    )
                ) { it / 4 } + fadeOut(tween(if (reducedMotion) 0 else 140))
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .heightIn(max = maxSheetHeight)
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
                        // Drag pill
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 6.dp),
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
                                .padding(start = 20.dp, end = 10.dp, top = 4.dp, bottom = 12.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "时间线板块筛选",
                                    style = readingTextStyle(17f, 22f, FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val subtitle = when (mode) {
                                    TimelineForumFilterMode.ALL -> "显示所有板块的串"
                                    TimelineForumFilterMode.INCLUDE -> "时间线仅展示所选板块的串"
                                    TimelineForumFilterMode.EXCLUDE -> "在时间线中隐藏所选板块的串"
                                }
                                Text(
                                    text = subtitle,
                                    style = settingsDescriptionStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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

                        // 3-way Mode Segmented Track
                        TimelineFilterModeTrack(
                            selectedMode = mode,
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

                        Spacer(modifier = Modifier.height(12.dp))

                        if (mode == TimelineForumFilterMode.ALL) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "当前显示全部板块",
                                        style = readingTextStyle(14.5f, 20f, FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "可切换到上方「仅显示」只看关心的板块，或切换到「不显示」屏蔽不想在时间线刷到的板块。",
                                        style = settingsDescriptionStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
                                    )
                                }
                            }
                        } else {
                            // Search Pill
                            TimelineBoardSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Status Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val modeVerb = if (mode == TimelineForumFilterMode.INCLUDE) "仅显示" else "不显示"
                                val countText = if (activeIds.isEmpty()) {
                                    if (mode == TimelineForumFilterMode.INCLUDE) "请选择至少 1 个板块" else "暂未选择要隐藏的板块"
                                } else {
                                    "已选 ${activeIds.size} 个板块（$modeVerb）"
                                }
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activeIds.isNotEmpty()) {
                                    Text(
                                        text = "清空",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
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
                                                            .clip(RoundedCornerShape(10.dp))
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
                                                                label = "板块 $orphanId",
                                                                selected = true,
                                                                mode = mode,
                                                                onClick = {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    updateActiveIds(activeIds - orphanId)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (pinnedSelectableForums.isNotEmpty() && searchQuery.isBlank()) {
                                            item(key = "pinned_forums") {
                                                val pinnedIds = pinnedSelectableForums.map { it.id }
                                                val selectedCount = pinnedIds.count { it in activeIds }
                                                val allSelected = selectedCount == pinnedIds.size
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
                                                    selectedInGroup = selectedCount,
                                                    allSelected = allSelected,
                                                    mode = mode,
                                                    onToggleGroup = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        updateActiveIds(toggleGroupSelection(activeIds, pinnedIds))
                                                    },
                                                    onToggleForum = { id ->
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        updateActiveIds(if (id in activeIds) activeIds - id else activeIds + id)
                                                    }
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
                                                val groupIds = group.forums.map { it.id }
                                                val selectedCount = groupIds.count { it in activeIds }
                                                val allSelected = groupIds.isNotEmpty() && selectedCount == groupIds.size
                                                TimelineBoardGroupSection(
                                                    title = group.name,
                                                    forums = group.forums,
                                                    selectedIds = activeIds,
                                                    selectedInGroup = selectedCount,
                                                    allSelected = allSelected,
                                                    mode = mode,
                                                    onToggleGroup = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        updateActiveIds(toggleGroupSelection(activeIds, groupIds))
                                                    },
                                                    onToggleForum = { id ->
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        updateActiveIds(if (id in activeIds) activeIds - id else activeIds + id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Footer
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
                                onClick = { close() },
                                enabled = !closing
                            ) {
                                Text("取消")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val applyEnabled = !closing && (mode != TimelineForumFilterMode.INCLUDE || activeIds.isNotEmpty())
                            val applyLabel = when (mode) {
                                TimelineForumFilterMode.ALL -> "显示全部"
                                TimelineForumFilterMode.INCLUDE -> "仅显示 (${activeIds.size})"
                                TimelineForumFilterMode.EXCLUDE ->
                                    if (activeIds.isNotEmpty()) "隐藏所选 (${activeIds.size})" else "显示全部"
                            }
                            Button(
                                onClick = {
                                    val draft = buildDraftFilter(
                                        mode = mode,
                                        includeIds = includeDraftIds,
                                        excludeIds = excludeDraftIds,
                                        canonicalOrder = canonicalOrder
                                    )
                                    close(applyResult = draft)
                                },
                                enabled = applyEnabled,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(applyLabel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineFilterModeTrack(
    selectedMode: TimelineForumFilterMode,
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
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (optionMode, label) ->
                val selected = selectedMode == optionMode
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                    label = "modePillBg_${optionMode.name}"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.Transparent,
                    animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
                    label = "modePillBorder_${optionMode.name}"
                )
                val textColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectMode(optionMode) }
                        .padding(vertical = 8.dp),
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

@Composable
private fun TimelineBoardSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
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
                        text = "搜索板块名称或分类",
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
    selectedInGroup: Int,
    allSelected: Boolean,
    mode: TimelineForumFilterMode,
    onToggleGroup: () -> Unit,
    onToggleForum: (String) -> Unit,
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
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleGroup
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            forums.forEach { forum ->
                TimelineBoardChip(
                    label = forum.name,
                    selected = forum.id in selectedIds,
                    mode = mode,
                    onClick = { onToggleForum(forum.id) }
                )
            }
        }
    }
}

@Composable
private fun TimelineBoardChip(
    label: String,
    selected: Boolean,
    mode: TimelineForumFilterMode,
    onClick: () -> Unit
) {
    val isExclude = mode == TimelineForumFilterMode.EXCLUDE
    val targetBg = when {
        !selected -> MaterialTheme.colorScheme.surfaceContainer
        isExclude -> MaterialTheme.colorScheme.error.copy(alpha = 0.11f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    }
    val targetBorder = when {
        !selected -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        isExclude -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    }
    val contentColor = when {
        !selected -> MaterialTheme.colorScheme.onSurface
        isExclude -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val bg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
        label = "chipBg"
    )
    val border by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = MiooMotion.tweenOut(MiooMotion.DurationPress),
        label = "chipBorder"
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = if (isExclude) Icons.Outlined.VisibilityOff else Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (isExclude) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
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
}
