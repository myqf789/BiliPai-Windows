package com.android.purebilibili.feature.audio.bgm

import com.android.purebilibili.core.platform.PlatformContext

internal actual fun launchBgmMediaSearchOrCopy(
    context: PlatformContext,
    title: String,
    artist: String,
    album: String,
    fallbackCopy: (String) -> Unit,
) {
    fallbackCopy(title)
}
