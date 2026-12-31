package com.mioo.dao.data.repository

import com.mioo.dao.data.model.XdResponse
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves board/forum display names from [ForumRepository] with an in-memory cache.
 */
@Singleton
class ForumNameResolver @Inject constructor(
    private val forumRepository: ForumRepository
) {
    /** fid → 板块名。列表在线抓一次后内存缓存；离线/失败退化为「板块 <fid>」。 */
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun lookup(fid: String?): String {
        if (fid.isNullOrBlank()) return "板块"
        cache[fid]?.let { return it }
        runCatching {
            forumRepository.getForumList().first().let { response ->
                if (response is XdResponse.Success) {
                    response.data.forEach { group ->
                        group.forums.forEach { forum -> cache[forum.id] = forum.name }
                    }
                }
            }
        }
        return cache[fid] ?: "板块 $fid"
    }

    fun cachedOrFallback(fid: String?): String =
        if (fid == null) "板块" else cache[fid] ?: "板块 $fid"
}
