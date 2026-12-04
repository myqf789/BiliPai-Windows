package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.PlatformContext

expect suspend fun exportDanmakuToDownloads(
    context: PlatformContext,
    fileNameBase: String,
    format: DanmakuExportFormat,
    content: String,
): Result<String>
