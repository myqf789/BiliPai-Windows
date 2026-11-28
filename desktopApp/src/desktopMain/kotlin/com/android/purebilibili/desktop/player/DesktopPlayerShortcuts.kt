package com.android.purebilibili.desktop.player

import androidx.compose.ui.input.key.Key
import java.awt.event.KeyEvent as AwtKeyEvent

enum class DesktopShortcutKey {
    SPACE,
    LEFT,
    RIGHT,
    UP,
    DOWN,
    F,
    D,
    M,
    ESCAPE,
    ENTER,
    DIGIT_0,
    DIGIT_1,
    DIGIT_2,
    DIGIT_3,
    DIGIT_4,
    DIGIT_5,
    DIGIT_6,
    DIGIT_7,
    DIGIT_8,
    DIGIT_9,
}

sealed interface DesktopPlayerShortcutAction {
    data object TogglePlayPause : DesktopPlayerShortcutAction
    data class SeekRelative(val deltaMs: Long) : DesktopPlayerShortcutAction
    data class SeekPercent(val fraction: Float) : DesktopPlayerShortcutAction
    data class SetLongPressBoost(val active: Boolean) : DesktopPlayerShortcutAction
    data class AdjustVolume(val delta: Float) : DesktopPlayerShortcutAction
    data object ToggleFullscreen : DesktopPlayerShortcutAction
    data object ToggleDanmaku : DesktopPlayerShortcutAction
    data object ToggleMute : DesktopPlayerShortcutAction
    data object DismissPopupOrExitFullscreen : DesktopPlayerShortcutAction
}

class DesktopKeyboardShortcutController(
    private val seekStepMs: Long = DEFAULT_SEEK_STEP_MS,
    private val longSeekStepMs: Long = DEFAULT_LONG_SEEK_STEP_MS,
    private val volumeStep: Float = DEFAULT_VOLUME_STEP,
    private val longPressThresholdMs: Long = DEFAULT_LONG_PRESS_THRESHOLD_MS,
) {
    private var rightPressedAtMs: Long? = null
    private var longPressBoostActive: Boolean = false

    fun onKeyDown(
        key: DesktopShortcutKey,
        shiftPressed: Boolean = false,
        ctrlOrAltOrMetaPressed: Boolean = false,
        isTextInputActive: Boolean = false,
        isRepeat: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): DesktopPlayerShortcutAction? {
        if (isTextInputActive || ctrlOrAltOrMetaPressed) return null

        if (key == DesktopShortcutKey.RIGHT && !shiftPressed) {
            val pressedAt = rightPressedAtMs
            if (pressedAt == null) {
                rightPressedAtMs = nowMs
                longPressBoostActive = false
                return null
            }
            if (!longPressBoostActive && (isRepeat || nowMs - pressedAt >= longPressThresholdMs)) {
                longPressBoostActive = true
                return DesktopPlayerShortcutAction.SetLongPressBoost(active = true)
            }
            return null
        }

        if (isRepeat && key != DesktopShortcutKey.LEFT && key != DesktopShortcutKey.UP && key != DesktopShortcutKey.DOWN) {
            return null
        }

        return when (key) {
            DesktopShortcutKey.SPACE -> DesktopPlayerShortcutAction.TogglePlayPause
            DesktopShortcutKey.LEFT -> DesktopPlayerShortcutAction.SeekRelative(
                if (shiftPressed) -longSeekStepMs else -seekStepMs
            )
            DesktopShortcutKey.RIGHT -> DesktopPlayerShortcutAction.SeekRelative(longSeekStepMs)
            DesktopShortcutKey.UP -> DesktopPlayerShortcutAction.AdjustVolume(volumeStep)
            DesktopShortcutKey.DOWN -> DesktopPlayerShortcutAction.AdjustVolume(-volumeStep)
            DesktopShortcutKey.F,
            DesktopShortcutKey.ENTER -> DesktopPlayerShortcutAction.ToggleFullscreen
            DesktopShortcutKey.D -> DesktopPlayerShortcutAction.ToggleDanmaku
            DesktopShortcutKey.M -> DesktopPlayerShortcutAction.ToggleMute
            DesktopShortcutKey.ESCAPE -> DesktopPlayerShortcutAction.DismissPopupOrExitFullscreen
            DesktopShortcutKey.DIGIT_0 -> DesktopPlayerShortcutAction.SeekPercent(0.0f)
            DesktopShortcutKey.DIGIT_1 -> DesktopPlayerShortcutAction.SeekPercent(0.1f)
            DesktopShortcutKey.DIGIT_2 -> DesktopPlayerShortcutAction.SeekPercent(0.2f)
            DesktopShortcutKey.DIGIT_3 -> DesktopPlayerShortcutAction.SeekPercent(0.3f)
            DesktopShortcutKey.DIGIT_4 -> DesktopPlayerShortcutAction.SeekPercent(0.4f)
            DesktopShortcutKey.DIGIT_5 -> DesktopPlayerShortcutAction.SeekPercent(0.5f)
            DesktopShortcutKey.DIGIT_6 -> DesktopPlayerShortcutAction.SeekPercent(0.6f)
            DesktopShortcutKey.DIGIT_7 -> DesktopPlayerShortcutAction.SeekPercent(0.7f)
            DesktopShortcutKey.DIGIT_8 -> DesktopPlayerShortcutAction.SeekPercent(0.8f)
            DesktopShortcutKey.DIGIT_9 -> DesktopPlayerShortcutAction.SeekPercent(0.9f)
        }
    }

    fun checkLongPressTick(nowMs: Long = System.currentTimeMillis()): DesktopPlayerShortcutAction? {
        val pressedAt = rightPressedAtMs ?: return null
        if (!longPressBoostActive && nowMs - pressedAt >= longPressThresholdMs) {
            longPressBoostActive = true
            return DesktopPlayerShortcutAction.SetLongPressBoost(active = true)
        }
        return null
    }

    fun onKeyUp(
        key: DesktopShortcutKey,
        nowMs: Long = System.currentTimeMillis(),
    ): DesktopPlayerShortcutAction? {
        if (key != DesktopShortcutKey.RIGHT) return null
        val pressedAt = rightPressedAtMs ?: return null
        rightPressedAtMs = null
        return if (longPressBoostActive || nowMs - pressedAt >= longPressThresholdMs) {
            longPressBoostActive = false
            DesktopPlayerShortcutAction.SetLongPressBoost(active = false)
        } else {
            DesktopPlayerShortcutAction.SeekRelative(seekStepMs)
        }
    }

    fun onMouseWheel(wheelRotation: Int): DesktopPlayerShortcutAction? {
        if (wheelRotation == 0) return null
        // Negative wheelRotation means scrolling up (increase volume); positive means down.
        val steps = -wheelRotation
        return DesktopPlayerShortcutAction.AdjustVolume(steps * volumeStep)
    }

    fun reset() {
        rightPressedAtMs = null
        longPressBoostActive = false
    }

    companion object {
        const val DEFAULT_SEEK_STEP_MS = 5_000L
        const val DEFAULT_LONG_SEEK_STEP_MS = 10_000L
        const val DEFAULT_VOLUME_STEP = 0.05f
        const val DEFAULT_LONG_PRESS_THRESHOLD_MS = 300L
    }
}

fun mapAwtKeyCode(awtKeyCode: Int): DesktopShortcutKey? = when (awtKeyCode) {
    AwtKeyEvent.VK_SPACE -> DesktopShortcutKey.SPACE
    AwtKeyEvent.VK_LEFT -> DesktopShortcutKey.LEFT
    AwtKeyEvent.VK_RIGHT -> DesktopShortcutKey.RIGHT
    AwtKeyEvent.VK_UP -> DesktopShortcutKey.UP
    AwtKeyEvent.VK_DOWN -> DesktopShortcutKey.DOWN
    AwtKeyEvent.VK_F -> DesktopShortcutKey.F
    AwtKeyEvent.VK_D -> DesktopShortcutKey.D
    AwtKeyEvent.VK_M -> DesktopShortcutKey.M
    AwtKeyEvent.VK_ESCAPE -> DesktopShortcutKey.ESCAPE
    AwtKeyEvent.VK_ENTER -> DesktopShortcutKey.ENTER
    AwtKeyEvent.VK_0, AwtKeyEvent.VK_NUMPAD0 -> DesktopShortcutKey.DIGIT_0
    AwtKeyEvent.VK_1, AwtKeyEvent.VK_NUMPAD1 -> DesktopShortcutKey.DIGIT_1
    AwtKeyEvent.VK_2, AwtKeyEvent.VK_NUMPAD2 -> DesktopShortcutKey.DIGIT_2
    AwtKeyEvent.VK_3, AwtKeyEvent.VK_NUMPAD3 -> DesktopShortcutKey.DIGIT_3
    AwtKeyEvent.VK_4, AwtKeyEvent.VK_NUMPAD4 -> DesktopShortcutKey.DIGIT_4
    AwtKeyEvent.VK_5, AwtKeyEvent.VK_NUMPAD5 -> DesktopShortcutKey.DIGIT_5
    AwtKeyEvent.VK_6, AwtKeyEvent.VK_NUMPAD6 -> DesktopShortcutKey.DIGIT_6
    AwtKeyEvent.VK_7, AwtKeyEvent.VK_NUMPAD7 -> DesktopShortcutKey.DIGIT_7
    AwtKeyEvent.VK_8, AwtKeyEvent.VK_NUMPAD8 -> DesktopShortcutKey.DIGIT_8
    AwtKeyEvent.VK_9, AwtKeyEvent.VK_NUMPAD9 -> DesktopShortcutKey.DIGIT_9
    else -> null
}

fun mapComposeKey(key: Key): DesktopShortcutKey? = when (key) {
    Key.Spacebar -> DesktopShortcutKey.SPACE
    Key.DirectionLeft -> DesktopShortcutKey.LEFT
    Key.DirectionRight -> DesktopShortcutKey.RIGHT
    Key.DirectionUp -> DesktopShortcutKey.UP
    Key.DirectionDown -> DesktopShortcutKey.DOWN
    Key.F -> DesktopShortcutKey.F
    Key.D -> DesktopShortcutKey.D
    Key.M -> DesktopShortcutKey.M
    Key.Escape -> DesktopShortcutKey.ESCAPE
    Key.Enter, Key.NumPadEnter -> DesktopShortcutKey.ENTER
    Key.Zero, Key.NumPad0 -> DesktopShortcutKey.DIGIT_0
    Key.One, Key.NumPad1 -> DesktopShortcutKey.DIGIT_1
    Key.Two, Key.NumPad2 -> DesktopShortcutKey.DIGIT_2
    Key.Three, Key.NumPad3 -> DesktopShortcutKey.DIGIT_3
    Key.Four, Key.NumPad4 -> DesktopShortcutKey.DIGIT_4
    Key.Five, Key.NumPad5 -> DesktopShortcutKey.DIGIT_5
    Key.Six, Key.NumPad6 -> DesktopShortcutKey.DIGIT_6
    Key.Seven, Key.NumPad7 -> DesktopShortcutKey.DIGIT_7
    Key.Eight, Key.NumPad8 -> DesktopShortcutKey.DIGIT_8
    Key.Nine, Key.NumPad9 -> DesktopShortcutKey.DIGIT_9
    else -> null
}
