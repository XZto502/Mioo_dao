package com.mioo.dao.ui.components

import androidx.compose.runtime.Immutable
import com.mioo.dao.data.model.Reply
import com.mioo.dao.data.model.Thread
import com.mioo.dao.data.model.effectiveTitle

/**
 * Common data model representing a post (either a thread header or a reply).
 */
@Immutable
data class PostData(
    val id: String,
    val title: String? = null,
    val userName: String? = null,
    val userId: String,
    val createdAt: String,
    val content: String,
    val imageUrl: String? = null,
    val isPo: Boolean = false,
    val isAdmin: Boolean = false,
    val isSage: Boolean = false,
    val resto: String? = null,
    /** 仅用于串内引用预留布局，不代表实际帖子内容，不写入缓存或分享图。 */
    val isQuotePlaceholder: Boolean = false
) {
    val numberLabel: String = "No.$id"
    val displayTitle: String = title?.trim().orEmpty().takeIf { it.isNotEmpty() && it != "无标题" }.orEmpty()
    val displayUserName: String = userName?.trim().orEmpty().takeIf { it.isNotEmpty() && it != "无名氏" && it != "Anonymous" }.orEmpty()
    val hasSubject: Boolean = displayTitle.isNotEmpty() || displayUserName.isNotEmpty()
}

/**
 * Pre-built list row for thread replies — heavy work done off the main thread.
 */
@Immutable
data class ReplyDisplayItem(
    val id: Long,
    val idStr: String,
    val userHash: String,
    val postData: PostData,
    val quoteIds: List<String>,
    val hasImage: Boolean,
    val rawContent: String
)

/** Preserve the server's complete clock, including seconds, throughout display/export. */
fun formatPostTime(raw: String): String = raw.trim()

/**
 * Convert a Thread data model to a display-ready PostData.
 */
fun Thread.toPostData(): PostData {
    return PostData(
        id = this.idStr,
        title = this.title.effectiveTitle(),
        userName = this.name ?: "无名氏",
        userId = this.userHash,
        createdAt = formatPostTime(this.now),
        content = this.content,
        imageUrl = IslandImage.url(this.imageUrl),
        isPo = false,
        isAdmin = this.isAdmin,
        isSage = this.isSage,
        resto = this.idStr
    )
}

/**
 * Convert a Reply to display-ready PostData.
 */
fun Reply.toPostData(isPo: Boolean): PostData {
    return PostData(
        id = this.idStr,
        title = this.title.effectiveTitle(),
        userName = this.name ?: "无名氏",
        userId = this.userHash,
        createdAt = formatPostTime(this.now),
        content = this.content,
        imageUrl = IslandImage.url(this.imageUrl),
        isPo = isPo,
        isAdmin = this.isAdmin,
        isSage = this.isSage,
        resto = this.resto?.toString() ?: this.idStr
    )
}

@Immutable
data class StablePostList(val list: List<PostData>)

internal fun pendingInlineQuote(id: String): PostData = PostData(
    id = id, userId = "", createdAt = "", content = "点击查看引用内容",
    isQuotePlaceholder = true
)
