package com.mioo.dao.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.luminance
import com.mioo.dao.ui.theme.readingQuoteStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.ui.theme.readingBodyStyle
import com.mioo.dao.ui.theme.readingMetaStyle
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.rememberPressScale

private val ReplyCardDefaultShape = RoundedCornerShape(16.dp)
private val QuoteBoxShape = RoundedCornerShape(8.dp)
private val QuotePoBadgeShape = RoundedCornerShape(4.dp)

sealed interface PostContentBlock {
    data class Text(val html: String) : PostContentBlock
    data class Quote(val quote: PostData) : PostContentBlock
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReplyCard(
    postData: PostData,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onCardClick: () -> Unit,
    onCardLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    quotedPosts: StablePostList = StablePostList(emptyList()),
    onViewThreadClick: (String) -> Unit = {},
    currentThreadId: String? = null,
    /** Dense reply lists skip press-scale to cut animateFloatAsState work. */
    enablePressScale: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = ReplyCardDefaultShape,
    onNumberClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val border = sharedStyles?.cardBorder ?: readingCardBorder()
    val cardBg = sharedStyles?.cardColor ?: readingCardColor()
    val styledModifier = modifier
        .fillMaxWidth()
        .background(cardBg, shape)
        .let { if (border != null) it.border(border, shape) else it }
    // Do not call rememberPressScale when disabled — it still subscribes to press + animateFloat.
    val cardModifier = if (enablePressScale) {
        val pressScale = rememberPressScale(
            interactionSource = interactionSource,
            pressedScale = MiooMotion.ScaleCardPress,
            enabled = true
        )
        styledModifier
            .graphicsPressScale(pressScale)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCardClick,
                onLongClick = onCardLongClick
            )
    } else {
        styledModifier
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCardClick,
                onLongClick = onCardLongClick
            )
    }
    Box(modifier = cardModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            ReadingPostHeader(postData, onNumberClick)

            ReadingPostSubject(postData)

            // Cached pure split — avoids re-running regex on every unrelated recompose
            val contentBlocks = remember(postData.content, quotedPosts) {
                ContentBlockSplitter.split(postData.content, quotedPosts.list)
            }

            val bodyStyle = sharedStyles?.bodyMediumStyle ?: run {
                val baseBodyStyle = readingBodyStyle()
                remember(baseBodyStyle) { baseBodyStyle.copy(fontWeight = FontWeight.Medium) }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                contentBlocks.forEach { block ->
                    when (block) {
                        is PostContentBlock.Text -> {
                            HtmlContent(
                                html = block.html,
                                onQuoteClick = onQuoteClick,
                                style = bodyStyle,
                                modifier = Modifier.fillMaxWidth(),
                                onTextClick = onCardClick,
                                onLongClick = onCardLongClick,
                                parentHandlesPlainGestures = true
                            )
                        }
                        is PostContentBlock.Quote -> {
                            val quoteColor = MaterialTheme.colorScheme.primary
                            QuotedPostBox(
                                quote = block.quote,
                                quoteColor = quoteColor,
                                onQuoteClick = onQuoteClick,
                                onImageClick = onImageClick,
                                onViewThreadClick = onViewThreadClick,
                                onLongClick = onCardLongClick,
                                currentThreadId = currentThreadId
                            )
                        }
                    }
                }
            }

            // Attached Image Thumbnail
            postData.imageUrl?.let { imageUrl ->
                Spacer(modifier = Modifier.height(10.dp))
                val thumbInteraction = remember { MutableInteractionSource() }
                val onThumbClick = remember(imageUrl, onImageClick) { { onImageClick(imageUrl) } }
                ListThumbAsyncImage(
                    imageUrl,
                    "回复附图",
                    preserveRatio = true,
                    previewMaxSize = 100.dp,
                    modifier = Modifier.clickable(
                        interactionSource = thumbInteraction,
                        indication = null,
                        onClick = onThumbClick
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuotedPostBox(
    quote: PostData,
    quoteColor: Color,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onViewThreadClick: (String) -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    currentThreadId: String? = null
) {
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val quoteBg = sharedStyles?.quoteBg ?: run {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        remember(onSurfaceColor, isDark) {
            onSurfaceColor.copy(alpha = if (isDark) 0.05f else 0.035f)
        }
    }
    val quoteInteraction = remember { MutableInteractionSource() }
    val onQuoteBoxClick = remember(quote.id, onQuoteClick) { { onQuoteClick(quote.id) } }
    val stripeColor = sharedStyles?.quoteStripeColor ?: run {
        val primaryColor = MaterialTheme.colorScheme.primary
        remember(primaryColor) { primaryColor.copy(alpha = 0.40f) }
    }
    val noStyle = sharedStyles?.quoteNoStyle ?: run {
        val baseNoStyle = readingTextStyle(11f, 16f)
        remember(baseNoStyle) { baseNoStyle.copy(fontFeatureSettings = "tnum") }
    }
    val idStyle = if (sharedStyles != null) {
        if (quote.isAdmin || quote.isPo) sharedStyles.quoteIdBoldStyle else sharedStyles.quoteIdNormalStyle
    } else {
        val idWeight = if (quote.isAdmin || quote.isPo) FontWeight.SemiBold else FontWeight.Medium
        readingTextStyle(11f, 16f, idWeight)
    }
    val poStyle = sharedStyles?.quotePoBadgeStyle ?: run {
        val basePoStyle = readingTextStyle(10f, 10f, FontWeight.Bold)
        remember(basePoStyle) {
            basePoStyle.copy(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false))
        }
    }
    val quoteBodyStyle = sharedStyles?.quoteBodyStyle ?: readingQuoteStyle()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(quoteBg, QuoteBoxShape)
            .combinedClickable(
                interactionSource = quoteInteraction,
                indication = null,
                onClick = onQuoteBoxClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                .drawBehind {
                    val width = 2.5.dp.toPx()
                    drawRoundRect(
                        color = stripeColor,
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(width / 2)
                    )
                }
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 11.5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No.${quote.id}",
                        style = noStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        maxLines = 1
                    )
                    if (quote.userId.isNotBlank()) {
                        Text(
                            text = quote.userId,
                            style = idStyle,
                            color = when {
                                quote.isAdmin -> com.mioo.dao.ui.theme.DaoTheme.colors.admin
                                quote.isPo -> onSurfaceColor
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (quote.isPo) {
                        Text(
                            text = "PO",
                            style = poStyle,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.secondaryContainer, QuotePoBadgeShape)
                                .padding(horizontal = 4.5.dp, vertical = 1.dp)
                        )
                    }
                }
                val previewContent = remember(quote.content) {
                    quote.content.replace(TRAILING_QUOTE_BREAKS_REGEX, "")
                }
                if (previewContent.isBlank()) Text("（图片或空内容）", style = quoteBodyStyle)
                else HtmlContent(html = previewContent, onQuoteClick = {}, style = quoteBodyStyle,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, enableGestures = false, compactBlankLines = true, trimOuterWhitespace = true)
            }
        }
    }
}

private val TRAILING_QUOTE_BREAKS_REGEX = Regex("(?i)(?:\\s|<br\\s*/?>|&nbsp;)+$")
private val QUOTE_BR_REGEX = Regex("(?i)<br\\s*/?>")
private val QUOTE_TAG_REGEX = Regex("<[^>]*>")
private val QUOTE_WS_REGEX = Regex("\\s+")

/** 引用卡片收起态的一行纯文本预览：去 HTML 标签/实体、压空白、截断。 */
private fun quotePreviewPlain(html: String): String {
    val plain = html
        .replace(QUOTE_BR_REGEX, " ")
        .replace(QUOTE_TAG_REGEX, "")
        .replace("&gt;", ">")
        .replace("&lt;", "<")
        .replace("&quot;", "\"")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace(QUOTE_WS_REGEX, " ")
        .trim()
    return when {
        plain.isEmpty() -> "（图片或空内容）"
        plain.length > 50 -> plain.take(50) + "…"
        else -> plain
    }
}
