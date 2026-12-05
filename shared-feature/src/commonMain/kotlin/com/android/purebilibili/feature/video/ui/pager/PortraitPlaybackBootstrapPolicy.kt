package com.android.purebilibili.feature.video.ui.pager

/**
 * Fallback when no user preference is available (e.g. unit tests / cold path).
 * Live portrait playback should pass the detail-page playable default quality instead.
 */
const val PORTRAIT_PLAYBACK_TARGET_QUALITY = 64

fun shouldUsePortraitParallelPlaybackBootstrap(
    bvid: String,
    requestedCid: Long,
): Boolean = bvid.trim().startsWith("BV", ignoreCase = true) && requestedCid > 0L
