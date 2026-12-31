package com.mioo.dao.ui.components

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf

enum class VolumeKeyAction {
    NEXT_PAGE,
    PREVIOUS_PAGE
}

class VolumeKeyDispatcher(
    private val repeatThrottleMs: Long = 220L
) {
    private data class Registration(
        val token: Any,
        val reversed: Boolean,
        val onAction: (VolumeKeyAction) -> Unit
    )

    private val registrations = mutableListOf<Registration>()
    private var consumedVolumeUpDown = false
    private var consumedVolumeDownDown = false
    private var hasDispatched = false
    private var lastDispatchTimeMs = 0L

    fun register(
        token: Any,
        reversed: Boolean,
        onAction: (VolumeKeyAction) -> Unit
    ) {
        registrations.removeAll { it.token === token }
        registrations.add(Registration(token = token, reversed = reversed, onAction = onAction))
    }

    fun unregister(token: Any) {
        registrations.removeAll { it.token === token }
    }

    fun handleKeyEvent(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        eventTimeMs: Long
    ): Boolean {
        if (keyCode != KEYCODE_VOLUME_UP && keyCode != KEYCODE_VOLUME_DOWN) {
            return false
        }

        val active = registrations.lastOrNull()
        if (active == null) {
            if (action == ACTION_UP) {
                if (keyCode == KEYCODE_VOLUME_UP && consumedVolumeUpDown) {
                    consumedVolumeUpDown = false
                    return true
                }
                if (keyCode == KEYCODE_VOLUME_DOWN && consumedVolumeDownDown) {
                    consumedVolumeDownDown = false
                    return true
                }
            }
            return false
        }

        return when (action) {
            ACTION_DOWN -> {
                if (keyCode == KEYCODE_VOLUME_UP) {
                    consumedVolumeUpDown = true
                } else {
                    consumedVolumeDownDown = true
                }
                if (repeatCount == 0 || !hasDispatched || (eventTimeMs - lastDispatchTimeMs) >= repeatThrottleMs) {
                    hasDispatched = true
                    lastDispatchTimeMs = eventTimeMs
                    val pageAction = when (keyCode) {
                        KEYCODE_VOLUME_DOWN ->
                            if (active.reversed) VolumeKeyAction.PREVIOUS_PAGE else VolumeKeyAction.NEXT_PAGE
                        KEYCODE_VOLUME_UP ->
                            if (active.reversed) VolumeKeyAction.NEXT_PAGE else VolumeKeyAction.PREVIOUS_PAGE
                        else -> return false
                    }
                    active.onAction(pageAction)
                }
                true
            }
            ACTION_UP -> {
                if (keyCode == KEYCODE_VOLUME_UP) {
                    consumedVolumeUpDown = false
                } else {
                    consumedVolumeDownDown = false
                }
                true
            }
            else -> false
        }
    }

    fun dispatchAndroidKeyEvent(event: KeyEvent): Boolean =
        handleKeyEvent(
            keyCode = event.keyCode,
            action = event.action,
            repeatCount = event.repeatCount,
            eventTimeMs = event.eventTime
        )

    companion object {
        const val KEYCODE_VOLUME_UP = 24
        const val KEYCODE_VOLUME_DOWN = 25
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
    }
}

val LocalVolumeKeyDispatcher = staticCompositionLocalOf<VolumeKeyDispatcher?> { null }

@Composable
fun VolumeKeyPageHandler(
    enabled: Boolean,
    reversed: Boolean,
    onNextPage: () -> Unit,
    onPreviousPage: () -> Unit
) {
    val dispatcher = LocalVolumeKeyDispatcher.current
    val currentOnNext by rememberUpdatedState(onNextPage)
    val currentOnPrevious by rememberUpdatedState(onPreviousPage)
    val token = remember { Any() }

    DisposableEffect(dispatcher, enabled, reversed) {
        if (dispatcher == null || !enabled) {
            return@DisposableEffect onDispose {}
        }
        dispatcher.register(token = token, reversed = reversed) { action ->
            when (action) {
                VolumeKeyAction.NEXT_PAGE -> currentOnNext()
                VolumeKeyAction.PREVIOUS_PAGE -> currentOnPrevious()
            }
        }
        onDispose {
            dispatcher.unregister(token)
        }
    }
}
