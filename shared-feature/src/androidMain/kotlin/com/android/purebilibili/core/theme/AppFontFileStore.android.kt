package com.android.purebilibili.core.theme

import android.content.Context
import android.database.Cursor
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformInputSource
import java.io.File

private const val APP_FONT_DIR_ANDROID = "fonts"

fun interface AppFontGlyphProbe {
    fun coversCjk(typeface: Typeface): Boolean
}

private val DefaultAppFontGlyphProbe = AppFontGlyphProbe { typeface ->
    val paint = android.graphics.Paint()
    paint.typeface = typeface
    "中".let { sample -> paint.hasGlyph(sample) }
}

@OptIn(ExperimentalTextApi::class)
actual fun cachedStoredAppFontFamily(fileName: String): FontFamily? = cachedStoredAppFontFamilyJvm(fileName)

@OptIn(ExperimentalTextApi::class)
actual fun loadStoredAppFontFamily(context: PlatformContext, fileName: String): FontFamily? {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty()) return null
    loadedFontFamilies[trimmed]?.let { return it }
    val fontFile = resolveStoredAppFontFile(context, trimmed) ?: return null
    return runCatching {
        val typeface = Typeface.createFromFile(fontFile)
        check(typeface != null) { "Invalid font file" }
        val fonts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            listOf(
                FontWeight.Thin to 100,
                FontWeight.ExtraLight to 200,
                FontWeight.Light to 300,
                FontWeight.Normal to 400,
                FontWeight.Medium to 500,
                FontWeight.SemiBold to 600,
                FontWeight.Bold to 700,
                FontWeight.ExtraBold to 800,
                FontWeight.Black to 900,
            ).map { (fontWeight, axisValue) ->
                Font(
                    file = fontFile,
                    weight = fontWeight,
                    style = FontStyle.Normal,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(axisValue),
                    ),
                )
            }
        } else {
            emptyList()
        }
        val family = if (fonts.isNotEmpty()) {
            FontFamily(fonts)
        } else {
            FontFamily(
                Font(
                    file = fontFile,
                    weight = FontWeight.Normal,
                    style = FontStyle.Normal,
                )
            )
        }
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
    val fontDir = File(AppPaths.filesDir(context, APP_FONT_DIR_ANDROID)).apply { mkdirs() }
    val targetFile = File(fontDir, storedFileName)
    return runCatching {
        val bytes = source.readBytes() ?: return null
        targetFile.writeBytes(bytes)
        if (targetFile.length() <= 0L) {
            targetFile.delete()
            return null
        }
        val typeface = Typeface.createFromFile(targetFile)
        val coversCjk = DefaultAppFontGlyphProbe.coversCjk(typeface)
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

fun importAppFontFromUri(
    context: Context,
    uri: Uri,
    glyphProbe: AppFontGlyphProbe = DefaultAppFontGlyphProbe,
): ImportedAppFontFile? {
    val displayName = sanitizeAppFontDisplayName(queryDisplayName(context, uri) ?: uri.lastPathSegment)
    val storedFileName = buildStoredAppFontFileName(displayName)
    val fontDir = File(AppPaths.filesDir(context, APP_FONT_DIR_ANDROID)).apply { mkdirs() }
    val targetFile = File(fontDir, storedFileName)
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        if (targetFile.length() <= 0L) {
            targetFile.delete()
            return null
        }
        val typeface = Typeface.createFromFile(targetFile)
        val coversCjk = glyphProbe.coversCjk(typeface)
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

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor: Cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}
