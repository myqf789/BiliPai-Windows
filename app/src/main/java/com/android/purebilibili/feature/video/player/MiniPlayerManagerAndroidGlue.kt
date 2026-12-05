package com.android.purebilibili.feature.video.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.purebilibili.EXTRA_OPEN_ACTIVE_PLAYBACK
import com.android.purebilibili.MainActivity
import com.android.purebilibili.R
import com.android.purebilibili.core.store.normalizeAppIconKey

/**
 * Android `:app`-scoped resource & `MainActivity` routing glue kept in `:app`
 * while `MiniPlayerManager` lives in `:shared-feature` (`androidMain`).
 */
internal fun resolveNotificationIconRes(iconKey: String): Int =
    resolveNotificationSmallIconRes(iconKey)

internal fun resolveActivePlaybackLaunchIntent(
    context: Context,
    bvid: String?,
): Intent {
    return Intent(context, MainActivity::class.java).apply {
        bvid?.takeIf { it.isNotBlank() }?.let { activeBvid ->
            action = Intent.ACTION_VIEW
            data = Uri.parse("https://www.bilibili.com/video/$activeBvid")
        }
        putExtra(EXTRA_OPEN_ACTIVE_PLAYBACK, true)
        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

internal fun resolveNotificationSmallIconRes(iconKey: String): Int {
    val normalizedKey = normalizeAppIconKey(iconKey)
    return when (normalizedKey) {
        "icon_blue_snow_maid" -> R.mipmap.ic_launcher_blue_snow_maid_monochrome
        "icon_blue_snow_maid_front" -> R.mipmap.ic_launcher_blue_snow_maid_front_monochrome
        "icon_bilipai" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_bilipai_pink" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_bilipai_white" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_bilipai_theme" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_bilipai_monet" -> R.mipmap.ic_launcher_bilipai_monet_foreground
        "icon_3d" -> R.drawable.ic_launcher_play_window_monochrome
        else -> R.mipmap.ic_launcher_blue_snow_maid_monochrome
    }
}
