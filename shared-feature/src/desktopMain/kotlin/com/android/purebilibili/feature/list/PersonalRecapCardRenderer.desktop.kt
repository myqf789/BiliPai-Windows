package com.android.purebilibili.feature.list

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.feature.common.RasterPixelBuffer
import com.android.purebilibili.feature.common.argbBufferToImageBitmap
import com.android.purebilibili.feature.common.encodeArgbBufferToPngBytes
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private const val DESKTOP_RECAP_WIDTH_PX = 1080
private val DESKTOP_RECAP_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd")
private val DESKTOP_RECAP_FILE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

internal actual suspend fun renderPersonalRecapCard(
    payload: PersonalRecapCardPayload,
    theme: PersonalRecapCardTheme,
): RenderedRecapCard = withContext(Dispatchers.Default) {
    val width = DESKTOP_RECAP_WIDTH_PX
    val pad = 64
    val cardW = width - pad * 2
    val isDark = theme == PersonalRecapCardTheme.NIGHT_GLOW

    val primary = if (isDark) Color.WHITE else Color(0x1D, 0x1F, 0x24)
    val secondary = if (isDark) Color(255, 255, 255, 185) else Color(0x5E, 0x63, 0x6E)
    val accent = if (isDark) Color(0x8A, 0xB4, 0xF8) else Color(0x3B, 0x6E, 0xF5)
    val surface = if (isDark) Color(255, 255, 255, 34) else Color.WHITE
    val border = if (isDark) Color(255, 255, 255, 66) else Color(0xE3, 0xDD, 0xD3)

    val bodyFont = Font(Font.SANS_SERIF, Font.PLAIN, 30)
    val measureG = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics()
    val topUpsText = if (payload.topUps.isNotEmpty()) payload.topUps.joinToString("  ·  ") else ""
    val topUpsLines = if (topUpsText.isNotEmpty()) wrapRecapLines(measureG, topUpsText, bodyFont, cardW - 56) else emptyList()
    val quoteLines = payload.keepsakeQuote?.let { wrapRecapLines(measureG, it, bodyFont, cardW - 56) }.orEmpty()
    measureG.dispose()

    val lineH = 42
    var totalH = 110 + 92 + 220 + 44
    if (payload.completionPercent != null) totalH += 126
    if (topUpsLines.isNotEmpty()) totalH += 96 + topUpsLines.size * lineH + 28
    if (quoteLines.isNotEmpty()) totalH += 96 + quoteLines.size * lineH + 28
    totalH += 116

    val img = BufferedImage(width, totalH, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

    g.paint = GradientPaint(
        0f, 0f, if (isDark) Color(0x13, 0x17, 0x26) else Color(0xF5, 0xF0, 0xE6),
        width.toFloat(), totalH.toFloat(), if (isDark) Color(0x1E, 0x24, 0x38) else Color(0xEF, 0xE9, 0xDD),
    )
    g.fillRect(0, 0, width, totalH)

    var cursorY = 82
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 50)
    g.color = primary
    g.drawString("BiliPai · ${payload.windowLabel}时光档案", pad, cursorY)
    cursorY += 46
    val dateStr = DESKTOP_RECAP_DATE_FORMAT.format(
        Instant.ofEpochMilli(payload.generatedAtMillis).atZone(ZoneId.systemDefault()),
    )
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 28)
    g.color = secondary
    g.drawString("记录于 $dateStr · 仅本地生成", pad, cursorY)
    cursorY += 48

    val tileGap = 24
    val tileW = (cardW - tileGap) / 2
    val tileH = 196
    drawDesktopRecapCard(g, pad, cursorY, tileW, tileH, surface, border)
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 48)
    g.color = primary
    g.drawString("${payload.videoCount}", pad + 30, cursorY + 86)
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 24)
    g.color = secondary
    g.drawString("观看视频 · ${payload.totalDurationText}", pad + 30, cursorY + 144)

    val rightX = pad + tileW + tileGap
    drawDesktopRecapCard(g, rightX, cursorY, tileW, tileH, surface, border)
    g.font = Font(Font.SANS_SERIF, Font.BOLD, 48)
    g.color = primary
    g.drawString("${payload.rssReadCount}", rightX + 30, cursorY + 86)
    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 24)
    g.color = secondary
    g.drawString("已读文章 / 订阅", rightX + 30, cursorY + 144)
    cursorY += tileH + 28

    payload.completionPercent?.let { pct ->
        val barCardH = 104
        drawDesktopRecapCard(g, pad, cursorY, cardW, barCardH, surface, border)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 25)
        g.color = accent
        g.drawString("视频完播比例", pad + 28, cursorY + 46)
        val pctLabel = "$pct%"
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 24)
        g.color = secondary
        val pctW = g.fontMetrics.stringWidth(pctLabel)
        g.drawString(pctLabel, pad + cardW - 28 - pctW, cursorY + 46)

        val trackX = (pad + 28).toFloat()
        val trackY = (cursorY + 68).toFloat()
        val trackW = (cardW - 56).toFloat()
        g.color = if (isDark) Color(255, 255, 255, 46) else Color(0xE5, 0xE0, 0xD5)
        g.fill(RoundRectangle2D.Float(trackX, trackY, trackW, 14f, 14f, 14f))
        g.color = accent
        val fillW = (trackW * (pct / 100f)).coerceAtLeast(12f)
        g.fill(RoundRectangle2D.Float(trackX, trackY, fillW, 14f, 14f, 14f))
        cursorY += barCardH + 26
    }

    if (topUpsLines.isNotEmpty()) {
        val boxH = 82 + topUpsLines.size * lineH
        drawDesktopRecapCard(g, pad, cursorY, cardW, boxH, surface, border)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 25)
        g.color = accent
        g.drawString("最常陪伴的 UP 主", pad + 28, cursorY + 44)
        g.font = bodyFont
        g.color = primary
        topUpsLines.forEachIndexed { idx, line ->
            g.drawString(line, pad + 28, cursorY + 60 + (idx + 1) * lineH - 8)
        }
        cursorY += boxH + 26
    }

    if (quoteLines.isNotEmpty()) {
        val boxH = 82 + quoteLines.size * lineH
        drawDesktopRecapCard(g, pad, cursorY, cardW, boxH, surface, border)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 25)
        g.color = accent
        g.drawString("完结纪念摘录", pad + 28, cursorY + 44)
        g.font = bodyFont
        g.color = primary
        quoteLines.forEachIndexed { idx, line ->
            g.drawString(line, pad + 28, cursorY + 60 + (idx + 1) * lineH - 8)
        }
    }

    g.font = Font(Font.SANS_SERIF, Font.PLAIN, 23)
    g.color = secondary
    g.drawString("BiliPai · 纯净观影与阅读时光", pad, totalH - 42)
    g.dispose()

    val pixels = img.getRGB(0, 0, width, totalH, null, 0, width)
    val buffer = RasterPixelBuffer(width, totalH, pixels)
    RenderedRecapCard(previewImage = argbBufferToImageBitmap(buffer), nativeHandle = buffer)
}

private fun drawDesktopRecapCard(
    g: Graphics2D,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    fill: Color,
    border: Color,
) {
    val rect = RoundRectangle2D.Float(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), 28f, 28f)
    g.color = fill
    g.fill(rect)
    g.color = border
    g.stroke = BasicStroke(2f)
    g.draw(rect)
}

private fun wrapRecapLines(g: Graphics2D, text: String, font: Font, maxWidthPx: Int): List<String> {
    val fm = g.getFontMetrics(font)
    val lines = mutableListOf<String>()
    val cur = StringBuilder()
    for (ch in text.replace('\n', ' ')) {
        if (fm.stringWidth(cur.toString() + ch) > maxWidthPx && cur.isNotEmpty()) {
            lines += cur.toString()
            cur.clear()
        }
        cur.append(ch)
    }
    if (cur.isNotEmpty()) lines += cur.toString()
    return lines
}

internal actual suspend fun savePersonalRecapCardToGallery(
    context: PlatformContext,
    card: RenderedRecapCard,
    timestampMs: Long,
): Boolean {
    val buffer = card.nativeHandle as? RasterPixelBuffer ?: return false
    val png = encodeArgbBufferToPngBytes(buffer) ?: return false
    val timePart = DESKTOP_RECAP_FILE_TIME_FORMAT.format(
        Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()),
    )
    val targetPath = PlatformFilePicker.pickSaveTarget(
        SaveFileRequest(
            suggestedName = "BiliPai_Recap_$timePart.png",
            mimeType = "image/png",
            allowedExtensions = listOf("png"),
        ),
    ) ?: return false
    return withContext(Dispatchers.IO) {
        runCatching {
            java.io.File(targetPath).apply { parentFile?.mkdirs() }.writeBytes(png)
            true
        }.getOrDefault(false)
    }
}

internal actual suspend fun sharePersonalRecapCard(
    context: PlatformContext,
    card: RenderedRecapCard,
): Boolean {
    val buffer = card.nativeHandle as? RasterPixelBuffer ?: return false
    val png = encodeArgbBufferToPngBytes(buffer) ?: return false
    return PlatformShareBridge.shareImageBytes(context, png, "BiliPai_Recap.png")
}

internal actual fun releaseRenderedRecapCard(card: RenderedRecapCard?) = Unit
