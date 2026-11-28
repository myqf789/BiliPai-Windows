package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

val LocalMaidLottieAnimationEnabled = staticCompositionLocalOf { false }

enum class MaidAnimation(
    val lottieAssetName: String,
    val durationMs: Long,
    val staticAssetName: String,
    val loopsWhileVisible: Boolean = false
) {
    WELCOME("bilipai_maid_welcome", 1000L, "bilipai_maid_static"),
    CLEAN_COMPLETE("bilipai_maid_clean_complete", 1200L, "bilipai_maid_clean_static"),
    CLEANING("bilipai_maid_cleaning", 1600L, "bilipai_maid_cleaning_static", loopsWhileVisible = true),
    RETRY("bilipai_maid_retry", 1500L, "bilipai_maid_retry_static"),
    EMPTY("bilipai_maid_empty", 1800L, "bilipai_maid_empty_static"),
    SEARCH_EMPTY("bilipai_maid_search_empty", 2000L, "bilipai_maid_search_empty_static"),
    FAVORITE_SAVED("bilipai_maid_favorite_saved", 1200L, "bilipai_maid_favorite_static"),
    FOLLOW_SUCCESS("bilipai_maid_follow_success", 1200L, "bilipai_maid_follow_static"),
    UNFOLLOW_COMPLETE("bilipai_maid_unfollow_complete", 1000L, "bilipai_maid_unfollow_static"),
    DISLIKE_CONFIRMED("bilipai_maid_dislike_confirmed", 1000L, "bilipai_maid_dislike_static"),
    SHARE_READY("bilipai_maid_share_ready", 1200L, "bilipai_maid_share_static"),
    COIN_SUCCESS("bilipai_maid_coin_success", 1200L, "bilipai_maid_coin_static"),
    DOWNLOAD_COMPLETE("bilipai_maid_download_complete", 1200L, "bilipai_maid_download_static"),
    LIKE_SUCCESS("bilipai_maid_download_complete", 1200L, "bilipai_maid_download_static"),
    TRIPLE_SUCCESS("bilipai_maid_triple_success", 1800L, "bilipai_maid_triple_static");

    val lottieResourcePath: String
        get() = "files/$lottieAssetName.json"

    val staticImageFileName: String
        get() = "$staticAssetName.webp"
}

/** One visible play per identity; replay is explicit, and assets are cached by asset identity. */
@Composable
fun BlueSnowMaidAnimation(
    animation: MaidAnimation,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
    isVisible: Boolean = true,
    replayKey: Int = 0,
    reducedMotion: Boolean = false,
    staticDisplayDurationMs: Long = 200L,
    completionHoldDurationMs: Long = 0L
) {
    key(animation, replayKey) {
        MaidLottiePlayer(
            animation = animation,
            modifier = modifier,
            onFinished = onFinished,
            isVisible = isVisible,
            reducedMotion = reducedMotion,
            staticDisplayDurationMs = staticDisplayDurationMs,
            completionHoldDurationMs = completionHoldDurationMs
        )
    }
}

@Composable
internal expect fun MaidLottiePlayer(
    animation: MaidAnimation,
    modifier: Modifier,
    onFinished: () -> Unit,
    isVisible: Boolean,
    reducedMotion: Boolean,
    staticDisplayDurationMs: Long,
    completionHoldDurationMs: Long
)
