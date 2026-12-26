package com.mioo.dao.ui.screens.settings

import com.mioo.dao.LocalThirdPartyServicesAllowed

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.ui.components.FumoEasterEggDialog
import com.mioo.dao.ui.designsystem.DaoLargeTopBar
import com.mioo.dao.ui.designsystem.DaoSmallTitle
import com.mioo.dao.ui.designsystem.HyperGlassIconBadge
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.rememberPressScale
import com.mioo.dao.utils.UpdatePromptController
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider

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

@OptIn(ExperimentalMaterial3Api::class)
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
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null
    val cardColor = readingCardColor()
    val cardBorder = com.mioo.dao.ui.theme.readingCardBorder()
    Scaffold(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        containerColor = readingBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            DaoLargeTopBar(
                title = "更多",
                scrollBehavior = miuixScrollBehavior,
                materialContainerColor = com.mioo.dao.ui.theme.readingTopBarColor(),
                largeMaterialTitle = true
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .then(
                    if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                    else Modifier
                )
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(if (isMiuix) 6.dp else 12.dp)
        ) {
            if (isMiuix) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DaoSmallTitle("常用功能")
                    MiuixCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        color = cardColor
                    ) {
                        @Composable
                        fun MiuixMoreEntry(
                            icon: ImageVector,
                            tint: Color,
                            title: String,
                            summary: String,
                            onClick: () -> Unit
                        ) {
                            SuperArrow(
                                title = title,
                                summary = summary,
                                leftAction = {
                                    HyperGlassIconBadge(
                                        icon = icon,
                                        tint = tint,
                                        isDark = dark,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                },
                                onClick = onClick
                            )
                        }
                        MiuixMoreEntry(HyperIcons.Search, Color(0xFF2B84FF), "搜索", "串号直达、本地检索与全站搜索", onNavigateToSearch)
                        MiuixHorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), thickness = 0.5.dp, color = MiuixTheme.colorScheme.dividerLine)
                        MiuixMoreEntry(HyperIcons.SettingsGear, Color(0xFF5856D6), "应用设置", "饼干管理、显示模式、字号与屏蔽规则", onNavigateToSettings)
                        MiuixHorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), thickness = 0.5.dp, color = MiuixTheme.colorScheme.dividerLine)
                        MiuixMoreEntry(HyperIcons.DraftDoc, Color(0xFFF59E0B), "草稿箱", "未发完的回复与新串", onNavigateToDrafts)
                        MiuixHorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), thickness = 0.5.dp, color = MiuixTheme.colorScheme.dividerLine)
                        MiuixMoreEntry(HyperIcons.GuideSpark, Color(0xFF1FB86A), "功能指南", "常用操作、隐藏手势和设置入口", onNavigateToGuide)
                    }
                }
            } else {
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cardColor,
                    shadowElevation = 0.dp, tonalElevation = 0.dp, border = cardBorder) {
                    Column {
                        MoreEntry(Icons.Default.Search, "搜索", "串号直达、本地检索与全站搜索", onNavigateToSearch)
                        MoreDivider()
                        MoreEntry(Icons.Default.Settings, "应用设置", "饼干管理、显示模式、字号与屏蔽规则", onNavigateToSettings)
                        MoreDivider()
                        MoreEntry(Icons.Default.Description, "草稿箱", "未发完的回复与新串", onNavigateToDrafts)
                        MoreDivider()
                        MoreEntry(Icons.Outlined.TipsAndUpdates, "功能指南", "常用操作、隐藏手势和设置入口", onNavigateToGuide)
                    }
                }
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                DaoSmallTitle("关于")
                val aboutContent: @Composable ColumnScope.() -> Unit = {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isMiuix) {
                            HyperGlassIconBadge(
                                icon = HyperIcons.InfoCircle,
                                tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                isDark = dark
                            )
                        } else {
                            MoreIcon(Icons.Outlined.Info)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("关于 喵岛", style = readingTextStyle(15f, 22f, FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(8.dp))
                    MoreInfoRow("作者") {
                        AnimatedContent(
                            targetState = authorEasterEggDisplayText(authorStage),
                            transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                            label = "authorEasterEggText"
                        ) { displayText ->
                            MoreValue(
                                text = displayText,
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
                        if (allowThirdParty) {
                            Spacer(Modifier.width(8.dp))
                            Surface(onClick = {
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
                                                android.widget.Toast.makeText(context, "当前版本已是最新；若高于最新正式版，将在下个更高版本正式版发布时接收覆盖更新", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        is XdResponse.Error -> {
                                            android.widget.Toast.makeText(context, "检查更新失败: ${response.message}", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }, enabled = !isCheckingUpdate, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                AnimatedContent(
                                    targetState = isCheckingUpdate,
                                    transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                                    label = "checkUpdateLabel"
                                ) { checking ->
                                    Text(if (checking) "正在检查…" else "检查更新", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = readingTextStyle(11.5f, 16f, FontWeight.Bold), color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                    MoreInfoRow("开源协议") { MoreValue("GPL v3") }
                    MoreInfoRow("项目源码") {
                        Surface(onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/XZto502/Mioo_dao"))) }
                        }, shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                            Text("GitHub · XZto502/Mioo_dao", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = readingTextStyle(12f, 16f, FontWeight.Medium), color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    MoreInfoRow("开源致谢") {
                        Surface(
                            onClick = onOpenOpenSourceCredits,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        ) {
                            Text("查看开源致谢", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = readingTextStyle(12f, 16f, FontWeight.Medium), color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (isMiuix) "喵岛 · 为 X 岛设计的 HyperOS 4 (Miuix) 风格第三方客户端"
                        else "喵岛是为 X 岛设计的 Material Design 3 第三方客户端",
                        style = readingTextStyle(12f, 18f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                }
                if (isMiuix) {
                    MiuixCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, color = cardColor, content = aboutContent)
                } else {
                    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cardColor,
                        shadowElevation = 0.dp, tonalElevation = 0.dp, border = cardBorder) {
                        Column(content = aboutContent)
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
private fun MoreIcon(icon: ImageVector) {
    Box(Modifier.size(38.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MoreEntry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, MiooMotion.ScaleCardPress)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsPressScale(pressScale)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MoreIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = readingTextStyle(15f, 22f, FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, style = readingTextStyle(12.5f, 18f),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
    }
}

@Composable
private fun MoreDivider() = HorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))

@Composable
private fun MoreInfoRow(label: String, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = readingTextStyle(13.5f, 19f), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
