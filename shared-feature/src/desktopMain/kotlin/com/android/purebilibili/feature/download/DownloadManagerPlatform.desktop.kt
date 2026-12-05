package com.android.purebilibili.feature.download

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.BackgroundTaskHandler
import com.android.purebilibili.core.platform.BackgroundTaskRequest
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.SharedTaskSchedulerBridge
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.video.subtitle.SubtitleDocumentFormat
import com.android.purebilibili.feature.video.subtitle.encodeSubtitleDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.UUID

private const val DESKTOP_DOWNLOAD_WORK_TAG = "bilipai_download_manager_work"
private const val PAYLOAD_TASK_ID = "task_id"
private const val PAYLOAD_WORK_TOKEN = "work_token"
private const val PAYLOAD_RETRY_WAKEUP = "retry_wakeup"

private val desktopExportMutex = Mutex()

internal actual fun platformSafeExternalFilesRoot(context: PlatformContext): File? =
    File(AppPaths.downloadsDir(context)).parentFile

internal actual fun platformResolveManagedFilesRoot(context: PlatformContext): File =
    File(AppPaths.filesDir(context))

internal actual fun platformEnsureDownloadManagerRegistered(context: PlatformContext) {
    val scheduler = SharedTaskSchedulerBridge.default(context)
    scheduler.registerHandler(
        DESKTOP_DOWNLOAD_WORK_TAG,
        BackgroundTaskHandler { request ->
            val taskId = request.payload[PAYLOAD_TASK_ID].orEmpty()
            val workToken = request.payload[PAYLOAD_WORK_TOKEN]
            val retryWakeup = request.payload[PAYLOAD_RETRY_WAKEUP]?.toBoolean() == true
            if (taskId.isBlank()) return@BackgroundTaskHandler Result.failure(IllegalArgumentException("Missing taskId"))
            if (retryWakeup) {
                DownloadManager.makeDownloadRetryReady(taskId, workToken)
                return@BackgroundTaskHandler Result.success(Unit)
            }
            val telemetry = DownloadTelemetry()
            var stage = DownloadStage.FOREGROUND
            var attempt: Int? = null
            val onStage: (DownloadStage) -> Unit = {
                stage = it
                if (stage == DownloadStage.COMPLETE) {
                    telemetry.record(stage, DownloadOutcome.COMPLETED, attempt = attempt)
                }
            }
            try {
                DownloadManager.init(context)
                attempt = DownloadManager.beginWorkerAttempt(taskId, workToken)
                    ?: return@BackgroundTaskHandler Result.success(Unit)
                telemetry.record(DownloadStage.FOREGROUND, DownloadOutcome.STARTED, attempt = attempt)
                DownloadManager.executeDownload(taskId, workToken, onStage)
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                val interrupted = DownloadManager.ownsActiveWork(taskId, workToken)
                if (attempt != null && stage != DownloadStage.COMPLETE) {
                    val task = DownloadManager.tasks.value[taskId]
                    val outcome = when {
                        interrupted -> DownloadOutcome.INTERRUPTED
                        task?.status == DownloadStatus.PAUSED -> DownloadOutcome.PAUSED
                        else -> DownloadOutcome.CANCELLED
                    }
                    telemetry.record(stage, outcome, attempt = attempt)
                }
                if (interrupted) {
                    DownloadManager.finishWorkerAttempt(taskId, workToken, DownloadStatus.PENDING, "下载中断，等待重试")
                }
                throw cancelled
            } catch (error: Exception) {
                if (!DownloadManager.ownsActiveWork(taskId, workToken)) {
                    return@BackgroundTaskHandler Result.failure(error)
                }
                val retry = isRetryableDownloadFailure(error) &&
                    DownloadManager.deferDownloadRetry(taskId, workToken)
                if (!retry && !DownloadManager.ownsActiveWork(taskId, workToken)) {
                    return@BackgroundTaskHandler Result.success(Unit)
                }
                val message = if (retry) "下载遇到网络错误，已安排重试" else (error.message ?: "下载失败")
                PlatformLog.w("DownloadManager", message, error)
                if (!retry) {
                    DownloadManager.finishWorkerAttempt(taskId, workToken, DownloadStatus.FAILED, message)
                }
                telemetry.record(
                    stage,
                    if (retry) DownloadOutcome.RETRY else DownloadOutcome.FAILED,
                    error,
                    attempt = attempt,
                )
                if (retry) Result.success(Unit) else Result.failure(error)
            }
        },
    )
}

internal actual suspend fun platformEnqueueDownloadWork(
    context: PlatformContext,
    taskId: String,
    workToken: String,
    retryDelayMs: Long?,
    replaceRetryWakeup: Boolean,
) {
    platformEnsureDownloadManagerRegistered(context)
    val scheduler = SharedTaskSchedulerBridge.default(context)
    val requestId = if (retryDelayMs == null) taskId else "$taskId:retry:$workToken"
    if (retryDelayMs != null && !replaceRetryWakeup && scheduler.getStatus(requestId) != null) {
        return
    }
    scheduler.enqueue(
        BackgroundTaskRequest(
            id = requestId,
            tag = DESKTOP_DOWNLOAD_WORK_TAG,
            initialDelayMs = retryDelayMs ?: 0L,
            payload = buildMap {
                put(PAYLOAD_TASK_ID, taskId)
                put(PAYLOAD_WORK_TOKEN, workToken)
                put(PAYLOAD_RETRY_WAKEUP, (retryDelayMs != null).toString())
            },
        ),
    )
}

internal actual suspend fun platformCancelDownloadWork(
    context: PlatformContext,
    taskId: String,
) {
    val scheduler = SharedTaskSchedulerBridge.default(context)
    scheduler.cancel(taskId)
}

internal actual suspend fun platformMergeDownloadTracks(
    video: File?,
    audio: File,
    output: File,
    splitAudioOutput: File?,
): Boolean = withContext(Dispatchers.IO) {
    val checkActive = { ensureActive() }
    try {
        if (output.exists() && !output.delete()) throw IOException("无法清理旧的输出文件")
        if (splitAudioOutput != null && splitAudioOutput.exists() && !splitAudioOutput.delete()) {
            throw IOException("无法清理旧的分轨音频文件")
        }
        if (video == null) {
            copyDesktopDownloadFile(audio, output, checkActive)
            return@withContext false
        }
        // Desktop libmpv plays split DASH tracks directly via PlaybackMediaSource.Dash with zero loss,
        // and DownloadSplitArchive exports split-track archives cleanly without an external muxer binary.
        val persistentAudio = requireNotNull(splitAudioOutput) { "缺少分轨音频输出路径" }
        copyDesktopDownloadFile(video, output, checkActive)
        copyDesktopDownloadFile(audio, persistentAudio, checkActive)
        true
    } catch (error: Exception) {
        output.delete()
        splitAudioOutput?.delete()
        if (error is CancellationException) throw error
        throw IllegalStateException("音视频文件整理失败: ${error.message}", error)
    }
}

private fun copyDesktopDownloadFile(source: File, target: File, checkActive: () -> Unit) {
    target.parentFile?.mkdirs()
    source.inputStream().use { input ->
        target.outputStream().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                checkActive()
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) output.write(buffer, 0, read)
            }
        }
    }
}

internal actual suspend fun platformConfigureExportDirectory(
    context: PlatformContext,
    treeUriOrPath: String,
): Boolean = withContext(Dispatchers.IO) {
    val dir = File(treeUriOrPath)
    if (!dir.exists() && !dir.mkdirs()) return@withContext false
    if (!dir.isDirectory || !dir.canWrite()) return@withContext false
    SettingsManager.setDownloadExportTreeUri(context, dir.absolutePath)
    true
}

internal actual fun platformIsExportedFilePresent(
    context: PlatformContext,
    uriOrPath: String,
): Boolean = runCatching { File(uriOrPath).isFile }.getOrDefault(false)

internal actual fun platformDeleteExportedFile(
    context: PlatformContext,
    uriOrPath: String,
) {
    runCatching { File(uriOrPath).delete() }
        .onFailure { PlatformLog.w("DownloadManager", "Failed to delete exported file: $uriOrPath", it) }
}

internal actual suspend fun platformExportToUserSelectedDirectory(
    context: PlatformContext,
    sourceFile: File,
    task: DownloadTask,
    treeUriOrPath: String,
): ExportedDownloadAssets? {
    val exportContext = currentCoroutineContext()
    val telemetry = DownloadTelemetry()
    return runCatching {
        val splitAudioFile = task.localAudioTrackPath?.let { path ->
            File(path).takeIf { it.isFile && it.length() > 0L }
                ?: throw IOException("分轨音频文件缺失，无法导出")
        }
        val rootDir = File(treeUriOrPath)
        if (!rootDir.isDirectory || !rootDir.canWrite()) {
            throw IOException("导出目录不可用")
        }
        val subfolder = resolveExportSubfolderName(task)
        val targetDir = if (subfolder != null) File(rootDir, subfolder).apply { mkdirs() } else rootDir
        val extension = when {
            splitAudioFile != null -> "zip"
            task.isAudioOnly -> "m4a"
            else -> "mp4"
        }
        val baseName = buildStructuredExportBaseName(task)
        val temporary = File(targetDir, ".${UUID.randomUUID()}.$extension")
        var publishedFile: File? = null
        var complete = false
        try {
            if (splitAudioFile == null) {
                copyDesktopDownloadFile(sourceFile, temporary) { exportContext.ensureActive() }
            } else {
                temporary.outputStream().use { output ->
                    writeSplitDownloadArchive(sourceFile, splitAudioFile, output) { exportContext.ensureActive() }
                }
            }
            exportContext.ensureActive()
            val finalFile = desktopExportMutex.withLock {
                val finalName = findAvailableDesktopExportName(targetDir, "$baseName.$extension")
                val target = File(targetDir, finalName)
                if (!temporary.renameTo(target)) {
                    copyDesktopDownloadFile(temporary, target) { exportContext.ensureActive() }
                    temporary.delete()
                }
                target
            }
            publishedFile = finalFile
            exportContext.ensureActive()

            val subtitlePaths = if (task.localSubtitleManifestPath != null) {
                val actualBaseName = finalFile.name.substringBeforeLast('.')
                desktopExportMutex.withLock {
                    exportDesktopSubtitles(targetDir, actualBaseName, task, missingOnly = false, ownedPaths = emptySet())
                }
            } else {
                emptyList()
            }
            complete = true
            ExportedDownloadAssets(
                mediaUri = finalFile.absolutePath,
                isSplitArchive = splitAudioFile != null,
                subtitleUris = subtitlePaths,
                subtitlesComplete = task.localSubtitleManifestPath == null || subtitlePaths.isNotEmpty(),
            )
        } finally {
            if (!complete) {
                temporary.delete()
                publishedFile?.delete()
            }
        }
    }.onSuccess { assets ->
        telemetry.record(
            DownloadStage.EXPORT,
            if (assets.subtitlesComplete) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED,
        )
    }.onFailure { error ->
        if (error is CancellationException) throw error
        telemetry.record(DownloadStage.EXPORT, DownloadOutcome.FAILED, error)
        PlatformLog.w("DownloadManager", "Failed to export to desktop directory", error)
    }.getOrNull()
}

internal actual suspend fun platformSyncExportedSubtitles(
    context: PlatformContext,
    task: DownloadTask,
    missingOnly: Boolean,
    isClaimedByAnotherTask: (taskId: String, uri: String) -> Boolean,
    updateTaskExportedSubtitles: suspend (taskId: String, nextUris: List<String>) -> Boolean,
    rollbackTaskExportedSubtitles: suspend (taskId: String, previousUris: List<String>) -> Unit,
): Boolean {
    val mediaPath = task.exportedFileUri ?: return false
    val mediaFile = File(mediaPath).takeIf { it.isFile } ?: return false
    val targetDir = mediaFile.parentFile ?: return false
    val baseName = mediaFile.name.substringBeforeLast('.')
    val owned = task.exportedSubtitleUris.filterNot { isClaimedByAnotherTask(task.id, it) }.toSet()
    val nextPaths = desktopExportMutex.withLock {
        exportDesktopSubtitles(targetDir, baseName, task, missingOnly = missingOnly, ownedPaths = owned)
    }
    if (nextPaths.isEmpty()) return false
    val updated = updateTaskExportedSubtitles(task.id, nextPaths)
    if (!updated) {
        rollbackTaskExportedSubtitles(task.id, task.exportedSubtitleUris)
        return false
    }
    val nextSet = nextPaths.toSet()
    task.exportedSubtitleUris.forEach { oldPath ->
        if (oldPath !in nextSet && !isClaimedByAnotherTask(task.id, oldPath)) {
            platformDeleteExportedFile(context, oldPath)
        }
    }
    return true
}

private suspend fun exportDesktopSubtitles(
    targetDir: File,
    baseName: String,
    task: DownloadTask,
    missingOnly: Boolean,
    ownedPaths: Set<String>,
): List<String> {
    val exportContext = currentCoroutineContext()
    val localSource = DownloadSubtitleAssetService.readLocalSource(task)
    if (localSource.tracks.size != task.localSubtitlePaths.size || localSource.tracks.isEmpty()) return emptyList()
    val writtenPaths = mutableListOf<String>()
    val assignedNames = mutableSetOf<String>()
    for (track in localSource.tracks) {
        exportContext.ensureActive()
        val cues = localSource.cuesByTrackKey.getValue(track.trackKey)
        val preferredName = buildSafeSubtitleExportDisplayName(
            baseName = baseName,
            languageCode = track.lan,
            isOnlySubtitle = localSource.tracks.size == 1,
        )
        var name = preferredName
        var suffix = 2
        var target = File(targetDir, name)
        while (name in assignedNames || (target.exists() && target.absolutePath !in ownedPaths)) {
            name = "${preferredName.substringBeforeLast('.')} (${suffix++}).${preferredName.substringAfterLast('.')}"
            target = File(targetDir, name)
        }
        assignedNames += name
        if (!(missingOnly && target.isFile)) {
            val content = encodeSubtitleDocument(cues = cues, format = SubtitleDocumentFormat.SRT)
            target.writeText(content, Charsets.UTF_8)
        }
        writtenPaths += target.absolutePath
    }
    return writtenPaths
}

private fun findAvailableDesktopExportName(targetDir: File, displayName: String): String {
    var name = displayName
    var suffix = 2
    while (File(targetDir, name).exists()) {
        name = "${displayName.substringBeforeLast('.')} (${suffix++}).${displayName.substringAfterLast('.')}"
    }
    return name
}

internal actual suspend fun platformSaveImageToGallery(
    context: PlatformContext,
    client: OkHttpClient,
    url: String,
    title: String,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url(url.replace("http://", "https://"))
            .build()
        val bytes = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body.bytes()
        }
        val userHome = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        val galleryDir = if (userHome != null) {
            File(File(userHome, "Pictures"), "BiliPai")
        } else {
            File(AppPaths.cacheDir(context, "pictures"))
        }.apply { mkdirs() }
        val safeTitle = title.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "_").trim().ifBlank { "cover" }.take(120)
        val targetName = findAvailableDesktopExportName(galleryDir, "$safeTitle.jpg")
        File(galleryDir, targetName).writeBytes(bytes)
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        PlatformLog.e("DownloadManager", "Failed to save image", e)
        false
    }
}
