package com.android.purebilibili.core.util

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.ui.AppHapticScene

@Composable
actual fun rememberVisibleHapticFeedback(
    scene: AppHapticScene,
    isVisible: Boolean,
): (HapticType) -> Unit = rememberHapticFeedback(scene)

@Composable
actual fun rememberHapticFeedback(
    scene: AppHapticScene,
): (HapticType) -> Unit = { _ -> }
