package com.mioo.dao.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.mioo.dao.ui.theme.settingsItemStyle
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled

/**
 * 回复栏 / 举报对话框 / 发表新串共用的饼干选择器：40dp MD3 胶囊 + 自绘弹出菜单。
 * 弹出菜单锚定在仅包裹胶囊自身的 Box 上，收起动画播完才卸载 Popup。
 */
@Composable
fun CookieSelector(
    cookies: List<String>,
    selectedIndex: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val reducedMotion = isReducedMotionEnabled()
    val currentCookie = cookies.getOrNull(selectedIndex) ?: "选择饼干"
    val displayName = remember(currentCookie) { parseCookieName(currentCookie) }
    val displayText = if (displayName.length > 8) displayName.take(8) + "..." else displayName
    // 胶囊色不透明：透出下层文字的 alpha 色会在玻璃底栏上糊字
    val capsuleColor by animateColorAsState(
        targetValue = if (expanded) MaterialTheme.colorScheme.secondaryContainer
        else containerColor,
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "cookieCapsule"
    )
    val capsuleBorderColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        animationSpec = MiooMotion.colorTween(reducedMotion),
        label = "cookieCapsuleBorder"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else MiooMotion.tweenOut(MiooMotion.DurationPress),
        label = "cookieArrow"
    )

    Box {
        Surface(
            onClick = { onExpandedChange(true) },
            shape = CircleShape,
            color = capsuleColor,
            border = BorderStroke(1.dp, capsuleBorderColor),
            modifier = Modifier.height(40.dp)
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = null,
                    modifier = Modifier
                        .size(15.dp)
                        .rotate(arrowRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // 菜单挂载状态：收起动画播完才卸载 Popup（isIdle 前不能走 if）
        val menuState = remember { MutableTransitionState(false) }
        menuState.targetState = expanded
        if (menuState.currentState || menuState.targetState || !menuState.isIdle) {
            val density = LocalDensity.current
            val menuPositionProvider = remember(density) {
                CookieMenuPositionProvider(density, gap = 8.dp)
            }
            Popup(
                popupPositionProvider = menuPositionProvider,
                onDismissRequest = { onExpandedChange(false) },
                properties = PopupProperties(focusable = true)
            ) {
                AnimatedVisibility(
                    visibleState = menuState,
                    enter = scaleIn(
                        initialScale = if (reducedMotion) 1f else 0.97f,
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        transformOrigin = TransformOrigin(0f, 1f)
                    ) + fadeIn(tween(if (reducedMotion) 0 else 120)),
                    exit = scaleOut(
                        targetScale = if (reducedMotion) 1f else 0.98f,
                        animationSpec = tween(if (reducedMotion) 0 else 140),
                        transformOrigin = TransformOrigin(0f, 1f)
                    ) + fadeOut(tween(if (reducedMotion) 0 else 120))
                ) {
                    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val menuBgColor = if (isDark) Color(0xFF17191E) else Color(0xFFF6F7F9)
                    val menuBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = menuBgColor,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, menuBorderColor),
                        modifier = Modifier.widthIn(min = 148.dp, max = 220.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                // 四边等宽 8dp：自绘卡片没有 DropdownMenu 内置的
                                // DropdownMenuVerticalPadding，上下留白须自己给足，
                                // 否则选中胶囊会顶到大圆角卡片边缘
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (cookies.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "暂未添加饼干",
                                        style = settingsItemStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1
                                    )
                                }
                            } else {
                                cookies.forEachIndexed { index, cookie ->
                                    val isSelected = index == selectedIndex
                                    Surface(
                                        onClick = {
                                            onSelect(index)
                                            onExpandedChange(false)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            Color.Transparent
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = parseCookieName(cookie),
                                                style = settingsItemStyle(),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 饼干弹出菜单定位器：优先贴合胶囊上方固定 [gap] 间距，放不下再回退到胶囊下方固定 [gap] 间距，
 * 避免因底部安全区过大导致不同布局（半屏 / 全屏 / 带面板）间距不一致。
 */
internal class CookieMenuPositionProvider(
    private val density: Density,
    private val gap: Dp = 8.dp,
    private val edgeMargin: Dp = 8.dp
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val gapPx = with(density) { gap.roundToPx() }
        val marginPx = with(density) { edgeMargin.roundToPx() }
        val menuWidth = popupContentSize.width
        val menuHeight = popupContentSize.height

        val maxX = (windowSize.width - marginPx - menuWidth).coerceAtLeast(marginPx)
        val xCandidates = listOf(
            anchorBounds.left,
            anchorBounds.right - menuWidth
        )
        val x = xCandidates.firstOrNull { it >= marginPx && it + menuWidth <= windowSize.width - marginPx }
            ?: anchorBounds.left.coerceIn(marginPx, maxX)

        val minY = marginPx
        val maxY = (windowSize.height - marginPx - menuHeight).coerceAtLeast(minY)
        val aboveY = anchorBounds.top - menuHeight - gapPx
        val belowY = anchorBounds.bottom + gapPx
        val y = when {
            aboveY >= minY && aboveY <= maxY -> aboveY
            belowY >= minY && belowY <= maxY -> belowY
            anchorBounds.top >= windowSize.height - anchorBounds.bottom -> aboveY.coerceIn(minY, maxY)
            else -> belowY.coerceIn(minY, maxY)
        }

        return IntOffset(x, y)
    }
}

/**
 * Extract a human-readable display name from a cookie JSON string.
 * Returns the "name" field if available, otherwise falls back to "cookie" or "userhash".
 * Returns the raw cookie string if it's not valid JSON.
 */
internal fun parseCookieName(cookie: String): String {
    return try {
        if (cookie.startsWith("{")) {
            val json = org.json.JSONObject(cookie)
            var name = json.optString("name")
            if (name.isEmpty()) name = json.optString("cookie", "")
            if (name.isEmpty()) name = json.optString("userhash", cookie)
            name
        } else {
            cookie
        }
    } catch (_: Exception) {
        cookie
    }
}
