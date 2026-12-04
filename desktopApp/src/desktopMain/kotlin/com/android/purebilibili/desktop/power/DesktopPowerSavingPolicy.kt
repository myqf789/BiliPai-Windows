package com.android.purebilibili.desktop.power

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.android.purebilibili.core.bridge.AppLifecycleHooks
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.desktop.DesktopCoilConfig
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DesktopPowerSavingState(
    val powerSavingSolidMode: Boolean = false,
    val isForegroundActive: Boolean = true,
    val isVideoPlaying: Boolean = false,
    val isListScrolling: Boolean = false,
    val minimizeToTrayOnClose: Boolean = false,
) {
    val chromeBackdropRecordingAllowed: Boolean
        get() = DesktopPowerSavingPolicy.shouldAllowChromeBackdropRecording(this)

    val idleAnimationsPaused: Boolean
        get() = DesktopPowerSavingPolicy.shouldPauseIdleAnimations(this)

    val targetComposeFpsLabel: String
        get() = when {
            !isForegroundActive -> "0 FPS (Tray/Background)"
            isVideoPlaying -> "0 FPS Compose (libmpv HWND)"
            else -> "0 FPS Idle"
        }
}

object DesktopPowerSavingPolicy {
    fun shouldAllowChromeBackdropRecording(state: DesktopPowerSavingState): Boolean {
        return state.isForegroundActive &&
            !state.powerSavingSolidMode &&
            !state.isVideoPlaying &&
            !state.isListScrolling
    }

    fun shouldPauseIdleAnimations(state: DesktopPowerSavingState): Boolean {
        return !state.isForegroundActive || state.powerSavingSolidMode
    }

    fun resolvePowerSavingThemeConfig(
        base: AppThemeConfig,
        state: DesktopPowerSavingState,
    ): AppThemeConfig {
        if (state.powerSavingSolidMode || !state.isForegroundActive) {
            return base.copy(
                headerBlurEnabled = false,
                bottomBarBlurEnabled = false,
                progressiveTopBlurEnabled = false,
                progressiveTopFadeEnabled = false,
                uiEntranceAnimationEnabled = false,
                globalDragFeedbackEnabled = false,
                runtimeVisualGuardEnabled = false,
                liquidGlassEnabled = false,
                playerGlassEnabled = false,
                popupGlassEnabled = false,
                nowPlayingGlassEnabled = false,
            )
        }
        if (state.isVideoPlaying || state.isListScrolling) {
            return base.copy(
                headerBlurEnabled = false,
                bottomBarBlurEnabled = false,
                progressiveTopBlurEnabled = false,
            )
        }
        return base
    }
}

class DesktopPowerController(
    initialState: DesktopPowerSavingState = DesktopPowerSavingState(),
    private val trimMemoryCache: () -> Unit = { DesktopCoilConfig.trimMemoryCacheOnMinimize() },
) {
    private val mutableState = MutableStateFlow(initialState)
    val state: StateFlow<DesktopPowerSavingState> = mutableState.asStateFlow()

    val isInBackgroundFlow = MutableStateFlow(!initialState.isForegroundActive)

    @Volatile
    private var wasListenModeBeforeMinimize: Boolean = false

    init {
        AppLifecycleHooks.isInBackgroundFlow = isInBackgroundFlow
    }

    fun togglePowerSavingSolidMode(): Boolean {
        var nextValue = false
        mutableState.update { current ->
            nextValue = !current.powerSavingSolidMode
            current.copy(powerSavingSolidMode = nextValue)
        }
        return nextValue
    }

    fun setPowerSavingSolidMode(enabled: Boolean) {
        mutableState.update { it.copy(powerSavingSolidMode = enabled) }
    }

    fun setVideoPlaying(playing: Boolean) {
        mutableState.update {
            if (it.isVideoPlaying == playing) it else it.copy(isVideoPlaying = playing)
        }
    }

    fun setListScrolling(scrolling: Boolean) {
        mutableState.update {
            if (it.isListScrolling == scrolling) it else it.copy(isListScrolling = scrolling)
        }
    }

    fun onMinimizeToTray(playerController: DesktopPlayerSessionController) {
        wasListenModeBeforeMinimize = playerController.uiState.value.listenMode
        if (!wasListenModeBeforeMinimize) {
            // Immediately execute vid=no + vo=null to free VRAM and video decode track.
            playerController.setListenMode(true)
        } else {
            playerController.engine.setVideoEnabled(false)
        }
        trimMemoryCache()
        isInBackgroundFlow.value = true
        mutableState.update {
            it.copy(
                isForegroundActive = false,
                isListScrolling = false,
            )
        }
    }

    fun onRestoreFromTray(playerController: DesktopPlayerSessionController) {
        isInBackgroundFlow.value = false
        mutableState.update { it.copy(isForegroundActive = true) }
        if (!wasListenModeBeforeMinimize) {
            playerController.setListenMode(false)
        }
    }
}

@Composable
fun ProvideDesktopPowerSavingLocals(
    powerState: DesktopPowerSavingState,
    baseThemeConfig: AppThemeConfig = AppThemeConfig(),
    content: @Composable () -> Unit,
) {
    val effectiveThemeConfig = remember(baseThemeConfig, powerState) {
        DesktopPowerSavingPolicy.resolvePowerSavingThemeConfig(baseThemeConfig, powerState)
    }
    val backdropRecordingAllowed = powerState.chromeBackdropRecordingAllowed
    val pauseAnimations = powerState.idleAnimationsPaused

    CompositionLocalProvider(
        LocalChromeBackdropRecordingAllowed provides backdropRecordingAllowed,
        LocalSystemReduceMotion provides pauseAnimations,
        LocalComponentMotionEnabled provides !pauseAnimations,
    ) {
        ProvideAppThemeConfig(
            config = effectiveThemeConfig,
            content = content,
        )
    }
}
