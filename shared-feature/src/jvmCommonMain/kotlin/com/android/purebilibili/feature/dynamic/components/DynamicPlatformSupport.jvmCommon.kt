package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.util.BiliImageQualityPolicy
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.repository.DynamicRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.regex.Pattern

internal actual fun formatDynamicStatCount(count: Long): String =
    FormatUtils.formatStat(count)

internal actual fun rememberDynamicDetailSeedIfAvailable(item: DynamicItem) {
    DynamicRepository.rememberDynamicDetailSeed(item)
}

internal actual fun getDynamicCalendarFields(epochMillis: Long): DynamicCalendarFields {
    val calendar = Calendar.getInstance().apply { timeInMillis = epochMillis }
    return DynamicCalendarFields(
        year = calendar.get(Calendar.YEAR),
        month = calendar.get(Calendar.MONTH) + 1,
        dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH),
        hourOfDay = calendar.get(Calendar.HOUR_OF_DAY),
        minute = calendar.get(Calendar.MINUTE),
    )
}

internal actual fun buildDynamicCalendarEpochMillis(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): Long? {
    if (year !in 1900..9999) return null
    return runCatching {
        Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis
    }.getOrNull()
}

private val liveReserveMonthDayTimePattern = Pattern.compile(
    "(?<!\\d)(\\d{1,2})[-/月](\\d{1,2})日?\\s+(\\d{1,2}):(\\d{2})(?!\\d)",
)

internal actual fun resolveLiveReserveStartAtMillisPlatform(
    text: String,
    nowMillis: Long,
): Long? = resolveLiveReserveStartAtMillis(
    text = text,
    nowMillis = nowMillis,
    zoneId = ZoneId.systemDefault(),
)

internal fun resolveLiveReserveStartAtMillis(
    text: String,
    nowMillis: Long,
    zoneId: ZoneId,
): Long? {
    val matcher = liveReserveMonthDayTimePattern.matcher(text)
    if (!matcher.find()) return null
    val month = matcher.group(1)?.toIntOrNull() ?: return null
    val day = matcher.group(2)?.toIntOrNull() ?: return null
    val hour = matcher.group(3)?.toIntOrNull() ?: return null
    val minute = matcher.group(4)?.toIntOrNull() ?: return null
    val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
    return runCatching {
        var candidate = LocalDateTime.of(now.year, month, day, hour, minute)
        if (!candidate.isAfter(now)) candidate = candidate.plusYears(1)
        candidate.atZone(zoneId).toInstant().toEpochMilli()
    }.getOrNull()
}

private val LIVE_RESERVE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm")

actual fun resolveLiveReserveNotificationTime(startAtMillis: Long): String =
    resolveLiveReserveNotificationTime(
        startAtMillis = startAtMillis,
        zoneId = ZoneId.systemDefault(),
    )

fun resolveLiveReserveNotificationTime(
    startAtMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = LIVE_RESERVE_TIME_FORMATTER
    .format(Instant.ofEpochMilli(startAtMillis).atZone(zoneId))

internal actual fun resolveDynamicPreviewDisplayUrl(
    imageUrl: String,
    previewQuality: Int,
    showOriginal: Boolean,
): String = BiliImageQualityPolicy.resolvePreviewUrl(imageUrl, previewQuality, showOriginal)

internal actual fun resolveDynamicPreviewOriginalUrl(imageUrl: String): String =
    BiliImageQualityPolicy.resolveOriginalUrl(imageUrl)

internal actual fun resolveImagePreviewCdnWidthBucket(sourceWidthPx: Int): Int? =
    BiliImageQualityPolicy.resolveCdnWidthBucket(sourceWidthPx)

internal actual fun supportedImagePreviewCdnWidthBuckets(): List<Int> =
    BiliImageQualityPolicy.supportedCdnWidthBuckets()
