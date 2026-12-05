package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun RenderPlaybackDiagnosticsSectionSlot() {
    PlaybackDiagnosticsSection()
}

@Composable
internal actual fun RenderGamepadControlSettingsBodySlot(
    showMasterSwitch: Boolean,
    modifier: Modifier,
) {
    GamepadControlSettingsBody(
        showMasterSwitch = showMasterSwitch,
        modifier = modifier,
    )
}
