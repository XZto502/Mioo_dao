package com.mioo.dao.notification

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.repository.SubscriptionPoller
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

@HiltWorker
class SubscriptionCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val subscriptionPoller: SubscriptionPoller,
    private val settingsDataStore: SettingsDataStore,
    private val notifier: SubscriptionNotifier
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_FORCE = "force"
        const val KEY_SCROLL_WIDGET_TO_TOP = "scroll_widget_to_top"
    }

    override suspend fun doWork(): Result {
        val scrollWidgetToTop = inputData.getBoolean(KEY_SCROLL_WIDGET_TO_TOP, false)
        var hasNewUpdates = false
        return try {
            val force = inputData.getBoolean(KEY_FORCE, false)
            val enabled = settingsDataStore.subscriptionNotificationsFlow.first()
            if (!enabled && !force) return Result.success()

            val result = subscriptionPoller.pollSubscriptionUpdatesForNotification(force = force)
            hasNewUpdates = result.updates.isNotEmpty()
            if (hasNewUpdates) {
                notifier.notifyNewReplies(result.updates)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Never return Result.retry(): avoid retry storms on X-island server fluctuations.
            Result.success()
        } finally {
            SubscriptionWidgetProvider.requestUpdate(
                applicationContext,
                scrollToTop = scrollWidgetToTop || hasNewUpdates
            )
        }
    }
}
