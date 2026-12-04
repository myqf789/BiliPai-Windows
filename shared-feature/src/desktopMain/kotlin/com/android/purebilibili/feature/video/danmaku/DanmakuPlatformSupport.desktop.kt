package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.danmaku.engine.PlatformTypeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal actual fun resolveDanmakuTypeface(fontWeight: Int): PlatformTypeface {
    val weight = fontWeight.coerceIn(1, 9) * 100
    return PlatformTypeface(
        familyName = "Microsoft YaHei UI",
        weight = weight,
        isBold = weight >= 700,
    )
}

internal actual fun resolveStatusBarHeightPx(context: PlatformContext): Int = 0

actual suspend fun exportDanmakuToDownloads(
    context: PlatformContext,
    fileNameBase: String,
    format: DanmakuExportFormat,
    content: String,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val safeBase = sanitizeDanmakuExportBase(fileNameBase)
        val fileName = "$safeBase.${format.extension}"
        val dir = File(AppPaths.downloadsDir(context), "Danmaku").apply { mkdirs() }
        val outFile = File(dir, fileName)
        outFile.writeBytes(content.toByteArray(Charsets.UTF_8))
        outFile.absolutePath
    }
}
