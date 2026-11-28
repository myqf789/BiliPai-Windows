package com.android.purebilibili.core.ui.common

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge

fun copyPlainTextToClipboard(
    context: PlatformContext,
    text: String,
    label: String = "BiliPai",
) {
    PlatformShareBridge.copyToClipboard(context = context, label = label, text = text)
}
