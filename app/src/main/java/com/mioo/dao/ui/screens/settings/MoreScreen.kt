package com.mioo.dao.ui.screens.settings

import com.mioo.dao.LocalThirdPartyServicesAllowed

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import coil.size.Size
import com.mioo.dao.ui.components.FumoEasterEggSpec
import com.mioo.dao.ui.components.FumoHttpCatalog
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.isReducedMotionEnabled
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
    val cardColor = readingCardColor()
    val cardBorder = com.mioo.dao.ui.theme.readingCardBorder()
    Scaffold(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        containerColor = readingBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text("更多", style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.125f), fontWeight = FontWeight.Bold, maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = com.mioo.dao.ui.theme.readingTopBarColor()))
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())
            .verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cardColor,
                shadowElevation = 0.dp, tonalElevation = 0.dp, border = cardBorder) {
                Column {
                    MoreEntry(Icons.Default.Search, "搜索", "串号直达、本地检索与全站搜索", onNavigateToSearch)
                    MoreDivider()
                    MoreEntry(Icons.Default.Settings, "应用设置", "饼干管理、显示模式、字号与屏蔽规则", onNavigateToSettings)
                    MoreDivider()
                    MoreEntry(Icons.Default.Description, "草稿箱", "未发完的回复与新串草稿，随时恢复编辑", onNavigateToDrafts)
                    MoreDivider()
                    MoreEntry(Icons.Outlined.TipsAndUpdates, "功能指南", "常用操作、隐藏手势和设置入口", onNavigateToGuide)
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = cardColor,
                shadowElevation = 0.dp, tonalElevation = 0.dp, border = cardBorder) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MoreIcon(Icons.Outlined.Info)
                        Spacer(Modifier.width(12.dp))
                        Text("关于 喵岛", style = readingTextStyle(15f, 22f, FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(8.dp))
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
                        if (allowThirdParty) Surface(onClick = {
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
                            Text(if (isCheckingUpdate) "正在检查…" else "检查更新", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = readingTextStyle(11.5f, 16f, FontWeight.Bold), color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1, softWrap = false)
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
                    Text("喵岛是为 X 岛设计的 Material Design 3 第三方客户端", style = readingTextStyle(12f, 18f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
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
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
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

private fun hasActiveNetwork(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(true)

private data class FumoStatusPalette(
    val accent: Color,
    val pillBg: Color,
    val cardBg: Color,
    val borderColor: Color
)

private fun fumoStatusPalette(
    statusCode: Int,
    dark: Boolean,
    baseCardColor: Color
): FumoStatusPalette {
    val accent = when (statusCode) {
        in 100..199 -> if (dark) Color(0xFF7CC4FA) else Color(0xFF2B6CB0)
        in 200..299 -> if (dark) Color(0xFF7ED4AD) else Color(0xFF2E7D5B)
        in 300..399 -> if (dark) Color(0xFF8FB4FF) else Color(0xFF3B66B0)
        in 400..499 -> if (dark) Color(0xFFF3B375) else Color(0xFFB45A1C)
        else -> if (dark) Color(0xFFF28B95) else Color(0xFFB33A46)
    }
    return FumoStatusPalette(
        accent = accent,
        pillBg = accent.copy(alpha = if (dark) 0.20f else 0.12f),
        cardBg = lerp(baseCardColor, accent, if (dark) 0.08f else 0.055f),
        borderColor = accent.copy(alpha = if (dark) 0.28f else 0.20f)
    )
}

private fun buildFumoImageRequest(context: Context, data: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(data)
        .size(Size(750, 1000))
        .scale(Scale.FIT)
        .allowRgb565(true)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()

@Composable
private fun FumoEasterEggDialog(
    allowThirdParty: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentSpec by remember {
        mutableStateOf(
            FumoHttpCatalog.randomSpec(
                allowThirdPartyServices = false,
                preferLocalOnly = true
            )
        )
    }
    var readyRemoteSpec by remember(allowThirdParty) { mutableStateOf<FumoEasterEggSpec?>(null) }
    var isPrefetching by remember(allowThirdParty) { mutableStateOf(false) }
    var prefetchTrigger by remember(allowThirdParty) { mutableIntStateOf(0) }

    LaunchedEffect(allowThirdParty, prefetchTrigger) {
        if (!allowThirdParty || readyRemoteSpec != null || !hasActiveNetwork(context)) {
            return@LaunchedEffect
        }
        isPrefetching = true
        try {
            val candidate = FumoHttpCatalog.randomRemoteOnlySpec(excludeCode = currentSpec.statusCode)
            val remoteUrl = candidate.remoteUrl ?: return@LaunchedEffect
            val result = context.imageLoader.execute(buildFumoImageRequest(context, remoteUrl))
            if (result is SuccessResult) {
                readyRemoteSpec = candidate
            }
        } finally {
            isPrefetching = false
        }
    }

    fun drawNext() {
        val ready = readyRemoteSpec
        if (ready != null && ready.statusCode != currentSpec.statusCode) {
            currentSpec = ready
            readyRemoteSpec = null
            prefetchTrigger++
        } else {
            currentSpec = FumoHttpCatalog.randomSpec(
                allowThirdPartyServices = false,
                preferLocalOnly = true,
                excludeCode = currentSpec.statusCode
            )
            if (allowThirdParty && !isPrefetching && readyRemoteSpec == null) {
                prefetchTrigger++
            }
        }
    }

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val baseCardColor = readingCardColor()
    val palette = fumoStatusPalette(currentSpec.statusCode, dark, baseCardColor)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val imageModel = currentSpec.remoteUrl ?: currentSpec.localAssetPath
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxWidth()
                        .height(248.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1014))
                        .clickable { drawNext() }
                ) {
                    AsyncImage(
                        model = remember(imageModel) {
                            buildFumoImageRequest(context, imageModel)
                        },
                        contentDescription = "${currentSpec.statusCode} ${currentSpec.englishReason}",
                        contentScale = ContentScale.Fit,
                        onError = {
                            if (currentSpec.remoteUrl != null) {
                                currentSpec = FumoHttpCatalog.randomSpec(
                                    allowThirdPartyServices = false,
                                    preferLocalOnly = true,
                                    excludeCode = currentSpec.statusCode
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentSpec.englishReason,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = CircleShape,
                                color = palette.pillBg,
                                contentColor = palette.accent
                            ) {
                                Text(
                                    text = "HTTP ${currentSpec.statusCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = currentSpec.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("关闭", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { drawNext() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.pillBg,
                                contentColor = palette.accent
                            )
                        ) {
                            Text("换一张", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
