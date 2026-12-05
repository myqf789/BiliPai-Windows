package com.android.purebilibili.feature.video

import android.content.Context
import android.content.Intent
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.video.player.MiniPlayerManager

actual object VideoActivityLauncher {
    fun buildAdjacentVideoWindowIntent(
        context: Context,
        request: VideoOpenRequest,
    ): Intent {
        val videoActivityClass = Class.forName("com.android.purebilibili.feature.video.VideoActivity")
        return Intent(context, videoActivityClass)
            .putExtras(request.toBundle())
            .addFlags(
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
            )
    }

    actual fun openInAdjacentWindow(
        context: PlatformContext,
        bvid: String,
        cid: Long,
        title: String,
        coverUrl: String,
    ): Boolean {
        val trimmedBvid = bvid.trim()
        if (trimmedBvid.isEmpty()) return false
        val intent = buildAdjacentVideoWindowIntent(
            context = context,
            request = VideoOpenRequest(
                bvid = trimmedBvid,
                cid = cid,
                title = title,
                coverUrl = coverUrl,
            ),
        )
        MiniPlayerManager.getInstance(context).apply {
            haltForeignPlaybackForIncomingVideo(trimmedBvid)
            exitMiniMode(animate = false)
        }
        context.startActivity(intent)
        return true
    }
}
