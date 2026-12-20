package com.mioo.dao.data.model

import androidx.compose.runtime.Immutable
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@Immutable
@JsonClass(generateAdapter = true)
data class ForumGroup(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "sort") val sort: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "forums") val forums: List<Forum> = emptyList()
)

@Immutable
@JsonClass(generateAdapter = true)
data class Forum(
    @Json(name = "id") val id: String,
    @Json(name = "fgroup") val fgroup: String? = null,
    @Json(name = "sort") val sort: String? = null,
    @Json(name = "name") val name: String,
    @Json(name = "showName") val showName: String? = null,
    @Json(name = "msg") val msg: String? = null,
    @Json(name = "interval") val interval: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
    @Json(name = "updateAt") val updateAt: String? = null,
    @Json(name = "status") val status: String? = null
)

@Immutable
@JsonClass(generateAdapter = true)
data class TimelineItem(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "notice") val notice: String? = null,
    @Json(name = "max_page") val maxPage: Int? = null
) {
    val label: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: name

    val forumId: String
        get() = timelineForumId(id.toString())
}

val DEFAULT_TIMELINE_ITEMS: List<TimelineItem> = listOf(
    TimelineItem(id = 1, name = "综合线", displayName = "综合线", notice = "不包含部分特殊版块", maxPage = 20),
    TimelineItem(id = 2, name = "创作线", displayName = "创作线", notice = "", maxPage = 30),
    TimelineItem(id = 3, name = "非创作线", displayName = "非创作线", notice = "", maxPage = 20),
    TimelineItem(id = 4, name = "亚文化线", displayName = "亚文化线", notice = "", maxPage = 20),
    TimelineItem(id = 5, name = "综合2线", displayName = "综合2线", notice = "", maxPage = 20),
    TimelineItem(id = 6, name = "游戏线", displayName = "游戏线", notice = "", maxPage = 20),
    TimelineItem(id = 7, name = "生活线", displayName = "生活线", notice = "", maxPage = 20)
)
