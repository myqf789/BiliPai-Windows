package com.android.purebilibili.feature.bangumi.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.player.PlaybackProgressManager
import com.android.purebilibili.data.model.response.BangumiEpisode

/** 每集本地观看进度（0..1）；无 bvid / 无时长 / 无观看记录时返回 null。 */
@Composable
fun rememberBangumiEpisodeProgressLookup(): (BangumiEpisode) -> Float? {
    val context = LocalPlatformContext.current
    val manager = remember { PlaybackProgressManager.getInstance(context) }
    return remember(manager) {
        { episode: BangumiEpisode ->
            val bvid = episode.bvid
            val durationMs = episode.duration
            if (bvid.isBlank() || durationMs <= 0L) {
                null
            } else {
                manager.getCachedPosition(bvid)
                    .takeIf { it > 0L }
                    ?.div(durationMs.toFloat())
                    ?.coerceIn(0f, 1f)
            }
        }
    }
}
