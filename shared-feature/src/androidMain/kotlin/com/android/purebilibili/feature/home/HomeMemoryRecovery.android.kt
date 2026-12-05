package com.android.purebilibili.feature.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

@Composable
internal actual fun currentHomeRecoveryHost(): Any? = LocalActivity.current

@Composable
internal actual fun RegisterHomeMemoryCapture(capture: () -> HomeFeedMemorySnapshot?) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val latestCapture by rememberUpdatedState(capture)
    DisposableEffect(activity) {
        val unregister = HomeMemoryRecoveryHooks.registerHome(activity) { latestCapture() }
        onDispose { unregister() }
    }
}
