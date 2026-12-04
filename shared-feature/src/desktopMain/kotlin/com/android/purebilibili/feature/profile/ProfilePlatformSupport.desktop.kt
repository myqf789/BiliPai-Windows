package com.android.purebilibili.feature.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.ui.wallpaper.isVideoWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO

internal actual suspend fun cropAndEncodeProfileAvatarJpeg(
    context: PlatformContext,
    uriString: String,
): ByteArray = withContext(Dispatchers.IO) {
    val source = PlatformUriInputResolver.resolve(context, uriString) ?: error("无法读取图片")
    val buffered = source.openStream().use { ImageIO.read(it) } ?: error("无法读取图片")
    val side = minOf(buffered.width, buffered.height)
    require(side > 0) { "无法读取图片" }
    val x = (buffered.width - side) / 2
    val y = (buffered.height - side) / 2
    val targetSide = minOf(side, 512)
    val outImg = BufferedImage(targetSide, targetSide, BufferedImage.TYPE_INT_RGB)
    val g: Graphics2D = outImg.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    g.drawImage(buffered, 0, 0, targetSide, targetSide, x, y, x + side, y + side, null)
    g.dispose()
    ByteArrayOutputStream().use { out ->
        check(ImageIO.write(outImg, "jpg", out)) { "编码图片失败" }
        out.toByteArray()
    }
}

internal actual suspend fun importWallpaperImage(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File = withContext(Dispatchers.IO) {
    val source = PlatformUriInputResolver.resolve(context, sourceUri)
    var imported: File? = null
    try {
        var ext = "img"
        val file = copyWallpaperImage(
            destinationDirectory = destinationDirectory,
            openSource = { source?.openStream() },
            validateImage = { candidate ->
                val readers = ImageIO.getImageReaders(ImageIO.createImageInputStream(candidate))
                if (readers.hasNext()) {
                    val reader = readers.next()
                    ext = reader.formatName.lowercase().let { if (it == "jpeg") "jpg" else it }
                    reader.dispose()
                    true
                } else {
                    false
                }
            },
        )
        imported = file
        val renamed = File(file.parentFile, "${file.nameWithoutExtension}.$ext")
        val result = if (renamed == file) file else {
            check(file.renameTo(renamed)) { "无法保存壁纸文件" }
            renamed
        }
        imported = result
        ensureActive()
        result
    } catch (error: Throwable) {
        imported?.delete()
        throw error
    }
}

internal actual suspend fun importWallpaperMedia(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File = withContext(Dispatchers.IO) {
    val isVideo = isVideoWallpaper(sourceUri)
    if (!isVideo) return@withContext importWallpaperImage(context, sourceUri, destinationDirectory)
    if (!destinationDirectory.isDirectory && !destinationDirectory.mkdirs()) {
        throw IOException("无法创建壁纸目录")
    }
    val source = PlatformUriInputResolver.resolve(context, sourceUri)
        ?: throw IOException("无法读取所选视频")
    val ext = source.fileName.substringAfterLast('.', "").lowercase()
        .takeIf { it in setOf("mp4", "m4v", "webm", "mkv", "mov", "3gp") } ?: "mp4"
    val file = File.createTempFile("wallpaper_", ".$ext", destinationDirectory)
    try {
        source.openStream().use { input -> file.outputStream().use { input.copyTo(it) } }
        if (file.length() == 0L) throw IOException("视频文件为空，请选择其他视频")
        ensureActive()
        file
    } catch (error: Throwable) {
        file.delete()
        throw error
    }
}

internal actual fun saveProfileWallpaperBytesToGallery(
    context: PlatformContext,
    bytes: ByteArray,
    fileName: String,
): Boolean = runCatching {
    val dir = File(AppPaths.downloadsDir, "wallpapers").apply { mkdirs() }
    val safeName = fileName.ifBlank { "wallpaper_${System.currentTimeMillis()}.jpg" }
    File(dir, safeName).writeBytes(bytes)
    true
}.getOrDefault(false)

internal actual fun isProfileImageGifUri(
    context: PlatformContext,
    uriString: String,
): Boolean = uriString.substringBefore('?').endsWith(".gif", ignoreCase = true)

@Composable
internal actual fun ProfileSkinVideoSurface(
    videoPath: String,
    loop: Boolean,
    activePlayback: Boolean,
    modifier: Modifier,
) {
    AsyncImage(
        model = File(videoPath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}
