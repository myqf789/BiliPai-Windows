package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit = remember { { _ -> } }

@Composable
internal actual fun rememberPlatformRichHapticDispatcher(): ((AppRichHapticPattern, AppHapticTexture) -> Unit)? = null
