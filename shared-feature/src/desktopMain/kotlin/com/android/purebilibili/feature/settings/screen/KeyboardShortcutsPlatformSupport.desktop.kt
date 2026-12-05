package com.android.purebilibili.feature.settings

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import java.awt.event.KeyEvent as AwtKeyEvent

internal actual fun capturePlatformShortcutKeyEvent(keyEvent: KeyEvent): PlatformCapturedShortcutKey? {
    if (keyEvent.key == Key.Escape || keyEvent.key == Key.Back) {
        return null
    }
    val awtEvent = keyEvent.nativeKeyEvent as? AwtKeyEvent
    val vk = awtEvent?.keyCode ?: return null
    if (vk == AwtKeyEvent.VK_ESCAPE) {
        return null
    }
    var metaState = 0
    if (keyEvent.isCtrlPressed) metaState = metaState or 4096
    if (keyEvent.isAltPressed) metaState = metaState or 2
    if (keyEvent.isShiftPressed) metaState = metaState or 1
    if (keyEvent.isMetaPressed) metaState = metaState or 65536

    val mappedKeyCode = when (vk) {
        AwtKeyEvent.VK_SHIFT -> 59
        AwtKeyEvent.VK_CONTROL -> 113
        AwtKeyEvent.VK_ALT -> 57
        AwtKeyEvent.VK_META, AwtKeyEvent.VK_WINDOWS -> 117
        AwtKeyEvent.VK_CAPS_LOCK -> 115
        AwtKeyEvent.VK_NUM_LOCK -> 143
        AwtKeyEvent.VK_SCROLL_LOCK -> 116
        AwtKeyEvent.VK_SPACE -> 62
        AwtKeyEvent.VK_ENTER -> 66
        AwtKeyEvent.VK_TAB -> 61
        AwtKeyEvent.VK_BACK_SPACE -> 67
        AwtKeyEvent.VK_DELETE -> 112
        AwtKeyEvent.VK_LEFT -> 21
        AwtKeyEvent.VK_RIGHT -> 22
        AwtKeyEvent.VK_UP -> 19
        AwtKeyEvent.VK_DOWN -> 20
        AwtKeyEvent.VK_COMMA -> 55
        AwtKeyEvent.VK_PERIOD -> 56
        AwtKeyEvent.VK_SLASH -> 76
        AwtKeyEvent.VK_BACK_SLASH -> 73
        AwtKeyEvent.VK_SEMICOLON -> 74
        AwtKeyEvent.VK_QUOTE -> 75
        AwtKeyEvent.VK_OPEN_BRACKET -> 71
        AwtKeyEvent.VK_CLOSE_BRACKET -> 72
        AwtKeyEvent.VK_MINUS -> 69
        AwtKeyEvent.VK_EQUALS -> 70
        AwtKeyEvent.VK_BACK_QUOTE -> 68
        in AwtKeyEvent.VK_A..AwtKeyEvent.VK_Z -> 29 + (vk - AwtKeyEvent.VK_A)
        in AwtKeyEvent.VK_0..AwtKeyEvent.VK_9 -> 7 + (vk - AwtKeyEvent.VK_0)
        in AwtKeyEvent.VK_NUMPAD0..AwtKeyEvent.VK_NUMPAD9 -> 144 + (vk - AwtKeyEvent.VK_NUMPAD0)
        in AwtKeyEvent.VK_F1..AwtKeyEvent.VK_F12 -> 131 + (vk - AwtKeyEvent.VK_F1)
        else -> vk
    }
    return PlatformCapturedShortcutKey(
        keyCode = mappedKeyCode,
        metaState = metaState,
        isRepeat = false,
    )
}
