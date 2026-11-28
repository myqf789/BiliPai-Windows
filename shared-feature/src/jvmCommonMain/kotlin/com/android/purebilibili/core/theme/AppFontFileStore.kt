package com.android.purebilibili.core.theme

import androidx.compose.ui.text.font.FontFamily
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformInputSource
import com.android.purebilibili.core.platform.currentEpochMillis
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ImportedAppFontFile(
    val fileName: String,
    val displayName: String,
    val sizeBytes: Long,
    val coversCjk: Boolean = true,
)

private const val APP_FONT_DIR = "fonts"
private val SUPPORTED_FONT_EXTENSIONS = setOf("ttf", "otf", "ttc")
internal val loadedFontFamilies = ConcurrentHashMap<String, FontFamily>()

fun resolveAppFontCoverageNotice(coversCjk: Boolean): String? =
    if (coversCjk) null else "该字体可能缺少中文字符，已回退为系统字体显示中文"

fun sanitizeAppFontDisplayName(name: String?): String {
    val raw = name.orEmpty().trim()
    return raw.ifBlank { "自定义字体" }
}

fun resolveAppFontExtension(displayName: String?): String {
    val ext = displayName
        ?.substringAfterLast('.', "")
        ?.lowercase(Locale.ROOT)
        .orEmpty()
    return if (ext in SUPPORTED_FONT_EXTENSIONS) ext else "ttf"
}

fun buildStoredAppFontFileName(displayName: String?): String {
    val ext = resolveAppFontExtension(displayName)
    return "app_font_${currentEpochMillis()}.$ext"
}

fun resolveStoredAppFontFile(context: PlatformContext, fileName: String): File? {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) return null
    val rootDir = File(AppPaths.filesDir(context, APP_FONT_DIR))
    if (!rootDir.exists()) return null
    val target = File(rootDir, trimmed)
    return target.takeIf { it.isFile && it.length() > 0L }
}

internal fun cachedStoredAppFontFamilyJvm(fileName: String): FontFamily? {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty()) return null
    return loadedFontFamilies[trimmed]
}

expect fun importAppFontFromSource(
    context: PlatformContext,
    source: PlatformInputSource,
    displayNameHint: String? = null,
): ImportedAppFontFile?

fun deleteStoredAppFont(context: PlatformContext, fileName: String) {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty()) return
    loadedFontFamilies.remove(trimmed)
    resolveStoredAppFontFile(context, trimmed)?.delete()
}
