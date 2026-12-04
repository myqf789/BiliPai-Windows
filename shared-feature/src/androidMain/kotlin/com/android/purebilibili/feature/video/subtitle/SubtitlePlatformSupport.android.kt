package com.android.purebilibili.feature.video.subtitle

import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val subtitleMainHandler by lazy { Handler(Looper.getMainLooper()) }

internal actual fun postSubtitleSessionIdle(action: () -> Unit) {
    subtitleMainHandler.post(action)
}

actual fun loadSubtitleFontFamily(context: PlatformContext, fileName: String): FontFamily? {
    if (fileName.isBlank() || fileName != File(fileName).name) return null
    val file = File(File(context.appScopeContext().filesDir, "subtitle_fonts"), fileName)
    if (!file.isFile) return null
    return runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull()
}

internal actual fun validateSubtitleFontFile(file: File) {
    Typeface.createFromFile(file)
}

/** Android SAF URI convenience wrapper preserving existing `:app` call sites. */
suspend fun importSubtitleFont(context: PlatformContext, uri: Uri): Pair<String, String> =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "无法读取字体文件" }
            importSubtitleFontStream(context, name, input)
        }
    }
