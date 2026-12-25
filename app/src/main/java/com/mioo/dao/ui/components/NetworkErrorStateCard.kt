package com.mioo.dao.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.rememberPressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Size

/**
 * 统一的加载/网络报错状态卡片。
 *
 * 适用于板块页、串详情页及收藏页的错误提示与重试操作，并内置点击图标/多次重试的彩蛋钩子。
 */
@Composable
fun NetworkErrorStateCard(
    errorMessage: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "加载失败",
    retryLabel: String = "重试",
    retryEnabled: Boolean = true,
    onOpenNetworkDiagnostics: (() -> Unit)? = null,
    scene: NetworkErrorScene = NetworkErrorScene.FORUM,
    httpStatusCode: Int? = null,
    easterEggProvider: NetworkErrorEasterEggProvider = LocalNetworkErrorEasterEggProvider.current,
    onIconTap: ((Int) -> Unit)? = null,
    onRetryAttempt: ((Int) -> Unit)? = null,
    easterEggExtraContent: (@Composable (NetworkErrorEasterEggState) -> Unit)? = null
) {
    val context = LocalContext.current
    var retryCount by remember(scene) { mutableIntStateOf(0) }
    var iconTapCount by remember(scene) { mutableIntStateOf(0) }

    val easterEgg = remember(easterEggProvider, scene, errorMessage, httpStatusCode, retryCount, iconTapCount) {
        val parsedCode = httpStatusCode ?: extractHttpStatusCode(errorMessage)
        val timeout = isTimeoutErrorMessage(errorMessage)
        easterEggProvider.resolve(
            NetworkErrorEasterEggContext(
                scene = scene,
                errorMessage = errorMessage,
                retryCount = retryCount,
                iconTapCount = iconTapCount,
                isTimeout = timeout,
                httpStatusCode = parsedCode,
                errorKind = inferNetworkErrorKind(errorMessage, parsedCode, timeout)
            )
        )
    }

    val fumoSpec = easterEgg?.fumoEasterEgg
    val fumoEnabled = LocalNetworkErrorFumoEnabled.current
    val fumoToggle = LocalNetworkErrorFumoToggle.current
    val recordFumoSeen = LocalFumoSeenRecorder.current
    LaunchedEffect(fumoSpec?.statusCode, recordFumoSeen) {
        fumoSpec?.statusCode?.let { recordFumoSeen?.invoke(it) }
    }
    var fumoExpanded by remember(scene, fumoSpec?.statusCode) { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val reducedMotion = isReducedMotionEnabled()
    val displayTitle = easterEgg?.titleOverride ?: title
    val displayRetryLabel = easterEgg?.retryLabelOverride ?: retryLabel

    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (fumoSpec != null) {
            AnimatedVisibility(
                visible = fumoExpanded,
                enter = MiooMotion.accordionEnter(reducedMotion),
                exit = MiooMotion.accordionExit(reducedMotion)
            ) {
                var remoteFailed by remember(fumoSpec.remoteUrl) { mutableStateOf(false) }
                val imageModel = if (!remoteFailed && fumoSpec.remoteUrl != null) {
                    fumoSpec.remoteUrl
                } else {
                    fumoSpec.localAssetPath
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AsyncImage(
                        model = remember(imageModel) {
                            ImageRequest.Builder(context)
                                .data(imageModel)
                                .size(Size(750, 1000))
                                .scale(Scale.FIT)
                                .allowRgb565(true)
                                .crossfade(true)
                                .build()
                        },
                        contentDescription = "${fumoSpec.statusCode} ${fumoSpec.englishReason}",
                        contentScale = ContentScale.Fit,
                        onError = {
                            if (!remoteFailed && fumoSpec.remoteUrl != null) {
                                remoteFailed = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 320.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.errorContainer,
            contentColor = colorScheme.onErrorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .animateContentSize(if (reducedMotion) snap() else MiooMotion.softSpring())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    val iconInteraction = remember { MutableInteractionSource() }
                    val iconPressScale = rememberPressScale(iconInteraction, MiooMotion.ScalePress)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsPressScale(iconPressScale)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colorScheme.error.copy(alpha = 0.14f))
                            .clickable(
                                interactionSource = iconInteraction,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                role = Role.Button
                            ) {
                                iconTapCount += 1
                                onIconTap?.invoke(iconTapCount)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = displayTitle,
                            tint = colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val badgeText = easterEgg?.badgeText?.takeIf { it.isNotBlank() }
                        var lastBadgeText by remember { mutableStateOf<String?>(null) }
                        if (badgeText != null) lastBadgeText = badgeText
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onErrorContainer
                            )
                            AnimatedVisibility(
                                visible = badgeText != null,
                                enter = MiooMotion.softEnter(reducedMotion),
                                exit = MiooMotion.softExit(reducedMotion)
                            ) {
                                lastBadgeText?.let { badge ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colorScheme.error.copy(alpha = 0.14f),
                                        contentColor = colorScheme.error
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onErrorContainer.copy(alpha = 0.9f)
                        )

                        val footnoteText = easterEgg?.footnote?.takeIf { it.isNotBlank() }
                        var lastFootnoteText by remember { mutableStateOf<String?>(null) }
                        if (footnoteText != null) lastFootnoteText = footnoteText
                        AnimatedVisibility(
                            visible = footnoteText != null,
                            enter = MiooMotion.accordionEnter(reducedMotion),
                            exit = MiooMotion.accordionExit(reducedMotion)
                        ) {
                            lastFootnoteText?.let { footnote ->
                                Text(
                                    text = footnote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onErrorContainer.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }

                easterEgg?.let { state ->
                    easterEggExtraContent?.invoke(state)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            retryCount += 1
                            onRetryAttempt?.invoke(retryCount)
                            onRetry()
                        },
                        enabled = retryEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.error,
                            contentColor = colorScheme.onError
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text(displayRetryLabel)
                    }

                    if (onOpenNetworkDiagnostics != null) {
                        TextButton(
                            onClick = onOpenNetworkDiagnostics,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = colorScheme.onErrorContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text("网络诊断")
                        }
                    }

                    if (fumoSpec != null || fumoToggle != null) {
                        Spacer(modifier = Modifier.weight(1f))
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "彩蛋菜单",
                                    tint = colorScheme.onErrorContainer
                                )
                            }
                            com.mioo.dao.ui.designsystem.DaoPopupMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (fumoSpec != null) {
                                    com.mioo.dao.ui.designsystem.DaoPopupMenuItem(
                                        label = if (fumoExpanded) "收起 Fumo 图" else "展开 Fumo 图",
                                        onClick = {
                                            fumoExpanded = !fumoExpanded
                                            menuExpanded = false
                                        }
                                    )
                                }
                                if (fumoToggle != null) {
                                    com.mioo.dao.ui.designsystem.DaoPopupMenuItem(
                                        label = if (fumoEnabled) "关闭报错 Fumo 彩蛋" else "开启报错 Fumo 彩蛋",
                                        onClick = {
                                            fumoToggle(!fumoEnabled)
                                            menuExpanded = false
                                        }
                                    )
                                }
                                com.mioo.dao.ui.designsystem.DaoPopupMenuItem(
                                    label = "查看 HTTP Fumos 开源项目",
                                    onClick = {
                                        menuExpanded = false
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(FumoHttpCatalog.HTTP_FUMOS_REPO_URL))
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
