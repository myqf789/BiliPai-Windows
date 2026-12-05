package com.android.purebilibili.feature.download

import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.isBilibiliMediaHost
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.plugin.rewriteBilivideoHost
import com.android.purebilibili.feature.plugin.isAkamaiCdnUrl
import com.android.purebilibili.data.repository.SubtitleContentRepository
import com.android.purebilibili.feature.video.subtitle.SubtitleDocumentFormat
import com.android.purebilibili.feature.video.subtitle.encodeSubtitleDocument
import kotlinx.coroutines.flow.first
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.PlatformTime
import com.android.purebilibili.core.platform.appScopeContext
import java.net.URI
import com.android.purebilibili.data.model.response.getBestAudio
import com.android.purebilibili.data.model.response.getBestVideo
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.BangumiRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.util.UUID

private const val DEFAULT_MUXER_SAMPLE_BUFFER_SIZE_BYTES = 1024 * 1024

public fun resolveMuxerSampleBufferSize(
    maxInputSizes: List<Int>,
    defaultBytes: Int = DEFAULT_MUXER_SAMPLE_BUFFER_SIZE_BYTES
): Int {
    val advertisedMax = maxInputSizes.filter { it > 0 }.maxOrNull() ?: 0
    return maxOf(defaultBytes, advertisedMax)
}

/**
 *  视频下载管理器
 * 
 * 功能：
 * - 管理下载任务队列
 * - 支持断点续传
 * - 音视频分离下载后合并
 * - 持久化存储下载状态
 */
object DownloadManager {
    
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val client = OkHttpClient.Builder()
        .dns(buildAppDns())
        .protocols(com.android.purebilibili.core.network.NetworkModule.resolveSharedNetworkProtocols())
        .followRedirects(true)
        .addNetworkInterceptor { chain ->
            val request = chain.request()
            val acceptsAccountCookie = request.url.isHttps && isBilibiliMediaHost(request.url.host)
            chain.proceed(if (acceptsAccountCookie) request else request.newBuilder().removeHeader("Cookie").build())
        }
        .build()
    private val assetDownloader = ResumableAssetDownloader(client)
    
    private val initializationMutex = Mutex()
    private val initializationReady = CompletableDeferred<Unit>()
    private val persistenceMutex = Mutex()
    private val schedulingMutex = Mutex()
    private val taskControlMutex = Mutex()
    private val exportPublishMutex = Mutex()
    private val transferLocks = Array(32) { Mutex() }

    private fun transferLock(taskId: String): Mutex = transferLocks[(taskId.hashCode() and Int.MAX_VALUE) % transferLocks.size]
    private var lastPersistedTasks: Map<String, DownloadTask>? = null
    
    // 下载任务状态
    private val _tasks = MutableStateFlow<Map<String, DownloadTask>>(emptyMap())
    val tasks: StateFlow<Map<String, DownloadTask>> = _tasks.asStateFlow()
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()
    
    // 🔧 [移除] downloadJobs 已被 WorkManager 替代
    
    // 下载目录
    @Volatile
    private var downloadDir: File? = null
    private var tasksFile: File? = null
    private var appContext: PlatformContext? = null

    private fun safeExternalFilesRoot(context: PlatformContext): File? =
        platformSafeExternalFilesRoot(context)

    /**
     * 初始化（在 Application / 桌面启动时调用）
     */
    suspend fun init(context: PlatformContext) {
        initializationMutex.withLock {
            if (!initializationReady.isCompleted) {
                withContext(Dispatchers.IO + NonCancellable) {
                    platformEnsureDownloadManagerRegistered(context)
                    appContext = context.appScopeContext()
                    DownloadBandwidthLimiter.bytesPerSecLimitProvider = {
                        appContext
                            ?.let { com.android.purebilibili.core.store.SettingsManager.getDownloadSpeedLimitKbpsSync(it) }
                            ?.takeIf { it > 0 }
                            ?.let { it.toLong() * 1024L }
                            ?: 0L
                    }
                    val initialPath = com.android.purebilibili.core.store.SettingsManager
                        .getDownloadPathSync(context)
                    downloadDir = resolveDownloadDir(context, initialPath)
                    tasksFile = File(platformResolveManagedFilesRoot(context), "download_tasks.json")
                    loadTasks()
                    // 恢复已保存的等待状态，后台调度器保留原有的唤醒请求。
                    for (task in _tasks.value.values.filter { it.isWaitingForRetry }) {
                        enqueueRetryWakeup(task)
                    }
                    _isInitialized.value = true
                    initializationReady.complete(Unit)
                }
            }
        }
        scheduleNextQueuedDownload()
    }

    suspend fun awaitInitialization() {
        initializationReady.await()
    }

    /** Application owns this process-lifetime settings collection. */
    suspend fun observeDownloadPath(context: PlatformContext) {
        initializationReady.await()
        withContext(Dispatchers.IO) {
            com.android.purebilibili.core.store.SettingsManager.getDownloadPath(context)
                .collect { customPath ->
                    downloadDir = resolveDownloadDir(context, customPath)
                }
        }
    }

    /**
     * 获取下载目录
     */
    fun getDownloadDir(): File = downloadDir ?: throw IllegalStateException("DownloadManager not initialized")

    /**
     * 为已缓存任务重新拉取并替换本地弹幕文件。
     * 仅在新弹幕分片写入成功后替换记录并清理多余旧分片，失败时保留原有本地弹幕。
     */
    suspend fun refreshTaskDanmaku(taskId: String): Result<Int> {
        val task = _tasks.value[taskId]
            ?: return Result.failure(IllegalStateException("缓存任务不存在"))
        if (!task.isComplete) {
            return Result.failure(IllegalStateException("请等待视频缓存完成后再更新弹幕"))
        }
        if (task.cid <= 0L) {
            return Result.failure(IllegalStateException("缺少分P标识，无法更新弹幕"))
        }
        val previousSegmentPaths = task.localDanmakuSegmentPaths
        return try {
            val danmakuResult = DownloadDanmakuAssetService.download(
                task = task,
                taskDir = getTaskDir(task.id),
                forceDownload = true,
                updateState = { state ->
                    updateTaskInMemory(task.id) { it.withAssetState(state) }
                },
            )
            if (danmakuResult.segmentPaths.isEmpty()) {
                return Result.failure(IllegalStateException("未获取到弹幕"))
            }
            val nextPathSet = danmakuResult.segmentPaths.toSet()
            previousSegmentPaths.forEach { oldPath ->
                if (oldPath !in nextPathSet) {
                    runCatching { File(oldPath).delete() }
                }
            }
            updateTask(task.id) {
                it.copy(
                    options = it.options.copy(includeDanmaku = true),
                    localDanmakuSegmentPaths = danmakuResult.segmentPaths,
                    localDanmakuMetadataPath = danmakuResult.metadataPath,
                )
            }
            Result.success(danmakuResult.segmentPaths.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateAssetState(task.id, DownloadAssetKind.DANMAKU) {
                it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message ?: "弹幕更新失败")
            }
            Result.failure(e)
        }
    }

    /**
     * 为已缓存任务重新拉取并替换本地字幕文件。
     * 仅在新字幕写入成功后替换记录并清理多余旧文件，失败或无字幕时保留原有本地字幕。
     */
    suspend fun refreshTaskSubtitle(taskId: String): Result<Int> = withContext(Dispatchers.IO) {
        transferLock(taskId).withLock {
            val task = _tasks.value[taskId]
                ?: return@withLock Result.failure(IllegalStateException("缓存任务不存在"))
            if (!task.isComplete) {
                return@withLock Result.failure(IllegalStateException("请等待视频缓存完成后再更新字幕"))
            }
            if (task.isAudioOnly) {
                return@withLock Result.failure(IllegalStateException("纯音频缓存不支持字幕"))
            }
            if (task.bvid.isBlank() || task.cid <= 0L) {
                return@withLock Result.failure(IllegalStateException("缺少视频标识，无法更新字幕"))
            }

            try {
                val taskDir = task.filePath?.let { File(it).parentFile } ?: getTaskDir(taskId)
                val subtitles = DownloadSubtitleAssetService.download(task, taskDir, forceDownload = true)
                if (subtitles.manifestPath == null) {
                    val message = subtitles.state.errorMessage ?: "该视频暂无可用字幕"
                    return@withLock Result.failure(IllegalStateException(message))
                }
                val installed = installLocalSubtitles(task, subtitles, enableSubtitles = true) {
                    it.isComplete && it.createdAt == task.createdAt
                }
                if (!installed) return@withLock Result.failure(IllegalStateException("缓存任务已删除"))

                val context = appContext
                if (context != null && task.exportedFileUri != null) {
                    syncExportedSubtitles(context, subtitles.applyTo(task), missingOnly = false)
                }
                Result.success(subtitles.trackPaths.size)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (task.localSubtitleManifestPath == null) {
                    updateAssetState(taskId, DownloadAssetKind.SUBTITLE) {
                        it.copy(status = DownloadAssetStatus.FAILED, errorMessage = error.message ?: "字幕更新失败")
                    }
                }
                Result.failure(error)
            }
        }
    }

    private suspend fun installLocalSubtitles(
        previous: DownloadTask,
        subtitles: DownloadSubtitleAssetResult,
        enableSubtitles: Boolean = false,
        isCurrent: (DownloadTask) -> Boolean,
    ): Boolean {
        var installed = false
        try {
            currentCoroutineContext().ensureActive()
            return withContext(NonCancellable) {
                installed = updateTaskInMemory(previous.id, checkPersistence = true) { task ->
                    if (isCurrent(task)) {
                        val updated = subtitles.applyTo(task)
                        if (enableSubtitles) updated.copy(options = updated.options.copy(includeSubtitle = true))
                        else updated
                    } else {
                        task
                    }
                }
                if (!installed) return@withContext false
                if (!saveTasks()) {
                    updateTaskInMemory(previous.id) { task ->
                        if (task.localSubtitleManifestPath == subtitles.manifestPath) {
                            task.copy(
                                options = task.options.copy(includeSubtitle = previous.options.includeSubtitle),
                                localSubtitlePaths = previous.localSubtitlePaths,
                                localSubtitleManifestPath = previous.localSubtitleManifestPath,
                                assets = task.assets.filterNot { it.kind == DownloadAssetKind.SUBTITLE },
                            ).let { restored ->
                                previous.assetState(DownloadAssetKind.SUBTITLE)?.let(restored::withAssetState) ?: restored
                            }
                        } else {
                            task
                        }
                    }
                    installed = false
                    throw IOException("无法保存字幕缓存记录")
                }
                DownloadSubtitleAssetService.deleteLocalFiles(
                    previous.localSubtitlePaths,
                    previous.localSubtitleManifestPath,
                )
                true
            }
        } finally {
            if (!installed) {
                DownloadSubtitleAssetService.deleteLocalFiles(subtitles.trackPaths, subtitles.manifestPath)
            }
        }
    }

    /**
     * 添加下载任务
     */
    suspend fun addTask(task: DownloadTask): Boolean {
        val telemetry = DownloadTelemetry()
        initializationReady.await()
        return withTaskControl {
            val newTask = task.copy(status = DownloadStatus.QUEUED, errorMessage = null)
            while (true) {
                val current = _tasks.value
                val existing = current[task.id]
                if (existing != null && existing.status != DownloadStatus.FAILED && existing.status != DownloadStatus.PAUSED) {
                    telemetry.record(DownloadStage.QUEUE, DownloadOutcome.DUPLICATE)
                    return@withTaskControl false
                }
                if (_tasks.compareAndSet(current, current + (task.id to newTask))) break
            }
            saveTasks()
            telemetry.record(DownloadStage.QUEUE, DownloadOutcome.ACCEPTED)
            scheduleNextQueuedDownload()
            true
        }
    }

    /**
     * 批量添加下载任务，合并持久化与调度以减少合集/分P批量入队开销。
     * @return (成功入队数, 已存在跳过数)
     */
    suspend fun addTasks(tasks: List<DownloadTask>): Pair<Int, Int> {
        if (tasks.isEmpty()) return 0 to 0
        val telemetry = DownloadTelemetry()
        initializationReady.await()
        return withTaskControl {
            var addedCount = 0
            var existingCount = 0
            while (true) {
                val current = _tasks.value
                val next = current.toMutableMap()
                addedCount = 0
                existingCount = 0
                tasks.forEach { task ->
                    val existing = next[task.id]
                    if (existing != null &&
                        existing.status != DownloadStatus.FAILED &&
                        existing.status != DownloadStatus.PAUSED
                    ) {
                        telemetry.record(DownloadStage.QUEUE, DownloadOutcome.DUPLICATE)
                        existingCount++
                    } else {
                        next[task.id] = task.copy(status = DownloadStatus.QUEUED, errorMessage = null)
                        telemetry.record(DownloadStage.QUEUE, DownloadOutcome.ACCEPTED)
                        addedCount++
                    }
                }
                if (_tasks.compareAndSet(current, next)) break
            }
            if (addedCount > 0) {
                saveTasks()
                scheduleNextQueuedDownload()
            }
            addedCount to existingCount
        }
    }
    
    public suspend fun regroupCompletedSupplementCandidates(
        group: DownloadListEntry.MultiPartGroup,
        candidates: List<BatchDownloadCandidate>,
        account: AccountSessionIdentity,
    ) {
        initializationReady.await()
        withTaskControl {
            check(TokenManager.accountIdentity.value == account) { "账号已切换，请重新打开补全集数" }
            while (true) {
                val current = _tasks.value
                val next = regroupCompletedDownloadCandidates(current, group, candidates)
                if (next == current) return@withTaskControl
                if (_tasks.compareAndSet(current, next)) {
                    if (saveTasks()) return@withTaskControl
                    _tasks.update { latest ->
                        latest.mapValues { (id, task) ->
                            val previous = current[id]
                            if (previous != null && previous != next[id]) {
                                task.copy(
                                    groupKey = previous.groupKey,
                                    groupTitle = previous.groupTitle,
                                    episodeSortIndex = previous.episodeSortIndex,
                                    episodeCount = previous.episodeCount,
                                )
                            } else {
                                task
                            }
                        }
                    }
                    throw IOException("无法保存分集归组")
                }
            }
        }
    }

    /**
     * 开始下载（使用 WorkManager 调度）
     */
    suspend fun startDownload(taskId: String) {
        initializationReady.await()
        withTaskControl {
            val task = _tasks.value[taskId] ?: return@withTaskControl
            if (isDownloadTaskActive(task) || task.status == DownloadStatus.QUEUED) return@withTaskControl
            updateTask(taskId) {
                it.copy(status = DownloadStatus.QUEUED, errorMessage = null, automaticRetries = 0)
            }
            scheduleNextQueuedDownload()
        }
    }

    /**
     * 批量重试失败任务（可限定到指定任务 ID 集合）
     */
    suspend fun retryFailedTasks(taskIds: Collection<String>? = null): Int {
        initializationReady.await()
        val idFilter = taskIds?.toSet()
        return withTaskControl {
            var retriedCount = 0
            while (true) {
                val current = _tasks.value
                var batchCount = 0
                val next = current.mapValues { (id, task) ->
                    if (task.status == DownloadStatus.FAILED && (idFilter == null || id in idFilter)) {
                        batchCount++
                        task.copy(
                            status = DownloadStatus.QUEUED,
                            errorMessage = null,
                            automaticRetries = 0,
                            retryNotBeforeMs = 0L
                        )
                    } else {
                        task
                    }
                }
                if (_tasks.compareAndSet(current, next)) {
                    retriedCount = batchCount
                    break
                }
            }
            if (retriedCount > 0) {
                saveTasks()
                scheduleNextQueuedDownload()
            }
            retriedCount
        }
    }

    /**
     * 并发配置更新后立即补充调度等待队列
     */
    suspend fun triggerQueueSchedule() {
        initializationReady.await()
        scheduleNextQueuedDownload()
    }

    /**
     * 将排队、暂停或失败任务置顶优先下载
     */
    suspend fun prioritizeTask(taskId: String): Boolean {
        initializationReady.await()
        return withTaskControl {
            val target = _tasks.value[taskId] ?: return@withTaskControl false
            if (target.isComplete || target.isDownloading) return@withTaskControl false
            val maxPriority = _tasks.value.values.maxOfOrNull { it.queuePriority } ?: 0L
            val nextPriority = maxOf(PlatformTime.currentTimeMillis(), maxPriority + 1L)
            updateTask(taskId) { current ->
                if (current.isComplete || current.isDownloading) {
                    current
                } else {
                    current.copy(
                        status = DownloadStatus.QUEUED,
                        errorMessage = null,
                        automaticRetries = 0,
                        retryNotBeforeMs = 0L,
                        queuePriority = nextPriority,
                    )
                }
            }
            scheduleNextQueuedDownload()
            true
        }
    }

    public suspend fun configureExportDirectory(context: PlatformContext, treeUriOrPath: String): Boolean =
        platformConfigureExportDirectory(context, treeUriOrPath)

    private fun isExportedFilePresent(context: PlatformContext, uriOrPath: String): Boolean =
        platformIsExportedFilePresent(context, uriOrPath)

    private fun deleteExportedFile(context: PlatformContext, uriOrPath: String) {
        platformDeleteExportedFile(context, uriOrPath)
    }

    private fun deleteSupersededSubtitleExports(
        context: PlatformContext,
        taskId: String,
        previousUris: List<String>,
        keptUris: List<String>,
    ) {
        val keptSet = keptUris.toSet()
        previousUris
            .asSequence()
            .filter { it !in keptSet && !isExportClaimedByAnotherTask(taskId, it) }
            .forEach { deleteExportedFile(context, it) }
    }

    private suspend fun syncExportedSubtitles(
        context: PlatformContext,
        task: DownloadTask,
        missingOnly: Boolean,
    ): Boolean = platformSyncExportedSubtitles(
        context = context,
        task = task,
        missingOnly = missingOnly,
        isClaimedByAnotherTask = ::isExportClaimedByAnotherTask,
        updateTaskExportedSubtitles = { taskId, nextUris ->
            updateTaskInMemory(taskId, checkPersistence = true) {
                it.copy(exportedSubtitleUris = nextUris)
            } && saveTasks()
        },
        rollbackTaskExportedSubtitles = { taskId, previousUris ->
            updateTaskInMemory(taskId) {
                it.copy(exportedSubtitleUris = previousUris)
            }
        },
    )

    private fun isExportClaimedByAnotherTask(taskId: String, uri: String): Boolean =
        _tasks.value.values.any { it.id != taskId && (it.exportedFileUri == uri || uri in it.exportedSubtitleUris) }

    /** 将已完成的媒体补导出，或在已有媒体旁补齐缺失字幕。 */
    suspend fun exportCompletedTasksToUserDirectory(
        taskIds: Collection<String>? = null
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        initializationReady.await()
        val context = appContext ?: return@withContext 0 to 0
        val treeUriOrPath = SettingsManager.getDownloadExportTreeUriSync(context)
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext 0 to 0
        val idFilter = taskIds?.toSet()
        val targets = _tasks.value.values.filter { it.isComplete && (idFilter == null || it.id in idFilter) }

        var exportedCount = 0
        var failedCount = 0
        for (target in targets) {
            currentCoroutineContext().ensureActive()
            val exported = transferLock(target.id).withLock {
                val task = _tasks.value[target.id]?.takeIf { it.isComplete }
                    ?: return@withLock null
                val mediaUri = task.exportedFileUri?.takeIf { task.hasCompleteExport && isExportedFilePresent(context, it) }
                if (idFilter == null && mediaUri != null && !isExportClaimedByAnotherTask(task.id, mediaUri)) {
                    val needsSubtitles = task.localSubtitleManifestPath != null &&
                        (task.exportedSubtitleUris.distinct().size != task.localSubtitlePaths.size ||
                            task.exportedSubtitleUris.any {
                                isExportClaimedByAnotherTask(task.id, it) || !isExportedFilePresent(context, it)
                            })
                    if (needsSubtitles) return@withLock syncExportedSubtitles(context, task, missingOnly = true)
                    return@withLock null
                }

                val sourceFile = task.filePath?.let(::File)?.takeIf { it.isFile && it.length() > 0L }
                    ?: return@withLock false
                val assets = platformExportToUserSelectedDirectory(context, sourceFile, task, treeUriOrPath)
                    ?: return@withLock false

                withContext(NonCancellable) {
                    if (!assets.subtitlesComplete && mediaUri != null) {
                        deleteExportedFile(context, assets.mediaUri)
                        assets.subtitleUris.forEach { deleteExportedFile(context, it) }
                        return@withContext false
                    }
                    val updated = updateTaskInMemory(task.id, checkPersistence = true) {
                        it.copy(
                            exportedFileUri = assets.mediaUri,
                            exportedAsSplitArchive = assets.isSplitArchive,
                            exportedSubtitleUris = assets.subtitleUris,
                        )
                    }
                    if (updated && saveTasks()) {
                        task.exportedFileUri?.takeIf {
                            it != assets.mediaUri && !isExportClaimedByAnotherTask(task.id, it)
                        }?.let { deleteExportedFile(context, it) }
                        deleteSupersededSubtitleExports(context, task.id, task.exportedSubtitleUris, assets.subtitleUris)
                        assets.subtitlesComplete
                    } else {
                        if (updated) {
                            updateTaskInMemory(task.id) {
                                it.copy(
                                    exportedFileUri = task.exportedFileUri,
                                    exportedAsSplitArchive = task.exportedAsSplitArchive,
                                    exportedSubtitleUris = task.exportedSubtitleUris,
                                )
                            }
                        }
                        deleteExportedFile(context, assets.mediaUri)
                        assets.subtitleUris.forEach { deleteExportedFile(context, it) }
                        false
                    }
                }
            }
            when (exported) {
                true -> exportedCount++
                false -> failedCount++
                null -> Unit
            }
        }
        exportedCount to failedCount
    }

    /**
     * 保存下载网络设置并重新应用队列约束。
     */
    suspend fun setWifiOnly(wifiOnly: Boolean) {
        initializationReady.await()
        val context = appContext ?: return
        withTaskControl {
            schedulingMutex.withLock {
                SettingsManager.setDownloadWifiOnly(context, wifiOnly)
                val rescheduledTaskIds = requeueTasksForNetworkChange(wifiOnly)
                if (rescheduledTaskIds.isNotEmpty()) {
                    saveTasks()
                    rescheduledTaskIds.forEach { platformCancelDownloadWork(context, it) }
                }

                _tasks.value.values.filter { it.isWaitingForRetry }.forEach { task ->
                    enqueueRetryWakeup(task, replace = true)
                }
            }
            scheduleNextQueuedDownload()
        }
    }

    private fun requeueTasksForNetworkChange(wifiOnly: Boolean): List<String> {
        while (true) {
            val current = _tasks.value
            val affected = current.values.filter {
                it.status == DownloadStatus.PENDING ||
                    (wifiOnly && it.status == DownloadStatus.DOWNLOADING)
            }
            if (affected.isEmpty()) return emptyList()
            val next = current.toMutableMap()
            affected.forEach { task ->
                next[task.id] = task.copy(status = DownloadStatus.QUEUED, workToken = null)
            }
            if (_tasks.compareAndSet(current, next)) return affected.map { it.id }
        }
    }

    /**
     * 🔧 [新增] 执行下载（由平台后台调度器调用）
     * @throws Exception 下载失败时抛出异常
     */
    public suspend fun beginWorkerAttempt(taskId: String, workToken: String?): Int? {
        updateWorkerTask(taskId, workToken) { it.copy(downloadAttempts = it.downloadAttempts + 1) }
        return _tasks.value[taskId]?.takeIf {
            it.workToken == workToken && isDownloadTaskActive(it)
        }?.downloadAttempts
    }

    public suspend fun executeDownload(
        taskId: String,
        workToken: String?,
        onStage: (DownloadStage) -> Unit,
    ) {
        initializationReady.await()
        transferLock(taskId).withLock {
            updateWorkerTask(taskId, workToken) { it.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null) }
            ensureTaskCanRun(taskId, workToken)
            downloadTask(taskId, workToken, onStage)
        }
    }

    public fun ownsActiveWork(taskId: String, workToken: String?): Boolean =
        _tasks.value[taskId]?.let { it.workToken == workToken && isDownloadTaskActive(it) } == true

    public suspend fun finishWorkerAttempt(
        taskId: String,
        workToken: String?,
        status: DownloadStatus,
        message: String,
    ) = withContext(NonCancellable) {
        updateWorkerTask(taskId, workToken) { it.copy(status = status, errorMessage = message) }
        if (status != DownloadStatus.PENDING) scheduleNextQueuedDownload()
    }

    public suspend fun deferDownloadRetry(taskId: String, workToken: String?): Boolean = withTaskControl {
        val task = _tasks.value[taskId]?.takeIf { it.workToken == workToken && isDownloadTaskActive(it) }
            ?: return@withTaskControl false
        val waiting = task.deferAutomaticRetry(PlatformTime.currentTimeMillis()) ?: return@withTaskControl false
        updateTask(taskId) {
            it.copy(
                status = waiting.status,
                automaticRetries = waiting.automaticRetries,
                retryNotBeforeMs = waiting.retryNotBeforeMs,
            )
        }
        val scheduled = enqueueRetryWakeup(waiting)
        scheduleNextQueuedDownload()
        scheduled
    }

    public suspend fun makeDownloadRetryReady(taskId: String, workToken: String?) = withTaskControl {
        val task = _tasks.value[taskId] ?: return@withTaskControl
        val ready = task.makeRetryReady(workToken) ?: return@withTaskControl
        updateTask(taskId) { it.copy(retryNotBeforeMs = ready.retryNotBeforeMs) }
        scheduleNextQueuedDownload()
    }

    private suspend fun enqueueRetryWakeup(task: DownloadTask, replace: Boolean = false): Boolean {
        val telemetry = DownloadTelemetry()
        return try {
            platformEnqueueDownloadWork(
                context = checkNotNull(appContext),
                taskId = task.id,
                workToken = checkNotNull(task.workToken),
                retryDelayMs = (task.retryNotBeforeMs - PlatformTime.currentTimeMillis()).coerceAtLeast(0L),
                replaceRetryWakeup = replace,
            )
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            updateTask(task.id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    retryNotBeforeMs = 0L,
                    errorMessage = "无法安排下载重试：${error.message.orEmpty()}",
                )
            }
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.FAILED, error)
            false
        }
    }

    private suspend fun updateWorkerTask(
        taskId: String,
        workToken: String?,
        update: (DownloadTask) -> DownloadTask,
    ) = updateTask(taskId) { task ->
        if (task.workToken == workToken && isDownloadTaskActive(task)) update(task) else task
    }

    /**
     * 暂停下载
     */
    suspend fun pauseDownload(taskId: String) {
        initializationReady.await()
        val context = appContext ?: return
        withTaskControl {
            val task = _tasks.value[taskId] ?: return@withTaskControl
            if (task.status != DownloadStatus.QUEUED && !isDownloadTaskActive(task)) return@withTaskControl
            updateTask(taskId) { current ->
                if (current.status == DownloadStatus.QUEUED || isDownloadTaskActive(current)) {
                    current.copy(status = DownloadStatus.PAUSED, retryNotBeforeMs = 0L)
                } else current
            }
            // 先持久化用户暂停状态，再取消调度，避免系统取消回调误判为需要重试。
            platformCancelDownloadWork(context, taskId)
            scheduleNextQueuedDownload()
        }
    }
    
    /**
     * 删除任务
     */
    suspend fun removeTask(taskId: String) {
        initializationReady.await()
        val context = appContext ?: return
        withTaskControl {
            var removedTask: DownloadTask? = null
            _tasks.update { current ->
                removedTask = current[taskId]
                current - taskId
            }
            saveTasks()
            platformCancelDownloadWork(context, taskId)
            removedTask?.let { task ->
                cleanupRemovedTaskFiles(context, taskId, task)
            }
            scheduleNextQueuedDownload()
        }
    }

    /**
     * 批量清理全部失败任务及其残留文件
     */
    suspend fun removeFailedTasks(): Int {
        initializationReady.await()
        val context = appContext ?: return 0
        return withTaskControl {
            val failedTasks = _tasks.value.values.filter { it.status == DownloadStatus.FAILED }
            if (failedTasks.isEmpty()) return@withTaskControl 0
            val failedIds = failedTasks.map { it.id }.toSet()
            _tasks.update { current -> current - failedIds }
            saveTasks()
            failedTasks.forEach { task ->
                platformCancelDownloadWork(context, task.id)
                cleanupRemovedTaskFiles(context, task.id, task)
            }
            scheduleNextQueuedDownload()
            failedTasks.size
        }
    }

    private suspend fun cleanupRemovedTaskFiles(
        context: PlatformContext,
        taskId: String,
        task: DownloadTask,
    ) {
        transferLock(taskId).withLock {
            val cleanupTargets = resolveDownloadCleanupTargets(
                taskId = taskId,
                task = task,
                taskDirectoryPath = getTaskDir(taskId).absolutePath
            )
            cleanupTargets.filePaths.forEach { path ->
                runCatching { File(path).delete() }
            }
            DownloadSubtitleAssetService.deleteLocalFiles(emptyList(), task.localSubtitleManifestPath)
            task.exportedFileUri?.takeUnless { isExportClaimedByAnotherTask(task.id, it) }
                ?.let { deleteExportedFile(context, it) }
            deleteSupersededSubtitleExports(context, task.id, task.exportedSubtitleUris, emptyList())
            val taskDir = File(cleanupTargets.taskDirectoryPath)
            if (taskDir.exists() && taskDir.isDirectory && taskDir.listFiles().isNullOrEmpty()) {
                taskDir.delete()
            }
        }
    }

    public suspend fun cacheOfflineViewPoints(task: DownloadTask) {
        if (task.viewPoints != null || task.isAudioOnly || task.bvid.isBlank() || task.cid <= 0L) return
        val viewPoints = SubtitleContentRepository.playerInfo(task.bvid, task.cid).getOrNull()?.viewPoints ?: return
        updateTask(task.id) { current ->
            if (current.createdAt == task.createdAt && current.isComplete && current.viewPoints == null) {
                current.copy(viewPoints = viewPoints)
            } else {
                current
            }
        }
    }

    suspend fun updatePlaybackPosition(taskId: String, positionMs: Long) {
        initializationReady.await()
        val now = PlatformTime.currentTimeMillis()
        updateTask(taskId) { current ->
            current.copy(
                lastPlaybackPositionMs = positionMs.coerceAtLeast(0L),
                lastPlayedAt = if (positionMs > 0L) now else current.lastPlayedAt,
            )
        }
    }
    
    /**
     * 获取任务状态
     */
    fun getVideoTask(bvid: String, cid: Long): DownloadTask? {
        return _tasks.value.values
            .filter { !it.isAudioOnly && it.bvid == bvid && it.cid == cid }
            .sortedWith(
                compareByDescending<DownloadTask> { it.isComplete }
                    .thenByDescending { it.isDownloading }
                    .thenByDescending { it.createdAt }
            )
            .firstOrNull()
    }
    
    /**
     * 执行下载
     */
    private suspend fun downloadTask(taskId: String, workToken: String?, onStage: (DownloadStage) -> Unit) {
        var task = _tasks.value[taskId]?.takeIf { it.workToken == workToken }
            ?: throw CancellationException("下载任务已取消")

        onStage(DownloadStage.PREPARATION)
        // 串行队列里排了很久的任务，入队时解析的 DASH 地址大概率已过期
        if (shouldRefreshStaleDownloadUrls(
                createdAtMs = maxOf(task.createdAt, task.urlsRefreshedAt),
                nowMs = PlatformTime.currentTimeMillis()
            )
        ) {
            PlatformLog.d(
                "DownloadManager",
                "🔄 Stale queued task, refreshing playurl before download: $taskId"
            )
            task = refreshTaskDownloadUrls(task)
        }
        
        val videoFile = getVideoFile(task.id)
        val audioFile = getAudioFile(task.id)
        val outputFile = getOutputFile(task.id)
        val coverFile = getCoverFile(task.id)
        
        // 🖼️ 0. 下载封面图片（用于离线显示）
        try {
            updateAssetState(task.id, DownloadAssetKind.COVER) {
                it.copy(status = DownloadAssetStatus.DOWNLOADING, errorMessage = null)
            }
            if (!coverFile.exists() || coverFile.length() <= 0L) {
                downloadCoverImage(task.cover, coverFile)
                PlatformLog.d("DownloadManager", "🖼️ Cover downloaded: ${coverFile.name}")
            }
            updateTask(task.id) {
                it.copy(localCoverPath = coverFile.absolutePath)
                    .withAssetState(
                        DownloadAssetState(
                            kind = DownloadAssetKind.COVER,
                            status = DownloadAssetStatus.COMPLETED,
                            totalBytes = coverFile.length(),
                            downloadedBytes = coverFile.length(),
                            filePath = coverFile.absolutePath
                        )
                    )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateAssetState(task.id, DownloadAssetKind.COVER) {
                it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message)
            }
            PlatformLog.w("DownloadManager", "⚠️ Cover download failed, will use network URL", e)
        }

        var localDanmakuSegmentPaths = task.localDanmakuSegmentPaths
        var localDanmakuMetadataPath = task.localDanmakuMetadataPath
        try {
            val danmakuResult = DownloadDanmakuAssetService.download(
                task = task,
                taskDir = getTaskDir(task.id),
                updateState = { state ->
                    updateTaskInMemory(task.id) { it.withAssetState(state) }
                }
            )
            localDanmakuSegmentPaths = danmakuResult.segmentPaths
            localDanmakuMetadataPath = danmakuResult.metadataPath
            updateTask(task.id) {
                it.copy(
                    localDanmakuSegmentPaths = localDanmakuSegmentPaths,
                    localDanmakuMetadataPath = localDanmakuMetadataPath
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateAssetState(task.id, DownloadAssetKind.DANMAKU) {
                it.copy(status = DownloadAssetStatus.FAILED, errorMessage = e.message ?: "弹幕下载失败")
            }
            PlatformLog.w("DownloadManager", "⚠️ Danmaku download failed, video download continues", e)
        }

        if (task.viewPoints == null && !task.isAudioOnly && task.bvid.isNotBlank() && task.cid > 0L) {
            SubtitleContentRepository.playerInfo(task.bvid, task.cid).getOrNull()?.let { info ->
                updateWorkerTask(task.id, workToken) { it.copy(viewPoints = info.viewPoints) }
            }
        }

        if (task.localSubtitleManifestPath?.let { File(it).isFile } != true) {
            try {
                if (task.options.includeSubtitle && !task.isAudioOnly) {
                    updateWorkerTask(taskId, workToken) {
                        it.withAssetState(DownloadAssetState(DownloadAssetKind.SUBTITLE, DownloadAssetStatus.DOWNLOADING))
                    }
                }
                val subtitles = DownloadSubtitleAssetService.download(task, getTaskDir(task.id))
                if (subtitles.manifestPath != null) {
                    val installed = installLocalSubtitles(task, subtitles) {
                        it.workToken == workToken && isDownloadTaskActive(it)
                    }
                    if (!installed) throw CancellationException("下载任务已停止：$taskId")
                } else {
                    updateWorkerTask(taskId, workToken) { it.withAssetState(subtitles.state) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                updateWorkerTask(taskId, workToken) {
                    it.withAssetState(
                        DownloadAssetState(
                            kind = DownloadAssetKind.SUBTITLE,
                            status = DownloadAssetStatus.FAILED,
                            errorMessage = error.message ?: "字幕下载失败",
                        )
                    )
                }
                PlatformLog.w(
                    "DownloadManager", "Subtitle download failed, video download continues", error,
                )
            }
        }

        if (!task.isAudioOnly) {
            onStage(DownloadStage.VIDEO_TRANSFER)
            downloadAndVerifyTrack(task, DownloadAssetKind.VIDEO, videoFile)
        } else {
            updateTaskInMemory(task.id) {
                it.copy(videoProgress = 1f)
                    .withAssetState(DownloadAssetState(kind = DownloadAssetKind.VIDEO, status = DownloadAssetStatus.SKIPPED))
            }
        }

        onStage(DownloadStage.AUDIO_TRANSFER)
        ensureTaskCanRun(taskId, workToken)
        val audioTask = _tasks.value[taskId]?.takeIf { it.workToken == workToken }
            ?: throw CancellationException("音频下载已取消")
        downloadAndVerifyTrack(audioTask, DownloadAssetKind.AUDIO, audioFile)

        onStage(DownloadStage.MUX)
        currentCoroutineContext().ensureActive()
        updateWorkerTask(task.id, workToken) { it.copy(status = DownloadStatus.MERGING, progress = 0.95f) }
        ensureTaskCanRun(task.id, workToken)
        val splitAudioFile = getSplitAudioTrackFile(task.id)
        val usesSplitAudio = platformMergeDownloadTracks(
            video = videoFile.takeUnless { task.isAudioOnly },
            audio = audioFile,
            output = outputFile,
            splitAudioOutput = splitAudioFile.takeUnless { task.isAudioOnly },
        )
        val localAudioTrackPath = if (usesSplitAudio) splitAudioFile.absolutePath else null
        val totalOutputSize = outputFile.length() + (if (usesSplitAudio) splitAudioFile.length() else 0L)

        currentCoroutineContext().ensureActive()
        ensureTaskCanRun(task.id, workToken)
        onStage(DownloadStage.EXPORT)
        val exportedAssets = appContext?.let { context ->
            SettingsManager.getDownloadExportTreeUriSync(context)
                ?.takeIf { it.isNotBlank() }
                ?.let { treeUriOrPath ->
                    platformExportToUserSelectedDirectory(
                        context,
                        outputFile,
                        audioTask.copy(localAudioTrackPath = localAudioTrackPath),
                        treeUriOrPath,
                    )
                }
        }

        // 5. 更新状态
        updateWorkerTask(task.id, workToken) {
            it.copy(
                status = DownloadStatus.COMPLETED, 
                progress = 1f,
                filePath = outputFile.absolutePath,
                localAudioTrackPath = localAudioTrackPath,
                exportedFileUri = exportedAssets?.mediaUri,
                exportedAsSplitArchive = exportedAssets?.isSplitArchive == true,
                exportedSubtitleUris = exportedAssets?.subtitleUris.orEmpty(),
                fileSize = totalOutputSize,
                localDanmakuSegmentPaths = localDanmakuSegmentPaths,
                localDanmakuMetadataPath = localDanmakuMetadataPath,
            ) 
        }
        val completed = _tasks.value[task.id]?.takeIf {
            it.workToken == workToken && it.status == DownloadStatus.COMPLETED
        }
        if (completed != null) {
            onStage(DownloadStage.COMPLETE)
            videoFile.delete()
            audioFile.delete()
            downloadSourceFile(videoFile).delete()
            downloadSourceFile(audioFile).delete()
            com.android.purebilibili.core.events.BrandSuccessEvents.downloadCompleted(
                taskId = completed.id,
                createdAt = completed.createdAt,
                title = completed.title
            )
        } else if (exportedAssets != null) {
            appContext?.let { context ->
                deleteExportedFile(context, exportedAssets.mediaUri)
                exportedAssets.subtitleUris.forEach { deleteExportedFile(context, it) }
            }
        }
        scheduleNextQueuedDownload()
        
        PlatformLog.d("DownloadManager", "✅ Download completed: ${task.title} (AudioOnly: ${task.isAudioOnly})")
    }
    
    private suspend fun downloadAndVerifyTrack(task: DownloadTask, kind: DownloadAssetKind, file: File) {
        val context = currentCoroutineContext()
        val checkActive = {
            context.ensureActive()
            ensureTaskCanRun(task.id, task.workToken)
        }
        checkActive()
        val saved = task.assetState(kind)
        val local = if (saved?.sha256 != null && file.isFile) {
            try {
                val sha256 = verifyDownloadTrackDigest(file, kind, saved.totalBytes, saved.sha256, checkActive)
                VerifiedDownloadTrack(saved.totalBytes, saved.segmentCount, sha256)
            } catch (error: DownloadTrackIntegrityException) {
                rejectDownloadedTrack(task, kind, file, error)
                null
            }
        } else null

        val verified = try {
            local ?: downloadFileWithUrlRefresh(task, kind, file) { downloadedBytes, totalBytes ->
                val progress = downloadedBytes.toFloat() / totalBytes.toFloat()
                updateTaskInMemory(task.id) {
                    if (it.workToken != task.workToken || !isDownloadTaskActive(it)) it
                    else it.withTrackProgress(kind, progress).withAssetState(
                        buildDownloadAssetProgressState(kind, file, downloadedBytes, totalBytes)
                    )
                }
            }
        } catch (error: DownloadTrackIntegrityException) {
            updateWorkerTask(task.id, task.workToken) {
                it.withAssetState(DownloadAssetState(kind, DownloadAssetStatus.FAILED, errorMessage = error.message))
            }
            throw error
        }
        checkActive()
        updateWorkerTask(task.id, task.workToken) {
            it.withTrackProgress(kind, 1f).withAssetState(
                DownloadAssetState(
                    kind = kind,
                    status = DownloadAssetStatus.COMPLETED,
                    totalBytes = verified.totalBytes,
                    downloadedBytes = verified.totalBytes,
                    filePath = file.absolutePath,
                    segmentCount = verified.segmentCount,
                    sha256 = verified.sha256,
                )
            )
        }
    }

    private fun DownloadTask.withTrackProgress(kind: DownloadAssetKind, fraction: Float): DownloadTask =
        if (kind == DownloadAssetKind.VIDEO) {
            copy(videoProgress = fraction, progress = (fraction + audioProgress) / 2)
        } else {
            copy(audioProgress = fraction, progress = if (isAudioOnly) fraction else (videoProgress + fraction) / 2)
        }

    private suspend fun rejectDownloadedTrack(
        task: DownloadTask,
        kind: DownloadAssetKind,
        file: File,
        error: DownloadTrackIntegrityException,
    ) {
        currentCoroutineContext().ensureActive()
        ensureTaskCanRun(task.id, task.workToken)
        DownloadTelemetry().record(DownloadStage.TRACK_INTEGRITY, DownloadOutcome.FAILED, error)
        assetDownloader.discardTrackFiles(file)
        updateWorkerTask(task.id, task.workToken) {
            it.withTrackProgress(kind, 0f).withAssetState(DownloadAssetState(kind))
        }
    }

    private suspend fun downloadVerifiedCandidate(
        url: String,
        file: File,
        task: DownloadTask,
        kind: DownloadAssetKind,
        onProgress: (Long, Long) -> Unit,
    ): VerifiedDownloadTrack {
        val context = currentCoroutineContext()
        suspend fun verify(result: HttpDownloadAssetResult): VerifiedDownloadTrack = try {
            requireReadableDownloadTrack(file, kind)
            val sha256 = verifyDownloadTrackDigest(file, kind, result.downloadedBytes, expectedSha256 = null) {
                context.ensureActive()
                ensureTaskCanRun(task.id, task.workToken)
            }
            VerifiedDownloadTrack(result.downloadedBytes, result.segmentCount, sha256)
        } catch (error: DownloadTrackIntegrityException) {
            rejectDownloadedTrack(task, kind, file, error)
            throw error
        }

        val result = downloadFile(url, file, task, onProgress)
        return try {
            verify(result)
        } catch (error: DownloadTrackIntegrityException) {
            // 旧任务的本地成品可能只核对过长度，清理后从相同地址完整下载一次。
            if (!result.reusedCompletedFile) throw error
            verify(downloadFile(url, file, task, onProgress))
        }
    }

    /**
     * 单线程下载单个文件，支持基于已有临时文件的续传。
     */
    private suspend fun downloadFile(
        url: String, 
        file: File, 
        task: DownloadTask,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): HttpDownloadAssetResult = withContext(Dispatchers.IO) {
        ensureTaskCanRun(task.id, task.workToken)
        val progressGate = DownloadProgressUpdateGate()
        assetDownloader.download(
            request = HttpDownloadAssetRequest(
                url = url,
                outputFile = file,
                headers = buildBilibiliDownloadHeaders()
            ),
            ensureActive = { ensureTaskCanRun(task.id, task.workToken) },
            onProgress = { downloadedBytes, totalBytes ->
                if (totalBytes > 0L) {
                    progressGate.emit(downloadedBytes, totalBytes, onProgress)
                }
            }
        )
    }

    /**
     * 应用设置里的「播放 CDN 偏好」。
     *
     * 常规线路沿用下载地址的改写策略，Akamai 从当前轨道的原始主备地址中选择。
     */
    private suspend fun applyCdnPreference(url: String, backups: List<String>): String {
        if (url.isBlank()) return url
        val ctx = appContext ?: return url
        return try {
            val stored = SettingsManager.getPlaybackCdnPreference(ctx).first()
            val preference = PlaybackCdnPreference.fromStorageValue(stored)
            if (preference == PlaybackCdnPreference.AKAMAI) {
                return (sequenceOf(url) + backups.asSequence()).firstOrNull(::isAkamaiCdnUrl) ?: url
            }
            val host = preference.host ?: return url
            rewriteBilivideoHost(url, host) ?: url
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            url
        }
    }

    private suspend fun downloadFileWithUrlRefresh(
        task: DownloadTask,
        kind: DownloadAssetKind,
        file: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): VerifiedDownloadTrack {
        val isVideoStream = kind == DownloadAssetKind.VIDEO
        val telemetry = DownloadTelemetry()
        val attempted = mutableSetOf<String>()
        var lastError: Exception? = null
        var retryableError: Exception? = null
        var integrityError: DownloadTrackIntegrityException? = null
        var activeTask = task
        var switchedCdn = false
        var needsFreshUrl = false

        try {
            for (round in 0..1) {
                val primary = if (isVideoStream) activeTask.videoUrl else activeTask.audioUrl
                val backups = if (isVideoStream) activeTask.videoBackupUrls else activeTask.audioBackupUrls
                val candidates = downloadCdnCandidates(applyCdnPreference(primary, backups), primary, backups)
                    .withIndex()
                    .filterNot { it.value in attempted }
                    .take(MAX_DOWNLOAD_CDN_CANDIDATES)

                for ((index, url) in candidates) {
                    currentCoroutineContext().ensureActive()
                    ensureTaskCanRun(task.id, task.workToken)
                    attempted.add(url)
                    if (index > 0) switchedCdn = true
                    try {
                        val result = downloadVerifiedCandidate(url, file, task, kind, onProgress)
                        if (switchedCdn) {
                            val outcome = if (index > 0) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED
                            telemetry.record(
                                DownloadStage.CDN_FALLBACK, outcome,
                                error = lastError.takeIf { outcome == DownloadOutcome.FAILED },
                            )
                        }
                        return result
                    } catch (error: Exception) {
                        if (!shouldSwitchDownloadCdn(error)) throw error
                        lastError = error
                        if (error is DownloadTrackIntegrityException) integrityError = error
                        if (isRetryableDownloadFailure(error)) {
                            retryableError = error
                        } else {
                            needsFreshUrl = true
                        }
                    }
                }

                if (round == 0) {
                    // 旧任务未保存备用地址，刷新一次即可取得当前轨道的线路。
                    if (candidates.isNotEmpty() && backups.isNotEmpty() && !needsFreshUrl) break
                    currentCoroutineContext().ensureActive()
                    ensureTaskCanRun(task.id, task.workToken)
                    activeTask = refreshTaskDownloadUrls(activeTask, isVideoStream)
                }
            }
            throw retryableError ?: integrityError ?: lastError
                ?: DownloadStreamUnavailableException(if (isVideoStream) "视频地址为空" else "音频地址为空")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (switchedCdn) telemetry.record(DownloadStage.CDN_FALLBACK, DownloadOutcome.FAILED, error)
            throw error
        }
    }
    
    private fun getTaskDir(taskId: String): File {
        val task = _tasks.value[taskId]
        val externalRoot = appContext?.let(::safeExternalFilesRoot)
        val appScopedRoot = externalRoot?.absolutePath
        val legacyCustomPath = if (appScopedRoot != null) {
            sanitizeLegacyCustomPath(task?.customSaveDir, appScopedRoot)
        } else {
            null
        }

        val dir = legacyCustomPath?.let { File(it) } ?: getDownloadDir()
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getVideoFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_video.m4s")
    private fun getAudioFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_audio.m4s")
    private fun getSplitAudioTrackFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_audio_track.m4a")
    private fun getOutputFile(taskId: String): File {
        val task = _tasks.value[taskId]
        val extension = if (task?.isAudioOnly == true) "m4a" else "mp4"
        return File(getTaskDir(taskId), "${taskId}.$extension")
    }
    private fun getCoverFile(taskId: String) = File(getTaskDir(taskId), "${taskId}_cover.jpg")
    
    /**
     * 🖼️ [新增] 下载封面图片
     */
    private suspend fun downloadCoverImage(coverUrl: String, file: File) = withContext(Dispatchers.IO) {
        val url = coverUrl.let {
            if (it.startsWith("http://")) it.replace("http://", "https://") else it
        }
        
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Referer", "https://www.bilibili.com")
            .build()
        
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("HTTP ${response.code}")
        }
        
        response.body.byteStream().use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output)
            }
        }
    }
    
    /** Once a control action changes memory, finish its persistence and scheduling together. */
    private suspend fun <T> withTaskControl(action: suspend () -> T): T =
        taskControlMutex.withLock {
            withContext(Dispatchers.IO + NonCancellable) { action() }
        }

    private suspend fun updateTask(
        taskId: String,
        update: (DownloadTask) -> DownloadTask
    ): Unit = withContext(NonCancellable) {
        if (updateTaskInMemory(taskId, checkPersistence = true, update = update)) saveTasks()
    }

    /** Callback-safe: progress updates never serialize or access the task file. */
    private fun updateTaskInMemory(
        taskId: String,
        checkPersistence: Boolean = false,
        update: (DownloadTask) -> DownloadTask
    ): Boolean {
        var shouldPersist = false
        _tasks.update { tasks ->
            val current = tasks[taskId] ?: return false
            val updated = sanitizeDownloadTask(update(current))
            shouldPersist = checkPersistence && shouldPersistDownloadTaskUpdate(current, updated)
            if (updated == current) tasks else tasks + (taskId to updated)
        }
        return shouldPersist
    }

    private suspend fun updateAssetState(
        taskId: String,
        kind: DownloadAssetKind,
        update: (DownloadAssetState) -> DownloadAssetState
    ) {
        updateTask(taskId) { task ->
            val current = task.assetState(kind) ?: DownloadAssetState(kind = kind)
            task.withAssetState(update(current))
        }
    }

    private fun buildDownloadAssetProgressState(
        kind: DownloadAssetKind,
        file: File,
        downloadedBytes: Long,
        totalBytes: Long
    ): DownloadAssetState {
        val partFile = File(file.parentFile, "${file.name}.part")
        return DownloadAssetState(
            kind = kind,
            status = DownloadAssetStatus.DOWNLOADING,
            totalBytes = totalBytes.coerceAtLeast(downloadedBytes),
            downloadedBytes = downloadedBytes.coerceAtLeast(0L),
            filePath = file.absolutePath,
            tempPath = partFile.absolutePath
        )
    }

    private suspend fun refreshTaskDownloadUrls(
        task: DownloadTask,
        isVideoStream: Boolean? = null,
    ): DownloadTask {
        val telemetry = DownloadTelemetry()
        return try {
            val requestedQuality = task.quality.takeIf { it > 0 } ?: 64
            val episodeId = task.pgcEpisodeId.takeIf { it > 0L }
                ?: task.bvid.takeIf { it.startsWith("ep") }?.substring(2)?.toLongOrNull()
            val dash = if (episodeId != null) {
                BangumiRepository.getBangumiPlayUrl(
                    epId = episodeId,
                    qn = requestedQuality,
                    cid = task.cid,
                    bvid = task.bvid.takeIf { it.startsWith("BV", ignoreCase = true) },
                    seasonId = task.pgcSeasonId.takeIf { it > 0L },
                    aid = task.aid,
                    isCourse = task.isCourse,
                ).getOrThrow().takeUnless { it.isDrm || it.isPreview }?.dash
            } else if (requestedQuality == 129) {
                VideoRepository.getPlayUrlData(task.bvid, task.cid, requestedQuality, retainOriginalUrls = true)?.dash
            } else {
                VideoRepository.getPlayUrlDataForDownload(task.bvid, task.cid, requestedQuality)?.dash
            }
            if (dash == null) {
                telemetry.record(DownloadStage.STREAM_REFRESH, DownloadOutcome.FAILED, unavailable = true)
                return task
            }
            val video = if (isVideoStream != false && !task.isAudioOnly) {
                val paths = (listOf(task.videoUrl) + task.videoBackupUrls).mapNotNull { runCatching { URI(it).rawPath }.getOrNull() }
                val exactTracks = dash.video.filter { it.id == task.quality && it.getValidUrl().isNotBlank() }
                exactTracks.firstOrNull {
                    (listOf(it.getValidUrl()) + it.downloadBackupUrls()).any { url ->
                        runCatching { URI(url).rawPath }.getOrNull() in paths
                    }
                } ?: dash.copy(video = exactTracks).getBestVideo(task.quality)
            } else null
            val audio = if (isVideoStream != true) {
                val paths = (listOf(task.audioUrl) + task.audioBackupUrls).mapNotNull { runCatching { URI(it).rawPath }.getOrNull() }
                dash.allDownloadAudioTracks().firstOrNull {
                    it.getValidUrl().isNotBlank() &&
                        (listOf(it.getValidUrl()) + it.downloadBackupUrls()).any { url ->
                            runCatching { URI(url).rawPath }.getOrNull() in paths
                        }
                } ?: dash.getBestAudio()
            } else null
            val refreshedTask = task.copy(
                videoUrl = video?.getValidUrl() ?: task.videoUrl,
                audioUrl = audio?.getValidUrl() ?: task.audioUrl,
                videoBackupUrls = video?.downloadBackupUrls() ?: task.videoBackupUrls,
                audioBackupUrls = audio?.downloadBackupUrls() ?: task.audioBackupUrls,
                urlsRefreshedAt = if (audio != null && (task.isAudioOnly || video != null)) {
                    PlatformTime.currentTimeMillis()
                } else task.urlsRefreshedAt,
            )
            if (refreshedTask != task) {
                updateWorkerTask(task.id, task.workToken) {
                    it.copy(
                        videoUrl = refreshedTask.videoUrl,
                        audioUrl = refreshedTask.audioUrl,
                        videoBackupUrls = refreshedTask.videoBackupUrls,
                        audioBackupUrls = refreshedTask.audioBackupUrls,
                        urlsRefreshedAt = refreshedTask.urlsRefreshedAt,
                    )
                }
            }
            val resolved = video != null || audio != null
            telemetry.record(
                DownloadStage.STREAM_REFRESH,
                if (resolved) DownloadOutcome.COMPLETED else DownloadOutcome.FAILED,
                unavailable = !resolved,
            )
            refreshedTask
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            PlatformLog.w(
                "DownloadManager",
                "⚠️ Failed to refresh download URLs for task=${task.id}",
                error
            )
            telemetry.record(DownloadStage.STREAM_REFRESH, DownloadOutcome.FAILED, error)
            task
        }
    }

    private suspend fun enqueueDownload(taskId: String): Boolean {
        val context = checkNotNull(appContext)
        val workToken = UUID.randomUUID().toString()
        updateTask(taskId) { current ->
            if (current.status == DownloadStatus.QUEUED && !current.isWaitingForRetry) {
                current.copy(status = DownloadStatus.PENDING, errorMessage = null, workToken = workToken)
            } else current
        }
        if (!ownsActiveWork(taskId, workToken)) return false
        val telemetry = DownloadTelemetry()
        return try {
            platformEnqueueDownloadWork(context, taskId, workToken)
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.ACCEPTED)
            true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            updateWorkerTask(taskId, workToken) {
                it.copy(status = DownloadStatus.FAILED, errorMessage = "无法调度下载：${error.message.orEmpty()}")
            }
            telemetry.record(DownloadStage.SCHEDULING, DownloadOutcome.FAILED, error)
            false
        }
    }

    private suspend fun scheduleNextQueuedDownload() = withContext(Dispatchers.IO + NonCancellable) {
        schedulingMutex.withLock {
            while (true) {
                val maxConcurrent = appContext
                    ?.let { SettingsManager.getDownloadMaxConcurrentSync(it) }
                    ?: DEFAULT_MAX_CONCURRENT_DOWNLOADS
                val next = resolveNextQueuedDownloadTaskIds(
                    tasks = _tasks.value.values,
                    maxConcurrent = maxConcurrent,
                )
                if (next.isEmpty()) break
                var deferred = false
                for (taskId in next) if (!enqueueDownload(taskId)) deferred = true
                if (!deferred) break
            }
        }
    }

    private fun ensureTaskCanRun(taskId: String, workToken: String?) {
        if (!ownsActiveWork(taskId, workToken)) throw CancellationException("下载任务已停止：$taskId")
    }

    private fun loadTasks() {
        try {
            val file = tasksFile ?: return
            val backupFile = File(file.path + ".bak")
            val source = when {
                file.exists() -> file
                backupFile.exists() -> backupFile
                else -> null
            }
            // 旧备份也交给原子读取恢复，避免主文件缺失时丢掉可恢复的任务。
            if (source != null) {
                val content = source.readText(Charsets.UTF_8)
                val list = json.decodeFromString<List<DownloadTask>>(content)
                _tasks.value = list
                    .map(::normalizeRestoredDownloadTask)
                    .associateBy { it.id }
            }
        } catch (e: Exception) {
            PlatformLog.e("DownloadManager", "Failed to load tasks", e)
        }
    }
    
    private suspend fun saveTasks(): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        persistenceMutex.withLock {
            try {
                val file = tasksFile ?: return@withLock false
                // Read after acquiring the writer lock: queued saves cannot overwrite newer state.
                val snapshot = _tasks.value
                if (snapshot == lastPersistedTasks) return@withLock true
                val content = json.encodeToString(snapshot.values.toList())
                val parent = file.parentFile ?: return@withLock false
                if (!parent.exists()) parent.mkdirs()
                val newFile = File(file.path + ".new")
                val backupFile = File(file.path + ".bak")
                FileOutputStream(newFile).use { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                    output.flush()
                    runCatching { output.fd.sync() }
                }
                if (file.exists()) {
                    if (backupFile.exists()) backupFile.delete()
                    if (!file.renameTo(backupFile)) {
                        file.copyTo(backupFile, overwrite = true)
                        file.delete()
                    }
                }
                if (!newFile.renameTo(file)) {
                    newFile.copyTo(file, overwrite = true)
                    newFile.delete()
                }
                if (backupFile.exists()) backupFile.delete()
                lastPersistedTasks = snapshot
                true
            } catch (e: Exception) {
                PlatformLog.e("DownloadManager", "Failed to save tasks", e)
                false
            }
        }
    }

    /**
     * 解析下载目录 (已提取为辅助方法)
     */
    private fun resolveDownloadDir(context: PlatformContext, customPath: String?): File {
        val filesRoot = platformResolveManagedFilesRoot(context)
        return try {
            val resolvedDir = resolveManagedDownloadDirectory(
                filesDir = filesRoot,
                externalFilesRoot = safeExternalFilesRoot(context),
                customPath = customPath
            )
            if (customPath.isNullOrBlank()) {
                PlatformLog.d(
                    "DownloadManager",
                    "✅ Resolved managed dir: ${resolvedDir.absolutePath}"
                )
            } else if (resolvedDir.absolutePath == customPath) {
                PlatformLog.d(
                    "DownloadManager",
                    "✅ Resolved custom dir: ${resolvedDir.absolutePath}"
                )
            } else {
                PlatformLog.w(
                    "DownloadManager",
                    "⚠️ Custom path unavailable/writable, using fallback: $customPath -> ${resolvedDir.absolutePath}"
                )
            }
            resolvedDir
        } catch (e: Exception) {
            PlatformLog.e("DownloadManager", "❌ Failed to resolve custom path: $customPath", e)
            File(filesRoot, "downloads").apply { mkdirs() }
        }
    }
    
    /**
     * 🖼️ [新增] 保存图片到相册 / 图片目录
     */
    suspend fun saveImageToGallery(context: PlatformContext, url: String, title: String): Boolean =
        platformSaveImageToGallery(context, client, url, title)

}
