// Migrated from :app to :shared-feature jvmCommonMain
package com.android.purebilibili.feature.download

import java.io.File
import java.io.IOException
import java.security.MessageDigest

class DownloadTrackIntegrityException(
    kind: DownloadAssetKind,
    reason: String,
    cause: Throwable? = null,
) : IOException("${if (kind == DownloadAssetKind.VIDEO) "视频" else "音频"}轨校验失败：$reason", cause)

data class VerifiedDownloadTrack(
    val totalBytes: Long,
    val segmentCount: Int,
    val sha256: String,
)

fun verifyDownloadTrackDigest(
    file: File,
    kind: DownloadAssetKind,
    expectedBytes: Long,
    expectedSha256: String?,
    ensureActive: () -> Unit,
): String {
    if (expectedBytes <= 0L || file.length() != expectedBytes) {
        throw DownloadTrackIntegrityException(kind, "文件大小不符")
    }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
    if (expectedSha256 != null && sha256 != expectedSha256) {
        throw DownloadTrackIntegrityException(kind, "已下载文件内容发生变化")
    }
    return sha256
}

expect fun requireReadableDownloadTrack(file: File, kind: DownloadAssetKind)
