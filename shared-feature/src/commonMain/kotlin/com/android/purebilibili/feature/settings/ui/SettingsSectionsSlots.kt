package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal expect fun RenderPlaybackDiagnosticsSectionSlot()

@Composable
internal expect fun RenderGamepadControlSettingsBodySlot(
    showMasterSwitch: Boolean = true,
    modifier: Modifier = Modifier,
)
