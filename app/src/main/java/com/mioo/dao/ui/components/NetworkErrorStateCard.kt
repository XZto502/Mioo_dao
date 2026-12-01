package com.mioo.dao.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    easterEggProvider: NetworkErrorEasterEggProvider = LocalNetworkErrorEasterEggProvider.current,
    onIconTap: ((Int) -> Unit)? = null,
    onRetryAttempt: ((Int) -> Unit)? = null,
    easterEggExtraContent: (@Composable (NetworkErrorEasterEggState) -> Unit)? = null
) {
    var retryCount by remember(scene) { mutableIntStateOf(0) }
    var iconTapCount by remember(scene) { mutableIntStateOf(0) }

    val easterEgg = remember(easterEggProvider, scene, errorMessage, retryCount, iconTapCount) {
        easterEggProvider.resolve(
            NetworkErrorEasterEggContext(
                scene = scene,
                errorMessage = errorMessage,
                retryCount = retryCount,
                iconTapCount = iconTapCount
            )
        )
    }

    val colorScheme = MaterialTheme.colorScheme
    val displayTitle = easterEgg?.titleOverride ?: title
    val displayRetryLabel = easterEgg?.retryLabelOverride ?: retryLabel

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.errorContainer,
        contentColor = colorScheme.onErrorContainer,
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.error.copy(alpha = 0.14f))
                        .clickable(role = Role.Button) {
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
                        easterEgg?.badgeText?.takeIf { it.isNotBlank() }?.let { badge ->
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

                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onErrorContainer.copy(alpha = 0.9f)
                    )

                    easterEgg?.footnote?.takeIf { it.isNotBlank() }?.let { footnote ->
                        Text(
                            text = footnote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onErrorContainer.copy(alpha = 0.78f)
                        )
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
            }
        }
    }
}
