package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.BlockedUpRepository
import com.android.purebilibili.data.repository.SharedContentRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.feature.download.supportsBatchVideoDownload
import kotlinx.coroutines.flow.StateFlow

internal actual fun homeBuildSizedImageUrl(url: String?, widthPx: Int): String =
    FormatUtils.buildSizedImageUrl(url, width = widthPx)

internal actual fun homeResolveVideoCoverUrl(url: String?, useLowQuality: Boolean): String =
    FormatUtils.resolveVideoCoverUrl(url, useLowQuality = useLowQuality)

internal actual fun homeFixImageUrl(url: String?): String = FormatUtils.fixImageUrl(url)

internal actual fun homeFormatDuration(seconds: Int): String = FormatUtils.formatDuration(seconds)

internal actual fun homeFormatStat(count: Long): String = FormatUtils.formatStat(count)

internal actual fun homeCachedVerticalFlag(bvid: String): Boolean? =
    VideoRepository.getCachedVerticalFlag(bvid)

internal actual fun homeAccountIdentityFlow(): StateFlow<String?> = accountIdentityKeyFlow

private val accountIdentityKeyFlow: StateFlow<String?> = object : StateFlow<String?> {
    override val replayCache: List<String?>
        get() = listOf(value)

    override val value: String?
        get() = TokenManager.accountIdentity.value.let { id -> "${id.mid ?: 0L}:${id.generation}" }

    override suspend fun collect(collector: kotlinx.coroutines.flow.FlowCollector<String?>): Nothing {
        var last: String? = null
        var emitted = false
        TokenManager.accountIdentity.collect { id ->
            val next = "${id.mid ?: 0L}:${id.generation}"
            if (!emitted || next != last) {
                emitted = true
                last = next
                collector.emit(next)
            }
        }
    }
}

internal actual fun homeCachedDetailPubdate(bvid: String, aid: Long): Long =
    SharedContentRepository.cachedDetailInfo(bvid, aid)?.pubdate ?: 0L

internal actual suspend fun homeFetchDetailPubdate(bvid: String, aid: Long): Long? =
    SharedContentRepository.detail(bvid, aid).getOrNull()?.pubdate?.takeIf { it > 0L }

internal actual suspend fun homeFetchAiSummaryData(
    bvid: String,
    cid: Long,
    mid: Long,
): Result<AiSummaryData?> =
    VideoRepository.getAiSummary(bvid, cid, mid).map { it.data }

internal actual suspend fun homeBlockUpWithBilibiliSync(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
): String = BlockedUpRepository(context)
    .blockUpWithBilibiliSync(mid = mid, name = name, face = face)
    .message

internal actual fun VideoItem.supportsHomeBatchVideoDownload(): Boolean =
    supportsBatchVideoDownload()

internal actual fun homeFilterJsonPluginVideos(videos: List<VideoItem>): List<VideoItem> =
    com.android.purebilibili.core.plugin.json.JsonPluginManager.filterVideos(videos)

internal actual suspend fun homeApplyBpxHomeLensIfEnabled(
    context: PlatformContext,
    videos: List<VideoItem>,
): List<VideoItem> = com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime.applyHomeLensIfEnabled(
    context = context,
    videos = videos,
)

internal actual fun homeJsonPluginReturnCounts(): HomeJsonPluginReturnCounts {
    val enabledPlugins = com.android.purebilibili.core.plugin.json.JsonPluginManager.plugins.value
        .filter { it.enabled }
    return HomeJsonPluginReturnCounts(
        totalEnabled = enabledPlugins.size,
        feedEnabled = enabledPlugins.count { it.plugin.type == "feed" },
        danmakuEnabled = enabledPlugins.count { it.plugin.type == "danmaku" },
    )
}

@Composable
internal actual fun HomeVideoCardBatchDownloadHost(
    bvid: String,
    title: String,
    active: Boolean,
    onDismissRequest: () -> Unit,
) {
    val context = LocalPlatformContext.current
    var pendingDownloadReport by remember(bvid) { mutableStateOf<FeedBatchDownloadReport?>(null) }
    val request = remember(active, bvid, title) {
        if (active && bvid.isNotBlank()) listOf(FeedDownloadVideo(bvid, title)) else null
    }
    FeedBatchDownloadModalHost(
        request = request,
        onDismissRequest = onDismissRequest,
        onCompleted = { completed ->
            if (completed.failures.isNotEmpty()) {
                pendingDownloadReport = completed
            } else {
                PlatformToastBridge.show(context, summarizeBatchDownloadQueueResult(completed.result))
            }
        },
    )
    pendingDownloadReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { pendingDownloadReport = null },
        )
    }
}
