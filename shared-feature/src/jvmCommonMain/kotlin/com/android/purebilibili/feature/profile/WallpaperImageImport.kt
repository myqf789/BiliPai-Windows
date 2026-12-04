package com.android.purebilibili.feature.profile

import java.io.File
import java.io.IOException
import java.io.InputStream

internal fun copyWallpaperImage(
    destinationDirectory: File,
    openSource: () -> InputStream?,
    validateImage: (File) -> Boolean,
): File {
    if (!destinationDirectory.isDirectory && !destinationDirectory.mkdirs()) {
        throw IOException("无法创建壁纸目录")
    }
    val destination = File.createTempFile("wallpaper_", ".img", destinationDirectory)
    try {
        val source = openSource() ?: throw IOException("无法读取所选图片，请重新从相册选择")
        source.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        if (destination.length() == 0L || !validateImage(destination)) {
            throw IOException("图片为空、已损坏或格式不受支持，请选择其他图片")
        }
        return destination
    } catch (error: Throwable) {
        destination.delete()
        throw error
    }
}
