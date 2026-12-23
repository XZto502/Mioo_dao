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
    private val requestCache = android.util.LruCache<String, ImageRequest>(256)
    private val persistedSizeCount = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile
    private var sizePrefsLoaded = false
    @Volatile
    private var sizePrefs: android.content.SharedPreferences? = null

    internal fun parseCachedIntSize(raw: String?): IntSize? {
        if (raw.isNullOrBlank()) return null
        val x = raw.indexOf('x')
        if (x <= 0 || x >= raw.length - 1) return null
        val w = raw.substring(0, x).toIntOrNull() ?: return null
        val h = raw.substring(x + 1).toIntOrNull() ?: return null
        return if (w > 0 && h > 0) IntSize(w, h) else null
    }

    internal fun warmSizeCache(context: Context) {
        if (sizePrefsLoaded) return
        val prefs = context.applicationContext.getSharedPreferences(SIZE_PREFS_NAME, Context.MODE_PRIVATE)
        sizePrefs = prefs
        val all = prefs.all
        persistedSizeCount.set(all.size)
        for ((key, value) in all) {
            val sz = parseCachedIntSize(value as? String)
            if (sz != null && thumbSizeCache.get(key) == null) {
                thumbSizeCache.put(key, sz)
            }
        }
        sizePrefsLoaded = true
    }

    fun request(
        context: Context,
        imageUrl: String,
        onSuccessSize: ((width: Int, height: Int) -> Unit)? = null
    ): ImageRequest {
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
        if (width > 0 && height > 0) {
            thumbSizeCache.put(listUrl, IntSize(width, height))
            val prefs = sizePrefs
            if (prefs != null) {
                val encoded = "${width}x${height}"
                if (prefs.getString(listUrl, null) != encoded) {
                    val editor = prefs.edit()
                    if (persistedSizeCount.get() >= MAX_PERSISTED_SIZES) {
                        editor.clear()
                        persistedSizeCount.set(0)
                    }
                    persistedSizeCount.incrementAndGet()
                    editor.putString(listUrl, encoded).apply()
                }
            }
        }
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
