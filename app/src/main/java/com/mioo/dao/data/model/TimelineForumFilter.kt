package com.mioo.dao.data.model

import androidx.compose.runtime.Immutable

const val TIMELINE_FORUM_ID = "-1"
const val TIMELINE_GROUP_ID = "timelines"

fun timelineForumId(apiId: String): String = "-${apiId.trim()}"

fun timelineApiId(forumId: String?): String? {
    val trimmed = forumId?.trim().orEmpty()
    if (!trimmed.startsWith("-")) return null
    val number = trimmed.substring(1).toLongOrNull() ?: return null
    return if (number > 0L) number.toString() else null
}

fun isTimelineForumId(forumId: String?): Boolean = timelineApiId(forumId) != null

/** Only 综合线 (`-1`) uses Mioo_dao's local board filter; specialized official timelines follow official filtering. */
fun supportsCustomTimelineFilter(forumId: String?): Boolean =
    forumId?.trim() == TIMELINE_FORUM_ID

fun isTimelinePseudoBoardId(forumId: String): Boolean {
    val trimmed = forumId.trim()
    if (trimmed == TIMELINE_FORUM_ID) return true
    return trimmed.toLongOrNull()?.let { it < 0L } == true
}

enum class TimelineForumFilterMode {
    ALL,
    INCLUDE,
    EXCLUDE;

    companion object {
        fun fromStored(value: String?): TimelineForumFilterMode =
            entries.firstOrNull { it.name == value } ?: ALL
    }
}

@Immutable
data class TimelineForumFilter(
    val mode: TimelineForumFilterMode = TimelineForumFilterMode.ALL,
    val forumIds: List<String> = emptyList()
) {
    val isActive: Boolean
        get() = mode != TimelineForumFilterMode.ALL && forumIds.isNotEmpty()

    val selectedCount: Int
        get() = if (isActive) forumIds.size else 0

    fun normalized(): TimelineForumFilter {
        if (mode == TimelineForumFilterMode.ALL) return NONE
        val cleaned = forumIds.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !isTimelinePseudoBoardId(it) }
            .distinct()
            .toList()
        return if (cleaned.isEmpty()) NONE else copy(forumIds = cleaned)
    }

    fun matches(fid: String?, forumIdSet: Set<String> = forumIds.toSet()): Boolean {
        if (!isActive) return true
        val cleaned = fid?.trim().orEmpty()
        return when (mode) {
            TimelineForumFilterMode.ALL -> true
            TimelineForumFilterMode.INCLUDE -> cleaned.isNotEmpty() && cleaned in forumIdSet
            TimelineForumFilterMode.EXCLUDE -> cleaned.isEmpty() || cleaned !in forumIdSet
        }
    }

    fun hideBoardFromTimeline(forumId: String): TimelineForumFilter {
        val cleaned = forumId.trim()
        if (cleaned.isEmpty() || isTimelinePseudoBoardId(cleaned)) return this
        val current = normalized()
        return when (current.mode) {
            TimelineForumFilterMode.ALL -> TimelineForumFilter(
                mode = TimelineForumFilterMode.EXCLUDE,
                forumIds = listOf(cleaned)
            )
            TimelineForumFilterMode.EXCLUDE -> {
                if (cleaned in current.forumIds) current
                else current.copy(forumIds = current.forumIds + cleaned)
            }
            TimelineForumFilterMode.INCLUDE -> {
                current.copy(forumIds = current.forumIds.filterNot { it == cleaned }).normalized()
            }
        }
    }

    companion object {
        val NONE = TimelineForumFilter()
    }
}

fun filterSelectableTimelineForumGroups(groups: List<ForumGroup>): List<ForumGroup> {
    if (groups.isEmpty()) return emptyList()
    val seenIds = HashSet<String>()
    return groups.mapNotNull { group ->
        val filteredForums = group.forums.mapNotNull { forum ->
            val trimmedId = forum.id.trim()
            if (trimmedId.isEmpty() || isTimelinePseudoBoardId(trimmedId) || !seenIds.add(trimmedId)) {
                null
            } else if (trimmedId == forum.id) {
                forum
            } else {
                forum.copy(id = trimmedId)
            }
        }
        if (filteredForums.isEmpty()) null else group.copy(forums = filteredForums)
    }
}
