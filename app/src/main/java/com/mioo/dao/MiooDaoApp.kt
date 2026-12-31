package com.mioo.dao

import android.app.Application
import android.os.Build
import android.os.Looper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.annotation.ExperimentalCoilApi
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.SettingsDataStore
import com.mioo.dao.data.model.ImageCacheLimit
import com.mioo.dao.data.repository.SettingsRepository
import com.mioo.dao.notification.SubscriptionScheduler
import com.mioo.dao.ui.components.HtmlParseCache
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Late bindings for work that must not inflate Application field injection on cold start.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppLateInitEntryPoint {
    fun database(): AppDatabase
    fun settingsRepository(): SettingsRepository
    fun subscriptionScheduler(): SubscriptionScheduler
    fun offlineThreadRepository(): com.mioo.dao.data.repository.OfflineThreadRepository
}

@HiltAndroidApp
class MiooDaoApp : Application(), ImageLoaderFactory, Configuration.Provider {

    // Room / subscription wiring is deferred — avoid pulling the full graph onto the
    // first application inject tick when only ImageLoader + WorkManager are needed.
    // 看图使用独立客户端，不挂饼干拦截器，也不占用接口的 HTTP 缓存。

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val imageLoaderLock = Any()

    /** Bytes passed into the next Coil disk cache. -1 until resolved from bootstrap/DataStore. */
    @Volatile
    private var diskCacheMaxBytes: Long = -1L

    /** Last limit that was actually trimmed on disk. -1 until the first trim. */
    @Volatile
    private var enforcedDiskCacheBytes: Long = -1L

    private var installedImageLoader: ImageLoader? = null
    private var imageHttpClient: OkHttpClient? = null

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        // Pre-warm startup bootstrap SP, custom font typeface, thumbnail size cache, offline image index, and custom header bitmap off the main thread.
        appScope.launch(Dispatchers.IO) {
            val boot = runCatching {
                SettingsDataStore.getInstance(this@MiooDaoApp).readStartupBootstrap().also { loaded ->
                    synchronized(imageLoaderLock) {
                        if (diskCacheMaxBytes < 0L) {
                            diskCacheMaxBytes = ImageCacheLimit.toBytes(loaded.imageCacheLimitMb)
                        }
                    }
                }
            }.getOrNull()
            if (boot != null) {
                val effectiveFont = boot.chineseFont.ifBlank { boot.englishFont }
                if (effectiveFont.isNotBlank()) {
                    runCatching {
                        com.mioo.dao.utils.FontStore.buildTypeface(this@MiooDaoApp, effectiveFont, "")
                    }
                }
            }
            runCatching {
                com.mioo.dao.ui.components.ListThumbImage.warmSizeCache(this@MiooDaoApp)
            }
            runCatching {
                com.mioo.dao.utils.OfflineImageStore.warmIndex(
                    com.mioo.dao.utils.OfflineImageStore.dir(this@MiooDaoApp)
                )
            }
            runCatching {
                com.mioo.dao.ui.components.prewarmCustomHeaderIfConfigured(this@MiooDaoApp)
            }
        }

        // Read the image-cache cap before the first picture. DataStore only — no Hilt graph.
        appScope.launch(Dispatchers.IO) {
            var warmedLoader = false
            runCatching {
                SettingsDataStore.getInstance(this@MiooDaoApp).cacheLimitMbFlow
                    .distinctUntilChanged()
                    .collect {
                        applyImageCacheLimit(it)
                        if (!warmedLoader) {
                            warmedLoader = true
                            Coil.imageLoader(this@MiooDaoApp).memoryCache
                        }
                    }
            }
        }

        // Room open is the critical cold path for SWR list cache — start immediately on IO
        // (do not wait for main-thread idle; idle often lands after first Activity frames).
        appScope.launch(Dispatchers.IO) {
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    this@MiooDaoApp,
                    AppLateInitEntryPoint::class.java
                )
                entryPoint.database().openHelper.writableDatabase
            }
        }

        // Non-critical warm + WorkManager after first list paint window
        Looper.myQueue().addIdleHandler {
            deferNonCriticalWarm()
            false
        }
    }

    private fun deferNonCriticalWarm() {
        appScope.launch(Dispatchers.Default) {
            // Wait until after cold-start splash dismissal and first board frame settle
            // so background warm-up never contends with initial cache load or layout.
            kotlinx.coroutines.delay(800)
            runCatching {
                android.text.TextPaint().apply { textSize = 42f }
                    .measureText("ﾟ∀´дつ⊂彡☆╬∇Дεω≡・ゝー。ᗜᗢəʃΣΩ♪★●○▲△▼▽◆◇□■综合版时间线回复串号无名氏今天昨天0123456789No.replies")
            }
            runCatching {
                com.mioo.dao.ui.components.HtmlPrewarmBridge.warmParserRuntime()
                com.mioo.dao.ui.components.ContentBlockSplitter.split(">>No.12345678\n热身", emptyList())
                Icons.AutoMirrored.Outlined.Comment
                Icons.Default.Star
                Icons.Default.ExpandMore
                Icons.Default.Close
                Icons.Default.Send
            }
        }
        appScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(2000)
            var first = true
            SettingsDataStore.getInstance(this@MiooDaoApp).feedFoldersFlow
                .map { folders -> folders.map { it.uuid }.toSet() }
                .distinctUntilChanged()
                .collect { uuids ->
                    com.mioo.dao.notification.CloudFeedIndexScheduler.apply(
                        this@MiooDaoApp, uuids.isNotEmpty(), foldersChanged = !first
                    )
                    first = false
                }
        }
        appScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(2000)
            var initialPolicy = true
            SettingsDataStore.getInstance(this@MiooDaoApp).offlineUpdatePolicy
                .distinctUntilChanged().collect { (enabled, wifiOnly) ->
                    com.mioo.dao.notification.OfflineUpdateScheduler.apply(this@MiooDaoApp, enabled, wifiOnly, !initialPolicy)
                    initialPolicy = false
                }
        }
        appScope.launch {
            kotlinx.coroutines.delay(3500)
            runCatching {
                val entryPoint = EntryPointAccessors.fromApplication(
                    this@MiooDaoApp,
                    AppLateInitEntryPoint::class.java
                )
                val settingsRepository = entryPoint.settingsRepository()
                val subscriptionScheduler = entryPoint.subscriptionScheduler()
                var initialSubscriptionSync = true
                settingsRepository.settings
                    .map { it.subscriptionNotificationsEnabled to it.notificationIntervalMinutes }
                    .distinctUntilChanged()
                    .collect { (enabled, interval) ->
                        subscriptionScheduler.apply(
                            enabled = enabled,
                            intervalMinutes = interval,
                            replaceExisting = !initialSubscriptionSync
                        )
                        initialSubscriptionSync = false
                    }
            }
        }
        // 收藏 ⇒ 离线巡检：收藏页「已离线」标签直接吃离线列表，
        // 存量与后续新星的收藏都在这里逐串补离线（repo 内部限速去重）。
        appScope.launch {
            kotlinx.coroutines.delay(5000)
            runCatching {
                com.mioo.dao.utils.ImageDownloader.cleanupStaleShareMedia(this@MiooDaoApp)
            }
            runCatching {
                EntryPointAccessors.fromApplication(
                    this@MiooDaoApp,
                    AppLateInitEntryPoint::class.java
                ).offlineThreadRepository().startBookmarkOfflineSync()
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        synchronized(imageLoaderLock) {
            installedImageLoader?.let { return it }
            val maxBytes = if (diskCacheMaxBytes > 0L) {
                diskCacheMaxBytes
            } else {
                val mb = SettingsDataStore.getInstance(this)
                    .readStartupBootstrap()
                    .imageCacheLimitMb
                ImageCacheLimit.toBytes(mb).also { diskCacheMaxBytes = it }
            }
            val loader = buildImageLoader(maxBytes)
            installedImageLoader = loader
            enforcedDiskCacheBytes = maxBytes
            return loader
        }
    }

    /**
     * Coil opens one disk cache per directory and only trims down on close.
     * Shut the current cache, trim to the new cap when shrinking, then install a new loader.
     * [Coil.setImageLoader] stays outside [imageLoaderLock]: newImageLoader runs
     * under Coil's lock and then takes this lock.
     */
    @OptIn(ExperimentalCoilApi::class)
    private fun applyImageCacheLimit(mb: Int) {
        val bytes = ImageCacheLimit.toBytes(mb)
        var myGeneration = 0L
        val swap = synchronized(imageLoaderLock) {
            val previousBytes = diskCacheMaxBytes
            diskCacheMaxBytes = bytes
            val previous = installedImageLoader
            if (previous == null) {
                return
            }
            if (bytes == previousBytes && enforcedDiskCacheBytes == bytes) return
            val previousClient = imageHttpClient
            previous.shutdown()
            closeCoilDiskCache(previous.diskCache)
            if (bytes < previousBytes) {
                enforceDiskCacheLimit(bytes)
            } else {
                enforcedDiskCacheBytes = bytes
            }
            val replacement = buildImageLoader(bytes)
            installedImageLoader = replacement
            myGeneration = imageLoaderSwapGeneration.incrementAndGet()
            ImageLoaderSwap(previousClient, replacement)
        }
        closeImageHttpClient(swap.previousClient)
        // 代际校验：锁外安装前若已有更新的变更接管（其已在锁内 shutdown 本次的
        // replacement 并装好自己的），放弃安装，防止把已 shutdown 的 loader 盖回去
        if (imageLoaderSwapGeneration.get() != myGeneration) return
        Coil.setImageLoader(swap.replacement)
    }

    /** Counts completed loader swaps; a stale thread must not overwrite a newer install. */
    private val imageLoaderSwapGeneration = java.util.concurrent.atomic.AtomicLong(0)

    private fun buildImageLoader(maxBytes: Long): ImageLoader {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .connectionPool(okhttp3.ConnectionPool(8, 5, TimeUnit.MINUTES))
            .build()
        imageHttpClient = client
        val lowRam = try {
            val am = getSystemService(ACTIVITY_SERVICE) as? android.app.ActivityManager
            am?.isLowRamDevice == true
        } catch (_: Exception) {
            false
        }
        return ImageLoader.Builder(this)
            .okHttpClient(client)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(if (lowRam) 0.15 else 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(maxBytes)
                    .build()
            }
            // No crossfade on cold path — less GPU/animation work during first flings
            .crossfade(false)
            .allowHardware(true)
            .bitmapFactoryMaxParallelism(
                minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(2))
            )
            .bitmapConfig(
                if (lowRam) android.graphics.Bitmap.Config.RGB_565
                else android.graphics.Bitmap.Config.ARGB_8888
            )
            .respectCacheHeaders(false)
            .components {
                // 已离线串的图片：URL 命中本地离线文件时映射成 File（断网可看图）。
                // 未命中的 URL 返回 null，照常走网络管线。
                add(com.mioo.dao.utils.OfflineImageMapper(
                    filesDir.resolve("offline_images")
                ))
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    /**
     * Open the image directory at [maxBytes] and close it. Coil trims the oldest
     * files inside DiskLruCache.close, which is not on the public DiskCache API.
     */
    @OptIn(ExperimentalCoilApi::class)
    private fun enforceDiskCacheLimit(maxBytes: Long) {
        if (enforcedDiskCacheBytes == maxBytes) return
        val cache = DiskCache.Builder()
            .directory(cacheDir.resolve("image_cache"))
            .maxSizeBytes(maxBytes)
            .build()
        try {
            cache.size
        } finally {
            closeCoilDiskCache(cache)
            enforcedDiskCacheBytes = maxBytes
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun closeCoilDiskCache(cache: DiskCache?) {
        if (cache == null) return
        runCatching {
            val lru = cache.javaClass.getDeclaredField("cache").apply { isAccessible = true }.get(cache)
            lru.javaClass.getMethod("close").invoke(lru)
        }
    }

    private fun closeImageHttpClient(client: OkHttpClient?) {
        if (client == null) return
        runCatching {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }
}

private class ImageLoaderSwap(
    val previousClient: OkHttpClient?,
    val replacement: ImageLoader
)
