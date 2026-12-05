package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

actual object AppUpdateDownloadCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateFlow = MutableStateFlow("" to AppUpdateDownloadState())
    @Volatile
    private var activeJob: Job? = null

    actual fun enqueue(
        context: PlatformContext,
        asset: AppUpdateAsset,
        releaseVersion: String,
        expectedSha256: String?,
        mirrorUrl: String?,
    ) {
        if (!mirrorUrl.isNullOrBlank() && !isAppUpdateSha256(expectedSha256)) {
            stateFlow.value = releaseVersion to AppUpdateDownloadState(
                status = AppUpdateDownloadStatus.FAILED,
                errorMessage = "此版本未提供 SHA-256，请使用 GitHub 下载",
                checksumProvided = false,
            )
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            val updateDir = File(AppPaths.cacheDir(context, "app_update")).apply { mkdirs() }
            val outputFile = File(updateDir, sanitizeAppUpdateFileName(asset.name.ifBlank { "BiliPai-update.zip" }))
            val officialPart = File(updateDir, "${outputFile.name}.part")
            val mirrorPart = File(updateDir, "${outputFile.name}.mirror.part")
            val checksumProvided = isAppUpdateSha256(expectedSha256)
            stateFlow.value = releaseVersion to startAppUpdateDownload(asset.sizeBytes).copy(
                checksumProvided = checksumProvided,
            )
            try {
                var usedFallback = false
                val completedPart = if (mirrorUrl.isNullOrBlank()) {
                    downloadToPart(
                        url = asset.downloadUrl,
                        partFile = officialPart,
                        declaredSize = asset.sizeBytes,
                        expectedSha256 = expectedSha256,
                        releaseVersion = releaseVersion,
                        checksumProvided = checksumProvided,
                        usedGitHubFallback = false,
                    )
                    officialPart
                } else {
                    try {
                        downloadToPart(
                            url = mirrorUrl,
                            partFile = mirrorPart,
                            declaredSize = asset.sizeBytes,
                            expectedSha256 = expectedSha256,
                            releaseVersion = releaseVersion,
                            checksumProvided = checksumProvided,
                            usedGitHubFallback = false,
                        )
                        mirrorPart
                    } catch (_: IOException) {
                        currentCoroutineContext().ensureActive()
                        mirrorPart.delete()
                        usedFallback = true
                        downloadToPart(
                            url = asset.downloadUrl,
                            partFile = officialPart,
                            declaredSize = asset.sizeBytes,
                            expectedSha256 = expectedSha256,
                            releaseVersion = releaseVersion,
                            checksumProvided = checksumProvided,
                            usedGitHubFallback = true,
                        )
                        officialPart
                    }
                }
                currentCoroutineContext().ensureActive()
                Files.move(completedPart.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                officialPart.delete()
                mirrorPart.delete()
                stateFlow.value = releaseVersion to completeAppUpdateDownload(
                    current = stateFlow.value.second,
                    filePath = outputFile.absolutePath,
                ).copy(
                    checksumProvided = checksumProvided,
                    usedGitHubFallback = usedFallback,
                )
            } catch (cancelled: CancellationException) {
                officialPart.delete()
                mirrorPart.delete()
                stateFlow.value = releaseVersion to AppUpdateDownloadState(checksumProvided = checksumProvided)
                throw cancelled
            } catch (error: Exception) {
                officialPart.delete()
                mirrorPart.delete()
                stateFlow.value = releaseVersion to failAppUpdateDownload(
                    current = stateFlow.value.second,
                    errorMessage = error.message ?: "更新下载失败",
                ).copy(checksumProvided = checksumProvided)
            }
        }
    }

    actual fun cancel(context: PlatformContext) {
        activeJob?.cancel()
        activeJob = null
        val version = stateFlow.value.first
        stateFlow.value = version to AppUpdateDownloadState()
    }

    actual fun observeState(
        context: PlatformContext,
        releaseVersion: String,
        checksumProvided: Boolean,
    ): Flow<AppUpdateDownloadState> = stateFlow.map { (version, state) ->
        if (version == releaseVersion) state.copy(checksumProvided = checksumProvided)
        else AppUpdateDownloadState(checksumProvided = checksumProvided)
    }.distinctUntilChanged()

    private suspend fun downloadToPart(
        url: String,
        partFile: File,
        declaredSize: Long,
        expectedSha256: String?,
        releaseVersion: String,
        checksumProvided: Boolean,
        usedGitHubFallback: Boolean,
    ) {
        val ctx = currentCoroutineContext()
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "BiliPai-AppUpdate")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("更新下载失败: HTTP $code")
            }
            val totalBytes = declaredSize.takeIf { it > 0L }
                ?: connection.contentLengthLong.takeIf { it > 0L }
                ?: 0L
            var current = startAppUpdateDownload(totalBytes).copy(
                checksumProvided = checksumProvided,
                usedGitHubFallback = usedGitHubFallback,
            )
            stateFlow.value = releaseVersion to current
            var downloaded = 0L
            connection.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buf = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        ctx.ensureActive()
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        current = updateAppUpdateDownloadProgress(current, downloaded).copy(
                            checksumProvided = checksumProvided,
                            usedGitHubFallback = usedGitHubFallback,
                        )
                        stateFlow.value = releaseVersion to current
                    }
                }
            }
            if (downloaded == 0L || (totalBytes > 0L && downloaded != totalBytes)) {
                throw IOException("安装包下载不完整")
            }
            if (!expectedSha256.isNullOrBlank()) {
                val digest = MessageDigest.getInstance("SHA-256")
                partFile.inputStream().use { input ->
                    val buf = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val r = input.read(buf)
                        if (r < 0) break
                        digest.update(buf, 0, r)
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    throw IllegalStateException("安装包 SHA-256 校验失败")
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
