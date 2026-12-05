package com.android.purebilibili.feature.video.state

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.network.PlaybackTransportInfo
import com.android.purebilibili.data.model.VideoLoadError

data class PlaybackHttpLoadFailure(
    val status: Int?,
    val host: String?,
    val trackType: Int,
    val fileName: String?,
    val range: String,
    val boundedRetryFailed: Boolean,
    val boundedStatus: Int?,
    val transport: PlaybackTransportInfo?,
    val networkFailure: String?,
    val transportRecoveryCause: String?,
) {
    fun describe(videoUrl: String = "", audioUrl: String? = null): String {
        val track = when {
            trackType == 2 -> "video"
            trackType == 1 -> "audio"
            fileName != null && audioUrl != null && fileName == extractUrlLastPathSegment(audioUrl) -> "audio"
            fileName != null && fileName == extractUrlLastPathSegment(videoUrl) -> "video"
            else -> "unknown"
        }
        return buildString {
            status?.let { append("http=$it ") }
            append("track=$track range=$range")
            host?.let { append(" host=$it") }
            if (boundedRetryFailed) {
                append(" boundedRetry=failed")
                boundedStatus?.let { append(" boundedHttp=$it") }
            }
            transport?.let { append(" ${it.describe()}") }
            networkFailure?.let { append(" failure=$it") }
            transportRecoveryCause?.let { append(" fallback=Cronet→OkHttp cause=$it result=failed") }
        }
    }
}

private fun extractUrlLastPathSegment(rawUrl: String): String? {
    val noQuery = rawUrl.substringBefore('?').substringBefore('#')
    val idx = noQuery.lastIndexOf('/')
    return if (idx >= 0 && idx < noQuery.length - 1) noQuery.substring(idx + 1) else null
}

private val videoIdPattern = Regex("BV[0-9A-Za-z]+")

data class PlaybackDiagnosticEvent(val elapsedMs: Long, val message: String)

fun mergePlaybackRecoveryTimeline(
    recoverySteps: List<PlaybackDiagnosticEvent>,
    httpEvents: List<PlaybackDiagnosticEvent>,
): List<PlaybackDiagnosticEvent> {
    val start = recoverySteps.firstOrNull()?.elapsedMs ?: return httpEvents.sortedBy { it.elapsedMs }
    val previousHttpFailure = httpEvents.asSequence().filter { it.elapsedMs < start }.maxByOrNull { it.elapsedMs }
    return (listOfNotNull(previousHttpFailure) + httpEvents.filter { it.elapsedMs >= start } + recoverySteps)
        .sortedBy { it.elapsedMs }
}

private fun resolveLoadErrorCategory(error: VideoLoadError): String = when (error) {
    VideoLoadError.NetworkError -> "network"
    VideoLoadError.Timeout -> "timeout"
    VideoLoadError.WbiSignatureError -> "request_verification"
    VideoLoadError.VideoNotFound -> "unavailable"
    VideoLoadError.RegionRestricted -> "region_restricted"
    is VideoLoadError.BangumiRedirect -> "content_redirect"
    VideoLoadError.VipRequired -> "vip_required"
    VideoLoadError.CidNotFound -> "missing_media_info"
    VideoLoadError.PlayUrlEmpty -> "empty_play_url"
    is VideoLoadError.RateLimited, is VideoLoadError.GlobalCooldown -> "cooldown"
    is VideoLoadError.ApiError -> "api"
    is VideoLoadError.UnknownError -> "other"
}

fun buildPlaybackNetworkReport(
    bvid: String,
    cid: Long,
    quality: Int?,
    networkType: String,
    playerErrorCode: String?,
    refreshError: VideoLoadError?,
    requests: List<String>,
    timeline: List<PlaybackDiagnosticEvent> = emptyList(),
    apiTransport: PlaybackTransportInfo? = null,
    transportRecoveries: List<String> = emptyList(),
): String = buildString {
    appendLine("BiliPai Playback Network Diagnostics")
    appendLine("App: ${CoreFeatureRuntime.versionName} (${CoreFeatureRuntime.versionCode})")
    if (videoIdPattern.matches(bvid)) appendLine("BVID: $bvid")
    if (cid > 0) appendLine("CID: $cid")
    quality?.let { appendLine("Quality: $it") }
    appendLine("Network: $networkType")
    if (refreshError == null) {
        appendLine("Play URL: issued")
    } else {
        appendLine("Play URL refresh: ${resolveLoadErrorCategory(refreshError)}")
        if (refreshError is VideoLoadError.ApiError) appendLine("API code: ${refreshError.code}")
    }
    playerErrorCode?.let { appendLine("Player error: $it") }
    apiTransport?.let { appendLine("最近一次网页取流 (WBI): ${it.describe()}") }
    transportRecoveries.forEach { appendLine("最近一次媒体传输回退: $it") }
    requests.forEach { appendLine(it) }
    if (timeline.isNotEmpty()) {
        appendLine()
        appendLine("播放恢复时间线")
        val start = timeline.first().elapsedMs
        timeline.forEach { event ->
            appendLine("+${event.elapsedMs - start} ms | ${event.message}")
        }
    }
}.trimEnd()
