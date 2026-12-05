package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.findViewTreeNavigationEventDispatcherOwner

@Composable
internal actual fun ProvideWindowNavigationEventDispatcherOwner(
    content: @Composable () -> Unit,
) {
    val windowOwner = LocalView.current.findViewTreeNavigationEventDispatcherOwner()
        ?: LocalNavigationEventDispatcherOwner.current
    if (windowOwner != null) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides windowOwner) {
            content()
        }
    } else {
        content()
    }
}
