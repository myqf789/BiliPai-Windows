package com.android.purebilibili.feature.download

import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.IOException

actual fun requireReadableDownloadTrack(file: File, kind: DownloadAssetKind) {
    val prefix = if (kind == DownloadAssetKind.VIDEO) "video/" else "audio/"
    val extractor = MediaExtractor()
    try {
        file.inputStream().use { input ->
            try {
                extractor.setDataSource(input.fd)
            } catch (error: IOException) {
                throw DownloadTrackIntegrityException(kind, "无法解析媒体文件", error)
            }
        }
        val index = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(prefix) == true
        } ?: throw DownloadTrackIntegrityException(kind, "缺少所需媒体轨")
        extractor.selectTrack(index)
        if (extractor.sampleTrackIndex != index) {
            throw DownloadTrackIntegrityException(kind, "媒体轨没有可读取的采样")
        }
    } finally {
        extractor.release()
    }
}
