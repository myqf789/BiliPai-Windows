package com.android.purebilibili.feature.plugin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import java.io.ByteArrayOutputStream

actual fun renderSponsorBlockInsightSharePng(summary: SponsorBlockInsightSummary): ByteArray? {
    val width = 1080
    val horizontalPadding = 72f
    val bitmap = Bitmap.createBitmap(width, 1480, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.rgb(18, 24, 34))

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 54f
        typeface = Typeface.DEFAULT_BOLD
    }
    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(190, 202, 218)
        textSize = 30f
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(255, 214, 102)
        textSize = 42f
        typeface = Typeface.DEFAULT_BOLD
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(230, 236, 244)
        textSize = 32f
    }
    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(34, 44, 59)
    }

    var y = 96f
    canvas.drawText("BiliPai 空降助手统计", horizontalPadding, y, titlePaint)
    y += 54f
    canvas.drawText("记录只保存在本地，可一键分享", horizontalPadding, y, subtitlePaint)

    y += 58f
    canvas.drawRoundRect(horizontalPadding, y, width - horizontalPadding, y + 190f, 28f, 28f, cardPaint)
    canvas.drawText("累计跳过", horizontalPadding + 34f, y + 62f, subtitlePaint)
    canvas.drawText("${summary.totalSkipCount} 次", horizontalPadding + 34f, y + 128f, valuePaint)
    canvas.drawText("累计节省 ${summary.totalSavedText}", horizontalPadding + 430f, y + 128f, valuePaint)

    y += 245f
    summary.periodStats.forEach { stat ->
        canvas.drawRoundRect(horizontalPadding, y, width - horizontalPadding, y + 118f, 28f, 28f, cardPaint)
        canvas.drawText(stat.label, horizontalPadding + 30f, y + 48f, bodyPaint)
        canvas.drawText("${stat.skipCount} 次 / ${stat.uniqueVideoCount} 个视频", horizontalPadding + 260f, y + 48f, bodyPaint)
        canvas.drawText("节省 ${stat.savedText}", horizontalPadding + 260f, y + 90f, subtitlePaint)
        y += 136f
    }

    y += 18f
    val topVideo = summary.topVideo?.let {
        "最常跳过视频：${it.title.ifBlank { it.bvid }}（${it.skipCount} 次）"
    } ?: "最常跳过视频：暂无"
    val topUp = summary.topUp?.let {
        "最常命中 UP：${it.name.ifBlank { "未知UP" }}（${it.skipCount} 次，${it.uniqueVideoCount} 个视频）"
    } ?: "最常命中 UP：暂无"
    listOf(topVideo, topUp).forEach { line ->
        wrapSponsorShareText(line, width - horizontalPadding * 2 - 40f) { bodyPaint.measureText(it) }
            .forEach { wrapped ->
                canvas.drawText(wrapped, horizontalPadding, y, bodyPaint)
                y += 44f
            }
        y += 16f
    }

    canvas.drawText("由 BiliPai 生成", horizontalPadding, 1408f, subtitlePaint)
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
}

private inline fun wrapSponsorShareText(
    text: String,
    maxWidth: Float,
    measure: (String) -> Float,
): List<String> {
    if (measure(text) <= maxWidth) return listOf(text)
    val result = mutableListOf<String>()
    var current = ""
    text.forEach { ch ->
        val next = current + ch
        if (measure(next) > maxWidth && current.isNotEmpty()) {
            result += current
            current = ch.toString()
        } else {
            current = next
        }
    }
    if (current.isNotEmpty()) result += current
    return result
}
