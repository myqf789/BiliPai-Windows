package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.flow.StateFlow

internal expect fun homeBuildSizedImageUrl(url: String?, widthPx: Int): String

internal expect fun homeResolveVideoCoverUrl(url: String?, useLowQuality: Boolean): String

internal expect fun homeFixImageUrl(url: String?): String

internal expect fun homeFormatDuration(seconds: Int): String

internal expect fun homeFormatStat(count: Long): String

internal expect fun homeCachedVerticalFlag(bvid: String): Boolean?

internal expect fun homeAccountIdentityFlow(): StateFlow<String?>

internal expect fun homeCachedDetailPubdate(bvid: String, aid: Long): Long

internal expect suspend fun homeFetchDetailPubdate(bvid: String, aid: Long): Long?

internal expect suspend fun homeFetchAiSummaryData(bvid: String, cid: Long, mid: Long): Result<AiSummaryData?>

internal expect suspend fun homeBlockUpWithBilibiliSync(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
): String

internal expect fun VideoItem.supportsHomeBatchVideoDownload(): Boolean

internal expect fun homeFilterJsonPluginVideos(videos: List<VideoItem>): List<VideoItem>

internal expect suspend fun homeApplyBpxHomeLensIfEnabled(
    context: PlatformContext,
    videos: List<VideoItem>,
): List<VideoItem>

internal data class HomeJsonPluginReturnCounts(
    val totalEnabled: Int,
    val feedEnabled: Int,
    val danmakuEnabled: Int,
)

internal expect fun homeJsonPluginReturnCounts(): HomeJsonPluginReturnCounts

@Composable
internal expect fun HomeVideoCardBatchDownloadHost(
    bvid: String,
    title: String,
    active: Boolean,
    onDismissRequest: () -> Unit,
)
