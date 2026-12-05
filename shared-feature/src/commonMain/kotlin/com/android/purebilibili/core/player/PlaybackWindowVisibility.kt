package com.android.purebilibili.core.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

@Composable
expect fun rememberIsInMultiWindowPlaybackMode(): Boolean

fun playbackWindowMinimumLifecycle(
    inMultiWindowPlayback: Boolean,
    isInPipMode: Boolean = false,
): Lifecycle.State = if (inMultiWindowPlayback || isInPipMode) {
    Lifecycle.State.STARTED
} else {
    Lifecycle.State.RESUMED
}

@Composable
fun rememberPlaybackWindowMinimumLifecycle(): Lifecycle.State =
    playbackWindowMinimumLifecycle(rememberIsInMultiWindowPlaybackMode())

/** 播放内容跟随可见窗口，分屏失焦后继续更新，页面离屏后停止。 */
@Composable
fun rememberVisiblePlaybackWorkActive(): Boolean {
    val minimumState = rememberPlaybackWindowMinimumLifecycle()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return LocalVisualWorkAllowed.current && lifecycleState.isAtLeast(minimumState)
}
