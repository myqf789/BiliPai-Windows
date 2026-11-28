package com.android.purebilibili.core.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformInputSource
import java.awt.Font as AwtFont
import java.io.File

private const val APP_FONT_DIR_DESKTOP = "fonts"

actual fun cachedStoredAppFontFamily(fileName: String): FontFamily? = cachedStoredAppFontFamilyJvm(fileName)

actual fun loadStoredAppFontFamily(context: PlatformContext, fileName: String): FontFamily? {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty()) return null
    loadedFontFamilies[trimmed]?.let { return it }
    val fontFile = resolveStoredAppFontFile(context, trimmed) ?: return null
    return runCatching {
        val family = FontFamily(
            Font(file = fontFile, weight = FontWeight.Normal, style = FontStyle.Normal),
            Font(file = fontFile, weight = FontWeight.Medium, style = FontStyle.Normal),
            Font(file = fontFile, weight = FontWeight.Bold, style = FontStyle.Normal),
        )
        loadedFontFamilies[trimmed] = family
        family
    }.getOrNull()
}

actual fun importAppFontFromSource(
    context: PlatformContext,
    source: PlatformInputSource,
    displayNameHint: String?,
): ImportedAppFontFile? {
    val displayName = sanitizeAppFontDisplayName(displayNameHint)
    val storedFileName = buildStoredAppFontFileName(displayName)
    val fontDir = File(AppPaths.filesDir(context, APP_FONT_DIR_DESKTOP)).apply { mkdirs() }
    val targetFile = File(fontDir, storedFileName)
    return runCatching {
        val bytes = source.readBytes() ?: return null
        targetFile.writeBytes(bytes)
        if (targetFile.length() <= 0L) {
            targetFile.delete()
            return null
        }
        val awtFont = AwtFont.createFont(AwtFont.TRUETYPE_FONT, targetFile)
        val coversCjk = awtFont.canDisplay('中')
        loadedFontFamilies.remove(storedFileName)
        ImportedAppFontFile(
            fileName = storedFileName,
            displayName = displayName,
            sizeBytes = targetFile.length(),
            coversCjk = coversCjk,
        )
    }.getOrElse {
        targetFile.delete()
        null
    }
}
