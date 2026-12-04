package com.android.purebilibili.feature.video.subtitle

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File
import javax.swing.SwingUtilities

internal actual fun postSubtitleSessionIdle(action: () -> Unit) {
    SwingUtilities.invokeLater(action)
}

actual fun loadSubtitleFontFamily(context: PlatformContext, fileName: String): FontFamily? {
    if (fileName.isBlank() || fileName != File(fileName).name) return null
    val file = File(File(AppPaths.filesDir(context), "subtitle_fonts"), fileName)
    if (!file.isFile) return null
    return runCatching { FontFamily(Font(file)) }.getOrNull()
}

internal actual fun validateSubtitleFontFile(file: File) {
    java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, file)
}
