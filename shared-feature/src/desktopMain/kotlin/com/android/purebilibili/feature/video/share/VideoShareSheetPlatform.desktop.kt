package com.android.purebilibili.feature.video.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.ExternalWebPresenter
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.core.platform.WebPresentationRequest
import com.android.purebilibili.core.util.FormatUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

@Composable
internal actual fun VideoShareTargetAppIconBadge(
    packageName: String?,
    modifier: Modifier,
): Boolean = false

internal actual suspend fun prepareVideoShareCardMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
): PreparedVideoShareMedia? = withContext(Dispatchers.IO) {
    runCatching {
        val pngBytes = renderDesktopShareCardPng(payload) ?: return@runCatching null
        val cacheDir = File(AppPaths.cacheDir(context, "share_cards")).apply { mkdirs() }
        val file = File(cacheDir, resolveVideoShareCardFileName(payload).removeSuffix(".jpg") + ".png")
        file.writeBytes(pngBytes)
        PreparedVideoShareMedia(uriString = file.toURI().toString(), mimeType = "image/png")
    }.getOrNull()
}

internal actual suspend fun prepareVideoShareActionMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
    style: VideoShareStyle,
    progressMessage: String,
): PreparedVideoShareMedia? {
    return when (style) {
        VideoShareStyle.LINK -> null
        VideoShareStyle.CARD -> {
            PlatformToastBridge.show(context, progressMessage)
            val card = prepareVideoShareCardMedia(context, payload)
            if (card == null) {
                PlatformToastBridge.show(context, "卡片生成失败，已改用链接分享")
            }
            card
        }
    }
}

internal actual suspend fun saveVideoShareCardToGalleryPlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
): Boolean {
    val cardBytes = withContext(Dispatchers.IO) { renderDesktopShareCardPng(payload) } ?: return false
    val suggestedName = resolveVideoShareCardFileName(payload).removeSuffix(".jpg") + ".png"
    val targetPath = PlatformFilePicker.pickSaveTarget(
        SaveFileRequest(
            suggestedName = suggestedName,
            mimeType = "image/png",
            allowedExtensions = listOf("png"),
        )
    ) ?: return false
    return withContext(Dispatchers.IO) {
        try {
            File(targetPath).apply { parentFile?.mkdirs() }.writeBytes(cardBytes)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }
}

internal actual fun startTargetedVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    packageName: String,
    appName: String,
    shareMedia: PreparedVideoShareMedia?,
    preferredActivityClassName: String?,
) {
    startMoreVideoSharePlatform(context, payload, shareMedia)
}

internal actual fun startMoreVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
) {
    val shared = if (shareMedia != null && shareMedia.uriString.startsWith("file:")) {
        val localPath = runCatching { File(java.net.URI(shareMedia.uriString)).absolutePath }.getOrNull()
        if (localPath != null) {
            PlatformShareBridge.shareFile(context, localPath, shareMedia.mimeType, payload.title)
        } else {
            PlatformShareBridge.shareText(context, payload.text, payload.title)
        }
    } else {
        PlatformShareBridge.shareText(context, payload.text, payload.title)
    }
    if (shared) {
        VideoShareFeedbackEvents.prepared(payload.bvid)
        PlatformToastBridge.show(context, "已复制到剪贴板")
    } else {
        PlatformToastBridge.show(context, "分享失败")
    }
}

internal actual fun openVideoShareExternalUrlPlatform(
    context: PlatformContext,
    url: String,
) {
    val opened = ExternalWebPresenter.open(
        context,
        WebPresentationRequest(url = url),
    )
    if (!opened) {
        PlatformToastBridge.show(context, "没有可打开此链接的应用")
    }
}

@Composable
internal actual fun isVideoShareExternalDragEnabled(): Boolean = false

@Composable
internal actual fun Modifier.videoSharePreviewExternalDragSource(
    payload: VideoSharePayload,
    shareStyle: VideoShareStyle,
    preparedMedia: PreparedVideoShareMedia?,
): Modifier = this

@Composable
internal actual fun VideoShareMoreTargetsSheetHost(
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
    onDismiss: () -> Unit,
) {
    // Desktop dispatches direct system share/copy immediately without Android package chooser.
    val context = com.android.purebilibili.core.platform.LocalPlatformContext.current
    androidx.compose.runtime.LaunchedEffect(payload, shareMedia) {
        startMoreVideoSharePlatform(context, payload, shareMedia)
        onDismiss()
    }
}

private fun renderDesktopShareCardPng(payload: VideoSharePayload): ByteArray? {
    val width = 960
    val height = 760
    val surface = Surface.makeRasterN32Premul(width, height)
    val canvas: Canvas = surface.canvas
    val bgPaint = Paint().apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawRect(Rect.makeWH(width.toFloat(), height.toFloat()), bgPaint)

    val cardBgPaint = Paint().apply { color = 0xFFF4F6F9.toInt() }
    canvas.drawRRect(RRect.makeXYWH(36f, 36f, width - 72f, 410f, 24f), cardBgPaint)

    val coverUrl = FormatUtils.resolveVideoCoverUrl(payload.coverUrl, useLowQuality = false)
    val coverBytes = if (coverUrl.isNotBlank()) downloadBytes(coverUrl) else null
    val coverImage = coverBytes?.let { runCatching { Image.makeFromEncoded(it) }.getOrNull() }
    if (coverImage != null) {
        canvas.drawImageRect(
            coverImage,
            Rect.makeWH(coverImage.width.toFloat(), coverImage.height.toFloat()),
            Rect.makeXYWH(36f, 36f, width - 72f, 410f),
            Paint(),
            true,
        )
    }

    val titlePaint = Paint().apply { color = 0xFF18191C.toInt() }
    val subPaint = Paint().apply { color = 0xFF61666D.toInt() }
    val accentPaint = Paint().apply { color = 0xFFFB7299.toInt() }
    val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.NORMAL)
        ?: FontMgr.default.matchFamilyStyle(null, FontStyle.NORMAL)
    val titleFont = Font(typeface, 32f)
    val subFont = Font(typeface, 22f)

    val titleLine = payload.title.ifBlank { payload.bvid }.take(34)
    canvas.drawString(titleLine, 44f, 510f, titleFont, titlePaint)
    val meta = resolveVideoShareCardMetaLine(payload).ifBlank { payload.bvid }
    canvas.drawString(meta.take(46), 44f, 560f, subFont, subPaint)
    canvas.drawString(payload.url, 44f, 610f, subFont, accentPaint)

    val qrMatrix = runCatching {
        QRCodeWriter().encode(payload.url, BarcodeFormat.QR_CODE, 160, 160)
    }.getOrNull()
    if (qrMatrix != null) {
        val qrPaint = Paint().apply { color = 0xFF18191C.toInt() }
        val startX = width - 208f
        val startY = 500f
        for (y in 0 until qrMatrix.height) {
            for (x in 0 until qrMatrix.width) {
                if (qrMatrix[x, y]) {
                    canvas.drawRect(Rect.makeXYWH(startX + x, startY + y, 1f, 1f), qrPaint)
                }
            }
        }
    }

    return surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes
}

private fun downloadBytes(rawUrl: String): ByteArray? = runCatching {
    val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5000
        readTimeout = 5000
        setRequestProperty("Referer", "https://www.bilibili.com/")
    }
    try {
        if (conn.responseCode in 200..299) conn.inputStream.use { it.readBytes() } else null
    } finally {
        conn.disconnect()
    }
}.getOrNull()
