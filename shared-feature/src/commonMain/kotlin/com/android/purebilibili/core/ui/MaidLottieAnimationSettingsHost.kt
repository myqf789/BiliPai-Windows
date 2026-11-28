package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.SettingsManager

@Composable
fun MaidLottieAnimationSettingsHost(content: @Composable () -> Unit) {
    val context = LocalPlatformContext.current
    val enabled = remember(context) { SettingsManager.getMaidLottieAnimationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)

    CompositionLocalProvider(
        LocalMaidLottieAnimationEnabled provides enabled.value,
        content = content,
    )
}
