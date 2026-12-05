package com.android.purebilibili.feature.screenshot

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.PlatformLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.awt.Color
import java.awt.Font
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Robot
import java.awt.Window
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

private const val DESKTOP_SCREENSHOT_TAG = "DesktopScreenshot"
private const val SHARED_WATERMARK_PREFIX = "bilipai_watermark_"
private const val SHARED_WATERMARK_TTL_MS = 24L * 60 * 60 * 1000

actual class PlatformScreenshotBitmap(val image: BufferedImage) {
    actual val width: Int get() = image.width
    actual val height: Int get() = image.height

    actual fun toComposeImageBitmap(): ImageBitmap {
        val baos = ByteArrayOutputStream()
        ImageIO.write(image, "png", baos)
        return Image.makeFromEncoded(baos.toByteArray()).toComposeImageBitmap()
    }

    actual fun recycle() = Unit
}

actual fun cropAppScreenshotBitmap(
    bitmap: PlatformScreenshotBitmap,
    cropRect: AppScreenshotCropRect,
): PlatformScreenshotBitmap? = runCatching {
    val sub = bitmap.image.getSubimage(
        cropRect.left.coerceIn(0, (bitmap.width - 1).coerceAtLeast(0)),
        cropRect.top.coerceIn(0, (bitmap.height - 1).coerceAtLeast(0)),
        cropRect.width.coerceAtLeast(1).coerceAtMost(bitmap.width - cropRect.left),
        cropRect.height.coerceAtLeast(1).coerceAtMost(bitmap.height - cropRect.top),
    )
    val copy = BufferedImage(sub.width, sub.height, BufferedImage.TYPE_INT_ARGB)
    val g = copy.createGraphics()
    try {
        g.drawImage(sub, 0, 0, null)
    } finally {
        g.dispose()
    }
    PlatformScreenshotBitmap(copy)
}.getOrNull()

actual suspend fun captureCurrentAppWindow(context: PlatformContext): PlatformScreenshotBitmap? = withContext(Dispatchers.IO) {
    if (GraphicsEnvironment.isHeadless()) return@withContext null
    runCatching {
        val activeWindow = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            ?: Window.getWindows().firstOrNull { it.isShowing && it.width > 0 && it.height > 0 }
            ?: return@runCatching null
        val bounds: Rectangle = activeWindow.bounds
        if (bounds.width <= 0 || bounds.height <= 0) return@runCatching null
        val robot = Robot()
        val captured = robot.createScreenCapture(bounds)
        PlatformScreenshotBitmap(captured)
    }.onFailure { err ->
        PlatformLog.w(DESKTOP_SCREENSHOT_TAG, "Desktop window capture failed: ${err.message}")
    }.getOrNull()
}

actual suspend fun captureAndSaveAppScreenshot(
    context: PlatformContext,
    timestampMs: Long,
): AppScreenshotResult = captureAndSaveAppScreenshotImage(context, timestampMs).result

actual suspend fun captureAndSaveAppScreenshotImage(
    context: PlatformContext,
    timestampMs: Long,
    includeBrandWatermark: Boolean,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext?,
): AppScreenshotSavedImage {
    val captured = captureCurrentAppWindow(context)
        ?: return AppScreenshotSavedImage(AppScreenshotResult.CaptureFailed)
    val fileName = buildAppScreenshotFileName(timestampMs)
    val finalImg = if (includeBrandWatermark) {
        composeAppScreenshotWithTopWatermark(context, captured, isDarkTheme, watermarkContext)
    } else captured
    val saved = saveAppScreenshotBitmapToGalleryUri(context, finalImg, fileName)
    return if (saved != null) AppScreenshotSavedImage(AppScreenshotResult.Success, saved)
    else AppScreenshotSavedImage(AppScreenshotResult.SaveFailed)
}

actual suspend fun saveAppScreenshotBitmapToGallery(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String,
): Boolean = saveAppScreenshotBitmapToGalleryUri(context, bitmap, fileName) != null

actual suspend fun saveAppScreenshotBitmapToGalleryUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(AppPaths.downloadsDir(context.appScopeContext()), "Screenshots").apply { mkdirs() }
        val target = File(dir, fileName.ifBlank { buildAppScreenshotFileName() })
        ImageIO.write(bitmap.image, "png", target)
        target.absolutePath
    }.onFailure { err ->
        PlatformLog.e(DESKTOP_SCREENSHOT_TAG, "Failed to save screenshot on desktop", err)
    }.getOrNull()
}

actual fun shareAppScreenshot(context: PlatformContext, savedPathOrUri: String): Boolean =
    PlatformShareBridge.shareFile(context, savedPathOrUri, "image/png", "分享截图")

actual suspend fun composeAppScreenshotWithTopWatermark(
    context: PlatformContext,
    source: PlatformScreenshotBitmap,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext?,
): PlatformScreenshotBitmap = withContext(Dispatchers.Default) {
    val width = source.width.coerceAtLeast(1)
    val sourceHeight = source.height.coerceAtLeast(1)
    val spec = resolveAppScreenshotWatermarkHeaderSpec(
        imageWidthPx = width,
        hasMetaSubtitle = watermarkContext?.metaText()?.isNotBlank() == true,
    )
    val headerHeight = spec.headerHeightPx
    val output = BufferedImage(width, headerHeight + sourceHeight, BufferedImage.TYPE_INT_ARGB)
    val g = output.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = if (isDarkTheme) Color(18, 19, 24) else Color(248, 248, 250)
        g.fillRect(0, 0, width, headerHeight + sourceHeight)

        val primaryColor = if (isDarkTheme) Color(241, 242, 246) else Color(24, 26, 32)
        val secondaryColor = if (isDarkTheme) Color(168, 172, 184) else Color(112, 118, 128)
        val dividerColor = if (isDarkTheme) Color(255, 255, 255, 44) else Color(0, 0, 0, 28)

        val padH = spec.horizontalPaddingPx
        val iconSize = spec.iconSizePx
        val iconTop = (headerHeight - iconSize) / 2
        g.color = Color(251, 114, 153)
        g.fillRoundRect(padH, iconTop, iconSize, iconSize, (iconSize * 0.24).toInt(), (iconSize * 0.24).toInt())

        val textStart = padH + iconSize + spec.iconTextGapPx
        val cleanTitle = watermarkContext?.title?.trim()?.takeIf { it.isNotEmpty() } ?: "BiliPai"
        val cleanMeta = watermarkContext?.metaText()?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBvid = watermarkContext?.bvid?.trim()?.takeIf { it.isNotEmpty() }

        g.color = primaryColor
        g.font = Font(Font.SANS_SERIF, Font.BOLD, spec.titleTextPx.toInt().coerceAtLeast(12))
        if (cleanMeta == null && cleanBvid == null) {
            g.drawString(cleanTitle, textStart, headerHeight / 2 + spec.titleTextPx.toInt() / 3)
        } else {
            g.drawString(cleanTitle, textStart, headerHeight / 2 - 4)
            g.color = secondaryColor
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, spec.metaTextPx.toInt().coerceAtLeast(10))
            val metaLine = listOfNotNull(cleanMeta, cleanBvid).joinToString(" · ")
            g.drawString(metaLine, textStart, headerHeight / 2 + spec.metaTextPx.toInt() + 4)
        }

        g.color = dividerColor
        g.drawLine(0, headerHeight - 1, width, headerHeight - 1)
        g.drawImage(source.image, 0, headerHeight, null)
    } finally {
        g.dispose()
    }
    PlatformScreenshotBitmap(output)
}

actual suspend fun cacheWatermarkedScreenshotForShare(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    timestampMs: Long,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(AppPaths.cacheDir(context.appScopeContext(), "shared_images")).apply { mkdirs() }
        dir.listFiles()
            ?.filter { it.name.startsWith(SHARED_WATERMARK_PREFIX) && timestampMs - it.lastModified() > SHARED_WATERMARK_TTL_MS }
            ?.forEach { it.delete() }
        val file = File(dir, "${SHARED_WATERMARK_PREFIX}${timestampMs}.png")
        ImageIO.write(bitmap.image, "png", file)
        file.absolutePath
    }.onFailure { err ->
        PlatformLog.e(DESKTOP_SCREENSHOT_TAG, "Failed to cache screenshot", err)
    }.getOrNull()
}

actual fun renderAppIconScreenshotBitmap(context: PlatformContext, sizePx: Int): PlatformScreenshotBitmap? {
    val safeSize = sizePx.coerceAtLeast(1)
    val img = BufferedImage(safeSize, safeSize, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(251, 114, 153)
        g.fillRoundRect(0, 0, safeSize, safeSize, (safeSize * 0.24).toInt(), (safeSize * 0.24).toInt())
        g.color = Color.WHITE
        g.font = Font(Font.SANS_SERIF, Font.BOLD, (safeSize * 0.55f).toInt().coerceAtLeast(10))
        val fm = g.fontMetrics
        val x = (safeSize - fm.stringWidth("B")) / 2
        val y = (safeSize - fm.height) / 2 + fm.ascent
        g.drawString("B", x, y)
    } finally {
        g.dispose()
    }
    return PlatformScreenshotBitmap(img)
}
