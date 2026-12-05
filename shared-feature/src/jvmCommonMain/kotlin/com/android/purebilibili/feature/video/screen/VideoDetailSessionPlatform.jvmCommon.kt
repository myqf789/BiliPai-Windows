package com.android.purebilibili.feature.video.screen

import java.net.URI

internal actual fun shouldOpenBilibiliCommentUrlInApp(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    if (scheme !in setOf("http", "https", "bili", "bilibili")) return false
    val host = uri.host?.lowercase().orEmpty()
    return host.contains("bilibili.com") || host.contains("b23.tv")
}
