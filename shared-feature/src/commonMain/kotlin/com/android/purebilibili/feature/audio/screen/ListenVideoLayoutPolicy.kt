package com.android.purebilibili.feature.audio.screen

enum class ListenVideoLayout {
    COMPACT_LIST,
    WIDE_GRID
}

fun resolveListenVideoLayout(widthDp: Int): ListenVideoLayout {
    return if (widthDp >= 600) {
        ListenVideoLayout.WIDE_GRID
    } else {
        ListenVideoLayout.COMPACT_LIST
    }
}
