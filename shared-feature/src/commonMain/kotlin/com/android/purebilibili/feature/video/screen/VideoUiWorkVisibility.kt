package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkKind

internal class VideoUiWorkActions(val update: (Any, VideoUiWorkKind, Boolean) -> Unit)

internal val LocalVideoUiWorkActions = compositionLocalOf<VideoUiWorkActions?> { null }

/** 面板在自己的窗口内判断焦点，避免宿主失焦时误停当前可见的 AI 面板。 */
@Composable
internal fun VideoUiWorkConsumerEffect(kind: VideoUiWorkKind) {
    val actions = LocalVideoUiWorkActions.current ?: return
    val owner = remember { Any() }
    val active = rememberVisualWorkActive()
    DisposableEffect(actions, owner, kind, active) {
        if (active) actions.update(owner, kind, true)
        onDispose { actions.update(owner, kind, false) }
    }
}
