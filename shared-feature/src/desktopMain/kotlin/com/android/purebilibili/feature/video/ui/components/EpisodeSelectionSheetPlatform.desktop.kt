package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable

@Composable
internal actual fun ProvideWindowNavigationEventDispatcherOwner(
    content: @Composable () -> Unit,
) {
    content()
}
