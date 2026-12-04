package com.mioo.dao.ui.screens.thread

import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.notification.SubscriptionPollPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.last

/** Let each cache-then-network request settle before using its reply count or restoring the list. */
internal suspend fun resolveLatestRepliesPage(
    threadId: String,
    loadPage: (Int) -> Flow<XdResponse<Thread>>
): Pair<Int, XdResponse<Thread>> {
    val firstPage = loadPage(1).last()
    val thread = (firstPage as? XdResponse.Success)?.data
    if (thread == null || thread.idStr != threadId) return 1 to firstPage

    val latestPage = SubscriptionPollPolicy.calculateLastPage(thread.replyCount ?: 0)
    return if (latestPage == 1) 1 to firstPage else latestPage to loadPage(latestPage).last()
}
