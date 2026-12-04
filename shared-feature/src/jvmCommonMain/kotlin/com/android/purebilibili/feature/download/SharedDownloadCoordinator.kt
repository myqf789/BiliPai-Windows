package com.android.purebilibili.feature.download

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.BackgroundTaskHandler
import com.android.purebilibili.core.platform.BackgroundTaskRecord
import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import kotlinx.coroutines.ensureActive
import okhttp3.OkHttpClient
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Multiplatform download coordinator connecting [ResumableAssetDownloader] (`OkHttpClient`
 * Range streaming), [SharedTaskSchedulerBridge] (`BackgroundTaskScheduler`), [AppPaths.downloadsDir]
 * (`data/downloads/` on Desktop), and [requireReadableDownloadTrack] container verification.
 */
class SharedDownloadCoordinator(
    private val context: PlatformContext = AppRuntimeContext.require(),
    client: OkHttpClient = NetworkModule.okHttpClient,
    private val validateTrack: Boolean = true,
) {
    private val downloader = ResumableAssetDownloader(client)
    private val scheduler = SharedTaskSchedulerBridge.default(context)

    companion object {
        const val TASK_TAG_DOWNLOAD = "bilipai_asset_download"
        const val PAYLOAD_URL = "url"
        const val PAYLOAD_FILE_NAME = "fileName"
        const val PAYLOAD_KIND = "kind"
        const val PAYLOAD_EXPECTED_SHA256 = "expectedSha256"
    }

    fun registerSchedulerHandler(
        headersProvider: () -> Map<String, String> = {
            mapOf(
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
                "Referer" to "https://www.bilibili.com/",
            )
        },
        onProgress: (taskId: String, downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> },
    ) {
        scheduler.registerHandler(TASK_TAG_DOWNLOAD, BackgroundTaskHandler { request ->
            runCatching {
                val url = request.payload[PAYLOAD_URL].orEmpty()
                val fileName = request.payload[PAYLOAD_FILE_NAME].orEmpty()
                val kind = runCatching {
                    DownloadAssetKind.valueOf(request.payload[PAYLOAD_KIND] ?: DownloadAssetKind.VIDEO.name)
                }.getOrDefault(DownloadAssetKind.VIDEO)
                val expectedSha = request.payload[PAYLOAD_EXPECTED_SHA256]?.takeIf { it.isNotBlank() }
                downloadAsset(
                    url = url,
                    relativeFileName = fileName,
                    kind = kind,
                    headers = headersProvider(),
                    expectedSha256 = expectedSha,
                    onProgress = { downloaded, total -> onProgress(request.id, downloaded, total) },
                )
                Unit
            }
        })
    }

    suspend fun enqueueAssetDownload(
        taskId: String,
        url: String,
        relativeFileName: String,
        kind: DownloadAssetKind = DownloadAssetKind.VIDEO,
        expectedSha256: String? = null,
    ): BackgroundTaskRecord {
        return scheduler.enqueue(
            BackgroundTaskRequest(
                id = taskId,
                tag = TASK_TAG_DOWNLOAD,
                payload = buildMap {
                    put(PAYLOAD_URL, url)
                    put(PAYLOAD_FILE_NAME, relativeFileName)
                    put(PAYLOAD_KIND, kind.name)
                    if (!expectedSha256.isNullOrBlank()) put(PAYLOAD_EXPECTED_SHA256, expectedSha256)
                },
            ),
        )
    }

    suspend fun downloadAsset(
        url: String,
        relativeFileName: String,
        kind: DownloadAssetKind = DownloadAssetKind.VIDEO,
        headers: Map<String, String> = emptyMap(),
        expectedSha256: String? = null,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): HttpDownloadAssetResult {
        val downloadsRoot = File(AppPaths.downloadsDir(context)).apply { mkdirs() }
        val safeName = relativeFileName.trim().trimStart('/', '\\').ifBlank { "asset.bin" }
        val outputFile = File(downloadsRoot, safeName)
        val execContext = coroutineContext
        val result = downloader.download(
            request = HttpDownloadAssetRequest(
                url = url,
                outputFile = outputFile,
                headers = headers,
            ),
            ensureActive = { execContext.ensureActive() },
            onProgress = onProgress,
        )
        if (validateTrack) {
            requireReadableDownloadTrack(outputFile, kind)
        }
        if (expectedSha256 != null) {
            verifyDownloadTrackDigest(
                file = outputFile,
                kind = kind,
                expectedBytes = result.totalBytes,
                expectedSha256 = expectedSha256,
                ensureActive = { execContext.ensureActive() },
            )
        }
        return result
    }

    fun resolveOutputFile(relativeFileName: String): File {
        val safeName = relativeFileName.trim().trimStart('/', '\\').ifBlank { "asset.bin" }
        return File(AppPaths.downloadsDir(context), safeName)
    }
}
