package com.mioo.dao.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 报错卡片所处的业务场景，方便彩蛋按页面区分文案或触发条件。
 */
enum class NetworkErrorScene {
    FORUM,
    THREAD,
    FEED
}

/**
 * 归一化后的网络错误类型。
 */
enum class NetworkErrorKind {
    OFFLINE,
    TIMEOUT,
    HTTP,
    UNKNOWN
}

private val EXPLICIT_HTTP_STATUS_REGEX = Regex(
    pattern = """(?i)(?:http(?:\s*/\s*\d\.\d)?\s*(?:status|code|状态码)?\s*[:：\s(]*|status\s*(?:code)?\s*[:：\s=]*|状态码\s*[:：\s]*|异常\s*\()([1-5]\d{2})(?:\b|\))"""
)
private val LEADING_HTTP_STATUS_REGEX = Regex("""^\s*([1-5]\d{2})\s+[A-Za-z][A-Za-z\s-]{2,}$""")

/**
 * 从报错文案中提取明确的 3 位 HTTP 状态码（100..599），避免误伤串号等普通数字。
 */
fun extractHttpStatusCode(message: String): Int? {
    if (message.isBlank()) return null
    val match = EXPLICIT_HTTP_STATUS_REGEX.find(message)
        ?: LEADING_HTTP_STATUS_REGEX.find(message)
        ?: return null
    val code = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
    return code.takeIf { it in 100..599 }
}

/**
 * 根据报错文案、状态码与超时标记推断网络错误类别。
 */
fun inferNetworkErrorKind(
    message: String,
    httpStatusCode: Int?,
    isTimeout: Boolean
): NetworkErrorKind {
    if (isTimeout || httpStatusCode in setOf(408, 504, 522, 524)) {
        return NetworkErrorKind.TIMEOUT
    }
    val lower = message.lowercase()
    val isOffline = message.contains("断网") ||
        message.contains("无网络") ||
        message.contains("网络不可用") ||
        message.contains("检查网络") ||
        message.contains("无法解析") ||
        message.contains("连接失败") ||
        lower.contains("unknownhost") ||
        lower.contains("connectexception") ||
        lower.contains("noroutetohost") ||
        lower.contains("network is unreachable") ||
        lower.contains("eai_nodata")
    if (isOffline) return NetworkErrorKind.OFFLINE
    if (httpStatusCode != null) return NetworkErrorKind.HTTP
    return NetworkErrorKind.UNKNOWN
}

/**
 * 传递给彩蛋提供方的上下文快照。
 *
 * @property scene 当前报错卡片所在页面场景。
 * @property errorMessage 原始错误文案。
 * @property retryCount 当前卡片展示期间用户点击「重试」的累计次数。
 * @property iconTapCount 当前卡片展示期间用户点击状态图标的累计次数。
 * @property isTimeout 是否命中超时类报错关键字，便于针对连接超时定制彩蛋。
 * @property httpStatusCode 显式透传或从报错文案提取的 HTTP 状态码。
 * @property errorKind 归一化后的网络错误类型。
 */
data class NetworkErrorEasterEggContext(
    val scene: NetworkErrorScene,
    val errorMessage: String,
    val retryCount: Int = 0,
    val iconTapCount: Int = 0,
    val isTimeout: Boolean = isTimeoutErrorMessage(errorMessage),
    val httpStatusCode: Int? = extractHttpStatusCode(errorMessage),
    val errorKind: NetworkErrorKind = inferNetworkErrorKind(errorMessage, httpStatusCode, isTimeout)
)

/**
 * 判断报错信息是否属于连接/请求超时类型。
 */
fun isTimeoutErrorMessage(message: String): Boolean {
    if (message.isBlank()) return false
    val lower = message.lowercase()
    return message.contains("超时") ||
        lower.contains("timeout") ||
        lower.contains("timed out")
}

/**
 * Fumo 状态码彩蛋的渲染规格。
 */
data class FumoEasterEggSpec(
    val statusCode: Int,
    val localAssetPath: String,
    val remoteUrl: String?,
    val label: String,
    val englishReason: String,
    val sourceRepoUrl: String = FumoHttpCatalog.HTTP_FUMOS_REPO_URL
)

/**
 * 彩蛋输出状态：任意非空字段都会覆盖或补充报错卡片的对应展示区域。
 *
 * @property titleOverride 覆盖卡片主标题（为 null 时保持默认标题）。
 * @property badgeText 标题右侧的小徽标文案（如触发彩蛋提示）。
 * @property footnote 报错正文下方的补充说明/彩蛋文案。
 * @property retryLabelOverride 覆盖主按钮「重试」文案（为 null 时保持默认）。
 * @property fumoEasterEgg 可选的 Fumo 状态码图片彩蛋规格。
 */
data class NetworkErrorEasterEggState(
    val titleOverride: String? = null,
    val badgeText: String? = null,
    val footnote: String? = null,
    val retryLabelOverride: String? = null,
    val fumoEasterEgg: FumoEasterEggSpec? = null
)

data class FumoCollectionProgress(
    val seenCount: Int,
    val totalCount: Int
)

/**
 * HTTP Fumos 状态码映射与本地核心资源目录（基于 MIT 开源项目 smalllqiang/HTTP-Fumos）。
 */
object FumoHttpCatalog {
    const val HTTP_FUMOS_REPO_URL = "https://github.com/smalllqiang/HTTP-Fumos"
    const val HTTP_418_GAG_LABEL = "喵岛是一只茶壶，拒绝泡咖啡，但可以给你倒杯茶 ( ´_ゝ`)旦"
    private const val REMOTE_BASE_URL = "https://http-fumos.smalllqiang.workers.dev"

    val BUNDLED_CODES: Set<Int> = setOf(403, 404, 408, 429, 500, 502, 503, 504, 599)

    val SUPPORTED_REMOTE_CODES: Set<Int> = setOf(
        100, 101, 102, 103,
        200, 201, 202, 203, 204, 205, 206, 207, 208, 214, 226,
        300, 301, 302, 303, 304, 305, 307, 308,
        400, 401, 402, 403, 404, 405, 406, 407, 408, 409, 410, 411, 412, 413, 414,
        415, 416, 417, 418, 419, 420, 421, 422, 423, 424, 425, 426, 428, 429, 431,
        444, 450, 451, 495, 496, 497, 498, 499,
        500, 501, 502, 503, 504, 505, 506, 507, 508, 509, 510, 511,
        521, 522, 523, 525, 530, 599
    )

    fun resolveSpec(
        context: NetworkErrorEasterEggContext,
        allowThirdPartyServices: Boolean
    ): FumoEasterEggSpec {
        val exactCode = context.httpStatusCode?.takeIf { it in 100..599 }
        val isBusinessNotFound = exactCode == null && isNotFoundMessage(context.errorMessage)
        val effectiveCode = exactCode ?: if (isBusinessNotFound) 404 else null
        val localCode = when {
            effectiveCode != null && effectiveCode in BUNDLED_CODES -> effectiveCode
            context.errorKind == NetworkErrorKind.TIMEOUT -> 408
            context.errorKind == NetworkErrorKind.OFFLINE -> 599
            effectiveCode != null && effectiveCode in 400..499 -> 404
            effectiveCode != null && effectiveCode in 500..599 -> 500
            else -> 599
        }
        val displayCode = effectiveCode ?: localCode
        val remoteUrl = if (
            allowThirdPartyServices &&
            effectiveCode != null &&
            effectiveCode !in BUNDLED_CODES &&
            effectiveCode in SUPPORTED_REMOTE_CODES
        ) {
            "$REMOTE_BASE_URL/$effectiveCode.jpg"
        } else {
            null
        }
        return FumoEasterEggSpec(
            statusCode = displayCode,
            localAssetPath = "file:///android_asset/fumo/$localCode.jpg",
            remoteUrl = remoteUrl,
            label = statusLabel(displayCode, context.errorKind),
            englishReason = englishReasonPhrase(displayCode)
        )
    }

    /**
     * 随机抽取一张 HTTP Fumo 规格；[allowThirdPartyServices] 开启且未要求 [preferLocalOnly] 时，
     * 从全套远端目录抽取，否则仅从内置 9 张抽取。
     */
    fun randomSpec(
        allowThirdPartyServices: Boolean,
        preferLocalOnly: Boolean = false,
        excludeCode: Int? = null,
        random: kotlin.random.Random = kotlin.random.Random.Default
    ): FumoEasterEggSpec {
        val pool = if (allowThirdPartyServices && !preferLocalOnly) {
            SUPPORTED_REMOTE_CODES
        } else {
            BUNDLED_CODES
        }
        val candidates = if (excludeCode != null && pool.size > 1) {
            pool.filter { it != excludeCode }
        } else {
            pool.toList()
        }.sorted()
        val pickedCode = candidates[random.nextInt(candidates.size)]
        val localCode = when {
            pickedCode in BUNDLED_CODES -> pickedCode
            pickedCode in 400..499 -> 404
            pickedCode in 500..599 -> 500
            else -> 599
        }
        val remoteUrl = if (
            allowThirdPartyServices &&
            !preferLocalOnly &&
            pickedCode !in BUNDLED_CODES &&
            pickedCode in SUPPORTED_REMOTE_CODES
        ) {
            "$REMOTE_BASE_URL/$pickedCode.jpg"
        } else {
            null
        }
        return FumoEasterEggSpec(
            statusCode = pickedCode,
            localAssetPath = "file:///android_asset/fumo/$localCode.jpg",
            remoteUrl = remoteUrl,
            label = statusLabel(pickedCode, NetworkErrorKind.HTTP),
            englishReason = englishReasonPhrase(pickedCode)
        )
    }

    fun specForCode(
        statusCode: Int,
        allowThirdPartyServices: Boolean
    ): FumoEasterEggSpec {
        val localCode = when {
            statusCode in BUNDLED_CODES -> statusCode
            statusCode in 400..499 -> 404
            statusCode in 500..599 -> 500
            else -> 599
        }
        val remoteUrl = if (
            allowThirdPartyServices &&
            statusCode !in BUNDLED_CODES &&
            statusCode in SUPPORTED_REMOTE_CODES
        ) {
            "$REMOTE_BASE_URL/$statusCode.jpg"
        } else {
            null
        }
        return FumoEasterEggSpec(
            statusCode = statusCode,
            localAssetPath = "file:///android_asset/fumo/$localCode.jpg",
            remoteUrl = remoteUrl,
            label = statusLabel(statusCode, NetworkErrorKind.HTTP),
            englishReason = englishReasonPhrase(statusCode)
        )
    }

    fun collectionProgress(
        seenCodes: Set<Int>,
        allowThirdPartyServices: Boolean
    ): FumoCollectionProgress {
        val pool = if (allowThirdPartyServices) SUPPORTED_REMOTE_CODES else BUNDLED_CODES
        return FumoCollectionProgress(
            seenCount = seenCodes.count { it in pool },
            totalCount = pool.size
        )
    }

    /**
     * 仅从非内置的在线目录随机抽取一张 Fumo（供弹窗后台预取使用）。
     */
    fun randomRemoteOnlySpec(
        excludeCode: Int? = null,
        random: kotlin.random.Random = kotlin.random.Random.Default
    ): FumoEasterEggSpec {
        val remoteOnly = SUPPORTED_REMOTE_CODES - BUNDLED_CODES
        val candidates = if (excludeCode != null && remoteOnly.size > 1) {
            remoteOnly.filter { it != excludeCode }
        } else {
            remoteOnly.toList()
        }.sorted()
        val pickedCode = candidates[random.nextInt(candidates.size)]
        val localCode = when {
            pickedCode in 400..499 -> 404
            pickedCode in 500..599 -> 500
            else -> 599
        }
        return FumoEasterEggSpec(
            statusCode = pickedCode,
            localAssetPath = "file:///android_asset/fumo/$localCode.jpg",
            remoteUrl = "$REMOTE_BASE_URL/$pickedCode.jpg",
            label = statusLabel(pickedCode, NetworkErrorKind.HTTP),
            englishReason = englishReasonPhrase(pickedCode)
        )
    }

    private fun isNotFoundMessage(message: String): Boolean {
        if (message.isBlank()) return false
        val lower = message.lowercase()
        return message.contains("不存在") ||
            message.contains("已删除") ||
            message.contains("找不到") ||
            lower.contains("not found")
    }

    private fun englishReasonPhrase(code: Int): String = when (code) {
        100 -> "Continue"
        101 -> "Switching Protocols"
        102 -> "Processing"
        103 -> "Early Hints"
        200 -> "OK"
        201 -> "Created"
        202 -> "Accepted"
        203 -> "Non-Authoritative Information"
        204 -> "No Content"
        205 -> "Reset Content"
        206 -> "Partial Content"
        300 -> "Multiple Choices"
        301 -> "Moved Permanently"
        302 -> "Found"
        303 -> "See Other"
        304 -> "Not Modified"
        307 -> "Temporary Redirect"
        308 -> "Permanent Redirect"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        402 -> "Payment Required"
        403 -> "Forbidden"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        408 -> "Request Timeout"
        410 -> "Gone"
        418 -> "I'm a teapot"
        429 -> "Too Many Requests"
        451 -> "Unavailable For Legal Reasons"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        503 -> "Service Unavailable"
        504 -> "Gateway Timeout"
        521 -> "Web Server Is Down"
        522 -> "Connection Timed Out"
        523 -> "Origin Is Unreachable"
        525 -> "SSL Handshake Failed"
        599 -> "Network Connect Timeout Error"
        in 100..199 -> "Informational"
        in 200..299 -> "Success"
        in 300..399 -> "Redirection"
        in 400..499 -> "Client Error"
        in 500..599 -> "Server Error"
        else -> "HTTP Error"
    }

    private fun statusLabel(code: Int, errorKind: NetworkErrorKind): String = when {
        errorKind == NetworkErrorKind.OFFLINE && code == 599 -> "网络断开 · 599（Fumo 离线待机中）"
        code in 100..199 -> "HTTP $code · 信息响应"
        code in 200..299 -> "HTTP $code · 请求成功"
        code in 300..399 -> "HTTP $code · 重定向"
        code == 403 -> "HTTP 403 · 拒绝访问"
        code == 404 -> "HTTP 404 · 找不到资源"
        code == 408 -> "连接超时 · 408"
        code == 418 -> HTTP_418_GAG_LABEL
        code == 429 -> "HTTP 429 · 请求过快"
        code == 500 -> "HTTP 500 · 服务器内部错误"
        code == 502 -> "HTTP 502 · 网关异常"
        code == 503 -> "HTTP 503 · 服务暂不可用"
        code == 504 -> "HTTP 504 · 网关超时"
        code == 599 -> "网络连接超时 / 中断 · 599"
        code in 400..499 -> "HTTP $code · 客户端请求异常"
        code in 500..599 -> "HTTP $code · 服务端异常"
        else -> "HTTP $code · 请求异常"
    }
}

/**
 * 报错卡片彩蛋提供接口。
 *
 * 后续只需实现该接口并通过 [LocalNetworkErrorEasterEggProvider] 或
 * [NetworkErrorStateCard] 的 `easterEggProvider` 参数注入即可生效。
 */
fun interface NetworkErrorEasterEggProvider {
    fun resolve(context: NetworkErrorEasterEggContext): NetworkErrorEasterEggState?
}

/**
 * 默认空实现：不展示任何占位彩蛋文案。
 */
object DefaultNetworkErrorEasterEggProvider : NetworkErrorEasterEggProvider {
    override fun resolve(context: NetworkErrorEasterEggContext): NetworkErrorEasterEggState? = null
}

/**
 * HTTP Fumos 报错彩蛋提供方：报错时直接展示对应状态的 Fumo 图片与状态文案。
 */
class FumoNetworkErrorEasterEggProvider(
    private val enabled: Boolean,
    private val allowThirdPartyServices: Boolean
) : NetworkErrorEasterEggProvider {
    override fun resolve(context: NetworkErrorEasterEggContext): NetworkErrorEasterEggState? {
        if (!enabled) return null
        val spec = FumoHttpCatalog.resolveSpec(context, allowThirdPartyServices)
        val extraHint = when {
            context.iconTapCount >= 3 -> "（Fumo 已被戳 ${context.iconTapCount} 下）"
            context.retryCount >= 3 -> "（已连续重试 ${context.retryCount} 次，先喘口气吧）"
            else -> ""
        }
        val baseFootnote = if (spec.statusCode == 418) {
            "${spec.statusCode} · ${spec.englishReason} · ${FumoHttpCatalog.HTTP_418_GAG_LABEL}"
        } else {
            "${spec.statusCode} · ${spec.englishReason}"
        }
        return NetworkErrorEasterEggState(
            badgeText = "HTTP ${spec.statusCode}",
            footnote = "$baseFootnote$extraHint",
            fumoEasterEgg = spec
        )
    }
}

val LocalNetworkErrorEasterEggProvider = staticCompositionLocalOf<NetworkErrorEasterEggProvider> {
    DefaultNetworkErrorEasterEggProvider
}

val LocalNetworkErrorFumoEnabled = staticCompositionLocalOf { true }

val LocalNetworkErrorFumoToggle = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

val LocalFumoSeenRecorder = staticCompositionLocalOf<((Int) -> Unit)?> { null }
