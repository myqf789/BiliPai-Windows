package com.android.purebilibili.feature.settings

import androidx.compose.ui.input.key.KeyEvent

internal actual fun capturePlatformShortcutKeyEvent(keyEvent: KeyEvent): PlatformCapturedShortcutKey? {
    val native = keyEvent.nativeKeyEvent
    if (
        native.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE ||
        native.keyCode == android.view.KeyEvent.KEYCODE_BACK
    ) {
        return null
    }
    return PlatformCapturedShortcutKey(
        keyCode = native.keyCode,
        metaState = native.metaState,
        isRepeat = native.repeatCount != 0,
    )
}
