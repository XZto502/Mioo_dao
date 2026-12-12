package com.mioo.dao.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.utils.DiceRulePreset

enum class ShareCardTheme(val label: String) {
    PAPER("暖白纸张"), NIGHT("深邃暗夜"), APP("跟随主题"), GREEN_ISLAND("早苗绿"), WEB_CLASSIC("经典网页")
}

internal fun visibleShareCardThemes(
    greenIslandUnlocked: Boolean,
    webClassicUnlocked: Boolean = false
): List<ShareCardTheme> = buildList {
    add(ShareCardTheme.PAPER)
    add(ShareCardTheme.NIGHT)
    add(ShareCardTheme.APP)
    if (greenIslandUnlocked) add(ShareCardTheme.GREEN_ISLAND)
    if (webClassicUnlocked) add(ShareCardTheme.WEB_CLASSIC)
}

internal val shareQuoteRegex = Regex("(?:&gt;&gt;|>>)(?:No\\.)?(\\d+)", RegexOption.IGNORE_CASE)

internal fun shareContextIds(post: PostData, include: Boolean): List<String> {
    if (!include) return emptyList()
    val references = shareQuoteRegex.findAll(post.content).map { it.groupValues[1] }.distinct().toList()
    return references
}

internal fun shareContentBlocks(
    post: PostData, contextPosts: Map<String, PostData>, include: Boolean
): List<PostContentBlock> = if (include) {
    ContentBlockSplitter.split(post.content, shareContextIds(post, true).mapNotNull { contextPosts[it] })
} else listOf(PostContentBlock.Text(post.content))

internal fun trimShareQuote(html: String): String = html.trim().replace(
    Regex("""^(?:\s|<br\s*/?>|&nbsp;)+|(?:\s|<br\s*/?>|&nbsp;)+$""", RegexOption.IGNORE_CASE), "").trim()

@Composable
fun PostShareCardContent(
    selectedPosts: List<PostData>, threadId: String, boardName: String, title: String,
    cardTheme: ShareCardTheme, hideCookie: Boolean, includeContext: Boolean,
    showBranding: Boolean,
    contextPosts: Map<String, PostData>, mainPost: PostData?, qrBitmap: ImageBitmap?,
    dicePreset: DiceRulePreset? = null,
    modifier: Modifier = Modifier,
    imageBitmaps: Map<String, ImageBitmap> = emptyMap()
) {
    val appColors = MaterialTheme.colorScheme
    val palette = when (cardTheme) {
        ShareCardTheme.PAPER -> lightColorScheme(surface = Color(0xFFFAF9F6),
            background = Color(0xFFE6E9EF), onSurface = Color(0xFF22262C),
            secondaryContainer = appColors.secondaryContainer, onSecondaryContainer = appColors.onSecondaryContainer)
        ShareCardTheme.NIGHT -> darkColorScheme(surface = Color(0xFF181A20),
            background = Color(0xFF0D0F14), onSurface = Color(0xFFE3E6EA),
            secondaryContainer = appColors.secondaryContainer, onSecondaryContainer = appColors.onSecondaryContainer)
        ShareCardTheme.APP -> appColors
        ShareCardTheme.GREEN_ISLAND -> lightColorScheme(
            primary = Color(0xFF2E7D32),
            onPrimary = Color.White,
            surface = Color(0xFFF2F7F2),
            background = Color(0xFFE3EFE4),
            onSurface = Color(0xFF1E2D22),
            onSurfaceVariant = Color(0xFF47644E),
            secondaryContainer = Color(0xFFDCEEE0),
            onSecondaryContainer = Color(0xFF1F5C2E),
            outlineVariant = Color(0xFF6EA37A)
        )
        ShareCardTheme.WEB_CLASSIC -> lightColorScheme(
            primary = Color(0xFF608018),
            onPrimary = Color.White,
            surface = Color(0xFFFFFFEE),
            background = Color(0xFFF0E0D6),
            onSurface = Color(0xFF5A1E1A),
            onSurfaceVariant = Color(0xFF7D554B),
            secondaryContainer = Color(0xFFF0E0D6),
            onSecondaryContainer = Color(0xFF800000),
            outlineVariant = Color(0xFFB5948A)
        )
    }
    val isGreenIsland = cardTheme == ShareCardTheme.GREEN_ISLAND
    val isWebClassic = cardTheme == ShareCardTheme.WEB_CLASSIC
    MaterialTheme(colorScheme = palette) {
        CompositionLocalProvider(
            LocalDicePreset provides dicePreset,
            LocalDiceRuleMenu provides {},
            com.mioo.dao.ui.theme.LocalReadingCardStyles provides if (isGreenIsland || isWebClassic) null else com.mioo.dao.ui.theme.LocalReadingCardStyles.current
        ) {
            // Keep only the card; the rounded corners remain transparent in the PNG.
            Column(modifier) {
                Surface(
                    shape = RoundedCornerShape((56f / 3f).dp),
                    color = palette.surface,
                    border = when {
                        isGreenIsland -> BorderStroke(1.dp, Color(0xFFCCE3D0))
                        isWebClassic -> BorderStroke(1.dp, Color(0xFFD9BFB7))
                        else -> null
                    }
                ) {
                    Column(Modifier.fillMaxWidth().padding((64f / 3f).dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ShareTag(boardName, 11f)
                            Spacer(Modifier.width(8.dp))
                            Text(title.takeUnless { it == "无标题" }.orEmpty(),
                                fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text("No.$threadId", style = shareMeta(11.5f),
                                color = palette.onSurfaceVariant.copy(alpha = 0.55f), maxLines = 1, softWrap = false)
                        }
                        Spacer(Modifier.height(12.dp))
                        ShareDivider()
                        Spacer(Modifier.height(14.dp))
                        val dark = palette.surface.luminance() < 0.5f
                        val selectedIds = selectedPosts.map { it.id }.toSet()
                        selectedPosts.forEachIndexed { index, post ->
                            if (index > 0) {
                                Spacer(Modifier.height(14.dp)); ShareDivider(); Spacer(Modifier.height(14.dp))
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                // Reserve the unweighted right-hand ID before measuring this flexible group.
                                Row(Modifier.weight(1f).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.height(22.dp)
                                        .background(
                                            when {
                                                isGreenIsland -> Color(0xFFE3F0E5)
                                                isWebClassic -> Color(0xFFF0E0D6)
                                                dark -> Color(0xFF23262F)
                                                else -> Color(0xFFEFF1F5)
                                            },
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                                        Text(if (hideCookie) "匿名岛民" else post.userId,
                                            color = when {
                                                isGreenIsland -> Color(0xFF2A5B36)
                                                isWebClassic -> Color(0xFF6E241C)
                                                else -> Color.Unspecified
                                            },
                                            style = shareMeta(11.5f).copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1, softWrap = false)
                                    }
                                    if (post.isPo) {
                                        Spacer(Modifier.width(4.dp))
                                        Box(Modifier.height(22.dp).background(palette.secondaryContainer, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                                            Text("PO", fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                                                color = palette.onSecondaryContainer, maxLines = 1)
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(formatReadingTime(post.createdAt), style = shareMeta(11.5f),
                                        modifier = Modifier.weight(1f, fill = false),
                                        softWrap = false,
                                        color = palette.onSurfaceVariant.copy(alpha = 0.55f), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                Text("#${post.id}", style = shareMeta(11.5f), maxLines = 1, softWrap = false,
                                    color = palette.onSurfaceVariant.copy(alpha = 0.55f))
                            }
                            Spacer(Modifier.height(10.dp))
                            // Render the split stream in source order, including repeated references.
                            val blocks = shareContentBlocks(post, contextPosts, includeContext)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                blocks.forEach { block ->
                                    when (block) {
                                        is PostContentBlock.Text -> HtmlContent(block.html, {},
                                            style = TextStyle(fontSize = 15.sp, lineHeight = 23.5.sp,
                                                letterSpacing = 0.25.sp, fontWeight = FontWeight.Normal, color = palette.onSurface),
                                            enableGestures = false, modifier = Modifier.fillMaxWidth())
                                        is PostContentBlock.Quote -> {
                                            val upstream = block.quote
                                            if (upstream.id in selectedIds) {
                                                Text("↳ 回复 #${upstream.id}", style = shareMeta(11f), color = palette.onSurfaceVariant)
                                            } else {
                                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                                                    .background(
                                                        when {
                                                            isGreenIsland -> Color(0xFFE5F2E7)
                                                            isWebClassic -> Color(0xFFF0E0D6)
                                                            else -> palette.onSurface.copy(alpha = 0.04f)
                                                        },
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(10.dp)) {
                                                    Box(Modifier.width(3.dp).fillMaxHeight()
                                                        .background(
                                                            when {
                                                                isGreenIsland -> Color(0xFF789922).copy(alpha = 0.9f)
                                                                isWebClassic -> Color(0xFF789922).copy(alpha = 0.9f)
                                                                else -> palette.primary.copy(alpha = 0.45f)
                                                            },
                                                            RoundedCornerShape(2.dp)
                                                        ))
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(Modifier.weight(1f)) {
                                                        Text("No.${upstream.id}", style = shareMeta(11f),
                                                            color = when {
                                                                isGreenIsland -> Color(0xFF5A7A1E)
                                                                isWebClassic -> Color(0xFF5C7817)
                                                                else -> palette.onSurfaceVariant
                                                            })
                                                        HtmlContent(trimShareQuote(upstream.content), {}, style = TextStyle(fontSize = 13.sp,
                                                            lineHeight = 19.sp, color = palette.onSurface.copy(alpha = 0.75f)),
                                                            maxLines = 4, overflow = TextOverflow.Ellipsis, enableGestures = false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            imageBitmaps[post.id]?.let { bitmap ->
                                Spacer(Modifier.height(10.dp))
                                BoxWithConstraints(Modifier.fillMaxWidth()) {
                                    val height = (maxWidth.value * bitmap.height / bitmap.width).coerceAtMost(600f).dp
                                    val shape = RoundedCornerShape(10.dp)
                                    Image(bitmap, "No.${post.id} 附图", contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(height).clip(shape)
                                            .border(0.5.dp, palette.onSurface.copy(alpha = 0.08f), shape))
                                }
                            }
                        }
                        if (showBranding) {
                            Spacer(Modifier.height(16.dp)); ShareDivider(); Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("喵岛 MiooDao", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        color = when {
                                            isGreenIsland -> Color(0xFF2E7D32)
                                            isWebClassic -> Color(0xFF800000)
                                            else -> palette.onSurface.copy(alpha = 0.85f)
                                        })
                                    Text("X岛揭示板 · 扫码直达原串", fontSize = 11.sp,
                                        color = palette.onSurfaceVariant.copy(alpha = 0.6f))
                                }
                                if (qrBitmap != null) Image(qrBitmap, "原串二维码",
                                    modifier = Modifier.size(54.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun ShareTag(text: String, size: Float) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.height(22.dp).background(scheme.secondaryContainer, RoundedCornerShape(6.dp))
        .padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = size.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, color = scheme.onSecondaryContainer)
    }
}

@Composable private fun ShareDivider() = Divider(thickness = 0.5.dp,
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

private fun shareMeta(size: Float) = TextStyle(fontSize = size.sp, lineHeight = 16.sp,
    fontFeatureSettings = "tnum", fontWeight = FontWeight.Normal)
