package com.android.purebilibili.feature.personal

import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.currentEpochMillis
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

enum class CompletionKeepsakeCardTheme(val label: String) {
    WARM_PAPER("暖纸纪念"),
    NIGHT_FILM("夜幕胶片"),
}

data class CompletionKeepsakeCardPayload(
    val badgeLabel: String,
    val title: String,
    val episodeSummary: String,
    val completedDate: String,
    val reflectionText: String,
    val coverUrl: String,
)

internal class RenderedKeepsakeCard(
    val previewImage: ImageBitmap,
    internal val nativeHandle: Any,
)

internal fun buildCompletionKeepsakeCardPayload(
    record: CompletionKeepsakeRecord,
): CompletionKeepsakeCardPayload {
    val ldt = Instant.fromEpochMilliseconds(record.completedAtMs)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val completedDate = "%04d.%02d.%02d".format(ldt.year, ldt.monthNumber, ldt.dayOfMonth)
    return CompletionKeepsakeCardPayload(
        badgeLabel = record.kind.badgeLabel,
        title = record.title.trim().ifBlank { "完结纪念" },
        episodeSummary = "共 ${record.episodeCount.coerceAtLeast(1)} 集",
        completedDate = completedDate,
        reflectionText = record.reflection.trim().ifBlank { "这一程已经认真看完，留下一枚完结印记。" },
        coverUrl = record.coverUrl.trim(),
    )
}

internal expect suspend fun renderCompletionKeepsakeCard(
    context: PlatformContext,
    payload: CompletionKeepsakeCardPayload,
    theme: CompletionKeepsakeCardTheme,
): RenderedKeepsakeCard

internal expect suspend fun saveCompletionKeepsakeCardToGallery(
    context: PlatformContext,
    card: RenderedKeepsakeCard,
    timestampMs: Long = currentEpochMillis(),
): Boolean

internal expect suspend fun shareCompletionKeepsakeCard(
    context: PlatformContext,
    card: RenderedKeepsakeCard,
): Boolean

internal expect fun releaseRenderedKeepsakeCard(card: RenderedKeepsakeCard?)
