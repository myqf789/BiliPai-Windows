package com.android.purebilibili.feature.settings

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

internal const val SETTINGS_PERFORMANCE_CAPTURE_SETTING_ID = "diagnostics.performance_capture"
internal const val SETTINGS_PERFORMANCE_CAPTURE_TITLE = "性能专项测试"
internal const val SETTINGS_PERFORMANCE_CAPTURE_SECTION = "performance_diagnostics"
internal const val SETTINGS_PERFORMANCE_CAPTURE_SECTION_TITLE = "性能排查"
internal const val SETTINGS_PERFORMANCE_PREVIEW_SETTING_ID = "diagnostics.performance_preview"
internal const val SETTINGS_PERFORMANCE_PREVIEW_TITLE = "查看性能摘要"
internal const val SETTINGS_PERFORMANCE_HISTORY_SETTING_ID = "diagnostics.performance_history"
internal const val SETTINGS_PERFORMANCE_HISTORY_TITLE = "性能历史与对比"
internal const val SETTINGS_PERFORMANCE_HISTORY_LIMIT = 30
internal const val SETTINGS_PERFORMANCE_SCOPE_ALL = "all"

internal enum class SettingsPerformanceHistoryMetric(val label: String, val unit: String) {
    P95("UI P95", "ms"),
    MAX("最长 UI 帧", "ms"),
    LONG_RATE("每千帧长帧", "帧/千帧"),
    JANK_RATE("UI 卡顿率", "%"),
    DEADLINE_RATE("HWUI 超期率", "%"),
}

internal data class SettingsPerformanceHistoryMeasurement(
    val frames: Long,
    val jankyFrames: Long,
    val longFrames100Ms: Long?,
    val p95Ms: Int?,
    val maxUiMs: Double?,
    val deadlineFrames: Long,
    val missedDeadlines: Long,
) {
    fun value(metric: SettingsPerformanceHistoryMetric): Double? = when (metric) {
        SettingsPerformanceHistoryMetric.P95 -> p95Ms?.takeUnless { it == 501 }?.toDouble()
        SettingsPerformanceHistoryMetric.MAX -> maxUiMs
        SettingsPerformanceHistoryMetric.LONG_RATE -> ratio(longFrames100Ms, frames, 1000.0)
        SettingsPerformanceHistoryMetric.JANK_RATE -> ratio(jankyFrames, frames, 100.0)
        SettingsPerformanceHistoryMetric.DEADLINE_RATE -> ratio(missedDeadlines, deadlineFrames, 100.0)
    }

    fun formatted(metric: SettingsPerformanceHistoryMetric): String =
        if (metric == SettingsPerformanceHistoryMetric.P95 && p95Ms == 501) ">500 ms"
        else value(metric)?.let {
            val decimals = if (metric == SettingsPerformanceHistoryMetric.P95 || metric == SettingsPerformanceHistoryMetric.MAX) 1 else 3
            "${settingsPerformanceNumber(it, decimals)} ${metric.unit}"
        } ?: "未采集"

    fun rankingValue(metric: SettingsPerformanceHistoryMetric): Double? =
        if (metric == SettingsPerformanceHistoryMetric.P95) p95Ms?.toDouble() else value(metric)
}

private fun ratio(numerator: Long?, denominator: Long, scale: Double): Double? =
    if (numerator == null || denominator == 0L) null else numerator * scale / denominator

internal data class SettingsPerformanceHistoryConditions(
    val device: String,
    val sdk: Int,
    val buildType: String,
    val debug: Boolean,
    val uiStyle: String,
    val liquidGlass: Boolean,
    val schema: Int,
    val frameSources: List<String>,
    val panelRates: List<Int>,
) {
    val recorded: Boolean get() = panelRates.isNotEmpty() && frameSources.isNotEmpty() && "unknown" !in frameSources
}

internal data class SettingsPerformanceReportPreview(
    val version: String,
    val buildType: String,
    val device: String,
    val startedWallMs: Long,
    val elapsedMs: Long,
    val stopReason: String,
    val summary: String?,
)

internal data class SettingsPerformanceHistoryEntry(
    val id: String,
    val startedWallMs: Long,
    val elapsedMs: Long,
    val foregroundMs: Long,
    val version: String,
    val stopReason: String,
    val conditions: SettingsPerformanceHistoryConditions,
    val scopes: Map<String, SettingsPerformanceHistoryMeasurement>,
    val scopeLabels: Map<String, String>,
    val preview: SettingsPerformanceReportPreview,
) {
    val completed: Boolean get() = stopReason == "user" || stopReason == "time_limit"
}

internal fun settingsPerformanceNumber(value: Double, minimumDecimals: Int = 1): String {
    val decimals = maxOf(
        minimumDecimals,
        if (value == 0.0 || abs(value) >= 0.1) 1 else ceil(-log10(abs(value))).toInt() + 1,
    ).coerceIn(0, 6)
    val scale = 10.0.pow(decimals)
    val scaled = (value * scale).roundToLong()
    val sign = if (scaled < 0L) "-" else ""
    val absScaled = abs(scaled)
    val factor = scale.roundToLong().coerceAtLeast(1L)
    val whole = absScaled / factor
    val frac = (absScaled % factor).toString().padStart(decimals, '0')
    return if (decimals == 0) "$sign$whole" else "$sign$whole.$frac"
}

internal fun settingsPerformanceComparisonIssues(
    a: SettingsPerformanceHistoryEntry,
    b: SettingsPerformanceHistoryEntry,
): List<String> = buildList {
    if (!a.completed || !b.completed) add("包含未正常结束的检查点")
    if (!a.conditions.recorded || !b.conditions.recorded) add("采集条件不完整")
    if (a.conditions.device != b.conditions.device || a.conditions.sdk != b.conditions.sdk) add("设备或系统版本不同")
    if (a.conditions.buildType != b.conditions.buildType || a.conditions.debug != b.conditions.debug) add("构建类型不同")
    if (a.conditions.uiStyle != b.conditions.uiStyle || a.conditions.liquidGlass != b.conditions.liquidGlass) add("界面材质或玻璃效果不同")
    if (a.conditions.schema != b.conditions.schema || a.conditions.frameSources != b.conditions.frameSources) add("采集算法或 UI 帧来源不同")
    if ("unknown" in a.conditions.frameSources || "unknown" in b.conditions.frameSources) add("缺少 UI 帧来源记录")
    if (a.conditions.panelRates != b.conditions.panelRates) add("面板刷新率采样范围不同")
}

internal fun comparableSettingsPerformanceHistory(
    entries: List<SettingsPerformanceHistoryEntry>,
    reference: SettingsPerformanceHistoryEntry,
): List<SettingsPerformanceHistoryEntry> =
    entries.filter { it.completed && it.conditions.recorded && it.conditions == reference.conditions }

internal fun rankSettingsPerformanceHistory(
    entries: List<SettingsPerformanceHistoryEntry>,
    reference: SettingsPerformanceHistoryEntry,
    scope: String,
    metric: SettingsPerformanceHistoryMetric,
): List<SettingsPerformanceHistoryEntry> = comparableSettingsPerformanceHistory(entries, reference).filter {
    it.scopes[scope]?.rankingValue(metric) != null
}.sortedWith(
    compareByDescending<SettingsPerformanceHistoryEntry> { it.scopes.getValue(scope).rankingValue(metric) }
        .thenByDescending { it.startedWallMs }
)

internal enum class SettingsProcessMemoryCategory {
    JAVA_HEAP,
    NATIVE_HEAP,
    CODE,
    STACK,
    GRAPHICS,
    PRIVATE_OTHER,
    SYSTEM,
}

internal data class SettingsProcessMemorySnapshot(
    val pssKiB: Int,
    val rssKiB: Int?,
    val swapKiB: Int?,
    val breakdownKiB: Map<SettingsProcessMemoryCategory, Int?>,
)

internal fun SettingsProcessMemorySnapshot.summaryMetrics(): List<Pair<String, Int?>> = listOf(
    "process_memory_pss" to pssKiB,
    "process_memory_rss" to rssKiB,
    "process_memory_swap" to swapKiB,
)
