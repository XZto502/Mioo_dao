package com.mioo.dao.ui.screens.settings

import com.mioo.dao.LocalThirdPartyServicesAllowed

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.ui.components.FumoEasterEggDialog
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.utils.UpdatePromptController
import kotlinx.coroutines.delay

internal enum class AuthorEasterEggStage {
    DEFAULT,
    KOISHI_VANISHING,
    KOISHI_REVEALED,
    SANAE_QUOTE
}

internal fun nextAuthorEasterEggStage(current: AuthorEasterEggStage): AuthorEasterEggStage = when (current) {
    AuthorEasterEggStage.DEFAULT -> AuthorEasterEggStage.KOISHI_VANISHING
    AuthorEasterEggStage.KOISHI_VANISHING -> AuthorEasterEggStage.KOISHI_VANISHING
    AuthorEasterEggStage.KOISHI_REVEALED -> AuthorEasterEggStage.SANAE_QUOTE
    AuthorEasterEggStage.SANAE_QUOTE -> AuthorEasterEggStage.DEFAULT
}

internal fun authorEasterEggDisplayText(stage: AuthorEasterEggStage): String = when (stage) {
    AuthorEasterEggStage.DEFAULT,
    AuthorEasterEggStage.KOISHI_VANISHING -> "Sanae-Koishi"
    AuthorEasterEggStage.KOISHI_REVEALED -> "刚才好像有谁路过… ᗜˬᗜ"
    AuthorEasterEggStage.SANAE_QUOTE -> "刷岛不要被常识束缚哦！"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MoreScreen(
    viewModel: SettingsViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToDrafts: () -> Unit = {},
    onNavigateToSearch: () -> Unit = {},
    onNavigateToGuide: () -> Unit = {},
    onOpenOpenSourceCredits: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val allowThirdParty = LocalThirdPartyServicesAllowed.current
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapMs by remember { mutableLongStateOf(0L) }
    var showFumoDialog by remember { mutableStateOf(false) }
    var authorStage by remember { mutableStateOf(AuthorEasterEggStage.DEFAULT) }
    var authorTapCount by remember { mutableIntStateOf(0) }
    var lastAuthorTapMs by remember { mutableLongStateOf(0L) }
    val reducedMotion = isReducedMotionEnabled()

    LaunchedEffect(authorStage) {
        if (authorStage == AuthorEasterEggStage.KOISHI_VANISHING) {
            delay(1200L)
            authorStage = AuthorEasterEggStage.KOISHI_REVEALED
        }
    }

    val authorAlpha by animateFloatAsState(
        targetValue = if (authorStage == AuthorEasterEggStage.KOISHI_VANISHING) 0f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 260),
        label = "authorEasterEggAlpha"
    )
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pageBg = secondaryPageBackground()
    val cardColor = secondaryCardBackground()
    val cardBorder = expressiveCardBorder(isDark)
    val primaryColor = MaterialTheme.colorScheme.primary

    Scaffold(
        modifier = modifier.fillMaxSize().background(pageBg),
        containerColor = pageBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "更多",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.125f
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBg)
            )
        }
    ) { padding ->
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ExpressiveGroupedRowCard(
                        icon = Icons.Default.Search,
                        title = "搜索",
                        subtitle = "串号直达、本地检索与全站搜索",
                        shape = expressiveGroupItemShape(0, 4),
                        isDark = isDark,
                        border = cardBorder,
                        onClick = onNavigateToSearch
                    )
                    ExpressiveGroupedRowCard(
                        icon = Icons.Default.Settings,
                        title = "应用设置",
                        subtitle = "饼干管理、主题外观、阅读排版与通知",
                        shape = expressiveGroupItemShape(1, 4),
                        isDark = isDark,
                        border = cardBorder,
                        onClick = onNavigateToSettings
                    )
                    ExpressiveGroupedRowCard(
                        icon = Icons.Default.Description,
                        title = "草稿箱",
                        subtitle = "未发完的回复与新串",
                        shape = expressiveGroupItemShape(2, 4),
                        isDark = isDark,
                        border = cardBorder,
                        onClick = onNavigateToDrafts
                    )
                    ExpressiveGroupedRowCard(
                        icon = Icons.Outlined.TipsAndUpdates,
                        title = "功能指南",
                        subtitle = "常用操作、隐藏手势和设置入口",
                        shape = expressiveGroupItemShape(3, 4),
                        isDark = isDark,
                        border = cardBorder,
                        onClick = onNavigateToGuide
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = expressiveGroupItemShape(0, 2),
                        color = cardColor,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        border = cardBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(
                                        color = primaryColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = primaryColor
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "关于 喵岛",
                                    style = readingTextStyle(16f, 22f, FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "为 X 岛设计的 Material Design 3 第三方客户端",
                                    style = readingTextStyle(13f, 18f),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = expressiveGroupItemShape(1, 2),
                        color = cardColor,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            MoreInfoRow("作者") {
                                MoreValue(
                                    text = authorEasterEggDisplayText(authorStage),
                                    modifier = Modifier
                                        .graphicsLayer { alpha = authorAlpha }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            if (authorStage == AuthorEasterEggStage.KOISHI_VANISHING) return@clickable
                                            val now = System.currentTimeMillis()
                                            val nextCount = if (now - lastAuthorTapMs > 1500L) 1 else authorTapCount + 1
                                            lastAuthorTapMs = now
                                            if (nextCount >= 3) {
                                                authorTapCount = 0
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                authorStage = nextAuthorEasterEggStage(authorStage)
                                            } else {
                                                authorTapCount = nextCount
                                            }
                                        }
                                        .padding(vertical = 6.dp)
                                )
                            }
                            MoreInfoRow("版本") {
                                MoreValue(
                                    text = "v${com.mioo.dao.BuildConfig.VERSION_NAME}",
                                    modifier = Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        val nextCount = if (now - lastVersionTapMs > 1500L) 1 else versionTapCount + 1
                                        lastVersionTapMs = now
                                        if (nextCount >= 5) {
                                            versionTapCount = 0
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showFumoDialog = true
                                        } else {
                                            versionTapCount = nextCount
                                        }
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                if (allowThirdParty) Surface(
                                    onClick = {
                                        isCheckingUpdate = true
                                        viewModel.checkUpdate { response ->
                                            isCheckingUpdate = false
                                            when (response) {
                                                is XdResponse.Success -> {
                                                    val release = response.data
                                                    val currentVersion = com.mioo.dao.BuildConfig.VERSION_NAME
                                                    val isNewer = com.mioo.dao.utils.isNewerVersion(currentVersion, release.tagName)
                                                    if (isNewer) {
                                                        val shown = UpdatePromptController.offerManual(release)
                                                        if (!shown) {
                                                            android.widget.Toast.makeText(context, "更新已在下载", android.widget.Toast.LENGTH_SHORT).show()
                                                        }
                                                    } else {
                                                        android.widget.Toast.makeText(
                                                            context,
                                                            "当前版本已是最新；若高于最新正式版，将在下个更高版本正式版发布时接收覆盖更新",
                                                            android.widget.Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                                is XdResponse.Error -> {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "检查更新失败: ${response.message}",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isCheckingUpdate,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        if (isCheckingUpdate) "正在检查…" else "检查更新",
                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = readingTextStyle(11.5f, 16f, FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            MoreInfoRow("开源协议") { MoreValue("GPL v3") }
                            MoreInfoRow("项目源码") {
                                Surface(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/XZto502/Mioo_dao"))
                                            )
                                        }
                                    },
                                    shape = CircleShape,
                                    color = primaryColor.copy(alpha = 0.10f)
                                ) {
                                    Text(
                                        "GitHub · XZto502/Mioo_dao",
                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = readingTextStyle(12f, 16f, FontWeight.Medium),
                                        color = primaryColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            MoreInfoRow("开源致谢") {
                                Surface(
                                    onClick = onOpenOpenSourceCredits,
                                    shape = CircleShape,
                                    color = primaryColor.copy(alpha = 0.10f)
                                ) {
                                    Text(
                                        "查看开源致谢",
                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = readingTextStyle(12f, 16f, FontWeight.Medium),
                                        color = primaryColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showFumoDialog) {
        FumoEasterEggDialog(
            allowThirdParty = allowThirdParty,
            onDismiss = { showFumoDialog = false }
        )
    }
}

@Composable
private fun MoreInfoRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = readingTextStyle(13.5f, 19f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun MoreValue(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = readingTextStyle(13.5f, 19f, FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
