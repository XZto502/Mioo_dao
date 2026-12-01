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
 * 传递给彩蛋提供方的上下文快照。
 *
 * @property scene 当前报错卡片所在页面场景。
 * @property errorMessage 原始错误文案。
 * @property retryCount 当前卡片展示期间用户点击「重试」的累计次数。
 * @property iconTapCount 当前卡片展示期间用户点击状态图标的累计次数。
 * @property isTimeout 是否命中超时类报错关键字，便于针对连接超时定制彩蛋。
 */
data class NetworkErrorEasterEggContext(
    val scene: NetworkErrorScene,
    val errorMessage: String,
    val retryCount: Int = 0,
    val iconTapCount: Int = 0,
    val isTimeout: Boolean = isTimeoutErrorMessage(errorMessage)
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
 * 彩蛋输出状态：任意非空字段都会覆盖或补充报错卡片的对应展示区域。
 *
 * @property titleOverride 覆盖卡片主标题（为 null 时保持默认标题）。
 * @property badgeText 标题右侧的小徽标文案（如触发彩蛋提示）。
 * @property footnote 报错正文下方的补充说明/彩蛋文案。
 * @property retryLabelOverride 覆盖主按钮「重试」文案（为 null 时保持默认）。
 */
data class NetworkErrorEasterEggState(
    val titleOverride: String? = null,
    val badgeText: String? = null,
    val footnote: String? = null,
    val retryLabelOverride: String? = null
)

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
 *
 * 示例：
 * ```kotlin
 * val provider = NetworkErrorEasterEggProvider { ctx ->
 *     when {
 *         ctx.iconTapCount >= 5 -> NetworkErrorEasterEggState(footnote = "点图标彩蛋")
 *         ctx.isTimeout && ctx.retryCount >= 3 -> NetworkErrorEasterEggState(footnote = "多次超时彩蛋")
 *         else -> null
 *     }
 * }
 * ```
 */
object DefaultNetworkErrorEasterEggProvider : NetworkErrorEasterEggProvider {
    override fun resolve(context: NetworkErrorEasterEggContext): NetworkErrorEasterEggState? = null
}

val LocalNetworkErrorEasterEggProvider = staticCompositionLocalOf<NetworkErrorEasterEggProvider> {
    DefaultNetworkErrorEasterEggProvider
}
