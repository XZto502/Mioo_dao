package com.mioo.dao.ui.screens.thread

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.local.PostDraftContent
import com.mioo.dao.data.local.ThreadProgressEntity
import com.mioo.dao.data.local.ReaderProgressEntity
import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.repository.FloorBookmarkRepository
import com.mioo.dao.data.repository.FloorDestination
import com.mioo.dao.data.repository.FloorLocator
import com.mioo.dao.data.repository.LocatedFloor
import com.mioo.dao.data.repository.UpdatesRepository
import com.mioo.dao.data.repository.floorBookmarkExcerpt
import com.mioo.dao.data.repository.realReplies
import com.mioo.dao.utils.suspendRunCatching
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mioo.dao.data.model.FeedFolder
import com.mioo.dao.data.model.NovelReaderSettings
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.repository.BookmarkRepository
import com.mioo.dao.data.repository.CloudFeedRepository
import com.mioo.dao.data.repository.DraftStorage
import com.mioo.dao.data.repository.HistoryRepository
import com.mioo.dao.data.repository.OfflineThreadRepository
import com.mioo.dao.data.repository.ReadingProgressRepository
import com.mioo.dao.data.repository.SettingsRepository
import com.mioo.dao.data.repository.SubscriptionWatchRepository
import com.mioo.dao.data.repository.ThreadRepository
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.ui.components.HtmlPrewarmBridge
import com.mioo.dao.ui.components.IslandImage
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.ReplyDisplayItem
import com.mioo.dao.ui.components.decodeHtmlEntities
import com.mioo.dao.ui.components.toPostData
import com.mioo.dao.utils.DiceRulePreset
import com.mioo.dao.utils.KeywordMatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * List + filter state. Collected by the LazyColumn body — must not include
 * bookmark / download / ref-popup fields (those live in [ThreadChromeUiState] /
 * [ThreadRefPopupUiState]).
 */
@Immutable
data class ThreadListUiState(
    val thread: Thread? = null,
    val mainPostData: PostData? = null,
    val displayItems: List<ReplyDisplayItem> = emptyList(),
    val showPoOnly: Boolean = false,
    val isLoading: Boolean = false,
    val isReplacing: Boolean = false,
    val pagingDirection: Int = 0,
    val contentRevision: Int = 0,
    val errorMessage: String? = null,
    val nextPageError: String? = null,
    val previousPageError: String? = null,
    val isLastPage: Boolean = false,
    val currentPage: Int = 1,
    val startPage: Int = 1,
    /** After auto-resume page load, UI scrolls to this index once then clears it. */
    val pendingScrollIndex: Int? = null,
    val pendingScrollOffset: Int = 0,
    val showImagesOnly: Boolean = false,
    val visitingFloor: Boolean = false,
    val readerStart: ReaderProgressEntity? = null,
    val hasOrigin: Boolean = false,
    val highlightPostId: String? = null,
    val failedFloorLookup: Boolean = false,
    val searchQuery: String = "",
    val filterHint: String? = null
) {
    val canRetryOpening: Boolean
        get() = thread == null && !isLoading && !isReplacing && errorMessage != null
}

/** Top-bar chrome only — bookmark / folders / offline download. */
@Immutable
data class ThreadChromeUiState(
    val isSubscribed: Boolean = false,
    /** Thread lives in a 云端收藏夹 (cloud feed cache) — icon also lights up for it. */
    val isCloudSubscribed: Boolean = false,
    val failedRemovalFolders: Set<String> = emptySet(),
    val feedFolders: List<FeedFolder> = emptyList(),
    val defaultFeedFolderUuid: String? = null,
    val isDownloading: Boolean = false,
    /** 本串已离线（offline_threads 有标记）——三点菜单显示「更新离线缓存 (已保存)」。 */
    val isOfflineSaved: Boolean = false,
    /** 本串已缓存所属的云端收藏夹 uuid 集合（收藏菜单按夹显示"已收藏进该夹"）。 */
    val cloudFolderUuids: Set<String> = emptySet(),
    val localBookmarksNotifyEnabled: Boolean = true,
    val watchNotifyMode: Int = com.mioo.dao.data.local.SubscriptionNotifyMode.FOLLOW_FOLDER
) {
    val folderDefaultNotifyEnabled: Boolean
        get() = (isSubscribed && localBookmarksNotifyEnabled) ||
            feedFolders.any { it.uuid in cloudFolderUuids && it.notifyEnabled }
}

/** Nested >>No.xxxx popup — isolated so open/close never invalidates the list. */
@Immutable
data class ThreadRefPopupUiState(
    val refPostId: String? = null,
    val refPostData: PostData? = null,
    val isRefLoading: Boolean = false,
    val refError: String? = null,
    val locating: Boolean = false,
    val locationError: String? = null,
    val canGoBack: Boolean = false
)

/** Reply composer state — isolated so typing does not recompose the LazyColumn. */
@Immutable
data class ReplyComposerState(
    val replyText: String = "",
    val title: String = "",
    val name: String = "",
    val quotedPostNo: String? = null,
    val isReplying: Boolean = false,
    val replyError: String? = null,
    val loadingDraft: Boolean = false
)

@HiltViewModel
class ThreadViewModel @Inject constructor(
    private val floorLocator: FloorLocator,
    private val floorBookmarks: FloorBookmarkRepository,
    private val updatesRepository: UpdatesRepository,
    private val threadRepository: ThreadRepository,
    private val historyRepository: HistoryRepository,
    private val readingProgressRepository: ReadingProgressRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val cloudFeedRepository: CloudFeedRepository,
    private val draftStorage: DraftStorage,
    private val subscriptionWatchRepository: SubscriptionWatchRepository,
    private val offlineThreadRepository: OfflineThreadRepository,
    private val settingsRepository: SettingsRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val fromOfflineList = savedStateHandle.get<Boolean>("offline") == true
    private var pendingJumpToLatest = savedStateHandle.get<Boolean>("jumpToLatest") == true
    val threadId: String = savedStateHandle.get<String>("threadId")
        ?: throw IllegalArgumentException("threadId is required")
    private var openingFloor = FloorDestination(
        threadId, savedStateHandle.get<Long>("floorId") ?: 0L,
        savedStateHandle.get<Int>("floorPage") ?: 0,
        savedStateHandle.get<Int>("readThrough") ?: -1,
        fromOfflineList
    ).takeIf { it.unread || it.postId > 0L }
    private var origin: FloorOrigin? = null
    private var locateJob: Job? = null

    private val _listState = MutableStateFlow(ThreadListUiState(isLoading = true))
    val listUiState: StateFlow<ThreadListUiState> = _listState.asStateFlow()

    private val _chromeState = MutableStateFlow(ThreadChromeUiState())
    val chromeUiState: StateFlow<ThreadChromeUiState> = _chromeState.asStateFlow()

    private val _refPopupState = MutableStateFlow(ThreadRefPopupUiState())
    val refPopupUiState: StateFlow<ThreadRefPopupUiState> = _refPopupState.asStateFlow()

    private val _composerState = MutableStateFlow(ReplyComposerState(loadingDraft = true))
    val composerState: StateFlow<ReplyComposerState> = _composerState.asStateFlow()

    /** 本串独立选中的饼干下标；null = 未单独选过，跟随全局。绝不写回全局。 */
    private val _threadCookieIndex = MutableStateFlow<Int?>(null)
    val threadCookieIndex: StateFlow<Int?> = _threadCookieIndex.asStateFlow()

    /** 本串的骰点规则（默认纯色；按串记忆）。 */
    private val _dicePreset = MutableStateFlow(DiceRulePreset.NEUTRAL_DEFAULT)
    val dicePreset: StateFlow<DiceRulePreset> = _dicePreset.asStateFlow()

    val novelReaderSettings: StateFlow<NovelReaderSettings> = settingsRepository.novelReaderSettings

    fun updateNovelReaderSettings(settings: NovelReaderSettings) =
        settingsRepository.updateNovelReaderSettings(settings)

    fun pageNumberForPost(postId: String): Int =
        if (postId == threadId) 1 else replyPages[postId] ?: _listState.value.startPage

    fun selectThreadCookie(index: Int) {
        _threadCookieIndex.value = index
    }

    /** 切换本串骰点规则并持久化（整串胶囊颜色实时刷新）。 */
    fun setDicePreset(preset: DiceRulePreset) {
        _dicePreset.value = preset
        viewModelScope.launch {
            settingsRepository.saveThreadDicePreset(threadId, preset)
        }
    }

    fun updateThreadNotifyMode(mode: Int) {
        viewModelScope.launch {
            val thread = _listState.value.thread
            subscriptionWatchRepository.setThreadNotifyMode(
                threadId = threadId,
                mode = mode,
                title = thread?.title,
                poUserHash = thread?.userHash.orEmpty(),
                replyCount = thread?.replyCount ?: 0
            )
        }
    }

    /**
     * Per-key observable quote map. Compose only invalidates items that read a given id,
     * so filling quote A does not recompose the card that only needs quote B.
     */
    private val quoteReplies = java.util.concurrent.ConcurrentHashMap<String, Reply>()
    private val quoteSlotLock = Any()
    private val quotePostSlots = HashMap<String, androidx.compose.runtime.MutableState<PostData?>>()

    fun quotePostState(id: String): androidx.compose.runtime.State<PostData?> {
        synchronized(quoteSlotLock) {
            return quotePostSlots.getOrPut(id) { mutableStateOf(null) }
        }
    }

    /** Warming HTML doesn't need subscriptions. Only visible rows create missing slots. */
    internal fun resolvedQuoteSnapshot(
        window: List<ReplyDisplayItem>,
        enabled: Boolean
    ): List<List<PostData>> {
        if (!enabled || window.none { it.quoteIds.isNotEmpty() }) return emptyList()
        return synchronized(quoteSlotLock) {
            window.map { row ->
                if (row.quoteIds.isEmpty()) emptyList()
                else row.quoteIds.mapNotNull { quotePostSlots[it]?.value }
            }
        }
    }

    private fun buildSharePostsFromSnapshot(
        thread: Thread,
        posts: List<Reply>,
        extraPost: PostData? = null
    ): List<PostData> {
        val poUserHash = thread.userHash
        val list = ArrayList<PostData>(posts.size + 2)
        list.add(thread.toPostData().copy(isPo = true))
        for (reply in posts) {
            val isPo = reply.userHash == poUserHash
            val cached = displayCache.get(reply.id)
            val postData = if (cached != null && cached.first == reply && cached.second.postData.isPo == isPo) {
                cached.second.postData
            } else {
                reply.toPostData(isPo)
            }
            list.add(postData)
        }
        val base = list.distinctBy { it.id }.sortedBy { it.id.toLongOrNull() ?: 0L }
        return if (extraPost != null && base.none { it.id == extraPost.id }) {
            (base + extraPost).sortedBy { it.id.toLongOrNull() ?: 0L }
        } else {
            base
        }
    }

    fun sharePosts(): List<PostData> {
        val thread = _listState.value.thread ?: return emptyList()
        return buildSharePostsFromSnapshot(thread, rawPosts)
    }

    suspend fun buildSharePosts(extraPost: PostData? = null): List<PostData> {
        val thread = _listState.value.thread ?: return emptyList()
        val postsSnapshot = rawPosts
        return withContext(Dispatchers.Default) {
            buildSharePostsFromSnapshot(thread, postsSnapshot, extraPost)
        }
    }

    suspend fun shareForumName(): String = threadRepository.shareForumName(_listState.value.thread?.fidStr)

    suspend fun resolveForumName(fid: String?): String = threadRepository.shareForumName(fid)

    suspend fun loadShareContexts(posts: List<PostData>): Map<String, PostData> = coroutineScope {
        val local = buildSharePosts().associateBy { it.id }
        val main = local[threadId]
        val ids = withContext(Dispatchers.Default) {
            posts.flatMap { com.mioo.dao.ui.components.shareContextIds(it, true) }.distinct()
        }
        val semaphore = Semaphore(3)
        val upstream = ids.filterNot { it in local }.map { id -> async {
            semaphore.withPermit {
                try {
                    val reply = quoteReplies[id] ?: kotlinx.coroutines.withTimeoutOrNull(8000L) {
                        (threadRepository.getRefPost(id).first() as? XdResponse.Success)?.data
                    }
                    reply?.let { id to it.toPostData(it.userHash == main?.userId) }
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
                } catch (_: Exception) { null }
            }
        } }.awaitAll().filterNotNull().toMap()
        local + upstream
    }

    companion object {
        private const val PAGE_SIZE = 19
        private const val DRAFT_DEBOUNCE_MS = 400L
        /** Keep quote network low so open-thread first paint keeps bandwidth/CPU. */
        private const val MAX_PARALLEL_QUOTE_FETCHES = 3
        /** Cap network quote resolves per page load (local/seeded quotes unlimited). */
        private const val MAX_NETWORK_QUOTES_PER_PAGE = 10
        private const val MAX_FILTERED_SKIPS = 4
        private const val REPORT_BOARD_FID = "18" // 值班室
    }

    private var currentPage = 1
    private var isLastPage = false
    /** Extra pages requested because a raw page added no visible replies. */
    private var filteredSkips = 0
    private var draftSaveJob: Job? = null
    private val draftWriteMutex = Mutex()
    val requestedReplyDraftId = savedStateHandle.get<Long>("replyDraftId")?.takeIf { it > 0 }
    private var pendingReplyDraft: DraftEntity? = null
    private var editingReply = false
    private var replyDraftId: Long? = null
    private var savedReplyFields = PostDraftContent("", "", "")
    private var draftReadSucceeded = true
    private var rebuildJob: Job? = null
    private var lastVisibleReadId = 0L
    // Earliest page actually visited since opening or explicitly jumping. A
    // prefetched previous page does not bridge a gap in unread replies.
    private var firstReadingPage = 1
    /** Bumps on every new load so stale SWR/network emissions cannot overwrite a newer page. */
    private val pagingRequests = PagingRequestCoordinator()
    private val loadGeneration get() = pagingRequests.generation
    private val previousPrefetch = PreviousPagePrefetch<Pair<Int, Boolean>, XdResponse<Thread>>(viewModelScope)

    private fun preparePreviousPage() {
        val state = _listState.value
        if (state.startPage <= 1) {
            previousPrefetch.clear()
            return
        }
        val page = state.startPage - 1
        val poOnly = state.showPoOnly
        previousPrefetch.prepare(page to poOnly) {
            (if (poOnly) threadRepository.getPoDetail(threadId, page)
             else threadRepository.getThreadDetail(threadId, page, preferOffline = fromOfflineList)).first()
        }
    }
    private var quoteFetchJob: Job? = null
    private val readingPositions = ThreadReadingPositions()
    private var readerPositions = ReaderPositions()
    private val displayCache = ThreadDisplayCache()
    private var replyIndexById: Map<String, Int> = emptyMap()
    private var replyPageLocalIndexById: Map<String, Int> = emptyMap()
    private var firstDisplayIndexByPage: Map<Int, Int> = emptyMap()
    private var lastDisplayFilter: DisplayFilterSnapshot? = null
    /**
     * Page-local list index for continue-reading / jump.
     * Seeded once into [ThreadListUiState.pendingScrollIndex] so LazyListState can open there
     * without painting at top first. Not re-applied on SWR network (stable item keys keep scroll).
     */
    private var stickyResumeIndex: Int? = null
    private var resumePostId: String? = null
    private var resumeOffset = 0
    // Published page maps are never mutated. Workers can share the previous snapshot directly.
    private var replyPages: Map<String, Int> = emptyMap()
    /** Whether [stickyResumeIndex] was already written into list state for this load. */
    private var resumeScrollSeeded: Boolean = false
    /** After prepending, wait until user leaves the top edge before auto-loading earlier pages again. */
    private var suppressPreviousLoad: Boolean = false
    private var prependAnchorProvider: ((List<String>, Boolean) -> Pair<Int, Int>?)? = null

    fun registerPrependAnchorProvider(provider: ((List<String>, Boolean) -> Pair<Int, Int>?)?) {
        prependAnchorProvider = provider
    }

    /** Unfiltered replies as returned by the API (after page merge). */
    private var rawPosts: List<Reply> = emptyList()
    private var blockedUsers: Set<String> = emptySet()
    private val pendingBookmarkFolders = mutableSetOf<String>()
    /** Prebuilt multi-pattern matcher for block keywords. */
    private var keywordMatcher: KeywordMatcher = KeywordMatcher.EMPTY

    /** Small content→quoteIds cache so seed/fetch/filter don't re-regex the same HTML. */
    private val quoteIdExtractCache = BoundedQuoteIdCache(512)

    val totalPages: Int
        get() {
            val replyCount = _listState.value.thread?.replyCount ?: 0
            if (replyCount <= 0) return 1
            return (replyCount + PAGE_SIZE - 1) / PAGE_SIZE
        }

    private val draftLoadJob = viewModelScope.launch {
        try {
            if (requestedReplyDraftId != null || settingsRepository.settings.value.draftBoxEnabled) {
                pendingReplyDraft = draftStorage.getReplyDraft(threadId, requestedReplyDraftId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            draftReadSucceeded = false
            android.util.Log.w("ReplyDraft", "Could not load reply draft", e)
        }
        if (editingReply) restorePendingReply()
        _composerState.update { it.copy(loadingDraft = false) }
    }

    init {
        viewModelScope.launch {
            // 已收藏 = 本地收藏 或 云端收藏夹成员（云端状态来自 feed 列表缓存）
            kotlinx.coroutines.flow.combine(
                bookmarkRepository.isBookmarked(threadId),
                cloudFeedRepository.isInCloudFeed(threadId)
            ) { local, cloud -> local to cloud }
                .collect { (local, cloud) ->
                    _chromeState.update {
                        it.copy(isSubscribed = local, isCloudSubscribed = cloud)
                    }
                }
        }

        viewModelScope.launch {
            // 本串离线状态：下载完成/删除离线后三点菜单文案实时翻转
            offlineThreadRepository.isThreadDownloaded(threadId).collect { downloaded ->
                _chromeState.update { it.copy(isOfflineSaved = downloaded) }
            }
        }

        viewModelScope.launch {
            // 本串已缓存所属的云端收藏夹：收藏菜单按夹显示"已收藏进该夹"态
            cloudFeedRepository.observeCloudFolderUuids(threadId).collect { uuids ->
                _chromeState.update { it.copy(cloudFolderUuids = uuids) }
            }
        }

        viewModelScope.launch {
            subscriptionWatchRepository.observeThreadNotifyMode(threadId).collect { mode ->
                _chromeState.update { it.copy(watchNotifyMode = mode) }
            }
        }

        viewModelScope.launch {
            settingsRepository.settings
                .map { it.feedFolders to it.localBookmarksNotifyEnabled }
                .distinctUntilChanged()
                .collect { (folders, localNotify) ->
                    _chromeState.update {
                        it.copy(feedFolders = folders, localBookmarksNotifyEnabled = localNotify)
                    }
                }
        }

        viewModelScope.launch {
            settingsRepository.defaultFeedFolderFlow
                .distinctUntilChanged()
                .collect { uuid ->
                    _chromeState.update { it.copy(defaultFeedFolderUuid = uuid.ifBlank { null }) }
                }
        }

        viewModelScope.launch {
            settingsRepository.settings
                .map { it.blockedUsers to it.blockedKeywords }
                .distinctUntilChanged()
                .collect { (users, keywords) ->
                    blockedUsers = users.toHashSet()
                    keywordMatcher = KeywordMatcher.build(keywords)
                    scheduleRebuildDisplayItems()
                }
        }

        // 本串独立饼干选择：进串恢复上次回复所用饼干（仅本串状态，不改全局选中）
        viewModelScope.launch {
            val remembered = settingsRepository.getThreadCookie(threadId) ?: return@launch
            val idx = settingsRepository.settings.value.cookiesList.indexOf(remembered)
            if (idx >= 0) _threadCookieIndex.value = idx
        }

        // 本串骰点规则：按串记忆，未设置过的串回退默认纯色
        viewModelScope.launch {
            _dicePreset.value = settingsRepository.getThreadDicePreset(threadId)
                ?: DiceRulePreset.NEUTRAL_DEFAULT
        }

        loadThreadDetails()
    }

    fun openLatestReplies() {
        openingFloor = null
        _listState.update { it.copy(readerStart = null) }
        continueReadingHere()
        pendingJumpToLatest = true
        loadThreadDetails()
    }

    fun retryOpening() {
        if (_listState.value.canRetryOpening) {
            // No rows exist to scroll to. Retry the original resume/latest request.
            loadThreadDetails()
        }
    }

    private fun loadThreadDetails() {
        val openingGeneration = pagingRequests.begin()
        quoteFetchJob?.cancel()
        isLastPage = false
        rawPosts = emptyList()
        replyIndexById = emptyMap()
        replyPageLocalIndexById = emptyMap()
        firstDisplayIndexByPage = emptyMap()
        lastDisplayFilter = null
        // This ViewModel is bound to one thread; keep resolved quotes across reloads.
        quoteIdExtractCache.evictAll()
        stickyResumeIndex = null
        resumePostId = null
        resumeOffset = 0
        replyPages = emptyMap()
        resumeScrollSeeded = false
        lastVisibleReadId = 0L

        // Stay on spinner until the target page is ready (no empty list / top flash)
        _listState.update {
            it.copy(
                isLoading = true,
                isReplacing = true,
                errorMessage = null,
                failedFloorLookup = false,
                highlightPostId = null,
                thread = null,
                displayItems = emptyList(),
                mainPostData = null,
                isLastPage = false,
                pendingScrollIndex = null,
                showPoOnly = it.showPoOnly && !pendingJumpToLatest,
                showImagesOnly = false,
                // 保留 searchQuery：发送回复后的 reload 不应静默清掉仍在生效的串内搜索
                //（退出搜索由 UI 显式调用 updateSearchQuery("")）
                searchQuery = _listState.value.searchQuery
            )
        }
        _refPopupState.value = ThreadRefPopupUiState()

        // Read progress first and open that page directly — avoids page1 paint then jump
        viewModelScope.launch {
            val destination = openingFloor
            if (destination != null) {
                val hit = suspendRunCatching { floorLocator.locate(destination) }.getOrNull()
                if (openingGeneration != loadGeneration) return@launch
                if (hit == null || !canDisplayFloor(hit)) {
                    val message = when {
                        hit != null -> "该楼层已被屏蔽"
                        destination.unread -> "未能确认第一条未读回复，已保留未读位置"
                        else -> "未能定位 No.${destination.postId}，楼层可能已删除或暂时无法访问"
                    }
                    _listState.update {
                        it.copy(isLoading = false, isReplacing = false, failedFloorLookup = true, errorMessage = message)
                    }
                    return@launch
                }
                openingFloor = null
                publishFloorWindow(hit, temporary = !destination.unread)
                return@launch
            }
            // Explicit floor/unread/latest destinations take precedence over the saved reader.
            val current = _listState.value
            val reader = when {
                pendingJumpToLatest || current.visitingFloor -> null
                current.readerStart != null -> readerPositions.forMode(current.showPoOnly) ?: current.readerStart
                else -> suspendRunCatching { readingProgressRepository.readerForOpening(threadId) }.getOrNull()
            }
            if (openingGeneration != loadGeneration) return@launch
            val progress = readingPositions.forOpening(current.showPoOnly && reader == null, pendingJumpToLatest) {
                runCatching { readingProgressRepository.getThreadProgress(threadId) }.getOrNull()
            }
            if (openingGeneration != loadGeneration) return@launch
            val targetPage = (reader?.page ?: progress?.page ?: 1).coerceAtLeast(1)
            resumePostId = reader?.postId ?: progress?.anchorPostId
            if (reader != null) {
                readerPositions.record(reader)
                stickyResumeIndex = 0
            } else if (progress != null) {
                resumeOffset = progress.scrollOffset
                stickyResumeIndex = progress.firstVisibleIndex.coerceAtLeast(0)
            }

            currentPage = targetPage
            _listState.update {
                it.copy(
                    currentPage = targetPage,
                    readerStart = reader,
                    showPoOnly = reader?.poOnly ?: it.showPoOnly,
                    startPage = targetPage
                )
            }
            loadPage(page = targetPage, mode = LoadMode.REPLACE)
        }
    }

    fun loadNextPage(resetFilterSkip: Boolean = false) {
        if (resetFilterSkip) filteredSkips = 0
        if (_listState.value.isLoading || isLastPage) return
        loadPage(
            page = currentPage,
            mode = LoadMode.APPEND,
            fromFilterSkip = !resetFilterSkip && filteredSkips > 0
        )
    }

    /** Load the page before [ThreadListUiState.startPage] so scrolling up can decrease the page number. */
    fun loadPreviousPage() {
        val start = _listState.value.startPage
        if (suppressPreviousLoad || start <= 1 || _listState.value.isLoading) return
        loadPage(page = start - 1, mode = LoadMode.PREPEND)
    }

    /** Call when the list has scrolled away from the top edge after a prepend. */
    fun allowPreviousLoad() {
        suppressPreviousLoad = false
    }

    fun jumpToPage(page: Int) {
        val total = totalPages
        if (page < 1 || page > total) return
        val state = _listState.value
        val loadedIndex = loadedPageJumpIndex(page, state.startPage, state.isReplacing) {
            firstDisplayIndexByPage[page] ?: -1
        }
        if (loadedIndex != null) {
            if (!state.visitingFloor && !state.showPoOnly) firstReadingPage = page
            resumePostId = null
            resumeOffset = 0
            stickyResumeIndex = null
            _listState.update { it.copy(pendingScrollIndex = loadedIndex, pendingScrollOffset = 0) }
            return
        }
        // Do not bail on isLoading — resume must cancel in-flight page-1 SWR via loadGeneration

        currentPage = page
        isLastPage = false
        suppressPreviousLoad = false
        rawPosts = emptyList()
        // Land at top of the jumped page (OP + first replies of that page)
        resumePostId = null
        resumeOffset = 0
        stickyResumeIndex = 0
        resumeScrollSeeded = false
        _listState.update {
            it.copy(
                // 不清空 displayItems：旧页内容保留到新页数据整体替换（SWR 同款行为），
                // 清空会在 AMOLED 纯黑背景上闪黑帧。落顶由 stickyResumeIndex 种子完成。
                isLastPage = false,
                pendingScrollIndex = null,
                isLoading = true,
                isReplacing = true
            )
        }
        loadPage(page = page, mode = LoadMode.REPLACE)
    }

    private enum class LoadMode {
        REPLACE, APPEND, PREPEND;
        fun toThreadLoadMode(): ThreadLoadMode = when (this) {
            REPLACE -> ThreadLoadMode.REPLACE
            APPEND -> ThreadLoadMode.APPEND
            PREPEND -> ThreadLoadMode.PREPEND
        }
    }

    private data class PreparedPageState(
        val windowStart: Int,
        val windowEnd: Int,
        val isLast: Boolean,
        val newPosts: List<Reply>,
        val combinedPosts: List<Reply>,
        val nextReplyPages: HashMap<String, Int>,
        val mainPostData: PostData,
        val displayItems: List<ReplyDisplayItem>,
        val indexMaps: DisplayIndexMaps,
        val filterSnapshot: DisplayFilterSnapshot,
        val seedPending: Int?,
        val seededQuotes: Map<String, Pair<Reply, PostData>>
    )

    private data class PreparedRefreshState(
        val posts: List<Reply>,
        val hasNewReplies: Boolean,
        val nextReplyPages: HashMap<String, Int>,
        val mainPostData: PostData,
        val items: List<ReplyDisplayItem>,
        val indexMaps: DisplayIndexMaps,
        val filterSnapshot: DisplayFilterSnapshot,
        val seededQuotes: Map<String, Pair<Reply, PostData>>
    )

    private fun currentFilterSnapshot(
        poUserHash: String?,
        state: ThreadListUiState = _listState.value,
        poOnly: Boolean = state.showPoOnly
    ): DisplayFilterSnapshot =
        DisplayFilterSnapshot(
            poUserHash = poUserHash,
            showPoOnly = poOnly,
            showImagesOnly = state.showImagesOnly,
            searchQuery = state.searchQuery,
            blockedUsers = blockedUsers,
            keywordMatcher = keywordMatcher
        )

    /** 原地刷新已加载页：不清空列表、不重新播种滚动位置、不删除阅读历史。 */
    fun refreshThread(tailOnly: Boolean = false, onResult: (String) -> Unit) {
        val before = _listState.value
        if (before.isLoading || before.thread == null) return
        val gen = pagingRequests.begin()
        quoteFetchJob?.cancel()
        val start = before.startPage
        val end = before.currentPage.coerceAtLeast(start)
        _listState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            try {
                val pages = mutableListOf<Thread>()
                val refreshedPages = HashMap<String, Int>()
                var page = if (tailOnly) end else start
                var throughPage = end
                while (page <= throughPage) {
                    val flow = if (before.showPoOnly) {
                        threadRepository.getPoDetail(threadId, page)
                    } else {
                        threadRepository.getThreadDetail(threadId, page)
                    }
                    // 等缓存与网络收敛后再整体提交，避免刷新过程中列表反复替换。
                    val response = flow.last()
                    if (gen != loadGeneration) return@launch
                    when (response) {
                        is XdResponse.Success -> {
                            check(response.data.idStr == threadId) { "返回的串内容不匹配" }
                            pages += response.data
                            response.data.replies.orEmpty().forEach { refreshedPages[it.idStr] = page }
                            if (tailOnly && response.data.replies.isNullOrEmpty()) {
                                throughPage = page
                            } else if (tailOnly) {
                                val pageCount = ((response.data.replyCount ?: 0) + PAGE_SIZE - 1) / PAGE_SIZE
                                throughPage = maxOf(throughPage, pageCount)
                            }
                        }
                        is XdResponse.Error -> error(response.message)
                    }
                    page++
                }
                val thread = pages.last()
                val loadedEnd = page - 1
                val prevRawPosts = rawPosts
                val prevReplyPages = replyPages
                val beforeReplyCount = before.thread.replyCount ?: 0
                val initialFilter = currentFilterSnapshot(thread.userHash)
                val existingQuoteIds = HashSet<String>(quoteReplies.keys)
                var prepared = withContext(Dispatchers.Default) {
                    val retained = if (tailOnly) {
                        prevRawPosts.filter { (prevReplyPages[it.idStr] ?: end) < end }
                    } else {
                        emptyList()
                    }
                    val posts = (retained + pages.flatMap { it.replies.orEmpty() })
                        .distinctBy { it.id }.sortedBy { it.id }
                    val hasNewReplies = (thread.replyCount ?: 0) > beforeReplyCount ||
                        posts.any { it.idStr !in prevReplyPages }
                    if (tailOnly) {
                        retained.forEach { post -> prevReplyPages[post.idStr]?.let { refreshedPages[post.idStr] = it } }
                    }
                    val items = buildDisplayItemsList(
                        posts = posts,
                        poUserHash = initialFilter.poUserHash,
                        blockedUsers = initialFilter.blockedUsers,
                        keywordMatcher = initialFilter.keywordMatcher,
                        showImagesOnly = initialFilter.showImagesOnly,
                        searchQuery = initialFilter.searchQuery,
                        displayCache = displayCache,
                        quoteIdExtractor = ::extractQuoteIdsFromContent
                    )
                    val indexMaps = buildDisplayIndexMaps(items, refreshedPages)
                    val seededQuotes = prepareLocalQuotes(posts, posts, thread, existingQuoteIds)
                    PreparedRefreshState(
                        posts = posts,
                        hasNewReplies = hasNewReplies,
                        nextReplyPages = refreshedPages,
                        mainPostData = thread.toPostData(),
                        items = items,
                        indexMaps = indexMaps,
                        filterSnapshot = initialFilter,
                        seededQuotes = seededQuotes
                    )
                }
                if (gen != loadGeneration) return@launch
                while (true) {
                    val latestFilter = currentFilterSnapshot(thread.userHash)
                    if (prepared.filterSnapshot.matches(latestFilter)) break
                    prepared = withContext(Dispatchers.Default) {
                        val items = buildDisplayItemsList(
                            posts = prepared.posts,
                            poUserHash = latestFilter.poUserHash,
                            blockedUsers = latestFilter.blockedUsers,
                            keywordMatcher = latestFilter.keywordMatcher,
                            showImagesOnly = latestFilter.showImagesOnly,
                            searchQuery = latestFilter.searchQuery,
                            displayCache = displayCache,
                            quoteIdExtractor = ::extractQuoteIdsFromContent
                        )
                        val indexMaps = buildDisplayIndexMaps(items, prepared.nextReplyPages)
                        prepared.copy(
                            items = items,
                            indexMaps = indexMaps,
                            filterSnapshot = latestFilter
                        )
                    }
                    if (gen != loadGeneration) return@launch
                }
                rawPosts = prepared.posts
                replyPages = prepared.nextReplyPages
                replyIndexById = prepared.indexMaps.replyIndexById
                replyPageLocalIndexById = prepared.indexMaps.replyPageLocalIndexById
                firstDisplayIndexByPage = prepared.indexMaps.firstDisplayIndexByPage
                lastDisplayFilter = prepared.filterSnapshot
                val total = ((thread.replyCount ?: 0) + PAGE_SIZE - 1) / PAGE_SIZE
                isLastPage = thread.replies.isNullOrEmpty() || loadedEnd >= total.coerceAtLeast(1)
                currentPage = if (isLastPage) loadedEnd else loadedEnd + 1
                if (prepared.seededQuotes.isNotEmpty()) publishQuoteSlotsOnMain(prepared.seededQuotes)
                _listState.update {
                    it.copy(thread = thread, mainPostData = prepared.mainPostData, displayItems = prepared.items,
                        currentPage = loadedEnd, isLastPage = isLastPage, errorMessage = null, nextPageError = null,
                        previousPageError = null)
                }
                fetchQuotesForReplies(prepared.posts.takeLast(14))
                onResult(if (tailOnly && !prepared.hasNewReplies) "已是最新内容" else "已刷新，阅读位置已保留")
            } catch (e: CancellationException) {
                if (tailOnly) onResult("")
                throw e
            } catch (e: Exception) {
                if (gen == loadGeneration) onResult("刷新失败：${e.localizedMessage ?: "请重试"}")
            } finally {
                if (gen == loadGeneration) _listState.update { it.copy(isLoading = false) }
            }
        }.also { pagingRequests.attach(gen, it) }
    }

    /**
     * @param mode REPLACE: cache-then-network replace; APPEND: infinite scroll down;
     *             PREPEND: load earlier page when user scrolls up after a mid-thread jump.
     */
    private fun loadPage(
        page: Int,
        mode: LoadMode,
        fromFilterSkip: Boolean = false,
        modeSwitch: PoModeSwitch? = null,
        landing: LocatedFloor? = null
    ) {
        val poOnly = modeSwitch?.poOnly ?: _listState.value.showPoOnly
        if (mode == LoadMode.REPLACE) previousPrefetch.clear()
        val preparedPrevious = if (mode == LoadMode.PREPEND) {
            previousPrefetch.take(page to _listState.value.showPoOnly)
        } else null
        if (!fromFilterSkip) {
            filteredSkips = 0
            _listState.update { it.copy(filterHint = null) }
        }
        val gen = pagingRequests.begin()
        val openingLatest = mode == LoadMode.REPLACE && pendingJumpToLatest
        quoteFetchJob?.cancel()
        _listState.update { it.copy(isLoading = true, isReplacing = mode == LoadMode.REPLACE,
            pagingDirection = when (mode) { LoadMode.PREPEND -> -1; LoadMode.APPEND -> 1; else -> 0 },
            nextPageError = null, previousPageError = null) }

        viewModelScope.launch {
            fun pageFlow(page: Int) = if (poOnly) {
                threadRepository.getPoDetail(threadId, page)
            } else {
                threadRepository.getThreadDetail(threadId, page, preferOffline = fromOfflineList)
            }

            // Avoid re-fetching quotes for the same page when SWR emits cache then network
            var quotesScheduled = false
            var sawSuccess = false
            var lastRawCount = 0
            var lastAddedVisible = 0
            var lastIsLast = true

            kotlinx.coroutines.flow.flow {
                if (landing != null) {
                    emit(page to XdResponse.Success(landing.thread))
                    return@flow
                }
                if (openingLatest) {
                    emit(resolveLatestRepliesPage(threadId, ::pageFlow))
                    return@flow
                }
                val prepared = try {
                    preparedPrevious?.await()
                } finally {
                    // Once handed to foreground paging, its cancellation owns this request too.
                    if (preparedPrevious?.isCompleted == false) preparedPrevious.cancel()
                }
                if (prepared is XdResponse.Success && prepared.data.idStr == threadId) {
                    emit(page to prepared)
                } else if (mode == LoadMode.REPLACE && stickyResumeIndex == null) {
                    emitAll(pageFlow(page).map { page to it })
                } else {
                    // Resume publishes its complete reading window once. A second
                    // cache/network replacement can resize rows around the saved anchor.
                    emit(page to pageFlow(page).last())
                }
            }.collect { (loadedPage, response) ->
                // A newer loadPage/jumpToPage has started — drop this emission
                if (gen != loadGeneration) return@collect

                when (response) {
                    is XdResponse.Success -> {
                        val threadData = response.data
                        if (threadData.idStr != threadId) {
                            android.util.Log.e("ThreadPaging", "Rejected thread ${threadData.idStr}; expected $threadId on page $loadedPage")
                            if (modeSwitch != null) modeSwitch.onError("返回的串内容不匹配，请重试")
                            else _listState.update { it.copy(isLoading = false, errorMessage = "返回的串内容不匹配，请重试") }
                            return@collect
                        }
                        val replyCount = threadData.replyCount ?: 0
                        val totalPagesVal =
                            if (replyCount <= 0) 1 else (replyCount + PAGE_SIZE - 1) / PAGE_SIZE
                        // Build a reading window before publishing a jump/resume. The
                        // preceding page supplies upward scroll space even on a one-row
                        // last page; the next page supplies space below the saved anchor.
                        val window = sortedMapOf(loadedPage to threadData)
                        // A book screen has its own fixed viewport. Loading neighbours for
                        // list scroll space would change its numbering on every reopen.
                        val readerNeedsContext = _listState.value.readerStart == null ||
                            (resumePostId != null && resumePostId != threadId &&
                                threadData.replies.orEmpty().none { it.idStr == resumePostId })
                        if (openingLatest || (mode == LoadMode.REPLACE && stickyResumeIndex != null && readerNeedsContext)) {
                            coroutineScope {
                                listOf(loadedPage - 1, loadedPage + 1)
                                    .filter { it in 1..totalPagesVal }
                                    .map { neighbor -> async {
                                        if (landing != null) return@async neighbor to floorLocator.cached(threadId, neighbor)
                                        val result = if (poOnly) {
                                            jumpPageContext(threadRepository.getPoDetail(threadId, neighbor))
                                        } else {
                                            jumpPageContext(threadRepository.getThreadDetail(threadId, neighbor, preferOffline = fromOfflineList))
                                        }
                                        neighbor to (result as? XdResponse.Success)?.data
                                    } }.awaitAll().forEach { (neighbor, data) ->
                                        // Empty cached neighbours provide no scroll context and
                                        // must not make a fresh target look like the last page.
                                        if (data?.isUsefulJumpContext(threadId) == true) {
                                            window[neighbor] = data
                                        }
                                    }
                            }
                        }
                        if (gen != loadGeneration) return@collect
                        val prevPosts = rawPosts
                        val prevDisplayItems = _listState.value.displayItems
                        val prevDisplaySize = prevDisplayItems.size
                        val prevFilter = lastDisplayFilter
                        val prevReplyPages = if (mode == LoadMode.REPLACE) emptyMap() else replyPages
                        val initialFilter = currentFilterSnapshot(threadData.userHash, poOnly = poOnly)
                        val shouldSeedResume = mode == LoadMode.REPLACE &&
                            stickyResumeIndex != null &&
                            !resumeScrollSeeded
                        val localResumePostId = resumePostId
                        val localStickyResumeIndex = stickyResumeIndex ?: 0
                        val quoteAutoDisplayEnabled = settingsRepository.settings.value.quoteAutoDisplayEnabled
                        val existingQuoteIds = HashSet<String>(quoteReplies.keys)
                        val loadMode = mode.toThreadLoadMode()

                        var prepared = withContext(Dispatchers.Default) {
                            val windowStart = window.firstKey()
                            val windowEnd = window.lastKey()
                            val newPosts = window.values.flatMap { it.replies.orEmpty() }
                                .distinctBy { it.id }.sortedBy { it.id }
                            val isLast = window.getValue(windowEnd).replies.isNullOrEmpty() || windowEnd >= totalPagesVal
                            val combinedPosts = mergePosts(loadMode, prevPosts, newPosts)
                            val nextReplyPages = HashMap<String, Int>(prevReplyPages.size + newPosts.size)
                            nextReplyPages.putAll(prevReplyPages)
                            window.forEach { (number, data) ->
                                data.replies.orEmpty().forEach { nextReplyPages[it.idStr] = number }
                            }
                            val mainPostData = threadData.toPostData()
                            val displayItems = buildDisplayItemsIncremental(
                                mode = loadMode,
                                previousPosts = prevPosts,
                                previousDisplayItems = prevDisplayItems,
                                previousFilter = prevFilter,
                                combinedPosts = combinedPosts,
                                newPosts = newPosts,
                                currentFilter = initialFilter,
                                displayCache = displayCache,
                                quoteIdExtractor = ::extractQuoteIdsFromContent
                            )
                            val indexMaps = buildDisplayIndexMaps(displayItems, nextReplyPages)
                            val seedPending = computeSeedPendingIndex(
                                openingLatest = openingLatest,
                                shouldSeedResume = shouldSeedResume,
                                resumePostId = localResumePostId,
                                threadId = threadId,
                                targetReplies = threadData.replies.orEmpty(),
                                displayItems = displayItems,
                                replyIndexById = indexMaps.replyIndexById,
                                stickyResumeIndex = localStickyResumeIndex,
                                loadedPage = loadedPage
                            )
                            val seededQuotes = prepareLocalQuotes(
                                replies = newPosts,
                                allPosts = combinedPosts,
                                mainThread = threadData,
                                alreadyResolvedIds = existingQuoteIds
                            )
                            HtmlPrewarmBridge.prewarmThreadWindow(
                                mainContent = mainPostData.content,
                                items = displayItems,
                                anchorIndex = when (mode) {
                                    LoadMode.REPLACE -> seedPending ?: 0
                                    LoadMode.PREPEND -> 0
                                    LoadMode.APPEND -> (displayItems.size - newPosts.size).coerceAtLeast(0)
                                },
                                windowSize = 10,
                                quoteAutoDisplayEnabled = quoteAutoDisplayEnabled
                            )
                            PreparedPageState(
                                windowStart = windowStart,
                                windowEnd = windowEnd,
                                isLast = isLast,
                                newPosts = newPosts,
                                combinedPosts = combinedPosts,
                                nextReplyPages = nextReplyPages,
                                mainPostData = mainPostData,
                                displayItems = displayItems,
                                indexMaps = indexMaps,
                                filterSnapshot = initialFilter,
                                seedPending = seedPending,
                                seededQuotes = seededQuotes
                            )
                        }
                        if (gen != loadGeneration) return@collect

                        while (true) {
                            val latestFilter = currentFilterSnapshot(threadData.userHash, poOnly = poOnly)
                            if (prepared.filterSnapshot.matches(latestFilter)) break
                            prepared = withContext(Dispatchers.Default) {
                                val displayItems = buildDisplayItemsList(
                                    posts = prepared.combinedPosts,
                                    poUserHash = latestFilter.poUserHash,
                                    blockedUsers = latestFilter.blockedUsers,
                                    keywordMatcher = latestFilter.keywordMatcher,
                                    showImagesOnly = latestFilter.showImagesOnly,
                                    searchQuery = latestFilter.searchQuery,
                                    displayCache = displayCache,
                                    quoteIdExtractor = ::extractQuoteIdsFromContent
                                )
                                val indexMaps = buildDisplayIndexMaps(displayItems, prepared.nextReplyPages)
                                val seedPending = computeSeedPendingIndex(
                                    openingLatest = openingLatest,
                                    shouldSeedResume = shouldSeedResume,
                                    resumePostId = localResumePostId,
                                    threadId = threadId,
                                    targetReplies = threadData.replies.orEmpty(),
                                    displayItems = displayItems,
                                    replyIndexById = indexMaps.replyIndexById,
                                    stickyResumeIndex = localStickyResumeIndex,
                                    loadedPage = loadedPage
                                )
                                HtmlPrewarmBridge.prewarmThreadWindow(
                                    mainContent = prepared.mainPostData.content,
                                    items = displayItems,
                                    anchorIndex = when (mode) {
                                        LoadMode.REPLACE -> seedPending ?: 0
                                        LoadMode.PREPEND -> 0
                                        LoadMode.APPEND -> (displayItems.size - prepared.newPosts.size).coerceAtLeast(0)
                                    },
                                    windowSize = 10,
                                    quoteAutoDisplayEnabled = quoteAutoDisplayEnabled
                                )
                                prepared.copy(
                                    displayItems = displayItems,
                                    indexMaps = indexMaps,
                                    filterSnapshot = latestFilter,
                                    seedPending = seedPending
                                )
                            }
                            if (gen != loadGeneration) return@collect
                        }

                        val windowStart = prepared.windowStart
                        val windowEnd = prepared.windowEnd
                        val isLast = prepared.isLast
                        val newPosts = prepared.newPosts
                        val mainPostData = prepared.mainPostData
                        val displayItems = prepared.displayItems
                        val seedPending = prepared.seedPending
                        if (shouldSeedResume) resumeScrollSeeded = true
                        rawPosts = prepared.combinedPosts
                        replyPages = prepared.nextReplyPages
                        replyIndexById = prepared.indexMaps.replyIndexById
                        replyPageLocalIndexById = prepared.indexMaps.replyPageLocalIndexById
                        firstDisplayIndexByPage = prepared.indexMaps.firstDisplayIndexByPage
                        lastDisplayFilter = prepared.filterSnapshot

                        if (mode == LoadMode.PREPEND) {
                            // Prevent instantly chaining all earlier pages while stuck at top
                            suppressPreviousLoad = true
                        }

                        // Capture the live viewport at publication, not when the request started.
                        // Explicit restoration also cancels accumulated edge fling displacement.
                        // Stable floor keys keep the live viewport during prepend.
                        // Publishing a scroll request here cancels each new drag/fling.
                        val prependAnchor: Pair<Int, Int>? = null
                        if (prepared.seededQuotes.isNotEmpty()) {
                            publishQuoteSlotsOnMain(prepared.seededQuotes)
                        }
                        if (openingLatest) pendingJumpToLatest = false
                        if (modeSwitch != null) suppressPreviousLoad = false
                        _listState.update { state ->
                            state.copy(
                                thread = threadData,
                                showPoOnly = poOnly,
                                mainPostData = mainPostData,
                                displayItems = displayItems,
                                // Cache is an interim result. Keep the request busy until
                                // its network emission completes, or a new page can discard it.
                                isLoading = true,
                                // Only bump contentRevision on a REPLACE load that needs a freshly seeded
                                // LazyListState (saved-anchor resume or replacing an already-loaded page);
                                // initial top-of-thread load already has a fresh (0, 0) LazyListState, and
                                // SWR network re-emission must keep the live scroll anchor.
                                contentRevision = state.contentRevision + if (
                                    mode == LoadMode.REPLACE && !sawSuccess &&
                                        (seedPending != null || state.thread != null)
                                ) 1 else 0,
                                errorMessage = null,
                                nextPageError = null,
                                previousPageError = null,
                                // PREPEND must not clobber bottom "last page" flag
                                isLastPage = when (mode) {
                                    LoadMode.PREPEND -> state.isLastPage
                                    else -> isLast
                                },
                                currentPage = when (mode) {
                                    LoadMode.PREPEND -> state.currentPage
                                    else -> windowEnd
                                },
                                startPage = when (mode) {
                                    LoadMode.PREPEND -> loadedPage
                                    LoadMode.REPLACE -> windowStart
                                    LoadMode.APPEND -> state.startPage
                                },
                                pendingScrollIndex = prependAnchor?.first ?: seedPending ?: state.pendingScrollIndex,
                                pendingScrollOffset = prependAnchor?.second ?: if (seedPending != null) resumeOffset else state.pendingScrollOffset
                            )
                        }
                        // 续读直接进第 N 页时 repo 的 page<=1 历史写入会跳过，这里补记
                        //（saveToHistory 自带去重/节流）
                        if (mode == LoadMode.REPLACE && !_listState.value.visitingFloor) {
                            if (!poOnly) firstReadingPage = loadedPage
                            viewModelScope.launch {
                                runCatching { historyRepository.saveToHistory(threadData) }
                            }
                        }

                        // Loading a page does not mean the user has read the entire thread.
                        val subscribed = _chromeState.value.let { it.isSubscribed || it.isCloudSubscribed }
                        if (subscribed && !poOnly && !_listState.value.visitingFloor && mode != LoadMode.PREPEND) {
                            viewModelScope.launch(Dispatchers.IO) {
                                suspendRunCatching { updatesRepository.observePage(threadData, loadedPage) }
                            }
                        }

                        // Defer quote network until after first paint; local seeds are free.
                        viewModelScope.launch {
                            if (stickyResumeIndex != null) {
                                delay(280)
                            } else {
                                delay(120)
                            }
                            if (gen != loadGeneration) return@launch
                            if (newPosts.isEmpty() || quotesScheduled) return@launch
                            quotesScheduled = true
                            // Only resolve quotes around the restored reading anchor over the network
                            fetchQuotesForReplies(
                                selectQuotePrefetchWindow(
                                    posts = newPosts,
                                    anchorIndex = seedPending ?: 0,
                                    limit = 14
                                )
                            )
                        }

                        // Advance bottom cursor only for replace/append, not prepend
                        if (mode != LoadMode.PREPEND) {
                            lastRawCount = newPosts.size
                            lastAddedVisible = maxOf(lastAddedVisible, when (mode) {
                                LoadMode.REPLACE -> displayItems.size
                                LoadMode.APPEND -> (displayItems.size - prevDisplaySize).coerceAtLeast(0)
                                LoadMode.PREPEND -> 1
                            })
                            lastIsLast = isLast
                            sawSuccess = true
                            if (newPosts.isNotEmpty() && !isLast) {
                                currentPage = windowEnd + 1
                                isLastPage = false
                            } else {
                                currentPage = windowEnd
                                isLastPage = true
                                _listState.update { it.copy(isLastPage = true) }
                            }
                        }
                    }
                    is XdResponse.Error -> {
                        if (gen != loadGeneration) return@collect
                        if (modeSwitch != null) {
                            modeSwitch.onError(response.message)
                            return@collect
                        }
                        _listState.update {
                            it.copy(
                                isLoading = true,
                                errorMessage = if (rawPosts.isEmpty()) response.message else null,
                                nextPageError = if (mode == LoadMode.APPEND) response.message else null,
                                previousPageError = if (mode == LoadMode.PREPEND) response.message else null,
                                currentPage = if (mode == LoadMode.PREPEND) {
                                    it.currentPage
                                } else {
                                    loadedPage
                                }
                            )
                        }
                    }
                }
            }
            if (gen != loadGeneration) return@launch
            // Release pagination only after every cache/network result has been applied.
            if (modeSwitch != null && !sawSuccess) stickyResumeIndex = null
            _listState.update { it.copy(isLoading = false, isReplacing = false, pagingDirection = 0) }
            if (_listState.value.thread != null && _listState.value.previousPageError == null) preparePreviousPage()
            if (mode == LoadMode.REPLACE && sawSuccess && lastAddedVisible > 0 &&
                _listState.value.readerStart == null &&
                _listState.value.pendingScrollIndex == null &&
                _listState.value.startPage > 1) {
                loadPreviousPage()
                return@launch
            }
            if (mode == LoadMode.PREPEND) return@launch
            val blockedPage = sawSuccess && lastRawCount > 0 && lastAddedVisible <= 0
            val canChain = blockedPage && !lastIsLast && filteredSkips < MAX_FILTERED_SKIPS
            if (canChain) {
                filteredSkips++
                loadPage(page = currentPage, mode = LoadMode.APPEND, fromFilterSkip = true)
            } else if (blockedPage) {
                val msg = if (filteredSkips >= MAX_FILTERED_SKIPS) {
                    "连续多页回复都被屏蔽规则挡住了"
                } else {
                    "这些回复都被屏蔽规则挡住了"
                }
                _listState.update { it.copy(filterHint = msg) }
            } else if (lastAddedVisible > 0) {
                filteredSkips = 0
                _listState.update { it.copy(filterHint = null) }
            }
        }.also { pagingRequests.attach(gen, it) }
    }

    private fun scheduleRebuildDisplayItems(debounceMs: Long = 0L) {
        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            // 捕获当前加载代际：rebuild 计算期间若有新一轮 loadPage 启动，
            // 丢弃本次结果——新加载会带最新过滤重建，晚到的旧结果会把它覆盖
            val gen = loadGeneration
            val thread = _listState.value.thread
            val posts = rawPosts
            if (thread == null && posts.isEmpty()) return@launch
            val state = _listState.value
            val filter = currentFilterSnapshot(thread?.userHash, state)
            val pagesSnapshot = replyPages
            val (items, indexMaps) = withContext(Dispatchers.Default) {
                val built = buildDisplayItemsList(
                    posts = posts,
                    poUserHash = filter.poUserHash,
                    blockedUsers = filter.blockedUsers,
                    keywordMatcher = filter.keywordMatcher,
                    showImagesOnly = filter.showImagesOnly,
                    searchQuery = filter.searchQuery,
                    displayCache = displayCache,
                    quoteIdExtractor = ::extractQuoteIdsFromContent
                )
                built to buildDisplayIndexMaps(built, pagesSnapshot)
            }
            if (gen != loadGeneration || rawPosts !== posts) return@launch
            replyIndexById = indexMaps.replyIndexById
            replyPageLocalIndexById = indexMaps.replyPageLocalIndexById
            firstDisplayIndexByPage = indexMaps.firstDisplayIndexByPage
            lastDisplayFilter = filter
            _listState.update { it.copy(displayItems = items) }
        }
    }

    private fun computeSeedPendingIndex(
        openingLatest: Boolean,
        shouldSeedResume: Boolean,
        resumePostId: String?,
        threadId: String,
        targetReplies: List<Reply>,
        displayItems: List<ReplyDisplayItem>,
        replyIndexById: Map<String, Int>,
        stickyResumeIndex: Int,
        loadedPage: Int
    ): Int? {
        if (openingLatest) return displayItems.size
        if (!shouldSeedResume) return null
        val targetIds = ArrayList<String>(targetReplies.size)
        for (reply in targetReplies) {
            if (reply.idStr in replyIndexById) targetIds.add(reply.idStr)
        }
        val windowIds = ArrayList<String>(displayItems.size)
        for (item in displayItems) {
            windowIds.add(item.idStr)
        }
        return resolveWindowReadingIndex(
            postId = resumePostId,
            threadId = threadId,
            targetPageIds = targetIds,
            windowIds = windowIds,
            localIndex = stickyResumeIndex,
            targetPage = loadedPage
        )
    }

    private fun extractQuoteIdsFromContent(content: String): List<String> {
        if (content.isEmpty()) return emptyList()
        quoteIdExtractCache.get(content)?.let { return it }
        val result = com.mioo.dao.ui.components.ContentBlockSplitter.quoteIds(content)
        quoteIdExtractCache.put(content, result)
        return result
    }

    private fun Reply.toInlineQuotePostData(poUserHash: String?): PostData {
        val base = toPostData(isPo = userHash == poUserHash)
        return base.copy(resto = referenceThreadId(threadId, inCurrentThread = false))
    }

    private fun publishQuoteSlotsOnMain(entries: Map<String, Pair<Reply, PostData>>) {
        for ((id, pair) in entries) {
            quoteReplies[id] = pair.first
            synchronized(quoteSlotLock) {
                quotePostSlots.getOrPut(id) { mutableStateOf(null) }
            }.value = pair.second
        }
    }

    private fun publishQuoteSlotOnMain(id: String, reply: Reply, postData: PostData) {
        quoteReplies[id] = reply
        synchronized(quoteSlotLock) {
            quotePostSlots.getOrPut(id) { mutableStateOf(null) }
        }.value = postData
    }

    private fun prepareLocalQuotes(
        replies: List<Reply>,
        allPosts: List<Reply>,
        mainThread: Thread,
        alreadyResolvedIds: Set<String>
    ): Map<String, Pair<Reply, PostData>> {
        if (replies.isEmpty()) return emptyMap()
        // Merged pages are sorted by numeric ID. A handful of quotes needs no full index.
        val poUserHash = mainThread.userHash
        val threadIdLong = threadId.toLongOrNull()
        val result = HashMap<String, Pair<Reply, PostData>>()
        for (reply in replies) {
            val ids = extractQuoteIdsFromContent(reply.content)
            for (id in ids) {
                if (id in alreadyResolvedIds || id in result) continue
                val local = allPosts.findQuoteReply(id)
                if (local != null) {
                    val adjusted = local.copy(resto = threadIdLong)
                    result[id] = adjusted to adjusted.toInlineQuotePostData(poUserHash)
                    continue
                }
                if (mainThread.idStr == id) {
                    val placeholder = mainThread.toReplyPlaceholder()
                    result[id] = placeholder to placeholder.toInlineQuotePostData(poUserHash)
                    continue
                }
                val cached = threadRepository.getCachedRefPost(id)
                if (cached != null) {
                    result[id] = cached to cached.toInlineQuotePostData(poUserHash)
                }
            }
        }
        return result
    }

    private fun fetchQuotesForReplies(replies: List<Reply>) {
        quoteFetchJob?.cancel()
        val generation = loadGeneration
        quoteFetchJob = viewModelScope.launch(Dispatchers.Default) {
            val quoteIds = LinkedHashSet<String>()
            for (reply in replies) {
                quoteIds.addAll(extractQuoteIdsFromContent(reply.content))
            }
            if (quoteIds.isEmpty()) return@launch

            val missingIds = quoteIds.filter { !quoteReplies.containsKey(it) }
            if (missingIds.isEmpty()) return@launch

            val posts = rawPosts
            val mainThread = _listState.value.thread
            val poUserHash = mainThread?.userHash
            val localBatch = HashMap<String, Pair<Reply, PostData>>()
            val networkIds = ArrayList<String>()

            for (id in missingIds) {
                val localReply = posts.findQuoteReply(id)
                if (localReply != null) {
                    val adjusted = localReply.copy(resto = threadId.toLongOrNull())
                    localBatch[id] = adjusted to adjusted.toInlineQuotePostData(poUserHash)
                    continue
                }
                if (mainThread != null && mainThread.idStr == id) {
                    val placeholder = mainThread.toReplyPlaceholder()
                    localBatch[id] = placeholder to placeholder.toInlineQuotePostData(poUserHash)
                    continue
                }
                networkIds.add(id)
            }

            if (localBatch.isNotEmpty()) {
                withContext(Dispatchers.Main.immediate) {
                    if (generation == loadGeneration) publishQuoteSlotsOnMain(localBatch)
                }
            }

            if (networkIds.isEmpty()) return@launch

            // Cap concurrent + total network quote fetches (rest resolve on demand via popup)
            val toFetch = networkIds.take(MAX_NETWORK_QUOTES_PER_PAGE)
            val semaphore = Semaphore(MAX_PARALLEL_QUOTE_FETCHES)
            coroutineScope {
                toFetch.map { id ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            // 失败不缓存：错误占位符一旦入 cache，引用卡会一直显示
                            // 错误文案且弹窗不再走网络重试（重进串才能恢复）
                            val reply = resolveQuoteFromNetwork(id)
                            if (reply != null) {
                                val postData = reply.toInlineQuotePostData(poUserHash)
                                withContext(Dispatchers.Main.immediate) {
                                    if (generation == loadGeneration && !quoteReplies.containsKey(id)) {
                                        publishQuoteSlotOnMain(id, reply, postData)
                                    }
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    /** Network resolve; null on failure so callers do not cache an error placeholder. */
    private suspend fun resolveQuoteFromNetwork(id: String): Reply? {
        var result: Reply? = null
        threadRepository.getRefPost(id).collect { response ->
            result = when (response) {
                is XdResponse.Success -> response.data
                is XdResponse.Error -> null
            }
        }
        return result
    }

    private fun quoteErrorText(message: String?): String {
        val text = message?.trim().orEmpty()
        if (text.isEmpty()) return "该引用不存在或已被删除"
        if (text.contains("Expected BEGIN_") || text.contains("JsonDataException")) {
            return "该引用不存在或已被删除"
        }
        return text.take(80)
    }

    private fun missingQuotePlaceholder(id: String, message: String?): Reply = Reply(
        id = id.toLongOrNull() ?: 0L,
        fid = null,
        now = "",
        userHash = "",
        name = null,
        email = null,
        title = null,
        content = quoteErrorText(message),
        img = null,
        ext = null,
        sage = 0,
        admin = 0,
        hide = 0,
        replyCount = 0,
        resto = null
    )

    private data class PoModeSwitch(val poOnly: Boolean, val onError: (String) -> Unit)

    fun togglePoOnly(onError: (String) -> Unit) {
        val state = _listState.value
        if (state.thread == null || state.isReplacing || state.pendingScrollIndex != null) return
        val poOnly = !state.showPoOnly
        val progress = readingPositions.forMode(poOnly)
        val reader = readerPositions.forMode(poOnly).takeIf { state.readerStart != null }
        // Publish the new mode with its rows. A failed switch leaves the old cursor and rows intact.
        resumePostId = reader?.postId ?: progress?.anchorPostId
        resumeOffset = if (reader != null) 0 else progress?.scrollOffset ?: 0
        stickyResumeIndex = if (reader != null) 0 else progress?.firstVisibleIndex ?: 0
        resumeScrollSeeded = false
        loadPage(reader?.page ?: progress?.page ?: 1, LoadMode.REPLACE, modeSwitch = PoModeSwitch(poOnly, onError))
    }

    fun toggleShowImagesOnly() {
        _listState.update { it.copy(showImagesOnly = !it.showImagesOnly) }
        scheduleRebuildDisplayItems()
    }

    /**
     * Apply in-thread filter. Prefer calling from UI after local TextField debounce so
     * keystrokes do not rewrite [listUiState] and recompose the LazyColumn parent.
     */
    fun updateSearchQuery(query: String) {
        if (_listState.value.searchQuery == query) return
        _listState.update { it.copy(searchQuery = query) }
        scheduleRebuildDisplayItems(debounceMs = 0L)
    }

    fun toggleBookmark(folderUuid: String? = null, onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            if (folderUuid == null) {
                val isCurrentlySubscribed = _chromeState.value.isSubscribed
                if (isCurrentlySubscribed) {
                    bookmarkRepository.removeBookmark(threadId)
                } else {
                    val thread = _listState.value.thread ?: return@launch
                    bookmarkRepository.addBookmark(thread)
                }
                return@launch
            }
            if (!pendingBookmarkFolders.add(folderUuid)) return@launch
            try {
                val alreadyInFolder = folderUuid in _chromeState.value.cloudFolderUuids
                val folderName = _chromeState.value.feedFolders
                    .firstOrNull { it.uuid == folderUuid }
                    ?.name
                    ?.ifBlank { "订阅" }
                    ?: "订阅"
                if (alreadyInFolder) {
                    cloudFeedRepository.delFeed(folderUuid, threadId).collect { response ->
                        when (response) {
                            is XdResponse.Success -> {
                                _chromeState.update { it.copy(failedRemovalFolders = it.failedRemovalFolders - folderUuid) }
                                onComplete?.invoke("已从「$folderName」移除")
                            }
                            is XdResponse.Error ->
                                onComplete?.invoke("移除失败: ${response.message.ifBlank { "网络错误" }}")
                        }
                    }
                } else {
                    val thread = _listState.value.thread ?: return@launch
                    cloudFeedRepository.addFeed(folderUuid, thread).collect { response ->
                        when (response) {
                            is XdResponse.Success -> {
                                _chromeState.update { it.copy(failedRemovalFolders = it.failedRemovalFolders - folderUuid) }
                                onComplete?.invoke("已加入「$folderName」")
                            }
                            is XdResponse.Error ->
                                onComplete?.invoke("保存失败: ${response.message.ifBlank { "网络错误" }}")
                        }
                    }
                }
            } finally {
                pendingBookmarkFolders.remove(folderUuid)
            }
        }
    }

    /** Remove this thread from every cloud feed it is cached under. */
    fun removeCloudSubscription(onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val retry = _chromeState.value.failedRemovalFolders.takeIf { it.isNotEmpty() }
            cloudFeedRepository.removeCloudSubscriptions(threadId, retry).collect { response ->
                when (response) {
                    is XdResponse.Success -> {
                        _chromeState.update { it.copy(failedRemovalFolders = response.data.failed) }
                        onComplete?.invoke(response.data.message())
                    }
                    is XdResponse.Error -> onComplete?.invoke("移除失败: ${response.message}")
                }
            }
        }
    }

    fun setDefaultFeedFolder(uuid: String?) {
        settingsRepository.updateDefaultFeedFolder(uuid)
    }

    fun saveToFolder(folderUuid: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            val thread = _listState.value.thread ?: return@launch
            cloudFeedRepository.addFeed(folderUuid, thread).collect {
                onComplete()
            }
        }
    }

    fun removeBookmarkFromFolder(folderUuid: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            cloudFeedRepository.delFeed(folderUuid, threadId).collect {
                onComplete()
            }
        }
    }

    fun updateReplyText(text: String) {
        if (_composerState.value.loadingDraft) return
        beginReplyEditing()
        _composerState.update { state ->
            val quoted = state.quotedPostNo
            // If the user deleted >>No.xxx from the box, drop the "正在引用" chip
            val stillHasQuote = quoted != null && (
                text.contains(">>No.$quoted") ||
                    text.contains(">>$quoted")
                )
            state.copy(
                replyText = text,
                quotedPostNo = if (stillHasQuote) quoted else null
            )
        }
        scheduleDraftSave()
    }

    fun beginReplyEditing() {
        if (editingReply) return
        editingReply = true
        if (!_composerState.value.loadingDraft) restorePendingReply()
    }

    private fun restorePendingReply() {
        val draft = pendingReplyDraft ?: return
        pendingReplyDraft = null
        replyDraftId = draft.id
        savedReplyFields = PostDraftContent.from(draft)
        _composerState.update {
            it.copy(replyText = draft.content, title = draft.title.orEmpty(), name = draft.name.orEmpty(),
                quotedPostNo = Regex("^>>No[.](\\d+)").find(draft.content)?.groupValues?.get(1))
        }
    }

    fun updateReplyIdentity(title: String, name: String) {
        if (_composerState.value.loadingDraft) return
        beginReplyEditing()
        _composerState.update { it.copy(title = title, name = name) }
        scheduleDraftSave()
    }

    fun flushReplyDraft() = scheduleDraftSave(immediate = true)

    private fun scheduleDraftSave(immediate: Boolean = false) {
        val state = _composerState.value
        if (!editingReply || state.loadingDraft || !draftReadSucceeded ||
            !settingsRepository.settings.value.draftBoxEnabled) return
        val fields = PostDraftContent(state.title, state.name, state.replyText)
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (!immediate) delay(DRAFT_DEBOUNCE_MS)
            // Navigation may clear the ViewModel before Room completes the write.
            withContext(NonCancellable) {
                draftWriteMutex.withLock {
                    if (fields == savedReplyFields) return@withLock
                    try {
                        val savedId = draftStorage.saveReplyDraft(
                            threadId, _listState.value.thread?.title, fields.content,
                            fields.title.ifBlank { null }, fields.name.ifBlank { null }, replyDraftId
                        )
                        // An entry removed from the draft box must not overwrite another draft.
                        if (savedId == null && fields.hasContent) return@withLock
                        replyDraftId = savedId
                        savedReplyFields = fields
                    } catch (e: Exception) {
                        android.util.Log.w("ReplyDraft", "Could not save reply draft", e)
                    }
                }
            }
        }
    }

    fun setQuotedPost(postNo: String?) {
        if (_composerState.value.isReplying) return
        if (_composerState.value.loadingDraft) {
            viewModelScope.launch {
                draftLoadJob.join()
                setQuotedPost(postNo)
            }
            return
        }
        beginReplyEditing()
        _composerState.update { state ->
            val quotePrefix = if (postNo != null) ">>No.$postNo\n" else ""
            val newReplyText = if (postNo != null) {
                if (state.replyText.contains(quotePrefix)) {
                    state.replyText
                } else {
                    quotePrefix + state.replyText
                }
            } else {
                val currentQuote = state.quotedPostNo
                if (currentQuote != null) {
                    val currentQuotePrefix = ">>No.$currentQuote\n"
                    state.replyText
                        .replace(currentQuotePrefix, "")
                        .replace(">>No.$currentQuote", "")
                } else {
                    state.replyText
                }
            }

            state.copy(
                quotedPostNo = postNo,
                replyText = newReplyText
            )
        }
        scheduleDraftSave()
    }

    fun submitReply(imageFile: File? = null, cookieOverride: String? = null, onSuccess: () -> Unit = {}) {
        val currentComposer = _composerState.value
        if (currentComposer.loadingDraft) return
        val threadCookie = cookieOverride ?: _threadCookieIndex.value?.let { idx ->
            settingsRepository.settings.value.cookiesList.getOrNull(idx)
        }
        if (currentComposer.replyText.isBlank() && imageFile == null) return
        if (currentComposer.isReplying) return

        flushReplyDraft()
        _composerState.update { it.copy(isReplying = true, replyError = null) }
        viewModelScope.launch {
            try {
                threadRepository.doReplyThread(
                    parent = threadId,
                    title = currentComposer.title.ifBlank { null },
                    name = currentComposer.name.ifBlank { null },
                    email = null,
                    content = currentComposer.replyText,
                    imageFile = imageFile,
                    cookie = threadCookie
                ).collect { response ->
                    when (response) {
                        is XdResponse.Success -> {
                            if (response.data == "已提交") {
                                // 兜底判定（未确认成功）：保留输入与草稿，防止非常规错误页
                                // 被误判成功后把用户内容清空；刷新列表供用户自行核对
                                _composerState.update { it.copy(isReplying = false,
                                    replyError = "提交结果暂不确定，正文和图片已保留，请先查看是否已经发出") }
                            } else {
                                _composerState.update { ReplyComposerState() }
                                draftSaveJob?.cancel()
                                viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    withContext(NonCancellable) {
                                        draftWriteMutex.withLock {
                                            try {
                                                replyDraftId?.let { draftStorage.deleteDraft(it) }
                                            } catch (e: Exception) {
                                                android.util.Log.w("ReplyDraft", "Could not clear sent draft", e)
                                            }
                                            replyDraftId = null
                                            savedReplyFields = PostDraftContent("", "", "")
                                        }
                                    }
                                }
                                // 记录本串本次回复所用饼干（串级覆盖优先，其次全局选中），下次进串默认选中
                                val usedCookie = threadCookie
                                    ?: settingsRepository.settings.value.let { s ->
                                        s.cookiesList.getOrNull(s.selectedCookieIndex)
                                    }
                                if (usedCookie != null) {
                                    settingsRepository.saveThreadCookie(threadId, usedCookie)
                                }
                            }
                            if (response.data != "已提交") onSuccess()
                            loadThreadDetails()
                        }
                        is XdResponse.Error -> {
                            _composerState.update {
                                it.copy(isReplying = false, replyError = response.message)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _composerState.update {
                    it.copy(isReplying = false, replyError = e.localizedMessage ?: "回复失败")
                }
            }
        }
    }

    /**
     * 串内举报：把对被举报楼层的引用作为新串发到值班室（fid=18）。
     * 独立发串链路：不写历史、不存草稿、不碰 DraftPrefillBus / saveNewThreadDraft，
     * 避免污染正常发串的草稿链路。
     */
    fun submitReport(title: String, content: String, cookie: String?, onResult: (success: Boolean, errorMessage: String?) -> Unit) {
        viewModelScope.launch {
            threadRepository.doPostThread(
                fid = REPORT_BOARD_FID,
                title = title.ifBlank { "举报" },
                name = null,
                email = null,
                content = content,
                imageFile = null,
                cookie = cookie,
                recordHistory = false
            ).collect { response ->
                when (response) {
                    is XdResponse.Success -> onResult(true, null)
                    is XdResponse.Error -> onResult(false, response.message)
                }
            }
        }
    }

    // Retain one immutable reading window, even when following nested references.
    private data class FloorOrigin(
        val state: ThreadListUiState,
        val readerPositions: ReaderPositions,
        val posts: List<Reply>,
        val pages: Map<String, Int>,
        val filter: DisplayFilterSnapshot?,
        val cursor: Int,
        val index: Int,
        val offset: Int
    )

    private fun canDisplayFloor(hit: LocatedFloor): Boolean {
        if (hit.thread.idStr != threadId) return false
        val reply = if (hit.postId == threadId) null
            else hit.thread.realReplies().find { it.idStr == hit.postId } ?: return false
        val author = reply?.userHash ?: hit.thread.userHash
        val content = reply?.content ?: hit.thread.content
        return author !in blockedUsers && !keywordMatcher.containsMatch(content.lowercase(), textIsLowercase = true)
    }

    private fun publishFloorWindow(hit: LocatedFloor, temporary: Boolean) {
        rebuildJob?.cancel()
        stickyResumeIndex = 0
        resumePostId = hit.postId
        resumeOffset = 0
        resumeScrollSeeded = false
        suppressPreviousLoad = false
        pendingJumpToLatest = false
        isLastPage = false
        _listState.update {
            it.copy(showPoOnly = false, showImagesOnly = false, searchQuery = "", readerStart = null,
                visitingFloor = temporary, hasOrigin = origin != null, highlightPostId = hit.postId,
                pendingScrollIndex = null, isLastPage = false, errorMessage = null)
        }
        loadPage(hit.page, LoadMode.REPLACE, landing = hit)
    }

    fun openOriginalInstead() {
        openingFloor = null
        loadThreadDetails()
    }

    fun cancelFloorLookup() {
        locateJob?.cancel()
        locateJob = null
        _refPopupState.update { it.copy(locating = false, locationError = null) }
    }

    fun needsUnfilteredLookup(post: PostData): Boolean {
        val state = _listState.value
        return post.resto == threadId && (state.showPoOnly || state.showImagesOnly || state.searchQuery.isNotBlank()) &&
            post.id !in replyIndexById && !(post.id == threadId && state.startPage == 1)
    }

    fun locateReference(post: PostData, anchorKey: Any?, offset: Int, onLocated: (Boolean) -> Unit) {
        val id = post.id.toLongOrNull() ?: return
        if (post.resto != threadId || id <= 0L || id == 9999999L || _refPopupState.value.refPostId != post.id) return
        fun indexOf(key: String): Int? = when {
            (key == threadId || key == "main_$threadId") && _listState.value.startPage == 1 -> 0
            else -> replyIndexById[key]?.plus(1)
        }
        cancelFloorLookup()
        locateJob = viewModelScope.launch {
            _refPopupState.update { it.copy(locating = true) }
            val initial = _listState.value
            val localIndex = indexOf(post.id)
            val hit = if (localIndex != null) null else suspendRunCatching {
                floorLocator.locate(
                    FloorDestination(threadId, id, offline = fromOfflineList),
                    if (initial.showPoOnly) null else totalPages
                )
            }.getOrNull()
            if (_refPopupState.value.refPostId != post.id) return@launch
            val state = _listState.value
            val message = when {
                state.isReplacing || state.thread == null -> "正在切换页面，请稍后重试"
                localIndex != null -> null
                hit == null -> if (fromOfflineList) "离线缓存里没有这一楼" else "暂时找不到这一楼，可能已删除或超出查找范围"
                !canDisplayFloor(hit) -> "该楼层已被屏蔽"
                else -> null
            }
            if (message != null) {
                _refPopupState.update { it.copy(locating = false, locationError = message) }
                return@launch
            }
            if (origin == null) {
                origin = FloorOrigin(state, readerPositions, rawPosts, replyPages, lastDisplayFilter, currentPage,
                    indexOf(anchorKey.toString()) ?: 0, offset.coerceAtLeast(0))
                // A reader opened in the temporary window must not replace the departure character offset.
                readerPositions = ReaderPositions()
            }
            locateJob = null
            dismissRefPopup()
            onLocated(localIndex == null)
            if (localIndex != null) {
                _listState.update {
                    it.copy(visitingFloor = true, hasOrigin = true, highlightPostId = post.id, readerStart = null,
                        pendingScrollIndex = localIndex, pendingScrollOffset = 0,
                        contentRevision = it.contentRevision + 1)
                }
            } else if (hit != null) {
                publishFloorWindow(hit, temporary = true)
            }
        }
    }

    fun returnFromFloor() {
        val saved = origin ?: return
        origin = null
        pagingRequests.begin()
        previousPrefetch.clear()
        rebuildJob?.cancel()
        quoteFetchJob?.cancel()
        stickyResumeIndex = null
        resumePostId = null
        resumeOffset = 0
        resumeScrollSeeded = false
        suppressPreviousLoad = false
        readerPositions = saved.readerPositions
        rawPosts = saved.posts
        replyPages = saved.pages
        val maps = buildDisplayIndexMaps(saved.state.displayItems, saved.pages)
        replyIndexById = maps.replyIndexById
        replyPageLocalIndexById = maps.replyPageLocalIndexById
        firstDisplayIndexByPage = maps.firstDisplayIndexByPage
        lastDisplayFilter = saved.filter
        currentPage = saved.cursor
        isLastPage = saved.state.isLastPage
        _listState.value = saved.state.copy(
            contentRevision = _listState.value.contentRevision + 1, pendingScrollIndex = saved.index,
            pendingScrollOffset = saved.offset, isLoading = false, isReplacing = false, pagingDirection = 0,
            highlightPostId = null, hasOrigin = false
        )
        val now = currentFilterSnapshot(saved.state.thread?.userHash)
        if (saved.filter?.matches(now) == false) scheduleRebuildDisplayItems()
    }

    fun continueReadingHere() {
        origin = null
        _listState.update {
            it.copy(visitingFloor = false, hasOrigin = false, highlightPostId = null, readerStart = null)
        }
    }

    fun clearHighlight(id: String) {
        _listState.update { if (it.highlightPostId == id) it.copy(highlightPostId = null) else it }
    }

    fun recordVisibleFloor(key: Any?) {
        val state = _listState.value
        val chrome = _chromeState.value
        if (!chrome.isSubscribed && !chrome.isCloudSubscribed) return
        if (state.visitingFloor || state.isReplacing || state.pendingScrollIndex != null ||
            state.showPoOnly || state.showImagesOnly || state.searchQuery.isNotBlank()) return
        val id = key?.toString()?.toLongOrNull() ?: return
        if (id == lastVisibleReadId || id == 9999999L) return
        val page = replyPages[id.toString()] ?: return
        var index = rawPosts.binarySearch { it.id.compareTo(id) }
        if (index < 0) return
        var count = 0
        while (index >= 0) {
            val row = rawPosts[index--]
            if (row.id == 9999999L) continue
            if (replyPages[row.idStr] != page) break
            count++
        }
        val through = (page - 1) * PAGE_SIZE + count
        val known = state.thread?.replyCount ?: return
        if (known <= 0) return
        firstReadingPage = minOf(firstReadingPage, page)
        val startPage = firstReadingPage
        lastVisibleReadId = id
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                suspendRunCatching { updatesRepository.recordVisible(threadId, id, page, through, known, startPage) }
                    .onFailure { if (lastVisibleReadId == id) lastVisibleReadId = 0L }
            }
        }
    }

    fun bookmarkFloor(post: PostData, onReady: (FloorBookmarkEntity?, Boolean) -> Unit) {
        val state = _listState.value
        val thread = state.thread ?: return
        if (post.id == "9999999" || post.id == threadId || post.isQuotePlaceholder ||
            (post.id.toLongOrNull() ?: 0) <= 0 || (post.id !in replyPages && post.resto != threadId)
        ) return
        val page = replyPages[post.id] ?: 0
        viewModelScope.launch {
            val result = suspendRunCatching {
                val candidate = FloorBookmarkEntity(
                    threadId = threadId, postId = post.id, page = page, poOnly = state.showPoOnly,
                    threadTitle = thread.title.effectiveTitle() ?: floorBookmarkExcerpt(thread.content).take(42),
                    excerpt = floorBookmarkExcerpt(post.content).take(240), imageUrl = post.imageUrl
                )
                floorBookmarks.addOrOpen(candidate)
            }.getOrNull()
            onReady(result?.first, result?.second == true)
        }
    }

    fun editFloor(bookmark: FloorBookmarkEntity, note: String?, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = suspendRunCatching {
                if (note == null) floorBookmarks.remove(bookmark)
                else floorBookmarks.updateNote(bookmark, note)
            }
            onResult(when {
                result.isFailure -> "更新楼层收藏失败，请重试"
                note == null -> "已取消楼层收藏"
                else -> "备注已保存"
            })
        }
    }

    private val refBackStack = ArrayDeque<String>()

    fun showRefPopup(postId: String) {
        openRef(postId, recordHistory = true)
    }

    fun popRefPopup() {
        val prev = refBackStack.removeLastOrNull()
        if (prev == null) {
            dismissRefPopup()
        } else {
            openRef(prev, recordHistory = false)
        }
    }

    fun dismissRefPopup() {
        locateJob?.cancel()
        refBackStack.clear()
        _refPopupState.value = ThreadRefPopupUiState()
    }

    private fun openRef(postId: String, recordHistory: Boolean) {
        locateJob?.cancel()
        val current = _refPopupState.value.refPostId
        if (recordHistory && current != null && current != postId) {
            refBackStack.addLast(current)
            while (refBackStack.size > 12) refBackStack.removeFirst()
        }
        val canGoBack = refBackStack.isNotEmpty()
        val mainThread = _listState.value.thread
        val poUserHash = mainThread?.userHash
        val resolved = resolveCachedRefReply(
            postId = postId,
            threadId = threadId,
            quoteReplies = quoteReplies,
            mainThread = mainThread,
            rawPosts = rawPosts,
            getCachedRefPost = threadRepository::getCachedRefPost
        )
        if (resolved != null) {
            quoteReplies.putIfAbsent(postId, resolved)
            _refPopupState.value = ThreadRefPopupUiState(
                refPostId = postId,
                isRefLoading = false,
                refPostData = resolved.toPostDataForRef(poUserHash),
                refError = null,
                canGoBack = canGoBack
            )
            return
        }
        threadRepository.getCachedRefError(postId)?.let { cachedError ->
            _refPopupState.value = ThreadRefPopupUiState(
                refPostId = postId,
                isRefLoading = false,
                refPostData = null,
                refError = cachedError,
                canGoBack = canGoBack
            )
            return
        }

        _refPopupState.value = ThreadRefPopupUiState(
            refPostId = postId,
            isRefLoading = true,
            refPostData = null,
            refError = null,
            canGoBack = canGoBack
        )
        viewModelScope.launch {
            threadRepository.getRefPost(postId).collect { response ->
                if (_refPopupState.value.refPostId != postId) return@collect
                when (response) {
                    is XdResponse.Success -> {
                        val reply = response.data
                        val inlinePost = withContext(Dispatchers.Default) {
                            HtmlPrewarmBridge.prewarmReference(reply.content)
                            reply.toInlineQuotePostData(_listState.value.thread?.userHash)
                        }
                        if (_refPopupState.value.refPostId != postId) return@collect
                        publishQuoteSlotOnMain(postId, reply, inlinePost)
                        _refPopupState.update {
                            it.copy(
                                isRefLoading = false,
                                refPostData = reply.toPostDataForRef(_listState.value.thread?.userHash),
                                refError = null,
                                canGoBack = refBackStack.isNotEmpty()
                            )
                        }
                    }
                    is XdResponse.Error -> {
                        _refPopupState.update {
                            it.copy(
                                isRefLoading = false,
                                refError = response.message,
                                canGoBack = refBackStack.isNotEmpty()
                            )
                        }
                    }
                }
            }
        }
    }

    val offlineTransfers get() = offlineThreadRepository.offlineTransfers

    fun downloadThread(onResult: (String) -> Unit) {
        if (_chromeState.value.isDownloading) return
        _chromeState.update { it.copy(isDownloading = true) }
        viewModelScope.launch {
            try {
                offlineThreadRepository.downloadFullThread(threadId).collect { response ->
                    when (response) {
                        is XdResponse.Success -> onResult(response.data.completionMessage())
                        is XdResponse.Error -> onResult("下载失败: ${response.message}")
                    }
                }
            } finally {
                _chromeState.update { it.copy(isDownloading = false) }
            }
        }
    }

    /** 删除本串离线缓存（连带本地收藏与离线图片，收藏页「已离线」列表同步移除）。 */
    fun removeOffline(onResult: (String) -> Unit) {
        viewModelScope.launch {
            offlineThreadRepository.deleteOfflineThread(threadId)
            bookmarkRepository.removeBookmark(threadId)
            onResult("已删除离线缓存")
        }
    }

    /** 保存实际楼层所在页、楼层 ID 和像素偏移；过滤不再影响页码推导。 */
    fun saveReadingProgress(scrollOffset: Int, anchorKey: Any?) {
        val state = _listState.value
        // 首次加载、跳页或恢复未完成时，临时的第 0 项不可覆盖已保存进度。
        if (state.thread == null || state.pendingScrollIndex != null || state.isReplacing) return
        val postId = when (anchorKey) {
            is Long -> anchorKey.toString()
            is String -> if (anchorKey == "main_$threadId") threadId else anchorKey
            else -> null
        } ?: return
        // The API repeats this promotional row on every page; it is not a
        // stable reading anchor and its page assignment changes after a merge.
        if (postId == "9999999") return
        persistReadingProgress(postId = postId, scrollOffset = scrollOffset)
    }

    internal fun readerAnchor(poOnly: Boolean) = readerPositions.forMode(poOnly)

    fun enterReader(postId: String?) {
        val state = _listState.value
        if (state.thread == null) return
        val id = postId?.takeIf { it != "9999999" && (it == threadId || it in replyPages) }
            ?: if (state.startPage <= 1) threadId
            else state.displayItems.firstOrNull { it.idStr != "9999999" }?.idStr ?: return
        val position = ReaderProgressEntity(threadId, id, pageNumberForPost(id), 0, state.showPoOnly)
        readerPositions.clear()
        readerPositions.record(position)
        _listState.update { it.copy(readerStart = position) }
        if (!state.visitingFloor) writeProgress { readingProgressRepository.saveReader(position) }
    }

    fun saveReadingProgressFromReader(postId: String?, charOffset: Int, poOnly: Boolean, pageCounts: String) {
        val state = _listState.value
        if (state.readerStart == null || state.thread == null || state.showPoOnly != poOnly) return
        if (postId.isNullOrBlank() || postId == "9999999") return
        val page = if (postId == threadId && state.startPage <= 1) 1 else replyPages[postId] ?: return
        val position = ReaderProgressEntity(threadId, postId, page, charOffset.coerceAtLeast(0), poOnly, pageCounts)
        if (readerPositions.latest == position) return
        readerPositions.record(position)
        if (!state.visitingFloor) writeProgress { readingProgressRepository.saveReader(position) }
    }

    /** All committed page turns are already queued. Only touch history when leaving, not per turn. */
    fun finishReaderVisit() {
        val state = _listState.value
        val thread = state.thread ?: return
        if (state.visitingFloor || state.readerStart == null) return
        writeProgress { historyRepository.saveToHistory(thread) }
    }

    /** Explicit exit hands the floor to the list. Reader characters are not list pixels. */
    fun exitReader(postId: String?) {
        val state = _listState.value
        val target = when {
            postId == threadId && state.startPage <= 1 -> 0
            postId != null -> replyIndexById[postId]?.plus(1)
            else -> null
        }
        if (target != null) {
            resumePostId = postId
            resumeOffset = 0
            stickyResumeIndex = null
        }
        _listState.update {
            it.copy(
                readerStart = null,
                pendingScrollIndex = target ?: it.pendingScrollIndex,
                pendingScrollOffset = if (target == null) it.pendingScrollOffset else 0
            )
        }
        readerPositions.clear()
        if (state.visitingFloor) return
        val position = if (target != null && postId != null) listPosition(postId, 0) else null
        writeProgress { readingProgressRepository.exitReader(threadId, position) }
    }

    private fun listPosition(postId: String, scrollOffset: Int): ThreadProgressEntity? {
        val state = _listState.value
        if (state.visitingFloor || state.thread == null || postId == "9999999") return null
        val actualPage = if (postId == threadId) 1 else replyPages[postId] ?: return null
        val localIndex = if (postId != threadId && replyIndexById.containsKey(postId)) {
            replyPageLocalIndexById[postId] ?: 0
        } else {
            0
        }
        return readingPositions.record(
            state.showPoOnly,
            ThreadProgressEntity(threadId, actualPage, localIndex, scrollOffset.coerceAtLeast(0), postId)
        )
    }

    private fun persistReadingProgress(postId: String, scrollOffset: Int) {
        val position = listPosition(postId, scrollOffset) ?: return
        writeProgress {
            readingProgressRepository.saveThreadProgress(
                threadId, position.page, position.firstVisibleIndex, position.scrollOffset, position.anchorPostId
            )
        }
    }

    // Enqueue before navigation can clear this ViewModel. Repository serialization also
    // covers the next screen opening the same thread during the exit animation.
    private fun writeProgress(block: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                suspendRunCatching { block() }.onFailure {
                    android.util.Log.w("ThreadProgress", "Failed to persist reading state", it)
                }
            }
        }
    }

    fun readingPageFor(anchorKey: Any?): Int {
        if (anchorKey == "main_$threadId") return 1
        if (anchorKey?.toString() == "9999999") return _listState.value.startPage
        return replyPages[anchorKey?.toString()] ?: _listState.value.startPage
    }

    fun readingPageForIndex(lazyIndex: Int, hasMain: Boolean): Int {
        val state = _listState.value
        val offset = if (state.isLoading && state.pagingDirection < 0) 1 else 0
        val adjusted = lazyIndex - offset
        if (hasMain && adjusted <= 0) return 1
        val replyIndex = if (hasMain) adjusted - 1 else adjusted
        val item = state.displayItems.getOrNull(replyIndex) ?: return state.startPage
        if (item.idStr == "9999999") return state.startPage
        return replyPages[item.idStr] ?: state.startPage
    }

    fun consumePendingScrollIndex() {
        if (_listState.value.pendingScrollIndex != null) {
            _listState.update { it.copy(pendingScrollIndex = null) }
        }
        // Drop sticky after first successful seed; item keys preserve scroll across SWR
        val wasInitialRestore = stickyResumeIndex != null
        stickyResumeIndex = null
        val state = _listState.value
        if (wasInitialRestore && !state.isLoading && state.readerStart == null) loadPreviousPage()
    }

    fun clearReadingProgress() {
        readingPositions.clear()
        readerPositions.clear()
        _listState.update { it.copy(readerStart = null) }
        writeProgress {
            readingProgressRepository.clearThreadProgress(threadId)
        }
    }

    private fun Reply.toPostDataForRef(poUserHash: String?): PostData {
        // A filter may hide a known reply from the display index without changing its parent.
        val targetResto = referenceThreadId(threadId, idStr in replyPages)
        return PostData(
            id = idStr,
            title = title.effectiveTitle(),
            userName = name ?: "无名氏",
            userId = userHash,
            createdAt = now,
            content = content,
            imageUrl = IslandImage.url(imageUrl),
            isPo = poUserHash != null && userHash == poUserHash,
            isAdmin = isAdmin,
            isSage = isSage,
            resto = targetResto
        )
    }
}

internal fun <T> selectQuotePrefetchWindow(
    posts: List<T>,
    anchorIndex: Int,
    limit: Int
): List<T> {
    if (posts.isEmpty() || limit <= 0) return emptyList()
    if (posts.size <= limit) return posts
    val start = anchorIndex.coerceIn(0, posts.lastIndex)
    val forwardEnd = (start + limit).coerceAtMost(posts.size)
    val result = ArrayList<T>(limit)
    for (i in start until forwardEnd) {
        result.add(posts[i])
    }
    var back = start - 1
    while (result.size < limit && back >= 0) {
        result.add(posts[back])
        back--
    }
    return result
}

internal enum class ThreadLoadMode { REPLACE, APPEND, PREPEND }

internal class ThreadDisplayCache(
    private val minCapacity: Int = 2048,
    private val maxCapacity: Int = 8192
) {
    private var limit = minCapacity
    private val lock = Any()
    private val map = object : LinkedHashMap<Long, Pair<Reply, ReplyDisplayItem>>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Pair<Reply, ReplyDisplayItem>>?): Boolean {
            return size > limit
        }
    }

    fun ensureCapacity(needed: Int) {
        val target = needed.coerceIn(minCapacity, maxCapacity)
        synchronized(lock) {
            if (target > limit) limit = target
        }
    }

    fun get(id: Long): Pair<Reply, ReplyDisplayItem>? = synchronized(lock) { map[id] }

    fun put(id: Long, entry: Pair<Reply, ReplyDisplayItem>) {
        synchronized(lock) { map[id] = entry }
    }

    fun evictAll() {
        synchronized(lock) { map.clear() }
    }

    internal fun size(): Int = synchronized(lock) { map.size }
}

internal class BoundedQuoteIdCache(private val maxCapacity: Int = 512) {
    private val lock = Any()
    private val map = object : LinkedHashMap<String, List<String>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean {
            return size > maxCapacity
        }
    }

    fun get(key: String): List<String>? = synchronized(lock) { map[key] }

    fun put(key: String, value: List<String>) {
        synchronized(lock) { map[key] = value }
    }

    fun evictAll() {
        synchronized(lock) { map.clear() }
    }
}

internal data class DisplayFilterSnapshot(
    val poUserHash: String?,
    val showPoOnly: Boolean,
    val showImagesOnly: Boolean,
    val searchQuery: String,
    val blockedUsers: Set<String>,
    val keywordMatcher: KeywordMatcher
) {
    fun matches(other: DisplayFilterSnapshot): Boolean =
        poUserHash == other.poUserHash &&
            showPoOnly == other.showPoOnly &&
            showImagesOnly == other.showImagesOnly &&
            searchQuery == other.searchQuery &&
            (keywordMatcher === other.keywordMatcher) &&
            (blockedUsers === other.blockedUsers || blockedUsers == other.blockedUsers)
}

internal data class DisplayIndexMaps(
    val replyIndexById: Map<String, Int>,
    val replyPageLocalIndexById: Map<String, Int>,
    val firstDisplayIndexByPage: Map<Int, Int>
) {
    companion object {
        val EMPTY = DisplayIndexMaps(emptyMap(), emptyMap(), emptyMap())
    }
}

private fun List<Reply>.findQuoteReply(key: String): Reply? {
    val id = key.toLongOrNull() ?: return null
    return getOrNull(binarySearch { it.id.compareTo(id) })
}

// The same promotional ID can lead every sorted page. Its text can change. Replace
// only that row while retaining the incremental path for disjoint real replies.
private fun isPromoAppend(previous: List<Reply>, incoming: List<Reply>): Boolean =
    previous.firstOrNull()?.id == 9999999L && incoming.firstOrNull()?.id == 9999999L &&
        (incoming.size == 1 || incoming[1].id > previous.last().id)

internal fun mergePosts(
    mode: ThreadLoadMode,
    previousPosts: List<Reply>,
    newPosts: List<Reply>
): List<Reply> = when (mode) {
    ThreadLoadMode.REPLACE -> newPosts
    ThreadLoadMode.PREPEND -> {
        if (previousPosts.isEmpty()) {
            newPosts
        } else if (newPosts.isEmpty()) {
            previousPosts
        } else if (newPosts.last().id < previousPosts.first().id) {
            ArrayList<Reply>(newPosts.size + previousPosts.size).apply {
                addAll(newPosts)
                addAll(previousPosts)
            }
        } else {
            val newIds = newPosts.mapTo(HashSet(newPosts.size)) { it.id }
            (newPosts + previousPosts.filter { it.id !in newIds }).sortedBy { it.id }
        }
    }
    ThreadLoadMode.APPEND -> {
        if (previousPosts.isEmpty()) {
            newPosts
        } else if (newPosts.isEmpty()) {
            previousPosts
        } else if (isPromoAppend(previousPosts, newPosts)) {
            ArrayList<Reply>(previousPosts.size + newPosts.size - 1).apply {
                addAll(previousPosts)
                this[0] = newPosts.first()
                addAll(newPosts.subList(1, newPosts.size))
            }
        } else if (newPosts.first().id > previousPosts.last().id) {
            ArrayList<Reply>(previousPosts.size + newPosts.size).apply {
                addAll(previousPosts)
                addAll(newPosts)
            }
        } else {
            val newIds = newPosts.mapTo(HashSet(newPosts.size)) { it.id }
            (previousPosts.filter { it.id !in newIds } + newPosts).sortedBy { it.id }
        }
    }
}

internal fun buildDisplayItemsList(
    posts: List<Reply>,
    poUserHash: String?,
    blockedUsers: Set<String>,
    keywordMatcher: KeywordMatcher,
    showImagesOnly: Boolean = false,
    searchQuery: String = "",
    displayCache: ThreadDisplayCache? = null,
    quoteIdExtractor: (String) -> List<String> = com.mioo.dao.ui.components.ContentBlockSplitter::quoteIds
): List<ReplyDisplayItem> {
    if (posts.isEmpty()) return emptyList()
    displayCache?.ensureCapacity(posts.size + 64)
    val result = ArrayList<ReplyDisplayItem>(posts.size)
    val q = searchQuery.trim()
    val qLower = q.lowercase()
    val hasKeywords = !keywordMatcher.isEmpty
    for (reply in posts) {
        if (showImagesOnly && reply.img.isNullOrBlank()) continue
        if (reply.userHash in blockedUsers) continue
        // Lowercase content once for keyword block + in-thread search
        val contentLower =
            if (hasKeywords || q.isNotEmpty()) reply.content.lowercase()
            else null
        if (contentLower != null && hasKeywords &&
            keywordMatcher.containsMatch(contentLower, textIsLowercase = true)
        ) {
            continue
        }
        if (q.isNotEmpty() && contentLower != null) {
            val matchesKeyword = qLower in contentLower ||
                (reply.title?.lowercase()?.contains(qLower) == true) ||
                (reply.name?.lowercase()?.contains(qLower) == true)
            val matchesUser = reply.userHash.equals(q, ignoreCase = true) ||
                reply.idStr.equals(q, ignoreCase = true)
            if (!matchesKeyword && !matchesUser) continue
        }
        val isPo = poUserHash != null && reply.userHash == poUserHash
        val cached = displayCache?.get(reply.id)
        val item = if (cached != null && cached.first == reply && cached.second.postData.isPo == isPo) {
            cached.second
        } else {
            val postData = reply.toPostData(isPo)
            com.mioo.dao.ui.components.formatReadingHeaderTime(postData.createdAt)
            ReplyDisplayItem(
                id = reply.id,
                idStr = reply.idStr,
                userHash = reply.userHash,
                postData = postData,
                quoteIds = quoteIdExtractor(reply.content),
                hasImage = !reply.img.isNullOrBlank(),
                rawContent = reply.content
            ).also { displayCache?.put(reply.id, reply to it) }
        }
        result.add(item)
    }
    return result
}

internal fun buildDisplayItemsIncremental(
    mode: ThreadLoadMode,
    previousPosts: List<Reply>,
    previousDisplayItems: List<ReplyDisplayItem>,
    previousFilter: DisplayFilterSnapshot?,
    combinedPosts: List<Reply>,
    newPosts: List<Reply>,
    currentFilter: DisplayFilterSnapshot,
    displayCache: ThreadDisplayCache? = null,
    quoteIdExtractor: (String) -> List<String> = com.mioo.dao.ui.components.ContentBlockSplitter::quoteIds
): List<ReplyDisplayItem> {
    val canIncrement = previousFilter != null &&
        previousFilter.matches(currentFilter) &&
        previousPosts.isNotEmpty()
    if (canIncrement && mode == ThreadLoadMode.APPEND) {
        if (newPosts.isEmpty()) return previousDisplayItems
        val replacingPromo = isPromoAppend(previousPosts, newPosts)
        if (replacingPromo || newPosts.first().id > previousPosts.last().id) {
            displayCache?.ensureCapacity(combinedPosts.size + 64)
            val appended = buildDisplayItemsList(
                posts = newPosts,
                poUserHash = currentFilter.poUserHash,
                blockedUsers = currentFilter.blockedUsers,
                keywordMatcher = currentFilter.keywordMatcher,
                showImagesOnly = currentFilter.showImagesOnly,
                searchQuery = currentFilter.searchQuery,
                displayCache = displayCache,
                quoteIdExtractor = quoteIdExtractor
            )
            if (replacingPromo) {
                // Old and new promo visibility can differ due to block/search/image filters.
                val oldOffset = if (previousDisplayItems.firstOrNull()?.id == 9999999L) 1 else 0
                val newOffset = if (appended.firstOrNull()?.id == 9999999L) 1 else 0
                return ArrayList<ReplyDisplayItem>(previousDisplayItems.size + appended.size).apply {
                    if (newOffset == 1) add(appended.first())
                    addAll(previousDisplayItems.subList(oldOffset, previousDisplayItems.size))
                    addAll(appended.subList(newOffset, appended.size))
                }
            }
            if (appended.isEmpty()) return previousDisplayItems
            return ArrayList<ReplyDisplayItem>(previousDisplayItems.size + appended.size).apply {
                addAll(previousDisplayItems)
                addAll(appended)
            }
        }
    }
    if (canIncrement && mode == ThreadLoadMode.PREPEND) {
        if (newPosts.isEmpty()) return previousDisplayItems
        if (newPosts.last().id < previousPosts.first().id) {
            displayCache?.ensureCapacity(combinedPosts.size + 64)
            val prepended = buildDisplayItemsList(
                posts = newPosts,
                poUserHash = currentFilter.poUserHash,
                blockedUsers = currentFilter.blockedUsers,
                keywordMatcher = currentFilter.keywordMatcher,
                showImagesOnly = currentFilter.showImagesOnly,
                searchQuery = currentFilter.searchQuery,
                displayCache = displayCache,
                quoteIdExtractor = quoteIdExtractor
            )
            if (prepended.isEmpty()) return previousDisplayItems
            return ArrayList<ReplyDisplayItem>(prepended.size + previousDisplayItems.size).apply {
                addAll(prepended)
                addAll(previousDisplayItems)
            }
        }
    }
    return buildDisplayItemsList(
        posts = combinedPosts,
        poUserHash = currentFilter.poUserHash,
        blockedUsers = currentFilter.blockedUsers,
        keywordMatcher = currentFilter.keywordMatcher,
        showImagesOnly = currentFilter.showImagesOnly,
        searchQuery = currentFilter.searchQuery,
        displayCache = displayCache,
        quoteIdExtractor = quoteIdExtractor
    )
}

internal fun buildDisplayIndexMaps(
    displayItems: List<ReplyDisplayItem>,
    replyPages: Map<String, Int>
): DisplayIndexMaps {
    if (displayItems.isEmpty()) return DisplayIndexMaps.EMPTY
    val indexById = HashMap<String, Int>(displayItems.size * 4 / 3 + 1)
    val pageLocalIndexById = HashMap<String, Int>(displayItems.size * 4 / 3 + 1)
    val firstIndexByPage = HashMap<Int, Int>()
    val pageCounters = HashMap<Int, Int>()
    for (i in displayItems.indices) {
        val idStr = displayItems[i].idStr
        indexById[idStr] = i
        val page = replyPages[idStr] ?: continue
        firstIndexByPage.putIfAbsent(page, i)
        val nextPageIndex = (pageCounters[page] ?: 0) + 1
        pageCounters[page] = nextPageIndex
        pageLocalIndexById[idStr] = nextPageIndex
    }
    return DisplayIndexMaps(
        replyIndexById = indexById,
        replyPageLocalIndexById = pageLocalIndexById,
        firstDisplayIndexByPage = firstIndexByPage
    )
}

internal fun Reply.referenceThreadId(currentThreadId: String, inCurrentThread: Boolean): String? = when {
    resto != null && resto > 0L -> resto.toString()
    inCurrentThread || idStr == currentThreadId -> currentThreadId
    resto == 0L -> idStr
    else -> null
}

internal fun Thread.toReplyPlaceholder(): Reply = Reply(
    id = id,
    fid = fid,
    now = now,
    userHash = userHash,
    name = name,
    email = email,
    title = title,
    content = content,
    img = img,
    ext = ext,
    sage = sage,
    admin = admin,
    hide = hide
)

internal fun resolveCachedRefReply(
    postId: String,
    threadId: String,
    quoteReplies: Map<String, Reply>,
    mainThread: Thread?,
    rawPosts: List<Reply>,
    getCachedRefPost: (String) -> Reply?
): Reply? {
    quoteReplies[postId]?.let { return it }
    mainThread?.takeIf { it.idStr == postId }?.let { return it.toReplyPlaceholder() }
    // Both page merges and refreshes keep rawPosts sorted by numeric ID. A cross-thread
    // miss must not stringify and scan the entire thread on the tap's main-thread path.
    postId.toLongOrNull()?.let { id ->
        val index = rawPosts.binarySearch { it.id.compareTo(id) }
        if (index >= 0) return rawPosts[index].copy(resto = threadId.toLongOrNull())
    }
    return getCachedRefPost(postId)
}
