package com.android.purebilibili.feature.video.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import com.android.purebilibili.core.ui.adaptive.CustomKeyBinding
import com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides
import com.android.purebilibili.core.ui.adaptive.normalizeShortcutModifiers

actual fun extractCustomKeyBinding(event: KeyEvent): CustomKeyBinding {
    val nativeEvent = event.nativeKeyEvent
    return CustomKeyBinding(
        keyCode = nativeEvent.keyCode,
        modifiers = normalizeShortcutModifiers(nativeEvent.metaState),
    )
}

/**
 * 为 Android Media3 独立播放页面提供统一的硬件键盘快捷键支持。
 */
@Composable
fun Modifier.basicPlayerKeyboardShortcuts(
    player: Player?,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onToggleDanmaku: (() -> Unit)? = null,
): Modifier {
    val context = LocalContext.current
    var volumeBeforeMute by remember { mutableFloatStateOf(1f) }
    val currentPlayer by rememberUpdatedState(player)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentTextInputActive by rememberUpdatedState(isTextInputActive)
    val currentToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentToggleDanmaku by rememberUpdatedState(onToggleDanmaku)
    val currentOverrides by rememberUpdatedState(LocalKeyboardShortcutOverrides.current)

    return this
        .focusable()
        .onKeyEvent { event ->
            val targetPlayer = currentPlayer ?: return@onKeyEvent false
            val action = resolvePlayerKeyAction(
                event = event,
                isInPipMode = currentInPip,
                isTextInputActive = currentTextInputActive,
                overrides = currentOverrides,
            ) ?: return@onKeyEvent false

            when (action) {
                PlayerKeyAction.PlayPause -> {
                    if (targetPlayer.isPlaying) targetPlayer.pause() else targetPlayer.play()
                    true
                }
                is PlayerKeyAction.SeekRelative,
                is PlayerKeyAction.SeekPercent -> {
                    val targetPosition = calculateSeekTargetPositionMs(
                        currentPositionMs = targetPlayer.currentPosition,
                        durationMs = targetPlayer.duration,
                        action = action,
                    ) ?: return@onKeyEvent false
                    targetPlayer.seekTo(targetPosition)
                    true
                }
                PlayerKeyAction.VolumeUp -> {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI,
                    )
                    true
                }
                PlayerKeyAction.VolumeDown -> {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI,
                    )
                    true
                }
                PlayerKeyAction.ToggleMute -> {
                    if (targetPlayer.volume > 0f) {
                        volumeBeforeMute = targetPlayer.volume
                        targetPlayer.volume = 0f
                    } else {
                        targetPlayer.volume = volumeBeforeMute.coerceAtLeast(0.5f)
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
                    targetPlayer.setPlaybackSpeed(action.speed)
                    true
                }
                else -> false
            }
        }
}
