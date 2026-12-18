package com.mioo.dao.notification

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import androidx.annotation.RequiresApi
import com.mioo.dao.MainActivity
import com.mioo.dao.R
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionNotifyMode
import com.mioo.dao.data.local.SubscriptionWatchDao
import com.mioo.dao.data.local.SubscriptionWatchEntity
import com.mioo.dao.data.local.SubscriptionWatchSource
import com.mioo.dao.data.local.ThreadContentPreviewRow
import com.mioo.dao.data.model.ThemeMode
import com.mioo.dao.ui.screens.settings.SettingsSectionIds
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SubscriptionWidgetEntryPoint {
    fun subscriptionWatchDao(): SubscriptionWatchDao
    fun historyDao(): HistoryDao
    fun cacheDao(): CacheDao
    fun cloudFeedDao(): CloudFeedDao
    fun settingsDataStore(): SettingsDataStore
    fun subscriptionScheduler(): SubscriptionScheduler
}

class SubscriptionWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.mioo.dao.action.WIDGET_SUBSCRIPTION_REFRESH"
        const val ACTION_SYNC_UPDATE = "com.mioo.dao.action.WIDGET_SUBSCRIPTION_SYNC"
        const val ACTION_WIDGET_PINNED = "com.mioo.dao.action.WIDGET_SUBSCRIPTION_PINNED"
        const val EXTRA_SCROLL_TO_TOP = "com.mioo.dao.extra.WIDGET_SCROLL_TO_TOP"
        const val EXTRA_FORCE_PREVIEW_PUBLISH = "com.mioo.dao.extra.WIDGET_FORCE_PREVIEW_PUBLISH"
        const val EXTRA_OPEN_TAB_INDEX = "com.mioo.dao.extra.WIDGET_OPEN_TAB_INDEX"
        const val EXTRA_OPEN_SETTINGS_SECTION = "com.mioo.dao.extra.WIDGET_OPEN_SETTINGS_SECTION"
        private const val REFRESH_THROTTLE_MS = 10_000L
        private const val REFRESH_TIMEOUT_MS = 20_000L
        private const val PREVIEW_PUBLISH_THROTTLE_MS = 15_000L
        private const val REQUEST_CODE_PINNED = 1002
        private const val REQUEST_CODE_LIST_TEMPLATE = 1003
        private const val REQUEST_CODE_OPEN_FAVORITES = 1004
        private const val REQUEST_CODE_OPEN_SUBSCRIPTION_SETTINGS = 1005

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val refreshAttemptSeq = AtomicLong(0L)

        @Volatile
        private var lastRefreshElapsedMs = 0L

        @Volatile
        private var lastPreviewPublishElapsedMs = 0L

        @Volatile
        private var lastUnreadCounts: Map<String, Int>? = null

        fun getPlacedWidgetIds(context: Context): IntArray {
            val appContext = context.applicationContext
            return runCatching {
                AppWidgetManager.getInstance(appContext)
                    .getAppWidgetIds(ComponentName(appContext, SubscriptionWidgetProvider::class.java))
            }.getOrDefault(IntArray(0))
        }

        fun getPlacedWidgetCount(context: Context): Int = getPlacedWidgetIds(context).size

        fun requestUpdate(
            context: Context,
            scrollToTop: Boolean = false,
            forcePreviewPublish: Boolean = false
        ) {
            val appContext = context.applicationContext
            val ids = getPlacedWidgetIds(appContext)
            if (ids.isNotEmpty()) {
                val intent = Intent(appContext, SubscriptionWidgetProvider::class.java).apply {
                    action = ACTION_SYNC_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    putExtra(EXTRA_SCROLL_TO_TOP, scrollToTop)
                    putExtra(EXTRA_FORCE_PREVIEW_PUBLISH, forcePreviewPublish)
                }
                runCatching { appContext.sendBroadcast(intent) }
            } else {
                widgetScope.launch {
                    runCatching { publishSystemWidgetPreview(appContext, force = forcePreviewPublish) }
                }
            }
        }

        suspend fun loadLivePreviewSnapshot(context: Context): SubscriptionWidgetSnapshot {
            val appContext = context.applicationContext
            return withContext(Dispatchers.IO) {
                loadSnapshot(appContext, maxRows = 2, isRefreshing = false, forPreview = true)
            }
        }

        internal suspend fun loadWidgetSnapshotForService(appContext: Context): SubscriptionWidgetSnapshot {
            return loadSnapshot(
                appContext = appContext,
                maxRows = SubscriptionWidgetStateBuilder.MAX_SLOTS,
                isRefreshing = false,
                forPreview = false
            )
        }

        internal suspend fun loadThemeSpec(appContext: Context): WidgetThemeSpec {
            val settingsDataStore = EntryPointAccessors.fromApplication(
                appContext,
                SubscriptionWidgetEntryPoint::class.java
            ).settingsDataStore()
            val themeColor = settingsDataStore.themeColorFlow.first()
            val themeModeStr = settingsDataStore.themeModeFlow.first()
            val themeMode = runCatching { ThemeMode.valueOf(themeModeStr) }.getOrDefault(ThemeMode.SYSTEM)
            val themeSchedule = settingsDataStore.themeScheduleFlow.first()
            val scheduledDark = if (themeSchedule.enabled) {
                com.mioo.dao.ui.theme.ThemeSchedulePolicy.isDarkNow(themeSchedule)
            } else {
                null
            }
            return resolveWidgetThemeSpec(appContext, themeColor, themeMode, scheduledDark = scheduledDark)
        }

        internal fun buildItemRemoteViews(
            context: Context,
            item: SubscriptionWidgetItem,
            themeSpec: WidgetThemeSpec? = null
        ): RemoteViews {
            val rowViews = RemoteViews(context.packageName, R.layout.widget_subscription_item)
            rowViews.setTextViewText(R.id.widget_item_title, item.title)
            rowViews.setTextViewText(R.id.widget_item_meta, item.metaText)
            rowViews.setViewVisibility(
                R.id.widget_item_po_tag,
                if (item.isPoOnly) View.VISIBLE else View.GONE
            )

            val isUnread = item.unreadCount > 0
            rowViews.setInt(
                R.id.widget_item_root,
                "setBackgroundResource",
                if (isUnread) R.drawable.bg_widget_row_unread else R.drawable.bg_widget_row_read
            )
            rowViews.setViewVisibility(R.id.widget_item_bar, if (isUnread) View.VISIBLE else View.GONE)
            if (isUnread) {
                rowViews.setViewVisibility(R.id.widget_item_badge, View.VISIBLE)
                rowViews.setViewVisibility(R.id.widget_item_muted, View.GONE)
                rowViews.setTextViewText(R.id.widget_item_badge, item.unreadBadgeText)
            } else {
                rowViews.setViewVisibility(R.id.widget_item_badge, View.GONE)
                rowViews.setViewVisibility(R.id.widget_item_muted, View.VISIBLE)
                rowViews.setTextViewText(R.id.widget_item_muted, item.rightMutedText)
            }
            if (themeSpec != null) {
                applyItemTheme(rowViews, isUnread, themeSpec)
            }

            val fillInIntent = Intent().apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("mioodao://thread/${item.threadId}")
                putExtra(SubscriptionNotifier.EXTRA_THREAD_ID, item.threadId)
                putExtra(SubscriptionNotifier.EXTRA_JUMP_TO_LATEST, true)
            }
            rowViews.setOnClickFillInIntent(R.id.widget_item_root, fillInIntent)
            return rowViews
        }

        suspend fun publishSystemWidgetPreview(context: Context, force: Boolean = false) {
            if (Build.VERSION.SDK_INT < 35) return
            val nowElapsed = SystemClock.elapsedRealtime()
            if (!force && lastPreviewPublishElapsedMs != 0L &&
                nowElapsed - lastPreviewPublishElapsedMs < PREVIEW_PUBLISH_THROTTLE_MS
            ) {
                return
            }
            lastPreviewPublishElapsedMs = nowElapsed
            val appContext = context.applicationContext
            withContext(Dispatchers.IO) {
                val snapshot = loadSnapshot(
                    appContext = appContext,
                    maxRows = SubscriptionWidgetStateBuilder.MAX_SLOTS,
                    isRefreshing = false,
                    forPreview = true
                )
                val themeSpec = loadThemeSpec(appContext)
                val views = buildRemoteViews(appContext, snapshot, effectiveHeightDp = 200, themeSpec = themeSpec)
                val manager = AppWidgetManager.getInstance(appContext)
                val provider = ComponentName(appContext, SubscriptionWidgetProvider::class.java)
                runCatching {
                    val method = AppWidgetManager::class.java.getMethod(
                        "setWidgetPreview",
                        ComponentName::class.java,
                        Int::class.javaPrimitiveType,
                        RemoteViews::class.java
                    )
                    method.invoke(
                        manager,
                        provider,
                        AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                        views
                    )
                }
            }
        }

        suspend fun requestPinWidgetWithLivePreview(context: Context): Boolean {
            val appContext = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false

            val previewViews = withContext(Dispatchers.IO) {
                runCatching { publishSystemWidgetPreview(appContext, force = true) }
                val snapshot = loadSnapshot(
                    appContext = appContext,
                    maxRows = SubscriptionWidgetStateBuilder.MAX_SLOTS,
                    isRefreshing = false,
                    forPreview = true
                )
                val themeSpec = loadThemeSpec(appContext)
                buildRemoteViews(appContext, snapshot, effectiveHeightDp = 200, themeSpec = themeSpec)
            }

            val provider = ComponentName(appContext, SubscriptionWidgetProvider::class.java)
            val extras = Bundle().apply {
                putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
            }
            val callbackFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val successCallback = PendingIntent.getBroadcast(
                appContext,
                REQUEST_CODE_PINNED,
                Intent(appContext, SubscriptionWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_PINNED
                },
                callbackFlags
            )

            return withContext(Dispatchers.Main) {
                runCatching {
                    manager.requestPinAppWidget(provider, extras, successCallback)
                }.getOrDefault(false)
            }
        }

        private suspend fun loadContentPreviews(
            threadIds: List<String>,
            historyDao: HistoryDao,
            cacheDao: CacheDao
        ): Map<String, String> {
            if (threadIds.isEmpty()) return emptyMap()
            val result = HashMap<String, String>(threadIds.size)
            for (chunk in threadIds.distinct().chunked(400)) {
                val rows = ArrayList<ThreadContentPreviewRow>()
                runCatching { historyDao.getBookmarkContentPreviews(chunk) }.onSuccess { rows.addAll(it) }
                val missingAfterBookmark = chunk.filterNot { rowId -> rows.any { it.threadId == rowId } }
                if (missingAfterBookmark.isNotEmpty()) {
                    runCatching { cacheDao.getContentPreviewsForThreads(missingAfterBookmark) }.onSuccess { rows.addAll(it) }
                }
                val missingAfterCache = missingAfterBookmark.filterNot { rowId -> rows.any { it.threadId == rowId } }
                if (missingAfterCache.isNotEmpty()) {
                    runCatching { historyDao.getHistoryContentPreviews(missingAfterCache) }.onSuccess { rows.addAll(it) }
                }
                for (row in rows) {
                    if (row.threadId in result) continue
                    val plain = SubscriptionPollPolicy.extractPlainPreview(row.content, maxChars = 60)
                    if (!plain.isNullOrBlank()) {
                        result[row.threadId] = plain
                    }
                }
            }
            return result
        }

        private suspend fun loadSnapshot(
            appContext: Context,
            maxRows: Int,
            isRefreshing: Boolean,
            forPreview: Boolean = false
        ): SubscriptionWidgetSnapshot {
            val entryPoint = EntryPointAccessors.fromApplication(
                appContext,
                SubscriptionWidgetEntryPoint::class.java
            )
            val settingsDataStore = entryPoint.settingsDataStore()
            val notificationsEnabled = settingsDataStore.subscriptionNotificationsFlow.first()
            val localBookmarksNotifyEnabled = settingsDataStore.localBookmarksNotifyEnabledFlow.first()
            val folders = runCatching { settingsDataStore.feedFoldersFlow.first() }.getOrDefault(emptyList())
            val enabledCloudFolderUuids = folders.filter { it.notifyEnabled }.mapTo(HashSet()) { it.uuid }
            val checkStatus = settingsDataStore.subscriptionCheckStatusFlow.first()
            var watches = entryPoint.subscriptionWatchDao().getAll()

            val cloudFoldersByThread: Map<String, Set<String>> = if (folders.isEmpty()) {
                emptyMap()
            } else {
                val entries = runCatching {
                    entryPoint.cloudFeedDao().observeIndex(folders.map { it.uuid }).first()
                }.getOrDefault(emptyList())
                entries.groupBy({ it.threadId }, { it.feedUuid }).mapValues { it.value.toSet() }
            }

            val localBookmarkIds = runCatching {
                entryPoint.historyDao().observeBookmarkIds().first().toHashSet()
            }.getOrDefault(emptySet())
            if (watches.isNotEmpty()) {
                val watchDao = entryPoint.subscriptionWatchDao()
                val toDelete = ArrayList<String>()
                val toUpdate = ArrayList<SubscriptionWatchEntity>()
                val kept = ArrayList<SubscriptionWatchEntity>(watches.size)
                for (watch in watches) {
                    val reconciled = SubscriptionPollPolicy.reconcileWatchMembership(
                        watch = watch,
                        isLocallyBookmarked = watch.threadId in localBookmarkIds,
                        activeCloudFolderUuids = cloudFoldersByThread[watch.threadId].orEmpty()
                    )
                    if (reconciled == null) {
                        toDelete.add(watch.threadId)
                    } else {
                        kept.add(reconciled)
                        if (reconciled != watch) toUpdate.add(reconciled)
                    }
                }
                if (toDelete.isNotEmpty()) {
                    runCatching { toDelete.chunked(500).forEach { watchDao.deleteByIds(it) } }
                }
                if (toUpdate.isNotEmpty()) {
                    runCatching { watchDao.upsertAll(toUpdate) }
                }
                watches = kept
            }

            var previewNotificationsEnabled = notificationsEnabled
            var previewLocalEnabled = localBookmarksNotifyEnabled
            var usedPreviewFallback = false
            if (forPreview && watches.isEmpty()) {
                val recentBookmarks = runCatching {
                    entryPoint.historyDao().getRecentBookmarks(maxRows.coerceAtLeast(4))
                }.getOrDefault(emptyList())
                if (recentBookmarks.isNotEmpty()) {
                    watches = recentBookmarks.map { bookmark ->
                        SubscriptionWatchEntity(
                            threadId = bookmark.id,
                            title = bookmark.title,
                            poUserHash = bookmark.userid,
                            source = SubscriptionWatchSource.LOCAL_BOOKMARK,
                            manualOverride = true,
                            notifyMode = SubscriptionNotifyMode.ALL,
                            lastReadReplyCount = bookmark.lastReadReplyCount,
                            lastKnownReplyCount = bookmark.lastKnownReplyCount,
                            lastActivityAt = bookmark.timestamp
                        )
                    }
                    previewNotificationsEnabled = true
                    previewLocalEnabled = true
                    usedPreviewFallback = true
                }
            }

            val contentPreviews = loadContentPreviews(
                threadIds = watches.map { it.threadId },
                historyDao = entryPoint.historyDao(),
                cacheDao = entryPoint.cacheDao()
            )
            val effectiveLocalBookmarkIds = if (usedPreviewFallback) {
                watches.mapTo(HashSet()) { it.threadId }
            } else {
                localBookmarkIds
            }

            return SubscriptionWidgetStateBuilder.buildSnapshot(
                notificationsEnabled = previewNotificationsEnabled,
                watches = watches,
                localBookmarksNotifyEnabled = previewLocalEnabled,
                enabledCloudFolderUuids = enabledCloudFolderUuids,
                cloudFoldersByThread = cloudFoldersByThread,
                contentPreviewByThread = contentPreviews,
                lastCheckAt = checkStatus.lastCheckAt,
                nowMs = System.currentTimeMillis(),
                maxRows = maxRows,
                isRefreshing = isRefreshing,
                folderNameByUuid = folders.associate { it.uuid to it.name },
                localBookmarkIds = effectiveLocalBookmarkIds
            )
        }

        private fun isNetworkConnected(context: Context): Boolean {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        private fun resolveEffectiveWidthDp(manager: AppWidgetManager, widgetId: Int): Int {
            val options = manager.getAppWidgetOptions(widgetId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                val minFromSizes = sizes?.minOfOrNull { it.width.toInt() } ?: 0
                if (minFromSizes > 0) return minFromSizes
            }
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
            return minOf(minW, maxW)
        }

        private fun resolveEffectiveHeightDp(manager: AppWidgetManager, widgetId: Int): Int {
            val options = manager.getAppWidgetOptions(widgetId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                val maxFromSizes = sizes?.maxOfOrNull { it.height.toInt() } ?: 0
                if (maxFromSizes > 0) return maxFromSizes
            }
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
            return maxOf(minH, maxH)
        }

        private fun isSystemNightMode(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        private fun applyContainerTheme(
            context: Context,
            views: RemoteViews,
            themeSpec: WidgetThemeSpec
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (themeSpec.useSystemDynamicXml) {
                    views.setColorStateList(R.id.widget_root, "setBackgroundTintList", R.color.widget_surface)
                    views.setColorStateList(R.id.widget_brand_badge, "setBackgroundTintList", R.color.widget_pill_tonal_bg)
                    views.setColorStateList(R.id.widget_status_badge, "setBackgroundTintList", R.color.widget_pill_tonal_bg)
                    views.setColorStateList(R.id.widget_refresh_btn_bg, "setBackgroundTintList", R.color.widget_icon_btn_bg)
                    views.setColorStateList(R.id.widget_empty_container, "setBackgroundTintList", R.color.widget_item_surface)
                    views.setColorStateList(R.id.widget_empty_cta, "setBackgroundTintList", R.color.widget_badge_unread_bg)
                    views.setColorStateList(R.id.widget_brand_icon, "setImageTintList", R.color.widget_accent)
                    views.setColorStateList(R.id.widget_refresh_icon, "setImageTintList", R.color.widget_pill_tonal_text)
                    views.setColorStateList(R.id.widget_refresh_progress, "setIndeterminateTintList", R.color.widget_pill_tonal_text)
                    views.setColor(R.id.widget_title, "setTextColor", R.color.widget_text_primary)
                    views.setColor(R.id.widget_status_badge, "setTextColor", R.color.widget_pill_tonal_text)
                    views.setColor(R.id.widget_time_text, "setTextColor", R.color.widget_text_tertiary)
                    views.setColor(R.id.widget_footer_summary, "setTextColor", R.color.widget_text_tertiary)
                    views.setColor(R.id.widget_footer_cta, "setTextColor", R.color.widget_accent)
                    views.setColor(R.id.widget_empty_title, "setTextColor", R.color.widget_text_primary)
                    views.setColor(R.id.widget_empty_subtitle, "setTextColor", R.color.widget_text_secondary)
                    views.setColor(R.id.widget_empty_cta, "setTextColor", R.color.widget_badge_unread_text)
                } else {
                    val l = themeSpec.light
                    val d = themeSpec.dark
                    views.setColorStateList(R.id.widget_root, "setBackgroundTintList", ColorStateList.valueOf(l.surface), ColorStateList.valueOf(d.surface))
                    views.setColorStateList(R.id.widget_brand_badge, "setBackgroundTintList", ColorStateList.valueOf(l.pillTonalBg), ColorStateList.valueOf(d.pillTonalBg))
                    views.setColorStateList(R.id.widget_status_badge, "setBackgroundTintList", ColorStateList.valueOf(l.pillTonalBg), ColorStateList.valueOf(d.pillTonalBg))
                    views.setColorStateList(R.id.widget_refresh_btn_bg, "setBackgroundTintList", ColorStateList.valueOf(l.iconBtnBg), ColorStateList.valueOf(d.iconBtnBg))
                    views.setColorStateList(R.id.widget_empty_container, "setBackgroundTintList", ColorStateList.valueOf(l.itemSurface), ColorStateList.valueOf(d.itemSurface))
                    views.setColorStateList(R.id.widget_empty_cta, "setBackgroundTintList", ColorStateList.valueOf(l.badgeUnreadBg), ColorStateList.valueOf(d.badgeUnreadBg))
                    views.setColorStateList(R.id.widget_brand_icon, "setImageTintList", ColorStateList.valueOf(l.accent), ColorStateList.valueOf(d.accent))
                    views.setColorStateList(R.id.widget_refresh_icon, "setImageTintList", ColorStateList.valueOf(l.pillTonalText), ColorStateList.valueOf(d.pillTonalText))
                    views.setColorStateList(R.id.widget_refresh_progress, "setIndeterminateTintList", ColorStateList.valueOf(l.pillTonalText), ColorStateList.valueOf(d.pillTonalText))
                    views.setColorInt(R.id.widget_title, "setTextColor", l.textPrimary, d.textPrimary)
                    views.setColorInt(R.id.widget_status_badge, "setTextColor", l.pillTonalText, d.pillTonalText)
                    views.setColorInt(R.id.widget_time_text, "setTextColor", l.textTertiary, d.textTertiary)
                    views.setColorInt(R.id.widget_footer_summary, "setTextColor", l.textTertiary, d.textTertiary)
                    views.setColorInt(R.id.widget_footer_cta, "setTextColor", l.accent, d.accent)
                    views.setColorInt(R.id.widget_empty_title, "setTextColor", l.textPrimary, d.textPrimary)
                    views.setColorInt(R.id.widget_empty_subtitle, "setTextColor", l.textSecondary, d.textSecondary)
                    views.setColorInt(R.id.widget_empty_cta, "setTextColor", l.badgeUnreadText, d.badgeUnreadText)
                }
            } else {
                val colorSet = if (isSystemNightMode(context)) themeSpec.dark else themeSpec.light
                views.setInt(R.id.widget_brand_icon, "setColorFilter", colorSet.accent)
                views.setInt(R.id.widget_refresh_icon, "setColorFilter", colorSet.pillTonalText)
                views.setTextColor(R.id.widget_footer_cta, colorSet.accent)
            }
        }

        private fun applyItemTheme(
            rowViews: RemoteViews,
            isUnread: Boolean,
            themeSpec: WidgetThemeSpec
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            if (themeSpec.useSystemDynamicXml) {
                rowViews.setColorStateList(
                    R.id.widget_item_root,
                    "setBackgroundTintList",
                    if (isUnread) R.color.widget_row_unread_bg else R.color.widget_item_surface
                )
                rowViews.setColorStateList(R.id.widget_item_bar, "setBackgroundTintList", R.color.widget_accent)
                rowViews.setColorStateList(R.id.widget_item_po_tag, "setBackgroundTintList", R.color.widget_pill_tonal_bg)
                rowViews.setColorStateList(R.id.widget_item_badge, "setBackgroundTintList", R.color.widget_badge_unread_bg)
                rowViews.setColor(R.id.widget_item_title, "setTextColor", R.color.widget_text_primary)
                rowViews.setColor(R.id.widget_item_po_tag, "setTextColor", R.color.widget_pill_tonal_text)
                rowViews.setColor(R.id.widget_item_meta, "setTextColor", R.color.widget_text_secondary)
                rowViews.setColor(R.id.widget_item_badge, "setTextColor", R.color.widget_badge_unread_text)
                rowViews.setColor(R.id.widget_item_muted, "setTextColor", R.color.widget_text_tertiary)
            } else {
                val l = themeSpec.light
                val d = themeSpec.dark
                rowViews.setColorStateList(
                    R.id.widget_item_root,
                    "setBackgroundTintList",
                    ColorStateList.valueOf(if (isUnread) l.rowUnreadBg else l.itemSurface),
                    ColorStateList.valueOf(if (isUnread) d.rowUnreadBg else d.itemSurface)
                )
                rowViews.setColorStateList(R.id.widget_item_bar, "setBackgroundTintList", ColorStateList.valueOf(l.accent), ColorStateList.valueOf(d.accent))
                rowViews.setColorStateList(R.id.widget_item_po_tag, "setBackgroundTintList", ColorStateList.valueOf(l.pillTonalBg), ColorStateList.valueOf(d.pillTonalBg))
                rowViews.setColorStateList(R.id.widget_item_badge, "setBackgroundTintList", ColorStateList.valueOf(l.badgeUnreadBg), ColorStateList.valueOf(d.badgeUnreadBg))
                rowViews.setColorInt(R.id.widget_item_title, "setTextColor", l.textPrimary, d.textPrimary)
                rowViews.setColorInt(R.id.widget_item_po_tag, "setTextColor", l.pillTonalText, d.pillTonalText)
                rowViews.setColorInt(R.id.widget_item_meta, "setTextColor", l.textSecondary, d.textSecondary)
                rowViews.setColorInt(R.id.widget_item_badge, "setTextColor", l.badgeUnreadText, d.badgeUnreadText)
                rowViews.setColorInt(R.id.widget_item_muted, "setTextColor", l.textTertiary, d.textTertiary)
            }
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun buildCollectionItems(
            context: Context,
            items: List<SubscriptionWidgetItem>,
            themeSpec: WidgetThemeSpec
        ): RemoteViews.RemoteCollectionItems {
            val builder = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1)
            items.forEach { item ->
                builder.addItem(
                    SubscriptionWidgetStateBuilder.stableItemId(item.threadId),
                    buildItemRemoteViews(context, item, themeSpec)
                )
            }
            return builder.build()
        }

        private fun buildRemoteViews(
            context: Context,
            snapshot: SubscriptionWidgetSnapshot,
            effectiveHeightDp: Int,
            effectiveWidthDp: Int = 250,
            scrollToTop: Boolean = false,
            themeSpec: WidgetThemeSpec? = null
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_subscription)
            if (themeSpec != null) {
                applyContainerTheme(context, views, themeSpec)
            }
            val openFavoritesIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_FAVORITES,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_OPEN_TAB_INDEX, 1)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openSubscriptionSettingsIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_SUBSCRIPTION_SETTINGS,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_OPEN_SETTINGS_SECTION, SettingsSectionIds.SUBSCRIPTION)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val refreshIntent = PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, SubscriptionWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.widget_header_title_group, openFavoritesIntent)
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshIntent)
            views.setViewVisibility(
                R.id.widget_refresh_icon,
                if (snapshot.isRefreshing) View.GONE else View.VISIBLE
            )
            views.setViewVisibility(
                R.id.widget_refresh_progress,
                if (snapshot.isRefreshing) View.VISIBLE else View.GONE
            )

            if (snapshot.statusBadgeText.isNotEmpty()) {
                views.setViewVisibility(R.id.widget_status_badge, View.VISIBLE)
                views.setTextViewText(R.id.widget_status_badge, snapshot.statusBadgeText)
            } else {
                views.setViewVisibility(R.id.widget_status_badge, View.GONE)
            }
            if (SubscriptionWidgetStateBuilder.shouldShowTimestamp(effectiveWidthDp)) {
                views.setViewVisibility(R.id.widget_time_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_time_text, snapshot.timeText)
            } else {
                views.setViewVisibility(R.id.widget_time_text, View.GONE)
            }

            when (snapshot.mode) {
                WidgetDisplayMode.DISABLED -> {
                    views.setViewVisibility(R.id.widget_rows_container, View.GONE)
                    views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_empty_title,
                        context.getString(R.string.widget_subscription_disabled_title)
                    )
                    views.setTextViewText(
                        R.id.widget_empty_subtitle,
                        context.getString(R.string.widget_subscription_disabled_subtitle)
                    )
                    views.setViewVisibility(R.id.widget_empty_cta, View.VISIBLE)
                    views.setOnClickPendingIntent(R.id.widget_empty_container, openSubscriptionSettingsIntent)
                }
                WidgetDisplayMode.EMPTY -> {
                    views.setViewVisibility(R.id.widget_rows_container, View.GONE)
                    views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_empty_title,
                        context.getString(R.string.widget_subscription_empty_title)
                    )
                    views.setTextViewText(
                        R.id.widget_empty_subtitle,
                        context.getString(R.string.widget_subscription_empty_subtitle)
                    )
                    views.setViewVisibility(R.id.widget_empty_cta, View.GONE)
                    views.setOnClickPendingIntent(R.id.widget_empty_container, openSubscriptionSettingsIntent)
                }
                WidgetDisplayMode.CONTENT -> {
                    views.setViewVisibility(R.id.widget_empty_container, View.GONE)
                    views.setViewVisibility(R.id.widget_rows_container, View.VISIBLE)

                    val templateFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val templateIntent = PendingIntent.getActivity(
                        context,
                        REQUEST_CODE_LIST_TEMPLATE,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        },
                        templateFlags
                    )
                    views.setPendingIntentTemplate(R.id.widget_list, templateIntent)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val effectiveThemeSpec = themeSpec ?: resolveWidgetThemeSpec(context, "dynamic", ThemeMode.SYSTEM)
                        views.setRemoteAdapter(
                            R.id.widget_list,
                            buildCollectionItems(context, snapshot.items, effectiveThemeSpec)
                        )
                    } else {
                        views.setRemoteAdapter(
                            R.id.widget_list,
                            Intent(context, SubscriptionWidgetRemoteViewsService::class.java)
                        )
                    }
                    if (scrollToTop && snapshot.items.isNotEmpty()) {
                        views.setScrollPosition(R.id.widget_list, 0)
                    }

                    if (SubscriptionWidgetStateBuilder.shouldShowFooter(effectiveHeightDp)) {
                        views.setViewVisibility(R.id.widget_footer, View.VISIBLE)
                        views.setTextViewText(R.id.widget_footer_summary, snapshot.footerSummaryText)
                        views.setOnClickPendingIntent(R.id.widget_footer, openFavoritesIntent)
                    } else {
                        views.setViewVisibility(R.id.widget_footer, View.GONE)
                    }
                }
            }

            return views
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_SYNC_UPDATE -> {
                val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                    ?.takeIf { it.isNotEmpty() }
                    ?: getPlacedWidgetIds(appContext)
                val scrollToTop = intent.getBooleanExtra(EXTRA_SCROLL_TO_TOP, false)
                val forcePreviewPublish = intent.getBooleanExtra(EXTRA_FORCE_PREVIEW_PUBLISH, false)
                if (ids.isNotEmpty()) {
                    refreshWidgetsAsync(
                        appContext = appContext,
                        appWidgetIds = ids,
                        triggerCheck = false,
                        scrollToTop = scrollToTop,
                        forcePreviewPublish = forcePreviewPublish
                    )
                }
            }
            ACTION_REFRESH -> {
                val ids = getPlacedWidgetIds(appContext)
                if (ids.isNotEmpty()) {
                    refreshWidgetsAsync(appContext, ids, triggerCheck = true, scrollToTop = true)
                }
            }
            ACTION_WIDGET_PINNED -> {
                val pinnedId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                val ids = if (pinnedId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    intArrayOf(pinnedId)
                } else {
                    getPlacedWidgetIds(appContext)
                }
                if (ids.isNotEmpty()) {
                    refreshWidgetsAsync(appContext, ids, triggerCheck = false)
                }
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        appContext,
                        "小组件已添加到桌面（如首页已满，请右滑查看新增页面）",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        refreshWidgetsAsync(context.applicationContext, appWidgetIds, triggerCheck = false)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        refreshWidgetsAsync(context.applicationContext, intArrayOf(appWidgetId), triggerCheck = false)
    }

    private fun refreshWidgetsAsync(
        appContext: Context,
        appWidgetIds: IntArray,
        triggerCheck: Boolean,
        scrollToTop: Boolean = false,
        forcePreviewPublish: Boolean = false
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val entryPoint = EntryPointAccessors.fromApplication(
                        appContext,
                        SubscriptionWidgetEntryPoint::class.java
                    )
                    val notificationsEnabled = entryPoint.settingsDataStore()
                        .subscriptionNotificationsFlow.first()
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val decision = SubscriptionWidgetStateBuilder.resolveRefreshDecision(
                        triggerCheck = triggerCheck,
                        notificationsEnabled = notificationsEnabled,
                        isNetworkConnected = isNetworkConnected(appContext),
                        lastRefreshElapsedMs = lastRefreshElapsedMs,
                        nowElapsedMs = nowElapsed,
                        throttleMs = REFRESH_THROTTLE_MS
                    )
                    val shouldTriggerPoll = decision == WidgetRefreshDecision.StartPoll
                    val refreshToken = if (shouldTriggerPoll) {
                        lastRefreshElapsedMs = nowElapsed
                        refreshAttemptSeq.incrementAndGet()
                    } else {
                        refreshAttemptSeq.incrementAndGet()
                        0L
                    }

                    val snapshot = loadSnapshot(
                        appContext = appContext,
                        maxRows = SubscriptionWidgetStateBuilder.MAX_SLOTS,
                        isRefreshing = shouldTriggerPoll,
                        forPreview = false
                    )
                    val themeSpec = loadThemeSpec(appContext)
                    val currentUnreadCounts = SubscriptionWidgetStateBuilder.extractUnreadCounts(snapshot)
                    val shouldScrollToTop = SubscriptionWidgetStateBuilder.shouldScrollWidgetToTop(
                        explicitScrollToTop = scrollToTop,
                        previousUnreadCounts = lastUnreadCounts,
                        currentUnreadCounts = currentUnreadCounts
                    )
                    lastUnreadCounts = currentUnreadCounts

                    val manager = AppWidgetManager.getInstance(appContext)
                    for (widgetId in appWidgetIds) {
                        val effectiveHeightDp = resolveEffectiveHeightDp(manager, widgetId)
                        val effectiveWidthDp = resolveEffectiveWidthDp(manager, widgetId)
                        manager.updateAppWidget(
                            widgetId,
                            buildRemoteViews(
                                context = appContext,
                                snapshot = snapshot,
                                effectiveHeightDp = effectiveHeightDp,
                                effectiveWidthDp = effectiveWidthDp,
                                scrollToTop = shouldScrollToTop,
                                themeSpec = themeSpec
                            )
                        )
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            manager.notifyAppWidgetViewDataChanged(widgetId, R.id.widget_list)
                        }
                    }

                    runCatching { publishSystemWidgetPreview(appContext, force = forcePreviewPublish) }

                    if (shouldTriggerPoll) {
                        entryPoint.subscriptionScheduler().runOnceNow(force = true, scrollWidgetToTop = true)
                        widgetScope.launch {
                            delay(REFRESH_TIMEOUT_MS)
                            if (refreshAttemptSeq.get() == refreshToken) {
                                val placedIds = getPlacedWidgetIds(appContext)
                                if (placedIds.isNotEmpty()) {
                                    refreshWidgetsAsync(
                                        appContext = appContext,
                                        appWidgetIds = placedIds,
                                        triggerCheck = false,
                                        scrollToTop = false
                                    )
                                }
                            }
                        }
                    } else if (triggerCheck) {
                        val hint = when (decision) {
                            WidgetRefreshDecision.Disabled -> "请先在喵岛设置中开启订阅更新通知"
                            WidgetRefreshDecision.Offline -> "当前无网络连接，请检查网络后重试"
                            WidgetRefreshDecision.Throttled -> "刚刚已检查，请稍后再试"
                            else -> ""
                        }
                        if (hint.isNotEmpty()) {
                            Handler(Looper.getMainLooper()).post {
                                Toast.makeText(appContext, hint, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SubscriptionWidget", "Widget refresh failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
