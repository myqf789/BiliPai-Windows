package com.android.purebilibili.core.plugin.skin

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
actual fun UiSkinAnimatedAsset(
    path: String,
    modifier: Modifier,
    size: Dp,
    iterations: Int,
    contentDescription: String?,
) {
    if (path.endsWith(".json", ignoreCase = true)) {
        val jsonText by produceState<String?>(initialValue = null, key1 = path) {
            value = withContext(Dispatchers.IO) {
                runCatching { File(path).readText() }.getOrNull()
            }
        }
        val text = jsonText ?: return
        val animationGate = rememberDecorativeAnimationGate()
        val composition by rememberLottieComposition(LottieCompositionSpec.JsonString(text))
        val resolvedIterations = if (iterations == Int.MAX_VALUE) {
            LottieConstants.IterateForever
        } else {
            iterations
        }
        val progress by animateLottieCompositionAsState(
            composition = composition,
            iterations = resolvedIterations,
            isPlaying = animationGate.active,
            restartOnPlay = false,
        )
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = modifier.size(size).then(animationGate.modifier),
        )
    } else {
        AsyncImage(
            model = File(path),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}
