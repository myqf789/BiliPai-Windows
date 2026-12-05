package com.android.purebilibili.feature.video.annotation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** 将归一化坐标的批注路径无损合成到原始分辨率截图上，返回新位图由调用方回收。 */
fun renderAnnotatedBitmap(
    source: Bitmap,
    strokes: List<VideoAnnotationStroke>,
): Bitmap {
    val output = source.copy(Bitmap.Config.ARGB_8888, true)
    if (strokes.isEmpty()) return output
    val canvas = Canvas(output)
    val width = output.width.toFloat()
    val height = output.height.toFloat()
    val minSide = minOf(width, height).coerceAtLeast(1f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        val pts = stroke.points
        if (pts.isEmpty()) return@forEach
        paint.color = stroke.colorArgb
        val avgPressure = pts.map { it.pressure }.average().toFloat()
        paint.strokeWidth = (stroke.widthRatio * minSide * resolveStylusStrokeWidthScale(avgPressure))
            .coerceIn(2f, minSide * 0.06f)
        if (pts.size == 1) {
            val pt = pts[0]
            canvas.drawPoint(pt.x * width, pt.y * height, paint)
        } else {
            val path = Path()
            path.moveTo(pts[0].x * width, pts[0].y * height)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = (prev.x + curr.x) * 0.5f * width
                val midY = (prev.y + curr.y) * 0.5f * height
                path.quadTo(prev.x * width, prev.y * height, midX, midY)
            }
            val last = pts.last()
            path.lineTo(last.x * width, last.y * height)
            canvas.drawPath(path, paint)
        }
    }
    return output
}
