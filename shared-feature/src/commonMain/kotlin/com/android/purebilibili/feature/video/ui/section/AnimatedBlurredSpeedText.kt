package com.android.purebilibili.feature.video.ui.section

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
import kotlin.math.abs
import kotlin.math.roundToInt

fun isLongPressSpeedAnchorTick(speed: Float): Boolean {
    val anchors = floatArrayOf(0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f, 5.0f)
    return anchors.any { abs(speed - it) < 0.02f }
}

fun formatLongPressSpeedLabel(speed: Float): String {
    val scaled100 = (speed * 100f).roundToInt()
    val whole = scaled100 / 100
    val frac = scaled100 % 100
    return when {
        frac == 0 -> "${whole}.0x"
        frac % 10 == 0 -> "${whole}.${frac / 10}x"
        else -> "${whole}.${frac.toString().padStart(2, '0')}x"
    }
}

/**
 * 带方向性光学模糊的倍速数值切换组件：
 * - 加速时旧值向上散焦淡出、新值从下方聚焦滑入；减速时反向运动；
 * - 全部逐帧位移、透明度、缩放与 RenderEffect 模糊半径均延后到 graphicsLayer 阶段读取，零逐帧重组；
 * - 减少动态效果或 Android 12 以下自动优雅降级，静止时无后台动画循环。
 */
@Composable
fun AnimatedBlurredSpeedText(
    speed: Float,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = rememberSystemReduceMotion(),
) {
    val targetLabel = formatLongPressSpeedLabel(speed)
    var displayedLabel by remember { mutableStateOf(targetLabel) }
    var previousLabel by remember { mutableStateOf<String?>(null) }
    var lastSpeed by remember { mutableFloatStateOf(speed) }
    var direction by remember { mutableIntStateOf(1) }
    val progress = remember { Animatable(1f) }
    val blurCache = remember { BlurRenderEffectCache() }
    DisposableEffect(blurCache) {
        onDispose { blurCache.clear() }
    }
    LaunchedEffect(targetLabel, reduceMotion) {
        if (targetLabel == displayedLabel) return@LaunchedEffect
        val increasing = speed >= lastSpeed
        direction = if (increasing) 1 else -1
        lastSpeed = speed
        if (reduceMotion) {
            previousLabel = null
            displayedLabel = targetLabel
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        previousLabel = displayedLabel
        displayedLabel = targetLabel
        progress.snapTo(0f)
        val anchorHit = isLongPressSpeedAnchorTick(speed)
        if (anchorHit) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 540f),
            )
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 155, easing = FastOutSlowInEasing),
            )
        }
        previousLabel = null
    }
    Box(
        modifier = modifier.animateContentSize(
            animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 560f),
        ),
        contentAlignment = Alignment.Center,
    ) {
        val outgoing = previousLabel
        if (outgoing != null) {
            AppText(
                text = outgoing,
                style = style,
                color = color,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val travelPx = 11.dp.toPx()
                    translationY = -direction * travelPx * p
                    alpha = (1f - p * 1.35f).coerceIn(0f, 1f)
                    val scale = 1f - 0.14f * p
                    scaleX = scale
                    scaleY = scale
                    renderEffect = if (reduceMotion) null else blurCache.resolve(5.5.dp.toPx() * p)
                },
            )
        }
        AppText(
            text = displayedLabel,
            style = style,
            color = color,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                val rawP = progress.value
                val p = rawP.coerceIn(0f, 1f)
                val travelPx = 11.dp.toPx()
                translationY = direction * travelPx * (1f - p)
                alpha = if (outgoing == null) 1f else ((p - 0.06f) / 0.78f).coerceIn(0f, 1f)
                val scale = if (outgoing == null) 1f else (0.88f + 0.12f * rawP).coerceIn(0.86f, 1.07f)
                scaleX = scale
                scaleY = scale
                renderEffect = if (reduceMotion || outgoing == null) {
                    null
                } else {
                    blurCache.resolve(5.5.dp.toPx() * (1f - p))
                }
            },
        )
    }
}
