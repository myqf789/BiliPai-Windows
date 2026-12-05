package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.window.DialogProperties
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.ExternalWebPresenter
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.platform.WebPresentationRequest
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.util.BiliImageQualityPolicy
import com.android.purebilibili.core.util.encodeUrlComponentCompat
import com.android.purebilibili.feature.screenshot.PlatformScreenshotBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.UUID
import javax.imageio.ImageIO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage

private const val DESKTOP_PILI_TV_PLAY_B64 =
    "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"

private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

internal actual fun PlatformContext.asCoilPlatformContext(): coil3.PlatformContext =
    coil3.PlatformContext.INSTANCE

internal actual fun dynamicLocalFileImageModel(path: String): Any = File(path)

internal actual fun createDynamicFullScreenDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false)

internal actual fun defaultDynamicCoilImageLoader(context: PlatformContext): ImageLoader =
    SingletonImageLoader.get(coil3.PlatformContext.INSTANCE)

internal actual fun resolveImagePreviewImageLoader(
    context: PlatformContext,
    publicContent: Boolean,
): ImageLoader = if (publicContent) {
    com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(context)
} else {
    SingletonImageLoader.get(coil3.PlatformContext.INSTANCE)
}

internal actual fun ImageRequest.Builder.applyDynamicOriginalImagePolicy(): ImageRequest.Builder = this

internal actual fun ImageRequest.applyDynamicQualityPolicy(
    dataSaver: Boolean,
    listQuality: Int,
    targetWidthPx: Int?,
): ImageRequest {
    val rawUrl = data as? String ?: return this
    val normalizedQuality = ContentDisplayPreferences.normalizeQuality(listQuality)
    val selectedQuality = if (dataSaver) {
        BiliImageQualityPolicy.DATA_SAVER_QUALITY
    } else {
        normalizedQuality.takeIf { it > 0 } ?: BiliImageQualityPolicy.HIGH_QUALITY
    }
    val resolved = BiliImageQualityPolicy.resolveUrlWithMetadata(rawUrl, selectedQuality, targetWidthPx).url
    return if (resolved != rawUrl) newBuilder().data(resolved).build() else this
}

@Composable
internal actual fun rememberDynamicPiliTvPlayPainter(): Painter {
    return remember {
        val bytes = Base64.getDecoder().decode(DESKTOP_PILI_TV_PLAY_B64)
        BitmapPainter(SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap())
    }
}

internal actual fun openDynamicInAppUri(context: PlatformContext, url: String): Boolean = false

internal actual fun openDynamicExternalUrl(
    context: PlatformContext,
    url: String,
    uriHandler: UriHandler,
) {
    val opened = ExternalWebPresenter.open(
        context,
        WebPresentationRequest(url = url),
    )
    if (!opened) {
        runCatching { uriHandler.openUri(url) }
    }
}

internal actual fun launchSystemTextTranslation(context: PlatformContext, text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    val url = "https://translate.google.com/?sl=auto&tl=zh-CN&text=${encodeUrlComponentCompat(trimmed)}&op=translate"
    return ExternalWebPresenter.open(
        context,
        WebPresentationRequest(url = url, title = "翻译正文"),
    )
}

internal actual suspend fun loadDynamicCropBitmap(
    context: PlatformContext,
    source: String,
): PlatformScreenshotBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val localSource = PlatformUriInputResolver.resolve(context, source)
        val buffered = if (localSource != null) {
            localSource.readBytes()?.let { ByteArrayInputStream(it).use(ImageIO::read) }
        } else if (source.startsWith("https://") || source.startsWith("http://")) {
            val conn = URL(source).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.setRequestProperty("Referer", "https://www.bilibili.com/")
                conn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                check(conn.responseCode in 200..299)
                conn.inputStream.use { ImageIO.read(it) }
            } finally {
                conn.disconnect()
            }
        } else null
        buffered?.let(::PlatformScreenshotBitmap)
    }.getOrNull()
}

internal actual suspend fun saveCroppedDynamicBitmapToTempUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
): String = withContext(Dispatchers.IO) {
    val directory = File(AppPaths.cacheDir(context, "dynamic_crops"))
    check(directory.isDirectory || directory.mkdirs()) { "无法保存裁剪图片" }
    val expireBefore = currentEpochMillis() - 7L * 24 * 60 * 60 * 1000
    directory.listFiles()?.filter { it.lastModified() < expireBefore }?.forEach { it.delete() }
    val file = File(directory, "${UUID.randomUUID()}.png")
    try {
        file.outputStream().use { out ->
            check(ImageIO.write(bitmap.image, "png", out)) { "无法保存裁剪图片" }
        }
        check(file.length() <= 15L * 1024 * 1024) { "裁剪后的图片超过 15 MB，请选择更小区域" }
    } catch (e: Exception) {
        file.delete()
        throw e
    }
    file.toURI().toString()
}

@Composable
internal actual fun ImagePreviewDialogWindowEffect(
    isDismissing: Boolean,
    targetColorMode: Int,
) = Unit

actual suspend fun shareImageFromPreview(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
): Boolean {
    val normalizedUrl = normalizeImageUrl(imageUrl)
    if (normalizedUrl.isEmpty()) return false
    return try {
        withOriginalImageFile(context, normalizedUrl, publicContent) { original ->
            val mimeType = originalImageMimeType(original)
            val ext = originalImageExtension(mimeType)
            val cacheDir = File(AppPaths.cacheDir(context, "shared_images")).apply { mkdirs() }
            val expireBefore = currentEpochMillis() - 24L * 60 * 60 * 1000L
            cacheDir.listFiles()?.forEach { if (it.lastModified() < expireBefore) it.delete() }
            val outputFile = File.createTempFile("BiliPai_", ".$ext", cacheDir)
            original.inputStream().use { src -> outputFile.outputStream().use { dst -> src.copyTo(dst, 64 * 1024) } }
            PlatformShareBridge.shareFile(context, outputFile.absolutePath, mimeType, "分享图片")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlatformLog.e("ImagePreview", "Error sharing image on desktop", e)
        false
    }
}

actual suspend fun saveImageToGallery(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
): Boolean {
    return try {
        withOriginalImageFile(context, imageUrl, publicContent) { file ->
            val mimeType = originalImageMimeType(file)
            val extension = originalImageExtension(mimeType)
            val fileName = "BiliPai_${currentEpochMillis()}.$extension"
            if (file.inputStream().use { input ->
                    saveStreamToCustomImageSaveDirectory(context, input, fileName, mimeType)
                }
            ) return@withOriginalImageFile true

            val targetDir = File(AppPaths.downloadsDir(context), "images").apply { mkdirs() }
            val targetFile = File(targetDir, fileName)
            file.inputStream().use { input -> targetFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
            true
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlatformLog.e("ImagePreview", "Error saving image on desktop", e)
        false
    }
}

actual suspend fun saveMotionPhotoToGallery(
    context: PlatformContext,
    imageUrl: String,
    videoUrl: String,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val videoConn = URL(videoUrl).openConnection() as HttpURLConnection
        videoConn.setRequestProperty("Referer", "https://www.bilibili.com/")
        videoConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
        videoConn.connect()
        if (videoConn.responseCode !in 200..299) {
            videoConn.disconnect()
            return@withContext false
        }
        val cacheDir = File(AppPaths.cacheDir(context, "motion_photo")).apply { mkdirs() }
        val tempVideo = File.createTempFile("motion_photo_video_", ".mp4", cacheDir)
        try {
            videoConn.inputStream.use { input -> tempVideo.outputStream().use { input.copyTo(it, 64 * 1024) } }
            videoConn.disconnect()
            val videoSize = tempVideo.length()
            if (videoSize <= 0L) return@withContext false

            val imageConn = URL(normalizeImageUrl(imageUrl)).openConnection() as HttpURLConnection
            imageConn.setRequestProperty("Referer", "https://www.bilibili.com/")
            imageConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            imageConn.connect()
            if (imageConn.responseCode !in 200..299) {
                imageConn.disconnect()
                return@withContext false
            }
            val buffered = imageConn.inputStream.use { ImageIO.read(it) }
            imageConn.disconnect()
            if (buffered == null) return@withContext false

            val jpegBaos = ByteArrayOutputStream()
            ImageIO.write(buffered, "jpg", jpegBaos)
            val jpegBytes = jpegBaos.toByteArray()

            val targetDir = File(AppPaths.downloadsDir(context), "images").apply { mkdirs() }
            val outFile = File(targetDir, "BiliPai_Live_${currentEpochMillis()}.jpg")
            outFile.outputStream().use { out ->
                out.write(jpegBytes)
                tempVideo.inputStream().use { it.copyTo(out, 64 * 1024) }
            }
            true
        } finally {
            tempVideo.delete()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlatformLog.e("ImagePreview", "Error saving motion photo on desktop", e)
        false
    }
}

actual suspend fun saveLivePhotoVideoToGallery(
    context: PlatformContext,
    videoUrl: String,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val connection = URL(videoUrl).openConnection() as HttpURLConnection
        connection.setRequestProperty("Referer", "https://www.bilibili.com/")
        connection.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
        connection.connect()
        if (connection.responseCode !in 200..299) {
            connection.disconnect()
            return@withContext false
        }
        val targetDir = File(AppPaths.downloadsDir(context), "videos").apply { mkdirs() }
        val outFile = File(targetDir, "BiliPai_Live_${currentEpochMillis()}.mp4")
        try {
            connection.inputStream.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            }
            true
        } finally {
            connection.disconnect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PlatformLog.e("ImagePreview", "Error saving live photo video on desktop", e)
        false
    }
}
