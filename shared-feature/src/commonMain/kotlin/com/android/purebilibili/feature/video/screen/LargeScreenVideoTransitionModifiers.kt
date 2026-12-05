package com.android.purebilibili.feature.video.screen

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.isVideoCardReturnContentYieldActive
import com.android.purebilibili.core.ui.transition.resolveNowPlayingBarSourceChromeReveal
import com.android.purebilibili.core.ui.transition.resolveSourceShellFillReveal
import com.android.purebilibili.core.ui.transition.resolveVideoCardDetailChromeAlpha
import com.android.purebilibili.core.ui.transition.resolveVideoCardNativeBodyPresence

fun Modifier.videoDetailTransitionChrome(alphaProvider: () -> Float): Modifier =
    graphicsLayer { alpha = alphaProvider().coerceIn(0f, 1f) }

/** 仅在绘制阶段按转场进度衰减侧栏与影院底色，不触发重组也不额外建离屏层。 */
fun Modifier.videoDetailTransitionSurface(
    color: Color,
    alphaProvider: () -> Float,
): Modifier = drawBehind {
    val alpha = alphaProvider().coerceIn(0f, 1f)
    if (alpha > 0.001f) drawRect(color, alpha = alpha)
}

@Suppress("UNUSED_PARAMETER")
fun resolveVideoDetailFlyingSourceChromeAlpha(
    morphDepthProgress: Float,
    phase: VideoCardTransitionBackgroundPhase,
    isReturnGestureInProgress: Boolean,
    sourceLayout: VideoCardSourceLayout,
    detailContentLoading: Boolean = false,
    isNowPlayingBar: Boolean = false,
    /**
     * 卡片返回是否**已提交**（`markReturning` / 用户点返回）。
     *
     * 提交后 morph 会走到 `phase == IDLE`，但详情 entry 往往还没被卸载。此时
     * [resolveVideoCardDetailChromeAlpha] 的 IDLE 守卫已经返回 **0f**（详情 chrome 让位），
     * 若重建壳继续沿用 `1f − detailChromeAlpha` 的互补关系，就会得到 **1f** —— 一块全不透明的
     * 信息板凭空盖在卡槽上，正是「白色遮罩」。返回已提交时必须让两者**同时为 0**。
     */
    isCommittedCardReturn: Boolean = false,
    preserveNativeViewport: Boolean = false,
): Float {
    // IDLE + 返回已提交：morph 已 settle，视觉所有权交回真正的列表卡，重建壳必须退场。
    // 预测返回手势进行中不算（那时 IDLE 只是手势起点，重建壳仍要参与合成）。
    if (
        isCommittedCardReturn &&
        !isReturnGestureInProgress &&
        phase == VideoCardTransitionBackgroundPhase.IDLE
    ) {
        return 0f
    }
    // The complete bar bitmap must use the same narrow window in both directions.
    // Ordinary opening chrome stays visible until depth 0.72, which stretches the
    // short capsule into large text before the real player has taken over.
    if (isNowPlayingBar) return when {
        phase == VideoCardTransitionBackgroundPhase.OPENING ||
            isVideoCardReturnContentYieldActive(
                phase, isReturnGestureInProgress, morphDepthProgress,
            ) -> resolveNowPlayingBarSourceChromeReveal(morphDepthProgress)
        else -> 0f
    }
    // Native navigation contracts the shell with this same reversible envelope.
    // Waiting for the late media-cover swap leaves an empty info band; using the
    // legacy opening window also makes a quick reverse switch content timelines.
    if (preserveNativeViewport && sourceLayout != VideoCardSourceLayout.COVER_ONLY &&
        (phase == VideoCardTransitionBackgroundPhase.OPENING ||
            isVideoCardReturnContentYieldActive(phase, isReturnGestureInProgress, morphDepthProgress))
    ) {
        return 1f - resolveVideoCardNativeBodyPresence(morphDepthProgress)
    }
    // Opening, settled-detail return, quick reverse, and predictive seek all hide the
    // list slot. The flying entry must keep the complementary info band or the morph
    // is cover-only. COVER_ONLY has no info band; its cover badges still use this alpha.
    val regularAlpha = 1f - resolveVideoCardDetailChromeAlpha(
        morphDepthProgress = morphDepthProgress,
        phase = phase,
        isReturnGestureInProgress = isReturnGestureInProgress,
        sourceLayout = sourceLayout,
    )
    if (!detailContentLoading || !isVideoCardReturnContentYieldActive(
            phase = phase,
            isReturnGestureInProgress = isReturnGestureInProgress,
            morphDepthProgress = morphDepthProgress,
        )
    ) return regularAlpha
    // Loading details need the early shell-fill fallback; playback bars use the
    // separate geometry-safe window above.
    val returnProgress = resolveSourceShellFillReveal(morphDepthProgress)
    return maxOf(regularAlpha, returnProgress)
}
