package com.mioo.dao.ui.screens.usersystem

import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.ByteString.Companion.decodeBase64
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

const val USER_SYSTEM_HOME_URL = "https://www.nmbxd1.com/Member/User/Index/index.html"
const val USER_SYSTEM_LOGIN_URL = "https://www.nmbxd1.com/Member/User/Index/login.html"
const val USER_SYSTEM_COOKIE_LIST_URL = "https://www.nmbxd1.com/Member/User/Cookie/index.html"

val USER_SYSTEM_ALLOWED_HOSTS: Set<String> = setOf(
    "www.nmbxd1.com",
    "nmbxd1.com",
    "www.nmbxd.com",
    "nmbxd.com"
)

enum class UserSystemUrlDecision {
    ALLOW_IN_WEBVIEW,
    CLOSE_TO_APP,
    BLOCK_EXTERNAL
}

enum class UserSystemPageKind(val label: String) {
    LOGIN("登录"),
    DASHBOARD("首页"),
    COOKIE_LIST("饼干列表"),
    COOKIE_EXPORT("饼干导出"),
    COOKIE_APPLY("领取饼干"),
    OTHER("用户系统")
}

data class ExportedCookiePayload(
    val cookie: String,
    val name: String,
    val rawJson: String
)

fun classifyUserSystemUrl(url: String?): UserSystemUrlDecision {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return UserSystemUrlDecision.BLOCK_EXTERNAL
    if (trimmed.equals("about:blank", ignoreCase = true)) {
        return UserSystemUrlDecision.ALLOW_IN_WEBVIEW
    }
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return UserSystemUrlDecision.BLOCK_EXTERNAL
    val scheme = uri.scheme?.lowercase() ?: return UserSystemUrlDecision.BLOCK_EXTERNAL
    if (scheme != "http" && scheme != "https") return UserSystemUrlDecision.BLOCK_EXTERNAL
    val host = uri.host?.lowercase() ?: return UserSystemUrlDecision.BLOCK_EXTERNAL
    if (host !in USER_SYSTEM_ALLOWED_HOSTS) return UserSystemUrlDecision.BLOCK_EXTERNAL
    val rawPath = uri.rawPath.orEmpty().ifEmpty { "/" }.lowercase()
    return when {
        rawPath == "/member" || rawPath.startsWith("/member/") -> UserSystemUrlDecision.ALLOW_IN_WEBVIEW
        rawPath == "/" ||
            rawPath.startsWith("/f/") ||
            rawPath.startsWith("/t/") ||
            rawPath.startsWith("/forum/") -> UserSystemUrlDecision.CLOSE_TO_APP
        else -> UserSystemUrlDecision.BLOCK_EXTERNAL
    }
}

fun detectUserSystemPageKind(url: String?): UserSystemPageKind {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return UserSystemPageKind.OTHER
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return UserSystemPageKind.OTHER
    val path = uri.rawPath.orEmpty().lowercase()
    return when {
        path.startsWith("/member/user/index/login") ||
            path.startsWith("/member/user/index/sendregister") ||
            path.startsWith("/member/user/index/sendforgotpassword") -> UserSystemPageKind.LOGIN
        path.startsWith("/member/user/index/index") -> UserSystemPageKind.DASHBOARD
        path.startsWith("/member/user/cookie/index") -> UserSystemPageKind.COOKIE_LIST
        path.startsWith("/member/user/cookie/export/") -> UserSystemPageKind.COOKIE_EXPORT
        path.startsWith("/member/user/cookie/apply") -> UserSystemPageKind.COOKIE_APPLY
        else -> UserSystemPageKind.OTHER
    }
}

/**
 * Extracts and decodes the cookie JSON payload from X-island's export QR image src:
 * `http://publicapi.ovear.info/qrcode.php?w=500&text=<URL_ENCODED_BASE64>&base64=1`
 * where Base64 decodes to `{"cookie":"<userhash>","name":"<cookieName>"}`.
 */
fun decodeExportQrPayload(qrImageSrc: String?): ExportedCookiePayload? {
    val trimmed = qrImageSrc?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val query = trimmed.substringAfter('?', missingDelimiterValue = "").substringBefore('#')
    if (query.isEmpty()) return null
    val encodedText = query.split('&')
        .firstOrNull { it.startsWith("text=") }
        ?.removePrefix("text=")
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val base64Text = runCatching {
        URLDecoder.decode(encodedText, StandardCharsets.UTF_8.name())
    }.getOrNull()?.trim().orEmpty()
    if (base64Text.isEmpty()) return null
    val normalizedBase64 = base64Text
        .replace('-', '+')
        .replace('_', '/')
        .let { s ->
            val rem = s.length % 4
            if (rem == 0) s else s + "=".repeat(4 - rem)
        }
    val decodedJson = normalizedBase64.decodeBase64()?.utf8()?.trim().orEmpty()
    if (!decodedJson.startsWith("{")) return null
    return parseExportedCookieJson(decodedJson)
}

private fun parseExportedCookieJson(rawJson: String): ExportedCookiePayload? {
    val reader = JsonReader.of(Buffer().writeUtf8(rawJson))
    return try {
        var cookie = ""
        var userhash = ""
        var name = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "cookie" -> cookie = reader.readStringOrSkip()
                "userhash" -> userhash = reader.readStringOrSkip()
                "name" -> name = reader.readStringOrSkip()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        val effectiveCookie = cookie.ifBlank { userhash }.trim()
        if (effectiveCookie.isEmpty()) null
        else ExportedCookiePayload(cookie = effectiveCookie, name = name.trim(), rawJson = rawJson)
    } catch (_: Exception) {
        null
    } finally {
        reader.close()
    }
}

private fun JsonReader.readStringOrSkip(): String = when (peek()) {
    JsonReader.Token.STRING -> nextString()
    JsonReader.Token.NUMBER -> nextString()
    else -> {
        skipValue()
        ""
    }
}
