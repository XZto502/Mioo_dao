package com.mioo.dao.data.repository

import com.mioo.dao.data.api.XdApiService
import com.mioo.dao.data.api.extractQuotedJsonString
import com.mioo.dao.data.model.Thread
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** X-island business error (auth / deleted / rate limit) — not a transport failure. */
internal class ApiBusinessException(message: String) : Exception(message)

/**
 * Fetches and parses `thread` / `po` payloads and maps business/JSON errors to user-facing messages.
 */
@Singleton
class ThreadPayloadFetcher @Inject constructor(
    private val apiService: XdApiService,
    moshi: Moshi
) {
    private val threadAdapter = moshi.adapter(Thread::class.java)

    private fun extractThreadErrorEnvelope(trimmed: String): String? {
        return try {
            val o = org.json.JSONObject(trimmed)
            val hasId = o.has("id")
            val successFalse = o.has("success") && !o.optBoolean("success", true)
            val errorOnly = o.has("error") && !hasId
            if (successFalse || errorOnly) {
                val msg = sequenceOf("error", "msg", "message")
                    .map { o.optString(it) }
                    .firstOrNull { it.isNotBlank() }
                msg ?: "访问被拒绝，请先在设置中添加饼干"
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parse raw `thread`/`po` body. Rejects `{success:false,error:...}` without parsing
     * large thread payloads twice via DOM JSONObject + Moshi.
     */
    fun parseThreadBody(raw: String): Thread {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw ApiBusinessException("空响应")
        extractQuotedJsonString(trimmed)?.let { msg ->
            throw ApiBusinessException(msg.ifBlank { "该串不存在或已被删除" })
        }
        if (trimmed.startsWith("{") && trimmed.length <= 1024 &&
            (trimmed.contains("\"success\":false") || trimmed.contains("\"success\": false"))
        ) {
            extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
        }
        val parsed = try {
            threadAdapter.fromJson(trimmed)
        } catch (e: com.squareup.moshi.JsonDataException) {
            if (trimmed.startsWith("{")) {
                extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
            }
            throw e
        } catch (e: java.io.IOException) {
            if (trimmed.startsWith("{")) {
                extractThreadErrorEnvelope(trimmed)?.let { throw ApiBusinessException(it) }
            }
            throw e
        }
        return parsed ?: throw ApiBusinessException("解析串失败")
    }

    fun mapThreadException(e: Exception): String = when (e) {
        is ApiBusinessException -> e.message ?: "请求失败"
        is com.squareup.moshi.JsonDataException -> when {
            e.message?.contains("Expected BEGIN_") == true -> "该串不存在或已被删除"
            e.message?.contains("id", ignoreCase = true) == true ->
                "需要登录饼干后才能查看串详情"
            else -> e.localizedMessage ?: "解析失败"
        }
        else -> e.localizedMessage ?: "Network error"
    }

    internal suspend fun fetchThreadWithRaw(tid: String, page: Int): FetchedThread {
        val raw = apiService.thread(tid, page).string()
        return FetchedThread(parseThreadBody(raw), raw)
    }

    suspend fun fetchThread(tid: String, page: Int): Thread =
        fetchThreadWithRaw(tid, page).thread

    internal suspend fun fetchPoWithRaw(tid: String, page: Int): FetchedThread {
        val raw = apiService.po(tid, page).string()
        return FetchedThread(parseThreadBody(raw), raw)
    }

    suspend fun fetchPo(tid: String, page: Int): Thread =
        fetchPoWithRaw(tid, page).thread
}
