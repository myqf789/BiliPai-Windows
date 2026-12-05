package com.android.purebilibili.feature.video.ambient

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import com.android.purebilibili.core.platform.monotonicElapsedMs

/** Reads changing images and fade progress only in draw; has no input semantics. */
@Composable
internal fun PlayerAmbientGlow(presentation: AmbientPresentation, fullscreen: Boolean, modifier: Modifier = Modifier) {
    val visualActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val motionAllowed = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val painter = remember { AmbientEdgePainter() }
    val visibilityAlpha = remember(presentation) { Animatable(0f) }
    LaunchedEffect(presentation, visualActive, motionAllowed) {
        var epoch = presentation.epoch
        snapshotFlow {
            val frame = presentation.current
            AmbientVisibilityTarget(frame != null, presentation.visibilityGate(),
                visualActive && presentation.visible && frame != null && frame.refreshGeneration >= presentation.requiredRefresh,
                presentation.epoch)
        }.collectLatest { (hasFrame, gateOpen, show, nextEpoch) ->
            if (epoch != nextEpoch) {
                epoch = nextEpoch
                visibilityAlpha.snapTo(0f)
            }
            if (!hasFrame || !gateOpen || !visualActive) {
                // Shared-card motion must never carry an external halo. Recovery waits
                // for a fresh sample and then fades in; old video frames are not retained.
                visibilityAlpha.snapTo(0f)
            } else if (!motionAllowed) {
                visibilityAlpha.snapTo(if (show) 1f else 0f)
            } else {
                visibilityAlpha.animateTo(if (show) 1f else 0f,
                    tween(durationMillis = if (show) 180 else 80, easing = LinearEasing))
            }
        }
    }
    var drawTime by remember { mutableLongStateOf(0L) }
    var originInWindow by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(presentation, visualActive, motionAllowed) {
        snapshotFlow { Triple(presentation.current?.atMs, presentation.visible && presentation.visibilityGate(), presentation.failureFadeAt) }
            .collectLatest { (frameTime, visible, failureTime) ->
                if (frameTime != null && visible && visualActive && motionAllowed) {
                    val until = maxOf(frameTime + (presentation.current?.transitionMs ?: 120L), (failureTime ?: 0) + 200)
                    do {
                        withFrameNanos { drawTime = monotonicElapsedMs() }
                    } while (drawTime < until)
                } else if (frameTime != null) {
                    drawTime = frameTime + (presentation.current?.transitionMs ?: 120L)
                }
            }
    }
    val backgroundLuminance = com.android.purebilibili.core.ui.AppSurfaceTokens.background().luminance()
    val inlineGlowStrength = if (backgroundLuminance > 0.5f) 0.45f else 1f
    Canvas(modifier.onGloballyPositioned { originInWindow = it.positionInWindow() }) {
        val current = presentation.current
        if (current == null) {
            painter.clearImages()
            return@Canvas
        }
        if (!visualActive || !presentation.visibilityGate() || visibilityAlpha.value <= 0f) return@Canvas
        val previous = presentation.previous
        val progress = ((drawTime - current.atMs) / current.transitionMs.toFloat()).coerceIn(0f, 1f)
        val failure = presentation.failureFadeAt?.let { 1f - ((drawTime - it) / 200f).coerceIn(0f, 1f) } ?: 1f
        val aspect = presentation.aspectRatio.coerceAtLeast(0.01f)
        val video = if (fullscreen) {
            val measuredVideo = presentation.videoBoundsInWindow()?.translate(-originInWindow)
            val w = minOf(size.width, size.height * aspect)
            val h = minOf(size.height, size.width / aspect)
            measuredVideo ?: Rect((size.width - w) / 2, (size.height - h) / 2, (size.width + w) / 2, (size.height + h) / 2)
        } else presentation.inlineBoundsInWindow?.translate(-originInWindow)
            ?: Rect(0f, 0f, size.width, size.height)
        val viewport = Rect(0f, 0f, size.width, size.height)
        val spread = if (fullscreen) AmbientGlowInsets(
            left = video.left.coerceAtLeast(0f) * 1.25f,
            top = video.top.coerceAtLeast(0f) * 1.25f,
            right = (size.width - video.right).coerceAtLeast(0f) * 1.25f,
            bottom = (size.height - video.bottom).coerceAtLeast(0f) * 1.25f,
        //  [内联环境光] 手机详情页视频满宽，顶部/左右本无扩散空间；底部光晕压在
        //  浅色内容区上读起来像阴影/脏渐变，按反馈取消底部扩散（bottom=0 时
        //  底边与底角蒙版尺寸为 0，直接跳过绘制）。平板等留白布局的侧面光晕保留。
        ) else AmbientGlowInsets(
            left = 30.dp.toPx(),
            top = 30.dp.toPx(),
            right = 30.dp.toPx(),
            bottom = 0f,
        )
        val opacity = if (fullscreen) {
            (presentation.opacity * 1.6f).coerceAtMost(0.72f)
        } else {
            //  [内联环境光] 浅色背景下光晕是"深色压白底"，读起来像污渍而非光；
            //  降档保留氛围，深色主题维持原强度。
            presentation.opacity * inlineGlowStrength
        }
        // The host owns real layout space; no drawing behind the title/comments.
        clipRect(0f, 0f, size.width, size.height) {
            clipRect(video.left, video.top, video.right, video.bottom, ClipOp.Difference) {
                painter.draw(this, viewport, video, spread, fullscreen, current, previous, progress, opacity * failure * visibilityAlpha.value)
            }
        }
    }
}

private data class AmbientVisibilityTarget(val hasFrame: Boolean, val gateOpen: Boolean, val show: Boolean, val epoch: Long)

