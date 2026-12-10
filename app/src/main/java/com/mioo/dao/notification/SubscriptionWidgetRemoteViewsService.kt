package com.mioo.dao.notification

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class SubscriptionWidgetRemoteViewsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return Factory(applicationContext)
    }

    private class Factory(
        private val context: Context
    ) : RemoteViewsFactory {

        private var items: List<SubscriptionWidgetItem> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            items = runCatching {
                runBlocking {
                    withTimeoutOrNull(5_000L) {
                        SubscriptionWidgetProvider.loadWidgetSnapshotForService(context).items
                    }.orEmpty()
                }
            }.getOrDefault(emptyList())
        }

        override fun onDestroy() {
            items = emptyList()
        }

        override fun getCount(): Int = items.size

        override fun getViewAt(position: Int): RemoteViews? {
            val item = items.getOrNull(position) ?: return null
            return SubscriptionWidgetProvider.buildItemRemoteViews(context, item)
        }

        override fun getLoadingView(): RemoteViews? = null

        override fun getViewTypeCount(): Int = 1

        override fun getItemId(position: Int): Long =
            items.getOrNull(position)?.let { SubscriptionWidgetStateBuilder.stableItemId(it.threadId) }
                ?: position.toLong()

        override fun hasStableIds(): Boolean = true
    }
}
