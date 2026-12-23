package com.mioo.dao.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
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
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.rememberPressScale
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalThreadCommentPainter = staticCompositionLocalOf<Painter?> { null }
private val ReplyPillShape = RoundedCornerShape(50)
private val ThreadCardDefaultShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThreadCard(
    postData: PostData,
    replyCount: Int,
    onThreadClick: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onImageClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** Truncate body in list for cheaper measure/layout on cold scroll. */
    contentMaxLines: Int = 8,
    compactPreviewBlankLines: Boolean = false,
    /** List cards let the parent Card handle gestures — skip HtmlContent pointerInput. */
    enableHtmlGestures: Boolean = false,
    /**
     * Dense lists: skip press-scale animation to cut per-row
     * animateFloatAsState / graphicsLayer cost during fling.
     */
    enablePressScale: Boolean = false,
    /** When false, skip thumbnail (cold-start: defer decode until list settles). */
    showImage: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = ThreadCardDefaultShape,
    onNumberClick: (() -> Unit)? = null,
    forumName: String? = null,
    showReplyCount: Boolean = true,
    headerBadges: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val inlineFreeCopy = LocalInlineFreeCopy.current
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val border = sharedStyles?.cardBorder ?: readingCardBorder()
    val cardBg = sharedStyles?.cardColor ?: readingCardColor()
    val bodyStyle = sharedStyles?.bodyMediumStyle ?: run {
        val baseBodyStyle = readingBodyStyle()
        remember(baseBodyStyle) { baseBodyStyle.copy(fontWeight = FontWeight.Medium) }
    }
    val styledModifier = if (shape === ThreadCardDefaultShape && isMiuix) {
        modifier
            .fillMaxWidth()
            .background(cardBg, MiuixCardShapes.radius16)
    } else if (shape === ThreadCardDefaultShape) {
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
    // Dense list default: skip press animation subscriptions entirely (enablePressScale=false)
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
                onClick = onThreadClick,
                onLongClick = onLongClick
            )
    } else {
        styledModifier
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = onThreadClick,
                onLongClick = onLongClick
            )
    }
    Column(
        modifier = cardModifier.padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        val effectiveNumberClick = if (inlineFreeCopy) null else onNumberClick
        if (hasReadingPostSubject(postData)) {
            ReadingPostHeader(postData, effectiveNumberClick, forumName, headerBadges = headerBadges)
            ReadingPostSubject(postData)
        } else {
            ReadingPostHeader(
                postData,
                effectiveNumberClick,
                forumName,
                modifier = Modifier.padding(bottom = 10.dp),
                headerBadges = headerBadges
            )
        }

            // HTML content — list mode skips gesture plumbing (card handles clicks)
            HtmlContent(
                html = postData.content,
                compactBlankLines = compactPreviewBlankLines,
                onQuoteClick = onQuoteClick,
                style = bodyStyle,
                modifier = Modifier.fillMaxWidth(),
                maxLines = if (inlineFreeCopy) Int.MAX_VALUE else contentMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextClick = onThreadClick,
                onLongClick = onLongClick,
                enableGestures = enableHtmlGestures,
                enableLinkClicksWhenGesturesDisabled = true,
                parentHandlesPlainGestures = true
            )

            // Attached Image Thumbnail (optional — off during cold first frames)
            postData.imageUrl?.let { imageUrl ->
                Spacer(modifier = Modifier.height(10.dp))
                if (showImage) {
                    val onThumbClick = remember(imageUrl, onImageClick) { { onImageClick(imageUrl) } }
                    ListThumbAsyncImage(
                        imageUrl,
                        "串附图",
                        preserveRatio = true,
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
                } else {
                    Spacer(Modifier.height(116.dp))
                }
            }

            if (showReplyCount) {
            Spacer(modifier = Modifier.height(if (isMiuix) 12.dp else 12.dp))

            // Footer Row (Reply Count)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isHotMiuix = isMiuix && replyCount >= 50
                val pillBackground = if (isMiuix) {
                    if (isHotMiuix) MiuixTheme.colorScheme.tertiaryContainer
                    else MiuixTheme.colorScheme.secondaryContainer
                } else {
                    sharedStyles?.replyPillBg
                        ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                }
                val pillContentColor = if (isMiuix) {
                    if (isHotMiuix) MiuixTheme.colorScheme.primary
                    else MiuixTheme.colorScheme.onSurfaceVariantSummary
                } else {
                    sharedStyles?.quoteLinkColor ?: MaterialTheme.colorScheme.primary
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(if (isMiuix) 24.dp else 22.dp)
                        .background(
                            pillBackground,
                            shape = if (isMiuix) MiuixCardShapes.radius8 else ReplyPillShape
                        )
                        .padding(
                            start = if (isMiuix) 8.5.dp else 8.dp,
                            end = if (isMiuix) 9.5.dp else 9.5.dp
                        )
                ) {
                    if (isMiuix) {
                        Icon(
                            imageVector = com.mioo.dao.ui.designsystem.HyperIcons.CommentBubble,
                            contentDescription = "回复数",
                            tint = pillContentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        val commentPainter = LocalThreadCommentPainter.current
                            ?: rememberVectorPainter(Icons.AutoMirrored.Outlined.Comment)
                        Icon(
                            painter = commentPainter,
                            contentDescription = "回复数",
                            tint = pillContentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    val replyBadgeStyle = sharedStyles?.replyBadgeStyle ?: run {
                        val baseLabelMedium = MaterialTheme.typography.labelMedium
                        remember(baseLabelMedium) {
                            baseLabelMedium.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        }
                    }
                    Text(
                        text = if (isMiuix) "$replyCount 条回复" else "$replyCount replies",
                        modifier = Modifier.offset(y = (-0.5).dp),
                        style = replyBadgeStyle,
                        color = pillContentColor
                    )
                }
            }
            }
        }
}
