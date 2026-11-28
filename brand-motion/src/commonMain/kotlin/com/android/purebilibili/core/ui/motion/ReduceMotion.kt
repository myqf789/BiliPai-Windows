package com.android.purebilibili.core.ui.motion

import androidx.compose.runtime.Composable

/**
 * 系统是否处于「减弱动效」状态。
 *
 * Android 上以系统动画时长缩放为准；Desktop (Win10) 上通过 Win32
 * `SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION)` 查询系统动画开关，失败时安全回落 `false`。
 */
@Composable
expect fun rememberSystemReduceMotion(): Boolean

/**
 * 单调递增毫秒时间戳，用于动画播放与停留超时记账，避免使用平台受限的 `SystemClock`。
 */
expect fun monotonicElapsedMs(): Long
