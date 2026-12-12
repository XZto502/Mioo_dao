package com.mioo.dao.ui.screens.settings

/**
 * Stable section IDs shared between FeatureGuideScreen and SettingsScreen
 * for deep-linking and in-page search jump/highlight.
 */
object SettingsSectionIds {
    const val APPEARANCE = "appearance"
    const val KAOMOJI = "kaomoji"
    const val READING = "reading"
    const val COOKIES = "cookies"
    const val BLOCKS = "blocks"
    const val SUBSCRIPTION = "subscription"
    const val GESTURES = "gestures"
    const val NETWORK = "network"
    const val BACKUP = "backup"
    const val OFFLINE = "offline"
    const val OPEN_SOURCE = "open_source"
}

data class SettingSectionMeta(
    val id: String,
    val title: String,
    val aliases: List<String>
)

val SETTINGS_SECTIONS: List<SettingSectionMeta> = listOf(
    SettingSectionMeta(
        id = SettingsSectionIds.APPEARANCE,
        title = "外观与主题",
        aliases = listOf(
            "主题", "头图", "模糊",
            "深色", "浅色", "暗黑", "纯黑", "amoled", "配色",
            "早苗绿", "绿岛", "经典网页", "网页端", "网页版",
            "主题色", "毛玻璃", "顶栏", "顶栏背景", "背景", "appearance", "theme"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.KAOMOJI,
        title = "颜文字与创作",
        aliases = listOf(
            "颜文字", "快捷输入", "创作者", "创作模式", "回复栏", "悬浮按钮", "自动收起",
            "涂鸦", "表情", "编辑器", "kaomoji"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.READING,
        title = "阅读与排版",
        aliases = listOf(
            "阅读", "排版", "字号", "字体", "行距", "行间距",
            "自定义字体", "预览行数", "引用", "自动显示",
            "骰点", "跑团", "安科", "分享", "水印", "自由复制", "复制", "选区", "reading"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.COOKIES,
        title = "发言与饼干",
        aliases = listOf(
            "饼干", "确认", "鉴权", "userhash", "扫码", "二维码",
            "备注", "发言", "草稿", "草稿箱", "cookie", "cookies", "auth"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.BLOCKS,
        title = "屏蔽管理",
        aliases = listOf(
            "屏蔽", "拉黑", "关键词", "关键字", "过滤", "隐藏",
            "黑名单", "block", "blocks"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.SUBSCRIPTION,
        title = "订阅与通知",
        aliases = listOf(
            "通知", "提醒", "免打扰", "间隔", "后台",
            "通知范围", "收藏夹通知", "默认提醒", "静音", "追更",
            "小组件", "桌面", "桌面小组件",
            "订阅", "收藏夹", "订阅id", "订阅ID", "uuid", "轮询", "推送", "自启动", "subscription"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.GESTURES,
        title = "手势与交互",
        aliases = listOf(
            "预测返回", "预测性返回", "手势", "防误触", "滑动", "侧滑",
            "更新通道", "正式版", "测试版", "gestures"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.NETWORK,
        title = "网络与诊断",
        aliases = listOf(
            "卡", "连不上", "诊断", "兼容", "网络",
            "通信", "超时", "延迟", "dns", "第三方", "省流量",
            "默认打开", "链接", "fumo", "彩蛋", "报错", "network"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.BACKUP,
        title = "备份与恢复",
        aliases = listOf(
            "备份", "恢复", "导入", "导出", "换机", "json", "迁移", "backup"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.OFFLINE,
        title = "离线与缓存",
        aliases = listOf(
            "离线", "缓存", "清理", "预加载", "图片缓存",
            "自动更新", "wi-fi", "wifi", "offline", "cache"
        )
    ),
    SettingSectionMeta(
        id = SettingsSectionIds.OPEN_SOURCE,
        title = "开源致谢",
        aliases = listOf(
            "开源", "致谢", "鸣谢", "协议", "fumo", "http", "license", "opensource"
        )
    )
)

private fun String.isAsciiOnly(): Boolean = all { it.code < 128 }

/**
 * Pure ASCII queries need at least 2 characters so typing a single letter like "a"
 * does not spam unrelated sections; Chinese queries match from 1 character (e.g. "卡").
 */
fun isEffectiveSettingsQuery(query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return false
    return !needle.isAsciiOnly() || needle.length >= 2
}

fun matchSettingSectionMetas(query: String): List<SettingSectionMeta> {
    val needle = query.trim().lowercase()
    if (!isEffectiveSettingsQuery(needle)) return emptyList()
    val asciiOnly = needle.isAsciiOnly()
    return SETTINGS_SECTIONS.filter { section ->
        if (asciiOnly) {
            section.id.lowercase().startsWith(needle) ||
                section.aliases.any { alias ->
                    alias.isAsciiOnly() && alias.lowercase().startsWith(needle)
                }
        } else {
            section.title.lowercase().contains(needle) ||
                section.aliases.any { alias -> alias.lowercase().contains(needle) }
        }
    }
}

fun matchSettingSections(query: String): Set<String> =
    matchSettingSectionMetas(query).mapTo(LinkedHashSet()) { it.id }

data class SettingsSectionScrollTarget(
    val itemKey: String,
    val offsetDp: Int = 0
)

internal val SETTINGS_LAZY_ITEM_KEYS: List<String> = listOf(
    "appearance_header",
    "appearance_group",
    "appearance_header_image",
    "reading_header",
    "reading_main",
    "reading_dice",
    "reading_free_copy",
    "cookies_header",
    "cookies_manage",
    "cookies_confirm",
    "cookies_draft",
    "blocks_manage",
    "feed_folders_header",
    "feed_folders",
    "subscription",
    "system_watermark",
    "system_creator",
    "system_gestures",
    "system_update_channel",
    "system_network_header",
    "system_default_links",
    "system_third_party",
    "system_network",
    "system_data_saver",
    "system_backup",
    "system_offline",
    "system_open_source"
)

internal val SETTINGS_SECTION_SCROLL_TARGETS: Map<String, SettingsSectionScrollTarget> = mapOf(
    SettingsSectionIds.APPEARANCE to SettingsSectionScrollTarget("appearance_header"),
    SettingsSectionIds.KAOMOJI to SettingsSectionScrollTarget("reading_main"),
    SettingsSectionIds.READING to SettingsSectionScrollTarget("reading_main", offsetDp = 148),
    SettingsSectionIds.COOKIES to SettingsSectionScrollTarget("cookies_manage"),
    SettingsSectionIds.BLOCKS to SettingsSectionScrollTarget("blocks_manage"),
    SettingsSectionIds.SUBSCRIPTION to SettingsSectionScrollTarget("subscription"),
    SettingsSectionIds.GESTURES to SettingsSectionScrollTarget("system_gestures"),
    SettingsSectionIds.NETWORK to SettingsSectionScrollTarget("system_network"),
    SettingsSectionIds.BACKUP to SettingsSectionScrollTarget("system_backup"),
    SettingsSectionIds.OFFLINE to SettingsSectionScrollTarget("system_offline"),
    SettingsSectionIds.OPEN_SOURCE to SettingsSectionScrollTarget("system_open_source")
)

internal fun resolveSettingsSectionScrollTarget(
    sectionId: String,
    itemKeys: List<String> = SETTINGS_LAZY_ITEM_KEYS
): Pair<Int, Int>? {
    val target = SETTINGS_SECTION_SCROLL_TARGETS[sectionId] ?: return null
    val index = itemKeys.indexOf(target.itemKey)
    if (index < 0) return null
    return index to target.offsetDp
}

sealed interface SettingsEasterEggAction {
    data object None : SettingsEasterEggAction
    data class OpenFumo(val statusCode: Int) : SettingsEasterEggAction
    data class JumpToSection(val sectionId: String) : SettingsEasterEggAction
}

data class SettingsSearchEasterEgg(
    val id: String,
    val title: String,
    val summary: String,
    val action: SettingsEasterEggAction = SettingsEasterEggAction.None,
    val actionLabel: String? = null
)

fun matchSettingsSearchEasterEggs(query: String): List<SettingsSearchEasterEgg> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return emptyList()
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val results = mutableListOf<SettingsSearchEasterEgg>()
    if (tokens.any { it == "418" } || trimmed.contains("418") || trimmed.contains("茶壶") || trimmed.contains("teapot")) {
        results += SettingsSearchEasterEgg(
            id = "egg_418",
            title = "HTTP 418 · 我是一只茶壶",
            summary = "喵岛是一只茶壶，拒绝泡咖啡，但可以给你倒杯茶 ( ´_ゝ`)旦",
            action = SettingsEasterEggAction.OpenFumo(418),
            actionLabel = "来杯茶"
        )
    }
    if (trimmed.contains("fumo") || trimmed.contains("早苗") || trimmed.contains("恋恋") ||
        trimmed.contains("sanae") || trimmed.contains("koishi")
    ) {
        results += SettingsSearchEasterEgg(
            id = "egg_fumo_about",
            title = "关于页里的神秘生物",
            summary = "听说在「更多 → 关于 喵岛」连点版本号 5 下会有神秘生物出现 ᗜˬᗜ"
        )
    }
    if (trimmed.contains("喵") || trimmed.contains("猫") || trimmed.contains("nya")) {
        results += SettingsSearchEasterEgg(
            id = "egg_meow",
            title = "喵岛本体",
            summary = "喵！( =ω= ) 别摸了，再摸就要掉毛了"
        )
    }
    if (trimmed.contains("碎饼")) {
        results += SettingsSearchEasterEgg(
            id = "egg_broken_cookie",
            title = "碎饼干防护提示",
            summary = "多饼干玩家记得打开「发送前确认饼干」，防串戏防碎饼从我做起 ( ´_ゝ`)",
            action = SettingsEasterEggAction.JumpToSection(SettingsSectionIds.COOKIES),
            actionLabel = "饼干管理"
        )
    }
    if (trimmed.contains("nmbxd") || trimmed.contains("网页版") || trimmed.contains("网页端") || trimmed.contains("futaba")) {
        results += SettingsSearchEasterEgg(
            id = "egg_web_classic",
            title = "穿越回 X 岛网页端",
            summary = "听说在板块页连点顶栏的「X岛 · nmbxd.com」5 下，可以解锁隐藏的网页端复古配色 ( ´_ゝ`)旦"
        )
    }
    return results
}
