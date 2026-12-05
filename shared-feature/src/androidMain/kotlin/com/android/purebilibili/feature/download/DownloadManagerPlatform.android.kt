package com.android.purebilibili.feature.download

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.Volatile

interface AndroidDownloadExportDelegate {
    suspend fun configureExportDirectory(context: PlatformContext, uriString: String): Boolean
    fun isExportedFilePresent(context: PlatformContext, uri: String): Boolean
    fun deleteExportedFile(context: PlatformContext, uri: String)
    suspend fun exportToUserSelectedDirectory(
        context: PlatformContext,
        sourceFile: File,
        task: DownloadTask,
        treeUriString: String,
    ): ExportedDownloadAssets?
    suspend fun syncExportedSubtitles(
        context: PlatformContext,
        task: DownloadTask,
        missingOnly: Boolean,
        isClaimedByAnotherTask: (taskId: String, uri: String) -> Boolean,
        updateTaskExportedSubtitles: suspend (taskId: String, nextUris: List<String>) -> Boolean,
        rollbackTaskExportedSubtitles: suspend (taskId: String, previousUris: List<String>) -> Unit,
    ): Boolean
}

object AndroidDownloadManagerBridge {
    private val autoRegistered = AtomicBoolean(false)

    @Volatile
    var enqueueWork: (suspend (PlatformContext, String, String, Long?, Boolean) -> Unit)? = null

    @Volatile
    var cancelWork: (suspend (PlatformContext, String) -> Unit)? = null

    @Volatile
    var mergeTracks: (suspend (File?, File, File, File?) -> Boolean)? = null

    @Volatile
    var exportDelegate: AndroidDownloadExportDelegate? = null

    fun ensureRegistered() {
        if (enqueueWork != null && exportDelegate != null && mergeTracks != null) return
        if (!autoRegistered.compareAndSet(false, true)) return
        runCatching {
            Class.forName("com.android.purebilibili.feature.download.AndroidDownloadManagerRegistrar")
                .getDeclaredMethod("register")
                .invoke(null)
        }.onFailure { error ->
            PlatformLog.w("DownloadManager", "AndroidDownloadManagerRegistrar auto-register skipped", error)
        }
    }
}

suspend fun DownloadManager.configureExportDirectory(
    context: PlatformContext,
    uri: Uri,
): Boolean = configureExportDirectory(context, uri.toString())

internal actual fun platformSafeExternalFilesRoot(context: PlatformContext): File? =
    runCatching { context.getExternalFilesDir(null) }
        .onFailure { error ->
            PlatformLog.w(
                "DownloadManager",
                "External files dir unavailable, falling back to internal storage",
                error,
            )
        }
        .getOrNull()

internal actual fun platformResolveManagedFilesRoot(context: PlatformContext): File =
    context.filesDir

internal actual fun platformEnsureDownloadManagerRegistered(context: PlatformContext) {
    AndroidDownloadManagerBridge.ensureRegistered()
}

internal actual suspend fun platformEnqueueDownloadWork(
    context: PlatformContext,
    taskId: String,
    workToken: String,
    retryDelayMs: Long?,
    replaceRetryWakeup: Boolean,
) {
    AndroidDownloadManagerBridge.ensureRegistered()
    val handler = checkNotNull(AndroidDownloadManagerBridge.enqueueWork) {
        "AndroidDownloadManagerBridge.enqueueWork is not registered"
    }
    handler(context, taskId, workToken, retryDelayMs, replaceRetryWakeup)
}

internal actual suspend fun platformCancelDownloadWork(
    context: PlatformContext,
    taskId: String,
) {
    AndroidDownloadManagerBridge.ensureRegistered()
    AndroidDownloadManagerBridge.cancelWork?.invoke(context, taskId)
}

internal actual suspend fun platformMergeDownloadTracks(
    video: File?,
    audio: File,
    output: File,
    splitAudioOutput: File?,
): Boolean {
    AndroidDownloadManagerBridge.ensureRegistered()
    val muxer = checkNotNull(AndroidDownloadManagerBridge.mergeTracks) {
        "AndroidDownloadManagerBridge.mergeTracks is not registered"
    }
    return muxer(video, audio, output, splitAudioOutput)
}

internal actual suspend fun platformConfigureExportDirectory(
    context: PlatformContext,
    treeUriOrPath: String,
): Boolean {
    AndroidDownloadManagerBridge.ensureRegistered()
    return AndroidDownloadManagerBridge.exportDelegate?.configureExportDirectory(context, treeUriOrPath) ?: false
}

internal actual fun platformIsExportedFilePresent(
    context: PlatformContext,
    uriOrPath: String,
): Boolean {
    AndroidDownloadManagerBridge.ensureRegistered()
    return AndroidDownloadManagerBridge.exportDelegate?.isExportedFilePresent(context, uriOrPath) ?: false
}

internal actual fun platformDeleteExportedFile(
    context: PlatformContext,
    uriOrPath: String,
) {
    AndroidDownloadManagerBridge.ensureRegistered()
    AndroidDownloadManagerBridge.exportDelegate?.deleteExportedFile(context, uriOrPath)
}

internal actual suspend fun platformExportToUserSelectedDirectory(
    context: PlatformContext,
    sourceFile: File,
    task: DownloadTask,
    treeUriOrPath: String,
): ExportedDownloadAssets? {
    AndroidDownloadManagerBridge.ensureRegistered()
    return AndroidDownloadManagerBridge.exportDelegate?.exportToUserSelectedDirectory(
        context,
        sourceFile,
        task,
        treeUriOrPath,
    )
}

internal actual suspend fun platformSyncExportedSubtitles(
    context: PlatformContext,
    task: DownloadTask,
    missingOnly: Boolean,
    isClaimedByAnotherTask: (taskId: String, uri: String) -> Boolean,
    updateTaskExportedSubtitles: suspend (taskId: String, nextUris: List<String>) -> Boolean,
    rollbackTaskExportedSubtitles: suspend (taskId: String, previousUris: List<String>) -> Unit,
): Boolean {
    AndroidDownloadManagerBridge.ensureRegistered()
    return AndroidDownloadManagerBridge.exportDelegate?.syncExportedSubtitles(
        context = context,
        task = task,
        missingOnly = missingOnly,
        isClaimedByAnotherTask = isClaimedByAnotherTask,
        updateTaskExportedSubtitles = updateTaskExportedSubtitles,
        rollbackTaskExportedSubtitles = rollbackTaskExportedSubtitles,
    ) ?: false
}

internal actual suspend fun platformSaveImageToGallery(
    context: PlatformContext,
    client: OkHttpClient,
    url: String,
    title: String,
): Boolean = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var insertedUri: Uri? = null
    var published = false
    try {
        val request = Request.Builder()
            .url(url.replace("http://", "https://"))
            .build()

        val bytes = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            response.body.bytes()
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$title.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.IS_PENDING, 1)
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        insertedUri = uri

        val outputStream = resolver.openOutputStream(uri)
            ?: throw IOException("Unable to open MediaStore output stream")
        outputStream.use { output ->
            output.write(bytes)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        published = true
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        PlatformLog.e("DownloadManager", "Failed to save image", e)
        false
    } finally {
        if (!published && insertedUri != null) {
            runCatching { resolver.delete(insertedUri, null, null) }
        }
    }
}
