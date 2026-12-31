package com.mioo.dao.ui.screens.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.BuildConfig
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.data.network.BlockedStage
import com.mioo.dao.data.network.DiagnosticProbeResult
import com.mioo.dao.data.network.NetworkEnvironmentSnapshot
import com.mioo.dao.data.network.ProbeGroup
import com.mioo.dao.data.network.ProbeId
import com.mioo.dao.data.network.ProbeStatus
import com.mioo.dao.ui.designsystem.DaoActionButton
import com.mioo.dao.ui.designsystem.DaoLargeTopBar
import com.mioo.dao.ui.designsystem.DaoSmallTitle
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.readingMetaStyle
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NetworkDiagnosticsScreen(
    viewModel: NetworkDiagnosticsViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) {
        viewModel.startInitialRunIfNeeded()
    }

    val hasAnyResult = uiState.probes.any {
        it.status != ProbeStatus.IDLE && it.status != ProbeStatus.RUNNING
    }
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) MiuixScrollBehavior() else null
    val copyReport = {
        val report = viewModel.buildReport(
            appVersion = BuildConfig.VERSION_NAME,
            androidRelease = Build.VERSION.RELEASE ?: "unknown"
        )
        clipboard.setText(AnnotatedString(report))
        Toast.makeText(
            context,
            "已复制诊断报告（不含饼干信息）",
            Toast.LENGTH_SHORT
        ).show()
    }

    Scaffold(
        topBar = {
            if (isMiuix) {
                DaoLargeTopBar(
                    title = "X 岛通信诊断",
                    scrollBehavior = miuixScrollBehavior,
                    onBackClick = onBackClick,
                    actions = {
                        MiuixIconButton(
                            enabled = hasAnyResult,
                            onClick = copyReport
                        ) {
                            Icon(
                                imageVector = HyperIcons.Copy,
                                contentDescription = "复制诊断报告",
                                modifier = Modifier.size(21.dp),
                                tint = MiuixTheme.colorScheme.onBackground.copy(
                                    alpha = if (hasAnyResult) 1f else 0.38f
                                )
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = "X 岛通信诊断",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回"
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = hasAnyResult,
                            onClick = copyReport
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "复制诊断报告"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DaoTheme.colors.glassTopBar
                    )
                )
            }
        },
        modifier = modifier.fillMaxSize(),
        containerColor = secondaryPageBackground(),
        contentColor = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .then(
                    if (miuixScrollBehavior != null) {
                        Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                    } else {
                        Modifier
                    }
                )
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                uiState = uiState,
                onRunAll = viewModel::runAll,
                onCancel = viewModel::cancelRun,
                onEnableCompatibilityAndRetest = viewModel::enableCompatibilityModeAndRetest
            )

            val coreProbes = uiState.probes.filter { it.id.group == ProbeGroup.CORE_API }
            if (coreProbes.isNotEmpty()) {
                if (isMiuix) {
                    DaoSmallTitle("接口与解析")
                } else {
                    Text(
                        text = "接口与解析",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SettingsGroupCard(modifier = Modifier.fillMaxWidth()) {
                    coreProbes.forEachIndexed { index, probe ->
                        if (index > 0) SettingsGroupDivider()
                        ProbeResultRow(
                            probe = probe,
                            enabled = !uiState.isRunning,
                            onRetest = { viewModel.retestProbe(probe.id) }
                        )
                    }
                }
            }

            val mediaProbes = uiState.probes.filter { it.id.group == ProbeGroup.MEDIA_AND_WEB }
            if (mediaProbes.isNotEmpty()) {
                if (isMiuix) {
                    DaoSmallTitle("图床与网页")
                } else {
                    Text(
                        text = "图床与网页",
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SettingsGroupCard(modifier = Modifier.fillMaxWidth()) {
                    mediaProbes.forEachIndexed { index, probe ->
                        if (index > 0) SettingsGroupDivider()
                        ProbeResultRow(
                            probe = probe,
                            enabled = !uiState.isRunning,
                            onRetest = { viewModel.retestProbe(probe.id) }
                        )
                    }
                }
            }

            Text(
                text = "诊断均使用独立短连接实时探测，不复用旧连接或本地缓存；报告与界面均不会展示或复制任何饼干内容。点击任意单项可单独重测。",
                style = settingsDescriptionStyle(),
                color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewCard(
    uiState: NetworkDiagnosticsUiState,
    onRunAll: () -> Unit,
    onCancel: () -> Unit,
    onEnableCompatibilityAndRetest: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val summary = uiState.summary
    val severity = summary?.severity ?: if (uiState.isRunning) ProbeStatus.RUNNING else ProbeStatus.IDLE
    val reducedMotion = isReducedMotionEnabled()
    val accentColor by animateColorAsState(
        targetValue = statusAccentColor(severity),
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "diagOverviewAccent"
    )
    var lastTimestamp by remember { mutableStateOf(uiState.lastCompletedAt) }
    if (!uiState.isRunning && uiState.lastCompletedAt != null) lastTimestamp = uiState.lastCompletedAt

    SettingsGroupCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .animateContentSize(if (reducedMotion) snap() else MiooMotion.softSpring())
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            accentColor.copy(alpha = 0.12f),
                            if (isMiuix) MiuixCardShapes.radius12 else RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = severity,
                        animationSpec = MiooMotion.colorTween(reducedMotion),
                        label = "diagOverviewIcon"
                    ) { sev ->
                        if (sev == ProbeStatus.RUNNING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = accentColor,
                                trackColor = accentColor.copy(alpha = 0.22f)
                            )
                        } else {
                            Icon(
                                imageVector = statusIcon(sev),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary?.title ?: "准备检测 X 岛通信",
                        style = settingsItemStyle(),
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary?.detail ?: "将检测 DNS、核心 API、饼干鉴权、图床与网页域名。",
                        style = settingsDescriptionStyle(),
                        color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.isRunning,
                enter = MiooMotion.accordionEnter(reducedMotion),
                exit = MiooMotion.accordionExit(reducedMotion)
            ) {
                val done = uiState.probes.count {
                    it.status != ProbeStatus.IDLE && it.status != ProbeStatus.RUNNING
                }
                val total = uiState.probes.size.coerceAtLeast(1)
                val targetProgress = (done.toFloat() / total.toFloat()).coerceIn(0.08f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = if (reducedMotion) snap() else MiooMotion.tweenOut(200),
                    label = "diagOverviewProgress"
                )
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isMiuix) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(MiuixCardShapes.radius8),
                            color = MiuixTheme.colorScheme.onTertiaryContainer,
                            trackColor = MiuixTheme.colorScheme.secondaryContainer,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            EnvironmentTags(env = uiState.environment)

            AnimatedVisibility(
                visible = uiState.lastCompletedAt != null && !uiState.isRunning,
                enter = MiooMotion.accordionEnter(reducedMotion),
                exit = MiooMotion.accordionExit(reducedMotion)
            ) {
                lastTimestamp?.let { timestamp ->
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "最近检测：$timestamp",
                            style = readingMetaStyle(),
                            color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.isRunning) {
                    if (isMiuix) {
                        DaoActionButton(
                            text = "停止检测",
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("停止检测")
                        }
                    }
                } else {
                    if (isMiuix) {
                        DaoActionButton(
                            text = if (uiState.lastCompletedAt == null) "开始检测" else "重新测试",
                            onClick = onRunAll,
                            primary = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Button(
                            onClick = onRunAll,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.lastCompletedAt == null) "开始检测" else "重新测试")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = summary?.suggestEnableCompatibilityMode == true && !uiState.isRunning,
                enter = MiooMotion.accordionEnter(reducedMotion),
                exit = MiooMotion.accordionExit(reducedMotion)
            ) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (isMiuix) {
                        DaoActionButton(
                            text = "开启网络兼容模式并重测",
                            onClick = onEnableCompatibilityAndRetest,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FilledTonalButton(
                            onClick = onEnableCompatibilityAndRetest,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("开启网络兼容模式并重测")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnvironmentTags(env: NetworkEnvironmentSnapshot) {
    val networkText = buildString {
        append(env.transportLabel)
        if (env.vpnActive) append(" · VPN")
        if (env.proxyConfigured) append(" · 代理")
    }
    val dnsText = when {
        env.networkCompatibilityEffective -> "兼容加密 DNS"
        env.networkCompatibilityRequested && !env.allowThirdParty -> "系统 DNS（兼容模式未授权）"
        else -> "系统 DNS"
    }
    val cookieText = if (env.hasSpeakingCookie) "已配饼干" else "未配饼干"

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EnvTag(networkText)
        EnvTag(dnsText)
        EnvTag(cookieText)
    }
}

@Composable
private fun EnvTag(label: String) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    Surface(
        shape = if (isMiuix) MiuixCardShapes.radius8 else RoundedCornerShape(8.dp),
        color = if (isMiuix) MiuixTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Text(
            text = label,
            style = readingMetaStyle(),
            color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProbeResultRow(
    probe: DiagnosticProbeResult,
    enabled: Boolean,
    onRetest: () -> Unit
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val reducedMotion = isReducedMotionEnabled()
    val accent by animateColorAsState(
        targetValue = statusAccentColor(probe.status),
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "diagProbeAccent"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onRetest)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(32.dp)
                .background(
                    accent.copy(alpha = 0.11f),
                    if (isMiuix) MiuixCardShapes.radius8 else RoundedCornerShape(9.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(
                targetState = probe.status,
                animationSpec = MiooMotion.colorTween(reducedMotion),
                label = "diagProbeIcon"
            ) { st ->
                if (st == ProbeStatus.RUNNING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent,
                        trackColor = accent.copy(alpha = 0.22f)
                    )
                } else {
                    Icon(
                        imageVector = statusIcon(st),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .animateContentSize(if (reducedMotion) snap() else MiooMotion.softSpring())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = probe.id.title,
                    style = settingsItemStyle(),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurface else Color.Unspecified,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                LatencyBadge(probe = probe, accent = accent)
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${probe.id.host} · ${probe.id.endpointHint}",
                style = readingMetaStyle(),
                color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = probe.headline,
                style = settingsDescriptionStyle(),
                fontWeight = FontWeight.Medium,
                color = if (probe.status == ProbeStatus.BLOCKED || probe.status == ProbeStatus.WARN) {
                    accent
                } else if (isMiuix) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            val stageLine = buildStageBreakdown(probe)
            if (stageLine != null) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stageLine,
                    style = readingMetaStyle(),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (probe.resolvedIps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "IP: ${probe.resolvedIps.joinToString(", ")}",
                    style = readingMetaStyle(),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!probe.detail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = probe.detail,
                    style = settingsDescriptionStyle(),
                    color = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun LatencyBadge(
    probe: DiagnosticProbeResult,
    accent: Color
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val text = when {
        probe.status == ProbeStatus.RUNNING -> "检测中"
        probe.timings.totalMs != null -> "${probe.timings.totalMs} ms"
        probe.status == ProbeStatus.BLOCKED -> "受阻"
        else -> "--"
    }
    Surface(
        shape = if (isMiuix) MiuixCardShapes.radius8 else RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.11f)
    ) {
        Text(
            text = text,
            style = readingMetaStyle().copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}

private fun buildStageBreakdown(probe: DiagnosticProbeResult): String? {
    val parts = buildList {
        probe.timings.dnsMs?.let { add("DNS ${it}ms") }
        probe.timings.tcpMs?.let { add("TCP ${it}ms") }
        probe.timings.tlsMs?.let { add("TLS ${it}ms") }
        probe.timings.ttfbMs?.let { add("首字节 ${it}ms") }
        probe.httpCode?.let { add("HTTP $it") }
        probe.protocol?.let { add(it) }
        probe.tlsVersion?.let { add(it) }
        if (probe.blockedStage != BlockedStage.NONE) add("阻塞: ${probe.blockedStage.label}")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun statusAccentColor(status: ProbeStatus): Color {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (status) {
        ProbeStatus.OK -> if (dark) Color(0xFF66BB6A) else Color(0xFF2E7D32)
        ProbeStatus.SLOW, ProbeStatus.WARN -> if (dark) Color(0xFFFFB74D) else Color(0xFFEF6C00)
        ProbeStatus.BLOCKED -> MaterialTheme.colorScheme.error
        ProbeStatus.RUNNING -> if (isMiuix) MiuixTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary
        ProbeStatus.IDLE -> if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant
    }
}

private fun statusIcon(status: ProbeStatus) = when (status) {
    ProbeStatus.OK -> Icons.Default.CheckCircle
    ProbeStatus.SLOW, ProbeStatus.WARN -> Icons.Default.Warning
    ProbeStatus.BLOCKED -> Icons.Default.Error
    ProbeStatus.RUNNING -> Icons.Default.Schedule
    ProbeStatus.IDLE -> Icons.Default.NetworkCheck
}
