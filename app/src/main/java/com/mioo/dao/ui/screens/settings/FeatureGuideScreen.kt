package com.mioo.dao.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.LocalThirdPartyServicesAllowed
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.components.FumoEasterEggDialog
import com.mioo.dao.ui.components.FumoHttpCatalog
import com.mioo.dao.ui.designsystem.DaoLargeTopBar
import com.mioo.dao.ui.designsystem.DaoMiuixSearchTopBar
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.rememberPressScale
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider

sealed interface GuideAction {
    data object None : GuideAction
    data class OpenSettings(val sectionId: String) : GuideAction
    data object OpenNetworkDiagnostics : GuideAction
    data object OpenDrafts : GuideAction
    data object OpenSearch : GuideAction
    data class OpenFumoEasterEgg(val statusCode: Int) : GuideAction
}

data class GuideItem(
    val id: String,
    val title: String,
    val summary: String,
    val triggerBadge: String,
    val keywords: List<String> = emptyList(),
    val action: GuideAction = GuideAction.None,
    val actionLabel: String? = null
)

data class GuideSection(
    val id: String,
    val title: String,
    val items: List<GuideItem>
)

object FeatureGuideCatalog {
    val sections: List<GuideSection> = listOf(
        GuideSection(
            id = "reading",
            title = "看串",
            items = listOf(
                GuideItem(
                    id = "read_quote_copy",
                    title = "引用和复制串号",
                    summary = "点楼层上的 No.xxx 引用，长按直接复制串号",
                    triggerBadge = "点击",
                    keywords = listOf("引用", "复制", "串号", "长按", "楼层"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "read_block_card",
                    title = "屏蔽串或饼干",
                    summary = "长按串或回复卡片，可以屏蔽这个串、饼干或关键词",
                    triggerBadge = "长按",
                    keywords = listOf("屏蔽", "拉黑", "过滤", "饼干", "关键词"),
                    action = GuideAction.OpenSettings("blocks"),
                    actionLabel = "屏蔽规则"
                ),
                GuideItem(
                    id = "read_timeline_filter",
                    title = "时间线板块筛选",
                    summary = "在时间线顶栏点漏斗，或长按时间线里的串卡片，可以只看或隐藏指定板块",
                    triggerBadge = "点击",
                    keywords = listOf("时间线", "板块", "筛选", "过滤", "仅显示", "不显示", "隐藏"),
                    action = GuideAction.OpenSettings("blocks"),
                    actionLabel = "筛选设置"
                ),
                GuideItem(
                    id = "read_page_jump",
                    title = "跳页",
                    summary = "点页码气泡可以直接跳到指定页",
                    triggerBadge = "点击",
                    keywords = listOf("跳页", "页码", "翻页", "长串"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "read_po_and_search",
                    title = "只看 PO 和串内搜索",
                    summary = "串详情顶栏可以切换只看 PO，或者搜当前串里的回复",
                    triggerBadge = "点击",
                    keywords = listOf("po", "只看楼主", "串内搜索", "查找"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "read_multi_share",
                    title = "多楼层长图分享",
                    summary = "在分享菜单里多选楼层，拼成一张图保存或发给别人",
                    triggerBadge = "点击",
                    keywords = listOf("分享", "截图", "长图", "多选", "楼层"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "read_novel_mode",
                    title = "小说阅读模式与音量键翻页",
                    summary = "支持 5 种护眼纸张配色、字号行距与首行缩进调节，以及音量键上下翻页",
                    triggerBadge = "⋮ → 阅读模式",
                    keywords = listOf("阅读模式", "小说", "电子书", "翻页", "音量键", "护眼", "纸张", "排版", "缩进"),
                    action = GuideAction.None
                )
            )
        ),
        GuideSection(
            id = "posting",
            title = "发串与回复",
            items = listOf(
                GuideItem(
                    id = "post_creator_mode",
                    title = "大编辑框",
                    summary = "点回复框右上角的箭头，可以展开全屏编辑器",
                    triggerBadge = "点击",
                    keywords = listOf("创作者", "全屏", "编辑器", "长文", "发串"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "post_kaomoji_reorder",
                    title = "颜文字排序",
                    summary = "打开颜文字面板后，长按拖动就能改排列顺序",
                    triggerBadge = "长按",
                    keywords = listOf("颜文字", "排序", "拖动", "自定义"),
                    action = GuideAction.OpenSettings("kaomoji"),
                    actionLabel = "颜文字"
                ),
                GuideItem(
                    id = "post_quick_input",
                    title = "编辑快捷输入",
                    summary = "长按快捷输入条里的词条，可以修改或删掉",
                    triggerBadge = "长按",
                    keywords = listOf("快捷输入", "短语", "编辑", "模板"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "post_auto_drafts",
                    title = "自动存草稿",
                    summary = "没发完直接退出也会存下来，草稿箱支持留多份",
                    triggerBadge = "自动",
                    keywords = listOf("草稿", "自动保存", "恢复", "草稿箱"),
                    action = GuideAction.OpenDrafts,
                    actionLabel = "草稿箱"
                ),
                GuideItem(
                    id = "post_cookie_confirm",
                    title = "发送前确认饼干",
                    summary = "多饼干时可以在设置里打开，发之前弹窗核对一次",
                    triggerBadge = "设置",
                    keywords = listOf("饼干", "确认", "切换", "隐私", "cookie"),
                    action = GuideAction.OpenSettings("cookies"),
                    actionLabel = "饼干管理"
                ),
                GuideItem(
                    id = "post_doodle_dice_spoiler",
                    title = "涂鸦、掷骰和剧透",
                    summary = "工具栏里有手绘涂鸦板，也能直接插入掷骰和剧透标签",
                    triggerBadge = "点击",
                    keywords = listOf("涂鸦", "画板", "掷骰", "roll", "剧透", "隐白"),
                    action = GuideAction.None
                )
            )
        ),
        GuideSection(
            id = "collections",
            title = "收藏与历史",
            items = listOf(
                GuideItem(
                    id = "collect_cloud_offline",
                    title = "云端收藏和离线缓存",
                    summary = "订阅和本地离线串分开存放，离线后断网也能看",
                    triggerBadge = "设置",
                    keywords = listOf("收藏", "云端", "离线", "缓存", "同步"),
                    action = GuideAction.OpenSettings("offline"),
                    actionLabel = "离线缓存"
                ),
                GuideItem(
                    id = "collect_subscription_dnd",
                    title = "订阅新回复通知",
                    summary = "后台定时检查云端和本地收藏的新回复，可设免打扰时段",
                    triggerBadge = "设置",
                    keywords = listOf("订阅", "提醒", "通知", "免打扰", "追串"),
                    action = GuideAction.OpenSettings("subscription"),
                    actionLabel = "提醒设置"
                ),
                GuideItem(
                    id = "collect_swipe_delete",
                    title = "左右滑切分类、长按删除",
                    summary = "在收藏和历史页左右滑切换分组，长按单条记录可移除",
                    triggerBadge = "横滑",
                    keywords = listOf("收藏", "历史", "横滑", "长按", "删除"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "collect_clipboard_search",
                    title = "剪贴板串号识别",
                    summary = "复制串号或链接后打开搜索页，可以直接跳转过去",
                    triggerBadge = "点击",
                    keywords = listOf("剪贴板", "串号", "直达", "搜索", "链接"),
                    action = GuideAction.OpenSearch,
                    actionLabel = "去搜索"
                )
            )
        ),
        GuideSection(
            id = "images",
            title = "看图",
            items = listOf(
                GuideItem(
                    id = "image_cross_page",
                    title = "跨楼层左右翻图",
                    summary = "点开大图后左右滑，可以一直翻到后面楼层和下一页的图",
                    triggerBadge = "横滑",
                    keywords = listOf("大图", "看图", "跨页", "跨楼层", "连翻"),
                    action = GuideAction.None
                ),
                GuideItem(
                    id = "image_zoom_long",
                    title = "双击缩放和长图",
                    summary = "双击放大或还原，长图默认按屏幕宽度展开",
                    triggerBadge = "点击",
                    keywords = listOf("双击", "缩放", "长图", "铺满", "手势"),
                    action = GuideAction.None
                )
            )
        ),
        GuideSection(
            id = "personalization",
            title = "外观与设置",
            items = listOf(
                GuideItem(
                    id = "pref_predictive_back",
                    title = "手势返回、预测返回和防误触",
                    summary = "支持页面内横滑返回及方向选择，也可开启预测返回和防误触",
                    triggerBadge = "设置",
                    keywords = listOf("手势返回", "滑动返回", "方向", "左滑", "右滑", "预测返回", "返回", "防误触", "手势"),
                    action = GuideAction.OpenSettings("gestures"),
                    actionLabel = "手势设置"
                ),
                GuideItem(
                    id = "pref_appearance",
                    title = "主题、字号和头图",
                    summary = "可以切深色或纯黑主题、调正文字号和自选板块头图",
                    triggerBadge = "设置",
                    keywords = listOf("主题", "深色", "amoled", "字号", "头图", "毛玻璃"),
                    action = GuideAction.OpenSettings("appearance"),
                    actionLabel = "外观设置"
                ),
                GuideItem(
                    id = "pref_backup",
                    title = "备份和恢复",
                    summary = "把饼干、屏蔽规则和设置导出成文件，换手机时直接导回",
                    triggerBadge = "设置",
                    keywords = listOf("备份", "恢复", "导出", "导入", "迁移"),
                    action = GuideAction.OpenSettings("backup"),
                    actionLabel = "备份恢复"
                ),
                GuideItem(
                    id = "pref_network_diagnostics",
                    title = "网络诊断和兼容模式",
                    summary = "打不开或加载慢的时候，用网络诊断测一下或者开兼容模式",
                    triggerBadge = "设置",
                    keywords = listOf("网络", "诊断", "排障", "兼容模式", "连接"),
                    action = GuideAction.OpenNetworkDiagnostics,
                    actionLabel = "网络诊断"
                )
            )
        )
    )

    fun filterGuideSections(
        query: String,
        sections: List<GuideSection> = this.sections
    ): List<GuideSection> = com.mioo.dao.ui.screens.settings.filterGuideSections(query, sections)
}

fun filterGuideSections(
    query: String,
    sections: List<GuideSection> = FeatureGuideCatalog.sections
): List<GuideSection> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return sections
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return sections
    return sections.mapNotNull { section ->
        val matchedItems = section.items.filter { item ->
            tokens.all { token ->
                section.title.contains(token, ignoreCase = true) ||
                    item.title.contains(token, ignoreCase = true) ||
                    item.summary.contains(token, ignoreCase = true) ||
                    item.triggerBadge.contains(token, ignoreCase = true) ||
                    item.keywords.any { it.contains(token, ignoreCase = true) }
            }
        }
        if (matchedItems.isEmpty()) null else section.copy(items = matchedItems)
    }
}

fun matchGuideEasterEggs(query: String): List<GuideItem> {
    val trimmed = query.trim().lowercase()
    if (trimmed.isEmpty()) return emptyList()
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val results = mutableListOf<GuideItem>()
    if (tokens.any { it == "418" } || trimmed.contains("418") || trimmed.contains("茶壶") || trimmed.contains("teapot")) {
        results += GuideItem(
            id = "egg_418",
            title = "HTTP 418 · 我是一只茶壶",
            summary = FumoHttpCatalog.HTTP_418_GAG_LABEL,
            triggerBadge = "彩蛋",
            action = GuideAction.OpenFumoEasterEgg(418),
            actionLabel = "来杯茶"
        )
    }
    if (trimmed.contains("fumo") || trimmed.contains("早苗") || trimmed.contains("恋恋") ||
        trimmed.contains("sanae") || trimmed.contains("koishi")
    ) {
        results += GuideItem(
            id = "egg_fumo_about",
            title = "关于页里的神秘生物",
            summary = "听说在「更多 → 关于 喵岛」连点版本号 5 下会有神秘生物出现 ᗜˬᗜ",
            triggerBadge = "彩蛋"
        )
    }
    if (trimmed.contains("喵") || trimmed.contains("猫") || trimmed.contains("nya")) {
        results += GuideItem(
            id = "egg_meow",
            title = "喵岛本体",
            summary = "喵！( =ω= ) 别摸了，再摸就要掉毛了",
            triggerBadge = "彩蛋"
        )
    }
    if (trimmed.contains("碎饼") || trimmed.contains("饼干")) {
        results += GuideItem(
            id = "egg_broken_cookie",
            title = "碎饼干防护提示",
            summary = "多饼干玩家记得打开「发送前确认饼干」，防串戏防碎饼从我做起 ( ´_ゝ`)",
            triggerBadge = "彩蛋",
            action = GuideAction.OpenSettings("cookies"),
            actionLabel = "饼干管理"
        )
    }
    if (trimmed.contains("nmbxd") || trimmed.contains("网页版") || trimmed.contains("网页端") || trimmed.contains("futaba")) {
        results += GuideItem(
            id = "egg_web_classic",
            title = "穿越回 X 岛网页端",
            summary = "听说在板块页连点顶栏的「X岛 · nmbxd.com」5 下，可以解锁隐藏的网页端复古配色 ( ´_ゝ`)旦",
            triggerBadge = "彩蛋"
        )
    }
    return results
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureGuideScreen(
    onBackClick: () -> Unit,
    onNavigateToSettingsSection: (String?) -> Unit,
    onNavigateToNetworkDiagnostics: () -> Unit,
    onNavigateToDrafts: () -> Unit,
    onNavigateToSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = isReducedMotionEnabled()
    val allowThirdParty = LocalThirdPartyServicesAllowed.current
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) MiuixScrollBehavior() else null
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var fumoDialogCode by remember { mutableStateOf<Int?>(null) }
    val showSearch = searching || query.isNotEmpty()
    val searchFocus = remember { FocusRequester() }
    var searchFocusPending by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun closeSearch() {
        searchFocusPending = false
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        query = ""
        searching = false
    }

    val filteredSections = remember(query) {
        filterGuideSections(query)
    }
    val easterEggs = remember(query) {
        matchGuideEasterEggs(query)
    }

    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = showSearch && fumoDialogCode == null)
    BackHandler(enabled = showSearch && fumoDialogCode == null) {
        closeSearch()
    }

    val dispatchAction: (GuideAction) -> Unit = { action ->
        when (action) {
            GuideAction.None -> Unit
            is GuideAction.OpenSettings -> onNavigateToSettingsSection(action.sectionId)
            GuideAction.OpenNetworkDiagnostics -> onNavigateToNetworkDiagnostics()
            GuideAction.OpenDrafts -> onNavigateToDrafts()
            GuideAction.OpenSearch -> onNavigateToSearch()
            is GuideAction.OpenFumoEasterEgg -> fumoDialogCode = action.statusCode
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = secondaryPageBackground(),
        contentColor = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (isMiuix) {
                AnimatedContent(
                    targetState = showSearch,
                    transitionSpec = {
                        fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                            fadeOut(tween(if (reducedMotion) 0 else 130))
                    },
                    label = "miuixFeatureGuideTopBar"
                ) { active ->
                    if (active) {
                        DaoMiuixSearchTopBar(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "搜索功能、手势或关键词",
                            onCancel = { closeSearch() },
                            focusRequester = searchFocus,
                            onInputPositioned = {
                                if (searchFocusPending) {
                                    searchFocusPending = false
                                    searchFocus.requestFocus()
                                }
                            },
                            onSearch = {
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                            },
                            onClear = { query = "" }
                        )
                    } else {
                        DaoLargeTopBar(
                            title = "功能指南",
                            scrollBehavior = miuixScrollBehavior,
                            onBackClick = onBackClick,
                            actions = {
                                MiuixIconButton(onClick = {
                                    searchFocusPending = true
                                    searching = true
                                }) {
                                    Icon(
                                        imageVector = HyperIcons.Search,
                                        contentDescription = "搜索功能指南",
                                        modifier = Modifier.size(21.dp),
                                        tint = MiuixTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        )
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        AnimatedContent(
                            targetState = showSearch,
                            transitionSpec = {
                                fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith
                                    fadeOut(tween(if (reducedMotion) 0 else 130))
                            },
                            label = "featureGuideSearch"
                        ) { active ->
                            if (active) {
                                TextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocus)
                                        .onGloballyPositioned {
                                            if (searchFocusPending) {
                                                searchFocusPending = false
                                                searchFocus.requestFocus()
                                            }
                                        },
                                    singleLine = true,
                                    placeholder = { Text("搜索功能、手势或关键词") },
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    )
                                )
                            } else {
                                Text(
                                    text = "功能指南",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (showSearch) closeSearch() else onBackClick()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            if (showSearch) {
                                closeSearch()
                            } else {
                                searchFocusPending = true
                                searching = true
                            }
                        }) {
                            Crossfade(
                                targetState = showSearch,
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "guideSearchIcon"
                            ) { active ->
                                Icon(
                                    imageVector = if (active) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = if (active) "关闭搜索" else "搜索功能指南"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DaoTheme.colors.glassTopBar
                    )
                )
            }
        }
    ) { paddingValues ->
        AnimatedContent(
            targetState = filteredSections.isEmpty() && easterEggs.isEmpty(),
            transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
            label = "guideSearchState"
        ) { isEmpty ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .then(
                        if (miuixScrollBehavior != null && !showSearch) {
                            Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEmpty) {
                    item(key = "empty") {
                        GuideCardContainer(
                            isMiuix = isMiuix,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "未找到匹配的功能说明",
                                    style = readingTextStyle(14.5f, 20f, FontWeight.SemiBold),
                                    color = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "试试搜索「长按」「横滑」「草稿」或「免打扰」",
                                    style = settingsDescriptionStyle(),
                                    color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(if (isMiuix) MiuixCardShapes.radius12 else RoundedCornerShape(12.dp))
                                        .background(
                                            if (isMiuix) MiuixTheme.colorScheme.tertiaryContainer
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { query = "" }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "清空关键词",
                                        style = readingTextStyle(12.5f, 18f, FontWeight.Medium),
                                        color = if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredSections, key = { it.id }) { section ->
                        GuideSectionCard(
                            section = section,
                            isMiuix = isMiuix,
                            onAction = dispatchAction
                        )
                    }
                    if (easterEggs.isNotEmpty()) {
                        item(key = "easter_eggs") {
                            GuideSectionCard(
                                section = GuideSection(
                                    id = "easter_eggs",
                                    title = "暗语彩蛋",
                                    items = easterEggs
                                ),
                                isMiuix = isMiuix,
                                onAction = dispatchAction
                            )
                        }
                    }
                }
            }
        }
    }
    fumoDialogCode?.let { code ->
        FumoEasterEggDialog(
            allowThirdParty = allowThirdParty,
            initialCode = code,
            onDismiss = { fumoDialogCode = null }
        )
    }
}

@Composable
private fun GuideCardContainer(
    isMiuix: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (isMiuix) {
        Surface(
            modifier = modifier,
            shape = MiuixCardShapes.radius16,
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    } else {
        SettingsGroupCard(modifier = modifier, content = content)
    }
}

@Composable
private fun GuideDivider(
    isMiuix: Boolean,
    materialAlpha: Float
) {
    if (isMiuix) {
        MiuixHorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = MiuixTheme.colorScheme.dividerLine
        )
    } else {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = materialAlpha)
        )
    }
}

@Composable
private fun GuideSectionCard(
    section: GuideSection,
    isMiuix: Boolean,
    onAction: (GuideAction) -> Unit
) {
    GuideCardContainer(
        isMiuix = isMiuix,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsHeaderIcon(
                    imageVector = sectionIconFor(section.id, isMiuix),
                    contentDescription = section.title
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = section.title,
                    style = readingTextStyle(15f, 21f, FontWeight.SemiBold),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            GuideDivider(isMiuix = isMiuix, materialAlpha = 0.22f)

            section.items.forEachIndexed { index, item ->
                GuideItemRow(
                    item = item,
                    isMiuix = isMiuix,
                    onClick = if (item.action != GuideAction.None) {
                        { onAction(item.action) }
                    } else {
                        null
                    }
                )
                if (index < section.items.lastIndex) {
                    GuideDivider(isMiuix = isMiuix, materialAlpha = 0.18f)
                }
            }
        }
    }
}

@Composable
private fun GuideItemRow(
    item: GuideItem,
    isMiuix: Boolean,
    onClick: (() -> Unit)?
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, MiooMotion.ScaleCardPress, enabled = onClick != null)
    val rowModifier = Modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .graphicsPressScale(pressScale)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick
                    )
            } else {
                Modifier
            }
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = readingTextStyle(14.5f, 20f, FontWeight.Medium),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TriggerBadgePill(text = item.triggerBadge, isMiuix = isMiuix)
            }
            Text(
                text = item.summary,
                style = settingsDescriptionStyle(),
                color = if (isMiuix) {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f)
                }
            )
        }

        if (onClick != null) {
            Spacer(modifier = Modifier.width(10.dp))
            val accentColor = if (isMiuix) {
                MiuixTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.primary
            }
            Row(
                modifier = Modifier
                    .clip(if (isMiuix) MiuixCardShapes.radius12 else RoundedCornerShape(12.dp))
                    .background(
                        if (isMiuix) MiuixTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                    )
                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.actionLabel ?: "前往",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accentColor
                )
            }
        }
    }
}

@Composable
private fun TriggerBadgePill(
    text: String,
    isMiuix: Boolean
) {
    Box(
        modifier = Modifier
            .clip(if (isMiuix) MiuixCardShapes.radius12 else RoundedCornerShape(12.dp))
            .background(
                if (isMiuix) MiuixTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (isMiuix) {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun sectionIconFor(sectionId: String, isMiuix: Boolean): ImageVector = if (isMiuix) {
    when (sectionId) {
        "reading" -> HyperIcons.ForumOutline
        "posting" -> HyperIcons.ComposePen
        "collections" -> HyperIcons.BookmarkOutline
        "images" -> HyperIcons.Photo
        "easter_eggs" -> HyperIcons.GuideSpark
        else -> HyperIcons.SystemTune
    }
} else {
    when (sectionId) {
        "reading" -> Icons.Outlined.Forum
        "posting" -> Icons.Outlined.Create
        "collections" -> Icons.Outlined.BookmarkBorder
        "images" -> Icons.Outlined.PhotoLibrary
        "easter_eggs" -> Icons.Outlined.TipsAndUpdates
        else -> Icons.Outlined.Tune
    }
}
