@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.bridge.AnalyticsTelemetryHooks
import com.android.purebilibili.core.bridge.GamepadInputHooks
import com.android.purebilibili.core.platform.LocalPlatformContext
import kotlinx.coroutines.launch
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.resolveBottomSafeAreaPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold

/**
 * 设置独立模块：手柄控制。
 * Android 端由宿主注入完整的按键映射与光标引擎面板；桌面端直接接入游戏手柄状态与导航键位说明。
 */
@Composable
fun GamepadControlSettingsScreen(
    onBack: () -> Unit,
) {
    val contentBottomPadding = resolveBottomSafeAreaPadding(
        navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        extraBottomPadding = 32.dp,
    )

    EntranceGroup {
        SettingsPageScaffold(
            title = settingsDestinationCopy(SettingsSearchTarget.GAMEPAD_CONTROL).title,
            onBack = onBack,
            backContentDescription = rememberFeatureString("common_back"),
            bottomContentPadding = contentBottomPadding,
            lazyListContent = {
                item {
                    Box(
                        modifier = Modifier
                            .entrance()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        GamepadControlSettingsBody(
                            showMasterSwitch = true,
                        )
                    }
                }
            },
        )
    }
}

/**
 * 供「设置 → 手柄控制」与「插件中心 → 手柄控制」共用的配置主体，确保两端设置实时一致。
 */
@Composable
fun GamepadControlSettingsBody(
    showMasterSwitch: Boolean,
    modifier: Modifier = Modifier,
) {
    SettingsPlatformHostBridge.gamepadSettingsBody?.let { hostBody ->
        hostBody(showMasterSwitch, modifier)
        return
    }
    SettingsPlatformHostBridge.gamepadSettingsContent?.let { hostContent ->
        Box(modifier = modifier) { hostContent() }
        return
    }

    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val bridgeConnected by SettingsPlatformHostBridge.gamepadConnectedFlow.collectAsStateWithLifecycle()
    val connected = bridgeConnected || GamepadInputHooks.hasConnectedGamepad(context)
    val pluginEnabled = remember(plugins) {
        plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.GAMEPAD_CONTROL }?.enabled ?: false
    }

    LaunchedEffect(Unit) {
        AnalyticsTelemetryHooks.logScreenView("GamepadControlSettingsScreen", null)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showMasterSwitch) {
            AppPreferenceGroup {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.GAMEPAD_CONTROL),
                    title = "启用手柄控制",
                    subtitle = if (connected) "已检测到手柄连接，可用摇杆与按键控制浏览和播放" else "支持 Xbox / PlayStation / Switch 及通用 XInput/HID 手柄",
                    checked = pluginEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            PluginManager.setEnabled(BuiltinPluginIds.GAMEPAD_CONTROL, enabled)
                            SettingsPlatformHostBridge.logSettingChange?.invoke("gamepad_control_enabled", enabled.toString())
                        }
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
            }
        }

        AppPreferenceSectionTitle("桌面端控制器支持")
        AppPreferenceGroup {
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.GAMEPAD_CONTROL),
                title = "连接状态",
                subtitle = if (connected) "已连接兼容控制器" else "未检测到活跃控制器（接入控制器后操作任意按键即可激活）",
                value = if (connected) "已连接" else "待机",
                onClick = null,
            )
            AppPreferenceDivider()
            AppPreference(
                title = "标准控制映射",
                subtitle = "十字键 / 左摇杆导航、A/× 确认、B/○ 返回、LB/RB 切换标签、LT/RT 快进快退",
                onClick = null,
            )
        }

        AppText(
            text = "提示：桌面端同样支持在「帮助与工具 → 键盘快捷键」自定义播放器与全局按键。",
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
