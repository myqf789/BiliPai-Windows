package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit = remember { { _ -> } }
