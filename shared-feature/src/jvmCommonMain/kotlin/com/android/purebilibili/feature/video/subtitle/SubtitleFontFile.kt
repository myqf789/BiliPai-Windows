package com.android.purebilibili.feature.video.subtitle

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID

private const val MAX_SUBTITLE_FONT_BYTES = 32L * 1024 * 1024

internal expect fun validateSubtitleFontFile(file: File)

/** 字幕使用独立目录，校验成功后才发布文件，导入失败保留原字体。 */
suspend fun importSubtitleFontStream(
    context: PlatformContext,
    displayName: String,
    input: InputStream,
): Pair<String, String> = withContext(Dispatchers.IO) {
    val extension = displayName.substringAfterLast('.', "").lowercase()
    require(extension in setOf("ttf", "otf", "ttc")) { "请选择 TTF、OTF 或 TTC 字体文件" }
    val directory = File(AppPaths.filesDir(context), "subtitle_fonts").apply { mkdirs() }
    val temporary = File.createTempFile("import-", ".tmp", directory)
    try {
        temporary.outputStream().use { output ->
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_SUBTITLE_FONT_BYTES) { "字体文件不能超过 32 MB" }
                output.write(buffer, 0, count)
            }
            require(total > 0) { "字体文件为空" }
        }
        validateSubtitleFontFile(temporary)
        val target = File(directory, "${UUID.randomUUID()}.$extension")
        check(temporary.renameTo(target)) { "无法保存字幕字体" }
        target.name to displayName
    } finally {
        temporary.delete()
    }
}
