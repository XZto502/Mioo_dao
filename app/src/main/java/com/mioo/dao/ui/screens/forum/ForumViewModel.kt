package com.mioo.dao.ui.screens.forum

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.DEFAULT_TIMELINE_ITEMS
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.TIMELINE_FORUM_ID
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineItem
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.model.isTimelineForumId
import com.mioo.dao.data.model.supportsCustomTimelineFilter
import com.mioo.dao.data.model.timelineApiId
import com.mioo.dao.ui.components.LEGACY_POST_DRAFT_TARGET_ID
import com.mioo.dao.ui.components.UNASSIGNED_POST_DRAFT_BOARD_NAME
import com.mioo.dao.ui.components.isPostableBoardId
import com.mioo.dao.data.repository.DraftPrefillBus
import com.mioo.dao.data.repository.DraftStorage
import com.mioo.dao.data.repository.ForumRepository
import com.mioo.dao.data.repository.SettingsRepository
import com.mioo.dao.data.repository.ThreadRepository
import com.mioo.dao.ui.components.ThreadListItem
import com.mioo.dao.utils.KeywordMatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal fun resolveFilteredEmptyHint(
    isTimeline: Boolean,
    timelineFilterActive: Boolean,
    reachedSkipCap: Boolean
): String = when {
    isTimeline && timelineFilterActive && reachedSkipCap -> "连续多页没有符合当前时间线板块筛选的串"
    isTimeline && timelineFilterActive -> "这些串未命中当前时间线板块筛选或已被屏蔽"
    reachedSkipCap -> "连续多页都被屏蔽规则挡住了"
    else -> "这些串都被屏蔽规则挡住了"
}

internal fun shouldRefreshAfterCreateThread(targetForumId: String, currentForumId: String): Boolean =
    targetForumId == currentForumId || isTimelineForumId(currentForumId)

private data class ForumFilterConfig(
    val blockedThreads: Set<String>,
    val blockedUsers: Set<String>,
    val blockedKeywords: List<String>,
    val timelineForumFilter: TimelineForumFilter
)

@Immutable
data class ForumUiState(
    val threads: List<Thread> = emptyList(),
    val displayItems: List<ThreadListItem> = emptyList(),
    val displayedForumId: String = TIMELINE_FORUM_ID,
    val boardSwitchGeneration: Long = 0L,
    val currentForumName: String = "时间线",
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val completedRefreshGeneration: Long = 0L,
    val completedRefreshForumId: String? = null,
    val isLastPage: Boolean = false,
    val errorMessage: String? = null,
    val emptyHint: String? = null
)

@HiltViewModel
class ForumViewModel @Inject constructor(
    private val threadRepository: ThreadRepository,
    private val forumRepository: ForumRepository,
    private val settingsDataStore: SettingsDataStore,
    private val settingsRepository: SettingsRepository,
    private val draftPrefillBus: DraftPrefillBus,
    private val draftStorage: DraftStorage
) : ViewModel() {

    var forumId: String by mutableStateOf(TIMELINE_FORUM_ID)
        private set

    private val _uiState = MutableStateFlow(ForumUiState())
    val uiState: StateFlow<ForumUiState> = _uiState.asStateFlow()

    private val _forumGroups = MutableStateFlow<List<ForumGroup>>(emptyList())
    val forumGroups: StateFlow<List<ForumGroup>> = _forumGroups.asStateFlow()

    private val _timelineItems = MutableStateFlow<List<TimelineItem>>(DEFAULT_TIMELINE_ITEMS)
    val timelineItems: StateFlow<List<TimelineItem>> = _timelineItems.asStateFlow()

    private val userScrolling = MutableStateFlow(false)
    fun setUserScrolling(scrolling: Boolean) {
        userScrolling.value = scrolling
    }

    private var currentPage = 1
    private var listJob: Job? = null
    /** Cancel previous smart-preload when board/refresh changes so stale GETs don't hog bandwidth. */
    private var preloadJob: Job? = null
    private var threadRows = ForumThreadRows()
    private var appliedBlockFilters: ForumFilterConfig? = null
    /** Pages skipped because every row was hidden by block rules. Caps auto-follow. */
    private var blockedPageSkips = 0
    private var refreshGeneration = 0L
    private var listGeneration = 0L

    companion object {
        private const val MAX_BLOCKED_PAGE_SKIPS = 6
    }

    init {
        // Cold start critical path only:
        // 1) one DataStore snapshot (board + blocks)
        // 2) timeline/showf (Room cache → network)
        // Everything else (live blocklist watch, drawer catalog, smart preload) is deferred.
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isRefreshing = true) }
            val startupGeneration = listGeneration
            val snap = settingsDataStore.getColdStartSnapshot()
            if (listGeneration != startupGeneration) return@launch
            applyBlockFilters(
                ForumFilterConfig(
                    blockedThreads = snap.blockedThreads.toHashSet(),
                    blockedUsers = snap.blockedUsers.toHashSet(),
                    blockedKeywords = snap.blockedKeywords,
                    timelineForumFilter = snap.timelineForumFilter
                )
            )
            forumId = snap.lastForumId
            _uiState.update {
                it.copy(
                    displayedForumId = snap.lastForumId,
                    currentForumName = snap.lastForumName
                )
            }
            // First network/disk slot = timeline/showf (paint Room cache first, then refresh)
            refresh(paintCacheFirst = true)
        }

        // Live blocklist updates after first paint — must not race the first list fetch.
        viewModelScope.launch {
            delay(900)
            settingsRepository.settings
                .map {
                    ForumFilterConfig(
                        blockedThreads = it.blockedThreads.toHashSet(),
                        blockedUsers = it.blockedUsers.toHashSet(),
                        blockedKeywords = it.blockedKeywords,
                        timelineForumFilter = it.timelineForumFilter
                    )
                }
                .distinctUntilChanged()
                .collect { nextFilters ->
                    val prev = appliedBlockFilters
                    if (nextFilters == prev) return@collect
                    val onlyTimelineChanged = prev != null &&
                        prev.blockedThreads == nextFilters.blockedThreads &&
                        prev.blockedUsers == nextFilters.blockedUsers &&
                        prev.blockedKeywords == nextFilters.blockedKeywords &&
                        prev.timelineForumFilter != nextFilters.timelineForumFilter
                    applyBlockFilters(nextFilters)
                    if (onlyTimelineChanged && !supportsCustomTimelineFilter(forumId)) return@collect
                    if (_uiState.value.threads.isNotEmpty() && _uiState.value.displayedForumId == forumId) {
                        rebuildDisplayItems()
                    }
                }
        }

        // Seed cached board catalog immediately so timeline pills don't pop mid-fling at t=2.8s.
        viewModelScope.launch {
            val cachedGroups = runCatching { forumRepository.getCachedForumList() }.getOrNull()
            if (!cachedGroups.isNullOrEmpty() && _forumGroups.value.isEmpty()) {
                _forumGroups.value = cachedGroups
            }
            val cachedTimelines = runCatching { forumRepository.getCachedTimelineList() }.getOrNull()
            if (!cachedTimelines.isNullOrEmpty()) {
                _timelineItems.value = cachedTimelines
            }
        }

        // Network fallback only when disk cache was empty, and never emit mid-scroll.
        viewModelScope.launch {
            delay(2800)
            if (_forumGroups.value.isEmpty()) {
                userScrolling.first { !it }
                loadForumGroupsSync()
            }
            userScrolling.first { !it }
            loadTimelineItemsSync()
        }
    }

    private suspend fun loadForumGroupsSync() {
        forumRepository.getForumList().collect { response ->
            if (response is XdResponse.Success) {
                _forumGroups.value = response.data
            }
        }
    }

    private suspend fun loadTimelineItemsSync() {
        forumRepository.getTimelineList().collect { response ->
            if (response is XdResponse.Success && response.data.isNotEmpty()) {
                _timelineItems.value = response.data
            }
        }
    }

    /**
     * Defer detail-page network preload until list paint settles.
     * Only the first few rows of the *current page-1 snapshot* — never every paged chunk
     * (that flooded the network mid-scroll in emulator traces).
     */
    private fun scheduleSmartPreload(threads: List<Thread>, delayMs: Long = 2200L) {
        preloadJob?.cancel()
        if (threads.isEmpty()) return
        preloadJob = viewModelScope.launch {
            delay(delayMs)
            userScrolling.first { !it }
            delay(400)
            userScrolling.first { !it }
            // Cap here too so settings preloadCount cannot stampede
            threadRepository.smartPreloadThreads(threads.take(6))
        }
    }

    private fun applyBlockFilters(filters: ForumFilterConfig) {
        appliedBlockFilters = filters
        threadRows = ForumThreadRows(
            blockedThreads = filters.blockedThreads,
            blockedUsers = filters.blockedUsers,
            keywordMatcher = KeywordMatcher.build(filters.blockedKeywords),
            timelineForumFilter = filters.timelineForumFilter
        )
    }

    private suspend fun buildCurrentThreadRows(
        threads: List<Thread>,
        applyTimelineFilter: Boolean,
        prewarm: (List<ThreadListItem>) -> Unit = {}
    ): List<ThreadListItem> {
        while (true) {
            val projection = threadRows
            val rows = withContext(Dispatchers.Default) {
                projection.build(threads, applyTimelineFilter = applyTimelineFilter).also(prewarm)
            }
            if (projection === threadRows) return rows
        }
    }

    private fun rebuildDisplayItems() {
        viewModelScope.launch {
            val threads = _uiState.value.threads
            if (threads.isEmpty()) {
                _uiState.update { it.copy(displayItems = emptyList(), emptyHint = null) }
                return@launch
            }
            val applyTimelineFilter = supportsCustomTimelineFilter(forumId)
            val items = buildCurrentThreadRows(threads, applyTimelineFilter = applyTimelineFilter)
            // 过滤计算是挂起点：期间 loadNextPage 可能已追加新页（threads 引用变化）。
            // 旧快照的 items 覆盖回去会吞掉整页，且 currentPage 已推进无法自愈 → 放弃本次结果。
            if (_uiState.value.threads !== threads) return@launch
            _uiState.update { it.copy(displayItems = items) }
            val state = _uiState.value
            if (items.isEmpty() && !state.isLastPage && !state.isLoading && !state.isRefreshing) {
                blockedPageSkips = 0
                loadNextPage(fromAutoSkip = true)
            } else if (items.isEmpty()) {
                val filterActive = appliedBlockFilters?.timelineForumFilter?.isActive == true
                _uiState.update {
                    it.copy(
                        emptyHint = resolveFilteredEmptyHint(
                            isTimeline = applyTimelineFilter,
                            timelineFilterActive = filterActive,
                            reachedSkipCap = false
                        )
                    )
                }
            } else {
                blockedPageSkips = 0
                _uiState.update { it.copy(emptyHint = null) }
            }
        }
    }

    fun loadForumGroups() {
        viewModelScope.launch {
            forumRepository.getForumList().collect { response ->
                if (response is XdResponse.Success) {
                    _forumGroups.value = response.data
                }
            }
        }
        viewModelScope.launch {
            loadTimelineItemsSync()
        }
    }

    fun selectForum(
        id: String,
        name: String,
        readyGate: kotlinx.coroutines.Deferred<Unit>? = null
    ) {
        if (forumId == id) return
        forumId = id
        preloadJob?.cancel()
        blockedPageSkips = 0
        // Keep the current board's list mounted until the new board is ready so switching
        // never wipes the screen to a blank white void mid-fetch.
        _uiState.update {
            it.copy(
                currentForumName = name,
                isLoading = false,
                isRefreshing = true,
                isLastPage = false,
                errorMessage = null,
                emptyHint = null
            )
        }
        viewModelScope.launch {
            settingsDataStore.saveLastForum(id, name)
        }
        refresh(readyGate = readyGate)
    }

    fun loadNextPage(fromAutoSkip: Boolean = false) {
        val currentState = _uiState.value
        if (currentState.isLastPage) return
        // Do not page while a full refresh is in flight (avoids racing page counter / list).
        if (currentState.isLoading || currentState.isRefreshing) return
        if (fromAutoSkip && blockedPageSkips >= MAX_BLOCKED_PAGE_SKIPS) {
            val filterActive = appliedBlockFilters?.timelineForumFilter?.isActive == true
            _uiState.update {
                it.copy(
                    isLoading = false,
                    emptyHint = resolveFilteredEmptyHint(
                        isTimeline = supportsCustomTimelineFilter(forumId),
                        timelineFilterActive = filterActive,
                        reachedSkipCap = true
                    )
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true) }
        val pageToLoad = currentPage
        val requestForumId = forumId
        val requestIsTimeline = isTimelineForumId(requestForumId)
        val applyTimelineFilter = supportsCustomTimelineFilter(requestForumId)
        val requestGeneration = ++listGeneration

        listJob?.cancel()
        listJob = viewModelScope.launch {
            val flow = if (requestIsTimeline) {
                threadRepository.getTimeline(timelineApiId(requestForumId) ?: "1", pageToLoad)
            } else {
                threadRepository.getThreads(requestForumId, pageToLoad)
            }

            var rawNonEmpty = false
            var addedVisible = false
            var failed = false
            var settledThreads: List<Thread>? = null
            var settledDisplayItems: List<ThreadListItem>? = null
            var settledIsLastPage: Boolean? = null
            var settledError: String? = null
            try {
                var gotPage = false
                flow.settledForumPage().collect { response ->
                    // Drop stale responses if user switched boards mid-flight.
                    if (forumId != requestForumId || listGeneration != requestGeneration) return@collect
                    when (response) {
                        is XdResponse.Success -> {
                            val newThreads = response.data
                            // Append with SWR: replace any ids from this page, keep prior pages
                            val existing = _uiState.value.threads
                            val combinedList = appendForumPage(existing, newThreads) { it.id }
                            // Refilter the stable merged order atomically, including block-rule changes.
                            val displayItems = buildCurrentThreadRows(
                                threads = combinedList,
                                applyTimelineFilter = applyTimelineFilter
                            ) { built ->
                                val newlyAddedStart = existing.size.coerceAtMost(built.size)
                                if (newlyAddedStart < built.size) {
                                    com.mioo.dao.ui.components.HtmlPrewarmBridge.prewarmForumPreview(
                                        built.subList(newlyAddedStart, built.size),
                                        limit = 8
                                    )
                                }
                            }
                            if (forumId != requestForumId || listGeneration != requestGeneration) return@collect
                            val existingIds = existing.mapTo(HashSet()) { it.id }
                            val addedVisibleOnPage = displayItems.any { it.id !in existingIds }
                            // Advance only after the final page result has been accepted.
                            // Do NOT smart-preload every paged chunk — competes with fling + images.
                            if (!gotPage && newThreads.isNotEmpty()) {
                                gotPage = true
                                currentPage = pageToLoad + 1
                            }
                            if (newThreads.isNotEmpty()) rawNonEmpty = true
                            if (addedVisibleOnPage) addedVisible = true
                            settledThreads = combinedList
                            settledDisplayItems = displayItems
                            settledIsLastPage = newThreads.isEmpty() && !gotPage
                            settledError = null
                        }
                        is XdResponse.Error -> {
                            failed = true
                            settledError = "加载串列表失败: ${response.message}"
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (forumId == requestForumId && listGeneration == requestGeneration) {
                    val finalIsLastPage = settledIsLastPage ?: _uiState.value.isLastPage
                    val finalDisplayItems = settledDisplayItems ?: _uiState.value.displayItems
                    val finalThreads = settledThreads ?: _uiState.value.threads
                    val canChain = !failed && rawNonEmpty && !addedVisible &&
                        !finalIsLastPage &&
                        blockedPageSkips < MAX_BLOCKED_PAGE_SKIPS
                    if (canChain) {
                        blockedPageSkips++
                        _uiState.update { state ->
                            state.copy(
                                threads = finalThreads,
                                displayItems = finalDisplayItems,
                                isLoading = false,
                                isLastPage = finalIsLastPage,
                                errorMessage = settledError ?: if (settledThreads != null) null else state.errorMessage,
                                emptyHint = null
                            )
                        }
                        loadNextPage(fromAutoSkip = true)
                    } else {
                        if (addedVisible) blockedPageSkips = 0
                        val filterActive = appliedBlockFilters?.timelineForumFilter?.isActive == true
                        val hint = when {
                            finalDisplayItems.isNotEmpty() -> null
                            finalThreads.isNotEmpty() -> resolveFilteredEmptyHint(
                                isTimeline = applyTimelineFilter,
                                timelineFilterActive = filterActive,
                                reachedSkipCap = blockedPageSkips >= MAX_BLOCKED_PAGE_SKIPS
                            )
                            else -> null
                        }
                        _uiState.update { state ->
                            state.copy(
                                threads = finalThreads,
                                displayItems = finalDisplayItems,
                                isLoading = false,
                                isLastPage = finalIsLastPage,
                                errorMessage = settledError ?: if (settledThreads != null) null else state.errorMessage,
                                emptyHint = hint
                            )
                        }
                    }
                }
            }
        }
    }

    fun continuePastBlockedPages() {
        val state = _uiState.value
        if (state.isLoading || state.isRefreshing || state.isLastPage) return
        blockedPageSkips = 0
        _uiState.update { it.copy(emptyHint = null) }
        loadNextPage()
    }

    fun refresh(
        readyGate: kotlinx.coroutines.Deferred<Unit>? = null,
        paintCacheFirst: Boolean = false
    ) {
        val requestForumId = forumId
        val requestIsTimeline = isTimelineForumId(requestForumId)
        val applyTimelineFilter = supportsCustomTimelineFilter(requestForumId)
        val isBoardSwitch = _uiState.value.displayedForumId != requestForumId
        val allowCacheFirst = paintCacheFirst && _uiState.value.displayItems.isEmpty() && !isBoardSwitch
        val refreshToken = ++refreshGeneration
        val requestGeneration = ++listGeneration
        blockedPageSkips = 0
        // Keep existing threads visible while refreshing so only the top pull indicator
        // shows (not a second full-screen center spinner).
        _uiState.update {
            it.copy(
                isRefreshing = true,
                isLastPage = false,
                errorMessage = null,
                emptyHint = null
            )
        }

        // Cancel in-flight page/refresh + detail preload so SWR double-emit cannot race.
        listJob?.cancel()
        preloadJob?.cancel()
        listJob = viewModelScope.launch {
            val flow = if (requestIsTimeline) {
                threadRepository.getTimeline(timelineApiId(requestForumId) ?: "1", 1)
            } else {
                threadRepository.getThreads(requestForumId, 1)
            }

            var handoffBlocked = false
            var refreshed = false
            var paintedCache = false
            var settledThreads: List<Thread>? = null
            var settledDisplayItems: List<ThreadListItem>? = null
            var settledIsLastPage: Boolean? = null
            var settledError: String? = null
            var settledEmptyHint: String? = null
            try {
                var lastNonEmpty = false
                val pageFlow = if (allowCacheFirst) flow else flow.settledForumPage()
                pageFlow.collect { response ->
                    if (forumId != requestForumId || listGeneration != requestGeneration) return@collect
                    when (response) {
                        is XdResponse.Success -> {
                            val freshThreads = response.data.distinctBy { it.id }
                            lastNonEmpty = freshThreads.isNotEmpty()
                            val displayItems = buildCurrentThreadRows(
                                threads = freshThreads,
                                applyTimelineFilter = applyTimelineFilter
                            ) { built ->
                                if (isBoardSwitch || allowCacheFirst) {
                                    com.mioo.dao.ui.components.HtmlPrewarmBridge.prewarmForumPreview(
                                        built,
                                        limit = 6
                                    )
                                }
                            }
                            if (forumId != requestForumId || listGeneration != requestGeneration) return@collect
                            refreshed = true
                            currentPage = if (freshThreads.isEmpty()) 1 else 2
                            settledThreads = freshThreads
                            settledDisplayItems = displayItems
                            settledIsLastPage = freshThreads.isEmpty()
                            settledError = null
                            if (allowCacheFirst && !paintedCache && displayItems.isNotEmpty()) {
                                paintedCache = true
                                _uiState.update { state ->
                                    state.copy(
                                        displayedForumId = requestForumId,
                                        threads = freshThreads,
                                        displayItems = displayItems,
                                        isLoading = false,
                                        isRefreshing = true,
                                        isLastPage = false,
                                        errorMessage = null,
                                        emptyHint = null
                                    )
                                }
                            }
                        }
                        is XdResponse.Error -> {
                            settledError = "刷新失败: ${response.message}"
                        }
                    }
                }
                if (paintedCache && userScrolling.value) {
                    userScrolling.first { !it }
                }
                readyGate?.await()
                if (forumId != requestForumId || listGeneration != requestGeneration) return@launch
                if (forumId == requestForumId && listGeneration == requestGeneration) {
                    // Next page to request after a full page-1 refresh.
                    val visibleItems = settledDisplayItems ?: _uiState.value.displayItems
                    val visible = visibleItems.isNotEmpty()
                    val lastPageNow = settledIsLastPage ?: _uiState.value.isLastPage
                    if (lastNonEmpty && visible) {
                        // Well after cold list + first fling
                        val visibleThreadIds = visibleItems.asSequence().take(6).mapTo(HashSet()) { it.id }
                        val preloadTargets = (settledThreads ?: _uiState.value.threads)
                            .filter { it.id in visibleThreadIds }
                            .take(6)
                        scheduleSmartPreload(preloadTargets, delayMs = 3200L)
                    }
                    handoffBlocked = lastNonEmpty && !visible && !lastPageNow
                    if (lastNonEmpty && !visible && lastPageNow) {
                        val filterActive = appliedBlockFilters?.timelineForumFilter?.isActive == true
                        settledEmptyHint = resolveFilteredEmptyHint(
                            isTimeline = applyTimelineFilter,
                            timelineFilterActive = filterActive,
                            reachedSkipCap = false
                        )
                    }
                }
            } finally {
                if (forumId == requestForumId && listGeneration == requestGeneration) {
                    if (handoffBlocked) {
                        blockedPageSkips = 1
                        _uiState.update { state ->
                            val switchingNow = state.displayedForumId != requestForumId
                            state.copy(
                                displayedForumId = requestForumId,
                                boardSwitchGeneration = if (switchingNow) {
                                    state.boardSwitchGeneration + 1
                                } else {
                                    state.boardSwitchGeneration
                                },
                                threads = settledThreads ?: if (switchingNow) emptyList() else state.threads,
                                displayItems = settledDisplayItems ?: if (switchingNow) emptyList() else state.displayItems,
                                isRefreshing = false,
                                isLoading = false,
                                isLastPage = settledIsLastPage ?: state.isLastPage,
                                errorMessage = settledError ?: if (settledThreads != null) null else state.errorMessage,
                                emptyHint = null,
                                completedRefreshGeneration = if (refreshed) refreshToken else state.completedRefreshGeneration,
                                completedRefreshForumId = requestForumId
                            )
                        }
                        loadNextPage(fromAutoSkip = true)
                    } else {
                        _uiState.update { state ->
                            val switchingNow = state.displayedForumId != requestForumId
                            state.copy(
                                displayedForumId = requestForumId,
                                boardSwitchGeneration = if (switchingNow) {
                                    state.boardSwitchGeneration + 1
                                } else {
                                    state.boardSwitchGeneration
                                },
                                threads = settledThreads ?: if (switchingNow) emptyList() else state.threads,
                                displayItems = settledDisplayItems ?: if (switchingNow) emptyList() else state.displayItems,
                                isRefreshing = false,
                                isLoading = false,
                                isLastPage = settledIsLastPage ?: state.isLastPage,
                                errorMessage = settledError ?: if (settledThreads != null) null else state.errorMessage,
                                emptyHint = settledEmptyHint ?: state.emptyHint,
                                completedRefreshGeneration = if (refreshed) refreshToken else state.completedRefreshGeneration,
                                completedRefreshForumId = requestForumId
                            )
                        }
                    }
                }
            }
        }
    }

    fun createThread(
        title: String,
        author: String,
        content: String,
        imageFile: java.io.File? = null,
        cookie: String? = null,
        targetForumId: String = forumId,
        targetForumName: String = _uiState.value.currentForumName,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val normalizedForumId = targetForumId.trim()
        if (!isPostableBoardId(normalizedForumId)) {
            onResult(false, "请先选择发布板块")
            return
        }
        val resolvedForumName = targetForumName.trim().ifBlank { "板块 $normalizedForumId" }
        viewModelScope.launch {
            try {
                threadRepository.doPostThread(
                    fid = normalizedForumId,
                    title = if (title.isBlank()) null else title,
                    name = if (author.isBlank()) null else author,
                    email = null,
                    content = content,
                    imageFile = imageFile,
                    cookie = cookie,
                    forumName = resolvedForumName
                ).collect { response ->
                    when (response) {
                        is XdResponse.Success -> {
                            if (response.data == "已提交") {
                                onResult(false, "提交结果暂不确定，正文和图片已保留，请先查看是否已经发出")
                            } else {
                                onResult(true, "发串成功")
                                if (shouldRefreshAfterCreateThread(normalizedForumId, forumId)) {
                                    refresh()
                                }
                            }
                        }
                        is XdResponse.Error -> {
                            onResult(false, response.message.ifBlank { "发串失败" })
                        }
                    }
                }
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "发串失败")
            }
        }
    }

    // --- 发言草稿箱：发串草稿 ---

    val postDrafts = draftStorage.getDrafts()
        .map { drafts -> drafts.filter { it.type == com.mioo.dao.data.local.DraftEntity.TYPE_POST } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 草稿箱里待恢复的发串草稿（跨屏总线，单例持有）。 */
    val postDraftPrefill: StateFlow<com.mioo.dao.data.local.DraftEntity?>
        get() = draftPrefillBus.pending

    fun consumePostDraftPrefill() {
        draftPrefillBus.consume()
    }

    fun savePostDraft(
        title: String,
        author: String,
        content: String,
        draftId: Long,
        targetForumId: String = forumId,
        targetForumName: String = _uiState.value.currentForumName,
        onDone: (Long?) -> Unit
    ) {
        val boardId = targetForumId.trim().ifEmpty { LEGACY_POST_DRAFT_TARGET_ID }
        val boardName = targetForumName.trim().ifEmpty { UNASSIGNED_POST_DRAFT_BOARD_NAME }
        viewModelScope.launch {
            try {
                val id = draftStorage.savePostDraft(boardId, boardName, author, title, content, draftId)
                onDone(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onDone(null)
            }
        }
    }

    fun deleteDraft(id: Long) {
        viewModelScope.launch {
            draftStorage.deleteDraft(id)
        }
    }

    /** 发送成功后清掉本板块的发串草稿（含手动存的与草稿箱预填的）。 */
    fun deletePostDraftsForCurrentBoard() {
        viewModelScope.launch {
            draftStorage.deletePostDrafts(forumId)
        }
    }
}
