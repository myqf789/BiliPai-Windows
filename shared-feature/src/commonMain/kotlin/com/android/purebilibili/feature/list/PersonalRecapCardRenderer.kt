package com.android.purebilibili.feature.list

import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.feature.personal.CompletionKeepsakeRecord
import kotlin.math.roundToInt

enum class PersonalRecapCardTheme(val label: String) {
    NIGHT_GLOW("暗夜流光"),
    WARM_PAPER("晨光相纸"),
}

data class PersonalRecapCardPayload(
    val windowLabel: String,
    val videoCount: Int,
    val totalDurationText: String,
    val completionPercent: Int?,
    val rssReadCount: Int,
    val topUps: List<String>,
    val keepsakeQuote: String?,
    val generatedAtMillis: Long = currentEpochMillis(),
)

internal class RenderedRecapCard(
    val previewImage: ImageBitmap,
    internal val nativeHandle: Any,
)

internal fun buildPersonalRecapCardPayload(
    window: PersonalRecapWindow,
    videoStats: PersonalVideoRecapStats?,
    rssStats: PersonalRssRecapStats,
    keepsakes: List<CompletionKeepsakeRecord>,
    nowMs: Long = currentEpochMillis(),
): PersonalRecapCardPayload {
    val videos = videoStats?.videoCount ?: 0
    val durationText = videoStats?.totalDurationSec?.takeIf { it > 0L }?.let(::formatRecapDuration) ?: "0 分钟"
    val completionPct = if (videoStats != null && videoStats.videoCount > 0) {
        ((videoStats.finishedCount * 100f) / videoStats.videoCount.toFloat()).roundToInt().coerceIn(0, 100)
    } else {
        null
    }
    val topUps = videoStats?.topUps.orEmpty()
        .map { it.name.trim() }
        .filter { it.isNotEmpty() }
        .take(3)
    val featuredQuote = keepsakes
        .firstOrNull { it.reflection.isNotBlank() }
        ?.let { "“${it.reflection.trim().take(60)}”——《${it.title.take(20)}》" }
    return PersonalRecapCardPayload(
        windowLabel = window.label,
        videoCount = videos,
        totalDurationText = durationText,
        completionPercent = completionPct,
        rssReadCount = rssStats.readCount.coerceAtLeast(0),
        topUps = topUps,
        keepsakeQuote = featuredQuote,
        generatedAtMillis = nowMs,
    )
}

internal expect suspend fun renderPersonalRecapCard(
    payload: PersonalRecapCardPayload,
    theme: PersonalRecapCardTheme,
): RenderedRecapCard

internal expect suspend fun savePersonalRecapCardToGallery(
    context: PlatformContext,
    card: RenderedRecapCard,
    timestampMs: Long = currentEpochMillis(),
): Boolean

internal expect suspend fun sharePersonalRecapCard(
    context: PlatformContext,
    card: RenderedRecapCard,
): Boolean

internal expect fun releaseRenderedRecapCard(card: RenderedRecapCard?)
