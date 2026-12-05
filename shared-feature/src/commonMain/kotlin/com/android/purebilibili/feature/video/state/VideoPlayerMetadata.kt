package com.android.purebilibili.feature.video.state

/** 播放器只订阅媒体身份和展示信息，附属详情变化不使整个播放器状态持有器重组。 */
internal data class VideoPlayerMetadata(
    val bvid: String,
    val cid: Long,
    val title: String,
    val artist: String,
    val coverUrl: String,
)
