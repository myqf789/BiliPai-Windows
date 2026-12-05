package com.android.purebilibili.feature.dynamic.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal interface LivePhotoPlaybackHandle {
    fun replay()
}

internal fun normalizeLivePhotoVideoUrl(value: String?): String? {
    val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("https://") -> url
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> null
    }
}

@Composable
internal expect fun LivePhotoPlayback(
    videoUrl: String,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    isMuted: Boolean = false,
    onHandleReady: ((LivePhotoPlaybackHandle?) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
)
