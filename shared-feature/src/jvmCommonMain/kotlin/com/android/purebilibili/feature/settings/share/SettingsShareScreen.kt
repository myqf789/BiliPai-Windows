@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.settings.share

import com.android.purebilibili.core.bridge.AnalyticsTelemetryHooks
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.SaveFileRequest
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.ui.AppContentColors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.settings.SettingsPlatformHostBridge
import com.android.purebilibili.feature.settings.currentAppVersionName
import com.android.purebilibili.feature.settings.rememberFeatureString
import com.android.purebilibili.feature.settings.rememberOriginalThemeAwareSettingsIcon
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.settings.settingsIconName
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.feature.settings.ui.settingsScrollContentPadding
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppPreferenceGroup
import com.android.purebilibili.core.ui.components.AppPreferenceSectionTitle
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.rememberAppCheckCircleIcon
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsShareScreen(
    onBack: () -> Unit,
    viewModel: SettingsShareViewModel = viewModel(
        factory = SettingsShareViewModelFactory(LocalPlatformContext.current),
    ),
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val screenTitle = rememberFeatureString("settings_share_title")
    val backLabel = rememberFeatureString("common_back")
    val shareChooserTitle = rememberFeatureString("settings_share_chooser_title")
    val shareOpenFailed = rememberFeatureString("settings_share_open_failed")
    val importConfirmLabel = rememberFeatureString("settings_share_import_confirm")
    val viewSkippedLabel = rememberFeatureString("settings_share_view_skipped")
    val cancelLabel = rememberFeatureString("common_cancel")
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        AnalyticsTelemetryHooks.logScreenView("SettingsShareScreen", null)
        viewModel.loadSavedProfiles()
    }

    fun launchExport() {
        scope.launch {
            val target = PlatformFilePicker.pickSaveTarget(
                SaveFileRequest(
                    suggestedName = buildSettingsShareFileName(
                        appVersion = currentAppVersionName(),
                        epochMs = currentEpochMillis(),
                    ),
                    mimeType = "application/json",
                    allowedExtensions = listOf("json"),
                )
            )
            if (target != null) {
                SettingsPlatformHostBridge.logBackupAction?.invoke("settings_share", "export")
                viewModel.exportToTarget(target)
            }
        }
    }

    fun launchImport() {
        scope.launch {
            val picked = PlatformFilePicker.pickOpenFile(listOf("application/json", "text/plain"))
            if (picked != null) {
                SettingsPlatformHostBridge.logBackupAction?.invoke("settings_share", "import")
                viewModel.loadImportPreview(picked)
            }
        }
    }

    LaunchedEffect(uiState.pendingShareFilePath) {
        val filePath = uiState.pendingShareFilePath ?: return@LaunchedEffect
        val shared = PlatformShareBridge.shareFile(
            context = context,
            filePath = filePath,
            mimeType = "application/json",
            title = shareChooserTitle,
        )
        if (!shared) {
            PlatformToastBridge.show(context, shareOpenFailed)
        }
        viewModel.consumeShareFilePath(filePath)
    }

    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SettingsPageScaffold(
        title = screenTitle,
        onBack = onBack,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = settingsScrollContentPadding(extraBottom = 24.dp),
            ) {
                item {
                    AppPreferenceSectionTitle("当前状态")
                    AppPreferenceGroup {
                        // 状态放 subtitle，避免右侧 value 窄列把长文案拆成「操作」单独一行。
                        AppPreference(
                            icon = if (uiState.isBusy) rememberSettingsVector("ph_dots_three_circle_24", "ms_pending_fill_24") else rememberSettingsVector("ph_clock_afternoon_24", "ms_history_fill_24"),
                            title = if (uiState.isBusy) "正在处理" else "最近状态",
                            subtitle = uiState.statusMessage ?: "尚未执行导入导出操作",
                            onClick = if (uiState.statusMessage != null) ({ viewModel.clearStatus() }) else null,
                            iconTint = if (uiState.isBusy) AppContentColors.warning() else AppContentColors.success(),
                            showChevron = false
                        )
                    }
                }

                item {
                    AppPreferenceSectionTitle("说明")
                    AppPreferenceGroup {
                        AppPreference(
                            icon = rememberSettingsVector("ph_list_checks_24") { rememberOriginalThemeAwareSettingsIcon("ms_task_alt_24", rememberAppCheckCircleIcon()) },
                            title = "包含的设置",
                            subtitle = "外观、播放、手势、弹幕和导航等不含隐私的设置",
                            onClick = null,
                            iconTint = AppContentColors.secondaryText(),
                            showChevron = false
                        )
                        AppPreferenceDivider(startIndent = 66.dp)
                        AppPreference(
                            icon = rememberSettingsVector("ph_lock_24", "ms_lock_fill_24"),
                            title = "不包含的设置",
                            subtitle = "账号、保存路径、云备份账号、隐私和设备专属配置",
                            onClick = null,
                            iconTint = AppContentColors.secondaryText(),
                            showChevron = false
                        )
                    }
                }

                item {
                    AppPreferenceSectionTitle("导出选项")
                    AppPreferenceGroup {
                        AppSwitchPreference(
                            title = "附带设备信息",
                            subtitle = "附带安卓版本、界面风格和屏幕信息，便于排查问题；导入时不会应用",
                            checked = uiState.includeDeviceDebug,
                            onCheckedChange = viewModel::setIncludeDeviceDebug,
                            icon = rememberSettingsVector("ph_flag_24") { rememberOriginalThemeAwareSettingsIcon("ms_report_24", Icons.Outlined.Flag) },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                }

                item {
                    AppPreferenceSectionTitle("操作")
                    if (com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                        MaterialSettingsTransferActions(
                            enabled = !uiState.isBusy,
                            onExport = ::launchExport,
                            onShare = { viewModel.prepareShare() },
                            onImport = ::launchImport,
                            onSave = { profileName = ""; showSaveProfileDialog = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    } else {
                        AppPreferenceGroup {
                            AppPreference(
                                icon = rememberSettingsVector("ph_download_simple_24", "ms_download_fill_24"),
                                title = "导出到文件",
                                subtitle = if (uiState.includeDeviceDebug) {
                                    "保存设置文件，并附带设备排查信息"
                                } else {
                                    "把可分享设置保存为文件"
                                },
                                onClick = ::launchExport,
                                iconTint = AppContentColors.secondaryText()
                            )
                            AppPreferenceDivider(startIndent = 66.dp)
                            AppPreference(
                                icon = rememberSettingsVector("ph_share_network_24", "ms_share_fill_24"),
                                title = "分享导出文件",
                                subtitle = "生成设置文件后打开系统分享面板",
                                onClick = { viewModel.prepareShare() },
                                iconTint = AppContentColors.secondaryText()
                            )
                            AppPreferenceDivider(startIndent = 66.dp)
                            AppPreference(
                                icon = rememberSettingsVector("ph_file_arrow_up_24", "ms_upload_file_fill_24"),
                                title = "从文件导入",
                                subtitle = "先查看会修改哪些内容，确认后再应用",
                                onClick = ::launchImport,
                                iconTint = AppContentColors.secondaryText()
                            )
                        }
                    }
                }

                item {
                    AppPreferenceSectionTitle("本机保存的设置")
                    AppPreferenceGroup {
                        if (com.android.purebilibili.core.theme.LocalAppUiStyle.current != com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                            AppPreference(
                                icon = rememberSettingsVector("ph_archive_24", "ms_download_fill_24"),
                                title = "保存当前配置",
                                subtitle = "自定义名称，保存后可一键恢复",
                                onClick = {
                                    profileName = ""
                                    showSaveProfileDialog = true
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (com.android.purebilibili.core.theme.LocalAppUiStyle.current == com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 && uiState.savedProfiles.isEmpty()) {
                            AppText(
                                "暂无保存的配置，可使用上方按钮保存。",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        uiState.savedProfiles.forEachIndexed { index, profile ->
                            if (index > 0 || com.android.purebilibili.core.theme.LocalAppUiStyle.current != com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3) {
                                AppPreferenceDivider(startIndent = 66.dp)
                            }
                            AppPreference(
                                icon = rememberSettingsVector(
                                    settingsIconName("ph_arrow_u_down_left_24", "ms_restore_24"),
                                ),
                                title = profile.name,
                                subtitle = "点击恢复此配置",
                                onClick = if (!uiState.isBusy) ({ viewModel.restoreSavedProfile(profile) }) else null,
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                    }
                }

                item {
                    AppPreferenceSectionTitle("文件格式")
                    AppPreferenceGroup {
                        AppPreference(
                            icon = rememberSettingsVector("ph_brackets_curly_24", "ms_data_object_fill_24"),
                            title = "设置包（JSON）",
                            subtitle = "通用文本格式，可直接查看，也可在 BiliPai 中导入",
                            value = "格式版本 v$SETTINGS_SHARE_SCHEMA_VERSION",
                            onClick = null,
                            iconTint = AppContentColors.secondaryText(),
                            showChevron = false
                        )
                    }
                }
            }

            if (uiState.isBusy) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AdaptiveLoadingIndicator()
                }
            }
        }
    }

    val pendingImportSession = uiState.pendingImportSession
    if (showSaveProfileDialog) {
        AppAlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            title = { AppText("保存配置") },
            text = {
                AppTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = "配置名称",
                    placeholder = "例如：我的清爽布局",
                    singleLine = true,
                )
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        viewModel.saveCurrentProfile(profileName)
                        showSaveProfileDialog = false
                    },
                ) { AppText("保存") }
            },
            dismissButton = {
                AppDialogAction(onClick = { showSaveProfileDialog = false }) {
                    AppText(cancelLabel)
                }
            },
        )
    }
    if (pendingImportSession != null) {
        var showRawKeys by remember(pendingImportSession) { mutableStateOf(false) }
        AppAlertDialog(
            onDismissRequest = { viewModel.dismissImportPreview() },
            title = {
                AppText(
                    text = "导入设置",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppText(
                        text = buildImportPreviewSummary(pendingImportSession),
                        color = AppContentColors.secondaryText()
                    )
                    if (showRawKeys && pendingImportSession.preview.skippedKeys.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppText(
                            text = pendingImportSession.preview.skippedKeys.joinToString(separator = "\n"),
                            color = AppContentColors.secondaryText()
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(onClick = { viewModel.confirmImport() }) {
                    AppText(importConfirmLabel)
                }
            },
            dismissButton = {
                AppDialogAction(
                    onClick = {
                        if (pendingImportSession.preview.skippedKeys.isNotEmpty() && !showRawKeys) {
                            showRawKeys = true
                        } else {
                            viewModel.dismissImportPreview()
                        }
                    }
                ) {
                    AppText(
                        if (pendingImportSession.preview.skippedKeys.isNotEmpty() && !showRawKeys) {
                            viewSkippedLabel
                        } else {
                            cancelLabel
                        }
                    )
                }
            }
        )
    }
}

private fun buildImportPreviewSummary(session: SettingsShareImportSession): String {
    val sectionSummary = session.preview.importableSections
        .joinToString(separator = " / ") { it.label }
        .ifBlank { "无可导入分类" }
    val skippedCount = session.preview.skippedKeys.size
    val skippedSummary = if (skippedCount > 0) {
        "将跳过 $skippedCount 项本机专属或未知配置"
    } else {
        "没有需要跳过的项目"
    }
    return buildString {
        appendLine("配置名：${session.profile.profileName}")
        appendLine("来源版本：${session.profile.appVersion}")
        appendLine("导出时间：${session.profile.exportedAtIso}")
        appendLine("可导入分类：$sectionSummary")
        append(skippedSummary)
    }.trim()
}
