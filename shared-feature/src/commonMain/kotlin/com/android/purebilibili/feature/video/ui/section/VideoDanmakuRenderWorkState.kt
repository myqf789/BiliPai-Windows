package com.android.purebilibili.feature.video.ui.section

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.player.playbackWindowMinimumLifecycle
import com.android.purebilibili.core.player.rememberIsInMultiWindowPlaybackMode
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

/**
 * 分屏和 PiP 中 Activity 只到 STARTED 时，弹幕仍可随画面继续渲染。
 */
fun shouldRunDanmakuRenderWork(
    pageActive: Boolean,
    lifecycleState: Lifecycle.State,
    isInPipMode: Boolean,
    inMultiWindowPlayback: Boolean,
): Boolean = pageActive && lifecycleState.isAtLeast(
    playbackWindowMinimumLifecycle(inMultiWindowPlayback, isInPipMode)
)

/**
 * 弹幕是画面内容，不能跟着窗口焦点停。
 * 分屏和 PiP 中窗口可见时继续渲染，进后台后停止。
 */
@Composable
internal fun rememberDanmakuRenderWorkActive(isInPipMode: Boolean): Boolean {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return shouldRunDanmakuRenderWork(
        pageActive = LocalVisualWorkAllowed.current,
        lifecycleState = lifecycleState,
        isInPipMode = isInPipMode,
        inMultiWindowPlayback = rememberIsInMultiWindowPlaybackMode(),
    )
}
