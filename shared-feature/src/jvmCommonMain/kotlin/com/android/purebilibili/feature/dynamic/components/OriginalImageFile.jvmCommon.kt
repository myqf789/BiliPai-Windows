package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.plugin.feed.PublicContentImageLoader
import com.android.purebilibili.core.plugin.feed.downloadPublicContentToFile
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 原始字节先落盘，预览、分区解码和保存都不需要整图驻留内存。操作结束或取消时删除临时文件。 */
internal suspend fun <T> withOriginalImageFile(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
    block: suspend (File) -> T,
): T = withContext(Dispatchers.IO) {
    val url = normalizeImageUrl(imageUrl)
    require(url.isNotBlank())
    val loader = if (publicContent) {
        PublicContentImageLoader.get(context)
    } else {
        defaultDynamicCoilImageLoader(context)
    }
    // 复用普通预览已经下载的原始文件，长图放大与保存无需重复下载。
    loader.diskCache?.openSnapshot(url)?.use { snapshot ->
        return@withContext block(snapshot.data.toFile())
    }
    val cacheDir = File(AppPaths.cacheDir(context, "original_image")).apply { mkdirs() }
    val file = File.createTempFile("original_image_", ".bin", cacheDir)
    try {
        when {
            url.startsWith("file://") || url.startsWith("content://") -> {
                val source = PlatformUriInputResolver.resolve(context, url) ?: error("无法打开图片")
                val bytes = source.readBytes() ?: error("无法读取图片")
                file.writeBytes(bytes)
            }
            publicContent -> downloadPublicContentToFile(url, file)
            else -> {
                val connection = URL(url).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 30_000
                    connection.setRequestProperty("Referer", "https://www.bilibili.com/")
                    check(connection.responseCode in 200..299) { "图片请求失败：${connection.responseCode}" }
                    connection.inputStream.use { input ->
                        file.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            }
        }
        currentCoroutineContext().ensureActive()
        check(file.length() > 0L) { "图片文件为空" }
        block(file)
    } finally {
        file.delete()
    }
}

internal fun originalImageMimeType(file: File): String =
    originalImageMimeTypeFromPath(file.absolutePath)
