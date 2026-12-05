package com.android.purebilibili.feature.home

import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.channels.Channel

enum class HomeScrollRequest {
    SCROLL_TO_TOP,
    SCROLL_TO_TOP_OR_REFRESH,
    SCROLL_TO_TOP_AND_REFRESH,
}

// 首页只有一个可见消费者；Channel 保证底栏重选/双击事件不会在暂停采集时丢失。
val LocalHomeScrollChannel = compositionLocalOf<Channel<HomeScrollRequest>?> { null }
