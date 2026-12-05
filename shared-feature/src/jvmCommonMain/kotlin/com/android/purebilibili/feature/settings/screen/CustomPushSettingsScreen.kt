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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64

@Serializable
private data class DesktopCustomPushProfile(
    val relayUrl: String = "",
    val secretKeyBase64: String = "",
    val pollingFallbackEnabled: Boolean = true,
)

private val desktopPushJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

private fun generatePushKeyBase64(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return Base64.getEncoder().encodeToString(bytes)
}

@Composable
fun CustomPushSettingsScreen(onBack: () -> Unit) {
    val destinationCopy = remember { settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH) }
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPlatformHostBridge.customPushSettingsScreenContent?.let { hostScreen ->
        SettingsPageScaffold(
            title = destinationCopy.title,
            onBack = onBack,
            backContentDescription = rememberFeatureString("common_back"),
            bottomContentPadding = bottomContentPadding,
            scrollHost = SettingsPageScrollHost.External,
        ) {
            hostScreen()
        }
        return
    }
    SettingsPlatformHostBridge.customPushSettingsSection?.let { hostSection ->
        SettingsPageScaffold(
            title = destinationCopy.title,
            onBack = onBack,
            backContentDescription = rememberFeatureString("common_back"),
            bottomContentPadding = bottomContentPadding,
            scrollHost = SettingsPageScrollHost.External,
        ) {
            hostSection()
        }
        return
    }

    val context = LocalPlatformContext.current
    val store = remember(context) { KeyValueStoreFactory.open(context, "desktop_custom_push") }
    var profile by remember {
        mutableStateOf(
            runCatching {
                store.getString("profile_json")?.let {
                    desktopPushJson.decodeFromString<DesktopCustomPushProfile>(it)
                }
            }.getOrNull() ?: DesktopCustomPushProfile(secretKeyBase64 = generatePushKeyBase64())
        )
    }
    LaunchedEffect(profile) {
        store.edit { putString("profile_json", desktopPushJson.encodeToString(profile)) }
    }

    var showRelayDialog by remember { mutableStateOf(false) }
    var draftRelayUrl by remember { mutableStateOf("") }
    var showQrExportSheet by remember { mutableStateOf(false) }
    var showQrImportSheet by remember { mutableStateOf(false) }

    SettingsPageScaffold(
        title = destinationCopy.title,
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

            AppPreferenceSectionTitle("桌面端消息通道")
            AppPreferenceGroup {
                AppSwitchPreference(
                    title = "本地后台轮询接收",
                    subtitle = "桌面端无需 Google FCM，直接通过内置消息轮询和系统通知中心投递",
                    checked = profile.pollingFallbackEnabled,
                    onCheckedChange = { enabled ->
                        profile = profile.copy(pollingFallbackEnabled = enabled)
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
                AppPreferenceDivider()
                AppPreference(
                    title = "中转网关地址",
                    subtitle = profile.relayUrl.ifBlank { "未配置（可与手机端共用自建中转服务）" },
                    onClick = {
                        draftRelayUrl = profile.relayUrl
                        showRelayDialog = true
                    },
                )
                AppPreferenceDivider()
                AppPreference(
                    title = "轮换 AES-256-GCM 共享密钥",
                    subtitle = "当前密钥指纹：${profile.secretKeyBase64.take(8)}…${profile.secretKeyBase64.takeLast(6)}",
                    onClick = {
                        profile = profile.copy(secretKeyBase64 = generatePushKeyBase64())
                        PlatformToastBridge.show(context, "已生成新共享密钥")
                    },
                )
            }

            AppPreferenceSectionTitle("多端配置同步")
            AppPreferenceGroup {
                AppPreference(
                    title = "导出配置二维码 / JSON",
                    subtitle = "同步共享密钥与中转网关地址到其他设备或服务端",
                    onClick = { showQrExportSheet = true },
                )
                AppPreferenceDivider()
                AppPreference(
                    title = "从图片导入配置二维码",
                    subtitle = "导入服务端或手机端导出的推送配置",
                    onClick = { showQrImportSheet = true },
                )
            }
        }
    }

    if (showRelayDialog) {
        AppAlertDialog(
            onDismissRequest = { showRelayDialog = false },
            title = { AppText("中转网关地址") },
            text = {
                AppTextField(
                    value = draftRelayUrl,
                    onValueChange = { draftRelayUrl = it },
                    label = "https://your-relay.example.com",
                    singleLine = true,
                )
            },
            confirmButton = {
                AppDialogAction(onClick = {
                    val trimmed = draftRelayUrl.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("https://")) {
                        PlatformToastBridge.show(context, "中转网关必须使用 https:// 地址")
                        return@AppDialogAction
                    }
                    profile = profile.copy(relayUrl = trimmed)
                    showRelayDialog = false
                }) {
                    AppText("保存")
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showRelayDialog = false }) { AppText("取消") }
            },
        )
    }

    if (showQrExportSheet) {
        val jsonPayload = remember(profile) { desktopPushJson.encodeToString(profile) }
        CustomPushQrExportSheet(
            qrPayload = jsonPayload,
            onCopyJson = {
                copyTextToPlatformClipboard(context, "BiliPai 推送配置 JSON", jsonPayload)
                PlatformToastBridge.show(context, "已复制配置 JSON")
            },
            onDismiss = { showQrExportSheet = false },
        )
    }

    if (showQrImportSheet) {
        CustomPushQrImportSheet(
            onDismiss = { showQrImportSheet = false },
            onScannedPayload = { raw ->
                runCatching {
                    val decoded = desktopPushJson.decodeFromString<DesktopCustomPushProfile>(raw)
                    profile = decoded
                    showQrImportSheet = false
                    PlatformToastBridge.show(context, "已导入推送配置")
                    null
                }.getOrElse { "无法识别的配置二维码" }
            },
        )
    }
}
