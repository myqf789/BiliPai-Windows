package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge

expect fun renderSponsorBlockInsightSharePng(summary: SponsorBlockInsightSummary): ByteArray?

internal fun shareSponsorBlockInsightImage(
    context: PlatformContext = AppRuntimeContext.require(),
    summary: SponsorBlockInsightSummary,
) {
    val bytes = runCatching { renderSponsorBlockInsightSharePng(summary) }.getOrNull()
    if (bytes == null || bytes.isEmpty()) {
        PlatformToastBridge.show(context, "分享图片生成失败")
        return
    }
    val shared = PlatformShareBridge.shareImageBytes(
        context = context,
        imageBytes = bytes,
        fileName = "sponsor_block_insight.png",
        title = "分享空降助手统计",
    )
    if (!shared) {
        PlatformToastBridge.show(context, "未找到可用的图片分享方式")
    }
}
