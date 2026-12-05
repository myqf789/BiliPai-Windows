package com.android.purebilibili.feature.video.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import com.android.purebilibili.core.ui.adaptive.CustomKeyBinding
import com.android.purebilibili.core.ui.adaptive.normalizeShortcutModifiers

actual fun extractCustomKeyBinding(event: KeyEvent): CustomKeyBinding {
    var mask = 0
    if (event.isCtrlPressed) mask = mask or 4096
    if (event.isAltPressed) mask = mask or 2
    if (event.isShiftPressed) mask = mask or 1
    if (event.isMetaPressed) mask = mask or 65536
    val androidKeyCode = when (event.key) {
        Key.Spacebar -> 62
        Key.Enter, Key.NumPadEnter -> 66
        Key.Tab -> 61
        Key.Backspace -> 67
        Key.Delete -> 112
        Key.DirectionLeft -> 21
        Key.DirectionRight -> 22
        Key.DirectionUp -> 19
        Key.DirectionDown -> 20
        Key.LeftBracket -> 71
        Key.RightBracket -> 72
        Key.A -> 29
        Key.B -> 30
        Key.C -> 31
        Key.D -> 32
        Key.E -> 33
        Key.F -> 34
        Key.G -> 35
        Key.H -> 36
        Key.I -> 37
        Key.J -> 38
        Key.K -> 39
        Key.L -> 40
        Key.M -> 41
        Key.N -> 42
        Key.O -> 43
        Key.P -> 44
        Key.Q -> 45
        Key.R -> 46
        Key.S -> 47
        Key.T -> 48
        Key.U -> 49
        Key.V -> 50
        Key.W -> 51
        Key.X -> 52
        Key.Y -> 53
        Key.Z -> 54
        else -> (event.nativeKeyEvent as? java.awt.event.KeyEvent)?.keyCode ?: 0
    }
    return CustomKeyBinding(
        keyCode = androidKeyCode,
        modifiers = normalizeShortcutModifiers(mask),
    )
}
