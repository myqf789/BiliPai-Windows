package com.android.purebilibili.core.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

@Composable
actual fun LottieAnimation(
    url: String,
    modifier: Modifier,
    size: Dp,
    iterations: Int,
    autoPlay: Boolean,
) {
    val animationGate = rememberDecorativeAnimationGate()
    val resolvedIterations = if (iterations == LOTTIE_ITERATE_FOREVER) {
        LottieConstants.IterateForever
    } else {
        iterations
    }
    val composition by rememberLottieComposition(
        spec = LottieCompositionSpec.Url(url),
    )
    val progressState = animateLottieCompositionAsState(
        composition = composition,
        iterations = resolvedIterations,
        isPlaying = autoPlay && animationGate.active,
        restartOnPlay = false,
    )
    com.airbnb.lottie.compose.LottieAnimation(
        composition = composition,
        progress = { progressState.value },
        modifier = modifier.size(size).then(animationGate.modifier),
    )
}

@Composable
actual fun SuccessAnimation(
    modifier: Modifier,
    size: Dp,
    onFinished: () -> Unit,
) {
    val animationGate = rememberDecorativeAnimationGate()
    var finished by remember { mutableStateOf(false) }
    val latestOnFinished by rememberUpdatedState(onFinished)

    val composition by rememberLottieComposition(
        spec = LottieCompositionSpec.Url(LottieUrls.SUCCESS),
    )
    val progressState = animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = animationGate.active,
        restartOnPlay = false,
    )

    LaunchedEffect(progressState, animationGate.active) {
        if (!animationGate.active) return@LaunchedEffect
        snapshotFlow { progressState.value }.collect { value ->
            if (value == 1f && !finished) {
                finished = true
                latestOnFinished()
            }
        }
    }

    com.airbnb.lottie.compose.LottieAnimation(
        composition = composition,
        progress = { progressState.value },
        modifier = modifier.size(size).then(animationGate.modifier),
    )
}
