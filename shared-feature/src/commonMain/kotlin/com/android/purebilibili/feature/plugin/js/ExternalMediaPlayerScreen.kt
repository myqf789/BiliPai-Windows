package com.android.purebilibili.feature.plugin.js

import androidx.compose.runtime.Composable
import kotlin.concurrent.Volatile

@Composable
expect fun ExternalMediaPlayerScreen(
    launchId: String,
    onBack: () -> Unit,
)

/** Host hook registered by `:app`'s Media3 ExoPlayer + DanmakuRenderView screen. */
object ExternalMediaPlayerAndroidHooks {
    @Volatile
    var androidScreen: (@Composable (launchId: String, onBack: () -> Unit) -> Unit)? = null
}
