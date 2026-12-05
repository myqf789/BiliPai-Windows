package com.android.purebilibili.feature.video.annotation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class NormalizedStrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
)

data class VideoAnnotationStroke(
    val colorArgb: Int,
    val widthRatio: Float,
    val points: List<NormalizedStrokePoint>,
)

val VIDEO_ANNOTATION_PALETTE = listOf(
    Color(0xFFFF3B30), // 批注红
    Color(0xFFFFCC00), // 重点黄
    Color(0xFF0A84FF), // 标注蓝
    Color(0xFFFFFFFF), // 亮白
)

/** 仅允许手写笔或鼠标触发进度条悬停缩略图预览，绝不干扰触屏按压与拖动。 */
fun shouldActivatePointerHoverPreview(
    isStylusOrMouse: Boolean,
    isSeekScrubbing: Boolean,
    durationMs: Long,
): Boolean = isStylusOrMouse && !isSeekScrubbing && durationMs > 0L

/** 根据笔压感平滑调节线宽系数（0.65x..1.55x），手指或无压感设备维持 1.0x。 */
fun resolveStylusStrokeWidthScale(pressure: Float?): Float {
    val safe = pressure?.takeIf { it.isFinite() && it > 0f } ?: return 1f
    return (0.65f + safe.coerceIn(0f, 1.2f) * 0.75f).coerceIn(0.65f, 1.55f)
}

fun defaultAnnotationColorArgb(): Int = VIDEO_ANNOTATION_PALETTE.first().toArgb()
