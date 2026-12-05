package com.android.purebilibili.feature.video.share

import android.content.ClipData
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri

internal fun buildVideoShareIntent(payload: VideoSharePayload): Intent {
    return Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, payload.title)
        putExtra(Intent.EXTRA_TEXT, payload.text)
    }
}

internal fun buildTargetedShareIntent(
    payload: VideoSharePayload,
    packageName: String,
    activityClassName: String? = null,
): Intent {
    return buildVideoShareIntent(payload).apply {
        setPackage(packageName)
        if (activityClassName != null) {
            setComponent(ComponentName(packageName, activityClassName))
        }
    }
}

/**
 * 卡片图分享：标题走 EXTRA_TITLE/SUBJECT，正文只带链接便于跳转。
 */
internal fun buildVideoCoverShareIntent(
    payload: VideoSharePayload,
    coverUri: Uri,
    mimeType: String,
    packageName: String? = null,
    activityClassName: String? = null,
    contentResolver: ContentResolver? = null
): Intent {
    return Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, payload.title)
        putExtra(Intent.EXTRA_TITLE, payload.title)
        putExtra(Intent.EXTRA_TEXT, payload.url)
        putExtra(Intent.EXTRA_STREAM, coverUri)
        clipData = ClipData.newUri(contentResolver, payload.title, coverUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        packageName?.let { setPackage(it) }
        if (packageName != null && activityClassName != null) {
            setComponent(ComponentName(packageName, activityClassName))
        }
    }
}
