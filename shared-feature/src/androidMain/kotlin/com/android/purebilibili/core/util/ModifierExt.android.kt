package com.android.purebilibili.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.core.ui.AppActionHaptics
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed

@Composable
actual fun rememberVisibleHapticFeedback(
    scene: AppHapticScene,
    isVisible: Boolean,
): (HapticType) -> Unit {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val visible by rememberUpdatedState(isVisible && LocalVisualWorkAllowed.current)
    val haptic by rememberUpdatedState(rememberHapticFeedback(scene))
    return remember(view, lifecycle) {
        { type ->
            if (visible && view.hasWindowFocus() &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ) {
                haptic(type)
            }
        }
    }
}

@Composable
actual fun rememberHapticFeedback(
    scene: AppHapticScene,
): (HapticType) -> Unit {
    val view = LocalView.current
    val config by rememberUpdatedState(LocalAppThemeConfig.current)
    return remember(view, scene) {
        { type: HapticType ->
            if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(scene)) {
                AppActionHaptics.dispatch {
                    com.android.purebilibili.core.ui.performRichHapticFeedback(
                        view = view,
                        pattern = resolveLegacyHapticPattern(scene, type),
                        texture = config.hapticTexture,
                    )
                }
            } else {
                AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}
