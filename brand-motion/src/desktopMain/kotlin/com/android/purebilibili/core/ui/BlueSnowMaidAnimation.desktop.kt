package com.android.purebilibili.core.ui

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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.bilipai.brandmotion.resources.Res
import com.android.bilipai.brandmotion.resources.bilipai_maid_clean_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_cleaning_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_coin_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_dislike_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_download_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_empty_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_favorite_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_follow_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_retry_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_search_empty_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_share_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_triple_static
import com.android.bilipai.brandmotion.resources.bilipai_maid_unfollow_static
import com.android.purebilibili.core.ui.motion.monotonicElapsedMs
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.assets.ImageRepresentable
import io.github.alexzhirkevich.compottie.assets.LottieAssetsManager
import io.github.alexzhirkevich.compottie.assets.LottieImageSpec
import io.github.alexzhirkevich.compottie.rememberLottieAnimatable
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

internal object MaidDesktopAssets {
    fun staticDrawable(animation: MaidAnimation): DrawableResource = when (animation) {
        MaidAnimation.WELCOME -> Res.drawable.bilipai_maid_static
        MaidAnimation.CLEAN_COMPLETE -> Res.drawable.bilipai_maid_clean_static
        MaidAnimation.CLEANING -> Res.drawable.bilipai_maid_cleaning_static
        MaidAnimation.RETRY -> Res.drawable.bilipai_maid_retry_static
        MaidAnimation.EMPTY -> Res.drawable.bilipai_maid_empty_static
        MaidAnimation.SEARCH_EMPTY -> Res.drawable.bilipai_maid_search_empty_static
        MaidAnimation.FAVORITE_SAVED -> Res.drawable.bilipai_maid_favorite_static
        MaidAnimation.FOLLOW_SUCCESS -> Res.drawable.bilipai_maid_follow_static
        MaidAnimation.UNFOLLOW_COMPLETE -> Res.drawable.bilipai_maid_unfollow_static
        MaidAnimation.DISLIKE_CONFIRMED -> Res.drawable.bilipai_maid_dislike_static
        MaidAnimation.SHARE_READY -> Res.drawable.bilipai_maid_share_static
        MaidAnimation.COIN_SUCCESS -> Res.drawable.bilipai_maid_coin_static
        MaidAnimation.DOWNLOAD_COMPLETE,
        MaidAnimation.LIKE_SUCCESS -> Res.drawable.bilipai_maid_download_static
        MaidAnimation.TRIPLE_SUCCESS -> Res.drawable.bilipai_maid_triple_static
    }

    suspend fun loadLottieJson(animation: MaidAnimation): String =
        Res.readBytes(animation.lottieResourcePath).decodeToString()

    suspend fun loadStaticImageBytes(animation: MaidAnimation): ByteArray =
        Res.readBytes("drawable/${animation.staticImageFileName}")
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
    val compositionResult = if (lottieAnimationEnabled) {
        rememberLottieComposition(animation) {
            LottieCompositionSpec.JsonString(MaidDesktopAssets.loadLottieJson(animation))
        }
    } else {
        null
    }
    val assetsManager = remember(animation) {
        object : LottieAssetsManager {
            override suspend fun image(image: LottieImageSpec): ImageRepresentable? {
                val fileName = image.name
                val bytes = runCatching {
                    Res.readBytes("drawable/$fileName")
                }.getOrNull() ?: return null
                return ImageRepresentable.Bytes(bytes)
            }
        }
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
                        requireNotNull(compositionResult).await()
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
            // Keep reserved layout and completion timing while idle (0 FPS).
        } else if (failed || player.composition == null) {
            Image(
                painter = painterResource(MaidDesktopAssets.staticDrawable(animation)),
                contentDescription = "蓝雪女仆",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = rememberLottiePainter(
                    composition = player.composition,
                    progress = { player.progress },
                    assetsManager = assetsManager
                ),
                contentDescription = "蓝雪女仆",
                modifier = Modifier.fillMaxSize().semantics { contentDescription = "蓝雪女仆" }
            )
        }
    }
}
