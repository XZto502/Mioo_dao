package com.mioo.dao.ui.components

import android.graphics.Rect
import android.view.ViewTreeObserver
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * Effective IME bottom offset in px: max(WindowInsets.ime, visible-frame fallback).
 *
 * Some OEM / emulator builds never dispatch IME insets to edge-to-edge windows
 * (source stays invisible with an empty frame), which silently breaks imePadding().
 * The fallback measures the keyboard with the classic getWindowVisibleDisplayFrame
 * trick, latched when it exceeds 25% of the screen so navigation-bar residue
 * never counts as a keyboard.
 *
 * Inside a Dialog window the fallback alone under-reports (~90px): the dialog's
 * own rootView is resized by adjustResize, and visibleFrame.bottom lags the real
 * keyboard top. So the listener ALSO samples the host Activity's decor view
 * (never resized, always reports the true keyboard top) and takes the max of
 * both measurements.
 */
@Composable
fun rememberEffectiveImeBottomPx(): Int {
    val view = LocalView.current
    val density = LocalDensity.current
    val insetsIme = WindowInsets.ime.getBottom(density)

    var fallback by remember(view) { mutableIntStateOf(0) }
    DisposableEffect(view) {
        // Host activity decor: unwrap ContextThemeWrapper chains (dialogs wrap).
        var ctx: android.content.Context? = view.context
        var activity: android.app.Activity? = null
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) {
                activity = ctx
                break
            }
            ctx = ctx.baseContext
        }
        val activityDecor = activity?.window?.decorView

        fun measure(root: android.view.View, screenH: Int): Int {
            val frame = Rect()
            root.getWindowVisibleDisplayFrame(frame)
            val covered = (screenH - frame.bottom).coerceAtLeast(0)
            return if (covered > screenH * 25 / 100) covered else 0
        }

        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val metrics = view.resources.displayMetrics
            val screenH = metrics.heightPixels
            if (screenH <= 0) return@OnGlobalLayoutListener
            val own = measure(view.rootView, screenH)
            val host = activityDecor?.let { measure(it, screenH) } ?: 0
            fallback = maxOf(own, host)
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        activityDecor?.viewTreeObserver?.addOnGlobalLayoutListener(listener)
        listener.onGlobalLayout()
        onDispose {
            val observer = view.viewTreeObserver
            if (observer.isAlive) observer.removeOnGlobalLayoutListener(listener)
            activityDecor?.viewTreeObserver?.let { o ->
                if (o.isAlive) o.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    return maxOf(insetsIme, fallback)
}

/**
 * Composer inset: keyboard-height bottom padding while the keyboard is open,
 * otherwise [navigationBarsPadding].
 *
 * The keyboard covers the gesture pill, so the two paddings are never stacked.
 * Uses [rememberEffectiveImeBottomPx] so the lift also works where IME insets
 * dispatch is broken. Pair with `windowSoftInputMode="adjustNothing"`.
 *
 * 抬升量用动画抹平：insets 失派发的设备上兜底值来自 GlobalLayout，
 * 会整帧跳变（键盘还在半途、底栏已瞬移到终点，看起来像"飞起来"）。
 */
fun Modifier.imePaddingAndNavigationBars(): Modifier = composed {
    val density = LocalDensity.current
    val imeBottom = rememberEffectiveImeBottomPx()
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val liftTarget = with(density) { maxOf(imeBottom, navBottom).toDp() }
    val lift by animateDpAsState(
        targetValue = liftTarget,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "imeLiftPadding"
    )
    Modifier.padding(bottom = lift)
}

/** @see imePaddingAndNavigationBars */
fun Modifier.imeLiftOverNavigationBars(): Modifier = imePaddingAndNavigationBars()

fun Modifier.navBarContentPadding(): Modifier = this.navigationBarsPadding()

/** Convenience: keyboard visible by effective height (ignores the gesture-pill band). */
@Composable
fun rememberImeVisible(): Boolean = rememberEffectiveImeBottomPx() > 0

private fun findHostWindow(view: android.view.View): android.view.Window? {
    var ctx: android.content.Context? = view.context
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx.window
        ctx = ctx.baseContext
    }
    return null
}

/** 保持输入框焦点不断开收起系统输入法，避免 Gboard 因 InputConnection 断开重排布局并向上回弹。 */
fun hideSystemImeKeepingFocus(
    view: android.view.View,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?
) {
    val window = findHostWindow(view)
    if (window != null) {
        WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.ime())
    } else {
        keyboardController?.hide()
    }
}

fun showSystemIme(
    view: android.view.View,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?
) {
    val window = findHostWindow(view)
    if (window != null) {
        WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.ime())
    } else {
        keyboardController?.show()
    }
}

/** 颜文字面板展开期间输入框仍保留焦点，点击输入框时直接交接给系统输入法。 */
fun Modifier.handoffPanelToKeyboardOnTap(
    panelState: ComposerInputPanelState,
    onShowIme: () -> Unit
): Modifier = pointerInput(panelState) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (panelState.expanded) {
            panelState.onEditorFocused()
            onShowIme()
        }
    }
}

/** Both input surfaces share one slot; focus handoff must not collapse it first. */
@androidx.compose.runtime.Stable
class ComposerInputPanelState {
    var expanded by androidx.compose.runtime.mutableStateOf(false)
        private set
    internal var awaitingKeyboard by androidx.compose.runtime.mutableStateOf(false)
    internal var editing by androidx.compose.runtime.mutableStateOf(false)
    internal var liveImeHeightPx by androidx.compose.runtime.mutableIntStateOf(0)
    internal var lockedOpenHeightPx by androidx.compose.runtime.mutableIntStateOf(0)
    private var pendingHideIme: (suspend () -> Unit)? = null

    fun toggle(onHideIme: (suspend () -> Unit)? = null) {
        awaitingKeyboard = false
        val nextExpanded = !expanded
        if (nextExpanded) {
            lockedOpenHeightPx = liveImeHeightPx
            pendingHideIme = onHideIme
        } else {
            lockedOpenHeightPx = 0
            pendingHideIme = null
        }
        expanded = nextExpanded
    }

    internal suspend fun consumePendingHideIme() {
        val action = pendingHideIme
        pendingHideIme = null
        action?.invoke()
    }

    fun close() {
        awaitingKeyboard = false
        lockedOpenHeightPx = 0
        pendingHideIme = null
        expanded = false
    }

    fun onEditorFocused() {
        if (expanded) {
            awaitingKeyboard = true
            lockedOpenHeightPx = 0
            pendingHideIme = null
            expanded = false
        }
    }
}

@Composable
fun rememberComposerInputPanelState(): ComposerInputPanelState {
    val view = LocalView.current
    val previousModeRef = remember(view) { intArrayOf(Int.MIN_VALUE) }
    LaunchedEffect(view) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            return@LaunchedEffect
        }
        withFrameNanos { }
        var context = view.context
        while (context is android.content.ContextWrapper && context !is android.app.Activity) {
            context = context.baseContext
        }
        val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val previousMode = window.attributes.softInputMode
        if (previousMode != android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) {
            previousModeRef[0] = previousMode
            // Edge-to-edge keeps the root full size while adjustResize enables animated
            // IME insets on older Android/OEM builds. Only our slot applies the inset.
            window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }
    DisposableEffect(view) {
        onDispose {
            val saved = previousModeRef[0]
            if (saved != Int.MIN_VALUE) {
                previousModeRef[0] = Int.MIN_VALUE
                var context = view.context
                while (context is android.content.ContextWrapper && context !is android.app.Activity) {
                    context = context.baseContext
                }
                (context as? android.app.Activity)?.window?.setSoftInputMode(saved)
            }
        }
    }
    return remember { ComposerInputPanelState() }
}

internal object SettledImeHeightCache {
    private const val PREFS_NAME = "composer_ime_height"
    private val cache = ConcurrentHashMap<String, Int>()

    fun get(key: String): Int = cache[key] ?: 0

    suspend fun load(appContext: android.content.Context, key: String): Int {
        cache[key]?.let { return it }
        val stored = withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getInt(key, 0)
        }
        if (stored > 0) {
            cache[key] = stored
        }
        return stored
    }

    suspend fun save(appContext: android.content.Context, key: String, heightPx: Int) {
        if (heightPx <= 0) return
        val prev = cache.put(key, heightPx)
        if (prev == heightPx) return
        withContext(Dispatchers.IO) {
            appContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .edit()
                .putInt(key, heightPx)
                .apply()
        }
    }
}

/**
 * Clamp IME rise height to its animation target (and last settled height while opening) so
 * stale OEM/IME `mInsetsHint` values or spring overshoot cannot push the bar above the keyboard.
 */
internal fun resolveImeSlotHeightPx(
    imeBottomPx: Int,
    imeSourceBottomPx: Int,
    imeTargetBottomPx: Int,
    navBottomPx: Int,
    settledImeHeightPx: Int = 0,
    imeWasSettledOpen: Boolean = false
): Int {
    if (imeBottomPx <= navBottomPx) return imeBottomPx
    val openingFromClosed = imeSourceBottomPx <= navBottomPx && imeTargetBottomPx > navBottomPx
    var clamped = if (openingFromClosed) minOf(imeBottomPx, imeTargetBottomPx) else imeBottomPx
    if (!imeWasSettledOpen && settledImeHeightPx > navBottomPx) {
        clamped = minOf(clamped, settledImeHeightPx)
    }
    return clamped
}

internal enum class ImeDismissWaitState { PENDING, HIDDEN, REOPENED }

internal fun resolveImeDismissWaitState(
    imeBottomPx: Int,
    imeTargetBottomPx: Int,
    sawTargetZero: Boolean
): ImeDismissWaitState = when {
    sawTargetZero && imeTargetBottomPx > 0 -> ImeDismissWaitState.REOPENED
    imeBottomPx <= 0 && imeTargetBottomPx <= 0 -> ImeDismissWaitState.HIDDEN
    else -> ImeDismissWaitState.PENDING
}

internal fun shouldTriggerImeShowFallback(
    inputFocused: Boolean,
    panelExpanded: Boolean,
    imeBottomPx: Int,
    imeTargetBottomPx: Int
): Boolean = inputFocused && !panelExpanded && imeBottomPx <= 0 && imeTargetBottomPx <= 0

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposerInputPanelSlot(state: ComposerInputPanelState, onInsert: (String) -> Unit) {
    val view = LocalView.current
    val appContext = LocalContext.current.applicationContext
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val nav = WindowInsets.navigationBarsIgnoringVisibility.getBottom(density)
    val ime = WindowInsets.ime
    val imeSource = WindowInsets.imeAnimationSource
    val imeTarget = WindowInsets.imeAnimationTarget
    val reducedMotion = com.mioo.dao.ui.theme.isReducedMotionEnabled()
    val panelMotion = tween<Float>(if (reducedMotion) 0 else 200, easing = FastOutSlowInEasing)
    val defaultHeight = with(density) { 280.dp.roundToPx() } + nav
    val cacheKey = remember(view, configuration) {
        val metrics = view.resources.displayMetrics
        "${metrics.widthPixels}x${metrics.heightPixels}_${metrics.densityDpi}"
    }
    var keyboardHeight by remember(cacheKey) { mutableIntStateOf(SettledImeHeightCache.get(cacheKey)) }
    var imeWasSettledOpen by remember {
        androidx.compose.runtime.mutableStateOf(
            ime.getBottom(density) > nav && ime.getBottom(density) == imeTarget.getBottom(density)
        )
    }
    var panelHeight by remember { mutableIntStateOf(defaultHeight) }
    val reserve = remember { androidx.compose.animation.core.Animatable(nav.toFloat()) }
    var panelMounted by remember { androidx.compose.runtime.mutableStateOf(false) }
    var handoffSawKeyboard by remember(state.awaitingKeyboard) {
        androidx.compose.runtime.mutableStateOf(false)
    }

    LaunchedEffect(appContext, cacheKey) {
        if (keyboardHeight <= nav) {
            val loaded = SettledImeHeightCache.load(appContext, cacheKey)
            if (loaded > nav) {
                keyboardHeight = loaded
            }
        }
    }

    LaunchedEffect(ime, imeTarget, density, nav, state.expanded, state.editing, state.awaitingKeyboard, cacheKey) {
        if (state.expanded || state.editing) return@LaunchedEffect
        snapshotFlow { ime.getBottom(density) to imeTarget.getBottom(density) }.collectLatest { (height, target) ->
            if (height <= nav && target <= nav) {
                imeWasSettledOpen = false
            }
            if (state.awaitingKeyboard) {
                if (target > nav) handoffSawKeyboard = true
                if (handoffSawKeyboard && target <= nav) {
                    // The user closed the IME before the handoff settled.
                    if (height <= nav) state.awaitingKeyboard = false
                    return@collectLatest
                }
            }
            if (height <= nav || height != target) return@collectLatest
            // The IME can change its outer height again as its toolbar settles.
            delay(100)
            keyboardHeight = height
            imeWasSettledOpen = true
            SettledImeHeightCache.save(appContext, cacheKey, height)
            if (state.awaitingKeyboard) {
                if (reserve.value.toInt() != height) {
                    reserve.animateTo(height.toFloat(), panelMotion)
                }
                state.awaitingKeyboard = false
            }
        }
    }
    LaunchedEffect(state.awaitingKeyboard) {
        if (state.awaitingKeyboard) {
            // A hardware keyboard or rejected show request must not leave an empty slot.
            delay(1500)
            if (ime.getBottom(density) <= nav) {
                reserve.animateTo(nav.toFloat(), panelMotion)
            }
            state.awaitingKeyboard = false
        }
    }
    LaunchedEffect(state.expanded, state.awaitingKeyboard) {
        when {
            state.expanded -> {
                val liveIme = maxOf(state.liveImeHeightPx, state.lockedOpenHeightPx)
                val currentIme = if (liveIme > nav) {
                    liveIme
                } else {
                    resolveImeSlotHeightPx(
                        imeBottomPx = ime.getBottom(density),
                        imeSourceBottomPx = imeSource.getBottom(density),
                        imeTargetBottomPx = imeTarget.getBottom(density),
                        navBottomPx = nav,
                        settledImeHeightPx = keyboardHeight,
                        imeWasSettledOpen = imeWasSettledOpen
                    )
                }
                if (currentIme > nav) {
                    panelHeight = currentIme
                    reserve.snapTo(currentIme.toFloat())
                    panelMounted = true
                    withFrameNanos { }
                    state.consumePendingHideIme()
                } else {
                    panelHeight = keyboardHeight.takeIf { it > nav } ?: defaultHeight
                    panelMounted = true
                    state.consumePendingHideIme()
                    reserve.animateTo(panelHeight.toFloat(), panelMotion)
                }
            }
            state.awaitingKeyboard -> {
                // Keep the kaomoji panel mounted underneath until the rising keyboard
                // fully covers the slot, avoiding any blank grey flash during handoff.
                panelMounted = true
            }
            else -> {
                state.lockedOpenHeightPx = 0
                if (ime.getBottom(density) > nav) {
                    panelMounted = false
                    reserve.snapTo(nav.toFloat())
                } else {
                    reserve.animateTo(nav.toFloat(), panelMotion)
                    panelMounted = false
                }
            }
        }
    }
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
            val imeBottom = resolveImeSlotHeightPx(
                imeBottomPx = ime.getBottom(density),
                imeSourceBottomPx = imeSource.getBottom(density),
                imeTargetBottomPx = imeTarget.getBottom(density),
                navBottomPx = nav,
                settledImeHeightPx = keyboardHeight,
                imeWasSettledOpen = imeWasSettledOpen
            )
            state.liveImeHeightPx = imeBottom
            val reserved = reserve.value.toInt()
            val occupied = when {
                state.awaitingKeyboard && handoffSawKeyboard && imeTarget.getBottom(density) <= nav ->
                    minOf(reserved, imeBottom)
                state.awaitingKeyboard || state.editing || (state.expanded && panelMounted) -> reserved
                state.expanded && !panelMounted ->
                    state.lockedOpenHeightPx.takeIf { it > nav } ?: maxOf(reserved, imeBottom)
                panelMounted -> maxOf(reserved, imeBottom)
                else -> imeBottom
            }
            val height = maxOf(nav, occupied).coerceIn(constraints.minHeight, constraints.maxHeight)
            val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
            layout(placeable.width, height) { placeable.placeRelative(0, 0) }
        }
    ) {
        if (panelMounted) {
            KaomojiQuickPanel(
                onInsert = onInsert,
                onEditingChange = { state.editing = it },
                heightDp = with(density) { (panelHeight - nav).coerceAtLeast(0).toDp().value.toInt() },
                modifier = Modifier.wrapContentHeight(androidx.compose.ui.Alignment.Top, unbounded = true)
                    .navigationBarsPadding()
            )
        }
    }
}
