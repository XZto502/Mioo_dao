package com.mioo.dao.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import coil.size.Size
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.ui.theme.readingCardColor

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

private fun buildFumoImageRequest(context: Context, data: String, crossfade: Boolean = true): ImageRequest =
    ImageRequest.Builder(context)
        .data(data)
        .size(Size(750, 1000))
        .scale(Scale.FIT)
        .allowRgb565(true)
        .crossfade(crossfade)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()

@Composable
fun FumoEasterEggDialog(
    allowThirdParty: Boolean,
    onDismiss: () -> Unit,
    initialCode: Int? = null
) {
    val context = LocalContext.current
    val store = remember(context) { SettingsDataStore.getInstance(context) }
    val seenCodes by store.seenFumoCodesFlow.collectAsState(initial = emptySet())
    var currentSpec by remember(initialCode, allowThirdParty) {
        mutableStateOf(
            if (initialCode != null) {
                FumoHttpCatalog.specForCode(initialCode, allowThirdPartyServices = allowThirdParty)
            } else {
                FumoHttpCatalog.randomSpec(
                    allowThirdPartyServices = false,
                    preferLocalOnly = true
                )
            }
        )
    }
    var readyRemoteSpec by remember(allowThirdParty) { mutableStateOf<FumoEasterEggSpec?>(null) }
    var isPrefetching by remember(allowThirdParty) { mutableStateOf(false) }
    var prefetchTrigger by remember(allowThirdParty) { mutableIntStateOf(0) }

    LaunchedEffect(currentSpec.statusCode) {
        store.recordSeenFumoCode(currentSpec.statusCode)
    }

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
    val reducedMotion = isReducedMotionEnabled()
    val baseCardColor = readingCardColor()
    val palette = fumoStatusPalette(currentSpec.statusCode, dark, baseCardColor)
    val cardBg by animateColorAsState(palette.cardBg, MiooMotion.colorTween(reducedMotion, 260), label = "fumoCardBg")
    val borderColor by animateColorAsState(palette.borderColor, MiooMotion.colorTween(reducedMotion, 260), label = "fumoBorderColor")
    val pillBg by animateColorAsState(palette.pillBg, MiooMotion.colorTween(reducedMotion, 260), label = "fumoPillBg")
    val accent by animateColorAsState(palette.accent, MiooMotion.colorTween(reducedMotion, 260), label = "fumoAccent")
    val progress = remember(seenCodes, allowThirdParty, currentSpec.statusCode) {
        FumoHttpCatalog.collectionProgress(seenCodes + currentSpec.statusCode, allowThirdParty)
    }
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    fun requestDismiss() {
        if (reducedMotion) {
            latestOnDismiss()
            return
        }
        if (!closing) {
            closing = true
            visibleState.targetState = false
        }
    }
    LaunchedEffect(closing, visibleState.isIdle, visibleState.currentState) {
        if (closing && visibleState.isIdle && !visibleState.currentState) {
            latestOnDismiss()
        }
    }

    Dialog(onDismissRequest = ::requestDismiss) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = MiooMotion.modalEnter(reducedMotion),
            exit = MiooMotion.modalExit(reducedMotion)
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val imageModel = currentSpec.remoteUrl ?: currentSpec.localAssetPath
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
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
                        model = remember(imageModel, reducedMotion) {
                            buildFumoImageRequest(context, imageModel, crossfade = !reducedMotion)
                        },
                        contentDescription = "${currentSpec.statusCode} ${currentSpec.englishReason}",
                        contentScale = ContentScale.Fit,
                        onError = {
                            if (currentSpec.remoteUrl != null) {
                                currentSpec = if (initialCode != null && currentSpec.statusCode == initialCode) {
                                    currentSpec.copy(remoteUrl = null)
                                } else {
                                    FumoHttpCatalog.randomSpec(
                                        allowThirdPartyServices = false,
                                        preferLocalOnly = true,
                                        excludeCode = currentSpec.statusCode
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedContent(
                        targetState = currentSpec,
                        contentKey = { it.statusCode },
                        transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                        label = "fumoSpecMeta"
                    ) { spec ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = spec.englishReason,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = pillBg,
                                    contentColor = accent
                                ) {
                                    Text(
                                        text = "HTTP ${spec.statusCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已遇见 ${progress.seenCount} / ${progress.totalCount} 只 Fumo",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = ::requestDismiss) {
                            Text("关闭", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(4.dp))
                        FilledTonalButton(
                            onClick = { drawNext() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = pillBg,
                                contentColor = accent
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
}
