package com.android.purebilibili.feature.profile

import android.app.Activity
import android.content.ContentValues
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.lifecycle.AbandonableResource
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.wallpaper.isVideoWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

internal actual suspend fun cropAndEncodeProfileAvatarJpeg(
    context: PlatformContext,
    uriString: String,
): ByteArray = withContext(Dispatchers.IO) {
    val uri = Uri.parse(uriString)
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsInput = resolver.openInputStream(uri) ?: error("无法读取图片")
    boundsInput.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法读取图片" }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
    val image = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: error("无法读取图片")
    try {
        val side = minOf(image.width, image.height)
        val square = Bitmap.createBitmap(image, (image.width - side) / 2, (image.height - side) / 2, side, side)
        try {
            val scaled = Bitmap.createScaledBitmap(square, minOf(side, 512), minOf(side, 512), true)
            try {
                ByteArrayOutputStream().use { out ->
                    check(scaled.compress(Bitmap.CompressFormat.JPEG, 90, out))
                    out.toByteArray()
                }
            } finally {
                if (scaled !== square) scaled.recycle()
            }
        } finally {
            if (square !== image) square.recycle()
        }
    } finally {
        image.recycle()
    }
}

internal actual suspend fun importWallpaperImage(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File {
    val source = Uri.parse(sourceUri)
    var imported: File? = null
    try {
        return withContext(Dispatchers.IO) {
            var mimeType: String? = null
            val file = copyWallpaperImage(
                destinationDirectory = destinationDirectory,
                openSource = { context.contentResolver.openInputStream(source) },
                validateImage = { candidate ->
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(candidate.absolutePath, options)
                    mimeType = options.outMimeType
                    options.outWidth > 0 && options.outHeight > 0
                },
            )
            imported = file
            val extension = when (mimeType) {
                "image/gif" -> "gif"
                "image/webp" -> "webp"
                "image/png" -> "png"
                "image/jpeg" -> "jpg"
                else -> "img"
            }
            val renamed = File(file.parentFile, "${file.nameWithoutExtension}.$extension")
            val result = if (renamed == file) file else {
                check(file.renameTo(renamed)) { "无法保存壁纸文件" }
                renamed
            }
            imported = result
            ensureActive()
            result
        }
    } catch (error: Throwable) {
        imported?.delete()
        throw error
    }
}

internal actual suspend fun importWallpaperMedia(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File {
    val source = Uri.parse(sourceUri)
    val video = withContext(Dispatchers.IO) {
        context.contentResolver.getType(source)?.startsWith("video/") == true ||
            isVideoWallpaper(sourceUri)
    }
    if (!video) return importWallpaperImage(context, sourceUri, destinationDirectory)
    var imported: File? = null
    try {
        return withContext(Dispatchers.IO) {
            if (!destinationDirectory.isDirectory && !destinationDirectory.mkdirs()) {
                throw IOException("无法创建壁纸目录")
            }
            val extension = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(context.contentResolver.getType(source).orEmpty())
                ?.takeIf { isVideoWallpaper("wallpaper.$it") }
                ?: source.lastPathSegment?.substringAfterLast('.', "")?.takeIf {
                    it.lowercase() in setOf("mp4", "m4v", "webm", "mkv", "mov", "3gp")
                } ?: "video"
            val file = File.createTempFile("wallpaper_", ".$extension", destinationDirectory)
            imported = file
            val input = context.contentResolver.openInputStream(source)
                ?: throw IOException("无法读取所选视频")
            input.use { stream -> file.outputStream().use { stream.copyTo(it) } }
            if (file.length() == 0L) throw IOException("视频文件为空，请选择其他视频")
            val metadata = MediaMetadataRetriever()
            try {
                runCatching { metadata.setDataSource(file.absolutePath) }.getOrElse {
                    throw IOException("视频损坏或格式不受支持", it)
                }
                val width = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                if (width <= 0) throw IOException("视频损坏或格式不受支持")
            } finally {
                metadata.release()
            }
            imported = file
            ensureActive()
            file
        }
    } catch (error: Throwable) {
        imported?.delete()
        throw error
    }
}

internal actual fun saveProfileWallpaperBytesToGallery(
    context: PlatformContext,
    bytes: ByteArray,
    fileName: String,
): Boolean {
    return try {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BiliPai")
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return false
        resolver.openOutputStream(uri)?.use { output -> output.write(bytes) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}

internal actual fun isProfileImageGifUri(
    context: PlatformContext,
    uriString: String,
): Boolean = runCatching {
    context.contentResolver.getType(Uri.parse(uriString))?.equals("image/gif", ignoreCase = true) == true
}.getOrDefault(false) || uriString.substringBefore('?').endsWith(".gif", ignoreCase = true)

@Composable
@android.annotation.SuppressLint("UnsafeOptInUsageError")
internal actual fun ProfileSkinVideoSurface(
    videoPath: String,
    loop: Boolean,
    activePlayback: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    val player = remember(videoPath) {
        AbandonableResource(
            ExoPlayer.Builder(context).build(),
        ) { it.release() }
    }.value

    DisposableEffect(player, videoPath) {
        player.volume = 0f
        player.repeatMode = repeatMode
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(videoPath))))
        player.prepare()
        onDispose {
            player.release()
        }
    }

    DisposableEffect(player, activePlayback) {
        if (activePlayback) {
            player.play()
        } else {
            player.pause()
        }
        onDispose {
            player.pause()
        }
    }

    SideEffect {
        player.repeatMode = repeatMode
        if (!activePlayback) player.pause()
    }

    AndroidView(
        factory = { viewContext -> ProfileSkinVideoView(viewContext).apply { this.player = player } },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}

@Composable
internal actual fun ProfileImmersiveSystemBarsEffect(
    context: PlatformContext,
    shouldControlSystemBars: Boolean,
    lightStatusBars: Boolean,
) {
    val view = LocalView.current
    DisposableEffect(context, view, shouldControlSystemBars, lightStatusBars) {
        val window = (context as? Activity)?.window
        val insetsController = if (window != null) {
            WindowInsetsControllerCompat(window, view)
        } else null
        val originalStatusBarColor = window?.let {
            com.android.purebilibili.core.ui.getWindowStatusBarColor(it)
        } ?: android.graphics.Color.TRANSPARENT
        val originalNavBarColor = window?.let {
            com.android.purebilibili.core.ui.getWindowNavigationBarColor(it)
        } ?: android.graphics.Color.TRANSPARENT
        val originalLightStatusBars = insetsController?.isAppearanceLightStatusBars ?: true
        val originalLightNavigationBars = insetsController?.isAppearanceLightNavigationBars ?: true

        if (shouldControlSystemBars && window != null) {
            com.android.purebilibili.core.ui.AppWindowSystemUiController.ensureEdgeToEdge(window)
            com.android.purebilibili.core.ui.setWindowStatusBarColor(window, Color.Transparent.toArgb())
            com.android.purebilibili.core.ui.setWindowNavigationBarColor(window, Color.Transparent.toArgb())
            insetsController?.isAppearanceLightStatusBars = lightStatusBars
            insetsController?.isAppearanceLightNavigationBars = lightStatusBars
        }

        onDispose {
            if (shouldControlSystemBars && window != null && insetsController != null) {
                com.android.purebilibili.core.ui.setWindowStatusBarColor(window, originalStatusBarColor)
                com.android.purebilibili.core.ui.setWindowNavigationBarColor(window, originalNavBarColor)
                insetsController.isAppearanceLightStatusBars = originalLightStatusBars
                insetsController.isAppearanceLightNavigationBars = originalLightNavigationBars
            }
        }
    }
}

internal actual fun isValidProfileImageFile(file: File): Boolean {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, options)
    return options.outWidth > 0 && options.outHeight > 0
}
