package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 复用偏好组件和自适应弹窗，玻璃、MD3、Miuix 使用相同功能与各自的容器样式。 */
@Composable
internal actual fun PerformanceCaptureSection(onOpenMemory: () -> Unit, onOpenHistory: () -> Unit) {
    SettingsPlatformHostBridge.performanceCaptureCardSection?.let { hostSection ->
        hostSection(onOpenMemory, onOpenHistory)
        return
    }
    val context = LocalPlatformContext.current
    val status by SettingsDiagnosticsCaptureStore.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showConsent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasReport by remember { mutableStateOf<Boolean?>(null) }
    var preview by remember { mutableStateOf<SettingsPerformanceReportPreview?>(null) }
    LaunchedEffect(status.recording, busy) {
        hasReport = withContext(Dispatchers.IO) { SettingsDiagnosticsCaptureStore.reportFile(context).exists() }
    }
    val changeCapture: (Boolean) -> Unit = { enabled ->
        if (!busy) {
            busy = true
            error = null
            scope.launch {
                try {
                    if (enabled) SettingsDiagnosticsCaptureStore.start(context)
                    else SettingsDiagnosticsCaptureStore.stopAndSave(context)
                    showConsent = false
                } catch (failure: java.io.IOException) {
                    error = "保存报告失败：${failure.localizedMessage}"
                    showConsent = false
                } finally {
                    busy = false
                }
            }
        }
    }

    SettingsCardGroup {
        AppPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PROCESS_MEMORY),
            title = rememberFeatureString("process_memory_title"),
            subtitle = rememberFeatureString("process_memory_summary"),
            onClick = onOpenMemory,
        )
        AppPreferenceDivider()
        SettingsItemAnchor(SETTINGS_PERFORMANCE_CAPTURE_SETTING_ID) {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_CAPTURE),
                title = SETTINGS_PERFORMANCE_CAPTURE_TITLE,
                subtitle = if (busy) "正在处理报告…" else status.message,
                checked = status.recording,
                enabled = !busy,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        error = null
                        showConsent = true
                    } else {
                        changeCapture(false)
                    }
                },
            )
        }
        if (status.recording) {
            AppPreferenceDivider()
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_MARK),
                title = "标记刚才的问题",
                subtitle = "记录当前时间，并关联前 30 秒的采样结果",
                onClick = if (busy) null else { { SettingsDiagnosticsCaptureStore.mark() } },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(SETTINGS_PERFORMANCE_PREVIEW_SETTING_ID) {
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_PREVIEW),
                title = SETTINGS_PERFORMANCE_PREVIEW_TITLE,
                subtitle = when {
                    status.recording -> "先关闭采集开关，再查看已保存报告"
                    hasReport == null -> "正在读取报告状态…"
                    hasReport == true -> "查看采集环境、卡顿页面、问题时段与标记回看，可复制摘要"
                    else -> "完成一次采集后可查看摘要"
                },
                onClick = if (busy || status.recording || hasReport != true) null else {
                    {
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                preview = withContext(Dispatchers.IO) {
                                    SettingsDiagnosticsCaptureStore.readPreview(context)
                                }
                            } catch (failure: Exception) {
                                error = "读取报告失败：${failure.message ?: "未知错误"}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor(SETTINGS_PERFORMANCE_HISTORY_SETTING_ID) {
            AppPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_HISTORY),
                title = SETTINGS_PERFORMANCE_HISTORY_TITLE,
                subtitle = if (status.recording) "结束采集后查看历史排行、趋势与对比" else "保留最近 $SETTINGS_PERFORMANCE_HISTORY_LIMIT 次采集，按场景查看排行、坐标图与基准对比",
                onClick = if (busy || status.recording) null else onOpenHistory,
            )
        }
        AppPreferenceDivider()
        AppPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_REPORT),
            title = "分享性能报告",
            subtitle = if (status.recording) "先关闭采集开关，再分享报告"
            else if (hasReport == null) "正在读取报告状态…"
            else if (hasReport == true) "报告包含卡顿页面排序、问题时段与人工标记回看摘要" else "开始采集后生成本地报告",
            onClick = if (busy || status.recording || hasReport != true) null else {
                {
                    busy = true
                    scope.launch {
                        try {
                            val file = SettingsDiagnosticsCaptureStore.reportFile(context)
                            val ok = PlatformShareBridge.shareFile(
                                context = context,
                                filePath = file.absolutePath,
                                mimeType = "application/json",
                                title = "分享性能报告",
                            )
                            if (!ok) {
                                PlatformToastBridge.show(context, "没有可接收报告的应用")
                            }
                        } catch (failure: Exception) {
                            error = "读取报告失败：${failure.message ?: "未知错误"}"
                        } finally {
                            busy = false
                        }
                    }
                }
            },
        )
    }

    preview?.let { snapshot -> PerformanceReportPreviewDialog(snapshot, onDismiss = { preview = null }) }
    if (showConsent) {
        AppAlertDialog(
            onDismissRequest = { if (!busy) showConsent = false },
            title = { AppText("开启性能采集？") },
            text = {
                PerformanceCaptureConsentContent(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                )
            },
            confirmButton = {
                AppDialogAction(onClick = { changeCapture(true) }) { AppText(if (busy) "正在准备…" else "开启采集") }
            },
            dismissButton = { AppDialogAction(onClick = { if (!busy) showConsent = false }) { AppText("取消") } },
        )
    }
    if (error != null) {
        AppAlertDialog(
            onDismissRequest = { error = null },
            title = { AppText("性能报告") },
            text = { AppText(error.orEmpty()) },
            confirmButton = { AppDialogAction(onClick = { error = null }) { AppText("知道了") } },
        )
    }
}
