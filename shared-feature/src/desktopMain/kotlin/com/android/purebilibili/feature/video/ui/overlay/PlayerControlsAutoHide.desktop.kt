package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

@Composable
internal actual fun rememberPlayerControlsAutoHide(defaultMillis: Long): PlayerControlsAutoHidePolicy {
    val focused = remember { mutableStateOf(false) }
    val focusModifier = remember { Modifier.onFocusChanged { focused.value = it.hasFocus }.focusGroup() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle by lifecycleOwner.lifecycle.currentStateAsState()
    val window = LocalWindowInfo.current
    val blocked = focused.value || !window.isWindowFocused || !lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val selected = resolvePlayerControlsTimeoutMillis(LocalPlayerControlsTimeoutSeconds.current, defaultMillis)
    val accessibility = LocalAccessibilityManager.current
    val recommended = remember(selected, accessibility, lifecycle, window.isWindowFocused) {
        selected?.let {
            accessibility?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = it,
                containsIcons = true,
                containsText = true,
                containsControls = true,
            )?.coerceAtLeast(it) ?: it
        }
    }
    return PlayerControlsAutoHidePolicy(
        timeoutMillis = if (blocked) null else recommended,
        focusModifier = focusModifier,
        canHide = {
            !focused.value && window.isWindowFocused &&
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        },
    )
}
