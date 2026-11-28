package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State

/** 窗口遮罩随卡片一起退出，避免系统窗口动画再补一遍淡出。 */
@Composable
expect fun AppDialogWindowExitEffect(progress: State<Float>)
