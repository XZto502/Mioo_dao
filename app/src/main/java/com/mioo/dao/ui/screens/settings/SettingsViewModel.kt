package com.mioo.dao.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mioo.dao.data.model.CreatorReplyStyle
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.data.repository.BackupRepository
import com.mioo.dao.data.repository.ForumRepository
import com.mioo.dao.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.model.GithubRelease
import com.mioo.dao.utils.FontStore
import javax.inject.Inject

import com.mioo.dao.data.local.HistoryEntity
import com.mioo.dao.data.repository.BookmarkRepository
import com.mioo.dao.data.repository.HistoryRepository
import com.mioo.dao.data.repository.ThreadRepository
import com.mioo.dao.data.repository.UpdateRepository
import kotlinx.coroutines.launch

/** Minimal slice for ThreadScreen — avoids recomposing on theme/font/etc. changes. */
@Immutable
data class ThreadScreenSettings(
    val cookiesList: List<String> = emptyList(),
    val selectedCookieIndex: Int = 0,
    val cookieNotes: Map<String, String> = emptyMap(),
    val confirmCookieBeforeSend: Boolean = false,
    val blockedThreads: List<String> = emptyList(),
    val quoteAutoDisplayEnabled: Boolean = true,
    val diceBadgesEnabled: Boolean = true,
    val inlineFreeCopyEnabled: Boolean = false,
    val enableCreatorMode: Boolean = false,
    val creatorReplyStyle: CreatorReplyStyle = CreatorReplyStyle.FULLSCREEN,
    val replyBarAutoHide: Boolean = true
)

/** Minimal slice for ForumScreen — pins + compose cookies only. */
@Immutable
data class ForumScreenSettings(
    val cookiesList: List<String> = emptyList(),
    val selectedCookieIndex: Int = 0,
    val cookieNotes: Map<String, String> = emptyMap(),
    val confirmCookieBeforeSend: Boolean = false,
    val pinnedForums: List<String> = emptyList(),
    val expandedForumGroups: List<String> = emptyList(),
    val timelineGroupExpanded: Boolean = true,
    val timelineForumFilter: TimelineForumFilter = TimelineForumFilter.NONE,
    val draftBoxEnabled: Boolean = true,
    val inlineFreeCopyEnabled: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val threadRepository: ThreadRepository,
    private val historyRepository: HistoryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val updateRepository: UpdateRepository,
    private val forumRepository: ForumRepository,
    private val backupRepository: BackupRepository,
    private val subscriptionScheduler: com.mioo.dao.notification.SubscriptionScheduler
) : ViewModel() {
    val offlineUpdatePolicy = settingsRepository.offlineUpdatePolicy
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false to true)
    fun updateOfflineAutoUpdate(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.saveOfflineUpdateEnabled(enabled) }
    }
    fun updateOfflineWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { settingsRepository.saveOfflineUpdateWifiOnly(wifiOnly) }
    }

    val thirdPartyConsent = settingsRepository.thirdPartyConsent
    val updateChannel = settingsRepository.updateChannel
    fun setUpdateChannel(channel: com.mioo.dao.utils.UpdateChannel) = settingsRepository.setUpdateChannel(channel)
    val predictiveBackEnabled = settingsRepository.predictiveBackEnabled
    val swipeBackEnabled = settingsRepository.swipeBackEnabled
    val swipeBackDirection = settingsRepository.swipeBackDirection
    val scrollTouchGuardEnabled = settingsRepository.scrollTouchGuardEnabled
    fun setScrollTouchGuardEnabled(enabled: Boolean) = settingsRepository.setScrollTouchGuardEnabled(enabled)

    fun setPredictiveBackEnabled(enabled: Boolean) {
        settingsRepository.setPredictiveBackEnabled(enabled)
    }

    fun setSwipeBackEnabled(enabled: Boolean) {
        settingsRepository.setSwipeBackEnabled(enabled)
    }

    fun setSwipeBackDirection(direction: com.mioo.dao.data.model.SwipeBackDirection) {
        settingsRepository.setSwipeBackDirection(direction)
    }

    val threadTopBarSubtitleMode = settingsRepository.threadTopBarSubtitleMode

    fun updateThreadTopBarSubtitleMode(mode: com.mioo.dao.data.model.ThreadTopBarSubtitleMode) {
        settingsRepository.setThreadTopBarSubtitleMode(mode)
    }

    val uiStyle = settingsRepository.uiStyle

    fun updateUiStyle(style: com.mioo.dao.data.model.UiStyle) {
        settingsRepository.setUiStyle(style)
    }
    val shareCardBrandingDefault = settingsRepository.shareCardBrandingDefault

    fun updateThirdPartyServices(allowed: Boolean) {
        viewModelScope.launch { settingsRepository.saveThirdPartyConsent(allowed) }
    }

    val forumPreviewLines: StateFlow<Int> = settingsRepository.forumPreviewLines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10)

    fun updateCreatorMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.saveCreatorMode(enabled) }
    }

    fun updateCreatorReplyStyle(style: CreatorReplyStyle) {
        viewModelScope.launch { settingsRepository.saveCreatorReplyStyle(style) }
    }

    fun updateReplyBarAutoHide(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.saveReplyBarAutoHide(enabled) }
    }

    fun updateForumPreviewLines(lines: Int) = settingsRepository.updateForumPreviewLines(lines)

    val settingsState: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserSettings()
        )

    val threadScreenSettings: StateFlow<ThreadScreenSettings> = settingsRepository.settings
        .map {
            ThreadScreenSettings(
                cookiesList = it.cookiesList,
                selectedCookieIndex = it.selectedCookieIndex,
                cookieNotes = it.cookieNotes,
                confirmCookieBeforeSend = it.confirmCookieBeforeSend,
                blockedThreads = it.blockedThreads,
                quoteAutoDisplayEnabled = it.quoteAutoDisplayEnabled,
                enableCreatorMode = it.enableCreatorMode,
                creatorReplyStyle = it.creatorReplyStyle,
                replyBarAutoHide = it.replyBarAutoHide,
                diceBadgesEnabled = it.diceBadgesEnabled,
                inlineFreeCopyEnabled = it.inlineFreeCopyEnabled
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThreadScreenSettings()
        )

    private fun UserSettings.toForumScreenSettings(): ForumScreenSettings =
        ForumScreenSettings(
            cookiesList = cookiesList,
            selectedCookieIndex = selectedCookieIndex,
            cookieNotes = cookieNotes,
            confirmCookieBeforeSend = confirmCookieBeforeSend,
            pinnedForums = pinnedForums,
            expandedForumGroups = expandedForumGroups,
            timelineGroupExpanded = timelineGroupExpanded,
            timelineForumFilter = timelineForumFilter,
            draftBoxEnabled = draftBoxEnabled,
            inlineFreeCopyEnabled = inlineFreeCopyEnabled
        )

    val forumScreenSettings: StateFlow<ForumScreenSettings> = settingsRepository.settings
        .map { it.toForumScreenSettings() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = settingsRepository.settings.value.toForumScreenSettings()
        )

    private var newThreadDraftJob: Job? = null
    private companion object {
        const val NEW_THREAD_DRAFT_DEBOUNCE_MS = 400L
    }

    val historyState: StateFlow<List<HistoryEntity>> = historyRepository.getHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }

    fun updateCookie(cookie: String) {
        settingsRepository.updateCookie(cookie)
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        settingsRepository.updateThemeMode(themeMode)
    }

    fun updateThemeScheduleEnabled(enabled: Boolean) {
        settingsRepository.updateThemeScheduleEnabled(enabled)
    }

    fun updateThemeSchedule(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        settingsRepository.updateThemeSchedule(startHour, startMinute, endHour, endMinute)
    }

    fun updateFontSize(scale: Float) {
        settingsRepository.updateFontSizeScale(scale)
    }

    fun updateLineHeight(scale: Float) {
        settingsRepository.updateLineHeightScale(scale)
    }

    private val _fontsState = MutableStateFlow<List<String>>(emptyList())
    val fontsState: StateFlow<List<String>> = _fontsState.asStateFlow()

    fun refreshFonts(context: android.content.Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _fontsState.value = withContext(Dispatchers.IO) {
                FontStore.list(appContext).map { it.name }
            }
        }
    }

    /** 导入字体文件，在 IO 线程复制并在主线程通过回调返回结果。 */
    fun importFont(
        context: android.content.Context,
        uri: android.net.Uri,
        onResult: (Boolean) -> Unit = {}
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                FontStore.import(appContext, uri)
            }
            if (name != null) {
                _fontsState.value = withContext(Dispatchers.IO) {
                    FontStore.list(appContext).map { it.name }
                }
            }
            onResult(name != null)
        }
    }

    /** 删除字体；若正被中文/英文槽位使用则同时清空该槽位。 */
    fun deleteFont(context: android.content.Context, name: String) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                FontStore.delete(appContext, name)
                FontStore.list(appContext).map { it.name }
            }
            _fontsState.value = updated
            val s = settingsState.value
            if (s.chineseFont == name) settingsRepository.updateChineseFont("")
            if (s.englishFont == name) settingsRepository.updateEnglishFont("")
        }
    }

    fun updateChineseFont(name: String) {
        settingsRepository.updateChineseFont(name)
    }

    fun updateGlobalFont(name: String) {
        settingsRepository.updateGlobalFont(name)
    }

    fun updateEnglishFont(name: String) {
        settingsRepository.updateEnglishFont(name)
    }

    fun updateThemeColor(color: String) {
        settingsRepository.updateThemeColor(color)
    }

    fun addCookie(cookie: String) {
        settingsRepository.addCookie(cookie)
    }

    fun selectCookie(index: Int) {
        settingsRepository.selectCookieIndex(index)
    }

    fun deleteCookie(cookie: String) {
        settingsRepository.deleteCookie(cookie)
    }

    fun setCookieNote(cookie: String, note: String) {
        settingsRepository.setCookieNote(cookie, note)
    }

    fun exportCookiesJson(): String = settingsRepository.exportCookiesJson()

    fun importCookiesJson(json: String): Int = settingsRepository.importCookiesJson(json)

    suspend fun buildBackup(sections: Set<String>): String =
        backupRepository.exportBackup(sections)

    suspend fun restoreBackup(json: String): BackupRepository.ImportResult =
        backupRepository.importBackup(json)

    fun updateAuthCookie(authCookie: String) {
        settingsRepository.updateAuthCookie(authCookie)
    }

    fun addFeedFolder(name: String, uuid: String, notifyEnabled: Boolean = true) {
        settingsRepository.addFeedFolder(com.mioo.dao.data.model.FeedFolder(name, uuid, notifyEnabled))
    }

    fun updateFeedFolder(oldUuid: String, name: String, uuid: String, notifyEnabled: Boolean = true) {
        settingsRepository.updateFeedFolder(oldUuid, com.mioo.dao.data.model.FeedFolder(name, uuid, notifyEnabled))
    }

    fun updateFeedFolderNotifyEnabled(uuid: String, enabled: Boolean) {
        settingsRepository.updateFeedFolderNotifyEnabled(uuid, enabled)
    }

    fun updateLocalBookmarksNotifyEnabled(enabled: Boolean) {
        settingsRepository.updateLocalBookmarksNotifyEnabled(enabled)
    }

    fun removeFeedFolder(uuid: String) {
        settingsRepository.removeFeedFolder(uuid)
    }

    val defaultFeedFolderUuid: StateFlow<String?> = settingsRepository.defaultFeedFolderFlow
        .map { it.ifBlank { null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setDefaultFeedFolder(uuid: String?) {
        settingsRepository.updateDefaultFeedFolder(uuid)
    }

    fun addBlockedThread(threadId: String) {
        settingsRepository.addBlockedThread(threadId)
    }

    fun removeBlockedThread(threadId: String) {
        settingsRepository.removeBlockedThread(threadId)
    }

    fun addBlockedUser(userHash: String) {
        settingsRepository.addBlockedUser(userHash)
    }

    fun removeBlockedUser(userHash: String) {
        settingsRepository.removeBlockedUser(userHash)
    }



    fun togglePinForum(forumId: String) {
        settingsRepository.togglePinForum(forumId)
    }

    fun toggleForumGroupExpand(groupId: String) {
        settingsRepository.toggleForumGroupExpand(groupId)
    }

    fun addBlockedKeyword(keyword: String) {
        settingsRepository.addBlockedKeyword(keyword)
    }

    fun removeBlockedKeyword(keyword: String) {
        settingsRepository.removeBlockedKeyword(keyword)
    }

    private val _forumGroups = MutableStateFlow<List<ForumGroup>>(emptyList())
    val forumGroups: StateFlow<List<ForumGroup>> = _forumGroups.asStateFlow()

    fun ensureForumGroupsLoaded(forceRefresh: Boolean = false) {
        if (!forceRefresh && _forumGroups.value.isNotEmpty()) return
        viewModelScope.launch {
            if (!forceRefresh) {
                val cached = runCatching { forumRepository.getCachedForumList() }.getOrNull()
                if (!cached.isNullOrEmpty()) {
                    _forumGroups.value = cached
                    return@launch
                }
            }
            forumRepository.getForumList().collect { response ->
                if (response is XdResponse.Success) {
                    _forumGroups.value = response.data
                }
            }
        }
    }

    fun updateTimelineForumFilter(filter: TimelineForumFilter) {
        settingsRepository.updateTimelineForumFilter(filter)
    }

    fun hideBoardFromTimeline(forumId: String) {
        settingsRepository.hideBoardFromTimeline(forumId)
    }

    suspend fun getNewThreadDraft(): String {
        return settingsRepository.getNewThreadDraft()
    }

    /** Debounced draft write — safe to call every keystroke. */
    fun saveNewThreadDraft(draft: String) {
        newThreadDraftJob?.cancel()
        newThreadDraftJob = viewModelScope.launch {
            delay(NEW_THREAD_DRAFT_DEBOUNCE_MS)
            settingsRepository.saveNewThreadDraft(draft)
        }
    }

    /** Immediate clear/flush (submit success or explicit discard). */
    fun clearNewThreadDraft() {
        newThreadDraftJob?.cancel()
        viewModelScope.launch {
            settingsRepository.saveNewThreadDraft("")
        }
    }

    private val _cacheSizeState = MutableStateFlow("0.0 KB")
    val cacheSizeState: StateFlow<String> = _cacheSizeState.asStateFlow()

    private val _imageCacheSizeState = MutableStateFlow("0.00 B")
    val imageCacheSizeState: StateFlow<String> = _imageCacheSizeState.asStateFlow()

    private val _preloadProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val preloadProgressState: StateFlow<Pair<Int, Int>?> = _preloadProgress.asStateFlow()

    private val _isPreloading = MutableStateFlow(false)
    val isPreloadingState: StateFlow<Boolean> = _isPreloading.asStateFlow()

    init {
        updateCacheSize()
    }

    fun updateCacheSize() {
        viewModelScope.launch {
            threadRepository.getCacheSize().collect { size ->
                _cacheSizeState.value = size
            }
        }
    }

    fun updateImageCacheSize(context: android.content.Context) {
        viewModelScope.launch {
            _imageCacheSizeState.value = com.mioo.dao.utils.StorageUtil.getImageDiskCacheSizeFormatted(context)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            threadRepository.clearCache().collect { response ->
                if (response is XdResponse.Success) {
                    updateCacheSize()
                }
            }
        }
    }

    fun clearImageCache(context: android.content.Context) {
        viewModelScope.launch {
            com.mioo.dao.utils.StorageUtil.clearImageCache(context)
            updateImageCacheSize(context)
        }
    }

    fun preloadBookmarks() {
        if (_isPreloading.value) return
        _isPreloading.value = true
        viewModelScope.launch {
            bookmarkRepository.preloadBookmarks { current, total ->
                _preloadProgress.value = Pair(current, total)
            }.collect { response ->
                _isPreloading.value = false
                _preloadProgress.value = null
                updateCacheSize()
            }
        }
    }

    fun updateSmartPreloadMode(mode: String) {
        settingsRepository.updateSmartPreloadMode(mode)
    }

    fun updatePreloadCount(count: Int) {
        settingsRepository.updatePreloadCount(count)
    }

    fun updateSubscriptionNotifications(enabled: Boolean) {
        settingsRepository.updateSubscriptionNotifications(enabled)
    }

    fun updateNotificationIntervalMinutes(minutes: Int) {
        settingsRepository.updateNotificationIntervalMinutes(minutes)
    }

    val subscriptionQuietHours: StateFlow<Boolean> = settingsRepository.subscriptionQuietHours
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val subscriptionQuietHoursConfig: StateFlow<com.mioo.dao.data.local.SubscriptionQuietHoursConfig> =
        settingsRepository.subscriptionQuietHoursConfig
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                com.mioo.dao.data.local.SubscriptionQuietHoursConfig()
            )

    val subscriptionCheckStatus: StateFlow<com.mioo.dao.data.local.SubscriptionCheckStatus> =
        settingsRepository.subscriptionCheckStatus
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                com.mioo.dao.data.local.SubscriptionCheckStatus()
            )

    fun updateSubscriptionQuietHours(enabled: Boolean) {
        settingsRepository.updateSubscriptionQuietHours(enabled)
    }

    fun updateSubscriptionQuietHoursRange(
        startHour: Int,
        endHour: Int,
        startMinute: Int = 0,
        endMinute: Int = 0
    ) {
        settingsRepository.updateSubscriptionQuietHoursRange(startHour, endHour, startMinute, endMinute)
    }

    private var lastManualCheckAtMs = 0L

    fun runSubscriptionCheckNow(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (lastManualCheckAtMs != 0L && now - lastManualCheckAtMs < 60_000L) {
            return false
        }
        lastManualCheckAtMs = now
        subscriptionScheduler.runOnceNow(force = true)
        return true
    }

    fun updateGlassEffectEnabled(enabled: Boolean) {
        settingsRepository.updateGlassEffectEnabled(enabled)
    }

    fun updateDiceBadgesEnabled(enabled: Boolean) {
        settingsRepository.updateDiceBadgesEnabled(enabled)
    }

    fun updateInlineFreeCopyEnabled(enabled: Boolean) {
        settingsRepository.updateInlineFreeCopyEnabled(enabled)
    }

    fun setShowShareCardBranding(enabled: Boolean) {
        settingsRepository.setShowShareCardBranding(enabled)
    }

    fun updateConfirmCookieBeforeSend(enabled: Boolean) {
        settingsRepository.updateConfirmCookieBeforeSend(enabled)
    }

    fun updateDraftBoxEnabled(enabled: Boolean) {
        settingsRepository.updateDraftBoxEnabled(enabled)
    }

    fun updateQuoteAutoDisplay(enabled: Boolean) {
        settingsRepository.updateQuoteAutoDisplay(enabled)
    }

    fun updateNetworkCompatibility(enabled: Boolean) {
        settingsRepository.updateNetworkCompatibility(enabled)
    }

    fun updateDataSaverEnabled(enabled: Boolean) {
        settingsRepository.updateDataSaverEnabled(enabled)
    }

    fun updateCacheLimitMb(mb: Int) {
        settingsRepository.updateCacheLimitMb(mb)
    }

    fun checkUpdate(onResult: (XdResponse<GithubRelease>) -> Unit) {
        viewModelScope.launch {
            updateRepository.checkLatestRelease().collect { response ->
                onResult(response)
            }
        }
    }
}
