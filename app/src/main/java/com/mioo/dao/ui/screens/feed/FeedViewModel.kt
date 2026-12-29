package com.mioo.dao.ui.screens.feed

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.local.CloudFeedThreadEntity
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.FeedFolder
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.repository.BookmarkRepository
import com.mioo.dao.data.repository.FloorBookmarkRepository
import com.mioo.dao.data.repository.ThreadUpdate
import com.mioo.dao.data.repository.UpdatesRepository
import com.mioo.dao.data.repository.CloudFeedChange
import com.mioo.dao.data.repository.CloudFeedRepository
import com.mioo.dao.data.repository.OfflineThreadRepository
import com.mioo.dao.data.repository.SettingsRepository
import com.mioo.dao.data.repository.SubscriptionWatchRepository
import com.mioo.dao.ui.components.BookmarkListItem
import com.mioo.dao.ui.components.ThreadListItem
import com.mioo.dao.ui.components.toBookmarkListItems
import com.mioo.dao.ui.components.toFilteredThreadListItems
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
data class FeedUiState(
    val bookmarkedThreads: List<BookmarkEntity> = emptyList(),
    /** 已离线串列表（按下载时间倒序）——「已离线」标签的主列表。 */
    val offlineSummaries: List<com.mioo.dao.data.local.OfflineThreadSummary> = emptyList(),
    /** 尚未离线完成的本地收藏（后台巡检补齐中），排在离线列表后展示。 */
    val localDisplayItems: List<BookmarkListItem> = emptyList(),
    /** 本地离线/收藏流是否已完成首帧读取（避免冷启动闪现「暂无离线串」）。 */
    val offlineLoaded: Boolean = false,
    val remoteThreads: List<Thread> = emptyList(),
    val remoteDisplayItems: List<ThreadListItem> = emptyList(),
    /** 云端订阅串的已知回复数（threadId → count）。feed 接口不带回复数，靠后台逐串补抓。 */
    val remoteReplyCounts: Map<String, Int> = emptyMap(),
    val feedFolders: List<FeedFolder> = emptyList(),
    val isLoading: Boolean = false,
    val remoteLoadFailed: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadedRemotePage: Int = 1,
    val hasMoreRemote: Boolean = false,
    val selectedFolderId: String? = null,
    val selectionReady: Boolean = false,
    /** 正在重新离线的串号（更新按钮转圈）。 */

)

@Immutable
internal class CloudFeedIndexSnapshot(val entries: List<CloudFeedThreadEntity>) {
    val byFolder = entries.groupBy { it.feedUuid }
}

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val cloudFeedRepository: CloudFeedRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val offlineThreadRepository: OfflineThreadRepository,
    private val subscriptionWatchRepository: SubscriptionWatchRepository,
    private val settingsRepository: SettingsRepository,
    private val settingsDataStore: SettingsDataStore,
    private val floorBookmarkRepository: FloorBookmarkRepository,
    private val updatesRepository: UpdatesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState

    val floorBookmarks: StateFlow<List<FloorBookmarkEntity>> = floorBookmarkRepository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val threadUpdates: StateFlow<List<ThreadUpdate>> = updatesRepository.updates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun updateCollection(error: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            com.mioo.dao.utils.suspendRunCatching { action() }
                .onFailure { _errorEvents.send(error) }
        }
    }

    fun saveFloorNote(bookmark: FloorBookmarkEntity, note: String) {
        updateCollection("备注保存失败，请重试") { floorBookmarkRepository.updateNote(bookmark, note) }
    }

    fun removeFloorBookmark(bookmark: FloorBookmarkEntity) {
        updateCollection("取消楼层收藏失败，请重试") { floorBookmarkRepository.remove(bookmark) }
    }

    fun markUpdatesRead(items: List<ThreadUpdate>) {
        if (items.isEmpty()) return
        updateCollection("标记已读失败，请重试") { updatesRepository.markRead(items) }
    }

    fun refreshUpdates(onResult: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val message = updatesRepository.refresh()
                onResult?.invoke(message)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _errorEvents.send("追更刷新失败：${error.localizedMessage ?: "请重试"}")
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    internal val cloudIndex = settingsDataStore.feedFoldersFlow
        .map { folders -> folders.map { it.uuid }.distinct().sorted() }
        .distinctUntilChanged()
        .flatMapLatest { uuids ->
            if (uuids.isEmpty()) flowOf(emptyList()) else cloudFeedRepository.observeCloudFeedIndex(uuids)
        }
        .map(::CloudFeedIndexSnapshot)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloudFeedIndexSnapshot(emptyList()))

    internal fun currentCloudFolderRows(folderId: String?) =
        if (folderId == null) emptyList() else cloudIndex.value.byFolder[folderId].orEmpty()

    val fullyIndexedCloudFolders = cloudFeedRepository.observeFullyIndexedCloudFolders()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val cachedFeedPosts = settingsDataStore.feedFoldersFlow
        .map { folders -> folders.map { it.uuid }.distinct().sorted() }
        .distinctUntilChanged()
        .flatMapLatest(cloudFeedRepository::observeCachedFeedPosts)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), emptyMap())

    val subscriptionNotificationsEnabled: StateFlow<Boolean> = settingsRepository.settings
        .map { it.subscriptionNotificationsEnabled }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val localBookmarksNotifyEnabled: StateFlow<Boolean> = settingsRepository.settings
        .map { it.localBookmarksNotifyEnabled }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val manualNotifyOverrides: StateFlow<Map<String, Int>> = subscriptionWatchRepository.observeManualNotifyOverrides()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val pinnedFeedThreads: StateFlow<Map<String, List<String>>> = settingsDataStore.pinnedFeedThreadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** 一次性错误提示事件（取消订阅失败 / 加载更多失败等），由 FeedScreen 弹 Toast */
    private val _errorEvents = Channel<String>(Channel.BUFFERED)
    val errorEvents = _errorEvents.receiveAsFlow()

    private val _cachedFolderPreviews = MutableStateFlow<Map<String, List<ThreadListItem>>>(emptyMap())
    val cachedFolderPreviews: StateFlow<Map<String, List<ThreadListItem>>> = _cachedFolderPreviews

    private var remotePage = 1
    private var remoteLoadingMore = false
    private var remoteEndReached = false
    private val remoteFolderCache = HashMap<String, CachedRemoteFolder>()

    init {
        viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            cloudFeedRepository.cloudFeedChanges.collect(::applyCloudFeedChange)
        }
        viewModelScope.launch {
            val saved = settingsDataStore.lastFeedFolderFlow.first().ifBlank { null }
            val folders = settingsDataStore.feedFoldersFlow.first()
            val selected = saved?.takeIf { id -> folders.any { it.uuid == id } }
            if (selected != null) {
                val cachedThreads = cloudFeedRepository.getCachedFeedPage(selected, 1)
                val knownCounts = if (cachedThreads.isNotEmpty()) {
                    cloudFeedRepository.getCloudFeedReplyCounts(selected)
                } else emptyMap()
                val cachedItems = if (cachedThreads.isNotEmpty()) {
                    buildRemoteItems(cachedThreads, knownCounts)
                } else emptyList()
                if (cachedItems.isNotEmpty()) {
                    remoteFolderCache[selected] = CachedRemoteFolder(
                        threads = cachedThreads,
                        displayItems = cachedItems,
                        replyCounts = knownCounts,
                        page = 1,
                        endReached = false,
                        hasMore = true,
                        refreshedThisSession = false
                    )
                    _cachedFolderPreviews.update { it + (selected to cachedItems) }
                }
                _uiState.update {
                    it.copy(
                        feedFolders = folders,
                        selectedFolderId = selected,
                        selectionReady = true,
                        remoteThreads = cachedThreads,
                        remoteDisplayItems = cachedItems,
                        remoteReplyCounts = knownCounts,
                        isLoading = cachedItems.isEmpty(),
                        hasMoreRemote = cachedItems.isNotEmpty()
                    )
                }
                loadRemoteFeed(selected)
            } else {
                _uiState.update { it.copy(feedFolders = folders, selectedFolderId = null, selectionReady = true) }
            }
            if (saved != selected) settingsDataStore.saveLastFeedFolder(selected)

            // Prewarm cached page-1 previews for remaining cloud folders so horizontal swipe
            // never flashes an empty state before the silent network refresh finishes.
            folders.forEach { folder ->
                if (folder.uuid !in remoteFolderCache) {
                    val threads = cloudFeedRepository.getCachedFeedPage(folder.uuid, 1)
                    if (threads.isNotEmpty()) {
                        val counts = cloudFeedRepository.getCloudFeedReplyCounts(folder.uuid)
                        val items = buildRemoteItems(threads, counts)
                        if (items.isNotEmpty() && folder.uuid !in remoteFolderCache) {
                            remoteFolderCache[folder.uuid] = CachedRemoteFolder(
                                threads = threads,
                                displayItems = items,
                                replyCounts = counts,
                                page = 1,
                                endReached = false,
                                hasMore = true,
                                refreshedThisSession = false
                            )
                            _cachedFolderPreviews.update { it + (folder.uuid to items) }
                        }
                    }
                }
            }
        }
        // 「已离线」标签：离线串列表 + 尚未离线的存量收藏（后台巡检会逐串补齐）
        viewModelScope.launch {
            combine(
                offlineThreadRepository.getOfflineThreadSummaries().distinctUntilChanged(),
                bookmarkRepository.getBookmarks().distinctUntilChanged()
            ) { summaries, bookmarks ->
                val offlineIds = summaries.mapTo(HashSet()) { it.threadId }
                summaries to bookmarks.filter { it.id !in offlineIds }
            }.flowOn(Dispatchers.Default).collectLatest { (summaries, pending) ->
                val items = withContext(Dispatchers.Default) {
                    pending.toBookmarkListItems()
                }
                _uiState.update {
                    it.copy(
                        bookmarkedThreads = pending,
                        offlineSummaries = summaries,
                        localDisplayItems = items,
                        offlineLoaded = true
                    )
                }
            }
        }

        // Only folders — avoid full settings recompose noise
        viewModelScope.launch {
            settingsDataStore.feedFoldersFlow
                .distinctUntilChanged()
                .collect { folders ->
                    val activeUuids = folders.mapTo(HashSet()) { it.uuid }
                    remoteFolderCache.keys.retainAll(activeUuids)
                    _uiState.update { it.copy(feedFolders = folders) }
                    val state = _uiState.value
                    if (state.selectionReady && state.selectedFolderId != null && folders.none { it.uuid == state.selectedFolderId }) {
                        selectFolder(null)
                    }
                }
        }

        // Defer badge poll so first paint / fling are not contending for network + Room
        viewModelScope.launch {
            delay(1800)
            bookmarkRepository.refreshBookmarkReplyCounts(limit = 15)
        }
    }

    fun refreshReplyBadges() {
        viewModelScope.launch {
            bookmarkRepository.refreshBookmarkReplyCounts(limit = 25)
        }
    }

    fun addFeedFolder(name: String, uuid: String, notifyEnabled: Boolean = true) {
        val trimmedUuid = uuid.trim()
        val trimmedName = name.trim()
        if (trimmedUuid.isEmpty() || trimmedName.isEmpty()) return
        viewModelScope.launch {
            val newFolder = FeedFolder(trimmedName, trimmedUuid, notifyEnabled)
            settingsDataStore.changeFeedFolder(null, newFolder)
            _uiState.update { state ->
                if (state.feedFolders.any { it.uuid == trimmedUuid }) state
                else state.copy(feedFolders = state.feedFolders + newFolder)
            }
            selectFolder(trimmedUuid)
        }
    }

    private data class CachedRemoteFolder(
        val threads: List<Thread>,
        val displayItems: List<ThreadListItem>,
        val replyCounts: Map<String, Int>,
        val page: Int,
        val endReached: Boolean,
        val hasMore: Boolean,
        val refreshedThisSession: Boolean = true
    )

    private var remoteFeedJob: kotlinx.coroutines.Job? = null
    private var remoteLoadMoreJob: kotlinx.coroutines.Job? = null
    // Each request keeps its own set across suspensions while building display items.
    private var firstPageChanges = mutableSetOf<String>()
    private var nextPageChanges = mutableSetOf<String>()
    private var remoteGeneration = 0L

    fun selectFolder(uuid: String?) {
        viewModelScope.launch { settingsDataStore.saveLastFeedFolder(uuid) }
        remoteFeedJob?.cancel()
        remoteLoadMoreJob?.cancel()
        remoteGeneration++
        remoteLoadingMore = false
        val cached = if (uuid != null) remoteFolderCache[uuid] else null
        if (cached != null) {
            remotePage = cached.page
            remoteEndReached = cached.endReached
            _uiState.update {
                it.copy(
                    selectedFolderId = uuid,
                    isLoading = false,
                    remoteLoadFailed = false,
                    isLoadingMore = false,
                    hasMoreRemote = cached.hasMore,
                    loadedRemotePage = cached.page,
                    remoteThreads = cached.threads,
                    remoteDisplayItems = cached.displayItems,
                    remoteReplyCounts = cached.replyCounts
                )
            }
            if (uuid != null && !cached.refreshedThisSession) {
                loadRemoteFeed(uuid)
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedFolderId = uuid,
                isLoading = uuid != null,
                remoteLoadFailed = false,
                isLoadingMore = false,
                hasMoreRemote = false,
                loadedRemotePage = 1,
                // 任何切换都清空旧数据：留着会在新文件夹标题下展示上一个夹的帖子
                remoteThreads = emptyList(),
                remoteDisplayItems = emptyList(),
                remoteReplyCounts = emptyMap()
            )
        }
        if (uuid != null) {
            loadRemoteFeed(uuid)
        }
    }

    private fun loadRemoteFeed(uuid: String) {
        val generation = ++remoteGeneration
        remoteLoadMoreJob?.cancel()
        remoteLoadingMore = false
        remotePage = 1
        remoteEndReached = false
        remoteFeedJob?.cancel()
        val changed = mutableSetOf<String>().also { firstPageChanges = it }
        remoteFeedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = it.remoteDisplayItems.isEmpty(), isLoadingMore = false, remoteLoadFailed = false)
            }
            cloudFeedRepository.getFeed(uuid, 1).collect { response ->
                // 请求期间用户已切到别的文件夹 → 丢弃，防止旧数据覆盖新夹
                if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid) return@collect
                if (response is XdResponse.Success) {
                    val received = withContext(Dispatchers.Default) {
                        newFeedPageItems(emptyList(), response.data) { it.idStr }
                    }
                    val knownCounts = cloudFeedRepository.getCloudFeedReplyCounts(uuid)
                    val display = buildRemoteItems(received, knownCounts)
                    if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid) return@collect
                    val state = _uiState.value
                    val threads = mergeChangedFirstPage(state.remoteThreads, received, changed) { it.idStr }
                    val items = mergeChangedFirstPage(state.remoteDisplayItems, display, changed) { it.idStr }
                    val hasMore = received.isNotEmpty()
                    remoteEndReached = !hasMore
                    remoteFolderCache[uuid] = CachedRemoteFolder(
                        threads = threads,
                        displayItems = items,
                        replyCounts = knownCounts,
                        page = 1,
                        endReached = remoteEndReached,
                        hasMore = hasMore,
                        refreshedThisSession = true
                    )
                    _cachedFolderPreviews.update { it + (uuid to items) }
                    _uiState.update {
                        it.copy(
                            remoteThreads = threads,
                            remoteReplyCounts = knownCounts,
                            remoteDisplayItems = items,
                            isLoading = false,
                            loadedRemotePage = 1,
                            hasMoreRemote = hasMore
                        )
                    }
                } else {
                    val showRetry = _uiState.value.remoteDisplayItems.isEmpty()
                    _uiState.update { it.copy(isLoading = false, remoteLoadFailed = showRetry) }
                    if (!showRetry && response is XdResponse.Error) {
                        _errorEvents.send("刷新收藏夹失败：${response.message}")
                    }
                }
            }
        }
    }

    private suspend fun buildRemoteItems(
        threads: List<Thread>,
        counts: Map<String, Int>
    ): List<ThreadListItem> {
        val missingFidIds = threads.filter { (it.fid ?: 0L) <= 0L }.map { it.idStr }
        val fallbackFids = if (missingFidIds.isEmpty()) emptyMap() else {
            cloudFeedRepository.resolveThreadForumIds(missingFidIds)
        }
        return withContext(Dispatchers.Default) {
            val enriched = threads.map { thread ->
                val resolvedCount = counts[thread.idStr]?.takeIf { it >= 0 }
                val resolvedFid = if ((thread.fid ?: 0L) <= 0L) fallbackFids[thread.idStr] else null
                if (resolvedCount != null || resolvedFid != null) {
                    thread.copy(
                        replyCount = resolvedCount ?: thread.replyCount,
                        fid = resolvedFid ?: thread.fid
                    )
                } else {
                    thread
                }
            }
            enriched.toFilteredThreadListItems(
                blockedThreads = emptySet(),
                blockedUsers = emptySet(),
                blockedKeywords = emptyList()
            )
        }
    }

    private fun applyCloudFeedChange(change: CloudFeedChange) {
        val (uuid, threadId, added) = change
        if (_uiState.value.feedFolders.none { it.uuid == uuid }) return
        val selected = _uiState.value.selectedFolderId == uuid
        val cached = remoteFolderCache[uuid]
        if (!selected && cached == null) return

        // Transform just the changed card. The in-flight pages still determine pagination.
        val item = added?.let {
            listOf(it).toFilteredThreadListItems(emptySet(), emptySet(), emptyList()).single()
        }
        if (selected) {
            if (remoteFeedJob?.isActive == true) firstPageChanges.add(threadId)
            if (remoteLoadMoreJob?.isActive == true) nextPageChanges.add(threadId)
            _uiState.update {
                it.copy(
                    remoteThreads = applyFeedChange(it.remoteThreads, threadId, added) { row -> row.idStr },
                    remoteDisplayItems = applyFeedChange(it.remoteDisplayItems, threadId, item) { row -> row.idStr }
                )
            }
        }
        if (cached != null) {
            val state = _uiState.value
            remoteFolderCache[uuid] = cached.copy(
                threads = if (selected) state.remoteThreads else applyFeedChange(cached.threads, threadId, added) { it.idStr },
                displayItems = if (selected) state.remoteDisplayItems else applyFeedChange(cached.displayItems, threadId, item) { it.idStr }
            )
        }
    }

    fun unsubscribeRemote(uuid: String, threadId: String) {
        viewModelScope.launch {
            settingsDataStore.removePinnedFeedThread(uuid, threadId)
            cloudFeedRepository.delFeed(uuid, threadId).collect { response ->
                if (response is XdResponse.Error) {
                    _errorEvents.send("取消订阅未完成：${response.message}")
                }
            }
        }
    }

    fun loadMoreRemote() {
        val uuid = _uiState.value.selectedFolderId ?: return
        // 独立标志：加载更多不动 isLoading（那是首页全屏 spinner 的开关，动了会闪屏）
        if (remoteLoadingMore || remoteEndReached || _uiState.value.isLoading) return
        remoteLoadingMore = true
        _uiState.update { it.copy(isLoadingMore = true) }
        val page = remotePage + 1
        val generation = remoteGeneration
        val changed = mutableSetOf<String>().also { nextPageChanges = it }
        remoteLoadMoreJob = viewModelScope.launch {
            try {
                remoteFeedJob?.join()
                if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid || remoteEndReached) return@launch
                var previewIds = emptySet<String>()
                var lastPageEmpty: Boolean? = null
                cloudFeedRepository.getFeed(uuid, page).collect { response ->
                    if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid) return@collect
                    if (response is XdResponse.Success) {
                        val fresh = response.data
                        val state = _uiState.value
                        val received = withContext(Dispatchers.Default) {
                            newFeedPageItems(state.remoteThreads, fresh, replacing = previewIds) { it.idStr }
                        }
                        val display = buildRemoteItems(received, state.remoteReplyCounts)
                        if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid) return@collect
                        val added = if (changed.isEmpty()) received else received.filterNot { it.idStr in changed }
                        val items = if (changed.isEmpty()) display else display.filterNot { it.idStr in changed }
                        val replaced = if (changed.isEmpty()) previewIds else previewIds - changed
                        _uiState.update {
                            it.copy(
                                remoteThreads = appendFeedRows(it.remoteThreads, added, replaced) { row -> row.idStr },
                                remoteDisplayItems = appendFeedRows(it.remoteDisplayItems, items, replaced) { row -> row.idStr }
                            )
                        }
                        previewIds = added.mapTo(HashSet()) { it.idStr }
                        lastPageEmpty = fresh.isEmpty()
                    } else {
                        // 失败回退页码，让用户下拉重试
                        _errorEvents.send("加载更多订阅失败：${(response as? XdResponse.Error)?.message ?: "网络错误"}")
                    }
                }
                if (remoteGeneration != generation || _uiState.value.selectedFolderId != uuid) return@launch
                lastPageEmpty?.let { empty ->
                    remoteEndReached = empty
                    if (!empty) remotePage = page
                    val state = _uiState.updateAndGet {
                        it.copy(
                            hasMoreRemote = !empty,
                            loadedRemotePage = remotePage
                        )
                    }
                    remoteFolderCache[uuid] = CachedRemoteFolder(
                        threads = state.remoteThreads,
                        displayItems = state.remoteDisplayItems,
                        replyCounts = state.remoteReplyCounts,
                        page = remotePage,
                        endReached = empty,
                        hasMore = !empty
                    )
                }
            } finally {
                if (remoteGeneration == generation) {
                    remoteLoadingMore = false
                    _uiState.update { it.copy(isLoadingMore = false) }
                }
            }
        }
    }

    fun unsubscribe(threadId: String) {
        viewModelScope.launch {
            settingsDataStore.removePinnedFeedThread(LOCAL_PINNED_FOLDER_KEY, threadId)
            bookmarkRepository.removeBookmark(threadId)
        }
    }

    fun togglePinThread(folderId: String?, threadId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val pinned = settingsDataStore.togglePinnedFeedThread(feedPinnedFolderKey(folderId), threadId)
            onResult(pinned)
        }
    }

    /** 删除单个离线串（同时取消本地收藏、清离线 JSON 与图片）。 */
    fun deleteOffline(threadId: String) {
        viewModelScope.launch {
            settingsDataStore.removePinnedFeedThread(LOCAL_PINNED_FOLDER_KEY, threadId)
            offlineThreadRepository.deleteOfflineThread(threadId)
            bookmarkRepository.removeBookmark(threadId)
        }
    }

    /** 重新拉取最新页（复用整串离线下载，已缓存页/图按 key 覆盖或跳过）。 */
    val offlineTransfers get() = offlineThreadRepository.offlineTransfers

    fun updateOffline(
        summary: com.mioo.dao.data.local.OfflineThreadSummary,
        onResult: (String) -> Unit
    ) {
        val id = summary.threadId
        if (offlineTransfers.value[id]?.let { it.error == null } == true) return
        viewModelScope.launch {
            offlineThreadRepository.downloadFullThread(id).collect { response ->
                onResult(
                    when (response) {
                        is XdResponse.Success -> response.data.completionMessage()
                        is XdResponse.Error -> "更新失败: ${response.message}"
                    }
                )
            }
        }
    }

    fun toggleFolderNotifyEnabled(folderId: String?) {
        if (folderId == null) {
            settingsRepository.updateLocalBookmarksNotifyEnabled(!localBookmarksNotifyEnabled.value)
        } else {
            val current = _uiState.value.feedFolders.firstOrNull { it.uuid == folderId }?.notifyEnabled ?: true
            settingsRepository.updateFeedFolderNotifyEnabled(folderId, !current)
        }
    }

    fun updateThreadNotifyMode(
        threadId: String,
        mode: Int,
        title: String?,
        poUserHash: String,
        replyCount: Int
    ) {
        viewModelScope.launch {
            subscriptionWatchRepository.setThreadNotifyMode(
                threadId = threadId,
                mode = mode,
                title = title,
                poUserHash = poUserHash,
                replyCount = replyCount
            )
        }
    }

    fun refreshRemote() {
        _uiState.value.selectedFolderId?.let { loadRemoteFeed(it) }
    }
}
