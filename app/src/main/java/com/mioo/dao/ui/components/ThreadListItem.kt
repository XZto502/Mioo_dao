package com.mioo.dao.ui.components

import androidx.compose.runtime.Immutable
import com.mioo.dao.data.local.BookmarkEntity
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.TimelineForumFilter
import com.mioo.dao.data.model.effectiveTitle
import com.mioo.dao.utils.KeywordMatcher

/**
 * Pre-built board/timeline list row. Built off the main thread.
 */
@Immutable
data class ThreadListItem(
    val id: Long,
    val idStr: String,
    val userHash: String,
    val replyCount: Int,
    val postData: PostData,
    val rawContent: String,
    val hasImage: Boolean,
    val forumId: String? = null
)

/** Keep unchanged rows and their rich content stable during reply-count enrichment. */
internal fun List<ThreadListItem>.withReplyCounts(counts: Map<String, Int>): List<ThreadListItem> {
    if (counts.isEmpty()) return this
    var updated: MutableList<ThreadListItem>? = null
    forEachIndexed { index, item ->
        val count = counts[item.idStr] ?: return@forEachIndexed
        if (count < 0 || count == item.replyCount) return@forEachIndexed
        val target = updated ?: toMutableList().also { updated = it }
        target[index] = item.copy(replyCount = count)
    }
    return updated ?: this
}

/**
 * Pre-built local bookmark row.
 */
@Immutable
data class BookmarkListItem(
    val id: String,
    val postData: PostData,
    val rawContent: String,
    val newReplyCount: Int = 0,
    /** 最近一次后台刷新到的回复总数（BookmarkEntity.lastKnownReplyCount），未知时为 0。 */
    val replyCount: Int = 0,
    val forumId: String? = null
)

fun List<Thread>.toFilteredThreadListItems(
    blockedThreads: Set<String>,
    blockedUsers: Set<String>,
    blockedKeywords: List<String>,
    timelineForumFilter: TimelineForumFilter = TimelineForumFilter.NONE
): List<ThreadListItem> {
    if (isEmpty()) return emptyList()
    return toFilteredThreadListItems(
        blockedThreads = blockedThreads,
        blockedUsers = blockedUsers,
        keywordMatcher = KeywordMatcher.build(blockedKeywords),
        timelineForumFilter = timelineForumFilter
    )
}

/**
 * Prefer when the caller already holds a [KeywordMatcher] (e.g. ViewModel rebuild path)
 * so the automaton is not rebuilt per filter pass.
 */
fun List<Thread>.toFilteredThreadListItems(
    blockedThreads: Set<String>,
    blockedUsers: Set<String>,
    keywordMatcher: KeywordMatcher,
    timelineForumFilter: TimelineForumFilter = TimelineForumFilter.NONE
): List<ThreadListItem> {
    if (isEmpty()) return emptyList()
    val timelineForumIdSet = if (timelineForumFilter.isActive) {
        timelineForumFilter.forumIds.toHashSet()
    } else {
        emptySet()
    }
    val rawTimes = ArrayList<String>(size)
    val result = ArrayList<ThreadListItem>(size)
    for (thread in this) {
        val item = thread.toFilteredThreadListItem(
            blockedThreads = blockedThreads,
            blockedUsers = blockedUsers,
            keywordMatcher = keywordMatcher,
            timelineForumFilter = timelineForumFilter,
            timelineForumIdSet = timelineForumIdSet
        ) ?: continue
        rawTimes.add(item.postData.createdAt)
        result.add(item)
    }
    prewarmReadingTimes(rawTimes)
    return result
}

internal fun Thread.toFilteredThreadListItem(
    blockedThreads: Set<String>,
    blockedUsers: Set<String>,
    keywordMatcher: KeywordMatcher,
    timelineForumFilter: TimelineForumFilter = TimelineForumFilter.NONE,
    timelineForumIdSet: Set<String> = if (timelineForumFilter.isActive) timelineForumFilter.forumIds.toHashSet() else emptySet()
): ThreadListItem? {
    val threadId = idStr
    if (threadId in blockedThreads || userHash in blockedUsers) return null
    if (timelineForumFilter.isActive && !timelineForumFilter.matches(fidStr, timelineForumIdSet)) return null
    if (!keywordMatcher.isEmpty) {
        val haystack = buildString(content.length + (title?.length ?: 0) + 1) {
            title?.let { append(it); append('\n') }
            append(content)
        }.lowercase()
        if (keywordMatcher.containsMatch(haystack, textIsLowercase = true)) return null
    }
    return ThreadListItem(
        id = id,
        idStr = threadId,
        userHash = userHash,
        replyCount = replyCount ?: 0,
        postData = toPostData(),
        rawContent = content,
        hasImage = !img.isNullOrBlank(),
        forumId = fidStr
    )
}

fun List<BookmarkEntity>.toBookmarkListItems(): List<BookmarkListItem> {
    if (isEmpty()) return emptyList()
    return map { entity ->
        BookmarkListItem(
            id = entity.id,
            postData = PostData(
                id = entity.id,
                title = entity.title.effectiveTitle(),
                userName = entity.name ?: "无名氏",
                userId = entity.userid,
                createdAt = formatPostTime(entity.now),
                content = entity.content,
                imageUrl = null,
                isPo = false,
                isAdmin = false,
                isSage = false,
                resto = entity.id
            ),
            rawContent = entity.content,
            newReplyCount = entity.newReplyCount,
            replyCount = entity.lastKnownReplyCount,
            forumId = entity.fid
        )
    }
}
