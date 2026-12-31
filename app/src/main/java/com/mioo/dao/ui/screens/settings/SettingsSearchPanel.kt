package com.mioo.dao.ui.screens.settings

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.theme.CustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalCustomSurfaceTheme
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.theme.settingsDescriptionStyle
import com.mioo.dao.ui.theme.settingsItemStyle
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.utils.SmoothRoundedCornerShape

@Composable
private fun floatingSuggestionsBackground(isMiuix: Boolean): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (LocalCustomSurfaceTheme.current) {
        CustomSurfaceTheme.GREEN_ISLAND -> if (isDark) Color(0xFF1A281F) else Color(0xFFEDF5EE)
        CustomSurfaceTheme.WEB_CLASSIC -> if (isDark) Color(0xFF2B221E) else Color(0xFFECE0D8)
        CustomSurfaceTheme.NONE -> {
            if (isMiuix) MiuixTheme.colorScheme.surface
            else if (isDark) Color(0xFF17191E) else Color(0xFFF6F7F9)
        }
    }
}

@Composable
internal fun SettingsSearchSuggestionsPanel(
    visible: Boolean,
    query: String,
    matchedOptions: List<SettingsSearchMatch>,
    matchedEasterEggs: List<SettingsSearchEasterEgg>,
    activeHighlightOptionId: String?,
    reducedMotion: Boolean,
    onSelectOption: (SettingsSearchOption) -> Unit,
    onSelectEasterEgg: (SettingsSearchEasterEgg) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            fadeIn(MiooMotion.tweenOut(MiooMotion.DurationSmall)) +
                scaleIn(
                    initialScale = MiooMotion.ScaleEnterFrom,
                    animationSpec = MiooMotion.tweenOut(MiooMotion.DurationModal),
                    transformOrigin = TransformOrigin(0.5f, 0f)
                ) +
                slideInVertically(MiooMotion.tweenOut(MiooMotion.DurationModal)) { -it / 18 }
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            fadeOut(MiooMotion.tweenExit(MiooMotion.DurationExitFast)) +
                scaleOut(
                    targetScale = MiooMotion.ScaleExitTo,
                    animationSpec = MiooMotion.tweenExit(MiooMotion.DurationExitFast),
                    transformOrigin = TransformOrigin(0.5f, 0f)
                ) +
                slideOutVertically(MiooMotion.tweenExit(MiooMotion.DurationExitFast)) { -it / 24 }
        }
    ) {
        val isMiuix = LocalUiStyle.current == UiStyle.MIUIX
        val primaryColor = if (isMiuix) {
            MiuixTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        }
        val surfaceColor = floatingSuggestionsBackground(isMiuix)
        val cardShape = if (isMiuix) MiuixCardShapes.radius16 else RoundedCornerShape(18.dp)
        val iconBoxShape = remember(isMiuix) {
            if (isMiuix) SmoothRoundedCornerShape(10.dp) else RoundedCornerShape(10.dp)
        }
        val borderStroke = if (isMiuix) {
            BorderStroke(0.85.dp, MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.75f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f))
        }
        val dividerColor = if (isMiuix) {
            MiuixTheme.colorScheme.dividerLine
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f)
        }
        val titleColor = if (isMiuix) MiuixTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface
        val secondaryHintColor = if (isMiuix) {
            MiuixTheme.colorScheme.onSurfaceVariantSummary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        }
        val secondarySummaryColor = if (isMiuix) {
            MiuixTheme.colorScheme.onSurfaceVariantSummary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (matchedOptions.isEmpty() && matchedEasterEggs.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = surfaceColor,
                    shadowElevation = 6.dp,
                    border = borderStroke
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(primaryColor.copy(alpha = 0.10f), iconBoxShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = primaryColor
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "没有找到相关设置",
                                style = settingsItemStyle(),
                                color = titleColor
                            )
                            Text(
                                text = "试试搜索「字号」「饼干」「免打扰」或「缓存」",
                                style = settingsDescriptionStyle(),
                                color = secondaryHintColor
                            )
                        }
                    }
                }
            }

            if (matchedOptions.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = surfaceColor,
                    shadowElevation = 6.dp,
                    border = borderStroke
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "找到 ${matchedOptions.size} 项相关设置",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = secondarySummaryColor
                            )
                        }
                        if (isMiuix) {
                            MiuixHorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                        } else {
                            HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                        ) {
                            itemsIndexed(
                                items = matchedOptions,
                                key = { _, match -> match.option.id }
                            ) { index, match ->
                                val option = match.option
                                val displayTitle = option.displayTitle(isMiuix)
                                val selected = activeHighlightOptionId == option.id
                                val titleText = remember(displayTitle, query, primaryColor) {
                                    highlightSearchQuery(displayTitle, query, primaryColor)
                                }
                                val summaryText = remember(option.summary, query, primaryColor) {
                                    highlightSearchQuery(option.summary, query, primaryColor)
                                }
                                val showMatchedAlias = !match.matchedAlias.isNullOrBlank() &&
                                    !displayTitle.contains(query.trim(), ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (selected) primaryColor.copy(alpha = 0.08f)
                                            else Color.Transparent
                                        )
                                        .clickable { onSelectOption(option) }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(
                                                primaryColor.copy(alpha = 0.10f),
                                                iconBoxShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = option.iconKey.toImageVector(),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = primaryColor
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = titleText,
                                                style = settingsItemStyle(),
                                                color = titleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (isMiuix) MiuixTheme.colorScheme.secondaryContainer
                                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = option.sectionTitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMiuix) {
                                                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (option.summary.isNotBlank()) {
                                            Text(
                                                text = summaryText,
                                                style = settingsDescriptionStyle(),
                                                color = secondarySummaryColor,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (showMatchedAlias) {
                                            Text(
                                                text = "匹配关键词：${match.matchedAlias}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMiuix) primaryColor else primaryColor.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (isMiuix) {
                                            MiuixTheme.colorScheme.onSurfaceVariantActions
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        }
                                    )
                                }
                                if (index < matchedOptions.lastIndex) {
                                    if (isMiuix) {
                                        MiuixHorizontalDivider(
                                            modifier = Modifier.padding(start = 60.dp, end = 14.dp),
                                            thickness = 0.5.dp,
                                            color = dividerColor
                                        )
                                    } else {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 60.dp, end = 14.dp),
                                            thickness = 0.5.dp,
                                            color = dividerColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            matchedEasterEggs.forEach { egg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = surfaceColor,
                    shadowElevation = 6.dp,
                    border = borderStroke
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (egg.action == SettingsEasterEggAction.None) {
                                    Modifier
                                } else {
                                    Modifier.clickable { onSelectEasterEgg(egg) }
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = egg.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = titleColor
                            )
                            Box(
                                modifier = Modifier
                                    .clip(iconBoxShape)
                                    .background(
                                        if (isMiuix) MiuixTheme.colorScheme.secondaryContainer
                                        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "彩蛋",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMiuix) {
                                        MiuixTheme.colorScheme.onSecondaryVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }
                        Text(
                            text = egg.summary,
                            style = settingsDescriptionStyle(),
                            color = if (isMiuix) {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    egg.actionLabel?.let { label ->
                        Box(
                            modifier = Modifier
                                .clip(iconBoxShape)
                                .background(primaryColor.copy(alpha = 0.10f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = primaryColor
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

private fun highlightSearchQuery(
    text: String,
    query: String,
    highlightColor: Color
): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    val startIndex = text.indexOf(needle, ignoreCase = true)
    if (startIndex < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        addStyle(
            style = SpanStyle(
                color = highlightColor,
                fontWeight = FontWeight.SemiBold
            ),
            start = startIndex,
            end = startIndex + needle.length
        )
    }
}

private fun SettingsOptionIconKey.toImageVector(): ImageVector = when (this) {
    SettingsOptionIconKey.DARK_MODE -> Icons.Default.DarkMode
    SettingsOptionIconKey.PALETTE -> Icons.Default.Palette
    SettingsOptionIconKey.BLUR -> Icons.Default.BlurOn
    SettingsOptionIconKey.SCHEDULE -> Icons.Outlined.Schedule
    SettingsOptionIconKey.IMAGE -> Icons.Outlined.Image
    SettingsOptionIconKey.KAOMOJI -> Icons.Default.Mood
    SettingsOptionIconKey.READING -> Icons.Default.MenuBook
    SettingsOptionIconKey.FONT_SIZE -> Icons.Default.FormatSize
    SettingsOptionIconKey.LINE_HEIGHT -> Icons.Default.FormatLineSpacing
    SettingsOptionIconKey.FONT -> Icons.Default.FontDownload
    SettingsOptionIconKey.QUOTE -> Icons.Default.FormatQuote
    SettingsOptionIconKey.DICE -> Icons.Default.Casino
    SettingsOptionIconKey.COPY -> Icons.Default.ContentCopy
    SettingsOptionIconKey.COOKIE -> Icons.Default.Cookie
    SettingsOptionIconKey.DRAFT -> Icons.Default.Save
    SettingsOptionIconKey.TIMELINE_FILTER -> Icons.Outlined.FilterAlt
    SettingsOptionIconKey.BLOCK -> Icons.Default.Block
    SettingsOptionIconKey.FOLDER -> Icons.Outlined.Folder
    SettingsOptionIconKey.NOTIFY -> Icons.Outlined.Notifications
    SettingsOptionIconKey.WIDGET -> Icons.Outlined.Widgets
    SettingsOptionIconKey.SHARE -> Icons.Default.Share
    SettingsOptionIconKey.GESTURE -> Icons.Default.Gesture
    SettingsOptionIconKey.UPDATE -> Icons.Default.SystemUpdate
    SettingsOptionIconKey.LINK -> Icons.Default.Link
    SettingsOptionIconKey.NETWORK -> Icons.Default.Wifi
    SettingsOptionIconKey.DIAGNOSTICS -> Icons.Default.NetworkCheck
    SettingsOptionIconKey.DATA_SAVER -> Icons.Default.CloudOff
    SettingsOptionIconKey.BACKUP -> Icons.Default.Backup
    SettingsOptionIconKey.OFFLINE -> Icons.Default.Save
    SettingsOptionIconKey.INFO -> Icons.Default.Info
}
