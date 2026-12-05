package com.android.purebilibili.feature.video.ui.section

import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.util.FormatUtils
import java.util.Locale
import java.util.TimeZone

internal fun resolvePublishTimeRowText(
    pubdate: Long,
    partitionName: String,
    title: String,
    nowMs: Long = currentEpochMillis(),
    locale: Locale = Locale.getDefault(),
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    if (pubdate <= 0L) return ""

    val relativeText = FormatUtils.formatPublishTime(
        timestampSeconds = pubdate,
        nowMs = nowMs,
    )
    if (relativeText.isBlank()) return ""

    return if (shouldEmphasizePrecisePublishTime(partitionName = partitionName, title = title)) {
        val preciseText = FormatUtils.formatPrecisePublishTime(
            timestampSeconds = pubdate,
            locale = locale,
            timeZone = timeZone,
        )
        // 相对值是日期形态（如 10-09 / 2026-10-09）时与精确时间重复，
        // 仅保留精确时间；真正的相对描述（3小时前/昨天 等）才双段拼接。
        val relativeIsDateForm = Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$").containsMatchIn(relativeText) ||
            Regex("^\\d{1,2}-\\d{1,2}$").containsMatchIn(relativeText)
        if (relativeIsDateForm) {
            "发布时间 $preciseText"
        } else {
            "发布时间 $relativeText  ·  $preciseText"
        }
    } else {
        // PiliPlus 直接展示格式化时间，不加“发布于”前缀
        relativeText
    }
}

internal fun resolveCompactPublishTimeRowText(
    pubdate: Long,
    nowMs: Long = currentEpochMillis(),
): String {
    if (pubdate <= 0L) return ""
    val relativeText = FormatUtils.formatPublishTime(
        timestampSeconds = pubdate,
        nowMs = nowMs,
    )
    return relativeText.takeIf { it.isNotBlank() }?.let { "发布于 $it" }.orEmpty()
}

internal fun resolveDynamicPublishTimeRowText(
    publishTs: Long,
    title: String,
    nowMs: Long = currentEpochMillis(),
    locale: Locale = Locale.getDefault(),
    timeZone: TimeZone = TimeZone.getDefault(),
): String {
    if (publishTs <= 0L) return ""

    val relativeText = FormatUtils.formatPublishTime(
        timestampSeconds = publishTs,
        nowMs = nowMs,
    )
    if (relativeText.isBlank()) return ""

    return if (shouldEmphasizePrecisePublishTime(partitionName = "", title = title)) {
        val preciseText = FormatUtils.formatPrecisePublishTime(
            timestampSeconds = publishTs,
            locale = locale,
            timeZone = timeZone,
        )
        "动态发布 $relativeText  ·  $preciseText"
    } else {
        "动态发布 $relativeText"
    }
}
