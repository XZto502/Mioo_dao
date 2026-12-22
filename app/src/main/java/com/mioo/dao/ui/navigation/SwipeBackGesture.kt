package com.mioo.dao.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.mioo.dao.data.model.SwipeBackDirection
import kotlin.math.abs

/**
 * Reference-counted blocker allowing in-window overlays or gesture-heavy modes
 * to suspend page-level swipe-back without triggering recompositions.
 */
class PageSwipeBackBlocker {
    private val activeTokens = mutableSetOf<Any>()

    val isBlocked: Boolean
        get() = activeTokens.isNotEmpty()

    fun add(token: Any) {
        activeTokens.add(token)
    }

    fun remove(token: Any) {
        activeTokens.remove(token)
    }
}

val LocalPageSwipeBackBlocker = staticCompositionLocalOf<PageSwipeBackBlocker?> { null }

@Composable
fun BlockPageSwipeBack(enabled: Boolean = true) {
    val blocker = LocalPageSwipeBackBlocker.current
    val token = remember { Any() }
    DisposableEffect(blocker, enabled) {
        if (enabled && blocker != null) {
            blocker.add(token)
            onDispose { blocker.remove(token) }
        } else {
            onDispose { }
        }
    }
}

/**
 * Axis- and direction-locking helper for in-page swipe-back gestures.
 *
 * Uses a `1.15 * slop` claim threshold so horizontal children (`LazyRow`,
 * `horizontalScroll`, `OutlinedTextField`, `Slider`) running at `1.0 * slop`
 * win on `PointerEventPass.Main`, while deliberate horizontal thumb swipes
 * still claim cleanly before reading lists' `0.65 * slop` vertical drag.
 */
internal class PageSwipeBackIntent(
    private val slop: Float,
    private val direction: SwipeBackDirection
) {
    enum class Result { WAIT, REJECT, CLAIM_RIGHT, CLAIM_LEFT }

    private var x = 0f
    private var y = 0f

    val totalDx: Float get() = x
    val claimThresholdPx: Float get() = slop * 1.15f

    fun add(dx: Float, dy: Float): Result {
        x += dx
        y += dy
        val ax = abs(x)
        val ay = abs(y)
        val rejectSlop = slop * 0.95f
        val maxVerticalDrift = slop * 1.35f
        return when {
            (ay > rejectSlop && ay >= ax) || ay > maxVerticalDrift -> Result.REJECT
            direction == SwipeBackDirection.RIGHT && x < -rejectSlop -> Result.REJECT
            direction == SwipeBackDirection.LEFT && x > rejectSlop -> Result.REJECT
            ax > claimThresholdPx && ax > ay * 1.6f -> when {
                x > 0f && (direction == SwipeBackDirection.RIGHT || direction == SwipeBackDirection.BOTH) ->
                    Result.CLAIM_RIGHT
                x < 0f && (direction == SwipeBackDirection.LEFT || direction == SwipeBackDirection.BOTH) ->
                    Result.CLAIM_LEFT
                else -> Result.REJECT
            }
            else -> Result.WAIT
        }
    }
}

internal fun computeSwipeBackLayerProgress(
    startProgress: Float,
    dragOffsetPx: Float,
    pageWidthPx: Float
): Float {
    val width = pageWidthPx.coerceAtLeast(1f)
    val fraction = (dragOffsetPx / width).coerceIn(0f, 1f)
    return (startProgress.coerceIn(0f, 1f) * (1f - fraction)).coerceIn(0f, 1f)
}

internal fun shouldCommitSwipeBack(
    dragOffsetPx: Float,
    pageWidthPx: Float,
    signedVelocityPxPerSec: Float,
    density: Float
): Boolean {
    val width = pageWidthPx.coerceAtLeast(1f)
    val safeDensity = density.coerceAtLeast(1f)
    val fraction = (dragOffsetPx / width).coerceIn(0f, 1f)
    val velocityDpPerSec = signedVelocityPxPerSec / safeDensity
    if (velocityDpPerSec <= -240f) return false
    if (velocityDpPerSec >= 360f && fraction >= 0.08f) return true
    return fraction >= 0.28f
}

internal fun swipeBackFinishDurationMs(
    remainingProgress: Float,
    signedVelocityPxPerSec: Float,
    pageWidthPx: Float
): Int {
    val base = predictiveBackFinishDurationMs(remainingProgress)
    val width = pageWidthPx.coerceAtLeast(1f)
    val remainingPx = width * remainingProgress.coerceIn(0f, 1f)
    if (signedVelocityPxPerSec <= 1f || remainingPx <= 1f) return base
    val kinematicMs = ((remainingPx / signedVelocityPxPerSec) * 1000f * 1.15f).toInt()
    return minOf(base, kinematicMs).coerceIn(65, 220)
}
