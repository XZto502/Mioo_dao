package com.mioo.dao.ui.screens.offline

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.semantics.Role
import com.mioo.dao.data.repository.OfflineTransfer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.mioo.dao.ui.components.rememberResponsiveListConfiguration
import com.mioo.dao.ui.components.rememberResponsiveListFling
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.mioo.dao.data.local.OfflineThreadSummary
import com.mioo.dao.data.model.XdResponse
import com.mioo.dao.data.repository.OfflineThreadRepository
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.readingBodyStyle
import com.mioo.dao.ui.theme.readingMetaStyle
import com.mioo.dao.ui.components.PostData
import com.mioo.dao.ui.components.ReadingIdentity
import com.mioo.dao.ui.screens.settings.secondaryPageBackground
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class OfflineThreadsViewModel @Inject constructor(
    private val offlineThreadRepository: OfflineThreadRepository
) : ViewModel() {

    val summaries: StateFlow<List<OfflineThreadSummary>?> =
        offlineThreadRepository.getOfflineThreadSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val transfers get() = offlineThreadRepository.offlineTransfers

    fun delete(summary: OfflineThreadSummary) {
        viewModelScope.launch {
            offlineThreadRepository.deleteOfflineThread(summary.threadId)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            offlineThreadRepository.clearAllOfflineThreads()
        }
    }

    /** 重新拉取最新页（复用 downloadFullThread：已缓存的页/图按 key 覆盖或跳过）。 */
    fun update(summary: OfflineThreadSummary, onResult: (String) -> Unit) {
        val id = summary.threadId
        if (transfers.value[id]?.let { it.error == null } == true) return
        viewModelScope.launch {
            offlineThreadRepository.downloadFullThread(id).collect { response ->
                onResult(
                    when (response) {
                        is XdResponse.Success -> response.data.completionMessage()
                        is XdResponse.Error -> "更新失败: ${response.message}"
                    }
                )
            }
        }
    }
}

/** 角标/副标题统一的体积文案：KB 取整、MB 一位小数。 */
fun formatOfflineBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L * 1024L -> "${(bytes + 1023) / 1024} KB"
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1048576.0)
    else -> String.format(Locale.getDefault(), "%.2f GB", bytes / 1073741824.0)
}

private fun formatDownloadedTime(timeMs: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timeMs))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OfflineThreadsScreen(
    viewModel: OfflineThreadsViewModel = hiltViewModel(),
    onBackClick: () -> Unit,
    onNavigateToThread: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val summariesState by viewModel.summaries.collectAsState()
    val summaries = summariesState.orEmpty()
    val transfers by viewModel.transfers.collectAsState()
    var showClearAllDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val totalCount = summaries.size
    val totalBytes = summaries.sumOf { it.totalBytes }

    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null
    Scaffold(
        topBar = {
            if (isMiuix) {
                com.mioo.dao.ui.designsystem.DaoLargeTopBar(
                    title = "已离线串",
                    scrollBehavior = miuixScrollBehavior,
                    onBackClick = onBackClick,
                    actions = {
                        val clearReducedMotion = isReducedMotionEnabled()
                        AnimatedVisibility(
                            visible = summaries.isNotEmpty(),
                            enter = MiooMotion.softEnter(clearReducedMotion),
                            exit = MiooMotion.softExit(clearReducedMotion)
                        ) {
                            top.yukonga.miuix.kmp.basic.IconButton(onClick = { showClearAllDialog = true }) {
                                Icon(
                                    com.mioo.dao.ui.designsystem.HyperIcons.Trash,
                                    contentDescription = "清空全部离线缓存",
                                    modifier = Modifier.size(21.dp),
                                    tint = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                )
            } else {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "已离线串",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (totalCount > 0) {
                            Text(
                                text = "共 $totalCount 串 · 已用 ${formatOfflineBytes(totalBytes)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    val clearReducedMotion = isReducedMotionEnabled()
                    AnimatedVisibility(
                        visible = summaries.isNotEmpty(),
                        enter = MiooMotion.softEnter(clearReducedMotion),
                        exit = MiooMotion.softExit(clearReducedMotion)
                    ) {
                        IconButton(onClick = { showClearAllDialog = true }) {
                            Icon(
                                Icons.Outlined.DeleteSweep,
                                contentDescription = "清空全部离线缓存",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DaoTheme.colors.glassTopBar
                )
            )
            }
        },
        containerColor = secondaryPageBackground(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { paddingValues ->
        val screenReducedMotion = isReducedMotionEnabled()
        val offlineState = when {
            summariesState == null && transfers.isEmpty() -> 0
            summaries.isEmpty() && transfers.isEmpty() -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = offlineState,
            transitionSpec = { MiooMotion.topBarSwapTransition(screenReducedMotion) },
            label = "offlineThreadsState"
        ) { stateKey ->
        if (stateKey == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
        } else if (stateKey == 1) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isMiuix) com.mioo.dao.ui.designsystem.HyperIcons.DownloadDone else Icons.Outlined.DownloadDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "暂无离线缓存的串\n可在串详情页右上角「⋮ -> 离线下载本串」中保存",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val density = LocalDensity.current
            val navBarBottom = with(density) {
                WindowInsets.navigationBars.getBottom(density).toDp()
            }
            val responsiveConfiguration = rememberResponsiveListConfiguration()
            val responsiveFling = rememberResponsiveListFling()
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalViewConfiguration provides responsiveConfiguration
            ) {
            LazyColumn(
                flingBehavior = responsiveFling,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                        else Modifier
                    ),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + navBarBottom + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isMiuix && totalCount > 0) {
                    item(key = "miuix_offline_summary") {
                        com.mioo.dao.ui.designsystem.DaoSmallTitle("共 $totalCount 串 · 已用 ${formatOfflineBytes(totalBytes)}")
                    }
                }
                items(transfers.entries.toList(), key = { "transfer_${it.key}" }) { (id, transfer) ->
                    OfflineTransferRow(
                        id = id,
                        transfer = transfer,
                        modifier = if (screenReducedMotion) {
                            Modifier
                        } else {
                            Modifier.animateItem(
                                fadeInSpec = MiooMotion.tweenOut(200),
                                fadeOutSpec = MiooMotion.tweenExit(160),
                                placementSpec = MiooMotion.softSpring()
                            )
                        }
                    ) { onNavigateToThread(id) }
                }
                items(
                    items = summaries,
                    key = { it.threadId }
                ) { summary ->
                    OfflineThreadCard(
                        summary = summary,
                        isUpdating = transfers[summary.threadId]?.let { it.error == null } == true,
                        offlineImageDir = remember { File(context.filesDir, "offline_images") },
                        onClick = { onNavigateToThread(summary.threadId) },
                        onUpdate = { viewModel.update(summary) { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        } },
                        onDelete = { viewModel.delete(summary) },
                        modifier = Modifier.animateItemPlacement()
                    )
                }
            }
            }
        }
        }
    }

    if (showClearAllDialog && summaries.isNotEmpty()) {
        com.mioo.dao.ui.designsystem.DaoConfirmDialog(
            title = "清空全部离线缓存",
            message = "将删除 $totalCount 个串的离线数据与图片，共 ${formatOfflineBytes(totalBytes)}，此操作不可恢复。",
            confirmText = "清空",
            destructive = true,
            onDismiss = { showClearAllDialog = false },
            onConfirm = { viewModel.clearAll() }
        )
    }
}

private val OFFLINE_BLANK_LINES_REGEX = Regex("(\\r?\\n\\s*){2,}")
private val OfflineCardShape = RoundedCornerShape(16.dp)
private val OfflinePillShape = RoundedCornerShape(50)

/** 离线串卡片：管理页与收藏页「已离线」标签共用。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OfflineThreadCard(
    summary: OfflineThreadSummary,
    isUpdating: Boolean,
    offlineImageDir: File,
    onClick: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    forumName: String = summary.forumName
) {
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val cardBg = sharedStyles?.cardColor ?: com.mioo.dao.ui.theme.readingCardColor()
    val metaStyle = sharedStyles?.metaStyle ?: readingMetaStyle()
    val bodyStyle = sharedStyles?.compactBodyMediumStyle ?: com.mioo.dao.ui.theme.readingCompactBodyStyle()
    val baseTitleMedium = MaterialTheme.typography.titleMedium
    val titleStyle = remember(baseTitleMedium) { baseTitleMedium.copy(fontWeight = FontWeight.Bold) }
    val baseLabelSmall = MaterialTheme.typography.labelSmall
    val labelTnumStyle = remember(baseLabelSmall) { baseLabelSmall.copy(fontFeatureSettings = "tnum") }
    val identityPost = remember(summary.threadId, summary.poUserHash) {
        PostData(
            id = summary.threadId,
            userId = summary.poUserHash.ifBlank { "???" },
            createdAt = "",
            content = "",
            isPo = false,
            isAdmin = summary.poUserHash.equals("Admin", ignoreCase = true)
        )
    }
    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(cardBg, if (isMiuix) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else OfflineCardShape)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            // 头行：PO 饼干 + 板块名 …… 串号
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReadingIdentity(identityPost)
                Spacer(modifier = Modifier.width(8.dp))
                com.mioo.dao.ui.components.ReadingPill(forumName)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "No.${summary.threadId}",
                    style = metaStyle, maxLines = 1, softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Match the board card: title, body, then its thumbnail below.
            summary.title?.takeIf { it.isNotBlank() && it != "无标题" }?.let { title ->
                Text(title, style = titleStyle,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (summary.contentSummary.isNotBlank()) {
                val displaySummary = remember(summary.contentSummary) {
                    summary.contentSummary.replace(OFFLINE_BLANK_LINES_REGEX, "\n")
                }
                Text(displaySummary, style = bodyStyle, maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            summary.coverFile?.takeIf { it.isNotBlank() }?.let { cover ->
                val coverFile = remember(cover, offlineImageDir) { File(offlineImageDir, cover) }
                var coverLoadFailed by remember(cover, offlineImageDir) { mutableStateOf(false) }
                if (!coverLoadFailed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    com.mioo.dao.ui.components.LocalImagePreview(
                        coverFile,
                        onError = { coverLoadFailed = true }
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // 底行：缓存胶囊 + 下载时间 …… 更新 / 删除
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, OfflinePillShape)
                ) {
                    Text(
                        text = "已缓存 ${summary.cachedPages} 页 (${summary.replyCount} replies)",
                        style = labelTnumStyle,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val formattedDownloadedAt = remember(summary.downloadedAt) {
                    formatDownloadedTime(summary.downloadedAt)
                }
                Text(
                    text = formattedDownloadedAt,
                    style = labelTnumStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.weight(1f))
                val cardReducedMotion = isReducedMotionEnabled()
                Crossfade(
                    targetState = isUpdating,
                    animationSpec = MiooMotion.colorTween(cardReducedMotion),
                    label = "offlineCardUpdateState"
                ) { updating ->
                    if (updating) {
                        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    } else {
                        OfflineQuietButton(onClick = onUpdate, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (isMiuix) com.mioo.dao.ui.designsystem.HyperIcons.Refresh else Icons.Outlined.Refresh,
                                contentDescription = "更新离线缓存",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                OfflineQuietButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (isMiuix) com.mioo.dao.ui.designsystem.HyperIcons.Trash else Icons.Outlined.DeleteOutline,
                        contentDescription = "删除离线缓存",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

internal fun OfflineTransfer.label(): String {
    error?.let { return "下载失败：$it" }
    if (total <= 0) return stage
    val speed = if (bytesPerSecond > 0) "${formatOfflineBytes(bytesPerSecond)}/s" else "计算速度中"
    val eta = secondsRemaining?.let {
        if (it < 60) "约 ${it} 秒" else "约 ${(it + 59) / 60} 分钟"
    } ?: "估算剩余时间中"
    return "$stage $completed/$total · $speed · $eta"
}

@Composable
internal fun OfflineTransferRow(
    id: String,
    transfer: OfflineTransfer,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = readingCardColor(),
        modifier = modifier.fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("No.$id", style = MaterialTheme.typography.titleSmall)
            Text(transfer.label(), style = MaterialTheme.typography.bodySmall,
                color = if (transfer.error == null) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun OfflineQuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier.clickable(remember { MutableInteractionSource() }, indication = null,
            role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
