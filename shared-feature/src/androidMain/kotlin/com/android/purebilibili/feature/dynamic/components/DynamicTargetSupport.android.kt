package com.android.purebilibili.feature.dynamic.components

import android.animation.ValueAnimator
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.imageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.setWindowNavigationBarColor
import com.android.purebilibili.core.util.originalBiliImage
import com.android.purebilibili.core.util.withBiliImageQuality
import com.android.purebilibili.feature.screenshot.PlatformScreenshotBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.SequenceInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val IMAGE_PREVIEW_SHARE_CACHE_MAX_AGE_MS = 24L * 60 * 60 * 1000L
private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

internal actual fun PlatformContext.asCoilPlatformContext(): coil3.PlatformContext = this

internal actual fun dynamicLocalFileImageModel(path: String): Any = File(path)

internal actual fun createDynamicFullScreenDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

internal actual fun defaultDynamicCoilImageLoader(context: PlatformContext): ImageLoader =
    context.imageLoader

internal actual fun resolveImagePreviewImageLoader(
    context: PlatformContext,
    publicContent: Boolean,
): ImageLoader = if (publicContent) {
    com.android.purebilibili.core.plugin.feed.PublicContentImageLoader.get(context)
} else {
    context.imageLoader
}

internal actual fun ImageRequest.Builder.applyDynamicOriginalImagePolicy(): ImageRequest.Builder =
    originalBiliImage()

internal actual fun ImageRequest.applyDynamicQualityPolicy(
    dataSaver: Boolean,
    listQuality: Int,
    targetWidthPx: Int?,
): ImageRequest = withBiliImageQuality(
    dataSaver = dataSaver,
    listQuality = listQuality,
    targetWidthPx = targetWidthPx,
)

@Composable
internal actual fun rememberDynamicPiliTvPlayPainter(): Painter {
    val context = LocalContext.current
    val fallbackIcon = rememberAppPlayIcon()
    val resId = remember(context) {
        context.resources.getIdentifier("ic_pili_tv_play", "drawable", context.packageName)
    }
    val bitmapPainter = remember(context, resId) {
        if (resId != 0) {
            runCatching {
                ContextCompat.getDrawable(context, resId)?.toBitmap()?.asImageBitmap()?.let(::BitmapPainter)
            }.getOrNull()
        } else {
            null
        }
    }
    return bitmapPainter ?: rememberVectorPainter(fallbackIcon)
}

internal actual fun openDynamicInAppUri(context: PlatformContext, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .setPackage(context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}

internal actual fun openDynamicExternalUrl(
    context: PlatformContext,
    url: String,
    uriHandler: UriHandler,
) {
    val externalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val externalPackage = context.packageManager.queryIntentActivities(
        externalIntent,
        PackageManager.MATCH_DEFAULT_ONLY,
    ).firstOrNull { it.activityInfo?.packageName != context.packageName }
        ?.activityInfo
        ?.packageName

    val launchedExternally = if (!externalPackage.isNullOrBlank()) {
        runCatching { context.startActivity(externalIntent.setPackage(externalPackage)) }.isSuccess
    } else {
        false
    }
    if (!launchedExternally) {
        runCatching { uriHandler.openUri(url) }
    }
}

internal actual fun launchSystemTextTranslation(context: PlatformContext, text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    val translateIntent = Intent(Intent.ACTION_TRANSLATE).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, trimmed)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (translateIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(translateIntent)
        return true
    }
    val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_PROCESS_TEXT, trimmed)
        putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (processTextIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(
            Intent.createChooser(processTextIntent, "翻译正文").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
    return false
}

internal actual suspend fun loadDynamicCropBitmap(
    context: PlatformContext,
    source: String,
): PlatformScreenshotBitmap? {
    val result = SingletonImageLoader.get(context).execute(
        ImageRequest.Builder(context)
            .data(source)
            .size(4096, 4096)
            .allowHardware(false)
            .apply {
                if (source.startsWith("https://") || source.startsWith("http://")) {
                    httpHeaders(NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build())
                }
            }
            .build(),
    )
    return (result as? SuccessResult)?.image?.toBitmap()?.let(::PlatformScreenshotBitmap)
}

internal actual suspend fun saveCroppedDynamicBitmapToTempUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
): String = withContext(Dispatchers.IO) {
    val directory = File(context.cacheDir, "dynamic_crops")
    check(directory.isDirectory || directory.mkdirs()) { "无法保存裁剪图片" }
    val expireBefore = currentEpochMillis() - 7L * 24 * 60 * 60 * 1000
    directory.listFiles()?.filter { it.lastModified() < expireBefore }?.forEach { it.delete() }
    val file = File(directory, "${UUID.randomUUID()}.png")
    try {
        file.outputStream().use {
            check(bitmap.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) { "无法保存裁剪图片" }
        }
        check(file.length() <= 15L * 1024 * 1024) { "裁剪后的图片超过 15 MB，请选择更小区域" }
    } catch (e: Exception) {
        file.delete()
        throw e
    }
    Uri.fromFile(file).toString()
}

private fun animateWindowNavigationBarColor(window: Window?, targetColor: Int, durationMillis: Long = 180L) {
    if (window == null) return
    val from = window.navigationBarColor
    if (from == targetColor) return
    ValueAnimator.ofArgb(from, targetColor).apply {
        duration = durationMillis
        addUpdateListener { setWindowNavigationBarColor(window, it.animatedValue as Int) }
        start()
    }
}

@Composable
internal actual fun ImagePreviewDialogWindowEffect(
    isDismissing: Boolean,
    targetColorMode: Int,
) {
    val context = LocalContext.current
    val previewHostView = LocalView.current

    SideEffect {
        ((previewHostView.parent as? DialogWindowProvider) ?: (previewHostView as? DialogWindowProvider))
            ?.window?.let { window ->
                window.setWindowAnimations(0)
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount(0f)
            }
    }

    val activity = remember(context) {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return@remember ctx
            ctx = ctx.baseContext
        }
        null
    }
    val window = remember(activity) { activity?.window }
    val insetsController = remember(window) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val originalNavBarColor = remember(window) { window?.navigationBarColor ?: android.graphics.Color.BLACK }
    val originalNavBarsLight = remember(insetsController) { insetsController?.isAppearanceLightNavigationBars }

    DisposableEffect(window, insetsController) {
        animateWindowNavigationBarColor(window, Color.Transparent.toArgb())
        insetsController?.isAppearanceLightNavigationBars = false

        onDispose {
            animateWindowNavigationBarColor(window, originalNavBarColor)
            originalNavBarsLight?.let { light ->
                insetsController?.isAppearanceLightNavigationBars = light
            }
        }
    }

    LaunchedEffect(previewHostView, targetColorMode) {
        val dialogWindow = ((previewHostView.parent as? DialogWindowProvider)
            ?: (previewHostView as? DialogWindowProvider))?.window
        if (dialogWindow != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            dialogWindow.colorMode = targetColorMode
        }
    }
    DisposableEffect(previewHostView) {
        onDispose {
            val dialogWindow = ((previewHostView.parent as? DialogWindowProvider)
                ?: (previewHostView as? DialogWindowProvider))?.window
            if (dialogWindow != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                dialogWindow.colorMode = ActivityInfo.COLOR_MODE_DEFAULT
            }
        }
    }
}

actual suspend fun shareImageFromPreview(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
): Boolean {
    val normalizedUrl = normalizeImageUrl(imageUrl)
    if (normalizedUrl.isEmpty()) return false
    val prepared = try {
        createImagePreviewShareFile(context, normalizedUrl, publicContent)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        PlatformLog.e("ImagePreview", "Error preparing original image share", error)
        null
    } ?: return false
    val (sharedFile, mimeType) = prepared

    return withContext(Dispatchers.Main.immediate) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                sharedFile,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "BiliPai image", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "分享图片").apply {
                putExtra(Intent.EXTRA_TITLE, "分享图片")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            PlatformLog.e("ImagePreview", "Error sharing image", e)
            false
        }
    }
}

private suspend fun createImagePreviewShareFile(
    context: Context,
    imageUrl: String,
    publicContent: Boolean,
): Pair<File, String> = withOriginalImageFile(context, imageUrl, publicContent) { original ->
    val mimeType = originalImageMimeType(original)
    val cacheDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
    cleanupImagePreviewShareCache(cacheDir)
    val outputFile = File.createTempFile("BiliPai_", ".${originalImageExtension(mimeType)}", cacheDir)
    try {
        original.inputStream().use { source ->
            outputFile.outputStream().use { target -> source.copyTo(target, 64 * 1024) }
        }
        currentCoroutineContext().ensureActive()
        outputFile to mimeType
    } catch (error: Throwable) {
        outputFile.delete()
        throw error
    }
}

private fun cleanupImagePreviewShareCache(cacheDir: File) {
    val expireBefore = currentEpochMillis() - IMAGE_PREVIEW_SHARE_CACHE_MAX_AGE_MS
    cacheDir.listFiles()?.forEach { file ->
        if (file.lastModified() < expireBefore) {
            file.delete()
        }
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

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, resolveDefaultImageMediaStoreRelativePath())
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withOriginalImageFile false
            var saved = false
            try {
                val output = resolver.openOutputStream(uri) ?: return@withOriginalImageFile false
                output.use { sink -> file.inputStream().use { it.copyTo(sink, 64 * 1024) } }
                currentCoroutineContext().ensureActive()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    check(resolver.update(uri, values, null, null) > 0)
                }
                saved = true
                true
            } finally {
                if (!saved) resolver.delete(uri, null, null)
            }
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        PlatformLog.e("ImagePreview", "Error saving original image", error)
        false
    }
}

actual suspend fun saveMotionPhotoToGallery(
    context: PlatformContext,
    imageUrl: String,
    videoUrl: String,
): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            val videoConn = URL(videoUrl).openConnection() as HttpURLConnection
            videoConn.setRequestProperty("Referer", "https://www.bilibili.com/")
            videoConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            videoConn.connect()
            if (videoConn.responseCode !in 200..299) {
                PlatformLog.e("ImagePreview", "Failed to download live video: ${videoConn.responseCode}")
                return@withContext false
            }
            val tempVideoFile = File.createTempFile("motion_photo_video_", ".mp4", context.cacheDir)
            var videoSize = 0L
            try {
                videoConn.inputStream.use { input ->
                    tempVideoFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                }
                videoSize = tempVideoFile.length()
                if (videoSize <= 0L) {
                    tempVideoFile.delete()
                    PlatformLog.e("ImagePreview", "Live video download produced an empty file")
                    return@withContext false
                }
            } catch (e: Exception) {
                tempVideoFile.delete()
                throw e
            } finally {
                videoConn.disconnect()
            }

            val imageConn = URL(normalizeImageUrl(imageUrl)).openConnection() as HttpURLConnection
            imageConn.setRequestProperty("Referer", "https://www.bilibili.com/")
            imageConn.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            imageConn.connect()
            if (imageConn.responseCode !in 200..299) {
                imageConn.disconnect()
                tempVideoFile.delete()
                PlatformLog.e("ImagePreview", "Failed to download image: ${imageConn.responseCode}")
                return@withContext false
            }
            val bitmap = imageConn.inputStream.use { BitmapFactory.decodeStream(it) }
            imageConn.disconnect()
            if (bitmap == null) {
                tempVideoFile.delete()
                return@withContext false
            }

            val rawJpegStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, rawJpegStream)
            val rawJpegBytes = rawJpegStream.toByteArray()

            var jpegWithExif = rawJpegBytes
            try {
                val tempFile = File.createTempFile("motion_photo_temp_", ".jpg", context.cacheDir)
                try {
                    tempFile.outputStream().use { it.write(rawJpegBytes) }
                    val exif = ExifInterface(tempFile.absolutePath)
                    exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
                    exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
                    val now = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
                    exif.setAttribute(ExifInterface.TAG_DATETIME, now)
                    exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, now)
                    exif.saveAttributes()
                    jpegWithExif = tempFile.readBytes()
                } finally {
                    tempFile.delete()
                }
            } catch (e: Exception) {
                PlatformLog.w("ImagePreview", "Failed to write EXIF attributes, fallback to raw JPEG", e)
            }

            val xmpString = buildMotionPhotoXmpString(videoSize)
            val xmpNamespace = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.UTF_8)
            val xmpPayload = xmpString.toByteArray(Charsets.UTF_8)
            val app1PayloadLen = xmpNamespace.size + xmpPayload.size
            val app1Len = app1PayloadLen + 2
            val app1Segment = ByteArrayOutputStream().apply {
                write(0xFF)
                write(0xE1)
                write((app1Len shr 8) and 0xFF)
                write(app1Len and 0xFF)
                write(xmpNamespace)
                write(xmpPayload)
            }.toByteArray()

            var insertPos = 2
            var offset = 2
            while (offset + 4 < jpegWithExif.size) {
                if ((jpegWithExif[offset].toInt() and 0xFF) != 0xFF) break
                val marker = jpegWithExif[offset + 1].toInt() and 0xFF
                if (marker == 0xDA || marker == 0xD9) break
                val segLen = ((jpegWithExif[offset + 2].toInt() and 0xFF) shl 8) or (jpegWithExif[offset + 3].toInt() and 0xFF)
                if (marker == 0xE1 && offset + 8 <= jpegWithExif.size) {
                    val isExif = jpegWithExif[offset + 4] == 'E'.code.toByte() &&
                        jpegWithExif[offset + 5] == 'x'.code.toByte() &&
                        jpegWithExif[offset + 6] == 'i'.code.toByte() &&
                        jpegWithExif[offset + 7] == 'f'.code.toByte()
                    if (isExif) {
                        insertPos = offset + 2 + segLen
                        break
                    }
                }
                offset += 2 + segLen
            }

            val jpegSegmentBytes = ByteArrayOutputStream(jpegWithExif.size + app1Segment.size).apply {
                write(jpegWithExif, 0, insertPos)
                write(app1Segment)
                write(jpegWithExif, insertPos, jpegWithExif.size - insertPos)
            }.toByteArray()

            val fileName = "BiliPai_Live_${currentEpochMillis()}.jpg"
            val motionPhotoCombinedStream = SequenceInputStream(
                Collections.enumeration(listOf(jpegSegmentBytes.inputStream(), tempVideoFile.inputStream())),
            )
            val savedToCustomDirectory = motionPhotoCombinedStream.use { input ->
                saveStreamToCustomImageSaveDirectory(context, input, fileName, "image/jpeg")
            }
            if (savedToCustomDirectory) {
                tempVideoFile.delete()
                PlatformLog.d("ImagePreview", "Motion photo saved to custom directory: $fileName")
                return@withContext true
            }

            var insertedUri: Uri? = null
            var savedRelativePath: String? = null
            val targetPaths = listOf(
                "DCIM/BiliPai",
                resolveDefaultImageMediaStoreRelativePath(),
                "DCIM",
                "Pictures",
            )
            for (relPath in targetPaths) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, relPath)
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                try {
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        insertedUri = uri
                        savedRelativePath = relPath
                        break
                    }
                } catch (e: Exception) {
                    PlatformLog.w("ImagePreview", "Failed to insert MediaStore into $relPath: ${e.message}")
                }
            }

            if (insertedUri == null) {
                val fallbackValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                insertedUri = try {
                    context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, fallbackValues)
                } catch (e: Exception) {
                    PlatformLog.e("ImagePreview", "Fallback insert MediaStore failed", e)
                    null
                }
            }

            val uri = insertedUri ?: run {
                tempVideoFile.delete()
                return@withContext false
            }

            val writeSuccess = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(jpegSegmentBytes)
                    tempVideoFile.inputStream().use { videoInput ->
                        videoInput.copyTo(outputStream, 64 * 1024)
                    }
                    outputStream.flush()
                }
                true
            }.getOrDefault(false)

            if (!writeSuccess) {
                tempVideoFile.delete()
                runCatching { context.contentResolver.delete(uri, null, null) }
                return@withContext false
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                runCatching { context.contentResolver.update(uri, finishValues, null, null) }
            }

            runCatching {
                val projection = arrayOf(MediaStore.Images.Media.DATA)
                var filePath = context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
                if (filePath.isNullOrBlank() && savedRelativePath != null) {
                    val root = Environment.getExternalStorageDirectory()
                    filePath = File(root, "$savedRelativePath/$fileName").absolutePath
                }
                if (!filePath.isNullOrBlank()) {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(filePath),
                        arrayOf("image/jpeg"),
                    ) { path, scannedUri ->
                        PlatformLog.d("ImagePreview", "MediaScanner indexed: $path -> $scannedUri")
                    }
                }
            }

            tempVideoFile.delete()
            true
        } catch (e: Exception) {
            PlatformLog.e("ImagePreview", "Error saving motion photo", e)
            false
        }
    }
}

actual suspend fun saveLivePhotoVideoToGallery(
    context: PlatformContext,
    videoUrl: String,
): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            val connection = URL(videoUrl).openConnection() as HttpURLConnection
            connection.setRequestProperty("Referer", "https://www.bilibili.com/")
            connection.setRequestProperty("User-Agent", BROWSER_USER_AGENT)
            connection.connect()

            if (connection.responseCode !in 200..299) {
                PlatformLog.e("ImagePreview", "Failed to download live video: ${connection.responseCode}")
                return@withContext false
            }

            val fileName = "BiliPai_Live_${currentEpochMillis()}.mp4"
            val mimeType = "video/mp4"
            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/BiliPai")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val uri = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                contentValues,
            ) ?: run {
                connection.inputStream.close()
                connection.disconnect()
                return@withContext false
            }

            connection.inputStream.use { input ->
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    input.copyTo(outputStream, 64 * 1024)
                }
            }
            connection.disconnect()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, contentValues, null, null)
            }
            true
        } catch (e: Exception) {
            PlatformLog.e("ImagePreview", "Error saving live photo video", e)
            false
        }
    }
}

private fun buildMotionPhotoXmpString(videoSize: Long): String = """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""
        xmlns:Camera="http://ns.google.com/photos/1.0/camera/"
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:MiCamera="http://ns.xiaomi.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
        Camera:MotionPhoto="1"
        Camera:MotionPhotoVersion="1"
        Camera:MotionPhotoPresentationTimestampUs="0"
        GCamera:MotionPhoto="1"
        GCamera:MotionPhotoVersion="1"
        GCamera:MotionPhotoPresentationTimestampUs="0"
        GCamera:MicroVideo="1"
        GCamera:MicroVideoVersion="1"
        GCamera:MicroVideoOffset="$videoSize"
        GCamera:MicroVideoPresentationTimestampUs="0"
        MiCamera:MotionPhoto="1"
        MiCamera:MotionPhotoVersion="1"
        MiCamera:MotionPhotoPresentationTimestampUs="0">
      <Camera:MotionPhoto>1</Camera:MotionPhoto>
      <Camera:MotionPhotoVersion>1</Camera:MotionPhotoVersion>
      <Camera:MotionPhotoPresentationTimestampUs>0</Camera:MotionPhotoPresentationTimestampUs>
      <GCamera:MotionPhoto>1</GCamera:MotionPhoto>
      <GCamera:MotionPhotoVersion>1</GCamera:MotionPhotoVersion>
      <GCamera:MotionPhotoPresentationTimestampUs>0</GCamera:MotionPhotoPresentationTimestampUs>
      <GCamera:MicroVideo>1</GCamera:MicroVideo>
      <GCamera:MicroVideoVersion>1</GCamera:MicroVideoVersion>
      <GCamera:MicroVideoOffset>$videoSize</GCamera:MicroVideoOffset>
      <GCamera:MicroVideoPresentationTimestampUs>0</GCamera:MicroVideoPresentationTimestampUs>
      <MiCamera:MotionPhoto>1</MiCamera:MotionPhoto>
      <MiCamera:MotionPhotoVersion>1</MiCamera:MotionPhotoVersion>
      <MiCamera:MotionPhotoPresentationTimestampUs>0</MiCamera:MotionPhotoPresentationTimestampUs>
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
                Item:Mime="image/jpeg"
                Item:Semantic="Primary"
                Item:Length="0"
                Item:Padding="0"/>
          </rdf:li>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
                Item:Mime="video/mp4"
                Item:Semantic="MotionPhoto"
                Item:Length="$videoSize"
                Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
""".trimIndent()
