package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

@Composable
internal actual fun DisableCommentDialogWindowAnimations() {
    val dialogView = LocalView.current
    DisposableEffect(dialogView) {
        ((dialogView.parent as? DialogWindowProvider) ?: (dialogView as? DialogWindowProvider))
            ?.window?.setWindowAnimations(0)
        onDispose { }
    }
}
