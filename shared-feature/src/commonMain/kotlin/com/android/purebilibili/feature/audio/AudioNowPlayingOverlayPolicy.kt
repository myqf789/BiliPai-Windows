package com.android.purebilibili.feature.audio

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession

/** 听视频小横条悬浮在内容上方时，列表/悬浮按钮需要上浮的额外避让高度。 */
val NowPlayingBarOverlayAvoidancePadding: Dp = Dp(76f)

/** 订阅听视频小横条是否悬浮在内容上方（AppNavigation 全局发布）。 */
@Composable
fun rememberNowPlayingBarOverlayVisible(): Boolean {
    return AudioNowPlayingSession
        .barOverlayVisible
        .collectAsStateWithLifecycle()
        .value
}
