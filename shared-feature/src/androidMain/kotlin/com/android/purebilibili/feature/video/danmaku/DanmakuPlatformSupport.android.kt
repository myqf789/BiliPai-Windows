package com.android.purebilibili.feature.video.danmaku

import android.content.ContentValues
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.danmaku.engine.PlatformTypeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal actual fun resolveDanmakuTypeface(fontWeight: Int): PlatformTypeface {
    val normalizedWeight = fontWeight.coerceIn(1, 9) * 100
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Typeface.create(Typeface.DEFAULT, normalizedWeight, false)
    } else {
        val familyName = when {
            normalizedWeight <= 200 -> "sans-serif-thin"
            normalizedWeight <= 300 -> "sans-serif-light"
            normalizedWeight <= 400 -> "sans-serif"
            normalizedWeight <= 600 -> "sans-serif-medium"
            normalizedWeight <= 700 -> "sans-serif"
            else -> "sans-serif-black"
        }
        val style = if (normalizedWeight == 700) Typeface.BOLD else Typeface.NORMAL
        Typeface.create(familyName, style)
    }
}

internal actual fun resolveStatusBarHeightPx(context: PlatformContext): Int {
    val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resourceId > 0) {
        context.resources.getDimensionPixelSize(resourceId)
    } else {
        (24 * context.resources.displayMetrics.density).toInt()
    }
}

actual suspend fun exportDanmakuToDownloads(
    context: PlatformContext,
    fileNameBase: String,
    format: DanmakuExportFormat,
    content: String,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val safeBase = sanitizeDanmakuExportBase(fileNameBase)
        val fileName = "$safeBase.${format.extension}"
        val bytes = content.toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, format.mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BiliPai/Danmaku")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建下载文件")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("无法写入下载文件")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/BiliPai/Danmaku/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "BiliPai/Danmaku",
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeBytes(bytes)
            outFile.absolutePath
        }
    }
}
