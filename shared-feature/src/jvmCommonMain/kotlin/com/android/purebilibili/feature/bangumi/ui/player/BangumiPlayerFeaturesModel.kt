package com.android.purebilibili.feature.bangumi.ui.player

import com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlCallbacks
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState

/** Plain state and callbacks shared by the bangumi surface and the common control overlay. */
data class BangumiPlayerFeatures(
    val shareSeasonType: Int = 0,
    val commentVisible: Boolean = false,
    val commentOnLeft: Boolean = false,
    val commentWidthDp: Int = 0,
    val commentCloseProgressProvider: () -> Float = { 0f },
    val onCommentClick: (() -> Unit)? = null,
    val onDanmakuInputClick: () -> Unit = {},
    val isInPipMode: Boolean = false,
    val onPipClick: () -> Unit = {},
    val isAudioOnly: Boolean = false,
    val onAudioOnlyToggle: () -> Unit = {},
    val isFlippedHorizontal: Boolean = false,
    val isFlippedVertical: Boolean = false,
    val onFlipHorizontal: () -> Unit = {},
    val onFlipVertical: () -> Unit = {},
    val onSaveCover: () -> Unit = {},
    val onDownloadAudio: () -> Unit = {},
    val sleepTimerMinutes: Int? = null,
    val onSleepTimerChange: (Int?) -> Unit = {},
    val abLoopState: VideoAbLoopState = VideoAbLoopState(),
    val onSetAbLoopPointA: () -> Unit = {},
    val onSetAbLoopPointB: () -> Unit = {},
    val onClearAbLoop: () -> Unit = {},
    val subtitle: BangumiSubtitleState = BangumiSubtitleState(),
)

data class BangumiSubtitleState(
    val controls: SubtitleControlUiState = SubtitleControlUiState(),
    val callbacks: SubtitleControlCallbacks = SubtitleControlCallbacks(),
    val primaryCues: List<SubtitleCue> = emptyList(),
    val secondaryCues: List<SubtitleCue> = emptyList(),
)
