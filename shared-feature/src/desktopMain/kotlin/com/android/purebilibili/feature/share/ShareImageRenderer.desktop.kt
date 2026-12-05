package com.android.purebilibili.feature.share

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.encodeArgbBufferToPngBytes
import com.android.purebilibili.feature.common.loadCoilSampleArgbBuffer
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.coroutines.coroutineContext
import kotlin.math.min

actual suspend fun renderShareImages(
    context: PlatformContext,
    document: ShareImageDocument,
    footer: Boolean,
    isDarkTheme: Boolean,
): List<RenderedSharePage> = withContext(Dispatchers.IO) {
    val directory = File(AppPaths.cacheDir(context, "shared_images")).apply { mkdirs() }
    directory.listFiles()
        ?.filter { it.name.startsWith("content_") && System.currentTimeMillis() - it.lastModified() > 86400000L }
        ?.forEach { it.delete() }

    val pages = mutableListOf<RenderedSharePage>()
    val token = UUID.randomUUID().toString()
    val width = 1080
    val pageHeight = 6000
    val margin = 52
    val innerWidth = width - margin * 2

    val bg = if (isDarkTheme) Color(20, 23, 22) else Color.WHITE
    val fg = if (isDarkTheme) Color(235, 239, 235) else Color(31, 35, 40)
    val secondary = if (isDarkTheme) Color(180, 187, 180) else Color.GRAY
    val footerColor = if (isDarkTheme) Color(198, 205, 198) else Color.DARK_GRAY
    val authorColor = if (isDarkTheme) Color(255, 126, 166) else Color(220, 70, 120)

    var image = BufferedImage(width, pageHeight, BufferedImage.TYPE_INT_ARGB)
    fun newGraphics(buf: BufferedImage): Graphics2D = buf.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        color = bg
        fillRect(0, 0, width, pageHeight)
    }

    var g = newGraphics(image)
    var y = margin
    val createdFiles = mutableListOf<File>()

    fun finishPage() {
        g.dispose()
        val finalHeight = (y + margin).coerceIn(1, pageHeight)
        val cropped = image.getSubimage(0, 0, width, finalHeight)
        val file = File(directory, "content_${token}_${pages.size + 1}.png")
        check(ImageIO.write(cropped, "png", file)) { "图片写入失败" }
        createdFiles += file
        pages += RenderedSharePage(
            path = file.absolutePath,
            aspectRatio = width.toFloat() / finalHeight.toFloat(),
        )
    }

    fun nextPage() {
        finishPage()
        image = BufferedImage(width, pageHeight, BufferedImage.TYPE_INT_ARGB)
        g = newGraphics(image)
        y = margin
    }

    suspend fun loadBuffered(url: String): BufferedImage? {
        if (url.isBlank()) return null
        val normalized = if (url.startsWith("//")) "https:$url" else url
        val buf = loadCoilSampleArgbBuffer(context, normalized, sampleWidth = 1080, sampleHeight = 2160)
            ?: error("部分图片加载失败，请重试以导出完整内容")
        return BufferedImage(buf.width, buf.height, BufferedImage.TYPE_INT_ARGB).apply {
            setRGB(0, 0, buf.width, buf.height, buf.argbPixels, 0, buf.width)
        }
    }

    fun wrapLines(text: String, font: Font, maxWidth: Int): List<String> {
        val fm = g.getFontMetrics(font)
        val result = mutableListOf<String>()
        for (paragraph in text.split('\n')) {
            if (paragraph.isEmpty()) {
                result += ""
                continue
            }
            val sb = StringBuilder()
            for (ch in paragraph) {
                if (fm.stringWidth(sb.toString() + ch) > maxWidth && sb.isNotEmpty()) {
                    result += sb.toString()
                    sb.clear()
                }
                sb.append(ch)
            }
            if (sb.isNotEmpty()) result += sb.toString()
        }
        return result
    }

    suspend fun drawText(block: ShareImageBlock.Text) {
        if (block.text.isEmpty()) return
        val font = Font(Font.SANS_SERIF, if (block.heading) Font.BOLD else Font.PLAIN, if (block.heading) 44 else 36)
        val lineHeight = if (block.heading) 60 else 50
        g.font = font
        g.color = fg
        val lines = wrapLines(block.text, font, innerWidth)
        for (line in lines) {
            coroutineContext.ensureActive()
            if (y + lineHeight > pageHeight - margin) nextPage()
            g.font = font
            g.color = fg
            g.drawString(line, margin, y + lineHeight - 10)
            y += lineHeight
        }
        y += 28
    }

    suspend fun drawImage(url: String) {
        val source = loadBuffered(url) ?: return
        val height = (source.height.toLong() * innerWidth / source.width.coerceAtLeast(1)).coerceAtLeast(1).toInt()
        var offset = 0
        while (offset < height) {
            coroutineContext.ensureActive()
            if (pageHeight - margin - y < 100) nextPage()
            val chunk = min(height - offset, pageHeight - margin - y)
            val prevClip = g.clip
            g.setClip(margin, y, innerWidth, chunk)
            g.drawImage(source, margin, y - offset, innerWidth, height, null)
            g.clip = prevClip
            y += chunk
            offset += chunk
            if (offset < height) nextPage()
        }
        y += 28
    }

    try {
        document.blocks.forEach { block ->
            coroutineContext.ensureActive()
            when (block) {
                is ShareImageBlock.Text -> drawText(block)
                is ShareImageBlock.Image -> drawImage(block.url)
                is ShareImageBlock.Author -> {
                    if (y + 140 > pageHeight - margin) nextPage()
                    val avatar = loadBuffered(block.avatar)
                    if (avatar != null) {
                        g.drawImage(avatar, margin, y, 84, 84, null)
                    }
                    g.font = Font(Font.SANS_SERIF, Font.BOLD, 36)
                    g.color = authorColor
                    g.drawString(block.name.take(36), margin + 108, y + 38)
                    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 26)
                    g.color = secondary
                    g.drawString(block.metadata.take(48), margin + 108, y + 80)
                    y += 120
                }
            }
        }
        if (footer) {
            if (y + 236 > pageHeight - margin) nextPage()
            val matrix = QRCodeWriter().encode(document.url, BarcodeFormat.QR_CODE, 180, 180)
            val qr = BufferedImage(180, 180, BufferedImage.TYPE_INT_RGB)
            for (x in 0 until 180) {
                for (row in 0 until 180) {
                    qr.setRGB(x, row, if (matrix[x, row]) Color.BLACK.rgb else Color.WHITE.rgb)
                }
            }
            g.drawImage(qr, width - margin - 180, y, null)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 30)
            g.color = footerColor
            g.drawString("识别二维码，查看${document.title}", margin, y + 60)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 26)
            g.drawString("BiliPai · ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}", margin, y + 110)
            y += 208
        }
        finishPage()
        pages
    } catch (failure: Throwable) {
        g.dispose()
        createdFiles.forEach { it.delete() }
        throw failure
    }
}

actual suspend fun saveShareImagePages(
    context: PlatformContext,
    pages: List<RenderedSharePage>,
): Boolean = withContext(Dispatchers.IO) {
    if (pages.isEmpty()) return@withContext false
    if (pages.size == 1) {
        val file = File(pages.first().path)
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext false
        val target = PlatformFilePicker.pickSaveTarget(
            SaveFileRequest("BiliPai_${file.name}", "image/png", listOf("png")),
        ) ?: return@withContext false
        return@withContext runCatching {
            File(target).apply { parentFile?.mkdirs() }.writeBytes(bytes)
            true
        }.getOrElse { false }
    }
    var savedCount = 0
    for (page in pages) {
        val file = File(page.path)
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
        val target = PlatformFilePicker.pickSaveTarget(
            SaveFileRequest("BiliPai_${file.name}", "image/png", listOf("png")),
        )
        if (target != null && runCatching {
                File(target).apply { parentFile?.mkdirs() }.writeBytes(bytes)
                true
            }.getOrElse { false }
        ) {
            savedCount++
        }
    }
    savedCount == pages.size
}

actual suspend fun shareRenderedSharePages(
    context: PlatformContext,
    pages: List<RenderedSharePage>,
): Boolean = withContext(Dispatchers.IO) {
    val first = pages.firstOrNull() ?: return@withContext false
    val file = File(first.path)
    if (pages.size == 1) {
        val bytes = runCatching { file.readBytes() }.getOrNull()
        if (bytes != null && PlatformShareBridge.shareImageBytes(context, bytes, file.name)) {
            return@withContext true
        }
    }
    PlatformShareBridge.shareFile(context, first.path, "image/png", "分享图片")
}

actual suspend fun cacheCapturedShareBuffer(
    context: PlatformContext,
    buffer: RasterPixelBuffer,
): RenderedSharePage = withContext(Dispatchers.IO) {
    val directory = File(AppPaths.cacheDir(context, "shared_images")).apply { mkdirs() }
    val png = encodeArgbBufferToPngBytes(buffer) ?: error("保存图片失败")
    val file = File(directory, "content_${UUID.randomUUID()}.png")
    file.writeBytes(png)
    RenderedSharePage(
        path = file.absolutePath,
        aspectRatio = if (buffer.height > 0) buffer.width.toFloat() / buffer.height else 1f,
    )
}
