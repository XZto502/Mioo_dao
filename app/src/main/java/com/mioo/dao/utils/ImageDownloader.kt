package com.mioo.dao.utils

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

internal data class SniffedImage(
    val extension: String,
    val mimeType: String,
    val isAnimated: Boolean = false
)

internal data class ExifTransform(
    val rotationDegrees: Int,
    val flipX: Boolean,
    val flipY: Boolean
) {
    val isIdentity: Boolean
        get() = rotationDegrees == 0 && !flipX && !flipY
}

object ImageDownloader {

    private const val MAX_BYTES = 20L * 1024L * 1024L
    private const val MAX_TRANSFORM_PIXELS = 16_000_000L
    private const val MAX_TRANSFORM_EDGE = 16_384
    private const val HEADER_SNIFF_BYTES = 32
    private const val SHARE_FILENAME_PREFIX = "mioo_share_"
    private const val SHARE_TEMP_TTL_MS = 3 * 60_000L
    private const val SHARE_CLEANUP_INTERVAL_MS = 2 * 60_000L
    private const val LEGACY_SHARE_TTL_MS = 30 * 60_000L
    private const val DOWNLOAD_TMP_TTL_MS = 60 * 60_000L

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val filenameSeq = AtomicLong(0L)
    private val lastShareCleanupMs = AtomicLong(0L)

    private data class RequestKey(
        val url: String,
        val rotation: Int,
        val flipX: Boolean,
        val flipY: Boolean
    )

    private val inFlightSaves: MutableSet<RequestKey> = ConcurrentHashMap.newKeySet()
    private val inFlightShares: MutableSet<RequestKey> = ConcurrentHashMap.newKeySet()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private sealed class FetchResult {
        data class Success(
            val file: File,
            val deleteAfterUse: Boolean,
            val fromOfflineFallback: Boolean = false
        ) : FetchResult()
        data object TooLarge : FetchResult()
        data class InvalidSource(val isLocal: Boolean = false) : FetchResult()
        data object NetworkError : FetchResult()
    }

    fun hasGalleryWritePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun downloadImage(
        context: Context,
        imageUrl: String,
        scope: CoroutineScope
    ) {
        downloadImageTransformed(context, imageUrl, 0, false, false, scope)
    }

    /**
     * 保存图片（可选几何变换）：使用应用级 [ioScope]，避免退出看图器时协程被取消导致静默失败；
     * 优先复用本地文件与 Coil 磁盘缓存，断网时回退离线串图片缓存；有旋转/镜像时保留透明通道并先纠偏 EXIF。
     */
    @Suppress("UNUSED_PARAMETER")
    fun downloadImageTransformed(
        context: Context,
        imageUrl: String,
        rotationDegrees: Int,
        flipX: Boolean,
        flipY: Boolean,
        scope: CoroutineScope = ioScope
    ) {
        val appContext = context.applicationContext
        if (!hasGalleryWritePermission(appContext)) {
            toastSync(appContext, "保存图片到相册需要存储权限")
            return
        }
        val normRot = normalizeRotationDegrees(rotationDegrees)
        val transformed = normRot != 0 || flipX || flipY
        val key = RequestKey(imageUrl.trim(), normRot, flipX, flipY)
        if (!inFlightSaves.add(key)) {
            toastSync(appContext, "该图片正在保存中")
            return
        }
        toastSync(appContext, "正在开始保存图片...")

        ioScope.launch {
            try {
                when (val fetched = resolveImageSource(appContext, imageUrl)) {
                    FetchResult.TooLarge -> toastSync(appContext, "图片超过 20 MB，无法保存")
                    is FetchResult.InvalidSource -> toastSync(
                        appContext,
                        if (fetched.isLocal) "本地图片不存在或不可读" else "图片地址无效"
                    )
                    FetchResult.NetworkError -> toastSync(appContext, "图片下载失败")
                    is FetchResult.Success -> {
                        try {
                            val sniffed = sniffFileHeader(fetched.file)
                            if (!transformed && sniffed != null) {
                                val saved = withContext(NonCancellable) {
                                    writeGallery(
                                        appContext,
                                        buildUniqueFilename("mioo_image", sniffed.extension),
                                        sniffed.mimeType
                                    ) { output ->
                                        fetched.file.inputStream().use { input ->
                                            input.copyTo(output)
                                        }
                                    }
                                }
                                toastSync(
                                    appContext,
                                    when {
                                        saved == null -> "保存失败"
                                        fetched.fromOfflineFallback -> "已从离线缓存保存到相册"
                                        else -> "图片已成功保存到相册"
                                    }
                                )
                                return@launch
                            }
                            val exif = readExifTransform(fetched.file)
                            val bitmap = decodeAndTransform(fetched.file, exif, normRot, flipX, flipY) ?: run {
                                toastSync(appContext, if (sniffed == null) "不支持的图片格式" else "图片转换失败")
                                return@launch
                            }
                            try {
                                val usePng = bitmap.hasAlpha()
                                val ext = if (usePng) "png" else "jpg"
                                val mime = if (usePng) "image/png" else "image/jpeg"
                                val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                                val quality = if (usePng) 100 else 95
                                val saved = withContext(NonCancellable) {
                                    writeGallery(
                                        appContext,
                                        buildUniqueFilename("mioo_image", ext),
                                        mime
                                    ) { output ->
                                        if (!bitmap.compress(format, quality, output)) {
                                            throw IOException("compress failed")
                                        }
                                    }
                                }
                                val animatedTransformed = transformed && sniffed?.isAnimated == true
                                toastSync(
                                    appContext,
                                    when {
                                        saved == null -> "保存失败"
                                        fetched.fromOfflineFallback && animatedTransformed -> "已从离线缓存保存为静态图"
                                        fetched.fromOfflineFallback -> "已从离线缓存保存到相册"
                                        animatedTransformed -> "已按当前方向保存为静态图"
                                        else -> "图片已成功保存到相册"
                                    }
                                )
                            } finally {
                                bitmap.recycle()
                            }
                        } finally {
                            if (fetched.deleteAfterUse) {
                                runCatching { fetched.file.delete() }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                toastSync(appContext, "图片太大，无法保存")
            } catch (_: Exception) {
                toastSync(appContext, "保存失败")
            } finally {
                inFlightSaves.remove(key)
            }
        }
    }

    /**
     * 分享图片（可选几何变换）：跟随看图器 [scope] 生命周期（退出看图器前取消不会意外弹出分享面板），
     * Q+ 写入 MediaStore content URI（兼容 QQ）并在后台延迟/下次启动清理，API 26–28 走 FileProvider。
     */
    fun shareImageTransformed(
        context: Context,
        imageUrl: String,
        rotationDegrees: Int,
        flipX: Boolean,
        flipY: Boolean,
        scope: CoroutineScope
    ) {
        val appContext = context.applicationContext
        val normRot = normalizeRotationDegrees(rotationDegrees)
        val transformed = normRot != 0 || flipX || flipY
        val key = RequestKey(imageUrl.trim(), normRot, flipX, flipY)
        if (!inFlightShares.add(key)) {
            toastSync(appContext, "正在准备分享，请稍候")
            return
        }
        toastSync(appContext, "正在准备分享...")

        scope.launch(Dispatchers.IO) {
            try {
                when (val fetched = resolveImageSource(appContext, imageUrl)) {
                    FetchResult.TooLarge -> toastSync(appContext, "图片超过 20 MB，无法分享")
                    is FetchResult.InvalidSource -> toastSync(
                        appContext,
                        if (fetched.isLocal) "本地图片不存在或不可读" else "图片地址无效"
                    )
                    FetchResult.NetworkError -> toastSync(appContext, "图片下载失败")
                    is FetchResult.Success -> {
                        try {
                            val sniffed = sniffFileHeader(fetched.file)
                            if (!transformed && sniffed != null) {
                                shareStream(
                                    appContext,
                                    buildUniqueFilename("mioo_share", sniffed.extension),
                                    sniffed.mimeType
                                ) { output ->
                                    fetched.file.inputStream().use { input ->
                                        input.copyTo(output)
                                    }
                                }
                                return@launch
                            }
                            val exif = readExifTransform(fetched.file)
                            val bitmap = decodeAndTransform(fetched.file, exif, normRot, flipX, flipY) ?: run {
                                toastSync(appContext, if (sniffed == null) "不支持的图片格式" else "图片转换失败")
                                return@launch
                            }
                            try {
                                val usePng = bitmap.hasAlpha()
                                val ext = if (usePng) "png" else "jpg"
                                val mime = if (usePng) "image/png" else "image/jpeg"
                                val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                                val quality = if (usePng) 100 else 95
                                shareStream(
                                    appContext,
                                    buildUniqueFilename("mioo_share", ext),
                                    mime
                                ) { output ->
                                    if (!bitmap.compress(format, quality, output)) {
                                        throw IOException("compress failed")
                                    }
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        } finally {
                            if (fetched.deleteAfterUse) {
                                runCatching { fetched.file.delete() }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                toastSync(appContext, "图片太大，无法分享")
            } catch (_: Exception) {
                toastSync(appContext, "分享失败")
            } finally {
                inFlightShares.remove(key)
            }
        }
    }

    /** 清理上次进程在 Q+ 分享期间遗留的临时 MediaStore 记录（节流避免重复扫描）。 */
    fun cleanupStaleShareMedia(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val now = System.currentTimeMillis()
        val prev = lastShareCleanupMs.get()
        if (now - prev < SHARE_CLEANUP_INTERVAL_MS) return
        if (!lastShareCleanupMs.compareAndSet(prev, now)) return

        val appContext = context.applicationContext
        val cutoffSeconds = ((now - SHARE_TEMP_TTL_MS) / 1000L).toString()
        ioScope.launch {
            runCatching {
                appContext.contentResolver.delete(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND " +
                        "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND " +
                        "${MediaStore.MediaColumns.IS_PENDING} = 0 AND " +
                        "${MediaStore.MediaColumns.DATE_MODIFIED} < ?",
                    arrayOf(
                        "$SHARE_FILENAME_PREFIX%",
                        "${Environment.DIRECTORY_PICTURES}/MiooDao%",
                        cutoffSeconds
                    )
                )
            }
        }
    }

    fun saveImageFileToGallery(
        context: Context,
        sourceFile: File,
        filenamePrefix: String = "mioo_image",
        extension: String = "jpg",
        mimeType: String = "image/jpeg"
    ): Uri? {
        if (!sourceFile.exists() || !sourceFile.isFile) return null
        val filename = buildUniqueFilename(filenamePrefix, extension)
        return writeGallery(context, filename, mimeType) { output ->
            sourceFile.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    }

    @Throws(IOException::class, SecurityException::class)
    internal fun writeGalleryOrThrow(
        context: Context,
        filename: String,
        mime: String,
        write: (OutputStream) -> Unit
    ): Uri {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return writeMediaStoreImageOrThrow(appContext, filename, mime, write)
        }
        if (!hasGalleryWritePermission(appContext)) {
            error("保存图片到相册需要存储权限")
        }
        @Suppress("DEPRECATION")
        val fileDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "MiooDao"
        )
        if (!fileDir.exists() && !fileDir.mkdirs()) {
            error("无法创建相册目录")
        }
        val imageFile = allocateNonCollidingFile(fileDir, filename)
        try {
            FileOutputStream(imageFile).use { output ->
                write(output)
                output.flush()
            }
        } catch (t: Throwable) {
            runCatching { imageFile.delete() }
            throw t
        }
        MediaScannerConnection.scanFile(
            appContext,
            arrayOf(imageFile.absolutePath),
            arrayOf(mime),
            null
        )
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            imageFile
        )
    }

    private fun allocateNonCollidingFile(dir: File, filename: String): File {
        var candidate = File(dir, filename)
        if (!candidate.exists()) return candidate
        val dot = filename.lastIndexOf('.')
        val stem = if (dot > 0) filename.substring(0, dot) else filename
        val ext = if (dot > 0 && dot < filename.length - 1) filename.substring(dot + 1) else "jpg"
        repeat(8) {
            val next = File(dir, buildUniqueFilename(stem, ext))
            if (!next.exists()) return next
            candidate = next
        }
        return candidate
    }

    private fun writeMediaStoreImageOrThrow(
        context: Context,
        filename: String,
        mime: String,
        write: (OutputStream) -> Unit
    ): Uri {
        val resolver = context.contentResolver
        val nowMs = System.currentTimeMillis()
        val nowSec = nowMs / 1000L
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MiooDao")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
            put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
            put(MediaStore.Images.Media.DATE_TAKEN, nowMs)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建相册图片")
        return try {
            resolver.openOutputStream(uri)?.use { output ->
                write(output)
                output.flush()
            } ?: error("无法写入相册")
            val updated = resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
            if (updated <= 0) error("无法写入相册")
            uri
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private fun writeGallery(
        context: Context,
        filename: String,
        mime: String,
        write: (OutputStream) -> Unit
    ): Uri? {
        return try {
            writeGalleryOrThrow(context, filename, mime, write)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Error) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun shareStream(
        appContext: Context,
        filename: String,
        mime: String,
        write: (OutputStream) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cleanupStaleShareMedia(appContext)
            val uri = try {
                writeMediaStoreImageOrThrow(appContext, filename, mime, write)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toastSync(appContext, "分享失败")
                return
            }
            val started = startShareOnMain(appContext, uri, mime)
            if (!started) {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { appContext.contentResolver.delete(uri, null, null) }
                }
                return
            }
            ioScope.launch {
                delay(SHARE_TEMP_TTL_MS)
                runCatching { appContext.contentResolver.delete(uri, null, null) }
            }
            return
        }

        val dir = appContext.getExternalFilesDir(null)?.let { File(it, "share") }
            ?: File(appContext.cacheDir, "share_cards")
        if (!dir.exists() && !dir.mkdirs()) {
            toastSync(appContext, "分享失败")
            return
        }
        val staleCutoff = System.currentTimeMillis() - LEGACY_SHARE_TTL_MS
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < staleCutoff) runCatching { file.delete() }
        }
        val file = allocateNonCollidingFile(dir, filename)
        try {
            FileOutputStream(file).use { output ->
                write(output)
                output.flush()
            }
        } catch (t: Throwable) {
            runCatching { file.delete() }
            if (t is CancellationException) throw t
            if (t is Error) throw t
            toastSync(appContext, "分享失败")
            return
        }
        val uri = try {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
        } catch (_: Exception) {
            runCatching { file.delete() }
            toastSync(appContext, "分享失败")
            return
        }
        if (!startShareOnMain(appContext, uri, mime)) {
            runCatching { file.delete() }
        }
    }

    private suspend fun startShareOnMain(
        context: Context,
        uri: Uri,
        mime: String
    ): Boolean = withContext(Dispatchers.Main) {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享图片").apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                clipData = ClipData.newRawUri("share_image", uri)
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "未找到可分享的应用", Toast.LENGTH_SHORT).show()
            false
        } catch (_: Exception) {
            Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
            false
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    private suspend fun resolveImageSource(appContext: Context, imageUrl: String): FetchResult =
        withContext(Dispatchers.IO) {
            val trimmed = imageUrl.trim()
            if (trimmed.isEmpty()) return@withContext FetchResult.InvalidSource()

            val parsedUri = runCatching { Uri.parse(trimmed) }.getOrNull()
                ?: return@withContext FetchResult.InvalidSource()
            when (parsedUri.scheme?.lowercase(Locale.ROOT)) {
                "file" -> {
                    val path = parsedUri.path ?: return@withContext FetchResult.InvalidSource(isLocal = true)
                    val file = File(path)
                    val allowedRoots = listOfNotNull(
                        appContext.filesDir,
                        appContext.cacheDir,
                        appContext.externalCacheDir,
                        appContext.getExternalFilesDir(null)
                    )
                    val withinAllowed = runCatching {
                        allowedRoots.any { root -> isPathWithinRoot(file, root) }
                    }.getOrDefault(false)
                    if (!withinAllowed || !file.isFile || !file.canRead() || file.length() <= 0L) {
                        return@withContext FetchResult.InvalidSource(isLocal = true)
                    }
                    if (file.length() > MAX_BYTES) return@withContext FetchResult.TooLarge
                    return@withContext FetchResult.Success(file, deleteAfterUse = false)
                }

                "content" -> {
                    val input = runCatching { appContext.contentResolver.openInputStream(parsedUri) }.getOrNull()
                        ?: return@withContext FetchResult.InvalidSource(isLocal = true)
                    val tmp = createTempDownloadFile(appContext)
                    val copied = try {
                        val ctx = currentCoroutineContext()
                        input.use { stream ->
                            tmp.outputStream().use { out ->
                                copyCapped(stream, out, MAX_BYTES) { ctx.ensureActive() }
                            }
                        }
                    } catch (e: CancellationException) {
                        runCatching { tmp.delete() }
                        throw e
                    } catch (_: Exception) {
                        runCatching { tmp.delete() }
                        return@withContext FetchResult.InvalidSource(isLocal = true)
                    }
                    return@withContext when {
                        copied < 0L -> {
                            runCatching { tmp.delete() }
                            FetchResult.TooLarge
                        }
                        copied == 0L -> {
                            runCatching { tmp.delete() }
                            FetchResult.InvalidSource(isLocal = true)
                        }
                        else -> FetchResult.Success(tmp, deleteAfterUse = true)
                    }
                }

                "http", "https" -> {
                    val httpUrl = trimmed.toHttpUrlOrNull() ?: return@withContext FetchResult.InvalidSource()

                    val cachedFile = try {
                        appContext.imageLoader.diskCache?.openSnapshot(trimmed)?.use { snapshot ->
                            val dataFile = snapshot.data.toFile()
                            if (dataFile.isFile && dataFile.length() in 1L..MAX_BYTES) {
                                val tmp = createTempDownloadFile(appContext)
                                val ctx = currentCoroutineContext()
                                val copied = dataFile.inputStream().use { stream ->
                                    tmp.outputStream().use { out ->
                                        copyCapped(stream, out, MAX_BYTES) { ctx.ensureActive() }
                                    }
                                }
                                if (copied > 0L) tmp else {
                                    runCatching { tmp.delete() }
                                    null
                                }
                            } else {
                                null
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (cachedFile != null) {
                        return@withContext FetchResult.Success(cachedFile, deleteAfterUse = true)
                    }

                    val call = client.newCall(Request.Builder().url(httpUrl).build())
                    val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                        if (cause is CancellationException) call.cancel()
                    }
                    var tooLarge = false
                    val downloadedFile: File? = try {
                        call.execute().use { response ->
                            if (!response.isSuccessful) return@use null
                            val body = response.body ?: return@use null
                            if (body.contentLength() > MAX_BYTES) {
                                tooLarge = true
                                return@use null
                            }
                            val tmp = createTempDownloadFile(appContext)
                            val ctx = currentCoroutineContext()
                            val copied = try {
                                body.byteStream().use { stream ->
                                    tmp.outputStream().use { out ->
                                        copyCapped(stream, out, MAX_BYTES) { ctx.ensureActive() }
                                    }
                                }
                            } catch (e: CancellationException) {
                                runCatching { tmp.delete() }
                                throw e
                            } catch (_: Exception) {
                                runCatching { tmp.delete() }
                                return@use null
                            }
                            if (copied < 0L) {
                                runCatching { tmp.delete() }
                                tooLarge = true
                                null
                            } else if (copied == 0L) {
                                runCatching { tmp.delete() }
                                null
                            } else {
                                tmp
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    } finally {
                        cancelHandle.dispose()
                    }

                    if (tooLarge) return@withContext FetchResult.TooLarge
                    if (downloadedFile != null) {
                        return@withContext FetchResult.Success(downloadedFile, deleteAfterUse = true)
                    }

                    if (OfflineImageStore.isIslandImageUrl(trimmed)) {
                        val offline = OfflineImageStore.resolveLocalFile(OfflineImageStore.dir(appContext), trimmed)
                        if (offline != null && offline.length() in 1L..MAX_BYTES) {
                            return@withContext FetchResult.Success(
                                file = offline,
                                deleteAfterUse = false,
                                fromOfflineFallback = true
                            )
                        }
                    }
                    return@withContext FetchResult.NetworkError
                }

                else -> return@withContext FetchResult.InvalidSource()
            }
        }

    private fun createTempDownloadFile(context: Context): File {
        val dir = File(context.cacheDir, "image_download_tmp").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - DOWNLOAD_TMP_TTL_MS
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("mioo_dl_") && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
        return File.createTempFile("mioo_dl_", ".tmp", dir)
    }

    private fun sniffFileHeader(file: File): SniffedImage? {
        val buf = ByteArray(HEADER_SNIFF_BYTES)
        val read = runCatching {
            file.inputStream().use { input ->
                var offset = 0
                while (offset < buf.size) {
                    val n = input.read(buf, offset, buf.size - offset)
                    if (n < 0) break
                    offset += n
                }
                offset
            }
        }.getOrDefault(0)
        return if (read > 0) sniffImageHeader(buf, read) else null
    }

    private fun readExifTransform(file: File): ExifTransform = runCatching {
        val orientation = ExifInterface(file.path)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        parseExifOrientation(orientation)
    }.getOrDefault(ExifTransform(0, flipX = false, flipY = false))

    private fun decodeAndTransform(
        file: File,
        exif: ExifTransform,
        rotationDegrees: Int,
        flipX: Boolean,
        flipY: Boolean
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val normUserRot = normalizeRotationDegrees(rotationDegrees)
        val hasUserTransform = normUserRot != 0 || flipX || flipY
        var sample = computeDecodeSampleSize(bounds.outWidth, bounds.outHeight)
        repeat(4) {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var src: Bitmap? = null
            try {
                src = BitmapFactory.decodeFile(file.path, opts) ?: return null
                if (exif.isIdentity && !hasUserTransform) return src
                val matrix = Matrix()
                if (!exif.isIdentity) {
                    if (exif.flipX || exif.flipY) {
                        matrix.postScale(if (exif.flipX) -1f else 1f, if (exif.flipY) -1f else 1f)
                    }
                    if (exif.rotationDegrees != 0) {
                        matrix.postRotate(exif.rotationDegrees.toFloat())
                    }
                }
                if (flipX || flipY) {
                    matrix.postScale(if (flipX) -1f else 1f, if (flipY) -1f else 1f)
                }
                if (normUserRot != 0) {
                    matrix.postRotate(normUserRot.toFloat())
                }
                val transformed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
                if (transformed !== src) src.recycle()
                return transformed
            } catch (_: OutOfMemoryError) {
                src?.let { if (!it.isRecycled) it.recycle() }
                sample *= 2
            }
        }
        throw OutOfMemoryError("Image too large")
    }

    internal fun normalizeRotationDegrees(degrees: Int): Int = ((degrees % 360) + 360) % 360

    internal fun buildUniqueFilename(
        prefix: String,
        extension: String,
        nowMs: Long = System.currentTimeMillis(),
        seq: Long = filenameSeq.incrementAndGet()
    ): String {
        val safeExt = extension.trim().trimStart('.').lowercase(Locale.ROOT).ifBlank { "jpg" }
        return "${prefix}_${nowMs}_${seq and 0xFFFFL}.$safeExt"
    }

    internal fun isPathWithinRoot(file: File, root: File): Boolean {
        val canonicalFile = file.canonicalFile
        val canonicalRoot = root.canonicalFile
        return canonicalFile == canonicalRoot ||
            canonicalFile.path.startsWith(canonicalRoot.path + File.separator)
    }

    internal fun copyCapped(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long,
        onChunk: () -> Unit = {}
    ): Long {
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            onChunk()
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > maxBytes) return -1L
            output.write(buffer, 0, n)
        }
        return total
    }

    internal fun sniffImageHeader(bytes: ByteArray, length: Int = bytes.size): SniffedImage? {
        if (length >= 6 &&
            matchesAscii(bytes, 0, "GIF8") &&
            (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
            bytes[5] == 'a'.code.toByte()
        ) {
            return SniffedImage("gif", "image/gif", isAnimated = true)
        }
        if (length >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return SniffedImage("png", "image/png")
        }
        if (length >= 12 &&
            matchesAscii(bytes, 0, "RIFF") &&
            matchesAscii(bytes, 8, "WEBP")
        ) {
            val animated = length >= 21 &&
                matchesAscii(bytes, 12, "VP8X") &&
                (bytes[20].toInt() and 0x02) != 0
            return SniffedImage("webp", "image/webp", isAnimated = animated)
        }
        if (length >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return SniffedImage("jpg", "image/jpeg")
        }
        if (length >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
            return SniffedImage("bmp", "image/bmp")
        }
        if (length >= 12 && matchesAscii(bytes, 4, "ftyp")) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII)
            return when (brand) {
                "heic", "heix", "hevc", "hevx" -> SniffedImage("heic", "image/heic")
                "mif1", "msf1" -> SniffedImage("heif", "image/heif")
                "avif" -> SniffedImage("avif", "image/avif")
                "avis" -> SniffedImage("avif", "image/avif", isAnimated = true)
                else -> null
            }
        }
        return null
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, text: String): Boolean {
        if (offset + text.length > bytes.size) return false
        for (i in text.indices) {
            if (bytes[offset + i] != text[i].code.toByte()) return false
        }
        return true
    }

    internal fun parseExifOrientation(orientation: Int): ExifTransform = when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTransform(0, flipX = true, flipY = false)
        ExifInterface.ORIENTATION_ROTATE_180 -> ExifTransform(180, flipX = false, flipY = false)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTransform(0, flipX = false, flipY = true)
        ExifInterface.ORIENTATION_TRANSPOSE -> ExifTransform(270, flipX = true, flipY = false)
        ExifInterface.ORIENTATION_ROTATE_90 -> ExifTransform(90, flipX = false, flipY = false)
        ExifInterface.ORIENTATION_TRANSVERSE -> ExifTransform(90, flipX = true, flipY = false)
        ExifInterface.ORIENTATION_ROTATE_270 -> ExifTransform(270, flipX = false, flipY = false)
        else -> ExifTransform(0, flipX = false, flipY = false)
    }

    internal fun computeDecodeSampleSize(
        width: Int,
        height: Int,
        maxPixels: Long = MAX_TRANSFORM_PIXELS,
        maxEdge: Int = MAX_TRANSFORM_EDGE
    ): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width / sample).toLong() * (height / sample).toLong() > maxPixels ||
            width / sample > maxEdge ||
            height / sample > maxEdge
        ) {
            sample *= 2
        }
        return sample
    }

    private fun toastSync(context: Context, message: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        } else {
            mainHandler.post {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
