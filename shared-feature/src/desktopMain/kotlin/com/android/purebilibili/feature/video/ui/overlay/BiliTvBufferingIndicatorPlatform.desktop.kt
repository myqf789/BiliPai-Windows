package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.rememberVisualWorkActive

@Composable
internal actual fun BiliTvAnimatedBufferingIndicator(
    tint: Color,
    modifier: Modifier,
    size: Dp,
) {
    val reduceMotion = LocalSystemReduceMotion.current
    val active = rememberVisualWorkActive() && !reduceMotion
    val pulse = if (active) {
        val transition = rememberInfiniteTransition(label = "biliTvBuffering")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 550, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "biliTvEyeAlpha",
        ).value
    } else {
        1f
    }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = (w * 0.085f).coerceAtLeast(1.5f)
        // Antennas
        drawLine(
            color = tint,
            start = Offset(w * 0.30f, h * 0.14f),
            end = Offset(w * 0.44f, h * 0.30f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.70f, h * 0.14f),
            end = Offset(w * 0.56f, h * 0.30f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // TV screen frame
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.30f),
            size = Size(w * 0.72f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = stroke),
        )
        // Blinking eyes
        val eyeColor = tint.copy(alpha = pulse)
        drawLine(
            color = eyeColor,
            start = Offset(w * 0.35f, h * 0.50f),
            end = Offset(w * 0.35f, h * 0.65f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = eyeColor,
            start = Offset(w * 0.65f, h * 0.50f),
            end = Offset(w * 0.65f, h * 0.65f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
