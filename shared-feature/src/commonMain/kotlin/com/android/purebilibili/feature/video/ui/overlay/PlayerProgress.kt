package com.android.purebilibili.feature.video.ui.overlay

data class PlayerProgress(
    val current: Long = 0L,
    val duration: Long = 0L,
    val buffered: Long = 0L
)
