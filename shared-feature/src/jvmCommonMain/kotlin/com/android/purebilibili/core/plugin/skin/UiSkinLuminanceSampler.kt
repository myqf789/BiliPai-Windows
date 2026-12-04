package com.android.purebilibili.core.plugin.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

expect object UiSkinLuminanceSampler {
    fun sampleRegionLuminanceSync(
        filePath: String,
        topFraction: Float = 0f,
        bottomFraction: Float = 1f,
    ): Float?
}

@Composable
fun rememberSkinRegionLuminance(
    filePath: String?,
    topFraction: Float = 0f,
    bottomFraction: Float = 1f,
): State<Float?> {
    return produceState<Float?>(
        initialValue = null,
        key1 = filePath,
        key2 = topFraction,
        key3 = bottomFraction,
    ) {
        if (filePath.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            UiSkinLuminanceSampler.sampleRegionLuminanceSync(
                filePath = filePath,
                topFraction = topFraction,
                bottomFraction = bottomFraction,
            )
        }
    }
}
