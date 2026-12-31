package com.mioo.dao.data.api

import com.mioo.dao.data.model.UserSettings
import com.mioo.dao.data.repository.SettingsRepository
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 2-entry lock-free cache for parsed JSON cookie hashes (typically active cookie + authCookie).
 * Repeated HTTP requests with unchanged cookie strings perform zero JSONObject allocations.
 */
internal class CookieHashCache {
    private class Entry(val raw: String, val hash: String?)

    @Volatile
    private var primary: Entry? = null

    @Volatile
    private var secondary: Entry? = null

    fun getOrParse(raw: String?, parseJson: (String) -> String?): String? {
        if (raw.isNullOrBlank()) return null
        if (!raw.startsWith("{")) return raw
        primary?.let { if (it.raw == raw) return it.hash }
        secondary?.let { if (it.raw == raw) return it.hash }
        val parsed = parseJson(raw)
        secondary = primary
        primary = Entry(raw, parsed)
        return parsed
    }
}

/**
 * Attaches userhash / auth cookies without blocking the OkHttp dispatcher.
 * Reads the in-memory [SettingsRepository.settings] snapshot (eagerly shared),
 * so list scrolling + pagination never pay a DataStore round-trip per request.
 */
@Singleton
class CookieInterceptor internal constructor(
    private val settingsProvider: () -> UserSettings,
    private val jsonHashParser: (String) -> String? = ::parseJsonCookieHash,
    private val hashCache: CookieHashCache = sharedHashCache
) : Interceptor {

    @Inject
    constructor(settingsRepository: SettingsRepository) : this(
        settingsProvider = { settingsRepository.settings.value }
    )

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        // 图床不需要、也不该收到发言饼干
        if (!shouldAttachCookie(originalRequest.url.host)) {
            return chain.proceed(originalRequest)
        }
        val settings = settingsProvider()

        // X-Mioo-Cookie：串级饼干覆盖（每串记忆），优先于全局选中
        val activeCookie = hashCache.getOrParse(originalRequest.header("X-Mioo-Cookie"), jsonHashParser)
            ?: settings.cookiesList.getOrNull(settings.selectedCookieIndex)?.let {
                hashCache.getOrParse(it, jsonHashParser)
            }
            ?: settings.cookie.takeIf { it.isNotBlank() }?.let {
                hashCache.getOrParse(it, jsonHashParser)
            }

        val authCookie = hashCache.getOrParse(settings.authCookie.takeIf { it.isNotBlank() }, jsonHashParser)

        val requestBuilder = originalRequest.newBuilder()
            .header("User-Agent", "HavfunClient-Android")
        requestBuilder.removeHeader("X-Mioo-Cookie")

        val cookieParts = ArrayList<String>(2)
        if (!activeCookie.isNullOrBlank()) {
            cookieParts.add("userhash=$activeCookie")
        }
        if (!authCookie.isNullOrBlank()) {
            cookieParts.add("auth=$authCookie")
        }
        if (cookieParts.isNotEmpty()) {
            requestBuilder.header("Cookie", cookieParts.joinToString("; "))
        }

        return chain.proceed(requestBuilder.build())
    }

    private fun shouldAttachCookie(host: String): Boolean {
        val normalized = host.lowercase()
        return normalized != "image.nmb.best" &&
            !normalized.startsWith("image.") &&
            !normalized.startsWith("img.")
    }

    companion object {
        private val sharedHashCache = CookieHashCache()

        /**
         * 用户粘贴的饼干可能是 X岛导出的 JSON（{"cookie":"..."}）；归一化为纯 hash。
         * JSON 里没有 cookie/userhash 字段时返回 null（视为未配置，而不是把整段 JSON 发出去）。
         */
        fun extractHash(raw: String?): String? =
            sharedHashCache.getOrParse(raw, ::parseJsonCookieHash)

        private fun parseJsonCookieHash(raw: String): String? {
            return try {
                val json = org.json.JSONObject(raw)
                json.optString("cookie", "")
                    .ifEmpty { json.optString("userhash", "") }
                    .ifEmpty { null }
            } catch (_: Exception) {
                // 不是合法 JSON 的花括号串按原样处理
                raw
            }
        }
    }
}
