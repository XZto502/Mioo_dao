package com.mioo.dao.data.repository

import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.local.FloorBookmarkDao
import com.mioo.dao.data.local.FloorBookmarkEntity
import com.mioo.dao.data.local.DraftDao
import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.HistoryEntity
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.TimelineForumFilterMode
import com.mioo.dao.data.local.PostActionHistoryDao
import com.mioo.dao.data.local.ProgressDao
import com.mioo.dao.data.local.ThreadProgressEntity
import com.mioo.dao.data.local.ReaderProgressEntity
import com.mioo.dao.data.local.HistoryType
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** 通用备份/恢复。备份段常量与文件里的顶层键一致。 */
@Singleton
class BackupRepository @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val historyDao: HistoryDao,
    private val draftDao: DraftDao,
    private val postActionHistoryDao: PostActionHistoryDao,
    private val progressDao: ProgressDao,
    private val floorBookmarkDao: FloorBookmarkDao,
    @ApplicationContext private val context: Context
) {
    companion object {
        const val SECTION_COOKIES = "cookies"
        const val SECTION_HISTORY = "history"
        const val SECTION_REPLIES = "replyHistory"
        const val SECTION_NEW_THREADS = "newThreadHistory"
        const val SECTION_BOOKMARKS = "bookmarks"
        const val SECTION_FLOOR_BOOKMARKS = "floorBookmarks"
        const val SECTION_CLOUD_FOLDERS = "cloudFolders"
        const val SECTION_DRAFTS = "drafts"
        const val SECTION_SETTINGS = "settings"
        const val SECTION_BLOCKS = "blocks"
        val ALL_SECTIONS = listOf(
            SECTION_COOKIES, SECTION_HISTORY, SECTION_REPLIES, SECTION_NEW_THREADS, SECTION_BOOKMARKS,
            SECTION_CLOUD_FOLDERS, SECTION_DRAFTS, SECTION_SETTINGS, SECTION_BLOCKS, SECTION_FLOOR_BOOKMARKS
        )
        private const val VERSION = 4
    }

    /** 各段恢复条数，-1 表示文件里没有该段。 */
    data class ImportResult(
        val cookies: Int = -1,
        val history: Int = -1,
        val replyHistory: Int = -1,
        val newThreadHistory: Int = -1,
        val bookmarks: Int = -1,
        val cloudFolders: Int = -1,
        val drafts: Int = -1,
        val settings: Boolean = false,
        val blocks: Boolean = false,
        val floorBookmarks: Int = -1,
        val legacyCookiesOnly: Boolean = false
    )

    suspend fun exportBackup(sections: Set<String>): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        if (SECTION_COOKIES in sections) {
            // 结构同旧版 v1 的顶层字段，但收在 "cookies" 键下
            val obj = JSONObject()
            val cookiesArr = JSONArray()
            settingsDataStore.cookiesListFlow.first().forEach { cookiesArr.put(it) }
            obj.put("cookies", cookiesArr)
            val notesObj = JSONObject()
            settingsDataStore.cookieNotesFlow.first().forEach { (k, v) -> notesObj.put(k, v) }
            obj.put("cookieNotes", notesObj)
            obj.put("authCookie", settingsDataStore.authCookieFlow.first() ?: "")
            obj.put("selectedCookieIndex", settingsDataStore.selectedCookieIndexFlow.first())
            root.put(SECTION_COOKIES, obj)
        }

        if (SECTION_HISTORY in sections) {
            val arr = JSONArray()
            // getAllHistory 带 LIMIT 参数，备份取全量
            historyDao.getAllHistory(Int.MAX_VALUE).first().forEach { h ->
                val o = JSONObject()
                o.put("id", h.id)
                o.put("fid", h.fid ?: JSONObject.NULL)
                o.put("content", h.content)
                o.put("userid", h.userid)
                o.put("now", h.now)
                o.put("title", h.title ?: JSONObject.NULL)
                o.put("name", h.name ?: JSONObject.NULL)
                o.put("timestamp", h.timestamp)
                o.put("forumName", h.forumName)
                o.put("imageUrl", h.imageUrl ?: JSONObject.NULL)
                arr.put(o)
            }
            root.put(SECTION_HISTORY, arr)
            val positions = JSONArray()
            progressDao.getAll().forEach { p -> positions.put(JSONObject().apply {
                put("threadId", p.threadId); put("page", p.page); put("firstVisibleIndex", p.firstVisibleIndex)
                put("scrollOffset", p.scrollOffset); put("anchorPostId", p.anchorPostId ?: JSONObject.NULL)
                put("updatedAt", p.updatedAt)
            }) }
            root.put("readingProgress", positions)
            val readers = JSONArray()
            progressDao.allReaders().forEach { p ->
                readers.put(JSONObject().apply {
                    put("threadId", p.threadId)
                    put("postId", p.postId)
                    put("page", p.page)
                    put("charOffset", p.charOffset)
                    put("poOnly", p.poOnly)
                })
            }
            root.put("readerProgress", readers)
        }

        listOf(SECTION_REPLIES to HistoryType.REPLY, SECTION_NEW_THREADS to HistoryType.NEW_THREAD).forEach { (key, type) ->
            if (key in sections) {
                val array = JSONArray()
                postActionHistoryDao.observe(type.name).first().forEach { array.put(encodePostAction(it)) }
                root.put(key, array)
            }
        }

        if (SECTION_BOOKMARKS in sections) {
            val arr = JSONArray()
            historyDao.getAllBookmarks().first().forEach { b ->
                val o = JSONObject()
                o.put("id", b.id)
                o.put("fid", b.fid ?: JSONObject.NULL)
                o.put("content", b.content)
                o.put("userid", b.userid)
                o.put("now", b.now)
                o.put("title", b.title ?: JSONObject.NULL)
                o.put("name", b.name ?: JSONObject.NULL)
                o.put("timestamp", b.timestamp)
                o.put("lastReadReplyCount", b.lastReadReplyCount)
                o.put("lastKnownReplyCount", b.lastKnownReplyCount)
                arr.put(o)
            }
            root.put(SECTION_BOOKMARKS, arr)
        }

        if (SECTION_FLOOR_BOOKMARKS in sections) {
            val arr = JSONArray()
            floorBookmarkDao.observeAll().first().forEach { b ->
                arr.put(JSONObject().apply {
                    put("threadId", b.threadId); put("postId", b.postId); put("page", b.page)
                    put("poOnly", b.poOnly); put("threadTitle", b.threadTitle); put("excerpt", b.excerpt)
                    put("imageUrl", b.imageUrl ?: JSONObject.NULL); put("note", b.note)
                    put("savedAt", b.savedAt); put("updatedAt", b.updatedAt)
                })
            }
            root.put(SECTION_FLOOR_BOOKMARKS, arr)
        }

        if (SECTION_CLOUD_FOLDERS in sections) {
            val folders = settingsDataStore.feedFoldersFlow.first()
            val lastFolder = settingsDataStore.lastFeedFolderFlow.first()
            root.put(SECTION_CLOUD_FOLDERS, JSONObject(CloudFoldersBackupCodec.encodeMap(folders, lastFolder)))
        }

        if (SECTION_DRAFTS in sections) {
            val arr = JSONArray()
            draftDao.getAll().first().forEach { d ->
                val o = JSONObject()
                // id 为自增主键，不导出
                o.put("type", d.type)
                o.put("targetId", d.targetId)
                o.put("targetName", d.targetName)
                o.put("title", d.title ?: JSONObject.NULL)
                o.put("name", d.name ?: JSONObject.NULL)
                o.put("content", d.content)
                o.put("updatedAt", d.updatedAt)
                arr.put(o)
            }
            root.put(SECTION_DRAFTS, arr)
        }

        if (SECTION_SETTINGS in sections) {
            val o = JSONObject()
            o.put("themeMode", settingsDataStore.themeModeFlow.first())
            val themeSchedule = settingsDataStore.themeScheduleFlow.first()
            o.put("themeScheduleEnabled", themeSchedule.enabled)
            o.put("themeDarkStartHour", themeSchedule.darkStartHour)
            o.put("themeDarkStartMinute", themeSchedule.darkStartMinute)
            o.put("themeDarkEndHour", themeSchedule.darkEndHour)
            o.put("themeDarkEndMinute", themeSchedule.darkEndMinute)
            o.put("themeColor", settingsDataStore.themeColorFlow.first())
            o.put("fontSizeScale", settingsDataStore.fontSizeScaleFlow.first().toDouble())
            o.put("lineHeightScale", settingsDataStore.lineHeightScaleFlow.first().toDouble())
            o.put("chineseFont", settingsDataStore.chineseFontFlow.first())
            o.put("englishFont", settingsDataStore.englishFontFlow.first())
            o.put("networkCompatibilityEnabled", settingsDataStore.networkCompatibilityFlow.first())
            o.put("dataSaverEnabled", settingsDataStore.dataSaverEnabledFlow.first())
            o.put("glassEffectEnabled", settingsDataStore.glassEffectEnabledFlow.first())
            o.put("quoteAutoDisplayEnabled", settingsDataStore.quoteAutoDisplayFlow.first())
            o.put("inlineFreeCopyEnabled", settingsDataStore.inlineFreeCopyEnabledFlow.first())
            o.put("threadTopBarSubtitleMode", settingsDataStore.threadTopBarSubtitleModeFlow.first().name)
            o.put("novelReaderSettings", settingsDataStore.novelReaderSettingsFlow.first().toJsonString())
            o.put("uiStyle", settingsDataStore.uiStyleFlow.first().name)
            o.put("showShareCardBranding", settingsDataStore.showShareCardBrandingFlow.first())
            o.put("draftBoxEnabled", settingsDataStore.draftBoxEnabledFlow.first())
            val offlinePolicy = settingsDataStore.offlineUpdatePolicy.first()
            o.put("scrollTouchGuardEnabled", settingsDataStore.scrollTouchGuardFlow.first())
            o.put("swipeBackEnabled", settingsDataStore.swipeBackEnabledFlow.first())
            o.put("swipeBackDirection", settingsDataStore.swipeBackDirectionFlow.first().name)
            o.put("updateChannel", settingsDataStore.updateChannelFlow.first().name)
            o.put("offlineAutoUpdate", offlinePolicy.first)
            o.put("offlineWifiOnly", offlinePolicy.second)
            o.put("subscriptionQuietHoursEnabled", settingsDataStore.subscriptionQuietHoursFlow.first())
            val quietConfig = settingsDataStore.subscriptionQuietHoursConfigFlow.first()
            o.put("subscriptionQuietStartHour", quietConfig.startHour)
            o.put("subscriptionQuietStartMinute", quietConfig.startMinute)
            o.put("subscriptionQuietEndHour", quietConfig.endHour)
            o.put("subscriptionQuietEndMinute", quietConfig.endMinute)
            o.put("enableCreatorMode", settingsDataStore.creatorModeFlow.first())
            o.put("creatorReplyStyle", settingsDataStore.creatorReplyStyleFlow.first().name)
            o.put("replyBarAutoHide", settingsDataStore.replyBarAutoHideFlow.first())
            o.put("confirmCookieBeforeSend", settingsDataStore.confirmCookieBeforeSendFlow.first())
            o.put("smartPreloadMode", settingsDataStore.smartPreloadModeFlow.first())
            o.put("preloadCount", settingsDataStore.preloadCountFlow.first())
            o.put("subscriptionNotificationsEnabled", settingsDataStore.subscriptionNotificationsFlow.first())
            o.put("localBookmarksNotifyEnabled", settingsDataStore.localBookmarksNotifyEnabledFlow.first())
            o.put("notificationIntervalMinutes", settingsDataStore.notificationIntervalMinutesFlow.first())
            o.put("cacheLimitMb", settingsDataStore.cacheLimitMbFlow.first())
            root.put(SECTION_SETTINGS, o)
        }

        if (SECTION_BLOCKS in sections) {
            val o = JSONObject()
            fun putList(key: String, list: List<String>) {
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                o.put(key, arr)
            }
            putList("blockedThreads", settingsDataStore.blockedThreadsFlow.first())
            putList("blockedUsers", settingsDataStore.blockedUsersFlow.first())
            putList("blockedKeywords", settingsDataStore.blockedKeywordsFlow.first())
            putList("pinnedForums", settingsDataStore.pinnedForumsFlow.first())
            putList("expandedForumGroups", settingsDataStore.expandedForumGroupsFlow.first())
            o.put("timelineGroupExpanded", settingsDataStore.timelineGroupExpandedFlow.first())
            val timelineFilter = settingsDataStore.timelineForumFilterFlow.first()
            o.put("timelineFilterMode", timelineFilter.mode.name)
            putList("timelineFilterForums", timelineFilter.forumIds)
            root.put(SECTION_BLOCKS, o)
        }

        root.toString(2)
    }

    suspend fun importBackup(json: String): ImportResult = withContext(Dispatchers.IO) {
        val root = JSONObject(json)

        val version = if (root.has("version")) root.optInt("version", -1) else 1
        require(version in 1..VERSION) { "不支持此备份版本" }
        val legacy = version == 1 && root.optJSONArray(SECTION_COOKIES) != null
        val postActionSections = listOf(SECTION_REPLIES to HistoryType.REPLY, SECTION_NEW_THREADS to HistoryType.NEW_THREAD)
        if (!legacy) {
            require((ALL_SECTIONS + "readingProgress").any { root.has(it) && !root.isNull(it) }) { "文件没有可恢复的备份内容" }
            for (key in listOf(SECTION_COOKIES, SECTION_SETTINGS, SECTION_BLOCKS)) {
                require(!root.has(key) || root.isNull(key) || root.optJSONObject(key) != null) { "备份段格式无效：$key" }
            }
            for (key in listOf(SECTION_HISTORY, SECTION_REPLIES, SECTION_NEW_THREADS, SECTION_BOOKMARKS, SECTION_FLOOR_BOOKMARKS, SECTION_DRAFTS, "readingProgress", "readerProgress")) {
                require(!root.has(key) || root.isNull(key) || root.optJSONArray(key) != null) { "备份段格式无效：$key" }
            }
            root.optJSONObject(SECTION_COOKIES)?.let {
                require(it.optJSONArray("cookies") != null) { "饼干备份格式无效" }
            }
            if (root.has(SECTION_CLOUD_FOLDERS) && !root.isNull(SECTION_CLOUD_FOLDERS)) {
                require(CloudFoldersBackupCodec.decodeJson(root.get(SECTION_CLOUD_FOLDERS).toString()) != null) {
                    "订阅备份格式无效"
                }
            }
            // Verify all attachment payloads before the first settings/DB write. Only hold
            // one decoded image at a time; the actual import reads the same immutable JSON.
            for ((key, type) in postActionSections) {
                root.optJSONArray(key)?.let { records ->
                    for (index in 0 until records.length()) {
                        currentCoroutineContext().ensureActive()
                        val record = records.optJSONObject(index) ?: continue
                        try {
                            PostActionBackupCodec.validate(record.toString(), type)
                        } catch (e: IllegalArgumentException) {
                            throw IllegalArgumentException("${type.label}第 ${index + 1} 条的图片数据无效，未恢复任何内容", e)
                        }
                    }
                }
            }
        }
        val progress = BackupRestoreProgress()

        // 旧版纯饼干备份（v1）：顶层就有 cookies 数组
        if (legacy) {
            return@withContext progress.applySection("发言饼干") {
                val cookies = parseCookieList(root.optJSONArray(SECTION_COOKIES))
                settingsDataStore.saveCookiesList(cookies)
                settingsDataStore.saveCookieNotes(parseCookieNotes(root.optJSONObject("cookieNotes")))
                val auth = root.optString("authCookie", "")
                if (auth.isNotBlank()) {
                    settingsDataStore.saveAuthCookie(auth)
                } else if (cookies.isNotEmpty()) {
                    // 未带鉴权饼干：默认跟随第一块导入的饼干
                    settingsDataStore.saveAuthCookie(cookies.first())
                }
                if (cookies.isNotEmpty()) {
                    val selected = root.optInt("selectedCookieIndex", 0)
                        .coerceIn(0, cookies.size - 1)
                    settingsDataStore.saveSelectedCookieIndex(selected)
                    settingsDataStore.saveUserHash(cookies[selected])
                }
                ImportResult(cookies = cookies.size, legacyCookiesOnly = true)
            }
        }

        // v2：按文件里实际存在的段恢复
        var cookiesCount = -1
        var historyCount = -1
        var replyCount = -1
        var newThreadCount = -1
        var bookmarksCount = -1
        var cloudFoldersCount = -1
        var draftsCount = -1
        var settingsRestored = false
        var blocksRestored = false
        var floorBookmarksCount = -1

        root.optJSONObject(SECTION_COOKIES)?.let { obj ->
            progress.applySection("发言饼干") {
                val cookies = parseCookieList(obj.optJSONArray("cookies"))
                settingsDataStore.saveCookiesList(cookies)
                settingsDataStore.saveCookieNotes(parseCookieNotes(obj.optJSONObject("cookieNotes")))
                val auth = obj.optString("authCookie", "")
                if (auth.isNotBlank()) {
                    settingsDataStore.saveAuthCookie(auth)
                } else if (cookies.isNotEmpty()) {
                    // 未带鉴权饼干：默认跟随第一块导入的饼干
                    settingsDataStore.saveAuthCookie(cookies.first())
                }
                if (cookies.isNotEmpty()) {
                    val selected = obj.optInt("selectedCookieIndex", 0)
                        .coerceIn(0, cookies.size - 1)
                    settingsDataStore.saveSelectedCookieIndex(selected)
                    settingsDataStore.saveUserHash(cookies[selected])
                }
                cookiesCount = cookies.size
            }
        }

        root.optJSONArray(SECTION_HISTORY)?.let { arr ->
            progress.applySection("浏览历史") {
                val entities = mutableListOf<HistoryEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    entities.add(
                        HistoryEntity(
                            id = o.optString("id"),
                            fid = o.optNullableString("fid"),
                            content = o.optString("content"),
                            userid = o.optString("userid"),
                            now = o.optString("now"),
                            title = o.optNullableString("title"),
                            name = o.optNullableString("name"),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            forumName = o.optString("forumName"),
                            imageUrl = o.optNullableString("imageUrl")
                        )
                    )
                }
                if (entities.isNotEmpty()) historyDao.insertHistories(entities)
                historyCount = entities.size
            }
        }

        root.optJSONArray("readingProgress")?.let { array ->
            progress.applySection("阅读位置") {
                val positions = (0 until array.length()).mapNotNull { index ->
                    val o = array.optJSONObject(index) ?: return@mapNotNull null
                    val id = o.optString("threadId").takeIf { it.toLongOrNull()?.let { n -> n > 0 } == true } ?: return@mapNotNull null
                    ThreadProgressEntity(id, o.optInt("page", 1).coerceAtLeast(1), o.optInt("firstVisibleIndex", 0).coerceAtLeast(0),
                        o.optInt("scrollOffset", 0).coerceAtLeast(0), o.optNullableString("anchorPostId"), o.optLong("updatedAt", System.currentTimeMillis()))
                }
                progressDao.upsertAll(positions)
            }
        }
        root.optJSONArray("readerProgress")?.let { array ->
            progress.applySection("阅读模式位置") {
                val readers = (0 until array.length()).mapNotNull { index ->
                    val o = array.optJSONObject(index) ?: return@mapNotNull null
                    val threadId = o.optString("threadId")
                    val postId = o.optString("postId")
                    if ((threadId.toLongOrNull() ?: 0) <= 0 ||
                        (postId.toLongOrNull() ?: 0) <= 0 || postId == "9999999") return@mapNotNull null
                    ReaderProgressEntity(
                        threadId, postId, o.optInt("page", 1).coerceAtLeast(1),
                        o.optInt("charOffset", 0).coerceAtLeast(0), o.optBoolean("poOnly", false)
                    )
                }
                progressDao.saveReaders(readers)
            }
        }
        postActionSections.forEach { (key, type) ->
            root.optJSONArray(key)?.let { array ->
                progress.applySection(type.label) {
                    val records = (0 until array.length()).mapNotNull { index ->
                        array.optJSONObject(index)?.let { decodePostAction(it, context, type) }
                    }
                    postActionHistoryDao.upsertAll(records)
                    if (type == HistoryType.REPLY) replyCount = records.size else newThreadCount = records.size
                }
            }
        }

        root.optJSONArray(SECTION_BOOKMARKS)?.let { arr ->
            progress.applySection("本地收藏") {
                val entities = mutableListOf<BookmarkEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    entities.add(
                        BookmarkEntity(
                            id = o.optString("id"),
                            fid = o.optNullableString("fid"),
                            content = o.optString("content"),
                            userid = o.optString("userid"),
                            now = o.optString("now"),
                            title = o.optNullableString("title"),
                            name = o.optNullableString("name"),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            lastReadReplyCount = o.optInt("lastReadReplyCount", 0),
                            lastKnownReplyCount = o.optInt("lastKnownReplyCount", 0)
                        )
                    )
                }
                if (entities.isNotEmpty()) historyDao.insertBookmarks(entities)
                bookmarksCount = entities.size
            }
        }

        root.optJSONArray(SECTION_FLOOR_BOOKMARKS)?.let { arr ->
            progress.applySection("楼层收藏") {
                val imported = (0 until arr.length()).mapNotNull { index ->
                    val o = arr.optJSONObject(index) ?: return@mapNotNull null
                    val threadId = o.optString("threadId").takeIf(String::isNotBlank) ?: return@mapNotNull null
                    val postId = o.optString("postId").takeIf(String::isNotBlank) ?: return@mapNotNull null
                    FloorBookmarkEntity(
                        threadId = threadId,
                        postId = postId,
                        // A quote can be saved before its source page is known. Zero means no hint.
                        page = o.optInt("page", 0).coerceAtLeast(0),
                        poOnly = o.optBoolean("poOnly", false),
                        threadTitle = o.optString("threadTitle"),
                        excerpt = o.optString("excerpt"),
                        imageUrl = o.optNullableString("imageUrl"),
                        note = o.optString("note"),
                        savedAt = o.optLong("savedAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", o.optLong("savedAt", System.currentTimeMillis()))
                    )
                }
                val existing = floorBookmarkDao.observeAll().first().associateBy { it.threadId to it.postId }
                val merged = mergeFloorBookmarks(existing.values.toList(), imported)
                floorBookmarkDao.upsertAll(merged)
                floorBookmarksCount = imported.size
            }
        }

        if (root.has(SECTION_CLOUD_FOLDERS) && !root.isNull(SECTION_CLOUD_FOLDERS)) {
            progress.applySection("订阅") {
                val existing = settingsDataStore.feedFoldersFlow.first()
                val backup = CloudFoldersBackupCodec.decodeJson(root.get(SECTION_CLOUD_FOLDERS).toString(), existing)
                    ?: throw IllegalArgumentException("订阅备份格式无效")
                val merged = mergeFeedFolders(existing, backup.folders)
                settingsDataStore.saveFeedFolders(merged)
                resolveRestoredLastFeedFolder(backup.lastFeedFolder, merged)?.let { resolved ->
                    settingsDataStore.saveLastFeedFolder(resolved)
                }
                cloudFoldersCount = backup.folders.size
            }
        }

        root.optJSONArray(SECTION_DRAFTS)?.let { arr ->
            progress.applySection("草稿箱") {
                var count = 0
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val parsed = DraftEntity(
                        type = o.optString("type"),
                        targetId = o.optString("targetId"),
                        targetName = o.optString("targetName"),
                        title = o.optNullableString("title"),
                        name = o.optNullableString("name"),
                        content = o.optString("content"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                    if (parsed.isReply) {
                        draftDao.importReply(parsed)
                    } else {
                        val existing = draftDao.findIdentical(parsed.type, parsed.targetId, parsed.title, parsed.name, parsed.content, parsed.updatedAt)
                        draftDao.upsert(if (existing != null) parsed.copy(id = existing.id) else parsed)
                    }
                    count++
                }
                draftsCount = count
            }
        }

        root.optJSONObject(SECTION_SETTINGS)?.let { o ->
            progress.applySection("应用设置") {
                // 只恢复文件里出现的键，缺键跳过
                if (o.has("themeMode")) settingsDataStore.saveThemeMode(o.optString("themeMode"))
                if (o.has("themeScheduleEnabled")) {
                    settingsDataStore.saveThemeScheduleEnabled(o.optBoolean("themeScheduleEnabled", false))
                }
                if (o.has("themeDarkStartHour") ||
                    o.has("themeDarkStartMinute") ||
                    o.has("themeDarkEndHour") ||
                    o.has("themeDarkEndMinute")
                ) {
                    val current = settingsDataStore.themeScheduleFlow.first()
                    settingsDataStore.saveThemeSchedule(
                        startHour = o.optInt("themeDarkStartHour", current.darkStartHour),
                        startMinute = o.optInt("themeDarkStartMinute", current.darkStartMinute),
                        endHour = o.optInt("themeDarkEndHour", current.darkEndHour),
                        endMinute = o.optInt("themeDarkEndMinute", current.darkEndMinute)
                    )
                }
                if (o.has("themeColor")) settingsDataStore.saveThemeColor(o.optString("themeColor"))
                if (o.has("fontSizeScale")) settingsDataStore.saveFontSizeScale(o.optDouble("fontSizeScale").toFloat())
                if (o.has("lineHeightScale")) settingsDataStore.saveLineHeightScale(o.optDouble("lineHeightScale").toFloat())
                if (o.has("chineseFont")) settingsDataStore.saveChineseFont(o.optString("chineseFont"))
                if (o.has("englishFont")) settingsDataStore.saveEnglishFont(o.optString("englishFont"))
                if (o.has("networkCompatibilityEnabled")) settingsDataStore.saveNetworkCompatibility(o.optBoolean("networkCompatibilityEnabled"))
                if (o.has("dataSaverEnabled")) settingsDataStore.saveDataSaverEnabled(o.optBoolean("dataSaverEnabled"))
                if (o.has("glassEffectEnabled")) settingsDataStore.saveGlassEffectEnabled(o.optBoolean("glassEffectEnabled"))
                if (o.has("quoteAutoDisplayEnabled")) settingsDataStore.saveQuoteAutoDisplay(o.optBoolean("quoteAutoDisplayEnabled"))
                if (o.has("inlineFreeCopyEnabled")) settingsDataStore.saveInlineFreeCopyEnabled(o.optBoolean("inlineFreeCopyEnabled", false))
                if (o.has("threadTopBarSubtitleMode")) {
                    settingsDataStore.saveThreadTopBarSubtitleMode(
                        com.mioo.dao.data.model.ThreadTopBarSubtitleMode.fromStored(o.optString("threadTopBarSubtitleMode"))
                    )
                }
                if (o.has("novelReaderSettings")) {
                    val raw = o.opt("novelReaderSettings")
                    val json = when (raw) {
                        is JSONObject -> raw.toString()
                        is String -> raw
                        else -> null
                    }
                    if (json != null) {
                        settingsDataStore.saveNovelReaderSettings(
                            com.mioo.dao.data.model.NovelReaderSettings.fromJsonString(json)
                        )
                    }
                }
                if (o.has("uiStyle")) {
                    settingsDataStore.saveUiStyle(
                        com.mioo.dao.data.model.UiStyle.fromStored(o.optString("uiStyle"))
                    )
                }
                if (o.has("showShareCardBranding")) settingsDataStore.setShowShareCardBranding(o.optBoolean("showShareCardBranding", true))
                if (o.has("scrollTouchGuardEnabled")) settingsDataStore.saveScrollTouchGuard(o.optBoolean("scrollTouchGuardEnabled", false))
                if (o.has("swipeBackEnabled")) settingsDataStore.saveSwipeBackEnabled(o.optBoolean("swipeBackEnabled", true))
                if (o.has("swipeBackDirection")) {
                    settingsDataStore.saveSwipeBackDirection(
                        com.mioo.dao.data.model.SwipeBackDirection.fromStored(o.optString("swipeBackDirection"))
                    )
                }
                if (o.has("updateChannel")) {
                    val channel = runCatching { com.mioo.dao.utils.UpdateChannel.valueOf(o.optString("updateChannel")) }
                        .getOrDefault(com.mioo.dao.utils.UpdateChannel.STABLE)
                    settingsDataStore.saveUpdateChannel(channel)
                }
                if (o.has("offlineAutoUpdate")) settingsDataStore.saveOfflineUpdateEnabled(o.optBoolean("offlineAutoUpdate", false))
                if (o.has("offlineWifiOnly")) settingsDataStore.saveOfflineUpdateWifiOnly(o.optBoolean("offlineWifiOnly", true))
                if (o.has("enableCreatorMode")) settingsDataStore.saveCreatorMode(o.optBoolean("enableCreatorMode"))
                if (o.has("creatorReplyStyle")) {
                    settingsDataStore.saveCreatorReplyStyle(
                        com.mioo.dao.data.model.CreatorReplyStyle.fromStored(o.optString("creatorReplyStyle"))
                    )
                }
                if (o.has("replyBarAutoHide")) settingsDataStore.saveReplyBarAutoHide(o.optBoolean("replyBarAutoHide", true))
                if (o.has("draftBoxEnabled")) settingsDataStore.saveDraftBoxEnabled(o.optBoolean("draftBoxEnabled"))
                if (o.has("confirmCookieBeforeSend")) settingsDataStore.saveConfirmCookieBeforeSend(o.optBoolean("confirmCookieBeforeSend"))
                if (o.has("smartPreloadMode")) settingsDataStore.saveSmartPreloadMode(o.optString("smartPreloadMode"))
                if (o.has("preloadCount")) settingsDataStore.savePreloadCount(o.optInt("preloadCount"))
                if (o.has("subscriptionNotificationsEnabled")) settingsDataStore.saveSubscriptionNotifications(o.optBoolean("subscriptionNotificationsEnabled"))
                if (o.has("localBookmarksNotifyEnabled")) settingsDataStore.saveLocalBookmarksNotifyEnabled(o.optBoolean("localBookmarksNotifyEnabled", true))
                if (o.has("subscriptionQuietHoursEnabled")) settingsDataStore.saveSubscriptionQuietHours(o.optBoolean("subscriptionQuietHoursEnabled", false))
                if (o.has("subscriptionQuietStartHour") ||
                    o.has("subscriptionQuietEndHour") ||
                    o.has("subscriptionQuietStartMinute") ||
                    o.has("subscriptionQuietEndMinute")
                ) {
                    val current = settingsDataStore.subscriptionQuietHoursConfigFlow.first()
                    settingsDataStore.saveSubscriptionQuietHoursRange(
                        startHour = o.optInt("subscriptionQuietStartHour", current.startHour),
                        endHour = o.optInt("subscriptionQuietEndHour", current.endHour),
                        startMinute = o.optInt("subscriptionQuietStartMinute", current.startMinute),
                        endMinute = o.optInt("subscriptionQuietEndMinute", current.endMinute)
                    )
                }
                if (o.has("notificationIntervalMinutes")) settingsDataStore.saveNotificationIntervalMinutes(o.optInt("notificationIntervalMinutes"))
                if (o.has("cacheLimitMb")) settingsDataStore.saveCacheLimitMb(o.optInt("cacheLimitMb"))
                settingsRestored = true
            }
        }

        root.optJSONObject(SECTION_BLOCKS)?.let { o ->
            progress.applySection("屏蔽与板块") {
                if (o.has("blockedThreads")) settingsDataStore.saveBlockedThreads(parseStringList(o.optJSONArray("blockedThreads")))
                if (o.has("blockedUsers")) settingsDataStore.saveBlockedUsers(parseStringList(o.optJSONArray("blockedUsers")))
                if (o.has("blockedKeywords")) settingsDataStore.saveBlockedKeywords(parseStringList(o.optJSONArray("blockedKeywords")))
                if (o.has("pinnedForums")) settingsDataStore.savePinnedForums(parseStringList(o.optJSONArray("pinnedForums")))
                if (o.has("expandedForumGroups")) settingsDataStore.saveExpandedForumGroups(parseStringList(o.optJSONArray("expandedForumGroups")))
                if (o.has("timelineGroupExpanded")) settingsDataStore.saveTimelineGroupExpanded(o.optBoolean("timelineGroupExpanded", true))
                if (o.has("timelineFilterMode") || o.has("timelineFilterForums")) {
                    val mode = TimelineForumFilterMode.fromStored(o.optString("timelineFilterMode", ""))
                    val forumIds = parseStringList(o.optJSONArray("timelineFilterForums"))
                    settingsDataStore.saveTimelineForumFilter(TimelineForumFilter(mode, forumIds))
                }
                blocksRestored = true
            }
        }

        ImportResult(
            cookies = cookiesCount,
            history = historyCount,
            replyHistory = replyCount,
            newThreadHistory = newThreadCount,
            bookmarks = bookmarksCount,
            cloudFolders = cloudFoldersCount,
            drafts = draftsCount,
            settings = settingsRestored,
            blocks = blocksRestored,
            floorBookmarks = floorBookmarksCount
        )
    }

    private fun parseCookieList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val c = arr.optString(i, "")
            if (c.isNotBlank() && c !in list) list.add(c)
        }
        return list
    }

    private fun parseCookieNotes(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val notes = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            notes[k] = obj.optString(k, "")
        }
        return notes
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) list.add(s)
        }
        return list
    }
}

/** JSON 里缺键或显式 null 时返回 null（isNull 对缺键同样为 true）。 */
private fun JSONObject.optNullableString(key: String): String? =
    if (isNull(key)) null else optString(key)
