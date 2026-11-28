package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
actual fun ModalWindowBlurBehindEffect(
    enabled: Boolean,
    radius: Dp,
    progress: () -> Float,
) {
    // Win10 极低开销红线：禁用 Win11 Mica 与弹窗背后全局实时模糊。
}
