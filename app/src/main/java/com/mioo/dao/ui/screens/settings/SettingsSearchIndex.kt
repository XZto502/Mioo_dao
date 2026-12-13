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
    "system_scroll_touch_guard",
    "system_update_channel",
    "system_network_header",
    "system_default_links",
    "system_third_party",
    "system_network",
    "system_network_diagnostics",
    "system_error_fumo",
    "system_data_saver",
    "system_backup",
    "system_offline",
    "system_offline_cache",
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

object SettingsOptionIds {
    const val THEME_MODE = "theme_mode"
    const val THEME_COLOR = "theme_color"
    const val GLASS_EFFECT = "glass_effect"
    const val HEADER_IMAGE = "header_image"

    const val CUSTOM_KAOMOJI = "custom_kaomoji"
    const val QUICK_INPUTS = "quick_inputs"
    const val FORUM_PREVIEW_LINES = "forum_preview_lines"
    const val FONT_SIZE = "font_size"
    const val LINE_HEIGHT = "line_height"
    const val CUSTOM_FONT = "custom_font"
    const val QUOTE_AUTO_DISPLAY = "quote_auto_display"
    const val DICE_BADGES = "dice_badges"
    const val INLINE_FREE_COPY = "inline_free_copy"

    const val COOKIES_MANAGE = "cookies_manage"
    const val AUTH_COOKIE = "auth_cookie"
    const val CONFIRM_COOKIE = "confirm_cookie"
    const val DRAFT_BOX = "draft_box"
    const val BLOCKS_MANAGE = "blocks_manage"

    const val FEED_FOLDERS = "feed_folders"
    const val SUBSCRIPTION_NOTIFY = "subscription_notify"
    const val NOTIFICATION_INTERVAL = "notification_interval"
    const val NOTIFICATION_SCOPE = "notification_scope"
    const val QUIET_HOURS = "quiet_hours"
    const val DESKTOP_WIDGET = "desktop_widget"

    const val SHARE_WATERMARK = "share_watermark"
    const val CREATOR_MODE = "creator_mode"
    const val CREATOR_SUB_OPTION = "creator_sub_option"
    const val PREDICTIVE_BACK = "predictive_back"
    const val SCROLL_TOUCH_GUARD = "scroll_touch_guard"
    const val UPDATE_CHANNEL = "update_channel"
    const val DEFAULT_LINKS = "default_links"
    const val THIRD_PARTY_SERVICES = "third_party_services"
    const val NETWORK_COMPATIBILITY = "network_compatibility"
    const val NETWORK_DIAGNOSTICS = "network_diagnostics"
    const val ERROR_FUMO = "error_fumo"
    const val DATA_SAVER = "data_saver"
    const val BACKUP_RESTORE = "backup_restore"
    const val OFFLINE_AUTO_UPDATE = "offline_auto_update"
    const val OFFLINE_CACHE_CLEAR = "offline_cache_clear"
    const val SMART_PRELOAD = "smart_preload"
    const val OPEN_SOURCE_CREDITS = "open_source_credits"
}

enum class SettingsOptionIconKey {
    DARK_MODE,
    PALETTE,
    BLUR,
    IMAGE,
    KAOMOJI,
    READING,
    FONT_SIZE,
    LINE_HEIGHT,
    FONT,
    QUOTE,
    DICE,
    COPY,
    COOKIE,
    DRAFT,
    BLOCK,
    FOLDER,
    NOTIFY,
    WIDGET,
    SHARE,
    GESTURE,
    UPDATE,
    LINK,
    NETWORK,
    DIAGNOSTICS,
    DATA_SAVER,
    BACKUP,
    OFFLINE,
    INFO
}

data class SettingsSearchOption(
    val id: String,
    val sectionId: String,
    val sectionTitle: String,
    val title: String,
    val summary: String,
    val aliases: List<String>,
    val iconKey: SettingsOptionIconKey,
    val scrollTarget: SettingsSectionScrollTarget
)

val SETTINGS_OPTIONS: List<SettingsSearchOption> = listOf(
    SettingsSearchOption(
        id = SettingsOptionIds.THEME_MODE,
        sectionId = SettingsSectionIds.APPEARANCE,
        sectionTitle = "外观与主题",
        title = "显示模式",
        summary = "切换跟随系统、浅色主题或深色主题",
        aliases = listOf("外观", "主题", "深色", "浅色", "暗黑", "夜间", "dark", "light", "theme"),
        iconKey = SettingsOptionIconKey.DARK_MODE,
        scrollTarget = SettingsSectionScrollTarget("appearance_group", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.THEME_COLOR,
        sectionId = SettingsSectionIds.APPEARANCE,
        sectionTitle = "外观与主题",
        title = "主题色选择",
        summary = "动态取色、经典紫色、青蓝色、樱花粉、森林绿与纯黑 AMOLED 等配色",
        aliases = listOf("主题色", "配色", "纯黑", "amoled", "早苗绿", "绿岛", "经典网页", "网页端", "网页版", "color", "theme"),
        iconKey = SettingsOptionIconKey.PALETTE,
        scrollTarget = SettingsSectionScrollTarget("appearance_group", offsetDp = 175)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.GLASS_EFFECT,
        sectionId = SettingsSectionIds.APPEARANCE,
        sectionTitle = "外观与主题",
        title = "毛玻璃特效",
        summary = "顶栏、底栏与卡片半透明模糊及背景流光开关",
        aliases = listOf("模糊", "毛玻璃", "流光", "半透明", "性能", "glass", "blur"),
        iconKey = SettingsOptionIconKey.BLUR,
        scrollTarget = SettingsSectionScrollTarget("appearance_group", offsetDp = 420)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.HEADER_IMAGE,
        sectionId = SettingsSectionIds.APPEARANCE,
        sectionTitle = "外观与主题",
        title = "自定义顶栏背景",
        summary = "为顶栏设置自定义图片背景与显示效果",
        aliases = listOf("头图", "顶栏", "顶栏背景", "背景", "图片", "header"),
        iconKey = SettingsOptionIconKey.IMAGE,
        scrollTarget = SettingsSectionScrollTarget("appearance_header_image", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.CUSTOM_KAOMOJI,
        sectionId = SettingsSectionIds.KAOMOJI,
        sectionTitle = "颜文字与创作",
        title = "自定义颜文字",
        summary = "管理发串和回复编辑器中使用的自定义颜文字",
        aliases = listOf("颜文字", "表情", "kaomoji"),
        iconKey = SettingsOptionIconKey.KAOMOJI,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.QUICK_INPUTS,
        sectionId = SettingsSectionIds.KAOMOJI,
        sectionTitle = "颜文字与创作",
        title = "创作快捷输入",
        summary = "管理或恢复编辑器底部的默认快捷输入项",
        aliases = listOf("快捷输入", "编辑器", "颜文字", "恢复默认", "kaomoji"),
        iconKey = SettingsOptionIconKey.KAOMOJI,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 56)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.FORUM_PREVIEW_LINES,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "板块列表预览行数",
        summary = "设置板块列表卡片正文最多显示的行数（5 / 8 / 10 / 15 行）",
        aliases = listOf("预览行数", "行数", "板块", "阅读", "排版"),
        iconKey = SettingsOptionIconKey.READING,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 128)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.FONT_SIZE,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "字体大小",
        summary = "滑动缩放调整串与回复的正文字号（80%–150%）",
        aliases = listOf("字号", "字体", "大小", "缩放", "阅读", "排版", "font"),
        iconKey = SettingsOptionIconKey.FONT_SIZE,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 220)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.LINE_HEIGHT,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "行间距",
        summary = "调整正文行与行之间的距离（80%–200%），与字号独立生效",
        aliases = listOf("行距", "行间距", "排版", "阅读"),
        iconKey = SettingsOptionIconKey.LINE_HEIGHT,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 420)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.CUSTOM_FONT,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "自定义字体",
        summary = "导入 ttf / otf / ttc 字体文件并设为全局字体",
        aliases = listOf("字体", "全局字体", "导入字体", "ttf", "otf", "font"),
        iconKey = SettingsOptionIconKey.FONT,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 640)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.QUOTE_AUTO_DISPLAY,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "引用自动显示",
        summary = "将回复中的 >>No.xxx 引用以预览卡片形式直接嵌入正文",
        aliases = listOf("引用", "自动显示", "预览卡片", "quote"),
        iconKey = SettingsOptionIconKey.QUOTE,
        scrollTarget = SettingsSectionScrollTarget("reading_main", offsetDp = 920)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.DICE_BADGES,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "骰点高亮（跑团/安科）",
        summary = "将串正文里的骰子出目显示为统一颜色的高亮胶囊",
        aliases = listOf("骰点", "跑团", "安科", "骰子", "dice"),
        iconKey = SettingsOptionIconKey.DICE,
        scrollTarget = SettingsSectionScrollTarget("reading_dice", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.INLINE_FREE_COPY,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "界面自由复制",
        summary = "长按卡片点击复制文本时直接在当前界面跨卡片拖选文字",
        aliases = listOf("自由复制", "复制", "选区", "copy"),
        iconKey = SettingsOptionIconKey.COPY,
        scrollTarget = SettingsSectionScrollTarget("reading_free_copy", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.COOKIES_MANAGE,
        sectionId = SettingsSectionIds.COOKIES,
        sectionTitle = "发言与饼干",
        title = "发言饼干管理 (User Hash)",
        summary = "扫码或从相册导入、切换、备注及删除发言饼干",
        aliases = listOf("饼干", "userhash", "扫码", "二维码", "备注", "发言", "cookie", "cookies"),
        iconKey = SettingsOptionIconKey.COOKIE,
        scrollTarget = SettingsSectionScrollTarget("cookies_manage", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.AUTH_COOKIE,
        sectionId = SettingsSectionIds.COOKIES,
        sectionTitle = "发言与饼干",
        title = "高级：鉴权饼干 (Auth)",
        summary = "指定用于鉴权请求的饼干账号",
        aliases = listOf("鉴权", "饼干", "auth", "cookie"),
        iconKey = SettingsOptionIconKey.COOKIE,
        scrollTarget = SettingsSectionScrollTarget("cookies_manage", offsetDp = 240)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.CONFIRM_COOKIE,
        sectionId = SettingsSectionIds.COOKIES,
        sectionTitle = "发言与饼干",
        title = "发送前确认饼干",
        summary = "发送回复或新串前弹出确认，防止多饼干串戏或碎饼",
        aliases = listOf("确认", "饼干", "碎饼", "发言", "cookie"),
        iconKey = SettingsOptionIconKey.COOKIE,
        scrollTarget = SettingsSectionScrollTarget("cookies_confirm", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.DRAFT_BOX,
        sectionId = SettingsSectionIds.COOKIES,
        sectionTitle = "发言与饼干",
        title = "草稿箱",
        summary = "控制发串与回复时是否自动保存及提供草稿功能",
        aliases = listOf("草稿", "草稿箱", "回复", "发串", "draft"),
        iconKey = SettingsOptionIconKey.DRAFT,
        scrollTarget = SettingsSectionScrollTarget("cookies_draft", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.BLOCKS_MANAGE,
        sectionId = SettingsSectionIds.BLOCKS,
        sectionTitle = "屏蔽管理",
        title = "屏蔽管理",
        summary = "管理已屏蔽的串、发言饼干 ID 与关键字过滤列表",
        aliases = listOf("屏蔽", "拉黑", "关键词", "关键字", "过滤", "隐藏", "黑名单", "block", "blocks"),
        iconKey = SettingsOptionIconKey.BLOCK,
        scrollTarget = SettingsSectionScrollTarget("blocks_manage", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.FEED_FOLDERS,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "订阅夹与订阅 ID",
        summary = "添加、编辑订阅 ID 并在多订阅夹间设置默认快存夹",
        aliases = listOf("订阅", "收藏夹", "订阅id", "订阅ID", "uuid", "默认", "收藏"),
        iconKey = SettingsOptionIconKey.FOLDER,
        scrollTarget = SettingsSectionScrollTarget("feed_folders", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.SUBSCRIPTION_NOTIFY,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "X岛订阅新回复通知",
        summary = "后台定期检查订阅与本地收藏串是否有新回复并发送系统通知",
        aliases = listOf("通知", "提醒", "轮询", "推送", "自启动", "追更", "后台", "subscription"),
        iconKey = SettingsOptionIconKey.NOTIFY,
        scrollTarget = SettingsSectionScrollTarget("subscription", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.NOTIFICATION_INTERVAL,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "基准检查间隔",
        summary = "设置订阅新回复后台检查频率（15–180 分钟，冷门串自动降频）",
        aliases = listOf("间隔", "频率", "后台", "通知", "轮询"),
        iconKey = SettingsOptionIconKey.NOTIFY,
        scrollTarget = SettingsSectionScrollTarget("subscription", offsetDp = 180)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.NOTIFICATION_SCOPE,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "通知范围",
        summary = "分别开关本地收藏与各个订阅夹的默认新回复提醒",
        aliases = listOf("通知范围", "收藏夹通知", "默认提醒", "本地收藏", "静音"),
        iconKey = SettingsOptionIconKey.NOTIFY,
        scrollTarget = SettingsSectionScrollTarget("subscription", offsetDp = 310)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.QUIET_HOURS,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "免打扰时段",
        summary = "开启并设定每日暂停后台检查通知的时间段",
        aliases = listOf("免打扰", "静音", "夜间", "时段", "通知"),
        iconKey = SettingsOptionIconKey.NOTIFY,
        scrollTarget = SettingsSectionScrollTarget("subscription", offsetDp = 460)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.DESKTOP_WIDGET,
        sectionId = SettingsSectionIds.SUBSCRIPTION,
        sectionTitle = "订阅与通知",
        title = "桌面小组件",
        summary = "预览、添加与配置桌面订阅更新小组件",
        aliases = listOf("小组件", "桌面", "桌面小组件", "widget"),
        iconKey = SettingsOptionIconKey.WIDGET,
        scrollTarget = SettingsSectionScrollTarget("subscription", offsetDp = 620)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.SHARE_WATERMARK,
        sectionId = SettingsSectionIds.READING,
        sectionTitle = "阅读与排版",
        title = "分享卡片显示喵岛水印",
        summary = "在生成的分享图片底部附加喵岛标识与原串二维码",
        aliases = listOf("分享", "水印", "二维码", "share"),
        iconKey = SettingsOptionIconKey.SHARE,
        scrollTarget = SettingsSectionScrollTarget("system_watermark", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.CREATOR_MODE,
        sectionId = SettingsSectionIds.KAOMOJI,
        sectionTitle = "颜文字与创作",
        title = "创作模式",
        summary = "收起底部常驻回复栏，改用右下角悬浮按钮发起回复",
        aliases = listOf("创作", "创作者", "创作模式", "回复栏", "悬浮按钮"),
        iconKey = SettingsOptionIconKey.KAOMOJI,
        scrollTarget = SettingsSectionScrollTarget("system_creator", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.CREATOR_SUB_OPTION,
        sectionId = SettingsSectionIds.KAOMOJI,
        sectionTitle = "颜文字与创作",
        title = "悬浮按钮点击方式 / 自动收起回复栏",
        summary = "选择全屏写作台或底部回复栏，或配置浏览时自动收起回复栏",
        aliases = listOf("悬浮按钮", "自动收起", "回复栏", "全屏写作", "创作模式"),
        iconKey = SettingsOptionIconKey.KAOMOJI,
        scrollTarget = SettingsSectionScrollTarget("system_creator", offsetDp = 88)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.PREDICTIVE_BACK,
        sectionId = SettingsSectionIds.GESTURES,
        sectionTitle = "手势与交互",
        title = "预测性返回",
        summary = "侧滑返回时跟手预览上一级页面动画",
        aliases = listOf("预测返回", "预测性返回", "手势", "侧滑", "返回", "gestures"),
        iconKey = SettingsOptionIconKey.GESTURE,
        scrollTarget = SettingsSectionScrollTarget("system_gestures", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.SCROLL_TOUCH_GUARD,
        sectionId = SettingsSectionIds.GESTURES,
        sectionTitle = "手势与交互",
        title = "滑动防误触",
        summary = "提高起滑判定阈值，减少点击或斜滑时的误滑动",
        aliases = listOf("防误触", "滑动", "手势", "误触", "gestures"),
        iconKey = SettingsOptionIconKey.GESTURE,
        scrollTarget = SettingsSectionScrollTarget("system_scroll_touch_guard", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.UPDATE_CHANNEL,
        sectionId = SettingsSectionIds.GESTURES,
        sectionTitle = "手势与交互",
        title = "更新通道",
        summary = "切换正式版或测试版（Beta）应用更新通道",
        aliases = listOf("更新通道", "正式版", "测试版", "beta", "更新"),
        iconKey = SettingsOptionIconKey.UPDATE,
        scrollTarget = SettingsSectionScrollTarget("system_update_channel", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.DEFAULT_LINKS,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "默认打开",
        summary = "在系统设置中允许喵岛直接打开 X 岛链接",
        aliases = listOf("默认打开", "链接", "域名", "关联", "link"),
        iconKey = SettingsOptionIconKey.LINK,
        scrollTarget = SettingsSectionScrollTarget("system_default_links", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.THIRD_PARTY_SERVICES,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "第三方服务",
        summary = "允许检查更新、外部搜索、以图搜源及网络兼容第三方 DNS",
        aliases = listOf("第三方", "dns", "以图搜源", "检查更新", "外部搜索"),
        iconKey = SettingsOptionIconKey.NETWORK,
        scrollTarget = SettingsSectionScrollTarget("system_third_party", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.NETWORK_COMPATIBILITY,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "网络兼容模式",
        summary = "加载超时或连接重置时使用加密解析改善 X 岛连接",
        aliases = listOf("卡", "连不上", "兼容", "网络", "超时", "dns", "network"),
        iconKey = SettingsOptionIconKey.NETWORK,
        scrollTarget = SettingsSectionScrollTarget("system_network", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.NETWORK_DIAGNOSTICS,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "X 岛通信诊断",
        summary = "检测 API、图床、网页域名连通性、阻塞环节与延迟",
        aliases = listOf("诊断", "通信", "延迟", "卡", "连不上", "报错", "network"),
        iconKey = SettingsOptionIconKey.DIAGNOSTICS,
        scrollTarget = SettingsSectionScrollTarget("system_network_diagnostics", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.ERROR_FUMO,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "断网与报错 Fumo 彩蛋",
        summary = "加载失败或断网时在报错卡片中展开对应 HTTP 状态的 Fumo 图片",
        aliases = listOf("fumo", "彩蛋", "报错", "断网"),
        iconKey = SettingsOptionIconKey.INFO,
        scrollTarget = SettingsSectionScrollTarget("system_error_fumo", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.DATA_SAVER,
        sectionId = SettingsSectionIds.NETWORK,
        sectionTitle = "网络与诊断",
        title = "省流量模式",
        summary = "串内与列表附图不自动加载，仅显示占位并支持点击单张加载",
        aliases = listOf("省流量", "流量", "图片", "不自动加载", "data"),
        iconKey = SettingsOptionIconKey.DATA_SAVER,
        scrollTarget = SettingsSectionScrollTarget("system_data_saver", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.BACKUP_RESTORE,
        sectionId = SettingsSectionIds.BACKUP,
        sectionTitle = "备份与恢复",
        title = "备份与恢复",
        summary = "自选设置、饼干与收藏内容导出为 JSON 文件或从备份恢复",
        aliases = listOf("备份", "恢复", "导入", "导出", "换机", "json", "迁移", "backup"),
        iconKey = SettingsOptionIconKey.BACKUP,
        scrollTarget = SettingsSectionScrollTarget("system_backup", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.OFFLINE_AUTO_UPDATE,
        sectionId = SettingsSectionIds.OFFLINE,
        sectionTitle = "离线与缓存",
        title = "离线串自动更新",
        summary = "后台定期更新已保存的离线串和图片，支持限制仅 Wi-Fi",
        aliases = listOf("离线", "自动更新", "wi-fi", "wifi", "offline"),
        iconKey = SettingsOptionIconKey.OFFLINE,
        scrollTarget = SettingsSectionScrollTarget("system_offline", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.OFFLINE_CACHE_CLEAR,
        sectionId = SettingsSectionIds.OFFLINE,
        sectionTitle = "离线与缓存",
        title = "本地与图片缓存清理 / 上限",
        summary = "查看并清理串缓存与图片缓存，调节图片磁盘缓存上限",
        aliases = listOf("缓存", "清理", "图片缓存", "上限", "空间", "cache"),
        iconKey = SettingsOptionIconKey.OFFLINE,
        scrollTarget = SettingsSectionScrollTarget("system_offline_cache", offsetDp = 0)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.SMART_PRELOAD,
        sectionId = SettingsSectionIds.OFFLINE,
        sectionTitle = "离线与缓存",
        title = "自动预加载网络模式",
        summary = "设置列表智能预加载网络条件（Wi-Fi / 所有网络 / 关闭）与串数量",
        aliases = listOf("预加载", "离线", "wi-fi", "wifi", "preload"),
        iconKey = SettingsOptionIconKey.OFFLINE,
        scrollTarget = SettingsSectionScrollTarget("system_offline_cache", offsetDp = 320)
    ),
    SettingsSearchOption(
        id = SettingsOptionIds.OPEN_SOURCE_CREDITS,
        sectionId = SettingsSectionIds.OPEN_SOURCE,
        sectionTitle = "开源致谢",
        title = "开源致谢",
        summary = "查看 HTTP Fumos 及核心开源库致谢与开源协议",
        aliases = listOf("开源", "致谢", "鸣谢", "协议", "fumo", "http", "license", "opensource"),
        iconKey = SettingsOptionIconKey.INFO,
        scrollTarget = SettingsSectionScrollTarget("system_open_source", offsetDp = 0)
    )
)

data class SettingsSearchMatch(
    val option: SettingsSearchOption,
    val matchedAlias: String? = null
)

fun matchSettingOptions(query: String): List<SettingsSearchMatch> {
    val needle = query.trim().lowercase()
    if (!isEffectiveSettingsQuery(needle)) return emptyList()
    val asciiOnly = needle.isAsciiOnly()
    val scored = mutableListOf<Triple<Int, Int, SettingsSearchMatch>>()

    SETTINGS_OPTIONS.forEachIndexed { index, option ->
        val titleLower = option.title.lowercase()
        val summaryLower = option.summary.lowercase()
        val sectionLower = option.sectionTitle.lowercase()

        if (asciiOnly) {
            val idMatch = option.id.lowercase().startsWith(needle)
            val titleWordMatch = titleLower.split(Regex("[\\s/()（）·]+"))
                .any { it.isAsciiOnly() && it.startsWith(needle) }
            val titleContainsAscii = titleLower.contains(needle)
            val aliasStart = option.aliases.firstOrNull { alias ->
                alias.isAsciiOnly() && alias.lowercase().startsWith(needle)
            }
            val summaryWordMatch = summaryLower.split(Regex("[\\s/()（）·]+"))
                .any { it.isAsciiOnly() && it.startsWith(needle) }

            val rank = when {
                titleWordMatch || titleContainsAscii -> 0
                idMatch || aliasStart != null -> 2
                summaryWordMatch -> 3
                else -> -1
            }
            if (rank >= 0) {
                val hint = if (!titleContainsAscii && !summaryLower.contains(needle)) aliasStart else null
                scored += Triple(rank, index, SettingsSearchMatch(option, hint))
            }
        } else {
            val titleExactOrStart = titleLower == needle || titleLower.startsWith(needle)
            val titleContains = titleLower.contains(needle)
            val aliasExactOrStart = option.aliases.firstOrNull { alias ->
                val a = alias.lowercase()
                a == needle || a.startsWith(needle)
            }
            val summaryContains = summaryLower.contains(needle)
            val aliasContains = option.aliases.firstOrNull { alias ->
                alias.lowercase().contains(needle)
            }
            val sectionContains = sectionLower.contains(needle)

            val rank = when {
                titleExactOrStart -> 0
                titleContains -> 1
                aliasExactOrStart != null -> 2
                summaryContains -> 3
                aliasContains != null -> 4
                sectionContains -> 5
                else -> -1
            }
            if (rank >= 0) {
                val bestAlias = aliasExactOrStart ?: aliasContains
                val hint = if (!titleContains && !summaryContains) bestAlias else null
                scored += Triple(rank, index, SettingsSearchMatch(option, hint))
            }
        }
    }

    return scored
        .sortedWith(compareBy<Triple<Int, Int, SettingsSearchMatch>> { it.first }.thenBy { it.second })
        .map { it.third }
}

internal fun resolveSettingsOptionScrollTarget(
    optionId: String,
    itemKeys: List<String> = SETTINGS_LAZY_ITEM_KEYS
): Pair<Int, Int>? {
    val option = SETTINGS_OPTIONS.firstOrNull { it.id == optionId } ?: return null
    val index = itemKeys.indexOf(option.scrollTarget.itemKey)
    if (index < 0) return null
    return index to option.scrollTarget.offsetDp
}

internal fun defaultOptionIdForSection(sectionId: String): String? = when (sectionId) {
    SettingsSectionIds.APPEARANCE -> SettingsOptionIds.THEME_MODE
    SettingsSectionIds.KAOMOJI -> SettingsOptionIds.CUSTOM_KAOMOJI
    SettingsSectionIds.READING -> SettingsOptionIds.FONT_SIZE
    SettingsSectionIds.COOKIES -> SettingsOptionIds.COOKIES_MANAGE
    SettingsSectionIds.BLOCKS -> SettingsOptionIds.BLOCKS_MANAGE
    SettingsSectionIds.SUBSCRIPTION -> SettingsOptionIds.SUBSCRIPTION_NOTIFY
    SettingsSectionIds.GESTURES -> SettingsOptionIds.PREDICTIVE_BACK
    SettingsSectionIds.NETWORK -> SettingsOptionIds.NETWORK_COMPATIBILITY
    SettingsSectionIds.BACKUP -> SettingsOptionIds.BACKUP_RESTORE
    SettingsSectionIds.OFFLINE -> SettingsOptionIds.OFFLINE_AUTO_UPDATE
    SettingsSectionIds.OPEN_SOURCE -> SettingsOptionIds.OPEN_SOURCE_CREDITS
    else -> null
}
