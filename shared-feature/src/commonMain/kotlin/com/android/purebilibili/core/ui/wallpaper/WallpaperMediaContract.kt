package com.android.purebilibili.core.ui.wallpaper

fun isVideoWallpaper(uri: String): Boolean =
    uri.substringBefore('?').substringBefore('#').substringAfterLast('.').lowercase() in
        setOf("mp4", "m4v", "webm", "mkv", "mov", "3gp", "video")

enum class WallpaperMediaLoadState { LOADING, READY, ERROR }
