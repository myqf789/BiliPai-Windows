package com.android.purebilibili.core.ui

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.bilipai.brandmotion.R
import com.android.purebilibili.core.ui.motion.monotonicElapsedMs
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

val MaidAnimation.resource: Int
    @RawRes get() = when (this) {
        MaidAnimation.WELCOME -> R.raw.bilipai_maid_welcome
        MaidAnimation.CLEAN_COMPLETE -> R.raw.bilipai_maid_clean_complete
        MaidAnimation.CLEANING -> R.raw.bilipai_maid_cleaning
        MaidAnimation.RETRY -> R.raw.bilipai_maid_retry
        MaidAnimation.EMPTY -> R.raw.bilipai_maid_empty
        MaidAnimation.SEARCH_EMPTY -> R.raw.bilipai_maid_search_empty
        MaidAnimation.FAVORITE_SAVED -> R.raw.bilipai_maid_favorite_saved
        MaidAnimation.FOLLOW_SUCCESS -> R.raw.bilipai_maid_follow_success
        MaidAnimation.UNFOLLOW_COMPLETE -> R.raw.bilipai_maid_unfollow_complete
        MaidAnimation.DISLIKE_CONFIRMED -> R.raw.bilipai_maid_dislike_confirmed
        MaidAnimation.SHARE_READY -> R.raw.bilipai_maid_share_ready
        MaidAnimation.COIN_SUCCESS -> R.raw.bilipai_maid_coin_success
        MaidAnimation.DOWNLOAD_COMPLETE -> R.raw.bilipai_maid_download_complete
        MaidAnimation.LIKE_SUCCESS -> R.raw.bilipai_maid_download_complete
        MaidAnimation.TRIPLE_SUCCESS -> R.raw.bilipai_maid_triple_success
    }

val MaidAnimation.staticResource: Int
    @DrawableRes get() = when (this) {
        MaidAnimation.WELCOME -> R.drawable.bilipai_maid_static
        MaidAnimation.CLEAN_COMPLETE -> R.drawable.bilipai_maid_clean_static
        MaidAnimation.CLEANING -> R.drawable.bilipai_maid_cleaning_static
        MaidAnimation.RETRY -> R.drawable.bilipai_maid_retry_static
        MaidAnimation.EMPTY -> R.drawable.bilipai_maid_empty_static
        MaidAnimation.SEARCH_EMPTY -> R.drawable.bilipai_maid_search_empty_static
        MaidAnimation.FAVORITE_SAVED -> R.drawable.bilipai_maid_favorite_static
        MaidAnimation.FOLLOW_SUCCESS -> R.drawable.bilipai_maid_follow_static
        MaidAnimation.UNFOLLOW_COMPLETE -> R.drawable.bilipai_maid_unfollow_static
        MaidAnimation.DISLIKE_CONFIRMED -> R.drawable.bilipai_maid_dislike_static
        MaidAnimation.SHARE_READY -> R.drawable.bilipai_maid_share_static
        MaidAnimation.COIN_SUCCESS -> R.drawable.bilipai_maid_coin_static
        MaidAnimation.DOWNLOAD_COMPLETE -> R.drawable.bilipai_maid_download_static
        MaidAnimation.LIKE_SUCCESS -> R.drawable.bilipai_maid_download_static
        MaidAnimation.TRIPLE_SUCCESS -> R.drawable.bilipai_maid_triple_static
    }

@Composable
internal actual fun MaidLottiePlayer(
    animation: MaidAnimation,
    modifier: Modifier,
    onFinished: () -> Unit,
    isVisible: Boolean,
    reducedMotion: Boolean,
    staticDisplayDurationMs: Long,
    completionHoldDurationMs: Long
) {
    val lottieAnimationEnabled = LocalMaidLottieAnimationEnabled.current
    val resources = LocalContext.current.resources
    val result = if (lottieAnimationEnabled) {
        rememberLottieComposition(LottieCompositionSpec.RawRes(animation.resource))
    } else {
        null
    }
    val player = rememberLottieAnimatable()
    val reduceMotion = rememberSystemReduceMotion() || reducedMotion
    val latestOnFinished by rememberUpdatedState(onFinished)
    val lifecycleOwner = LocalLifecycleOwner.current
    var foreground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var inViewport by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var playbackComplete by remember { mutableStateOf(false) }
    var remainingHoldMs by remember { mutableStateOf(completionHoldDurationMs.coerceIn(0L, 1_500L)) }
    // Only active playback consumes the deadline. Time in the background does not.
    var remainingPlaybackMs by remember { mutableStateOf(animation.durationMs + 400L) }
    val active = foreground && isVisible && inViewport
    LaunchedEffect(active, lottieAnimationEnabled, reduceMotion, staticDisplayDurationMs, completionHoldDurationMs) {
        if (!active || finished) return@LaunchedEffect
        if (!playbackComplete) {
            if (!lottieAnimationEnabled) {
                if (animation.loopsWhileVisible) return@LaunchedEffect
                delay(staticDisplayDurationMs.coerceIn(200L, 1_000L))
            } else {
                val composition = try {
                    withTimeoutOrNull(500L) {
                        requireNotNull(result).await().also { composition ->
                            // The timeline and static fallback share one packaged lossless WebP.
                            // Prepare before publishing to the player so no frame has missing art.
                            withContext(Dispatchers.IO) {
                                val asset = requireNotNull(composition.images["maid_bitmap"])
                                require(asset.fileName == resources.getResourceEntryName(animation.staticResource) + ".webp")
                                if (asset.bitmap == null) {
                                    val bitmap = requireNotNull(BitmapFactory.decodeResource(
                                        resources,
                                        animation.staticResource,
                                        BitmapFactory.Options().apply { inScaled = false }
                                    ))
                                    require(bitmap.width == asset.width && bitmap.height == asset.height)
                                    asset.bitmap = bitmap
                                }
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                if (composition == null) {
                    failed = true
                    delay(staticDisplayDurationMs.coerceIn(200L, 1_000L))
                } else if (reduceMotion) {
                    failed = false
                    player.snapTo(composition = composition, progress = 1f)
                    delay(staticDisplayDurationMs.coerceIn(200L, 1_000L))
                } else {
                    failed = false
                    do {
                        val startedAt = monotonicElapsedMs()
                        try {
                            val completed = withTimeoutOrNull(remainingPlaybackMs.coerceAtLeast(1L)) {
                                player.animate(
                                    composition = composition,
                                    iteration = 1,
                                    iterations = 1,
                                    initialProgress = if (player.composition == composition) player.progress else 0f,
                                    // Reset the frame clock so resuming cannot include time spent hidden.
                                    continueFromPreviousAnimate = false
                                )
                                true
                            } ?: false
                            if (!completed && animation.loopsWhileVisible) failed = true
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            remainingPlaybackMs = (remainingPlaybackMs -
                                (monotonicElapsedMs() - startedAt)).coerceAtLeast(0L)
                        }
                        if (failed) break
                        if (animation.loopsWhileVisible) {
                            player.snapTo(composition = composition, progress = 0f)
                            remainingPlaybackMs = animation.durationMs + 400L
                        } else {
                            player.snapTo(composition = composition, progress = 1f)
                        }
                    } while (animation.loopsWhileVisible)
                }
            }
            // A waiting animation never emits success or holds up the real operation.
            // Reduced motion and resource errors keep the matching working pose still.
            if (animation.loopsWhileVisible) return@LaunchedEffect
            playbackComplete = true
        }
        val holdStartedAt = monotonicElapsedMs()
        try {
            delay(remainingHoldMs)
        } finally {
            remainingHoldMs = (remainingHoldMs -
                (monotonicElapsedMs() - holdStartedAt)).coerceAtLeast(0L)
        }
        finished = true
        latestOnFinished()
    }
    Box(
        modifier = modifier.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            val rootSize = coordinates.findRootCoordinates().size
            inViewport = bounds.width > 0f && bounds.height > 0f &&
                bounds.right > 0f && bounds.bottom > 0f &&
                bounds.left < rootSize.width && bounds.top < rootSize.height
        },
        contentAlignment = Alignment.Center
    ) {
        if (!lottieAnimationEnabled) {
            // Keep the reserved layout and completion timing while hiding both Lottie and poster.
        } else if (failed || player.composition == null) {
            Image(
                painter = painterResource(animation.staticResource),
                contentDescription = "蓝雪女仆",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LottieAnimation(
                composition = player.composition,
                progress = { player.progress },
                modifier = Modifier.fillMaxSize().semantics { contentDescription = "蓝雪女仆" }
            )
        }
    }
}
