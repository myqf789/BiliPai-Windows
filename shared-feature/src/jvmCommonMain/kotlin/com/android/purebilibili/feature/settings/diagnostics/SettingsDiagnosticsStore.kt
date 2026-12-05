package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.currentEpochMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

internal expect fun samplePlatformProcessMemorySnapshot(): SettingsProcessMemorySnapshot

internal data class SettingsDiagnosticsCaptureStatus(
    val recording: Boolean = false,
    val message: String = "尚未开始采集",
)

@Serializable
private data class PersistedDiagnosticsReport(
    val id: String,
    val startedWallMs: Long,
    val elapsedMs: Long,
    val foregroundMs: Long,
    val version: String,
    val buildType: String,
    val device: String,
    val stopReason: String,
    val peakHeapKiB: Int,
    val avgHeapKiB: Int,
    val sampleCount: Int,
    val summary: String,
)

internal object SettingsDiagnosticsCaptureStore {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val _status = MutableStateFlow(SettingsDiagnosticsCaptureStatus())
    val status: StateFlow<SettingsDiagnosticsCaptureStatus> = _status.asStateFlow()

    @Volatile
    private var captureStartWallMs: Long = 0L

    @Volatile
    private var markCount: Int = 0

    private val sampledPss = mutableListOf<Int>()

    private fun reportDir(context: PlatformContext): File =
        File(AppPaths.filesDir(context, "performance-history")).apply { mkdirs() }

    fun reportFile(context: PlatformContext): File =
        File(reportDir(context), "latest-report.json")

    suspend fun start(context: PlatformContext) = withContext(Dispatchers.IO) {
        captureStartWallMs = currentEpochMillis()
        markCount = 0
        synchronized(sampledPss) {
            sampledPss.clear()
            sampledPss += samplePlatformProcessMemorySnapshot().pssKiB
        }
        _status.value = SettingsDiagnosticsCaptureStatus(
            recording = true,
            message = "正在采样运行内存与性能指标…",
        )
        SettingsPlatformHostBridge.performanceCaptureRunningFlow = MutableStateFlow(true)
    }

    fun mark() {
        markCount++
        val snap = samplePlatformProcessMemorySnapshot()
        synchronized(sampledPss) { sampledPss += snap.pssKiB }
        _status.value = SettingsDiagnosticsCaptureStatus(
            recording = true,
            message = "已标记 $markCount 次问题时刻（当前 ${snap.pssKiB / 1024} MiB）",
        )
    }

    suspend fun stopAndSave(context: PlatformContext): File = withContext(Dispatchers.IO) {
        val now = currentEpochMillis()
        val elapsed = (now - captureStartWallMs).coerceAtLeast(1_000L)
        val snap = samplePlatformProcessMemorySnapshot()
        val samples = synchronized(sampledPss) {
            sampledPss += snap.pssKiB
            sampledPss.toList()
        }
        val peak = samples.maxOrNull() ?: snap.pssKiB
        val avg = if (samples.isEmpty()) snap.pssKiB else (samples.sum() / samples.size)
        val version = currentAppVersionName()
        val buildType = if (isDebugBuildRuntime()) "debug" else "release"
        val device = platformDiagnosticsDeviceName()
        val id = "$captureStartWallMs-$now"
        val summary = buildString {
            appendLine("平台设备：$device")
            appendLine("采样次数：${samples.size} · 问题标记：$markCount 次")
            appendLine("峰值内存：${peak / 1024} MiB · 平均内存：${avg / 1024} MiB")
            append("RSS：${snap.rssKiB?.let { "${it / 1024} MiB" } ?: "未知"}")
        }
        val record = PersistedDiagnosticsReport(
            id = id,
            startedWallMs = captureStartWallMs.takeIf { it > 0L } ?: now,
            elapsedMs = elapsed,
            foregroundMs = elapsed,
            version = version,
            buildType = buildType,
            device = device,
            stopReason = "user",
            peakHeapKiB = peak,
            avgHeapKiB = avg,
            sampleCount = samples.size,
            summary = summary,
        )
        val encoded = json.encodeToString(PersistedDiagnosticsReport.serializer(), record)
        val latest = reportFile(context)
        writeAtomicFileBytes(latest, encoded.toByteArray(Charsets.UTF_8))
        val historyFile = File(reportDir(context), "history-${record.startedWallMs}.json")
        writeAtomicFileBytes(historyFile, encoded.toByteArray(Charsets.UTF_8))
        pruneHistory(reportDir(context))
        _status.value = SettingsDiagnosticsCaptureStatus(
            recording = false,
            message = "最近报告已保存（${samples.size} 帧/采样）",
        )
        latest
    }

    fun readPreview(context: PlatformContext): SettingsPerformanceReportPreview {
        val raw = reportFile(context).readText(Charsets.UTF_8)
        val record = json.decodeFromString(PersistedDiagnosticsReport.serializer(), raw)
        return SettingsPerformanceReportPreview(
            version = record.version,
            buildType = record.buildType,
            device = record.device,
            startedWallMs = record.startedWallMs,
            elapsedMs = record.elapsedMs,
            stopReason = record.stopReason,
            summary = record.summary,
        )
    }

    fun readHistory(context: PlatformContext): List<SettingsPerformanceHistoryEntry> {
        val dir = reportDir(context)
        return dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith("history-") && it.extension == "json" }
            .sortedByDescending { it.name }
            .take(SETTINGS_PERFORMANCE_HISTORY_LIMIT)
            .mapNotNull { file ->
                runCatching {
                    val record = json.decodeFromString(PersistedDiagnosticsReport.serializer(), file.readText(Charsets.UTF_8))
                    val measurement = SettingsPerformanceHistoryMeasurement(
                        frames = record.sampleCount.toLong().coerceAtLeast(1L),
                        jankyFrames = 0L,
                        longFrames100Ms = 0L,
                        p95Ms = 16,
                        maxUiMs = 16.0,
                        deadlineFrames = record.sampleCount.toLong().coerceAtLeast(1L),
                        missedDeadlines = 0L,
                    )
                    SettingsPerformanceHistoryEntry(
                        id = record.id,
                        startedWallMs = record.startedWallMs,
                        elapsedMs = record.elapsedMs,
                        foregroundMs = record.foregroundMs,
                        version = record.version,
                        stopReason = record.stopReason,
                        conditions = SettingsPerformanceHistoryConditions(
                            device = record.device,
                            sdk = com.android.purebilibili.core.platform.platformSdkInt(),
                            buildType = record.buildType,
                            debug = record.buildType == "debug",
                            uiStyle = "DEFAULT",
                            liquidGlass = false,
                            schema = 1,
                            frameSources = listOf("jvm_diagnostics"),
                            panelRates = listOf(60),
                        ),
                        scopes = mapOf(SETTINGS_PERFORMANCE_SCOPE_ALL to measurement),
                        scopeLabels = mapOf(SETTINGS_PERFORMANCE_SCOPE_ALL to "全程（混合场景）"),
                        preview = SettingsPerformanceReportPreview(
                            version = record.version,
                            buildType = record.buildType,
                            device = record.device,
                            startedWallMs = record.startedWallMs,
                            elapsedMs = record.elapsedMs,
                            stopReason = record.stopReason,
                            summary = record.summary,
                        ),
                    )
                }.getOrNull()
            }
    }

    private fun pruneHistory(dir: File) {
        val files = dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith("history-") && it.extension == "json" }
            .sortedByDescending { it.name }
        if (files.size > SETTINGS_PERFORMANCE_HISTORY_LIMIT) {
            files.drop(SETTINGS_PERFORMANCE_HISTORY_LIMIT).forEach { it.delete() }
        }
    }
}

internal fun platformDiagnosticsDeviceName(): String =
    "${System.getProperty("os.name").orEmpty()} ${System.getProperty("os.arch").orEmpty()}".trim()
        .ifBlank { "BiliPai Host" }
