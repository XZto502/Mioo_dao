package com.mioo.dao.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

internal data class ElasticUnwindResult(
    val newOffsetPx: Float,
    val consumedYPx: Float
)

internal fun applyElasticOverscroll(
    currentOffsetPx: Float,
    deltaYPx: Float,
    maxOffsetPx: Float
): Float {
    if (maxOffsetPx <= 0f || deltaYPx == 0f) return currentOffsetPx
    val ratio = (abs(currentOffsetPx) / maxOffsetPx).coerceIn(0f, 1f)
    val resistance = (1f - ratio) * (1f - ratio) * 0.48f
    return (currentOffsetPx + deltaYPx * resistance).coerceIn(-maxOffsetPx, maxOffsetPx)
}

internal fun unwindElasticOverscroll(
    currentOffsetPx: Float,
    deltaYPx: Float
): ElasticUnwindResult {
    return when {
        currentOffsetPx > 0f && deltaYPx < 0f -> {
            val consumed = maxOf(deltaYPx, -currentOffsetPx)
            ElasticUnwindResult(currentOffsetPx + consumed, consumed)
        }
        currentOffsetPx < 0f && deltaYPx > 0f -> {
            val consumed = minOf(deltaYPx, -currentOffsetPx)
            ElasticUnwindResult(currentOffsetPx + consumed, consumed)
        }
        else -> ElasticUnwindResult(currentOffsetPx, 0f)
    }
}

internal fun computeFlingBouncePeak(
    velocityYPxPerSec: Float,
    minVelocityPxPerSec: Float,
    maxPeakPx: Float
): Float {
    if (abs(velocityYPxPerSec) < minVelocityPxPerSec || maxPeakPx <= 0f) return 0f
    val excess = abs(velocityYPxPerSec) - minVelocityPxPerSec
    val normalized = (excess / (excess + minVelocityPxPerSec * 8f)).coerceIn(0f, 1f)
    val magnitude = maxPeakPx * normalized
    return if (velocityYPxPerSec > 0f) magnitude else -magnitude
}

internal fun shouldAcceptEdgeDrag(
    consumedYPx: Float,
    availableYPx: Float,
    enableTop: Boolean,
    enableBottom: Boolean,
    canScrollBackward: Boolean,
    canScrollForward: Boolean
): Boolean {
    if (consumedYPx != 0f || abs(availableYPx) <= 0.5f) return false
    return (availableYPx > 0f && enableTop && !canScrollBackward) ||
        (availableYPx < 0f && enableBottom && !canScrollForward)
}

private class ElasticBounceState {
    var settleJob: Job? = null

    fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
    }
}

private val FlingImpactEasing = CubicBezierEasing(0.18f, 0.85f, 0.35f, 1f)

/**
 * Draw-only elastic edge overscroll bounce for lists.
 * Uses [drawWithContent] + [translate] instead of `graphicsLayer` so pointer coordinates
 * and `LazyColumn`'s `VelocityTracker` are never altered, and never swallows flings.
 */
@Composable
fun Modifier.elasticEdgeBounce(
    listState: LazyListState,
    enableTop: Boolean = true,
    enableBottom: Boolean = true,
    maxDragOffset: Dp = 76.dp,
    maxFlingPeak: Dp = 36.dp
): Modifier {
    if (isReducedMotionEnabled() || (!enableTop && !enableBottom)) return this
    val offsetPx = remember { mutableFloatStateOf(0f) }
    val bounceState = remember { ElasticBounceState() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxDragOffsetPx = with(density) { maxDragOffset.toPx() }
    val maxFlingPeakPx = with(density) { maxFlingPeak.toPx() }
    val minFlingVelocityPx = with(density) { 180.dp.toPx() }

    val connection = remember(
        listState,
        enableTop,
        enableBottom,
        maxDragOffsetPx,
        maxFlingPeakPx,
        minFlingVelocityPx
    ) {
        fun launchRebound() {
            bounceState.cancelSettle()
            val start = offsetPx.floatValue
            if (abs(start) <= 0.5f) {
                offsetPx.floatValue = 0f
                return
            }
            bounceState.settleJob = scope.launch {
                animate(
                    initialValue = start,
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 450f
                    )
                ) { value, _ ->
                    offsetPx.floatValue = value
                }
                offsetPx.floatValue = 0f
            }
        }

        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    val current = offsetPx.floatValue
                    if (current != 0f) {
                        bounceState.cancelSettle()
                        val result = unwindElasticOverscroll(current, available.y)
                        if (result.consumedYPx != 0f) {
                            offsetPx.floatValue = if (abs(result.newOffsetPx) < 0.5f) 0f else result.newOffsetPx
                            return Offset(0f, result.consumedYPx)
                        }
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput &&
                    shouldAcceptEdgeDrag(
                        consumedYPx = consumed.y,
                        availableYPx = available.y,
                        enableTop = enableTop,
                        enableBottom = enableBottom,
                        canScrollBackward = listState.canScrollBackward,
                        canScrollForward = listState.canScrollForward
                    )
                ) {
                    bounceState.cancelSettle()
                    offsetPx.floatValue = applyElasticOverscroll(
                        currentOffsetPx = offsetPx.floatValue,
                        deltaYPx = available.y,
                        maxOffsetPx = maxDragOffsetPx
                    )
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(offsetPx.floatValue) > 0.5f) {
                    launchRebound()
                } else if (offsetPx.floatValue != 0f) {
                    bounceState.cancelSettle()
                    offsetPx.floatValue = 0f
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (abs(offsetPx.floatValue) > 0.5f) {
                    launchRebound()
                } else if (
                    available.y != 0f &&
                    ((available.y > 0f && enableTop && !listState.canScrollBackward) ||
                        (available.y < 0f && enableBottom && !listState.canScrollForward))
                ) {
                    val peak = computeFlingBouncePeak(available.y, minFlingVelocityPx, maxFlingPeakPx)
                    if (peak != 0f) {
                        bounceState.cancelSettle()
                        bounceState.settleJob = scope.launch {
                            animate(
                                initialValue = 0f,
                                targetValue = peak,
                                animationSpec = tween(durationMillis = 85, easing = FlingImpactEasing)
                            ) { value, _ ->
                                offsetPx.floatValue = value
                            }
                            animate(
                                initialValue = offsetPx.floatValue,
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 420f
                                )
                            ) { value, _ ->
                                offsetPx.floatValue = value
                            }
                            offsetPx.floatValue = 0f
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    return this
        .nestedScroll(connection)
        .drawWithContent {
            val y = offsetPx.floatValue
            if (abs(y) > 0.25f) {
                clipRect {
                    translate(top = y) {
                        this@drawWithContent.drawContent()
                    }
                }
            } else {
                drawContent()
            }
        }
}
