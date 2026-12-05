package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.input.gamepad.GamepadControlEngine
import com.android.purebilibili.core.util.AnalyticsHelper
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Registers Android-specific `:app` settings bodies (gamepad engine, Android push/notifications)
 * onto [SettingsPlatformHostBridge] so shared `:shared-feature` screens delegate cleanly.
 */
object AndroidSettingsPlatformHostRegistrar {
    fun register() {
        SettingsPlatformHostBridge.gamepadSettingsBody = { showMasterSwitch, modifier ->
            AndroidGamepadControlSettingsBody(
                showMasterSwitch = showMasterSwitch,
                modifier = modifier,
            )
        }
        SettingsPlatformHostBridge.notificationSettingsScreenContent = { onCustomPushClick ->
            AndroidMessageNotificationSettingsContent(
                onCustomPushClick = onCustomPushClick,
            )
        }
        SettingsPlatformHostBridge.customPushSettingsScreenContent = {
            AndroidCustomPushSettingsContent()
        }
        SettingsPlatformHostBridge.gamepadConnectedFlow = GamepadControlEngine.uiState.let { state ->
            MutableStateFlow(state.value.hasConnectedController)
        }
        SettingsPlatformHostBridge.logSettingChange = { settingName, value ->
            AnalyticsHelper.logSettingChange(settingName, value)
        }
        SettingsPlatformHostBridge.logFeatureAction = { feature, action ->
            AnalyticsHelper.logFeatureAction(feature = feature, action = action)
        }
        SettingsPlatformHostBridge.logRecipeApplied = { category, recipeId ->
            AnalyticsHelper.logFeatureAction(feature = category, action = "recipe:$recipeId")
        }
        SettingsPlatformHostBridge.logBackupAction = { backupType, action ->
            AnalyticsHelper.logFeatureAction(feature = "backup_$backupType", action = action)
        }
    }
}
