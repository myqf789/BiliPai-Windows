package com.android.purebilibili.feature.personal

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.argbBufferToImageBitmap
import com.android.purebilibili.feature.common.encodeArgbBufferToPngBytes
import com.android.purebilibili.feature.common.loadCoilSampleArgbBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DESKTOP_KEEPSAKE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

internal actual suspend fun renderCompletionKeepsakeCard(
    context: PlatformContext,
    payload: CompletionKeepsakeCardPayload,
    theme: CompletionKeepsakeCardTheme,
): RenderedKeepsakeCard {
    val coverBuffer = if (payload.coverUrl.isNotBlank()) {
        loadCoilSampleArgbBuffer(context, payload.coverUrl, sampleWidth = 1080, sampleHeight = 675)
    } else null
    return withContext(Dispatchers.Default) {
        val isDark = theme == CompletionKeepsakeCardTheme.NIGHT_FILM
        val cardW = 1080
        val pad = 72
        val contentW = cardW - pad * 2
        val coverH = if (coverBuffer != null) 540 else 0

        val measureImg = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val measureG = measureImg.createGraphics()
        val titleFont = Font(Font.SANS_SERIF, Font.BOLD, 48)
        val reflectionFont = Font(Font.SANS_SERIF, Font.PLAIN, 36)
        val titleLines = wrapTextLines(measureG, payload.title, titleFont, contentW, 2)
        val reflectionLines = wrapTextLines(measureG, "“${payload.reflectionText}”", reflectionFont, contentW - 84, 6)
        measureG.dispose()

        val titleLineH = 62
        val reflectionLineH = 50
        val topHeaderH = 128
        val coverBlockH = if (coverH > 0) coverH + 44 else 0
        val titleBlockH = titleLines.size * titleLineH + 40
        val reflectionCardH = reflectionLines.size * reflectionLineH + 76
        val footerBlockH = 112
        val totalH = (topHeaderH + coverBlockH + titleBlockH + reflectionCardH + footerBlockH).coerceAtLeast(780)

        val img = BufferedImage(cardW, totalH, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)

        g.paint = GradientPaint(
            0f, 0f, if (isDark) Color(0x11, 0x14, 0x1C) else Color(0xFC, 0xF8, 0xF2),
            cardW.toFloat(), totalH.toFloat(), if (isDark) Color(0x1B, 0x17, 0x26) else Color(0xF3, 0xEA, 0xDF),
        )
        g.fillRect(0, 0, cardW, totalH)

        g.color = if (isDark) Color(0xFF, 0x9E, 0xC0, 36) else Color(0xE6, 0x64, 0x94, 28)
        g.fillOval(cardW - 330, -114, 420, 420)

        g.font = Font(Font.SANS_SERIF, Font.BOLD, 32)
        g.color = if (isDark) Color(0xFF, 0x9E, 0xC0) else Color(0xD8, 0x4A, 0x7F)
        g.drawString("${payload.badgeLabel} · ${payload.episodeSummary}", pad, 88)

        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 28)
        g.color = if (isDark) Color(0x9B, 0xA4, 0xB5) else Color(0x7D, 0x71, 0x68)
        val dateW = g.fontMetrics.stringWidth(payload.completedDate)
        g.drawString(payload.completedDate, cardW - pad - dateW, 88)

        var y = topHeaderH
        if (coverBuffer != null) {
            val coverImg = BufferedImage(coverBuffer.width, coverBuffer.height, BufferedImage.TYPE_INT_ARGB).apply {
                setRGB(0, 0, coverBuffer.width, coverBuffer.height, coverBuffer.argbPixels, 0, coverBuffer.width)
            }
            val round = RoundRectangle2D.Float(pad.toFloat(), y.toFloat(), contentW.toFloat(), coverH.toFloat(), 32f, 32f)
            val prevClip = g.clip
            g.clip = round
            val scale = maxOf(contentW.toFloat() / coverImg.width, coverH.toFloat() / coverImg.height)
            val drawW = (coverImg.width * scale).toInt()
            val drawH = (coverImg.height * scale).toInt()
            val drawX = pad + (contentW - drawW) / 2
            val drawY = y + (coverH - drawH) / 2
            g.drawImage(coverImg, drawX, drawY, drawW, drawH, null)
            g.clip = prevClip
            g.color = if (isDark) Color(255, 255, 255, 42) else Color(0, 0, 0, 26)
            g.stroke = BasicStroke(2f)
            g.draw(round)
            y += coverH + 44
        }

        g.font = titleFont
        g.color = if (isDark) Color(0xF5, 0xF7, 0xFA) else Color(0x24, 0x1E, 0x1A)
        titleLines.forEachIndexed { idx, line ->
            g.drawString(line, pad, y + (idx + 1) * titleLineH - 12)
        }
        y += titleBlockH

        val quoteRect = RoundRectangle2D.Float(pad.toFloat(), y.toFloat(), contentW.toFloat(), reflectionCardH.toFloat(), 28f, 28f)
        g.color = if (isDark) Color(255, 255, 255, 31) else Color(255, 255, 255, 204)
        g.fill(quoteRect)
        g.color = if (isDark) Color(255, 255, 255, 38) else Color(0x9C, 0x7E, 0x66, 28)
        g.stroke = BasicStroke(2f)
        g.draw(quoteRect)

        g.color = if (isDark) Color(0xFF, 0x9E, 0xC0) else Color(0xD8, 0x4A, 0x7F)
        g.fill(RoundRectangle2D.Float((pad + 26).toFloat(), (y + 34).toFloat(), 8f, (reflectionCardH - 68).toFloat(), 4f, 4f))

        g.font = reflectionFont
        g.color = if (isDark) Color(0xE7, 0xEC, 0xF4) else Color(0x3B, 0x32, 0x2C)
        reflectionLines.forEachIndexed { idx, line ->
            g.drawString(line, pad + 54, y + 38 + (idx + 1) * reflectionLineH - 10)
        }

        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 26)
        g.color = if (isDark) Color(0x8A, 0x93, 0xA5) else Color(0x8D, 0x81, 0x76)
        g.drawString("BiliPai · 完结纪念", pad, totalH - 44)
        g.dispose()

        val pixels = img.getRGB(0, 0, cardW, totalH, null, 0, cardW)
        val buffer = RasterPixelBuffer(cardW, totalH, pixels)
        RenderedKeepsakeCard(previewImage = argbBufferToImageBitmap(buffer), nativeHandle = buffer)
    }
}

private fun wrapTextLines(
    g: Graphics2D,
    text: String,
    font: Font,
    maxWidthPx: Int,
    maxLines: Int,
): List<String> {
    val fm = g.getFontMetrics(font)
    val lines = mutableListOf<String>()
    val current = StringBuilder()
    for (ch in text.replace('\n', ' ')) {
        val candidate = current.toString() + ch
        if (fm.stringWidth(candidate) > maxWidthPx && current.isNotEmpty()) {
            lines += current.toString()
            current.clear()
            if (lines.size >= maxLines) break
        }
        current.append(ch)
    }
    if (current.isNotEmpty() && lines.size < maxLines) {
        lines += current.toString()
    }
    return lines.ifEmpty { listOf("") }
}

internal actual suspend fun saveCompletionKeepsakeCardToGallery(
    context: PlatformContext,
    card: RenderedKeepsakeCard,
    timestampMs: Long,
): Boolean {
    val buffer = card.nativeHandle as? RasterPixelBuffer ?: return false
    val pngBytes = encodeArgbBufferToPngBytes(buffer) ?: return false
    val timePart = DESKTOP_KEEPSAKE_TIME_FORMAT.format(
        Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()),
    )
    val target = PlatformFilePicker.pickSaveTarget(
        SaveFileRequest(
            suggestedName = "BiliPai_Keepsake_$timePart.png",
            mimeType = "image/png",
            allowedExtensions = listOf("png"),
        ),
    ) ?: return false
    return runCatching {
        withContext(Dispatchers.IO) {
            File(target).apply { parentFile?.mkdirs() }.writeBytes(pngBytes)
        }
        true
    }.getOrElse { false }
}

internal actual suspend fun shareCompletionKeepsakeCard(
    context: PlatformContext,
    card: RenderedKeepsakeCard,
): Boolean {
    val buffer = card.nativeHandle as? RasterPixelBuffer ?: return false
    val pngBytes = encodeArgbBufferToPngBytes(buffer) ?: return false
    return PlatformShareBridge.shareImageBytes(context, pngBytes, "BiliPai_Keepsake.png")
}

internal actual fun releaseRenderedKeepsakeCard(card: RenderedKeepsakeCard?) = Unit
