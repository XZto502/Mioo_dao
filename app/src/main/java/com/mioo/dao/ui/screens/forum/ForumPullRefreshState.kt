package com.mioo.dao.ui.screens.forum

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CancellationException

/**
 * Pull-to-refresh state with Material 3 1.3 indicator backing.
 * Preserves interrupted-release cleanup and activation slop so cancelled return
 * animations never swallow subsequent upward list drags.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class ForumPullRefreshState(
    val positionalThreshold: Float,
    private val pullActivationSlopPx: Float = 0f
) {
    val indicatorState: PullToRefreshState = PullToRefreshState()

    private var distancePx by mutableFloatStateOf(0f)
    private var refreshingState by mutableStateOf(false)
    private var releasingToken: Any? = null
    private var pendingDownPull = 0f

    val progress: Float
        get() = if (positionalThreshold > 0f) distancePx / positionalThreshold else 0f

    val isRefreshing: Boolean
        get() = refreshingState

    val verticalOffset: Float
        get() = if (refreshingState) positionalThreshold else distancePx

    fun startRefresh() {
        pendingDownPull = 0f
        releasingToken = null
        refreshingState = true
        distancePx = positionalThreshold
    }

    fun endRefresh() {
        pendingDownPull = 0f
        releasingToken = null
        refreshingState = false
        distancePx = 0f
    }

    private fun prepareForDrag(source: NestedScrollSource) {
        if (source == NestedScrollSource.UserInput && releasingToken != null && !refreshingState) {
            releasingToken = null
            pendingDownPull = 0f
            distancePx = 0f
        }
    }

    var nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            prepareForDrag(source)
            if (available.y < 0f) {
                pendingDownPull = 0f
                if (!refreshingState && distancePx > 0f) {
                    val consumedY = maxOf(available.y, -distancePx)
                    distancePx += consumedY
                    return Offset(0f, consumedY)
                }
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            prepareForDrag(source)
            if (source == NestedScrollSource.UserInput && available.y > 0f && !refreshingState) {
                if (distancePx == 0f && pullActivationSlopPx > 0f) {
                    pendingDownPull += available.y
                    if (pendingDownPull <= pullActivationSlopPx) {
                        return Offset.Zero
                    }
                    val excess = pendingDownPull - pullActivationSlopPx
                    pendingDownPull = 0f
                    distancePx = excess * 0.5f
                    return Offset(0f, available.y)
                }
                distancePx += available.y * 0.5f
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            pendingDownPull = 0f
            if (refreshingState || distancePx <= 0f) {
                return Velocity.Zero
            }
            if (distancePx >= positionalThreshold) {
                releasingToken = null
                refreshingState = true
                distancePx = positionalThreshold
                return available
            }
            val token = Any()
            releasingToken = token
            return try {
                Animatable(distancePx).animateTo(0f) {
                    if (releasingToken === token) {
                        distancePx = value
                    }
                }
                if (releasingToken === token) {
                    distancePx = 0f
                }
                Velocity.Zero
            } catch (cancelled: CancellationException) {
                if (releasingToken === token) {
                    distancePx = 0f
                }
                throw cancelled
            } finally {
                if (releasingToken === token) {
                    releasingToken = null
                }
            }
        }
    }
}
