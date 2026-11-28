package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State

@Composable
actual fun AppDialogWindowExitEffect(progress: State<Float>) {
    // 桌面弹窗无 Android WindowManager dimAmount，保持空实现。
}
