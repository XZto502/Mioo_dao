package com.mioo.dao.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.DaoTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.readingMetaStyle
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.readingTitleStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val PoBadgeShape = RoundedCornerShape(4.dp)
internal val PoBadgeHorizontalPadding = 4.5.dp
internal val PoBadgeVerticalPadding = 1.dp

@Composable
internal fun ReadingIdentity(post: PostData, modifier: Modifier = Modifier) {
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val identityColoredStyle = if (sharedStyles != null) {
        when {
            post.isAdmin -> sharedStyles.identityAdminColoredStyle
            post.isPo -> sharedStyles.identityPoColoredStyle
            else -> sharedStyles.identityNormalColoredStyle
        }
    } else {
        val colors = MaterialTheme.colorScheme
        val isBoldIdentity = post.isPo || post.isAdmin
        val baseBodyMedium = MaterialTheme.typography.bodyMedium
        val c = when {
            post.isAdmin -> DaoTheme.colors.admin
            post.isPo -> colors.onSurface
            else -> colors.onSurfaceVariant.copy(alpha = 0.82f)
        }
        remember(baseBodyMedium, isBoldIdentity, c) {
            val weight = if (isBoldIdentity) FontWeight.Bold else FontWeight.Medium
            baseBodyMedium.copy(
                fontSize = (12f * baseBodyMedium.fontSize.value / 14f).sp,
                lineHeight = (16f * baseBodyMedium.lineHeight.value / 20f).sp,
                fontWeight = weight,
                letterSpacing = 0.3.sp,
                color = c
            )
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            text = post.userId,
            style = identityColoredStyle,
            maxLines = 1,
            softWrap = false
        )
        if (post.isPo) {
            val poBg = sharedStyles?.poBadgeBgColor ?: MaterialTheme.colorScheme.secondaryContainer
            val poBadgeColoredStyle = sharedStyles?.poBadgeColoredStyle ?: run {
                val baseBodyMedium = MaterialTheme.typography.bodyMedium
                val c = MaterialTheme.colorScheme.onSecondaryContainer
                remember(baseBodyMedium, c) {
                    baseBodyMedium.copy(
                        fontSize = 11.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                        color = c
                    )
                }
            }
            val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
            BasicText(
                text = "PO",
                style = poBadgeColoredStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 5.dp)
                    .background(poBg, if (isMiuix) MiuixCardShapes.radius6 else PoBadgeShape)
                    .padding(
                        horizontal = if (isMiuix) 5.5.dp else PoBadgeHorizontalPadding,
                        vertical = if (isMiuix) 1.5.dp else PoBadgeVerticalPadding
                    )
            )
        }
        if (post.isAdmin) ReadingRoleBadge("ADMIN")
        if (post.isSage) ReadingRoleBadge("SAGE")
    }
}

@Composable
private fun ReadingRoleBadge(
    label: String,
    container: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    content: Color = MaterialTheme.colorScheme.primary
) {
    ReadingPill(label, Modifier.padding(start = 4.dp), container, content)
}

@Composable
fun ReadingPill(
    text: String, modifier: Modifier = Modifier,
    container: Color = Color.Unspecified,
    content: Color = Color.Unspecified,
    maxWidth: Int = 92
) {
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val resolvedContainer: Color
    val pillColoredStyle: androidx.compose.ui.text.TextStyle
    if (container == Color.Unspecified && content == Color.Unspecified && sharedStyles != null) {
        resolvedContainer = sharedStyles.pillDefaultContainerColor
        pillColoredStyle = sharedStyles.pillDefaultColoredStyle
    } else {
        resolvedContainer = if (container != Color.Unspecified) {
            container
        } else if (isMiuix) {
            MiuixTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        }
        val resolvedContent = if (content != Color.Unspecified) {
            content
        } else if (isMiuix) {
            MiuixTheme.colorScheme.onSurfaceVariantSummary
        } else {
            MaterialTheme.colorScheme.primary
        }
        val pillStyle = sharedStyles?.pillStyle ?: run {
            val baseBodyMedium = MaterialTheme.typography.bodyMedium
            remember(baseBodyMedium) {
                baseBodyMedium.copy(
                    fontSize = (10.5f * baseBodyMedium.fontSize.value / 14f).sp,
                    lineHeight = (14f * baseBodyMedium.lineHeight.value / 20f).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp
                )
            }
        }
        pillColoredStyle = remember(pillStyle, resolvedContent) {
            pillStyle.copy(color = resolvedContent)
        }
    }
    Box(
        modifier = modifier.background(
            resolvedContainer,
            if (isMiuix) MiuixCardShapes.radius6 else MaterialTheme.shapes.extraSmall
        )
    ) {
        BasicText(
            text = text,
            modifier = Modifier.widthIn(max = maxWidth.dp).padding(
                horizontal = if (isMiuix) 7.dp else 6.dp,
                vertical = if (isMiuix) 2.5.dp else 2.dp
            ),
            style = pillColoredStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun hasReadingPostSubject(post: PostData): Boolean = post.hasSubject

/**
 * Title and non-default signature sit under the cookie header and above the body.
 * Default placeholders（无标题 / 无名氏）stay hidden. A long name wraps on its own line.
 */
@Composable
internal fun ReadingPostSubject(post: PostData) {
    val title = post.displayTitle
    val name = post.displayUserName
    val hasTitle = title.isNotEmpty()
    val hasName = name.isNotEmpty()
    if (!hasTitle && !hasName) {
        Spacer(Modifier.height(10.dp))
        return
    }
    if (!hasTitle) {
        Spacer(Modifier.height(2.dp))
    }
    val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    if (hasTitle) {
        if (isMiuix) Spacer(Modifier.height(4.dp))
        val titleStyle = sharedStyles?.subjectTitleColoredStyle ?: run {
            val baseBodyMedium = MaterialTheme.typography.bodyMedium
            val titleColor = if (isMiuix) MiuixTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurface
            remember(baseBodyMedium, isMiuix, titleColor) {
                baseBodyMedium.copy(
                    fontSize = if (isMiuix) 16.5.sp else 15.5.sp,
                    lineHeight = if (isMiuix) 22.sp else 21.sp,
                    letterSpacing = if (isMiuix) (-0.15).sp else 0.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
            }
        }
        BasicText(
            text = title,
            style = titleStyle
        )
    }
    if (hasName) {
        if (hasTitle) Spacer(Modifier.height(2.dp))
        val nameStyle = sharedStyles?.subjectNameColoredStyle ?: run {
            val baseBodyMedium = MaterialTheme.typography.bodyMedium
            val nameColor = if (isMiuix) MiuixTheme.colorScheme.onSurfaceVariantSummary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
            remember(baseBodyMedium, isMiuix, nameColor) {
                baseBodyMedium.copy(
                    fontSize = if (isMiuix) 12.5.sp else 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Normal,
                    color = nameColor
                )
            }
        }
        BasicText(
            text = name,
            style = nameStyle
        )
    }
    Spacer(Modifier.height(if (isMiuix) 7.dp else 8.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReadingPostHeader(
    post: PostData,
    onNumberClick: (() -> Unit)? = null,
    forumName: String? = null,
    modifier: Modifier = Modifier,
    onNumberLongClick: (() -> Unit)? = null,
    headerBadges: (@Composable RowScope.() -> Unit)? = null
) {
    val quoteOnClick = onNumberClick
    val numberModifier = if (quoteOnClick != null) {
        if (onNumberLongClick != null) {
            Modifier.combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = quoteOnClick,
                onLongClick = onNumberLongClick
            )
        } else {
            val clipboard = LocalClipboardManager.current
            val context = LocalContext.current
            val haptics = LocalHapticFeedback.current
            val onNumberTap = remember(quoteOnClick, haptics) {
                {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    quoteOnClick()
                }
            }
            val onNumberLongTap = remember(post.numberLabel, clipboard, context, haptics) {
                {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val copiedNo = post.numberLabel
                    com.mioo.dao.MainActivity.markInternalClipboardCopy(copiedNo)
                    clipboard.setText(AnnotatedString(copiedNo))
                    android.widget.Toast.makeText(context, "串号已复制", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            Modifier.combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = onNumberTap,
                onLongClick = onNumberLongTap
            )
        }
    } else Modifier
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Both identity and number are measured at natural width. Only the clock
        // region may shrink; a long date must never turn an Admin ID into "A…".
        ReadingIdentity(post)
        if (!forumName.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            ReadingPill(forumName)
        }
        val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
        val metaColoredStyle = sharedStyles?.metaColoredStyle ?: run {
            val baseMetaStyle = readingMetaStyle()
            val c = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            remember(baseMetaStyle, c) { baseMetaStyle.copy(fontWeight = FontWeight.Normal, color = c) }
        }
        val headerTime = remember(post.createdAt) { formatReadingHeaderTime(post.createdAt) }
        BasicText(
            text = headerTime,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = metaColoredStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        BasicText(
            text = post.numberLabel,
            modifier = numberModifier,
            style = metaColoredStyle,
            maxLines = 1,
            softWrap = false
        )
        if (headerBadges != null) {
            Spacer(Modifier.width(6.dp))
            headerBadges()
        }
    }
}
