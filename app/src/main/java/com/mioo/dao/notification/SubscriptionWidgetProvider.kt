package com.mioo.dao.notification

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.mioo.dao.MainActivity
import com.mioo.dao.R
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.local.SubscriptionWatchDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SubscriptionWidgetEntryPoint {
    fun subscriptionWatchDao(): SubscriptionWatchDao
    fun historyDao(): HistoryDao
    fun cloudFeedDao(): CloudFeedDao
    fun settingsDataStore(): SettingsDataStore
    fun subscriptionScheduler(): SubscriptionScheduler
}

class SubscriptionWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.mioo.dao.action.WIDGET_SUBSCRIPTION_REFRESH"
        const val ACTION_SYNC_UPDATE = "com.mioo.dao.action.WIDGET_SUBSCRIPTION_SYNC"
        private const val REFRESH_THROTTLE_MS = 30_000L

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var lastRefreshElapsedMs = 0L

        private data class RowIds(
            val containerId: Int,
            val titleId: Int,
            val poTagId: Int,
            val metaId: Int,
            val badgeId: Int
        )

        private val ROW_SLOTS = listOf(
            RowIds(
                containerId = R.id.widget_row_1,
                titleId = R.id.widget_row_1_title,
                poTagId = R.id.widget_row_1_po_tag,
                metaId = R.id.widget_row_1_meta,
                badgeId = R.id.widget_row_1_badge
            ),
            RowIds(
                containerId = R.id.widget_row_2,
                titleId = R.id.widget_row_2_title,
                poTagId = R.id.widget_row_2_po_tag,
                metaId = R.id.widget_row_2_meta,
                badgeId = R.id.widget_row_2_badge
            ),
            RowIds(
                containerId = R.id.widget_row_3,
                titleId = R.id.widget_row_3_title,
                poTagId = R.id.widget_row_3_po_tag,
                metaId = R.id.widget_row_3_meta,
                badgeId = R.id.widget_row_3_badge
            ),
            RowIds(
                containerId = R.id.widget_row_4,
                titleId = R.id.widget_row_4_title,
                poTagId = R.id.widget_row_4_po_tag,
                metaId = R.id.widget_row_4_meta,
                badgeId = R.id.widget_row_4_badge
            )
        )

        fun getPlacedWidgetIds(context: Context): IntArray {
            val appContext = context.applicationContext
            return runCatching {
                AppWidgetManager.getInstance(appContext)
                    .getAppWidgetIds(ComponentName(appContext, SubscriptionWidgetProvider::class.java))
            }.getOrDefault(IntArray(0))
        }

        fun getPlacedWidgetCount(context: Context): Int = getPlacedWidgetIds(context).size

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val ids = getPlacedWidgetIds(appContext)
            if (ids.isEmpty()) return
            val intent = Intent(appContext, SubscriptionWidgetProvider::class.java).apply {
                action = ACTION_SYNC_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            runCatching { appContext.sendBroadcast(intent) }
        }

        fun requestPinWidget(context: Context): Boolean {
            val appContext = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(appContext, SubscriptionWidgetProvider::class.java)
            return runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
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
                if (ids.isNotEmpty()) {
                    refreshWidgetsAsync(appContext, ids, triggerCheck = false)
                }
            }
            ACTION_REFRESH -> {
                val ids = getPlacedWidgetIds(appContext)
                if (ids.isNotEmpty()) {
                    refreshWidgetsAsync(appContext, ids, triggerCheck = true)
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
        triggerCheck: Boolean
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    appContext,
                    SubscriptionWidgetEntryPoint::class.java
                )
                val settingsDataStore = entryPoint.settingsDataStore()
                val notificationsEnabled = settingsDataStore.subscriptionNotificationsFlow.first()
                val nowElapsed = SystemClock.elapsedRealtime()
                val shouldTriggerPoll = triggerCheck &&
                    notificationsEnabled &&
                    (lastRefreshElapsedMs == 0L || nowElapsed - lastRefreshElapsedMs >= REFRESH_THROTTLE_MS)

                if (shouldTriggerPoll) {
                    lastRefreshElapsedMs = nowElapsed
                }

                val localBookmarksNotifyEnabled = settingsDataStore.localBookmarksNotifyEnabledFlow.first()
                val folders = runCatching { settingsDataStore.feedFoldersFlow.first() }.getOrDefault(emptyList())
                val enabledCloudFolderUuids = folders.filter { it.notifyEnabled }.mapTo(HashSet()) { it.uuid }
                val checkStatus = settingsDataStore.subscriptionCheckStatusFlow.first()
                val watches = entryPoint.subscriptionWatchDao().getAll()

                val bookmarks = runCatching { entryPoint.historyDao().getRecentBookmarks(100) }
                    .getOrDefault(emptyList())
                val bookmarkPreviewByThread = bookmarks.mapNotNull { bookmark ->
                    val preview = SubscriptionPollPolicy.extractPlainPreview(bookmark.content, maxChars = 36)
                    if (preview.isNullOrBlank()) null else bookmark.id to preview
                }.toMap()

                val cloudFoldersByThread: Map<String, Set<String>> = if (folders.isEmpty()) {
                    emptyMap()
                } else {
                    val entries = runCatching {
                        entryPoint.cloudFeedDao().observeIndex(folders.map { it.uuid }).first()
                    }.getOrDefault(emptyList())
                    entries.groupBy({ it.threadId }, { it.feedUuid }).mapValues { it.value.toSet() }
                }

                val manager = AppWidgetManager.getInstance(appContext)
                val nowMs = System.currentTimeMillis()
                for (widgetId in appWidgetIds) {
                    val minHeightDp = manager.getAppWidgetOptions(widgetId)
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val maxRows = SubscriptionWidgetStateBuilder.maxRowsForMinHeightDp(minHeightDp)
                    val snapshot = SubscriptionWidgetStateBuilder.buildSnapshot(
                        notificationsEnabled = notificationsEnabled,
                        watches = watches,
                        localBookmarksNotifyEnabled = localBookmarksNotifyEnabled,
                        enabledCloudFolderUuids = enabledCloudFolderUuids,
                        cloudFoldersByThread = cloudFoldersByThread,
                        bookmarkPreviewByThread = bookmarkPreviewByThread,
                        lastCheckAt = checkStatus.lastCheckAt,
                        nowMs = nowMs,
                        maxRows = maxRows,
                        isRefreshing = shouldTriggerPoll
                    )
                    manager.updateAppWidget(widgetId, buildRemoteViews(appContext, snapshot))
                }

                if (shouldTriggerPoll) {
                    entryPoint.subscriptionScheduler().runOnceNow(force = true)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        snapshot: SubscriptionWidgetSnapshot
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_subscription)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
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

        views.setOnClickPendingIntent(R.id.widget_header, openAppIntent)
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshIntent)

        views.setTextViewText(R.id.widget_status_badge, snapshot.statusBadgeText)
        val hasUnreadBadge = snapshot.totalUnreadThreads > 0 && !snapshot.isRefreshing &&
            snapshot.mode == WidgetDisplayMode.CONTENT
        views.setInt(
            R.id.widget_status_badge,
            "setBackgroundResource",
            if (hasUnreadBadge) R.drawable.bg_widget_pill_primary else R.drawable.bg_widget_pill_muted
        )
        views.setTextColor(
            R.id.widget_status_badge,
            ContextCompat.getColor(
                context,
                if (hasUnreadBadge) R.color.widget_pill_primary_text else R.color.widget_text_secondary
            )
        )
        views.setTextViewText(R.id.widget_time_text, snapshot.timeText)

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
                views.setOnClickPendingIntent(R.id.widget_empty_container, openAppIntent)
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
                views.setOnClickPendingIntent(R.id.widget_empty_container, openAppIntent)
            }
            WidgetDisplayMode.CONTENT -> {
                views.setViewVisibility(R.id.widget_empty_container, View.GONE)
                views.setViewVisibility(R.id.widget_rows_container, View.VISIBLE)

                ROW_SLOTS.forEachIndexed { index, slot ->
                    val item = snapshot.items.getOrNull(index)
                    if (item == null) {
                        views.setViewVisibility(slot.containerId, View.GONE)
                    } else {
                        views.setViewVisibility(slot.containerId, View.VISIBLE)
                        views.setTextViewText(slot.titleId, item.title)
                        views.setTextViewText(slot.metaId, item.metaText)
                        views.setViewVisibility(
                            slot.poTagId,
                            if (item.isPoOnly) View.VISIBLE else View.GONE
                        )

                        val isUnread = item.unreadCount > 0
                        views.setInt(
                            slot.containerId,
                            "setBackgroundResource",
                            if (isUnread) R.drawable.bg_widget_item_unread else R.drawable.bg_widget_item
                        )
                        views.setTextViewText(
                            slot.badgeId,
                            if (isUnread) item.unreadBadgeText else context.getString(R.string.widget_subscription_read)
                        )
                        views.setInt(
                            slot.badgeId,
                            "setBackgroundResource",
                            if (isUnread) R.drawable.bg_widget_pill_primary else R.drawable.bg_widget_pill_muted
                        )
                        views.setTextColor(
                            slot.badgeId,
                            ContextCompat.getColor(
                                context,
                                if (isUnread) R.color.widget_pill_primary_text else R.color.widget_text_tertiary
                            )
                        )

                        val threadIntent = Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            data = Uri.parse("mioodao://thread/${item.threadId}")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(SubscriptionNotifier.EXTRA_THREAD_ID, item.threadId)
                            putExtra(SubscriptionNotifier.EXTRA_JUMP_TO_LATEST, true)
                        }
                        val threadPendingIntent = PendingIntent.getActivity(
                            context,
                            item.threadId.hashCode(),
                            threadIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(slot.containerId, threadPendingIntent)
                    }
                }

                if (snapshot.extraUnreadThreads > 0) {
                    views.setViewVisibility(R.id.widget_more_text, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_more_text,
                        "还有 ${snapshot.extraUnreadThreads} 串有新回复 · 点击查看全部"
                    )
                    views.setOnClickPendingIntent(R.id.widget_more_text, openAppIntent)
                } else {
                    views.setViewVisibility(R.id.widget_more_text, View.GONE)
                }
            }
        }

        return views
    }
}
