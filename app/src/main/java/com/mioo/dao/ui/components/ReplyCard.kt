package com.mioo.dao.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.rememberPressScale

private val ReplyCardDefaultShape = RoundedCornerShape(16.dp)
private val QuotePoBadgeShape = RoundedCornerShape(4.dp)
private val NoOpQuoteClick: (String) -> Unit = {}

private class QuoteIdHolder(var id: String)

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
    onNumberClick: (() -> Unit)? = null,
    onNumberLongClick: (() -> Unit)? = null
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val inlineFreeCopy = LocalInlineFreeCopy.current
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val border = sharedStyles?.cardBorder ?: readingCardBorder()
    val cardBg = sharedStyles?.cardColor ?: readingCardColor()
    val styledModifier = if (shape === ReplyCardDefaultShape && isMiuix) {
        modifier
            .fillMaxWidth()
            .background(cardBg, MiuixCardShapes.radius16)
    } else if (shape === ReplyCardDefaultShape) {
        val borderColor = if (sharedStyles != null) {
            sharedStyles.cardBorderColor
        } else {
            (border?.brush as? SolidColor)?.value
        }
        modifier
            .fillMaxWidth()
            .drawBehind {
                val radius = CornerRadius(16.dp.toPx())
                drawRoundRect(color = cardBg, cornerRadius = radius)
                if (borderColor != null) {
                    drawRoundRect(
                        color = borderColor,
                        cornerRadius = radius,
                        style = Stroke(width = 0.5.dp.toPx())
                    )
                }
            }
    } else {
        modifier
            .fillMaxWidth()
            .background(cardBg, shape)
            .let { if (border != null) it.border(border, shape) else it }
    }
    // Do not call rememberPressScale when disabled — it still subscribes to press + animateFloat.
    val cardModifier = if (inlineFreeCopy) {
        styledModifier
    } else if (enablePressScale) {
        val interactionSource = remember { MutableInteractionSource() }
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
                interactionSource = null,
                indication = null,
                onClick = onCardClick,
                onLongClick = onCardLongClick
            )
    }
    Column(
        modifier = cardModifier.padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        val hasSubject = hasReadingPostSubject(postData)
        val effectiveNumberClick = if (inlineFreeCopy) null else onNumberClick
        val effectiveNumberLongClick = if (inlineFreeCopy) null else onNumberLongClick
        if (hasSubject) {
            ReadingPostHeader(postData, effectiveNumberClick, onNumberLongClick = effectiveNumberLongClick)
            ReadingPostSubject(postData)
        } else {
            ReadingPostHeader(
                postData,
                effectiveNumberClick,
                modifier = Modifier.padding(bottom = 10.dp),
                onNumberLongClick = effectiveNumberLongClick
            )
        }

        // Cached pure split — avoids re-running regex on every unrelated recompose
        val contentBlocks = remember(postData.content, quotedPosts) {
            ContentBlockSplitter.split(postData.content, quotedPosts.list)
        }

        val bodyStyle = sharedStyles?.bodyMediumStyle ?: run {
            val baseBodyStyle = readingBodyStyle()
            remember(baseBodyStyle) { baseBodyStyle.copy(fontWeight = FontWeight.Medium) }
        }
        val quoteColor = sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
        if (contentBlocks.size == 1) {
            when (val block = contentBlocks[0]) {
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
        } else if (contentBlocks.isNotEmpty()) {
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
        }

        // Attached Image Thumbnail
        postData.imageUrl?.let { imageUrl ->
            Spacer(modifier = Modifier.height(10.dp))
            val onThumbClick = remember(imageUrl, onImageClick) { { onImageClick(imageUrl) } }
            ListThumbAsyncImage(
                imageUrl,
                "回复附图",
                preserveRatio = true,
                previewMaxSize = 100.dp,
                modifier = if (inlineFreeCopy) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onThumbClick
                    )
                }
            )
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
    val quoteBg = sharedStyles?.quoteBg ?: run {
        val onSurfaceColor = MaterialTheme.colorScheme.onSurface
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        remember(onSurfaceColor, isDark) {
            onSurfaceColor.copy(alpha = if (isDark) 0.05f else 0.035f)
        }
    }
    val quoteIdHolder = remember { QuoteIdHolder(quote.id) }
    quoteIdHolder.id = quote.id
    val onQuoteBoxClick = remember(quoteIdHolder, onQuoteClick) { { onQuoteClick(quoteIdHolder.id) } }
    val stripeColor = sharedStyles?.quoteStripeColor ?: run {
        val primaryColor = MaterialTheme.colorScheme.primary
        remember(primaryColor) { primaryColor.copy(alpha = 0.40f) }
    }
    val noColoredStyle = sharedStyles?.quoteNoColoredStyle ?: run {
        val baseNoStyle = readingTextStyle(11f, 16f)
        val c = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        remember(baseNoStyle, c) { baseNoStyle.copy(fontFeatureSettings = "tnum", color = c) }
    }
    val idColoredStyle = if (sharedStyles != null) {
        when {
            quote.isAdmin -> sharedStyles.quoteIdAdminColoredStyle
            quote.isPo -> sharedStyles.quoteIdPoColoredStyle
            else -> sharedStyles.quoteIdNormalColoredStyle
        }
    } else {
        val idWeight = if (quote.isAdmin || quote.isPo) FontWeight.SemiBold else FontWeight.Medium
        val base = readingTextStyle(11f, 16f, idWeight)
        val c = when {
            quote.isAdmin -> DaoTheme.colors.admin
            quote.isPo -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        }
        remember(base, c) { base.copy(color = c) }
    }
    val poBadgeBg = sharedStyles?.quotePoBadgeBgColor ?: MaterialTheme.colorScheme.secondaryContainer
    val poColoredStyle = sharedStyles?.quotePoBadgeColoredStyle ?: run {
        val basePoStyle = readingTextStyle(10f, 10f, FontWeight.Bold)
        val c = MaterialTheme.colorScheme.onSecondaryContainer
        remember(basePoStyle, c) {
            basePoStyle.copy(
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                color = c
            )
        }
    }
    val quoteBodyStyle = sharedStyles?.quoteBodyStyle ?: readingQuoteStyle()
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val inlineFreeCopy = LocalInlineFreeCopy.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val cornerPx = if (isMiuix) 12.dp.toPx() else 8.dp.toPx()
                drawRoundRect(color = quoteBg, cornerRadius = CornerRadius(cornerPx))
                val hPad = 12.dp.toPx()
                val vPad = (if (isMiuix) 10.dp else 9.dp).toPx()
                val stripeW = (if (isMiuix) 3.dp else 2.5.dp).toPx()
                val stripeH = (size.height - vPad * 2f).coerceAtLeast(0f)
                if (stripeH > 0f) {
                    drawRoundRect(
                        color = stripeColor,
                        topLeft = Offset(hPad, vPad),
                        size = Size(stripeW, stripeH),
                        cornerRadius = CornerRadius(stripeW / 2f)
                    )
                }
            }
            .let {
                if (inlineFreeCopy) it else it.combinedClickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onQuoteBoxClick,
                    onLongClick = onLongClick
                )
            }
            .padding(
                start = if (isMiuix) 24.dp else 23.5.dp,
                top = if (isMiuix) 10.dp else 9.dp,
                end = 12.dp,
                bottom = if (isMiuix) 10.dp else 9.dp
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = quote.numberLabel,
                style = noColoredStyle,
                maxLines = 1
            )
            if (quote.userId.isNotBlank()) {
                BasicText(
                    text = quote.userId,
                    style = idColoredStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (quote.isPo) {
                BasicText(
                    text = "PO",
                    style = poColoredStyle,
                    maxLines = 1,
                    modifier = Modifier
                        .background(poBadgeBg, if (isMiuix) MiuixCardShapes.radius5 else QuotePoBadgeShape)
                        .padding(horizontal = if (isMiuix) 5.dp else 4.5.dp, vertical = 1.dp)
                )
            }
        }
        val previewContent = remember(quote.content) {
            trimQuotePreviewHtml(quote.content)
        }
        if (previewContent.isBlank()) BasicText("（图片或空内容）", style = quoteBodyStyle)
        else HtmlContent(
            html = previewContent,
            onQuoteClick = NoOpQuoteClick,
            style = quoteBodyStyle,
            isReference = true,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            enableGestures = false,
            compactBlankLines = true,
            trimOuterWhitespace = true
        )
    }
}

internal fun trimQuotePreviewHtml(html: String): String {
    var end = html.length
    while (end > 0) {
        val ch = html[end - 1]
        if (ch.isWhitespace()) {
            end--
            continue
        }
        if (ch == ';' && end >= 6 && html.regionMatches(end - 6, "&nbsp;", 0, 6, ignoreCase = true)) {
            end -= 6
            continue
        }
        if (ch == '>') {
            var pos = end - 2
            if (pos >= 0 && html[pos] == '/') pos--
            while (pos >= 0 && html[pos].isWhitespace()) pos--
            if (pos >= 2 &&
                (html[pos] == 'r' || html[pos] == 'R') &&
                (html[pos - 1] == 'b' || html[pos - 1] == 'B') &&
                html[pos - 2] == '<'
            ) {
                end = pos - 2
                continue
            }
        }
        break
    }
    return if (end == html.length) html else html.substring(0, end)
}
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
