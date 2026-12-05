package com.android.purebilibili.feature.download

import com.android.purebilibili.core.platform.PlatformContext
import okhttp3.OkHttpClient
import java.io.File

public data class ExportedDownloadAssets(
    val mediaUri: String,
    val isSplitArchive: Boolean,
    val subtitleUris: List<String>,
    val subtitlesComplete: Boolean,
)

internal expect fun platformSafeExternalFilesRoot(context: PlatformContext): File?

internal expect fun platformResolveManagedFilesRoot(context: PlatformContext): File

internal expect fun platformEnsureDownloadManagerRegistered(context: PlatformContext)

internal expect suspend fun platformEnqueueDownloadWork(
    context: PlatformContext,
    taskId: String,
    workToken: String,
    retryDelayMs: Long? = null,
    replaceRetryWakeup: Boolean = false,
)

internal expect suspend fun platformCancelDownloadWork(
    context: PlatformContext,
    taskId: String,
)

internal expect suspend fun platformMergeDownloadTracks(
    video: File?,
    audio: File,
    output: File,
    splitAudioOutput: File? = null,
): Boolean

internal expect suspend fun platformConfigureExportDirectory(
    context: PlatformContext,
    treeUriOrPath: String,
): Boolean

internal expect fun platformIsExportedFilePresent(
    context: PlatformContext,
    uriOrPath: String,
): Boolean

internal expect fun platformDeleteExportedFile(
    context: PlatformContext,
    uriOrPath: String,
)

internal expect suspend fun platformExportToUserSelectedDirectory(
    context: PlatformContext,
    sourceFile: File,
    task: DownloadTask,
    treeUriOrPath: String,
): ExportedDownloadAssets?

internal expect suspend fun platformSyncExportedSubtitles(
    context: PlatformContext,
    task: DownloadTask,
    missingOnly: Boolean,
    isClaimedByAnotherTask: (taskId: String, uri: String) -> Boolean,
    updateTaskExportedSubtitles: suspend (taskId: String, nextUris: List<String>) -> Boolean,
    rollbackTaskExportedSubtitles: suspend (taskId: String, previousUris: List<String>) -> Unit,
): Boolean

internal expect suspend fun platformSaveImageToGallery(
    context: PlatformContext,
    client: OkHttpClient,
    url: String,
    title: String,
): Boolean
