package com.android.purebilibili.feature.settings

import androidx.compose.ui.input.key.KeyEvent

internal data class PlatformCapturedShortcutKey(
    val keyCode: Int,
    val metaState: Int,
    val isRepeat: Boolean = false,
)

internal expect fun capturePlatformShortcutKeyEvent(keyEvent: KeyEvent): PlatformCapturedShortcutKey?
