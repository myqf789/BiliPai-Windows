package com.android.purebilibili.feature.video.ui.overlay

/** Actions must belong to the displayed media, never to an unrelated detail ViewModel. */
data class PiliPlayerMenuActions(
    val onWatchLater: (() -> Unit)? = null,
    val onShowNotes: (() -> Unit)? = null,
    val onDownloadVideo: (() -> Unit)? = null,
    val onReplacePlaybackSources: ((String, Long, String, String) -> Unit)? = null,
    val videoUrlCandidates: List<String> = emptyList(),
    val audioUrlCandidates: List<String> = emptyList(),
)
