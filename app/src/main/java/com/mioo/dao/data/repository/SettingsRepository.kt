package com.mioo.dao.data.repository

import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SettingsJsonMemo
import com.mioo.dao.data.local.StartupThemeBootstrap
import com.mioo.dao.data.local.ThirdPartyConsent
import com.mioo.dao.data.local.decodeUserSettings
import com.mioo.dao.data.model.NovelReaderSettings
import com.mioo.dao.data.model.SwipeBackDirection
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.data.model.ThreadTopBarSubtitleMode
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val subscriptionWatchRepository: dagger.Lazy<SubscriptionWatchRepository>,
    private val cloudFeedRepository: dagger.Lazy<CloudFeedRepository>,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context
) {
    val headerImageSettings = settingsDataStore.headerImageSettings
    suspend fun saveHeaderImagePath(path: String) = settingsDataStore.saveHeaderImagePath(path)
    suspend fun saveHeaderImageAlpha(alpha: Float) = settingsDataStore.saveHeaderImageAlpha(alpha)
    suspend fun saveHeaderApplyToThread(enabled: Boolean) = settingsDataStore.saveHeaderApplyToThread(enabled)
    val offlineUpdatePolicy = settingsDataStore.offlineUpdatePolicy
    suspend fun saveOfflineUpdateEnabled(enabled: Boolean) = settingsDataStore.saveOfflineUpdateEnabled(enabled)
    suspend fun saveOfflineUpdateWifiOnly(wifiOnly: Boolean) = settingsDataStore.saveOfflineUpdateWifiOnly(wifiOnly)
    // SupervisorJob: without it one failed write (e.g. DataStore IOException)
    // cancels the scope root and every later settings write becomes a silent no-op.
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMemo = SettingsJsonMemo()

    /** Synchronous lightweight snapshot read from SharedPreferences for Frame 1 theming. */
    val startupBootstrap: StartupThemeBootstrap = settingsDataStore.readStartupBootstrap()

    private val _scrollTouchGuardEnabled = MutableStateFlow(false)
    val scrollTouchGuardEnabled: StateFlow<Boolean> = _scrollTouchGuardEnabled.asStateFlow()
    fun setScrollTouchGuardEnabled(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.saveScrollTouchGuard(enabled) }
    }

    private val _updateChannel = MutableStateFlow(com.mioo.dao.utils.UpdateChannel.STABLE)
    val updateChannel: StateFlow<com.mioo.dao.utils.UpdateChannel> = _updateChannel.asStateFlow()
    fun setUpdateChannel(channel: com.mioo.dao.utils.UpdateChannel) {
        repositoryScope.launch { settingsDataStore.saveUpdateChannel(channel) }
    }

    private val _predictiveBackEnabled = MutableStateFlow(false)
    val predictiveBackEnabled: StateFlow<Boolean> = _predictiveBackEnabled.asStateFlow()
    fun setPredictiveBackEnabled(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.savePredictiveBack(enabled) }
    }

    private val _swipeBackEnabled = MutableStateFlow(true)
    val swipeBackEnabled: StateFlow<Boolean> = _swipeBackEnabled.asStateFlow()
    fun setSwipeBackEnabled(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.saveSwipeBackEnabled(enabled) }
    }

    private val _swipeBackDirection = MutableStateFlow(SwipeBackDirection.RIGHT)
    val swipeBackDirection: StateFlow<SwipeBackDirection> = _swipeBackDirection.asStateFlow()
    fun setSwipeBackDirection(direction: SwipeBackDirection) {
        repositoryScope.launch { settingsDataStore.saveSwipeBackDirection(direction) }
    }

    private val _threadTopBarSubtitleMode = MutableStateFlow(ThreadTopBarSubtitleMode.FORUM_NAME)
    val threadTopBarSubtitleMode: StateFlow<ThreadTopBarSubtitleMode> = _threadTopBarSubtitleMode.asStateFlow()
    fun setThreadTopBarSubtitleMode(mode: ThreadTopBarSubtitleMode) {
        repositoryScope.launch { settingsDataStore.saveThreadTopBarSubtitleMode(mode) }
    }

    private val _uiStyle = MutableStateFlow(startupBootstrap.uiStyle)
    val uiStyle: StateFlow<UiStyle> = _uiStyle.asStateFlow()
    fun setUiStyle(style: UiStyle) {
        repositoryScope.launch { settingsDataStore.saveUiStyle(style) }
    }

    private val _novelReaderSettings = MutableStateFlow(NovelReaderSettings())
    val novelReaderSettings: StateFlow<NovelReaderSettings> = _novelReaderSettings.asStateFlow()
    private val novelReaderDebouncer = NovelReaderSettingsDebouncer(
        scope = repositoryScope,
        delayMs = 300L,
        save = { settingsDataStore.saveNovelReaderSettings(it) }
    )
    fun updateNovelReaderSettings(settings: NovelReaderSettings) {
        val normalized = settings.normalized()
        _novelReaderSettings.value = normalized
        novelReaderDebouncer.schedule(normalized)
    }

    private val _thirdPartyConsent = MutableStateFlow<ThirdPartyConsent?>(null)
    val thirdPartyConsent: StateFlow<ThirdPartyConsent?> = _thirdPartyConsent.asStateFlow()
    suspend fun saveThirdPartyConsent(allowed: Boolean) = settingsDataStore.saveThirdPartyConsent(allowed)

    private val _shareCardBrandingDefault = MutableStateFlow<Boolean?>(null)
    val shareCardBrandingDefault: StateFlow<Boolean?> = _shareCardBrandingDefault.asStateFlow()

    val forumPreviewLines = settingsDataStore.forumPreviewLinesFlow

    fun updateForumPreviewLines(lines: Int) {
        repositoryScope.launch { settingsDataStore.saveForumPreviewLines(lines) }
    }

    private val _settings = MutableStateFlow(
        UserSettings(
            themeMode = startupBootstrap.themeMode,
            themeColor = startupBootstrap.themeColor,
            fontSizeScale = startupBootstrap.fontSizeScale,
            lineHeightScale = startupBootstrap.lineHeightScale,
            chineseFont = startupBootstrap.chineseFont,
            englishFont = startupBootstrap.englishFont,
            dataSaverEnabled = startupBootstrap.dataSaverEnabled,
            glassEffectEnabled = startupBootstrap.glassEffectEnabled
        )
    )
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    init {
        repositoryScope.launch {
            val novelDecodeMemo = NovelReaderSettingsDecodeMemo()
            settingsDataStore.rawPreferencesFlow.collect { prefs ->
                settingsDataStore.syncStartupBootstrap(prefs)
                _scrollTouchGuardEnabled.value = settingsDataStore.decodeScrollTouchGuard(prefs)
                _updateChannel.value = settingsDataStore.decodeUpdateChannel(prefs)
                _predictiveBackEnabled.value = settingsDataStore.decodePredictiveBack(prefs)
                _swipeBackEnabled.value = settingsDataStore.decodeSwipeBackEnabled(prefs)
                _swipeBackDirection.value = settingsDataStore.decodeSwipeBackDirection(prefs)
                _threadTopBarSubtitleMode.value = settingsDataStore.decodeThreadTopBarSubtitleMode(prefs)
                _uiStyle.value = settingsDataStore.decodeUiStyle(prefs)
                novelDecodeMemo.decodeIfChanged(prefs[SettingsDataStore.KEY_NOVEL_READER_SETTINGS]) {
                    settingsDataStore.decodeNovelReaderSettings(prefs)
                }?.let { decoded ->
                    _novelReaderSettings.value = decoded
                }
                _thirdPartyConsent.value = settingsDataStore.decodeThirdPartyConsent(prefs)
                _shareCardBrandingDefault.value = settingsDataStore.decodeShareCardBranding(prefs)
                _settings.value = decodeUserSettings(prefs, jsonMemo)
            }
        }
    }

    fun updateSmartPreloadMode(mode: String) {
        repositoryScope.launch {
            settingsDataStore.saveSmartPreloadMode(mode)
        }
    }

    fun updateSubscriptionNotifications(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveSubscriptionNotifications(enabled)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    fun updateLocalBookmarksNotifyEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveLocalBookmarksNotifyEnabled(enabled)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    fun updateNotificationIntervalMinutes(minutes: Int) {
        repositoryScope.launch {
            settingsDataStore.saveNotificationIntervalMinutes(minutes)
            subscriptionWatchRepository.get().clampWatchNextCheckAt(minutes)
        }
    }

    val subscriptionQuietHours = settingsDataStore.subscriptionQuietHoursFlow
    val subscriptionQuietHoursConfig = settingsDataStore.subscriptionQuietHoursConfigFlow
    val subscriptionCheckStatus = settingsDataStore.subscriptionCheckStatusFlow

    fun updateSubscriptionQuietHours(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveSubscriptionQuietHours(enabled)
        }
    }

    fun updateSubscriptionQuietHoursRange(
        startHour: Int,
        endHour: Int,
        startMinute: Int = 0,
        endMinute: Int = 0
    ) {
        repositoryScope.launch {
            settingsDataStore.saveSubscriptionQuietHoursRange(startHour, endHour, startMinute, endMinute)
        }
    }

    fun updateGlassEffectEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveGlassEffectEnabled(enabled)
        }
    }

    fun updateDiceBadgesEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveDiceBadgesEnabled(enabled)
        }
    }

    fun updateInlineFreeCopyEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveInlineFreeCopyEnabled(enabled)
        }
    }

    fun updateErrorFumoEasterEggEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveErrorFumoEasterEggEnabled(enabled)
        }
    }

    fun recordSeenFumoCode(code: Int) {
        repositoryScope.launch {
            settingsDataStore.recordSeenFumoCode(code)
        }
    }

    fun setShowShareCardBranding(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.setShowShareCardBranding(enabled) }
    }

    fun updateConfirmCookieBeforeSend(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.saveConfirmCookieBeforeSend(enabled) }
    }

    suspend fun saveCreatorMode(enabled: Boolean) = settingsDataStore.saveCreatorMode(enabled)

    suspend fun saveCreatorReplyStyle(style: com.mioo.dao.data.model.CreatorReplyStyle) =
        settingsDataStore.saveCreatorReplyStyle(style)

    suspend fun saveReplyBarAutoHide(enabled: Boolean) = settingsDataStore.saveReplyBarAutoHide(enabled)

    fun updateDraftBoxEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveDraftBoxEnabled(enabled)
        }
    }

    fun updateQuoteAutoDisplay(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveQuoteAutoDisplay(enabled)
        }
    }

    fun updateNetworkCompatibility(enabled: Boolean) {
        repositoryScope.launch { settingsDataStore.saveNetworkCompatibility(enabled) }
    }

    fun updateDataSaverEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveDataSaverEnabled(enabled)
        }
    }

    fun updateCacheLimitMb(mb: Int) {
        repositoryScope.launch {
            settingsDataStore.saveCacheLimitMb(mb)
        }
    }

    fun updatePreloadCount(count: Int) {
        repositoryScope.launch {
            settingsDataStore.savePreloadCount(count)
        }
    }

    fun updateCookie(cookie: String) {
        repositoryScope.launch {
            settingsDataStore.saveUserHash(cookie)
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        repositoryScope.launch {
            settingsDataStore.saveThemeScheduleEnabled(false)
            settingsDataStore.saveThemeMode(themeMode.name)
            settingsDataStore.saveDarkMode(themeMode == ThemeMode.DARK)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(
                context,
                forcePreviewPublish = true
            )
        }
    }

    fun updateThemeScheduleEnabled(enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.saveThemeScheduleEnabled(enabled)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(
                context,
                forcePreviewPublish = true
            )
        }
    }

    fun updateThemeSchedule(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        repositoryScope.launch {
            settingsDataStore.saveThemeSchedule(startHour, startMinute, endHour, endMinute)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(
                context,
                forcePreviewPublish = true
            )
        }
    }

    fun updateFontSizeScale(scale: Float) {
        repositoryScope.launch {
            settingsDataStore.saveFontSizeScale(scale)
        }
    }

    fun updateLineHeightScale(scale: Float) {
        repositoryScope.launch {
            settingsDataStore.saveLineHeightScale(scale)
        }
    }

    fun updateChineseFont(name: String) {
        repositoryScope.launch {
            settingsDataStore.saveChineseFont(name)
        }
    }

    fun updateGlobalFont(name: String) {
        repositoryScope.launch { settingsDataStore.saveGlobalFont(name) }
    }

    fun updateEnglishFont(name: String) {
        repositoryScope.launch {
            settingsDataStore.saveEnglishFont(name)
        }
    }

    fun updateThemeColor(color: String) {
        repositoryScope.launch {
            settingsDataStore.saveThemeColor(color)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(
                context,
                forcePreviewPublish = true
            )
        }
    }

    fun addCookie(cookie: String) {
        repositoryScope.launch {
            settingsDataStore.changeCookie(cookie, remove = false)
        }
    }

    suspend fun upsertImportedCookies(
        cookies: List<String>,
        selectTargetHash: String? = null
    ): SettingsDataStore.CookieImportSummary =
        settingsDataStore.upsertImportedCookies(cookies, selectTargetHash)

    suspend fun selectCookieByHash(targetHash: String): Boolean {
        val normalized = targetHash.trim()
        if (normalized.isEmpty()) return false
        val index = settings.value.cookiesList.indexOfFirst {
            com.mioo.dao.ui.screens.usersystem.extractCookieHashPure(it) == normalized
        }
        if (index < 0) return false
        settingsDataStore.selectCookie(index)
        return true
    }

    fun selectCookieIndex(index: Int) {
        repositoryScope.launch {
            settingsDataStore.selectCookie(index)
        }
    }

    suspend fun getThreadCookie(threadId: String): String? =
        settingsDataStore.getThreadCookie(threadId)

    /** 串 → 骰点高亮规则（null = 未设置，调用方回退智能模式）。 */
    suspend fun getThreadDicePreset(threadId: String): com.mioo.dao.utils.DiceRulePreset? =
        settingsDataStore.getThreadDicePreset(threadId)

    fun saveThreadDicePreset(threadId: String, preset: com.mioo.dao.utils.DiceRulePreset) {
        repositoryScope.launch {
            settingsDataStore.saveThreadDicePreset(threadId, preset)
        }
    }

    fun saveThreadCookie(threadId: String, cookie: String) {
        repositoryScope.launch {
            settingsDataStore.saveThreadCookie(threadId, cookie)
        }
    }

    fun deleteCookie(cookie: String) {
        repositoryScope.launch {
            settingsDataStore.changeCookie(cookie, remove = true)
        }
    }

    fun setCookieNote(cookie: String, note: String) {
        repositoryScope.launch {
            settingsDataStore.updateCookieNote(cookie, note)
        }
    }

    fun updateAuthCookie(authCookie: String) {
        repositoryScope.launch {
            settingsDataStore.saveAuthCookie(authCookie)
        }
    }

    fun addFeedFolder(folder: com.mioo.dao.data.model.FeedFolder) {
        repositoryScope.launch {
            settingsDataStore.changeFeedFolder(null, folder)
        }
    }

    fun updateFeedFolder(oldUuid: String, folder: com.mioo.dao.data.model.FeedFolder) {
        repositoryScope.launch {
            settingsDataStore.changeFeedFolder(oldUuid, folder)
            cloudFeedRepository.get().clearRemovedCloudFolder(oldUuid)
        }
    }

    fun removeFeedFolder(uuid: String) {
        repositoryScope.launch {
            settingsDataStore.changeFeedFolder(uuid, null)
            cloudFeedRepository.get().clearRemovedCloudFolder(uuid)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    fun updateFeedFolderNotifyEnabled(uuid: String, enabled: Boolean) {
        repositoryScope.launch {
            settingsDataStore.setFeedFolderNotifyEnabled(uuid, enabled)
            com.mioo.dao.notification.SubscriptionWidgetProvider.requestUpdate(context)
        }
    }

    val defaultFeedFolderFlow: kotlinx.coroutines.flow.Flow<String> get() = settingsDataStore.defaultFeedFolderFlow

    fun updateDefaultFeedFolder(uuid: String?) {
        repositoryScope.launch {
            settingsDataStore.saveDefaultFeedFolder(uuid)
        }
    }

    fun addBlockedThread(threadId: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_THREADS) { if (threadId !in it) it.add(threadId) }
        }
    }

    fun removeBlockedThread(threadId: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_THREADS) { it.remove(threadId) }
        }
    }

    fun addBlockedUser(userHash: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_USERS) { if (userHash !in it) it.add(userHash) }
        }
    }

    fun removeBlockedUser(userHash: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_USERS) { it.remove(userHash) }
        }
    }

    fun togglePinForum(forumId: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_PINNED_FORUMS) { if (!it.remove(forumId)) it.add(forumId) }
        }
    }

    fun toggleForumGroupExpand(groupId: String) {
        repositoryScope.launch {
            if (groupId == com.mioo.dao.data.model.TIMELINE_GROUP_ID) {
                settingsDataStore.toggleTimelineGroupExpanded()
            } else {
                settingsDataStore.updateStringList(SettingsDataStore.KEY_EXPANDED_FORUM_GROUPS) { if (!it.remove(groupId)) it.add(groupId) }
            }
        }
    }

    fun addBlockedKeyword(keyword: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_KEYWORDS) { if (keyword.isNotBlank() && keyword !in it) it.add(keyword) }
        }
    }

    fun removeBlockedKeyword(keyword: String) {
        repositoryScope.launch {
            settingsDataStore.updateStringList(SettingsDataStore.KEY_BLOCKED_KEYWORDS) { it.remove(keyword) }
        }
    }

    fun updateTimelineForumFilter(filter: TimelineForumFilter) {
        repositoryScope.launch {
            settingsDataStore.saveTimelineForumFilter(filter)
        }
    }

    fun hideBoardFromTimeline(forumId: String) {
        repositoryScope.launch {
            settingsDataStore.hideBoardFromTimeline(forumId)
        }
    }

    suspend fun getThreadDraft(threadId: String): String {
        return settingsDataStore.getThreadDraft(threadId)
    }

    suspend fun saveThreadDraft(threadId: String, draft: String) {
        settingsDataStore.saveThreadDraft(threadId, draft)
    }

    suspend fun getNewThreadDraft(): String {
        return settingsDataStore.getNewThreadDraft()
    }

    suspend fun saveNewThreadDraft(draft: String) {
        settingsDataStore.saveNewThreadDraft(draft)
    }

    /** Export cookies + notes + auth as JSON for backup. */
    fun exportCookiesJson(): String {
        val s = settings.value
        val root = JSONObject()
        root.put("version", 1)
        root.put("selectedCookieIndex", s.selectedCookieIndex)
        root.put("authCookie", s.authCookie)
        val cookiesArr = JSONArray()
        s.cookiesList.forEach { cookiesArr.put(it) }
        root.put("cookies", cookiesArr)
        val notesObj = JSONObject()
        s.cookieNotes.forEach { (k, v) -> notesObj.put(k, v) }
        root.put("cookieNotes", notesObj)
        return root.toString(2)
    }

    /**
     * Import cookies package. Returns number of cookies imported.
     */
    fun importCookiesJson(json: String): Int {
        val root = JSONObject(json)
        val arr = root.optJSONArray("cookies") ?: return 0
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val c = arr.optString(i, "")
            if (c.isNotBlank() && c !in list) list.add(c)
        }
        val notesObj = root.optJSONObject("cookieNotes")
        val notes = mutableMapOf<String, String>()
        if (notesObj != null) {
            val keys = notesObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                notes[k] = notesObj.optString(k, "")
            }
        }
        val auth = root.optString("authCookie", "")
        val selected = root.optInt("selectedCookieIndex", 0).coerceIn(0, (list.size - 1).coerceAtLeast(0))

        repositoryScope.launch {
            settingsDataStore.saveCookiesList(list)
            settingsDataStore.saveCookieNotes(notes)
            if (auth.isNotBlank()) {
                settingsDataStore.saveAuthCookie(auth)
            } else if (list.isNotEmpty()) {
                // 导入未带鉴权饼干：默认跟随第一块导入的饼干
                settingsDataStore.saveAuthCookie(list.first())
            }
            if (list.isNotEmpty()) {
                settingsDataStore.saveSelectedCookieIndex(selected)
                settingsDataStore.saveUserHash(list[selected])
            }
        }
        return list.size
    }
}

internal class NovelReaderSettingsDebouncer(
    private val scope: CoroutineScope,
    private val delayMs: Long = 300L,
    private val save: suspend (NovelReaderSettings) -> Unit
) {
    private val lock = Any()
    private var pendingJob: Job? = null

    fun schedule(normalized: NovelReaderSettings) {
        synchronized(lock) {
            pendingJob?.cancel()
            pendingJob = scope.launch {
                delay(delayMs)
                save(normalized)
            }
        }
    }
}

internal class NovelReaderSettingsDecodeMemo {
    private var lastRaw: Any? = UNSET

    fun decodeIfChanged(
        rawValue: String?,
        decode: () -> NovelReaderSettings
    ): NovelReaderSettings? {
        if (lastRaw !== UNSET && lastRaw == rawValue) return null
        lastRaw = rawValue
        return decode()
    }

    private companion object {
        val UNSET = Any()
    }
}
