package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.bridge.AnalyticsTelemetryHooks
import com.android.purebilibili.feature.settings.SettingsPlatformHostBridge
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppPreference as SettingClickableItem
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSingleChoicePreference
import com.android.purebilibili.core.ui.components.AppSwitchPreference as SettingSwitchItem
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.feature.message.notification.MessageNotificationMode
import com.android.purebilibili.feature.message.notification.MessageNotificationSettings
import com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import kotlinx.coroutines.launch

@Composable
fun MessageNotificationSettingsScreen(
    onBack: () -> Unit,
    onCustomPushClick: () -> Unit = {},
) {
    SettingsPlatformHostBridge.notificationSettingsScreenContent?.let { hostContent ->
        SettingsPageScaffold(
            title = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
            onBack = onBack,
            backContentDescription = rememberFeatureString("common_back"),
            bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            scrollHost = SettingsPageScrollHost.External,
        ) {
            hostContent(onCustomPushClick)
        }
        return
    }
    SettingsPlatformHostBridge.notificationSettingsSection?.let { hostSection ->
        SettingsPageScaffold(
            title = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
            onBack = onBack,
            backContentDescription = rememberFeatureString("common_back"),
            bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            scrollHost = SettingsPageScrollHost.External,
        ) {
            hostSection()
        }
        return
    }

    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val settings by remember(context) { MessageNotificationSettingsStore.getSettings(context) }
        .collectAsStateWithLifecycle(initialValue = MessageNotificationSettings())
    val customPushCopy = remember { settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH) }
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(Unit) {
        AnalyticsTelemetryHooks.logScreenView("MessageNotificationSettingsScreen", null)
    }

    SettingsPageScaffold(
        title = settingsDestinationCopy(SettingsSearchTarget.MESSAGE_NOTIFICATION).title,
        onBack = onBack,
        backContentDescription = rememberFeatureString("common_back"),
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(bottom = bottomContentPadding + 24.dp),
        ) {
            Spacer(modifier = Modifier.height(LocalSettingsTopContentPadding.current))

            AppPreferenceGroup {
                SettingSwitchItem(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.MESSAGE_NOTIFICATION),
                    title = rememberFeatureString("notify_item_master"),
                    subtitle = if (settings.enabled) {
                        rememberFeatureString("notify_enabled")
                    } else {
                        rememberFeatureString("notify_master_subtitle_off")
                    },
                    checked = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            MessageNotificationSettingsStore.setEnabled(context, enabled)
                            SettingsPlatformHostBridge.logSettingChange?.invoke("message_notification_enabled", enabled.toString())
                        }
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppSingleChoicePreference(
                    title = rememberFeatureString("notify_item_mode"),
                    subtitle = if (!settings.enabled) {
                        rememberFeatureString("notify_enable_master_first")
                    } else {
                        rememberFeatureString("notify_mode_subtitle")
                    },
                    options = listOf(
                        AppChoiceOption(
                            value = MessageNotificationMode.POWER_SAVING,
                            label = rememberFeatureString("notify_mode_saving"),
                            description = rememberFeatureString("notify_mode_saving_desc"),
                        ),
                        AppChoiceOption(
                            value = MessageNotificationMode.MORE_TIMELY,
                            label = rememberFeatureString("notify_mode_timely"),
                            description = rememberFeatureString("notify_mode_timely_desc"),
                        ),
                    ),
                    selectedValue = settings.mode,
                    enabled = settings.enabled,
                    onValueChange = { mode ->
                        scope.launch {
                            MessageNotificationSettingsStore.setMode(context, mode)
                            SettingsPlatformHostBridge.logSettingChange?.invoke("message_notification_mode", mode.name)
                        }
                    },
                )
            }

            AppPreferenceSectionTitle(rememberFeatureString("notify_section_scope"))
            AppPreferenceGroup {
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_private_messages"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_private_messages"),
                    checked = settings.notifyPrivateMessages,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setPrivateMessagesEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_replies"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_replies"),
                    checked = settings.notifyReplies,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setRepliesEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_at_me"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_at_me"),
                    checked = settings.notifyAtMe,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setAtMeEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_likes"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_likes"),
                    checked = settings.notifyLikes,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setLikesEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_system"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_system"),
                    checked = settings.notifySystemNotices,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setSystemNoticesEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_dynamic"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_dynamic"),
                    checked = settings.notifyDynamicUpdates,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setDynamicUpdatesEnabled(context, enabled) }
                    },
                )
                AppPreferenceDivider()
                SettingSwitchItem(
                    title = rememberFeatureString("notify_item_live"),
                    subtitle = if (!settings.enabled) rememberFeatureString("notify_enable_master_first") else rememberFeatureString("notify_live"),
                    checked = settings.notifyLiveAlerts,
                    enabled = settings.enabled,
                    onCheckedChange = { enabled ->
                        scope.launch { MessageNotificationSettingsStore.setLiveAlertsEnabled(context, enabled) }
                    },
                )
            }

            AppPreferenceSectionTitle("推送与系统")
            AppPreferenceGroup {
                SettingClickableItem(
                    title = customPushCopy.title,
                    subtitle = customPushCopy.summary,
                    onClick = onCustomPushClick,
                )
                AppPreferenceDivider()
                SettingClickableItem(
                    title = rememberFeatureString("notify_section_send"),
                    subtitle = rememberFeatureString("notify_permission_subtitle"),
                    onClick = {
                        if (!openSystemNotificationSettings(context)) {
                            PlatformToastBridge.show(context, featureString("notify_open_settings_failed", context = context))
                        }
                    },
                )
            }
        }
    }
}
