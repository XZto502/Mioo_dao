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
const val USER_SYSTEM_COOKIE_APPLY_URL = "https://www.nmbxd1.com/Member/User/Cookie/apply.html"
const val USER_SYSTEM_MOBILE_AUTH_URL = "https://www.nmbxd1.com/Member/User/Authentication/mobile.html"
const val USER_SYSTEM_CHANGE_MOBILE_URL = "https://www.nmbxd1.com/Member/User/Authentication/changeMobileInit.html"
const val USER_SYSTEM_CHANGE_PASSWORD_URL = "https://www.nmbxd1.com/Member/User/Index/changePassword.html"
const val USER_SYSTEM_CHANGE_EMAIL_URL = "https://www.nmbxd1.com/Member/User/Setting/sendChangeEmailCode.html"
const val USER_SYSTEM_DISABLE_ACCOUNT_URL = "https://www.nmbxd1.com/Member/User/Disable/index.html"
const val USER_SYSTEM_LOGOUT_URL = "https://www.nmbxd1.com/Member/User/Index/logout.html"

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

private val SWITCH_TO_PATH_REGEX =
    Regex("^/member/user/cookie/switchto/id/([^/.]+)(?:\\.html)?$", RegexOption.IGNORE_CASE)

private val QR_IMG_SRC_REGEX =
    Regex("""<img\b[^>]*\bsrc\s*=\s*(?:"([^"]*qrcode\.php[^"]*)"|'([^']*qrcode\.php[^']*)')""", RegexOption.IGNORE_CASE)

private val QR_URL_FALLBACK_REGEX =
    Regex("""https?://[^"'<>\s]*qrcode\.php\?[^"'<>\s]+""", RegexOption.IGNORE_CASE)

fun userSystemPageSubtitle(url: String?): String {
    val trimmed = url?.trim().orEmpty()
    if (trimmed.isEmpty()) return "用户系统"
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return "用户系统"
    val path = uri.rawPath.orEmpty().lowercase()
    return when {
        path.startsWith("/member/user/index/login") -> "登录账号"
        path.startsWith("/member/user/index/sendregister") -> "注册账号"
        path.startsWith("/member/user/index/sendforgotpassword") -> "找回密码"
        path.startsWith("/member/user/index/index") -> "用户首页"
        path.startsWith("/member/user/cookie/index") -> "饼干列表"
        path.startsWith("/member/user/cookie/export/") -> "导出饼干"
        path.startsWith("/member/user/cookie/apply") -> "领取饼干"
        path.startsWith("/member/user/authentication/mobile") -> "手机绑定"
        path.startsWith("/member/user/authentication/changemobile") -> "修改绑定手机"
        path.startsWith("/member/user/index/changepassword") -> "修改密码"
        path.startsWith("/member/user/setting/") -> "修改邮箱"
        path.startsWith("/member/user/disable/") -> "注销账号"
        else -> "用户系统"
    }
}

fun extractSwitchToCookieId(url: String?): String? {
    if (classifyUserSystemUrl(url) != UserSystemUrlDecision.ALLOW_IN_WEBVIEW) return null
    val uri = runCatching { URI(url!!.trim()) }.getOrNull() ?: return null
    val path = uri.rawPath.orEmpty()
    val match = SWITCH_TO_PATH_REGEX.matchEntire(path) ?: return null
    return match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
}

fun buildCookieExportUrl(baseUrl: String?, cookieId: String): String {
    val host = runCatching { URI(baseUrl?.trim().orEmpty()).host?.lowercase() }
        .getOrNull()
        ?.takeIf { it in USER_SYSTEM_ALLOWED_HOSTS }
        ?: "www.nmbxd1.com"
    return "https://$host/Member/User/Cookie/export/id/$cookieId.html"
}

fun extractExportQrSrcFromHtml(html: String?): String? {
    val raw = html?.takeIf { it.isNotBlank() } ?: return null
    val imgMatch = QR_IMG_SRC_REGEX.find(raw)
    val candidate = imgMatch?.let { m ->
        m.groupValues[1].ifEmpty { m.groupValues[2] }
    } ?: QR_URL_FALLBACK_REGEX.find(raw)?.value
    return candidate
        ?.replace("&amp;", "&")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

fun extractCookieHashPure(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    if (!trimmed.startsWith("{")) return trimmed
    val reader = JsonReader.of(Buffer().writeUtf8(trimmed))
    return try {
        var cookie = ""
        var userhash = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "cookie" -> cookie = reader.readStringOrSkip()
                "userhash" -> userhash = reader.readStringOrSkip()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        cookie.ifBlank { userhash }.trim().takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    } finally {
        reader.close()
    }
}

fun extractCookieNamePure(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    if (!trimmed.startsWith("{")) return trimmed.take(6)
    val reader = JsonReader.of(Buffer().writeUtf8(trimmed))
    return try {
        var name = ""
        var cookie = ""
        var userhash = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "name" -> name = reader.readStringOrSkip()
                "cookie" -> cookie = reader.readStringOrSkip()
                "userhash" -> userhash = reader.readStringOrSkip()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        name.trim().ifBlank { cookie.trim() }.ifBlank { userhash.trim() }
    } catch (_: Exception) {
        ""
    } finally {
        reader.close()
    }
}

data class CookieMergeResult(
    val mergedCookies: List<String>,
    val addedCount: Int,
    val skippedCount: Int,
    val selectedIndex: Int
)

fun mergeImportedCookies(
    existingCookies: List<String>,
    incomingCookies: List<String>,
    currentSelectedIndex: Int,
    selectTargetHash: String? = null
): CookieMergeResult {
    val merged = existingCookies.toMutableList()
    val knownHashes = HashSet<String>()
    existingCookies.forEach { entry ->
        extractCookieHashPure(entry)?.let { knownHashes.add(it) }
    }
    var added = 0
    var skipped = 0
    incomingCookies.forEach { raw ->
        val trimmed = raw.trim()
        val hash = extractCookieHashPure(trimmed)
        if (hash.isNullOrEmpty()) return@forEach
        if (!knownHashes.add(hash)) {
            skipped += 1
        } else {
            merged.add(trimmed)
            added += 1
        }
    }
    val targetHash = selectTargetHash?.trim().takeIf { !it.isNullOrEmpty() }
    val selectedIndex = when {
        merged.isEmpty() -> 0
        targetHash != null -> {
            val found = merged.indexOfFirst { extractCookieHashPure(it) == targetHash }
            if (found >= 0) found else currentSelectedIndex.coerceIn(0, merged.lastIndex)
        }
        existingCookies.isEmpty() -> 0
        else -> currentSelectedIndex.coerceIn(0, merged.lastIndex)
    }
    return CookieMergeResult(
        mergedCookies = merged,
        addedCount = added,
        skippedCount = skipped,
        selectedIndex = selectedIndex
    )
}

fun escapeJsString(raw: String): String = buildString(raw.length + 2) {
    append('"')
    for (ch in raw) {
        when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '<' -> append("\\u003C")
            '>' -> append("\\u003E")
            '\u2028' -> append("\\u2028")
            '\u2029' -> append("\\u2029")
            else -> append(ch)
        }
    }
    append('"')
}

private fun JsonReader.readStringOrSkip(): String = when (peek()) {
    JsonReader.Token.STRING -> nextString()
    JsonReader.Token.NUMBER -> nextString()
    else -> {
        skipValue()
        ""
    }
}
