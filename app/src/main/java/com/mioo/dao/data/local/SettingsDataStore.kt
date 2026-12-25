package com.mioo.dao.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mioo.dao.data.model.CreatorReplyStyle
import com.mioo.dao.data.model.ImageCacheLimit
import com.mioo.dao.data.model.ThemeSchedule
import com.mioo.dao.data.model.ThreadTopBarSubtitleMode
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.model.UiStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mioo_settings",
    corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class CustomKaomoji(val id: String, val text: String, val alias: String = "")
data class HeaderImageSettings(val path: String = "", val alpha: Float = 0.8f, val applyToThread: Boolean = false)

data class QuickInputItem(val id: String, val label: String, val content: String, val cursorOffsetFromEnd: Int = 0)

val defaultQuickInputs = listOf(
    QuickInputItem("corner", "「 」", "「」", 1), QuickInputItem("double", "『 』", "『』", 1),
    QuickInputItem("square", "【 】", "【】", 1), QuickInputItem("dash", "——", "——"),
    QuickInputItem("ellipsis", "……", "……"), QuickInputItem("spoiler", "黑幕", "[h][/h]", 4)
)

data class ThirdPartyConsent(
    val hasShownComplianceDialog: Boolean = false,
    val allowThirdPartyServices: Boolean = false
)

data class SubscriptionCheckStatus(
    val lastCheckAt: Long = 0L,
    val summary: String = "",
    val cooldownUntil: Long = 0L
)

data class SubscriptionQuietHoursConfig(
    val enabled: Boolean = false,
    val startHour: Int = 0,
    val startMinute: Int = 0,
    val endHour: Int = 8,
    val endMinute: Int = 0
)

class SettingsDataStore(private val context: Context) {
    private val safePreferences = context.dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }
    private val headerPathKey = stringPreferencesKey("header_image_path")
    private val headerAlphaKey = floatPreferencesKey("header_image_alpha")
    private val headerThreadKey = booleanPreferencesKey("header_apply_to_thread")
    val headerImageSettings = safePreferences.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { HeaderImageSettings(it[headerPathKey].orEmpty(), (it[headerAlphaKey] ?: 0.8f).coerceIn(0.2f, 1f), it[headerThreadKey] ?: false) }
    suspend fun saveHeaderImagePath(path: String) { context.dataStore.edit { it[headerPathKey] = path } }
    suspend fun saveHeaderImageAlpha(alpha: Float) { context.dataStore.edit { it[headerAlphaKey] = alpha.coerceIn(0.2f, 1f) } }
    suspend fun saveHeaderApplyToThread(enabled: Boolean) { context.dataStore.edit { it[headerThreadKey] = enabled } }
    private val offlineExcludedKey = androidx.datastore.preferences.core.stringSetPreferencesKey("offline_auto_download_excluded")
    val offlineExcludedIds = safePreferences.map { it[offlineExcludedKey].orEmpty().toSet() }
    suspend fun excludeAutomaticOffline(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { it[offlineExcludedKey] = it[offlineExcludedKey].orEmpty() + ids }
    }
    private val scrollTouchGuardKey = booleanPreferencesKey("scroll_touch_guard_enabled")
    val scrollTouchGuardFlow: Flow<Boolean> = safePreferences.map { it[scrollTouchGuardKey] ?: false }
    suspend fun saveScrollTouchGuard(enabled: Boolean) {
        context.dataStore.edit { it[scrollTouchGuardKey] = enabled }
    }

    private val updateChannelKey = stringPreferencesKey("update_channel")
    val updateChannelFlow = safePreferences.map {
        runCatching { com.mioo.dao.utils.UpdateChannel.valueOf((it[updateChannelKey] ?: "stable").uppercase(java.util.Locale.ROOT)) }
            .getOrDefault(com.mioo.dao.utils.UpdateChannel.STABLE)
    }
    suspend fun saveUpdateChannel(channel: com.mioo.dao.utils.UpdateChannel) {
        context.dataStore.edit { it[updateChannelKey] = channel.name.lowercase(java.util.Locale.ROOT) }
    }
    private val offlineAutoUpdateKey = booleanPreferencesKey("offline_auto_update")
    private val offlineWifiOnlyKey = booleanPreferencesKey("offline_update_wifi_only")
    val offlineUpdatePolicy = safePreferences.map {
        (it[offlineAutoUpdateKey] ?: false) to (it[offlineWifiOnlyKey] ?: true)
    }
    suspend fun saveOfflineUpdateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[offlineAutoUpdateKey] = enabled }
    }
    suspend fun saveOfflineUpdateWifiOnly(wifiOnly: Boolean) {
        context.dataStore.edit { it[offlineWifiOnlyKey] = wifiOnly }
    }
    private val quickInputKey = stringPreferencesKey("quick_input_items")
    private fun parseQuickInputs(json: String?): List<QuickInputItem> {
        if (json == null) return defaultQuickInputs
        return runCatching {
            val array = org.json.JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id")
                val content = item.optString("content")
                if (id.isBlank() || content.isBlank()) null else QuickInputItem(id, item.optString("label"), content, item.optInt("offset").coerceIn(0, content.length))
            }
        }.getOrDefault(defaultQuickInputs)
    }
    val quickInputsFlow: Flow<List<QuickInputItem>> = safePreferences.distinctUntilChangedBy { it[quickInputKey] }
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { parseQuickInputs(it[quickInputKey]) }

    suspend fun updateQuickInput(item: QuickInputItem, delete: Boolean = false) {
        context.dataStore.edit { prefs ->
            val items = parseQuickInputs(prefs[quickInputKey]).toMutableList()
            val index = items.indexOfFirst { it.id == item.id }
            if (delete) { if (index >= 0) items.removeAt(index) }
            else if (index >= 0) items[index] = item else items.add(item)
            val json = org.json.JSONArray()
            items.forEach { json.put(org.json.JSONObject().put("id", it.id).put("label", it.label).put("content", it.content).put("offset", it.cursorOffsetFromEnd)) }
            prefs[quickInputKey] = json.toString()
        }
    }
    suspend fun resetQuickInputs() { context.dataStore.edit { it.remove(quickInputKey) } }
    private val predictiveBackKey = booleanPreferencesKey("predictive_back_enabled")
    val predictiveBackFlow: Flow<Boolean> = safePreferences.map { it[predictiveBackKey] ?: false }

    suspend fun savePredictiveBack(enabled: Boolean) {
        context.dataStore.edit { it[predictiveBackKey] = enabled }
    }

    private val swipeBackEnabledKey = booleanPreferencesKey("swipe_back_enabled")
    val swipeBackEnabledFlow: Flow<Boolean> = safePreferences.map { it[swipeBackEnabledKey] ?: true }

    suspend fun saveSwipeBackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[swipeBackEnabledKey] = enabled }
    }

    private val swipeBackDirectionKey = stringPreferencesKey("swipe_back_direction")
    val swipeBackDirectionFlow: Flow<com.mioo.dao.data.model.SwipeBackDirection> = safePreferences.map {
        com.mioo.dao.data.model.SwipeBackDirection.fromStored(it[swipeBackDirectionKey])
    }

    suspend fun saveSwipeBackDirection(direction: com.mioo.dao.data.model.SwipeBackDirection) {
        context.dataStore.edit { it[swipeBackDirectionKey] = direction.name }
    }

    private val hasShownComplianceDialogKey = booleanPreferencesKey("has_shown_compliance_dialog")
    private val allowThirdPartyServicesKey = booleanPreferencesKey("allow_third_party_services")

    val thirdPartyConsent: Flow<ThirdPartyConsent> = safePreferences.map { preferences ->
        ThirdPartyConsent(
            hasShownComplianceDialog = preferences[hasShownComplianceDialogKey] ?: false,
            allowThirdPartyServices = preferences[hasShownComplianceDialogKey] == true &&
                preferences[allowThirdPartyServicesKey] == true
        )
    }

    suspend fun saveThirdPartyConsent(allowed: Boolean) {
        context.dataStore.edit {
            it[hasShownComplianceDialogKey] = true
            it[allowThirdPartyServicesKey] = allowed
        }
    }

    companion object {
        @Volatile
        private var sharedInstance: SettingsDataStore? = null

        fun getInstance(context: Context): SettingsDataStore =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: SettingsDataStore(context.applicationContext).also { sharedInstance = it }
            }

        val KEY_USER_HASH = stringPreferencesKey("user_hash")
        val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        val KEY_LAST_FORUM_ID = stringPreferencesKey("last_forum_id")
        val KEY_LAST_FORUM_NAME = stringPreferencesKey("last_forum_name")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_THEME_SCHEDULE_ENABLED = booleanPreferencesKey("theme_schedule_enabled")
        val KEY_THEME_DARK_START_HOUR = intPreferencesKey("theme_dark_start_hour")
        val KEY_THEME_DARK_START_MINUTE = intPreferencesKey("theme_dark_start_minute")
        val KEY_THEME_DARK_END_HOUR = intPreferencesKey("theme_dark_end_hour")
        val KEY_THEME_DARK_END_MINUTE = intPreferencesKey("theme_dark_end_minute")
        val KEY_FORUM_PREVIEW_LINES = intPreferencesKey("forum_preview_lines")
        val KEY_FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")
        val KEY_LINE_HEIGHT_SCALE = floatPreferencesKey("line_height_scale")
        val KEY_CHINESE_FONT = stringPreferencesKey("chinese_font")
        val KEY_ENGLISH_FONT = stringPreferencesKey("english_font")
        val KEY_THEME_COLOR = stringPreferencesKey("theme_color")
        val KEY_COOKIES_LIST = stringPreferencesKey("cookies_list")
        val KEY_COOKIE_NOTES = stringPreferencesKey("cookie_notes")
        val KEY_SELECTED_COOKIE_INDEX = intPreferencesKey("selected_cookie_index")
        val KEY_AUTH_COOKIE = stringPreferencesKey("auth_cookie")
        val KEY_FEED_FOLDERS = stringPreferencesKey("feed_folders")
        val KEY_LAST_FEED_FOLDER = stringPreferencesKey("last_feed_folder")
        val KEY_DEFAULT_FEED_FOLDER = stringPreferencesKey("default_feed_folder")
        val KEY_PINNED_FEED_THREADS = stringPreferencesKey("pinned_feed_threads")
        val KEY_LAST_HISTORY_TYPE = stringPreferencesKey("last_history_type")
        val KEY_BLOCKED_THREADS = stringPreferencesKey("blocked_threads")
        val KEY_BLOCKED_USERS = stringPreferencesKey("blocked_users")
        val KEY_PINNED_FORUMS = stringPreferencesKey("pinned_forums")
        val KEY_EXPANDED_FORUM_GROUPS = stringPreferencesKey("expanded_forum_groups")
        val KEY_TIMELINE_GROUP_EXPANDED = booleanPreferencesKey("timeline_group_expanded")
        val KEY_BLOCKED_KEYWORDS = stringPreferencesKey("blocked_keywords")
        val KEY_TIMELINE_FILTER_MODE = stringPreferencesKey("timeline_filter_mode")
        val KEY_TIMELINE_FILTER_FORUMS = stringPreferencesKey("timeline_filter_forums")
        val KEY_THREAD_DRAFTS = stringPreferencesKey("thread_drafts")
        val KEY_THREAD_COOKIE_MAP = stringPreferencesKey("thread_cookie_map")
        val KEY_THREAD_DICE_PRESETS = stringPreferencesKey("thread_dice_presets")
        val KEY_NEW_THREAD_DRAFT = stringPreferencesKey("new_thread_draft")
        val KEY_DRAFTS_MIGRATED = booleanPreferencesKey("drafts_migrated")
        val KEY_SMART_PRELOAD_MODE = stringPreferencesKey("smart_preload_mode")
        val KEY_PRELOAD_COUNT = intPreferencesKey("preload_count")
        val KEY_SUBSCRIPTION_NOTIFICATIONS = booleanPreferencesKey("subscription_notifications")
        val KEY_LOCAL_BOOKMARKS_NOTIFY_ENABLED = booleanPreferencesKey("local_bookmarks_notify_enabled")
        val KEY_NOTIFICATION_INTERVAL_MINUTES = intPreferencesKey("notification_interval_minutes")
        val KEY_SUBSCRIPTION_QUIET_HOURS = booleanPreferencesKey("subscription_quiet_hours")
        val KEY_SUBSCRIPTION_QUIET_START_HOUR = intPreferencesKey("subscription_quiet_start_hour")
        val KEY_SUBSCRIPTION_QUIET_START_MINUTE = intPreferencesKey("subscription_quiet_start_minute")
        val KEY_SUBSCRIPTION_QUIET_END_HOUR = intPreferencesKey("subscription_quiet_end_hour")
        val KEY_SUBSCRIPTION_QUIET_END_MINUTE = intPreferencesKey("subscription_quiet_end_minute")
        val KEY_SUBSCRIPTION_COOLDOWN_UNTIL = longPreferencesKey("subscription_cooldown_until")
        val KEY_SUBSCRIPTION_CONSECUTIVE_ERRORS = intPreferencesKey("subscription_consecutive_errors")
        val KEY_SUBSCRIPTION_LAST_FEED_SYNC = longPreferencesKey("subscription_last_feed_sync")
        val KEY_SUBSCRIPTION_LAST_CHECK_AT = longPreferencesKey("subscription_last_check_at")
        val KEY_SUBSCRIPTION_LAST_CHECK_SUMMARY = stringPreferencesKey("subscription_last_check_summary")
        val KEY_GLASS_EFFECT_ENABLED = booleanPreferencesKey("glass_effect_enabled")
        val KEY_DICE_BADGES_ENABLED = booleanPreferencesKey("dice_badges_enabled")
        val KEY_INLINE_FREE_COPY_ENABLED = booleanPreferencesKey("inline_free_copy_enabled")
        val KEY_ERROR_FUMO_EASTER_EGG_ENABLED = booleanPreferencesKey("error_fumo_easter_egg_enabled")
        val KEY_SEEN_FUMO_CODES = androidx.datastore.preferences.core.stringSetPreferencesKey("seen_fumo_codes")
        val KEY_CACHE_LIMIT_MB = intPreferencesKey("cache_limit_mb")
        /** last-notified replyCount snapshot for X-island feed/bookmark poll: "tid:count,tid:count" */
        val KEY_NOTIFIED_REPLY_SNAPSHOT = stringPreferencesKey("notified_reply_snapshot")
        val KEY_SHARE_CARD_BRANDING = booleanPreferencesKey("show_share_card_branding")
        val KEY_SHARE_CARD_GREEN_ISLAND_UNLOCKED = booleanPreferencesKey("share_card_green_island_unlocked")
        val KEY_SHARE_CARD_THEME = stringPreferencesKey("share_card_theme")
        val KEY_SHARE_CARD_HIDE_COOKIE = booleanPreferencesKey("share_card_hide_cookie")
        val KEY_SHARE_CARD_INCLUDE_CONTEXT = booleanPreferencesKey("share_card_include_context")
        val KEY_WEB_CLASSIC_THEME_UNLOCKED = booleanPreferencesKey("web_classic_theme_unlocked")
        val KEY_CONFIRM_COOKIE_BEFORE_SEND = booleanPreferencesKey("confirm_cookie_before_send")
        val KEY_CREATOR_MODE = booleanPreferencesKey("enable_creator_mode")
        val KEY_CREATOR_REPLY_STYLE = stringPreferencesKey("creator_reply_style")
        val KEY_REPLY_BAR_AUTO_HIDE = booleanPreferencesKey("reply_bar_auto_hide")
        val KEY_DRAFT_BOX_ENABLED = booleanPreferencesKey("draft_box_enabled")
        val KEY_QUOTE_AUTO_DISPLAY = booleanPreferencesKey("quote_auto_display")
        val KEY_NETWORK_COMPATIBILITY = booleanPreferencesKey("network_compatibility")
        val KEY_DATA_SAVER_ENABLED = booleanPreferencesKey("data_saver_enabled")
        val KEY_KAOMOJI_ORDER = stringPreferencesKey("kaomoji_order")
        val KEY_THREAD_TOP_BAR_SUBTITLE_MODE = stringPreferencesKey("thread_top_bar_subtitle_mode")
        val KEY_UI_STYLE = stringPreferencesKey("ui_style")
    }

    val lastFeedFolderFlow: Flow<String> = safePreferences.map { it[KEY_LAST_FEED_FOLDER] ?: "" }
    val defaultFeedFolderFlow: Flow<String> = safePreferences.map { it[KEY_DEFAULT_FEED_FOLDER] ?: "" }
    val lastHistoryTypeFlow: Flow<String> = safePreferences.map { it[KEY_LAST_HISTORY_TYPE] ?: "BROWSE" }

    suspend fun saveLastFeedFolder(uuid: String?) {
        context.dataStore.edit { it[KEY_LAST_FEED_FOLDER] = uuid.orEmpty() }
    }

    suspend fun saveDefaultFeedFolder(uuid: String?) {
        context.dataStore.edit { it[KEY_DEFAULT_FEED_FOLDER] = uuid.orEmpty() }
    }

    suspend fun saveLastHistoryType(type: String) {
        context.dataStore.edit { it[KEY_LAST_HISTORY_TYPE] = type }
    }

    val forumPreviewLinesFlow: Flow<Int> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { preferences -> preferences[KEY_FORUM_PREVIEW_LINES]?.takeIf { it in listOf(5, 8, 10, 15) } ?: 10 }

    suspend fun saveForumPreviewLines(lines: Int) {
        require(lines in listOf(5, 8, 10, 15))
        context.dataStore.edit { it[KEY_FORUM_PREVIEW_LINES] = lines }
    }

    val threadTopBarSubtitleModeFlow: Flow<ThreadTopBarSubtitleMode> = safePreferences
        .distinctUntilChangedBy { it[KEY_THREAD_TOP_BAR_SUBTITLE_MODE] }
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { ThreadTopBarSubtitleMode.fromStored(it[KEY_THREAD_TOP_BAR_SUBTITLE_MODE]) }

    suspend fun saveThreadTopBarSubtitleMode(mode: ThreadTopBarSubtitleMode) {
        context.dataStore.edit { it[KEY_THREAD_TOP_BAR_SUBTITLE_MODE] = mode.name }
    }

    val uiStyleFlow: Flow<UiStyle> = safePreferences
        .distinctUntilChangedBy { it[KEY_UI_STYLE] }
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { UiStyle.fromStored(it[KEY_UI_STYLE]) }

    suspend fun saveUiStyle(style: UiStyle) {
        context.dataStore.edit { it[KEY_UI_STYLE] = style.name }
    }

    val networkCompatibilityFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_NETWORK_COMPATIBILITY] ?: false }

    suspend fun saveNetworkCompatibility(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NETWORK_COMPATIBILITY] = enabled }
    }

    val kaomojiOrderFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_KAOMOJI_ORDER] }
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { preferences ->
            runCatching {
                val array = org.json.JSONArray(preferences[KEY_KAOMOJI_ORDER] ?: "[]")
                List(array.length()) { array.getString(it) }
            }.getOrDefault(emptyList())
        }

    suspend fun saveKaomojiOrder(ids: List<String>) {
        context.dataStore.edit { it[KEY_KAOMOJI_ORDER] = org.json.JSONArray(ids).toString() }
    }

    private val customKaomojiKey = stringPreferencesKey("custom_kaomoji")
    private fun parseCustomKaomoji(json: String): List<CustomKaomoji> = runCatching {
        val array = org.json.JSONArray(json)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val text = item.optString("text")
            if (id.isBlank() || text.isBlank()) null else CustomKaomoji(id, text, item.optString("alias"))
        }
    }.getOrDefault(emptyList())

    val customKaomojiFlow: Flow<List<CustomKaomoji>> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { parseCustomKaomoji(it[customKaomojiKey] ?: "[]") }

    suspend fun updateCustomKaomoji(item: CustomKaomoji, delete: Boolean = false) {
        context.dataStore.edit { preferences ->
            val items = parseCustomKaomoji(preferences[customKaomojiKey] ?: "[]").toMutableList()
            val index = items.indexOfFirst { it.id == item.id }
            if (delete) {
                if (index >= 0) items.removeAt(index)
            } else if (index >= 0) items[index] = item else items.add(item)
            val array = org.json.JSONArray()
            items.forEach { array.put(org.json.JSONObject().put("id", it.id).put("text", it.text).put("alias", it.alias)) }
            preferences[customKaomojiKey] = array.toString()
        }
    }

    val userHashFlow: Flow<String?> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_USER_HASH]
        }

    val darkModeFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_DARK_MODE] ?: false
        }

    val lastForumIdFlow: Flow<String?> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_LAST_FORUM_ID]
        }

    val lastForumNameFlow: Flow<String?> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_LAST_FORUM_NAME]
        }

    val themeModeFlow: Flow<String> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_THEME_MODE] ?: "SYSTEM"
        }

    val themeScheduleFlow: Flow<ThemeSchedule> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ThemeSchedule(
                enabled = preferences[KEY_THEME_SCHEDULE_ENABLED]
                    ?: (preferences[KEY_THEME_MODE] == "SCHEDULED"),
                darkStartHour = (preferences[KEY_THEME_DARK_START_HOUR] ?: 22).coerceIn(0, 23),
                darkStartMinute = (preferences[KEY_THEME_DARK_START_MINUTE] ?: 0).coerceIn(0, 59),
                darkEndHour = (preferences[KEY_THEME_DARK_END_HOUR] ?: 7).coerceIn(0, 23),
                darkEndMinute = (preferences[KEY_THEME_DARK_END_MINUTE] ?: 0).coerceIn(0, 59)
            )
        }

    val fontSizeScaleFlow: Flow<Float> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_FONT_SIZE_SCALE] ?: 1.0f
        }

    val lineHeightScaleFlow: Flow<Float> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_LINE_HEIGHT_SCALE] ?: 1.0f
        }

    val chineseFontFlow: Flow<String> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_CHINESE_FONT] ?: ""
        }

    val englishFontFlow: Flow<String> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_ENGLISH_FONT] ?: ""
        }

    val themeColorFlow: Flow<String> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_THEME_COLOR] ?: "dynamic"
        }

    val cookiesListFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_COOKIES_LIST] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val listStr = preferences[KEY_COOKIES_LIST] ?: ""
            if (listStr.startsWith("[")) {
                try {
                    val jsonArray = org.json.JSONArray(listStr)
                    val list = mutableListOf<String>()
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                    list
                } catch (e: Exception) {
                    listStr.split(",").filter { it.isNotBlank() }
                }
            } else {
                listStr.split(",").filter { it.isNotBlank() }
            }
        }

    val cookieNotesFlow: Flow<Map<String, String>> = safePreferences.distinctUntilChangedBy { it[KEY_COOKIE_NOTES] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_COOKIE_NOTES] ?: ""
            if (jsonStr.isEmpty()) emptyMap()
            else try {
                val obj = org.json.JSONObject(jsonStr)
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    map[key] = obj.optString(key, "")
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        }

    val selectedCookieIndexFlow: Flow<Int> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SELECTED_COOKIE_INDEX] ?: 0
        }

    val authCookieFlow: Flow<String?> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_AUTH_COOKIE] ?: ""
        }

    val feedFoldersFlow: Flow<List<com.mioo.dao.data.model.FeedFolder>> = safePreferences.distinctUntilChangedBy { it[KEY_FEED_FOLDERS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_FEED_FOLDERS]
            val list = mutableListOf<com.mioo.dao.data.model.FeedFolder>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val name = obj.optString("name", "")
                        val uuid = obj.optString("uuid", "")
                        val notifyEnabled = obj.optBoolean("notifyEnabled", true)
                        if (uuid.isNotEmpty()) {
                            list.add(com.mioo.dao.data.model.FeedFolder(name, uuid, notifyEnabled))
                        }
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val blockedThreadsFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_BLOCKED_THREADS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_BLOCKED_THREADS]
            val list = mutableListOf<String>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val blockedUsersFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_BLOCKED_USERS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_BLOCKED_USERS]
            val list = mutableListOf<String>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val pinnedForumsFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_PINNED_FORUMS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_PINNED_FORUMS]
            val list = mutableListOf<String>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val pinnedFeedThreadsFlow: Flow<Map<String, List<String>>> = safePreferences
        .distinctUntilChangedBy { it[KEY_PINNED_FEED_THREADS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            parsePinnedFeedThreadsJson(preferences[KEY_PINNED_FEED_THREADS])
        }

    val expandedForumGroupsFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_EXPANDED_FORUM_GROUPS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_EXPANDED_FORUM_GROUPS]
            val list = mutableListOf<String>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val timelineGroupExpandedFlow: Flow<Boolean> = safePreferences
        .distinctUntilChangedBy { it[KEY_TIMELINE_GROUP_EXPANDED] }
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_TIMELINE_GROUP_EXPANDED] ?: true }

    val blockedKeywordsFlow: Flow<List<String>> = safePreferences.distinctUntilChangedBy { it[KEY_BLOCKED_KEYWORDS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val jsonStr = preferences[KEY_BLOCKED_KEYWORDS]
            val list = mutableListOf<String>()
            if (!jsonStr.isNullOrEmpty()) {
                try {
                    val jsonArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until jsonArray.length()) {
                        list.add(jsonArray.getString(i))
                    }
                } catch (_: Exception) {
                }
            }
            list
        }

    val timelineForumFilterFlow: Flow<TimelineForumFilter> = safePreferences
        .distinctUntilChangedBy { it[KEY_TIMELINE_FILTER_MODE] to it[KEY_TIMELINE_FILTER_FORUMS] }
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            TimelineForumFilter(
                mode = TimelineForumFilterMode.fromStored(preferences[KEY_TIMELINE_FILTER_MODE]),
                forumIds = parseStringList(preferences[KEY_TIMELINE_FILTER_FORUMS])
            ).normalized()
        }

    val smartPreloadModeFlow: Flow<String> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SMART_PRELOAD_MODE] ?: "DISABLED"
        }

    val preloadCountFlow: Flow<Int> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_PRELOAD_COUNT] ?: 10
        }

    val subscriptionNotificationsFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SUBSCRIPTION_NOTIFICATIONS] ?: false
        }

    val localBookmarksNotifyEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_LOCAL_BOOKMARKS_NOTIFY_ENABLED] ?: true
        }

    val notificationIntervalMinutesFlow: Flow<Int> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            (preferences[KEY_NOTIFICATION_INTERVAL_MINUTES] ?: 60).coerceIn(15, 180)
        }

    val subscriptionQuietHoursFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SUBSCRIPTION_QUIET_HOURS] ?: false
        }

    val subscriptionQuietHoursConfigFlow: Flow<SubscriptionQuietHoursConfig> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            SubscriptionQuietHoursConfig(
                enabled = preferences[KEY_SUBSCRIPTION_QUIET_HOURS] ?: false,
                startHour = (preferences[KEY_SUBSCRIPTION_QUIET_START_HOUR] ?: 0).coerceIn(0, 23),
                startMinute = (preferences[KEY_SUBSCRIPTION_QUIET_START_MINUTE] ?: 0).coerceIn(0, 59),
                endHour = (preferences[KEY_SUBSCRIPTION_QUIET_END_HOUR] ?: 8).coerceIn(0, 23),
                endMinute = (preferences[KEY_SUBSCRIPTION_QUIET_END_MINUTE] ?: 0).coerceIn(0, 59)
            )
        }

    val subscriptionCheckStatusFlow: Flow<SubscriptionCheckStatus> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            SubscriptionCheckStatus(
                lastCheckAt = preferences[KEY_SUBSCRIPTION_LAST_CHECK_AT] ?: 0L,
                summary = preferences[KEY_SUBSCRIPTION_LAST_CHECK_SUMMARY].orEmpty(),
                cooldownUntil = preferences[KEY_SUBSCRIPTION_COOLDOWN_UNTIL] ?: 0L
            )
        }

    val glassEffectEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_GLASS_EFFECT_ENABLED] ?: true
        }

    val cacheLimitMbFlow: Flow<Int> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ImageCacheLimit.coerce(
                preferences[KEY_CACHE_LIMIT_MB] ?: ImageCacheLimit.DEFAULT_MB
            )
        }

    val showShareCardBrandingFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_SHARE_CARD_BRANDING] ?: true }

    suspend fun setShowShareCardBranding(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SHARE_CARD_BRANDING] = enabled }
    }

    val shareCardGreenIslandUnlockedFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_SHARE_CARD_GREEN_ISLAND_UNLOCKED] ?: false }

    suspend fun saveShareCardGreenIslandUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[KEY_SHARE_CARD_GREEN_ISLAND_UNLOCKED] = unlocked }
    }

    val shareCardThemeFlow: Flow<String?> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_SHARE_CARD_THEME] }

    suspend fun saveShareCardTheme(themeName: String) {
        context.dataStore.edit { it[KEY_SHARE_CARD_THEME] = themeName }
    }

    val shareCardHideCookieFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_SHARE_CARD_HIDE_COOKIE] ?: false }

    suspend fun saveShareCardHideCookie(hide: Boolean) {
        context.dataStore.edit { it[KEY_SHARE_CARD_HIDE_COOKIE] = hide }
    }

    val shareCardIncludeContextFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_SHARE_CARD_INCLUDE_CONTEXT] ?: true }

    suspend fun saveShareCardIncludeContext(include: Boolean) {
        context.dataStore.edit { it[KEY_SHARE_CARD_INCLUDE_CONTEXT] = include }
    }

    val webClassicThemeUnlockedFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_WEB_CLASSIC_THEME_UNLOCKED] ?: false }

    suspend fun saveWebClassicThemeUnlocked(unlocked: Boolean) {
        context.dataStore.edit { it[KEY_WEB_CLASSIC_THEME_UNLOCKED] = unlocked }
    }

    val confirmCookieBeforeSendFlow: Flow<Boolean> = safePreferences
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[KEY_CONFIRM_COOKIE_BEFORE_SEND] ?: false }

    suspend fun saveConfirmCookieBeforeSend(enabled: Boolean) {
        context.dataStore.edit { it[KEY_CONFIRM_COOKIE_BEFORE_SEND] = enabled }
    }

    val draftBoxEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_DRAFT_BOX_ENABLED] ?: true
        }

    val quoteAutoDisplayFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_QUOTE_AUTO_DISPLAY] ?: true
        }

    val dataSaverEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_DATA_SAVER_ENABLED] ?: false
        }

    suspend fun saveUserHash(userHash: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_HASH] = userHash
        }
    }

    suspend fun saveDarkMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DARK_MODE] = enabled
        }
    }

    suspend fun saveSmartPreloadMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SMART_PRELOAD_MODE] = mode
        }
    }

    suspend fun savePreloadCount(count: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PRELOAD_COUNT] = count
        }
    }

    suspend fun saveSubscriptionNotifications(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_NOTIFICATIONS] = enabled
        }
    }

    suspend fun saveLocalBookmarksNotifyEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LOCAL_BOOKMARKS_NOTIFY_ENABLED] = enabled
        }
    }

    suspend fun saveNotificationIntervalMinutes(minutes: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_NOTIFICATION_INTERVAL_MINUTES] = minutes.coerceIn(15, 180)
        }
    }

    suspend fun saveSubscriptionQuietHours(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_QUIET_HOURS] = enabled
        }
    }

    suspend fun saveSubscriptionQuietHoursRange(
        startHour: Int,
        endHour: Int,
        startMinute: Int = 0,
        endMinute: Int = 0
    ) {
        val clampedStartH = startHour.coerceIn(0, 23)
        val clampedStartM = startMinute.coerceIn(0, 59)
        val clampedEndH = endHour.coerceIn(0, 23)
        val clampedEndM = endMinute.coerceIn(0, 59)
        if (clampedStartH == clampedEndH && clampedStartM == clampedEndM) return
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_QUIET_START_HOUR] = clampedStartH
            preferences[KEY_SUBSCRIPTION_QUIET_START_MINUTE] = clampedStartM
            preferences[KEY_SUBSCRIPTION_QUIET_END_HOUR] = clampedEndH
            preferences[KEY_SUBSCRIPTION_QUIET_END_MINUTE] = clampedEndM
        }
    }

    suspend fun getSubscriptionCooldownState(): Pair<Long, Int> {
        val prefs = safePreferences.first()
        val until = prefs[KEY_SUBSCRIPTION_COOLDOWN_UNTIL] ?: 0L
        val errors = prefs[KEY_SUBSCRIPTION_CONSECUTIVE_ERRORS] ?: 0
        return until to errors
    }

    suspend fun saveSubscriptionCooldownState(untilMs: Long, consecutiveErrors: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_COOLDOWN_UNTIL] = untilMs
            preferences[KEY_SUBSCRIPTION_CONSECUTIVE_ERRORS] = consecutiveErrors
        }
    }

    suspend fun getSubscriptionLastFeedSyncAt(): Long {
        return safePreferences.first()[KEY_SUBSCRIPTION_LAST_FEED_SYNC] ?: 0L
    }

    suspend fun saveSubscriptionLastFeedSyncAt(timestampMs: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_LAST_FEED_SYNC] = timestampMs
        }
    }

    suspend fun saveSubscriptionCheckStatus(checkedAtMs: Long, summary: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_LAST_CHECK_AT] = checkedAtMs
            preferences[KEY_SUBSCRIPTION_LAST_CHECK_SUMMARY] = summary
        }
    }

    suspend fun saveGlassEffectEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_GLASS_EFFECT_ENABLED] = enabled
        }
    }

    val diceBadgesEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_DICE_BADGES_ENABLED] ?: true
        }

    suspend fun saveDiceBadgesEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DICE_BADGES_ENABLED] = enabled
        }
    }

    val inlineFreeCopyEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_INLINE_FREE_COPY_ENABLED] ?: false
        }

    suspend fun saveInlineFreeCopyEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_INLINE_FREE_COPY_ENABLED] = enabled
        }
    }

    val errorFumoEasterEggEnabledFlow: Flow<Boolean> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_ERROR_FUMO_EASTER_EGG_ENABLED] ?: true
        }

    suspend fun saveErrorFumoEasterEggEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ERROR_FUMO_EASTER_EGG_ENABLED] = enabled
        }
    }

    val seenFumoCodesFlow: Flow<Set<Int>> = safePreferences
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SEEN_FUMO_CODES].orEmpty()
                .mapNotNull { it.toIntOrNull() }
                .toSet()
        }

    suspend fun recordSeenFumoCode(code: Int) {
        val token = code.toString()
        context.dataStore.edit { preferences ->
            val current = preferences[KEY_SEEN_FUMO_CODES].orEmpty()
            if (token !in current) {
                preferences[KEY_SEEN_FUMO_CODES] = current + token
            }
        }
    }

    suspend fun saveCacheLimitMb(mb: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CACHE_LIMIT_MB] = ImageCacheLimit.coerce(mb)
        }
    }

    val creatorModeFlow: Flow<Boolean> = safePreferences.map { it[KEY_CREATOR_MODE] ?: false }

    val creatorReplyStyleFlow: Flow<CreatorReplyStyle> = safePreferences.map {
        CreatorReplyStyle.fromStored(it[KEY_CREATOR_REPLY_STYLE])
    }

    val replyBarAutoHideFlow: Flow<Boolean> = safePreferences.map { it[KEY_REPLY_BAR_AUTO_HIDE] ?: true }

    suspend fun saveCreatorMode(enabled: Boolean) {
        context.dataStore.edit { it[KEY_CREATOR_MODE] = enabled }
    }

    suspend fun saveCreatorReplyStyle(style: CreatorReplyStyle) {
        context.dataStore.edit { it[KEY_CREATOR_REPLY_STYLE] = style.name }
    }

    suspend fun saveReplyBarAutoHide(enabled: Boolean) {
        context.dataStore.edit { it[KEY_REPLY_BAR_AUTO_HIDE] = enabled }
    }

    suspend fun saveDraftBoxEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DRAFT_BOX_ENABLED] = enabled
        }
    }

    suspend fun saveQuoteAutoDisplay(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_QUOTE_AUTO_DISPLAY] = enabled
        }
    }

    suspend fun saveDataSaverEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DATA_SAVER_ENABLED] = enabled
        }
    }

    suspend fun getNotifiedReplySnapshot(): Map<String, Int> {
        val raw = safePreferences.first()[KEY_NOTIFIED_REPLY_SNAPSHOT].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return raw.split(',')
            .mapNotNull { part ->
                val i = part.indexOf(':')
                if (i <= 0) return@mapNotNull null
                val id = part.substring(0, i)
                val count = part.substring(i + 1).toIntOrNull() ?: return@mapNotNull null
                id to count
            }
            .toMap()
    }

    suspend fun saveNotifiedReplySnapshot(map: Map<String, Int>) {
        // Cap size so preference string stays reasonable
        val trimmed = map.entries
            .sortedByDescending { it.value }
            .take(200)
            .joinToString(",") { "${it.key}:${it.value}" }
        context.dataStore.edit { preferences ->
            preferences[KEY_NOTIFIED_REPLY_SNAPSHOT] = trimmed
        }
    }

    suspend fun saveLastForum(id: String, name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_FORUM_ID] = id
            preferences[KEY_LAST_FORUM_NAME] = name
        }
    }

    suspend fun saveThemeMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode
        }
    }

    suspend fun saveThemeScheduleEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_SCHEDULE_ENABLED] = enabled
        }
    }

    suspend fun saveThemeSchedule(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_DARK_START_HOUR] = startHour.coerceIn(0, 23)
            preferences[KEY_THEME_DARK_START_MINUTE] = startMinute.coerceIn(0, 59)
            preferences[KEY_THEME_DARK_END_HOUR] = endHour.coerceIn(0, 23)
            preferences[KEY_THEME_DARK_END_MINUTE] = endMinute.coerceIn(0, 59)
        }
    }

    suspend fun saveFontSizeScale(scale: Float) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FONT_SIZE_SCALE] = scale
        }
    }

    suspend fun saveLineHeightScale(scale: Float) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LINE_HEIGHT_SCALE] = scale
        }
    }

    suspend fun saveChineseFont(name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CHINESE_FONT] = name
        }
    }

    suspend fun saveGlobalFont(name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CHINESE_FONT] = name
            preferences[KEY_ENGLISH_FONT] = ""
        }
    }

    suspend fun saveEnglishFont(name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ENGLISH_FONT] = name
        }
    }

    suspend fun saveThemeColor(color: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_COLOR] = color
        }
    }

    suspend fun updateStringList(key: androidx.datastore.preferences.core.Preferences.Key<String>, transform: (MutableList<String>) -> Unit) {
        context.dataStore.edit { preferences ->
            val list = parseStringList(preferences[key]).toMutableList()
            transform(list)
            preferences[key] = org.json.JSONArray(list).toString()
        }
    }

    suspend fun updateCookieNote(cookie: String, note: String) {
        context.dataStore.edit { preferences ->
            val notes = try { org.json.JSONObject(preferences[KEY_COOKIE_NOTES] ?: "{}") }
                catch (_: org.json.JSONException) { org.json.JSONObject() }
            if (note.isBlank()) notes.remove(cookie) else notes.put(cookie, note.trim())
            preferences[KEY_COOKIE_NOTES] = notes.toString()
        }
    }

    suspend fun selectCookie(index: Int) {
        context.dataStore.edit { preferences ->
            val raw = preferences[KEY_COOKIES_LIST].orEmpty()
            val cookies = if (raw.startsWith("[")) parseStringList(raw) else raw.split(",").filter { it.isNotBlank() }
            if (index in cookies.indices) {
                preferences[KEY_SELECTED_COOKIE_INDEX] = index
                preferences[KEY_USER_HASH] = cookies[index]
            }
        }
    }

    data class CookieImportSummary(
        val addedCount: Int,
        val skippedCount: Int,
        val selectedIndex: Int,
        val totalCount: Int
    )

    suspend fun upsertImportedCookies(
        incomingCookies: List<String>,
        selectTargetHash: String? = null
    ): CookieImportSummary {
        var summary = CookieImportSummary(0, 0, 0, 0)
        context.dataStore.edit { preferences ->
            val raw = preferences[KEY_COOKIES_LIST].orEmpty()
            val existing = if (raw.startsWith("[")) parseStringList(raw) else raw.split(",").filter { it.isNotBlank() }
            val currentSelected = preferences[KEY_SELECTED_COOKIE_INDEX] ?: 0
            val result = com.mioo.dao.ui.screens.usersystem.mergeImportedCookies(
                existingCookies = existing,
                incomingCookies = incomingCookies,
                currentSelectedIndex = currentSelected,
                selectTargetHash = selectTargetHash
            )
            if (result.addedCount > 0) {
                preferences[KEY_COOKIES_LIST] = org.json.JSONArray(result.mergedCookies).toString()
            }
            if (result.mergedCookies.isNotEmpty() && (existing.isEmpty() || selectTargetHash != null)) {
                preferences[KEY_SELECTED_COOKIE_INDEX] = result.selectedIndex
                preferences[KEY_USER_HASH] = result.mergedCookies[result.selectedIndex]
            }
            if (result.mergedCookies.isNotEmpty() && preferences[KEY_AUTH_COOKIE].isNullOrBlank()) {
                preferences[KEY_AUTH_COOKIE] = result.mergedCookies[result.selectedIndex]
            }
            summary = CookieImportSummary(
                addedCount = result.addedCount,
                skippedCount = result.skippedCount,
                selectedIndex = result.selectedIndex,
                totalCount = result.mergedCookies.size
            )
        }
        return summary
    }

    suspend fun changeCookie(cookie: String, remove: Boolean) {
        context.dataStore.edit { preferences ->
            val raw = preferences[KEY_COOKIES_LIST].orEmpty()
            val cookies = (if (raw.startsWith("[")) parseStringList(raw) else raw.split(",").filter { it.isNotBlank() }).toMutableList()
            val oldIndex = cookies.indexOf(cookie)
            if (remove && oldIndex >= 0) {
                cookies.removeAt(oldIndex)
                val notes = try { org.json.JSONObject(preferences[KEY_COOKIE_NOTES] ?: "{}") }
                    catch (_: org.json.JSONException) { org.json.JSONObject() }
                notes.remove(cookie)
                preferences[KEY_COOKIE_NOTES] = notes.toString()
                val selected = preferences[KEY_SELECTED_COOKIE_INDEX] ?: 0
                val newIndex = if (cookies.isEmpty()) 0 else
                    (if (oldIndex < selected) selected - 1 else selected).coerceIn(0, cookies.lastIndex)
                preferences[KEY_SELECTED_COOKIE_INDEX] = newIndex
                preferences[KEY_USER_HASH] = cookies.getOrNull(newIndex).orEmpty()
                preferences[KEY_COOKIES_LIST] = org.json.JSONArray(cookies).toString()
            } else if (!remove && cookie.isNotBlank() && oldIndex < 0) {
                cookies.add(cookie)
                preferences[KEY_COOKIES_LIST] = org.json.JSONArray(cookies).toString()
                if (cookies.size == 1) {
                    preferences[KEY_SELECTED_COOKIE_INDEX] = 0
                    preferences[KEY_USER_HASH] = cookie
                    if (preferences[KEY_AUTH_COOKIE].isNullOrBlank()) preferences[KEY_AUTH_COOKIE] = cookie
                }
            }
        }
    }

    suspend fun changeFeedFolder(oldUuid: String?, folder: com.mioo.dao.data.model.FeedFolder?) {
        context.dataStore.edit { preferences ->
            val input = try { org.json.JSONArray(preferences[KEY_FEED_FOLDERS] ?: "[]") }
                catch (_: org.json.JSONException) { org.json.JSONArray() }
            val folders = mutableListOf<com.mioo.dao.data.model.FeedFolder>()
            for (i in 0 until input.length()) {
                val obj = input.optJSONObject(i) ?: continue
                val uuid = obj.optString("uuid", "")
                if (uuid.isNotEmpty()) {
                    folders.add(
                        com.mioo.dao.data.model.FeedFolder(
                            name = obj.optString("name", ""),
                            uuid = uuid,
                            notifyEnabled = obj.optBoolean("notifyEnabled", true)
                        )
                    )
                }
            }
            val index = folders.indexOfFirst { it.uuid == oldUuid }
            when {
                folder == null && index >= 0 -> folders.removeAt(index)
                folder != null && oldUuid == null && folders.none { it.uuid == folder.uuid } -> folders.add(folder)
                folder != null && index >= 0 && folders.none { it.uuid == folder.uuid && it.uuid != oldUuid } -> folders[index] = folder
            }
            val output = org.json.JSONArray()
            folders.forEach {
                output.put(
                    org.json.JSONObject()
                        .put("name", it.name)
                        .put("uuid", it.uuid)
                        .put("notifyEnabled", it.notifyEnabled)
                )
            }
            preferences[KEY_FEED_FOLDERS] = output.toString()
            if (oldUuid != null && preferences[KEY_DEFAULT_FEED_FOLDER] == oldUuid) {
                preferences[KEY_DEFAULT_FEED_FOLDER] = folder?.uuid.orEmpty()
            }
            if (oldUuid != null) {
                val pinned = parsePinnedFeedThreadsJson(preferences[KEY_PINNED_FEED_THREADS])
                val updatedPinned = when {
                    folder == null -> com.mioo.dao.ui.screens.feed.removePinnedFolderFromMap(pinned, oldUuid)
                    folder.uuid != oldUuid -> com.mioo.dao.ui.screens.feed.migratePinnedFolderInMap(pinned, oldUuid, folder.uuid)
                    else -> pinned
                }
                if (updatedPinned != pinned) {
                    preferences[KEY_PINNED_FEED_THREADS] = encodePinnedFeedThreadsJson(updatedPinned)
                }
            }
        }
    }

    private fun parsePinnedFeedThreadsJson(raw: String?): Map<String, List<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = org.json.JSONObject(raw)
            val result = LinkedHashMap<String, List<String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val folderKey = keys.next().trim()
                if (folderKey.isEmpty()) continue
                val arr = root.optJSONArray(folderKey) ?: continue
                val ids = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val tid = arr.optString(i, "").trim()
                    if (tid.isNotEmpty() && tid !in ids) ids.add(tid)
                }
                if (ids.isNotEmpty()) result[folderKey] = ids
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodePinnedFeedThreadsJson(map: Map<String, List<String>>): String {
        val root = org.json.JSONObject()
        map.forEach { (folderKey, ids) ->
            if (folderKey.isNotBlank() && ids.isNotEmpty()) {
                val arr = org.json.JSONArray()
                ids.forEach { if (it.isNotBlank()) arr.put(it) }
                if (arr.length() > 0) root.put(folderKey, arr)
            }
        }
        return root.toString()
    }

    suspend fun togglePinnedFeedThread(folderKey: String, threadId: String): Boolean {
        var pinned = false
        context.dataStore.edit { preferences ->
            val current = parsePinnedFeedThreadsJson(preferences[KEY_PINNED_FEED_THREADS])
            val (next, nowPinned) = com.mioo.dao.ui.screens.feed.togglePinnedThreadInMap(current, folderKey, threadId)
            pinned = nowPinned
            preferences[KEY_PINNED_FEED_THREADS] = encodePinnedFeedThreadsJson(next)
        }
        return pinned
    }

    suspend fun removePinnedFeedThread(folderKey: String, threadId: String) {
        context.dataStore.edit { preferences ->
            val current = parsePinnedFeedThreadsJson(preferences[KEY_PINNED_FEED_THREADS])
            val next = com.mioo.dao.ui.screens.feed.removePinnedThreadFromMap(current, folderKey, threadId)
            if (next != current) {
                preferences[KEY_PINNED_FEED_THREADS] = encodePinnedFeedThreadsJson(next)
            }
        }
    }

    suspend fun setFeedFolderNotifyEnabled(uuid: String, enabled: Boolean) {
        context.dataStore.edit { preferences ->
            val input = try { org.json.JSONArray(preferences[KEY_FEED_FOLDERS] ?: "[]") }
                catch (_: org.json.JSONException) { org.json.JSONArray() }
            val output = org.json.JSONArray()
            for (i in 0 until input.length()) {
                val obj = input.optJSONObject(i) ?: continue
                val itemUuid = obj.optString("uuid", "")
                if (itemUuid.isEmpty()) continue
                val nextEnabled = if (itemUuid == uuid) enabled else obj.optBoolean("notifyEnabled", true)
                output.put(
                    org.json.JSONObject()
                        .put("name", obj.optString("name", ""))
                        .put("uuid", itemUuid)
                        .put("notifyEnabled", nextEnabled)
                )
            }
            preferences[KEY_FEED_FOLDERS] = output.toString()
        }
    }

    suspend fun saveCookiesList(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_COOKIES_LIST] = jsonArray.toString()
        }
    }

    suspend fun saveCookieNotes(notes: Map<String, String>) {
        context.dataStore.edit { preferences ->
            val obj = org.json.JSONObject()
            notes.forEach { (k, v) ->
                if (v.isNotBlank()) obj.put(k, v)
            }
            preferences[KEY_COOKIE_NOTES] = obj.toString()
        }
    }

    suspend fun saveSelectedCookieIndex(index: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SELECTED_COOKIE_INDEX] = index
        }
    }

    suspend fun saveFeedFolders(folders: List<com.mioo.dao.data.model.FeedFolder>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (folder in folders) {
                val obj = org.json.JSONObject()
                obj.put("name", folder.name)
                obj.put("uuid", folder.uuid)
                obj.put("notifyEnabled", folder.notifyEnabled)
                jsonArray.put(obj)
            }
            preferences[KEY_FEED_FOLDERS] = jsonArray.toString()
            val currentDefault = preferences[KEY_DEFAULT_FEED_FOLDER]
            if (!currentDefault.isNullOrEmpty() && folders.none { it.uuid == currentDefault }) {
                preferences[KEY_DEFAULT_FEED_FOLDER] = ""
            }
        }
    }

    suspend fun saveAuthCookie(authCookie: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_AUTH_COOKIE] = authCookie
        }
    }

    suspend fun saveBlockedThreads(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_BLOCKED_THREADS] = jsonArray.toString()
        }
    }

    suspend fun saveBlockedUsers(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_BLOCKED_USERS] = jsonArray.toString()
        }
    }

    suspend fun savePinnedForums(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_PINNED_FORUMS] = jsonArray.toString()
        }
    }

    suspend fun saveExpandedForumGroups(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_EXPANDED_FORUM_GROUPS] = jsonArray.toString()
        }
    }

    suspend fun saveTimelineGroupExpanded(expanded: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TIMELINE_GROUP_EXPANDED] = expanded
        }
    }

    suspend fun toggleTimelineGroupExpanded() {
        context.dataStore.edit { preferences ->
            val current = preferences[KEY_TIMELINE_GROUP_EXPANDED] ?: true
            preferences[KEY_TIMELINE_GROUP_EXPANDED] = !current
        }
    }

    suspend fun saveBlockedKeywords(list: List<String>) {
        context.dataStore.edit { preferences ->
            val jsonArray = org.json.JSONArray()
            for (item in list) {
                jsonArray.put(item)
            }
            preferences[KEY_BLOCKED_KEYWORDS] = jsonArray.toString()
        }
    }

    suspend fun saveTimelineForumFilter(filter: TimelineForumFilter) {
        val normalized = filter.normalized()
        context.dataStore.edit { preferences ->
            preferences[KEY_TIMELINE_FILTER_MODE] = normalized.mode.name
            val jsonArray = org.json.JSONArray()
            for (item in normalized.forumIds) {
                jsonArray.put(item)
            }
            preferences[KEY_TIMELINE_FILTER_FORUMS] = jsonArray.toString()
        }
    }

    suspend fun hideBoardFromTimeline(forumId: String) {
        context.dataStore.edit { preferences ->
            val current = TimelineForumFilter(
                mode = TimelineForumFilterMode.fromStored(preferences[KEY_TIMELINE_FILTER_MODE]),
                forumIds = parseStringList(preferences[KEY_TIMELINE_FILTER_FORUMS])
            )
            val updated = current.hideBoardFromTimeline(forumId).normalized()
            preferences[KEY_TIMELINE_FILTER_MODE] = updated.mode.name
            val jsonArray = org.json.JSONArray()
            for (item in updated.forumIds) {
                jsonArray.put(item)
            }
            preferences[KEY_TIMELINE_FILTER_FORUMS] = jsonArray.toString()
        }
    }

    suspend fun getThreadDraft(threadId: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val preferences = safePreferences.first()
        val jsonStr = preferences[KEY_THREAD_DRAFTS] ?: ""
        if (jsonStr.isNotEmpty()) {
            try {
                val jsonObject = org.json.JSONObject(jsonStr)
                return@withContext jsonObject.optString(threadId, "")
            } catch (_: Exception) {
            }
        }
        ""
    }

    /** All legacy per-thread reply drafts (DataStore JSON map), for one-time Room migration. */
    suspend fun getAllThreadDrafts(): Map<String, String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val preferences = safePreferences.first()
        val jsonStr = preferences[KEY_THREAD_DRAFTS] ?: ""
        if (jsonStr.isEmpty()) return@withContext emptyMap()
        try {
            val jsonObject = org.json.JSONObject(jsonStr)
            val result = LinkedHashMap<String, String>()
            for (key in jsonObject.keys()) {
                val value = jsonObject.optString(key, "")
                if (value.isNotBlank()) result[key] = value
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** One-time flag: legacy DataStore drafts have been swept into the Room draft box. */
    suspend fun isDraftsMigrated(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val prefs = safePreferences.first()
        val complete = prefs[KEY_DRAFTS_MIGRATED] ?: false
        if (complete && (prefs.contains(KEY_THREAD_DRAFTS) || prefs.contains(KEY_NEW_THREAD_DRAFT))) markDraftsMigrated()
        complete
    }

    suspend fun markDraftsMigrated() {
        context.dataStore.edit { preferences ->
            preferences[KEY_DRAFTS_MIGRATED] = true
            preferences.remove(KEY_THREAD_DRAFTS)
            preferences.remove(KEY_NEW_THREAD_DRAFT)
        }
    }

    suspend fun saveThreadDraft(threadId: String, draft: String) {
        context.dataStore.edit { preferences ->
            val jsonStr = preferences[KEY_THREAD_DRAFTS] ?: ""
            val jsonObject = if (jsonStr.isNotEmpty()) {
                try {
                    org.json.JSONObject(jsonStr)
                } catch (e: Exception) {
                    org.json.JSONObject()
                }
            } else {
                org.json.JSONObject()
            }
            if (draft.isEmpty()) {
                jsonObject.remove(threadId)
            } else {
                jsonObject.put(threadId, draft)
            }
            preferences[KEY_THREAD_DRAFTS] = jsonObject.toString()
        }
    }

    /** 串 → 上次回复所用饼干的映射里取一条（饼干存值，不存索引）。 */
    suspend fun getThreadCookie(threadId: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val jsonStr = safePreferences.first()[KEY_THREAD_COOKIE_MAP] ?: return@withContext null
        try {
            org.json.JSONObject(jsonStr).optString(threadId, "").takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveThreadCookie(threadId: String, cookie: String) {
        context.dataStore.edit { preferences ->
            val jsonStr = preferences[KEY_THREAD_COOKIE_MAP] ?: ""
            val jsonObject = if (jsonStr.isNotEmpty()) {
                try {
                    org.json.JSONObject(jsonStr)
                } catch (e: Exception) {
                    org.json.JSONObject()
                }
            } else {
                org.json.JSONObject()
            }
            jsonObject.put(threadId, cookie)
            // 防无限膨胀：超 500 条时丢掉最早插入的 100 条（先取键再删，org.json 的活迭代器不能边遍历边删）
            if (jsonObject.length() > 500) {
                val keyList = mutableListOf<String>()
                val keys = jsonObject.keys()
                while (keys.hasNext() && keyList.size < 100) keyList.add(keys.next())
                keyList.forEach { jsonObject.remove(it) }
            }
            preferences[KEY_THREAD_COOKIE_MAP] = jsonObject.toString()
        }
    }

    /** 串 → 骰点规则（存枚举名；未设置过返回 null，调用方回退默认纯色）。 */
    suspend fun getThreadDicePreset(threadId: String): com.mioo.dao.utils.DiceRulePreset? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val jsonStr = safePreferences.first()[KEY_THREAD_DICE_PRESETS] ?: return@withContext null
            try {
                org.json.JSONObject(jsonStr).optString(threadId, "").takeIf { it.isNotEmpty() }
                    ?.let { name -> com.mioo.dao.utils.DiceRulePreset.fromStored(name) }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun saveThreadDicePreset(threadId: String, preset: com.mioo.dao.utils.DiceRulePreset) {
        context.dataStore.edit { preferences ->
            val jsonStr = preferences[KEY_THREAD_DICE_PRESETS] ?: ""
            val jsonObject = if (jsonStr.isNotEmpty()) {
                try {
                    org.json.JSONObject(jsonStr)
                } catch (_: Exception) {
                    org.json.JSONObject()
                }
            } else {
                org.json.JSONObject()
            }
            jsonObject.put(threadId, preset.name)
            // 防无限膨胀：超 500 条时丢掉最早插入的 100 条
            if (jsonObject.length() > 500) {
                val keyList = mutableListOf<String>()
                val keys = jsonObject.keys()
                while (keys.hasNext() && keyList.size < 100) keyList.add(keys.next())
                keyList.forEach { jsonObject.remove(it) }
            }
            preferences[KEY_THREAD_DICE_PRESETS] = jsonObject.toString()
        }
    }

    suspend fun getNewThreadDraft(): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val preferences = safePreferences.first()
        preferences[KEY_NEW_THREAD_DRAFT] ?: ""
    }

    suspend fun saveNewThreadDraft(draft: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_NEW_THREAD_DRAFT] = draft
        }
    }

    suspend fun clearUserHash() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_USER_HASH)
        }
    }

    /**
     * Read last forum ID and name combined in a single DataStore read call on Dispatchers.IO.
     */
    suspend fun getLastForum(): Pair<String, String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val preferences = safePreferences.first()
            val id = preferences[KEY_LAST_FORUM_ID] ?: "-1"
            val name = preferences[KEY_LAST_FORUM_NAME] ?: "时间线"
            id to name
        } catch (e: Exception) {
            "-1" to "时间线"
        }
    }

    /**
     * One DataStore read for cold start: last board + block lists.
     * Avoids N parallel preference flows racing the first timeline fetch.
     */
    suspend fun getColdStartSnapshot(): ColdStartSnapshot =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val preferences = safePreferences.first()
                ColdStartSnapshot(
                    lastForumId = preferences[KEY_LAST_FORUM_ID] ?: "-1",
                    lastForumName = preferences[KEY_LAST_FORUM_NAME] ?: "时间线",
                    blockedThreads = parseStringList(preferences[KEY_BLOCKED_THREADS]),
                    blockedUsers = parseStringList(preferences[KEY_BLOCKED_USERS]),
                    blockedKeywords = parseStringList(preferences[KEY_BLOCKED_KEYWORDS]),
                    timelineForumFilter = TimelineForumFilter(
                        mode = TimelineForumFilterMode.fromStored(preferences[KEY_TIMELINE_FILTER_MODE]),
                        forumIds = parseStringList(preferences[KEY_TIMELINE_FILTER_FORUMS])
                    ).normalized()
                )
            } catch (_: Exception) {
                ColdStartSnapshot()
            }
        }

    private fun parseStringList(jsonStr: String?): List<String> {
        if (jsonStr.isNullOrEmpty()) return emptyList()
        return try {
            val jsonArray = org.json.JSONArray(jsonStr)
            List(jsonArray.length()) { i -> jsonArray.getString(i) }
        } catch (_: Exception) {
            emptyList()
        }
    }

}

/** Prefs needed before the first board list request (single DataStore read). */
data class ColdStartSnapshot(
    val lastForumId: String = "-1",
    val lastForumName: String = "时间线",
    val blockedThreads: List<String> = emptyList(),
    val blockedUsers: List<String> = emptyList(),
    val blockedKeywords: List<String> = emptyList(),
    val timelineForumFilter: TimelineForumFilter = TimelineForumFilter.NONE
)
