package com.android.purebilibili.feature.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.video.subtitle.SubtitleDocumentFormat
import com.android.purebilibili.feature.video.subtitle.encodeSubtitleDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Registers Android-only WorkManager, Media3/MediaMuxer track muxing, SAF DocumentFile export,
 * and download telemetry delegates into `:shared-feature`'s `AndroidDownloadManagerBridge`.
 */
object AndroidDownloadManagerRegistrar {
    private val safPublishMutex = Mutex()

    @JvmStatic
    fun register() {
        DownloadWorker.ensureAndroidTelemetryHooks()
        AndroidDownloadManagerBridge.enqueueWork = { context, taskId, workToken, retryDelayMs, replaceRetryWakeup ->
            DownloadWorker.enqueue(
                context = context,
                taskId = taskId,
                workToken = workToken,
                retryDelayMs = retryDelayMs,
                replaceRetryWakeup = replaceRetryWakeup,
            )
        }
        AndroidDownloadManagerBridge.cancelWork = { context, taskId ->
            DownloadWorker.cancel(context, taskId)
        }
        AndroidDownloadManagerBridge.mergeTracks = { video, audio, output, splitAudioOutput ->
            mergeDownloadTracks(video, audio, output, splitAudioOutput)
        }
        AndroidDownloadManagerBridge.exportDelegate = SafExportDelegate
    }

    private object SafExportDelegate : AndroidDownloadExportDelegate {
        override suspend fun configureExportDirectory(context: PlatformContext, uriString: String): Boolean =
            withContext(Dispatchers.IO) {
                val uri = Uri.parse(uriString)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (_: SecurityException) {
                    return@withContext false
                }
                SettingsManager.setDownloadExportTreeUri(context, uri.toString())
                true
            }

        override fun isExportedFilePresent(context: PlatformContext, uri: String): Boolean =
            DocumentFile.fromSingleUri(context, Uri.parse(uri))?.isFile == true

        override fun deleteExportedFile(context: PlatformContext, uri: String) {
            runCatching {
                DocumentFile.fromSingleUri(context, Uri.parse(uri))?.delete()
            }.onFailure { e ->
                Logger.w("DownloadManager", "⚠️ Failed to delete exported file: $uri", e)
            }
        }

        override suspend fun exportToUserSelectedDirectory(
            context: PlatformContext,
            sourceFile: File,
            task: DownloadTask,
            treeUriString: String,
        ): ExportedDownloadAssets? {
            val exportContext = currentCoroutineContext()
            val telemetry = DownloadTelemetry()
            val treeUri = Uri.parse(treeUriString)
            return runCatching {
                val splitAudioFile = task.localAudioTrackPath?.let { path ->
                    File(path).takeIf { it.isFile && it.length() > 0L }
                        ?: throw IOException("分轨音频文件缺失，无法导出")
                }
                val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
                    ?: throw IOException("导出目录不可用")
                val targetDir = safPublishMutex.withLock { resolveSafTargetDirectory(treeDoc, task) }
                val (extension, mimeType) = when {
                    splitAudioFile != null -> "zip" to "application/zip"
                    task.isAudioOnly -> "m4a" to "audio/mp4"
                    else -> "mp4" to "video/mp4"
                }
                val baseName = buildStructuredExportBaseName(task)
                suspend fun writeMedia(target: DocumentFile) {
                    if (splitAudioFile == null) {
                        copyToSafExport(context, sourceFile, target)
                    } else {
                        val output = context.contentResolver.openOutputStream(target.uri, "w")
                            ?: throw IOException("无法打开导出文件")
                        writeSplitDownloadArchive(sourceFile, splitAudioFile, output) { exportContext.ensureActive() }
                    }
                }
                val temporary = targetDir.createFile(mimeType, ".${UUID.randomUUID()}.$extension")
                    ?: throw IOException("无法创建导出文件")
                var media = temporary
                var complete = false
                try {
                    writeMedia(temporary)
                    exportContext.ensureActive()
                    safPublishMutex.withLock {
                        val displayName = findAvailableExportName(targetDir, "$baseName.$extension")
                        if (!temporary.renameTo(displayName)) {
                            media = targetDir.createFile(mimeType, displayName)
                                ?: throw IOException("无法发布导出文件")
                        }
                    }
                    if (media !== temporary) writeMedia(media)
                    exportContext.ensureActive()

                    val subtitles = if (task.localSubtitleManifestPath != null) {
                        val actualBaseName = media.name?.substringBeforeLast('.') ?: throw IOException("无法读取导出文件名")
                        safPublishMutex.withLock {
                            exportSubtitlesToDirectory(
                                context,
                                targetDir,
                                actualBaseName,
                                task,
                                missingOnly = false,
                                ownedUris = emptySet(),
                            )
                        }
                    } else {
                        null
                    }
                    subtitles?.commit()
                    complete = true
                    ExportedDownloadAssets(
                        mediaUri = media.uri.toString(),
                        isSplitArchive = splitAudioFile != null,
                        subtitleUris = subtitles?.uris.orEmpty(),
                        subtitlesComplete = subtitles != null || task.localSubtitleManifestPath == null,
                    )
                } finally {
                    if (!complete) media.delete()
                    if (media !== temporary) temporary.delete()
                }
            }.onSuccess { assets ->
                telemetry.record(
                    DownloadStage.EXPORT,
                    if (assets.subtitlesComplete) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED,
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                telemetry.record(DownloadStage.EXPORT, DownloadOutcome.FAILED, error)
                Logger.w("DownloadManager", "Failed to export to SAF directory", error)
            }.getOrNull()
        }

        override suspend fun syncExportedSubtitles(
            context: PlatformContext,
            task: DownloadTask,
            missingOnly: Boolean,
            isClaimedByAnotherTask: (taskId: String, uri: String) -> Boolean,
            updateTaskExportedSubtitles: suspend (taskId: String, nextUris: List<String>) -> Boolean,
            rollbackTaskExportedSubtitles: suspend (taskId: String, previousUris: List<String>) -> Unit,
        ): Boolean = withContext(kotlinx.coroutines.NonCancellable) {
            try {
                val exportedMediaUri = task.exportedFileUri?.takeIf { task.hasCompleteExport } ?: return@withContext false
                if (isClaimedByAnotherTask(task.id, exportedMediaUri)) return@withContext false
                val mediaUri = Uri.parse(exportedMediaUri)
                val media = DocumentFile.fromSingleUri(context, mediaUri) ?: return@withContext false
                val mediaName = media.name ?: return@withContext false
                val targetDir = resolveExportedMediaDirectory(context, task, mediaUri) ?: return@withContext false
                val previousUris = task.exportedSubtitleUris
                val ownedUris = previousUris.filterNot { isClaimedByAnotherTask(task.id, it) }.toSet()
                safPublishMutex.withLock subtitleExport@{
                    val subtitles = exportSubtitlesToDirectory(
                        context = context,
                        targetDir = targetDir,
                        baseName = mediaName.substringBeforeLast('.'),
                        task = task,
                        missingOnly = missingOnly,
                        ownedUris = ownedUris,
                    ) ?: return@subtitleExport false
                    val nextUris = subtitles.uris
                    if (nextUris != previousUris) {
                        val updated = updateTaskExportedSubtitles(task.id, nextUris)
                        if (!updated) {
                            rollbackTaskExportedSubtitles(task.id, previousUris)
                            subtitles.rollback()
                            return@subtitleExport false
                        }
                    }
                    subtitles.commit()
                    previousUris.forEach { oldUri ->
                        if (oldUri !in nextUris && !isClaimedByAnotherTask(task.id, oldUri)) {
                            deleteExportedFile(context, oldUri)
                        }
                    }
                    true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Logger.w("DownloadManager", "Failed to sync exported subtitles", error)
                false
            }
        }

        private fun resolveSafTargetDirectory(treeDoc: DocumentFile, task: DownloadTask): DocumentFile {
            val subfolder = resolveExportSubfolderName(task) ?: return treeDoc
            return treeDoc.findFile(subfolder)?.takeIf { it.isDirectory }
                ?: treeDoc.createDirectory(subfolder)
                ?: treeDoc
        }

        private fun resolveExportedMediaDirectory(context: Context, task: DownloadTask, mediaUri: Uri): DocumentFile? {
            if (!DocumentsContract.isTreeUri(mediaUri)) return null
            // The media URI retains the original tree grant even after the export setting changes.
            val root = DocumentFile.fromTreeUri(context, mediaUri) ?: return null
            val rootChildren = root.listFiles()
            if (rootChildren.any { it.uri == mediaUri }) return root
            val groupName = resolveExportSubfolderName(task)
            val directories = rootChildren.filter { it.isDirectory }
            val group = directories.firstOrNull { it.name == groupName }
            if (group?.listFiles()?.any { it.uri == mediaUri } == true) return group

            // Older exports may predate the current group title. App exports use at most one subfolder.
            val existingSubfolder = directories.firstOrNull { directory ->
                directory !== group && directory.listFiles().any { it.uri == mediaUri }
            }
            if (existingSubfolder != null) return existingSubfolder

            val path = DocumentsContract.findDocumentPath(context.contentResolver, mediaUri)?.path ?: return null
            if (path.size < 2 || path.first() != DocumentsContract.getTreeDocumentId(mediaUri)) return null
            var directory = root
            for (documentId in path.subList(1, path.lastIndex)) {
                directory = directory.listFiles().firstOrNull {
                    it.isDirectory && DocumentsContract.getDocumentId(it.uri) == documentId
                } ?: return null
            }
            return directory.takeIf { it.listFiles().any { file -> file.uri == mediaUri } }
        }

        private suspend fun copyToSafExport(context: Context, source: File, target: DocumentFile) {
            val exportContext = currentCoroutineContext()
            source.inputStream().use { input ->
                val stream = context.contentResolver.openOutputStream(target.uri, "w")
                    ?: throw IOException("无法打开导出文件")
                stream.use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        exportContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
        }

        private fun findAvailableExportName(targetDir: DocumentFile, displayName: String): String {
            var name = displayName
            var suffix = 2
            while (targetDir.findFile(name) != null) {
                name = appendExportNameSuffix(displayName, suffix++)
            }
            return name
        }

        private fun appendExportNameSuffix(displayName: String, suffix: Int): String =
            "${displayName.substringBeforeLast('.')} ($suffix).${displayName.substringAfterLast('.')}"

        private class SafSubtitleWrite(
            val document: DocumentFile,
            private val previous: DocumentFile?,
            private val displayName: String,
        ) {
            fun commit() {
                previous?.delete()
            }

            fun rollback() {
                document.delete()
                if (previous != null && !previous.renameTo(displayName)) {
                    Logger.w("DownloadManager", "Failed to restore subtitle: $displayName")
                }
            }
        }

        private data class ExportedSubtitles(val uris: List<String>, val writes: List<SafSubtitleWrite>) {
            fun commit() = writes.forEach { it.commit() }
            fun rollback() = writes.asReversed().forEach { it.rollback() }
        }

        private suspend fun exportSubtitlesToDirectory(
            context: Context,
            targetDir: DocumentFile,
            baseName: String,
            task: DownloadTask,
            missingOnly: Boolean,
            ownedUris: Set<String>,
        ): ExportedSubtitles? {
            val exportContext = currentCoroutineContext()
            val localSource = DownloadSubtitleAssetService.readLocalSource(task)
            if (localSource.tracks.size != task.localSubtitlePaths.size || localSource.tracks.isEmpty()) return null
            val uris = mutableListOf<String>()
            val writes = mutableListOf<SafSubtitleWrite>()
            val assignedNames = mutableSetOf<String>()
            try {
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
                    var previous = targetDir.findFile(name)
                    while (name in assignedNames || (previous != null && previous.uri.toString() !in ownedUris)) {
                        name = appendExportNameSuffix(preferredName, suffix++)
                        previous = targetDir.findFile(name)
                    }
                    assignedNames += name
                    if (missingOnly && previous != null && previous.isFile) {
                        uris += previous.uri.toString()
                    } else {
                        val content = encodeSubtitleDocument(cues = cues, format = SubtitleDocumentFormat.SRT)
                        val write = writeExportedSubtitle(context, targetDir, name, previous, content)
                        writes += write
                        uris += write.document.uri.toString()
                    }
                }
                exportContext.ensureActive()
                return ExportedSubtitles(uris, writes)
            } catch (error: Exception) {
                writes.asReversed().forEach { it.rollback() }
                if (error is CancellationException) throw error
                Logger.w("DownloadManager", "Failed to export subtitle files", error)
                return null
            }
        }

        private fun writeExportedSubtitle(
            context: Context,
            targetDir: DocumentFile,
            displayName: String,
            previous: DocumentFile?,
            content: String,
        ): SafSubtitleWrite {
            val writeName = if (previous == null) displayName else ".${UUID.randomUUID()}.srt"
            val document = targetDir.createFile("application/x-subrip", writeName)
                ?: targetDir.createFile("text/plain", writeName)
                ?: throw IOException("无法创建导出字幕文件")
            var previousMoved = false
            try {
                val stream = context.contentResolver.openOutputStream(document.uri, "w")
                    ?: throw IOException("无法打开导出字幕文件")
                stream.bufferedWriter().use { it.write(content) }
                if (previous != null) {
                    previousMoved = previous.renameTo(".${UUID.randomUUID()}.srt")
                    if (!previousMoved) throw IOException("无法备份导出字幕文件")
                }
                if (document.name != displayName && !document.renameTo(displayName)) {
                    throw IOException("无法发布导出字幕文件")
                }
                return SafSubtitleWrite(document, previous, displayName)
            } catch (error: Exception) {
                SafSubtitleWrite(document, previous.takeIf { previousMoved }, displayName).rollback()
                throw error
            }
        }
    }
}
