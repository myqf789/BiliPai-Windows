package com.android.purebilibili.feature.audio.bgm

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.MediaStore
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun launchBgmMediaSearchOrCopy(
    context: PlatformContext,
    title: String,
    artist: String,
    album: String,
    fallbackCopy: (String) -> Unit,
) {
    val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
        putExtra(SearchManager.QUERY, title)
        putExtra(MediaStore.EXTRA_MEDIA_TITLE, title)
        putExtra(MediaStore.EXTRA_MEDIA_ARTIST, artist)
        putExtra(MediaStore.EXTRA_MEDIA_ALBUM, album)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        fallbackCopy(title)
    }
}
