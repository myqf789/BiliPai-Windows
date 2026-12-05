package com.android.purebilibili.feature.video.player

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.core.ui.adaptive.CustomKeyBinding
import com.android.purebilibili.core.ui.adaptive.CustomShortcutOverrides
import com.android.purebilibili.core.ui.adaptive.CustomShortcutSlot
import com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides

sealed interface PlayerKeyAction {
    data object PlayPause : PlayerKeyAction
    data class SeekRelative(val deltaMs: Long) : PlayerKeyAction
    data class SeekPercent(val fraction: Float) : PlayerKeyAction
    data object VolumeUp : PlayerKeyAction
    data object VolumeDown : PlayerKeyAction
    data object ToggleMute : PlayerKeyAction
    data object ToggleTheaterMode : PlayerKeyAction
    data object ToggleFullscreen : PlayerKeyAction
    data object ToggleDanmaku : PlayerKeyAction
    data object ToggleLike : PlayerKeyAction
    data object Coin : PlayerKeyAction
    data object ToggleFavorite : PlayerKeyAction
    data object TripleAction : PlayerKeyAction
    data object TakeScreenshot : PlayerKeyAction
    data object ToggleScreenLock : PlayerKeyAction
    data object PreviousPart : PlayerKeyAction
    data object NextPart : PlayerKeyAction
    data class SetSpeed(val speed: Float) : PlayerKeyAction
}

const val KEYBOARD_SEEK_SHORT_STEP_MS = 5_000L
const val KEYBOARD_SEEK_LONG_STEP_MS = 10_000L

expect fun extractCustomKeyBinding(event: KeyEvent): CustomKeyBinding

private fun CustomShortcutSlot.toPlayerKeyAction(): PlayerKeyAction? = when (this) {
    CustomShortcutSlot.PlayerPlayPause -> PlayerKeyAction.PlayPause
    CustomShortcutSlot.PlayerTheaterMode -> PlayerKeyAction.ToggleTheaterMode
    CustomShortcutSlot.PlayerFullscreen -> PlayerKeyAction.ToggleFullscreen
    CustomShortcutSlot.PlayerMute -> PlayerKeyAction.ToggleMute
    CustomShortcutSlot.PlayerDanmaku -> PlayerKeyAction.ToggleDanmaku
    CustomShortcutSlot.PlayerLike -> PlayerKeyAction.ToggleLike
    CustomShortcutSlot.PlayerCoin -> PlayerKeyAction.Coin
    CustomShortcutSlot.PlayerFavorite -> PlayerKeyAction.ToggleFavorite
    CustomShortcutSlot.PlayerTriple -> PlayerKeyAction.TripleAction
    CustomShortcutSlot.PlayerScreenshot -> PlayerKeyAction.TakeScreenshot
    CustomShortcutSlot.PlayerLock -> PlayerKeyAction.ToggleScreenLock
    CustomShortcutSlot.PlayerPreviousPart -> PlayerKeyAction.PreviousPart
    CustomShortcutSlot.PlayerNextPart -> PlayerKeyAction.NextPart
    else -> null
}

fun resolvePlayerKeyAction(
    event: KeyEvent,
    isScreenLocked: Boolean = false,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    overrides: CustomShortcutOverrides = CustomShortcutOverrides(),
): PlayerKeyAction? {
    if (event.type != KeyEventType.KeyDown) return null
    if (isInPipMode || isTextInputActive) return null

    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return null
    }

    val pressed = extractCustomKeyBinding(event)

    if (isScreenLocked) {
        return if (pressed == overrides.bindingFor(CustomShortcutSlot.PlayerLock)) {
            PlayerKeyAction.ToggleScreenLock
        } else {
            null
        }
    }

    for (slot in CustomShortcutSlot.entries) {
        val action = slot.toPlayerKeyAction() ?: continue
        if (pressed == overrides.bindingFor(slot)) {
            return action
        }
    }

    val shift = event.isShiftPressed

    if (shift) {
        return when (event.key) {
            Key.DirectionLeft -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_LONG_STEP_MS)
            Key.DirectionRight -> PlayerKeyAction.SeekRelative(KEYBOARD_SEEK_LONG_STEP_MS)
            Key.One, Key.NumPad1 -> PlayerKeyAction.SetSpeed(1.0f)
            Key.Two, Key.NumPad2 -> PlayerKeyAction.SetSpeed(2.0f)
            else -> null
        }
    }

    return when (event.key) {
        Key.K -> if (!overrides.isCustomized(CustomShortcutSlot.PlayerPlayPause)) PlayerKeyAction.PlayPause else null
        Key.Enter, Key.NumPadEnter ->
            if (!overrides.isCustomized(CustomShortcutSlot.PlayerFullscreen)) PlayerKeyAction.ToggleFullscreen else null
        Key.DirectionLeft -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_SHORT_STEP_MS)
        Key.DirectionRight -> PlayerKeyAction.SeekRelative(KEYBOARD_SEEK_SHORT_STEP_MS)
        Key.J -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_LONG_STEP_MS)
        Key.DirectionUp -> PlayerKeyAction.VolumeUp
        Key.DirectionDown -> PlayerKeyAction.VolumeDown
        Key.Zero, Key.NumPad0 -> PlayerKeyAction.SeekPercent(0.0f)
        Key.One, Key.NumPad1 -> PlayerKeyAction.SeekPercent(0.1f)
        Key.Two, Key.NumPad2 -> PlayerKeyAction.SeekPercent(0.2f)
        Key.Three, Key.NumPad3 -> PlayerKeyAction.SeekPercent(0.3f)
        Key.Four, Key.NumPad4 -> PlayerKeyAction.SeekPercent(0.4f)
        Key.Five, Key.NumPad5 -> PlayerKeyAction.SeekPercent(0.5f)
        Key.Six, Key.NumPad6 -> PlayerKeyAction.SeekPercent(0.6f)
        Key.Seven, Key.NumPad7 -> PlayerKeyAction.SeekPercent(0.7f)
        Key.Eight, Key.NumPad8 -> PlayerKeyAction.SeekPercent(0.8f)
        Key.Nine, Key.NumPad9 -> PlayerKeyAction.SeekPercent(0.9f)
        else -> null
    }
}

fun calculateSeekTargetPositionMs(
    currentPositionMs: Long,
    durationMs: Long,
    action: PlayerKeyAction,
): Long? {
    if (durationMs <= 0L) return null
    val current = currentPositionMs.coerceAtLeast(0L)
    return when (action) {
        is PlayerKeyAction.SeekRelative -> {
            (current + action.deltaMs).coerceIn(0L, durationMs)
        }
        is PlayerKeyAction.SeekPercent -> {
            (durationMs * action.fraction).toLong().coerceIn(0L, durationMs)
        }
        else -> null
    }
}

/**
 * 跨平台 `BiliPlayerEngine` 键盘快捷键修饰符（供桌面端播放器与独立播放页复用）。
 */
@Composable
fun Modifier.basicPlayerKeyboardShortcuts(
    engine: BiliPlayerEngine?,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onToggleDanmaku: (() -> Unit)? = null,
): Modifier {
    var volumeBeforeMute by remember { mutableFloatStateOf(1f) }
    val currentEngine by rememberUpdatedState(engine)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentTextInputActive by rememberUpdatedState(isTextInputActive)
    val currentToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentToggleDanmaku by rememberUpdatedState(onToggleDanmaku)
    val currentOverrides by rememberUpdatedState(LocalKeyboardShortcutOverrides.current)

    return this
        .focusable()
        .onKeyEvent { event ->
            val targetEngine = currentEngine ?: return@onKeyEvent false
            val action = resolvePlayerKeyAction(
                event = event,
                isInPipMode = currentInPip,
                isTextInputActive = currentTextInputActive,
                overrides = currentOverrides,
            ) ?: return@onKeyEvent false

            val snapshot = targetEngine.state.value
            when (action) {
                PlayerKeyAction.PlayPause -> {
                    if (snapshot.playing) targetEngine.pause() else targetEngine.play()
                    true
                }
                is PlayerKeyAction.SeekRelative,
                is PlayerKeyAction.SeekPercent -> {
                    val targetPosition = calculateSeekTargetPositionMs(
                        currentPositionMs = snapshot.positionMs,
                        durationMs = snapshot.durationMs,
                        action = action,
                    ) ?: return@onKeyEvent false
                    targetEngine.seekTo(targetPosition)
                    true
                }
                PlayerKeyAction.VolumeUp -> {
                    targetEngine.setMute(false)
                    targetEngine.setVolume((snapshot.volume + 0.05f).coerceIn(0f, 1f))
                    true
                }
                PlayerKeyAction.VolumeDown -> {
                    targetEngine.setVolume((snapshot.volume - 0.05f).coerceIn(0f, 1f))
                    true
                }
                PlayerKeyAction.ToggleMute -> {
                    if (!snapshot.muted && snapshot.volume > 0f) {
                        volumeBeforeMute = snapshot.volume
                        targetEngine.setMute(true)
                    } else {
                        targetEngine.setMute(false)
                        if (snapshot.volume <= 0f) {
                            targetEngine.setVolume(volumeBeforeMute.coerceAtLeast(0.5f))
                        }
                    }
                    true
                }
                PlayerKeyAction.ToggleFullscreen -> {
                    currentToggleFullscreen?.invoke() != null
                }
                PlayerKeyAction.ToggleDanmaku -> {
                    currentToggleDanmaku?.invoke() != null
                }
                is PlayerKeyAction.SetSpeed -> {
                    targetEngine.setSpeed(action.speed)
                    true
                }
                else -> false
            }
        }
}
