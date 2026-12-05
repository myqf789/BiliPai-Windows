package com.android.purebilibili.core.ui.wallpaper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.android.purebilibili.feature.home.isStaticHomeWallpaperUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

/** Legacy imports use .img; inspect file headers on Desktop before admitting them to static glass. */
@Composable
actual fun rememberIsStaticWallpaper(uri: String): Boolean {
    val needsMetadata = uri.substringBefore('?').substringAfterLast('.').equals("img", ignoreCase = true)
    val result by produceState(
        initialValue = !needsMetadata && isStaticHomeWallpaperUri(uri),
        key1 = uri,
    ) {
        value = if (!needsMetadata) isStaticHomeWallpaperUri(uri) else withContext(Dispatchers.IO) {
            try {
                val file = runCatching {
                    if (uri.startsWith("file:", ignoreCase = true)) File(URI(uri)) else File(uri)
                }.getOrNull()
                if (file == null || !file.isFile) {
                    false
                } else {
                    val header = ByteArray(16)
                    val read = file.inputStream().use { it.read(header) }
                    when {
                        read >= 6 && header[0] == 'G'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() -> false
                        read >= 12 &&
                            header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
                            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte() -> false
                        else -> true
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
    }
    return result
}
