package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 对弹窗背后的内容层应用实时模糊（Android API 31+；Windows 10 桌面端严格空实现，禁止 Win11 Mica 与全局窗口实时模糊）。
 */
@Composable
expect fun ModalWindowBlurBehindEffect(
    enabled: Boolean = true,
    radius: Dp = 24.dp,
    progress: () -> Float = { 1f },
)
