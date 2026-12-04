package com.android.purebilibili.feature.plugin

import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

actual fun renderSponsorBlockInsightSharePng(summary: SponsorBlockInsightSummary): ByteArray? {
    val width = 1080
    val height = 1480
    val horizontalPadding = 72
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val g = image.createGraphics()
    try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

        g.color = Color(18, 24, 34)
        g.fillRect(0, 0, width, height)

        val titleFont = Font(Font.SANS_SERIF, Font.BOLD, 50)
        val subtitleFont = Font(Font.SANS_SERIF, Font.PLAIN, 28)
        val valueFont = Font(Font.SANS_SERIF, Font.BOLD, 40)
        val bodyFont = Font(Font.SANS_SERIF, Font.PLAIN, 30)

        var y = 96
        g.color = Color.WHITE
        g.font = titleFont
        g.drawString("BiliPai 空降助手统计", horizontalPadding, y)
        y += 54
        g.color = Color(190, 202, 218)
        g.font = subtitleFont
        g.drawString("记录只保存在本地，可一键分享", horizontalPadding, y)

        y += 58
        g.color = Color(34, 44, 59)
        g.fillRoundRect(horizontalPadding, y, width - horizontalPadding * 2, 190, 28, 28)
        g.color = Color(190, 202, 218)
        g.font = subtitleFont
        g.drawString("累计跳过", horizontalPadding + 34, y + 62)
        g.color = Color(255, 214, 102)
        g.font = valueFont
        g.drawString("${summary.totalSkipCount} 次", horizontalPadding + 34, y + 128)
        g.drawString("累计节省 ${summary.totalSavedText}", horizontalPadding + 430, y + 128)

        y += 245
        summary.periodStats.forEach { stat ->
            g.color = Color(34, 44, 59)
            g.fillRoundRect(horizontalPadding, y, width - horizontalPadding * 2, 118, 28, 28)
            g.color = Color(230, 236, 244)
            g.font = bodyFont
            g.drawString(stat.label, horizontalPadding + 30, y + 48)
            g.drawString("${stat.skipCount} 次 / ${stat.uniqueVideoCount} 个视频", horizontalPadding + 260, y + 48)
            g.color = Color(190, 202, 218)
            g.font = subtitleFont
            g.drawString("节省 ${stat.savedText}", horizontalPadding + 260, y + 90)
            y += 136
        }

        y += 18
        val topVideo = summary.topVideo?.let {
            "最常跳过视频：${it.title.ifBlank { it.bvid }}（${it.skipCount} 次）"
        } ?: "最常跳过视频：暂无"
        val topUp = summary.topUp?.let {
            "最常命中 UP：${it.name.ifBlank { "未知UP" }}（${it.skipCount} 次，${it.uniqueVideoCount} 个视频）"
        } ?: "最常命中 UP：暂无"
        g.color = Color(230, 236, 244)
        g.font = bodyFont
        val fm = g.fontMetrics
        val maxWidth = width - horizontalPadding * 2 - 40
        listOf(topVideo, topUp).forEach { line ->
            var current = ""
            line.forEach { ch ->
                val next = current + ch
                if (fm.stringWidth(next) > maxWidth && current.isNotEmpty()) {
                    g.drawString(current, horizontalPadding, y)
                    y += 44
                    current = ch.toString()
                } else {
                    current = next
                }
            }
            if (current.isNotEmpty()) {
                g.drawString(current, horizontalPadding, y)
                y += 44
            }
            y += 16
        }

        g.color = Color(190, 202, 218)
        g.font = subtitleFont
        g.drawString("由 BiliPai Desktop 生成", horizontalPadding, 1408)
    } finally {
        g.dispose()
    }
    val out = ByteArrayOutputStream()
    ImageIO.write(image, "png", out)
    return out.toByteArray()
}
