package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

internal val LocalPlayerControlsTimeoutSeconds = compositionLocalOf { 0 }

internal fun resolvePlayerControlsTimeoutMillis(selection: Int, defaultMillis: Long): Long? = when (selection) {
    -1 -> null
    8, 15, 30 -> selection * 1_000L
    else -> defaultMillis
}

internal data class PlayerControlsAutoHidePolicy(
    val timeoutMillis: Long?,
    val focusModifier: Modifier,
    val canHide: () -> Boolean,
)

/** 所有材质共用超时策略；焦点、读屏和窗口失活期间取消计时。 */
@Composable
internal expect fun rememberPlayerControlsAutoHide(defaultMillis: Long): PlayerControlsAutoHidePolicy
