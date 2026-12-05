package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.DynamicItem

internal data class DynamicCalendarFields(
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
    val hourOfDay: Int,
    val minute: Int,
)

internal expect fun formatDynamicStatCount(count: Long): String

internal expect fun rememberDynamicDetailSeedIfAvailable(item: DynamicItem)

internal expect fun getDynamicCalendarFields(epochMillis: Long): DynamicCalendarFields

internal expect fun buildDynamicCalendarEpochMillis(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): Long?

internal expect fun resolveLiveReserveStartAtMillisPlatform(
    text: String,
    nowMillis: Long,
): Long?

expect fun resolveLiveReserveNotificationTime(startAtMillis: Long): String

internal expect fun resolveDynamicPreviewDisplayUrl(
    imageUrl: String,
    previewQuality: Int,
    showOriginal: Boolean,
): String

internal expect fun resolveDynamicPreviewOriginalUrl(imageUrl: String): String

internal expect fun resolveImagePreviewCdnWidthBucket(sourceWidthPx: Int): Int?

internal expect fun supportedImagePreviewCdnWidthBuckets(): List<Int>
