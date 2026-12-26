package com.mioo.dao.ui.components

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import coil.size.Size
import coil.imageLoader
import coil.memory.MemoryCache
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal data class EvictionBatchResult(
    val puts: Map<String, String>,
    val removals: List<String>
)

/**
 * Tracks persisted thumbnail size keys in access order so eviction drops only the
 * oldest excess entries above [maxEntries] instead of wiping the entire store.
 */
internal class BoundedSizeIndex(private val maxEntries: Int) {
    private val entries = LinkedHashMap<String, String>(maxEntries + 16, 0.75f, true)

    val size: Int get() = entries.size

    fun seed(initial: Map<String, String>) {
        entries.clear()
        for ((k, v) in initial) {
            entries[k] = v
        }
    }

    fun applyBatch(updates: Map<String, String>): EvictionBatchResult {
        if (updates.isEmpty() && entries.size <= maxEntries) {
            return EvictionBatchResult(emptyMap(), emptyList())
        }
        val puts = LinkedHashMap<String, String>()
        for ((key, value) in updates) {
            val prev = entries[key]
            if (prev != value) {
                entries[key] = value
                puts[key] = value
            }
        }
        val removals = trimToMax()
        for (removed in removals) {
            puts.remove(removed)
        }
        return EvictionBatchResult(puts = puts, removals = removals)
    }

    private fun trimToMax(): List<String> {
        if (entries.size <= maxEntries) return emptyList()
        val removals = ArrayList<String>(entries.size - maxEntries)
        val it = entries.entries.iterator()
        while (entries.size > maxEntries && it.hasNext()) {
            val eldest = it.next()
            removals.add(eldest.key)
            it.remove()
        }
        return removals
    }

    fun keysSnapshot(): List<String> = entries.keys.toList()
}

/**
 * Shared list-thumbnail decode size (px). Keep prefetch + card requests aligned
 * so Coil memory hits instead of re-decoding.
 */
object ListThumbImage {
    /**
     * Decode size for list thumbs (UI is 120.dp ≈ 360px @3x).
     * Use 288 so decode/upload is cheaper while still sharp on xxhdpi; Coil INEXACT keeps cache hits stable.
     */
    const val SIZE_PX: Int = 288
    const val MAX_DECODE_PX: Int = 480
    private const val SIZE_PREFS_NAME = "mioo_thumb_size_cache"
    private const val MAX_PERSISTED_SIZES = 512
    private const val FLUSH_DEBOUNCE_MS = 1500L
    private val requestCache by lazy { android.util.LruCache<String, ImageRequest>(256) }
    private val sizePrefsLoadLock = Any()
    private val sizePrefsLoaded = AtomicBoolean(false)
    @Volatile
    private var sizePrefs: android.content.SharedPreferences? = null
    @Volatile
    private var appContext: Context? = null
    private val pendingSizeWrites = ConcurrentHashMap<String, String>()
    private val persistedLock = Any()
    private val persistedIndex = BoundedSizeIndex(MAX_PERSISTED_SIZES)
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushScheduled = AtomicBoolean(false)
    private val lastEnqueueAtNanos = AtomicLong(0L)

    internal fun parseCachedIntSize(raw: String?): IntSize? {
        if (raw.isNullOrBlank()) return null
        val x = raw.indexOf('x')
        if (x <= 0 || x >= raw.length - 1) return null
        val w = raw.substring(0, x).toIntOrNull() ?: return null
        val h = raw.substring(x + 1).toIntOrNull() ?: return null
        return if (w > 0 && h > 0) IntSize(w, h) else null
    }

    internal fun warmSizeCache(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        if (sizePrefsLoaded.get()) return
        synchronized(sizePrefsLoadLock) {
            if (sizePrefsLoaded.get()) return
            val prefs = appCtx.getSharedPreferences(SIZE_PREFS_NAME, Context.MODE_PRIVATE)
            sizePrefs = prefs
            val all = prefs.all
            val validPersisted = LinkedHashMap<String, String>(all.size)
            for ((key, value) in all) {
                val raw = value as? String
                val sz = parseCachedIntSize(raw)
                if (sz != null && raw != null) {
                    validPersisted[key] = raw
                    if (thumbSizeCache.get(key) == null) {
                        thumbSizeCache.put(key, sz)
                    }
                }
            }
            synchronized(persistedLock) {
                persistedIndex.seed(validPersisted)
            }
            sizePrefsLoaded.set(true)
        }
    }

    fun request(
        context: Context,
        imageUrl: String,
        onSuccessSize: ((width: Int, height: Int) -> Unit)? = null
    ): ImageRequest {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (onSuccessSize == null) {
            requestCache.get(imageUrl)?.let { return it }
        }
        val builder = ImageRequest.Builder(context.applicationContext)
            .data(imageUrl)
            .size(Size(MAX_DECODE_PX, MAX_DECODE_PX))
            .scale(Scale.FIT)
            .precision(Precision.INEXACT)
            .memoryCacheKey(imageUrl)
            .diskCacheKey(imageUrl)
            .crossfade(false)
            .allowHardware(true)
            .allowRgb565(true)
        if (onSuccessSize != null) {
            builder.listener(
                onSuccess = { _, result ->
                    val d = result.drawable
                    onSuccessSize(d.intrinsicWidth, d.intrinsicHeight)
                }
            )
        }
        val req = builder.build()
        if (onSuccessSize == null) {
            requestCache.put(imageUrl, req)
        }
        return req
    }

    internal fun recordSize(listUrl: String, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        thumbSizeCache.put(listUrl, IntSize(width, height))
        pendingSizeWrites[listUrl] = "${width}x${height}"
        scheduleFlush()
    }

    private fun scheduleFlush() {
        lastEnqueueAtNanos.set(System.nanoTime())
        if (!flushScheduled.compareAndSet(false, true)) return
        persistScope.launch {
            while (true) {
                val elapsedMs = (System.nanoTime() - lastEnqueueAtNanos.get()) / 1_000_000L
                val remainingMs = FLUSH_DEBOUNCE_MS - elapsedMs
                if (remainingMs > 0L) {
                    delay(remainingMs)
                    continue
                }
                flushScheduled.set(false)
                flushPendingSizes()
                if (pendingSizeWrites.isEmpty() || !flushScheduled.compareAndSet(false, true)) {
                    break
                }
            }
        }
    }

    private fun flushPendingSizes() {
        if (pendingSizeWrites.isEmpty()) return
        var prefs = sizePrefs
        if (prefs == null) {
            val ctx = appContext ?: return
            warmSizeCache(ctx)
            prefs = sizePrefs ?: return
        }
        val batch = HashMap<String, String>()
        val it = pendingSizeWrites.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (pendingSizeWrites.remove(entry.key, entry.value)) {
                batch[entry.key] = entry.value
            }
        }
        if (batch.isEmpty()) return
        val result = synchronized(persistedLock) {
            persistedIndex.applyBatch(batch)
        }
        if (result.puts.isEmpty() && result.removals.isEmpty()) return
        val editor = prefs.edit()
        for (removedKey in result.removals) {
            editor.remove(removedKey)
        }
        for ((key, value) in result.puts) {
            editor.putString(key, value)
        }
        editor.apply()
    }
}

/**
 * Lightweight list thumbnail: [AsyncImage] + static placeholder while loading.
 * Avoids Subcompose overhead and infinite shimmer work for every visible cell.
 */
private val thumbSizeCache = android.util.LruCache<String, IntSize>(512)
private val ThumbFrameShape = RoundedCornerShape(10.dp)
private val AttachmentFrameShape = RoundedCornerShape(12.dp)

@Composable
fun ListThumbAsyncImage(
    imageUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    preserveRatio: Boolean = false,
    previewMaxSize: androidx.compose.ui.unit.Dp = 120.dp
) {
    val context = LocalContext.current
    val listUrl = remember(imageUrl) { IslandImage.listUrl(imageUrl) }
    val memoryKey = remember(listUrl) { MemoryCache.Key(listUrl) }
    var imgSize by remember(listUrl) {
        val cached = thumbSizeCache.get(listUrl)
        val resolved = cached ?: context.imageLoader.memoryCache?.get(memoryKey)?.bitmap?.let {
            IntSize(it.width, it.height).also { sz -> thumbSizeCache.put(listUrl, sz) }
        }
        mutableStateOf(resolved)
    }
    val ratio = imgSize?.let { (it.width.toFloat() / it.height).coerceIn(0.48f, 2.1f) }
    val frameHeight = minOf(previewMaxSize, 116.dp)
    val sharedStyles = com.mioo.dao.ui.theme.LocalReadingCardStyles.current
    val borderColor = sharedStyles?.thumbBorderColor ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val placeholderPainter = sharedStyles?.thumbPlaceholderPainter ?: run {
        val placeholderColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        remember(placeholderColor) { ColorPainter(placeholderColor) }
    }
    val isMiuixThumb = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val frame = if (preserveRatio) {
        modifier.size(frameHeight * (ratio ?: 1f), frameHeight)
            .clip(if (isMiuixThumb) com.mioo.dao.ui.theme.MiuixCardShapes.radius12 else ThumbFrameShape)
            .drawWithCache {
                val strokeWidth = 0.5.dp.toPx()
                val radius = (if (isMiuixThumb) 12.dp else 10.dp).toPx()
                val corner = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth)
                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        color = borderColor,
                        cornerRadius = corner,
                        style = stroke
                    )
                }
            }
    } else modifier
    val dataSaver = com.mioo.dao.ui.theme.LocalDataSaverEnabled.current
    if (dataSaver) {
        var manualLoaded by rememberSaveable(imageUrl) { mutableStateOf(false) }
        if (!manualLoaded) {
            // 省流量模式：占位不加载，点击才拉这一张
            Box(frame, contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .clickable { manualLoaded = true },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "点击加载图片",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "点击加载",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            }
            return@ListThumbAsyncImage
        }
    }
    var useFull by remember(imageUrl) { mutableStateOf(false) }
    val currentUrl = if (useFull) remember(imageUrl) { IslandImage.fullSize(imageUrl) } else listUrl
    val request = remember(currentUrl) {
        ListThumbImage.request(context, currentUrl)
    }

    val currentRatioState = androidx.compose.runtime.rememberUpdatedState(ratio ?: 1f)
    val onImageSuccess = remember(listUrl) {
        { state: AsyncImagePainter.State.Success ->
            val drawable = state.result.drawable
            val w = drawable.intrinsicWidth
            val h = drawable.intrinsicHeight
            if (w > 0 && h > 0) {
                val resolved = IntSize(w, h)
                ListThumbImage.recordSize(listUrl, w, h)
                val nextRatio = (w.toFloat() / h).coerceIn(0.48f, 2.1f)
                if (kotlin.math.abs(nextRatio - currentRatioState.value) >= 0.02f) {
                    imgSize = resolved
                }
            }
        }
    }
    val onImageError = remember(imageUrl, listUrl) {
        { _: AsyncImagePainter.State.Error ->
            if (!useFull && IslandImage.fullSize(imageUrl) != listUrl) useFull = true
        }
    }

    AsyncImage(
            model = request,
            contentDescription = contentDescription,
            modifier = frame,
            placeholder = if (preserveRatio) placeholderPainter else null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            onSuccess = onImageSuccess,
            onError = onImageError
    )
}

private fun android.graphics.drawable.Drawable.previewRatio(): Float =
    if (intrinsicWidth > 0 && intrinsicHeight > 0) intrinsicWidth.toFloat() / intrinsicHeight else 1.2f

@Composable
private fun Modifier.previewFrame(ratio: Float, maxWidth: androidx.compose.ui.unit.Dp,
    maxHeight: androidx.compose.ui.unit.Dp): Modifier {
    val boundedRatio = ratio.coerceIn(0.45f, 2.4f)
    return widthIn(max = minOf(maxWidth, maxHeight * boundedRatio))
        .aspectRatio(boundedRatio)
        .clip(ThumbFrameShape)
        .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), ThumbFrameShape)
}

@Composable
fun LocalImagePreview(
    model: Any,
    modifier: Modifier = Modifier,
    attachment: Boolean = false,
    attachmentBackground: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onError: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val decodePx = if (attachment) 320 else 576
    val request = remember(context, model, decodePx) {
        ImageRequest.Builder(context)
            .data(model)
            .size(Size(decodePx, decodePx))
            .scale(Scale.FIT)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    if (attachment) {
        val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val cardBg = if (attachmentBackground != Color.Unspecified) attachmentBackground
            else if (dark) Color(0xFF16181E) else Color.White
        val badgeBg = if (dark) Color(0xFF2C303A) else Color(0xFF3A3F4B)
        Box(modifier.wrapContentSize()) {
            AsyncImage(
                model = request,
                contentDescription = "已选图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(top = 7.dp, end = 7.dp).size(80.dp)
                    .clip(AttachmentFrameShape)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), AttachmentFrameShape)
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
                onError = onError?.let { handler -> { handler() } }
            )
            if (onRemove != null) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape)
                        .background(badgeBg).border(2.dp, cardBg, CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, "移除图片", Modifier.size(12.dp), tint = Color.White)
                }
            }
        }
        return
    }
    var ratio by remember(model) { mutableFloatStateOf(1.2f) }
    Box(modifier.size(120.dp), contentAlignment = Alignment.CenterStart) {
    Box(Modifier.previewFrame(ratio, 120.dp, 120.dp)) {
        AsyncImage(request, "附图预览",
            modifier = Modifier.matchParentSize().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentScale = if (ratio < 0.45f) ContentScale.Crop else ContentScale.Fit,
            alignment = if (ratio < 0.45f) Alignment.TopCenter else Alignment.Center,
            onSuccess = { ratio = it.result.drawable.previewRatio() },
            onError = onError?.let { handler -> { handler() } })
        if (onRemove != null) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)
                    .size(18.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, "移除图片", Modifier.size(11.dp), tint = Color.White)
            }
        }
    }
    }
}

/**
 * Optional shimmer for non-list surfaces (dialogs / one-off previews).
 * Animation only runs while the image is in [AsyncImagePainter.State.Loading].
 */
@Composable
fun ShimmerAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    SubcomposeAsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    ) {
        when (painter.state) {
            is AsyncImagePainter.State.Loading -> {
                ShimmerPlaceholder(modifier = Modifier.matchParentSize())
            }
            else -> {
                SubcomposeAsyncImageContent()
            }
        }
    }
}

@Composable
private fun ShimmerPlaceholder(modifier: Modifier = Modifier) {
    val reducedMotion = isReducedMotionEnabled()
    // Continuous shimmer uses linear (correct for perpetual motion).
    // Faster cycle (~900ms) makes loading feel snappier than a slow sweep.
    if (reducedMotion) {
        Box(modifier = modifier.background(Color(0xFFE4E4E7)))
        return
    }
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = MiooMotion.DurationShimmer,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )
    // drawWithCache rebuilds the gradient brush only when size/animation value requires it
    Box(
        modifier = modifier.drawWithCache {
            val brush = Brush.linearGradient(
                colors = shimmerColors,
                start = Offset.Zero,
                end = Offset(x = translateAnim, y = translateAnim)
            )
            onDrawBehind {
                drawRect(brush)
            }
        }
    )
}

private val shimmerColors = listOf(
    Color(0xFFE4E4E7),
    Color(0xFFF4F4F5),
    Color(0xFFE4E4E7)
)
