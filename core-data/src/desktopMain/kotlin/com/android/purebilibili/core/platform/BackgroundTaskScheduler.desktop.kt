package com.android.purebilibili.core.platform

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

/**
 * Coroutine-backed persistent task scheduler for Desktop (replaces Android WorkManager).
 * Persists task queue state under `data/config/background-tasks.json` without polling when idle.
 */
class DesktopBackgroundTaskScheduler(
    context: PlatformContext = AppRuntimeContext.require(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    stateFileName: String = "background-tasks.json",
) : BackgroundTaskScheduler, AutoCloseable {
    private val stateFile: Path = Paths.get(AppPaths.configFile(context, stateFileName)).toAbsolutePath().normalize()
    private val mutex = Mutex()
    private val handlers = ConcurrentHashMap<String, BackgroundTaskHandler>()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val records = ConcurrentHashMap<String, BackgroundTaskRecord>()
    private val tasksFlow = MutableStateFlow<List<BackgroundTaskRecord>>(emptyList())
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        loadFromDisk()
    }

    override fun registerHandler(tag: String, handler: BackgroundTaskHandler) {
        handlers[tag] = handler
    }

    override suspend fun enqueue(request: BackgroundTaskRequest): BackgroundTaskRecord = mutex.withLock {
        activeJobs.remove(request.id)?.cancel()
        val now = System.currentTimeMillis()
        val record = BackgroundTaskRecord(
            id = request.id,
            tag = request.tag,
            state = BackgroundTaskState.ENQUEUED,
            attempts = 0,
            createdAtMs = now,
            nextRunAtMs = now + request.initialDelayMs.coerceAtLeast(0L),
            intervalMs = request.intervalMs?.takeIf { it > 0L },
            payload = request.payload,
        )
        records[request.id] = record
        persistLocked()
        scheduleJobLocked(request, record)
        record
    }

    suspend fun restorePendingTasks(): Int = mutex.withLock {
        var restored = 0
        val now = System.currentTimeMillis()
        records.values.forEach { record ->
            if (record.state == BackgroundTaskState.ENQUEUED || record.state == BackgroundTaskState.RUNNING) {
                val delayMs = (record.nextRunAtMs - now).coerceAtLeast(0L)
                val request = BackgroundTaskRequest(
                    id = record.id,
                    tag = record.tag,
                    intervalMs = record.intervalMs,
                    initialDelayMs = delayMs,
                    payload = record.payload,
                )
                val resetRecord = record.copy(state = BackgroundTaskState.ENQUEUED)
                records[record.id] = resetRecord
                scheduleJobLocked(request, resetRecord)
                restored++
            }
        }
        if (restored > 0) {
            persistLocked()
        }
        restored
    }

    override suspend fun cancel(id: String): Boolean = mutex.withLock {
        activeJobs.remove(id)?.cancel()
        val existing = records[id] ?: return@withLock false
        records[id] = existing.copy(state = BackgroundTaskState.CANCELLED)
        persistLocked()
        true
    }

    override suspend fun cancelByTag(tag: String): Int = mutex.withLock {
        var count = 0
        records.values.filter { it.tag == tag && it.state != BackgroundTaskState.CANCELLED }.forEach { record ->
            activeJobs.remove(record.id)?.cancel()
            records[record.id] = record.copy(state = BackgroundTaskState.CANCELLED)
            count++
        }
        if (count > 0) {
            persistLocked()
        }
        count
    }

    override suspend fun getStatus(id: String): BackgroundTaskRecord? = mutex.withLock {
        records[id]
    }

    override fun observeTasks(): Flow<List<BackgroundTaskRecord>> = tasksFlow.asStateFlow()

    override fun close() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    private fun scheduleJobLocked(request: BackgroundTaskRequest, initial: BackgroundTaskRecord) {
        val job = scope.launch {
            var currentDelay = (initial.nextRunAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
            while (isActive) {
                if (currentDelay > 0L) {
                    delay(currentDelay)
                }
                val handler = handlers[request.tag]
                if (handler == null) {
                    mutex.withLock {
                        val existing = records[request.id] ?: return@withLock
                        if (existing.state != BackgroundTaskState.CANCELLED) {
                            records[request.id] = existing.copy(
                                state = BackgroundTaskState.FAILED,
                                lastRunAtMs = System.currentTimeMillis(),
                                lastError = "No handler registered for tag '${request.tag}'",
                            )
                            persistLocked()
                        }
                    }
                    break
                }

                val running = mutex.withLock {
                    val existing = records[request.id] ?: return@launch
                    if (existing.state == BackgroundTaskState.CANCELLED) return@launch
                    val next = existing.copy(
                        state = BackgroundTaskState.RUNNING,
                        attempts = existing.attempts + 1,
                    )
                    records[request.id] = next
                    persistLocked()
                    next
                }

                val result = runCatching { handler.execute(request) }.getOrElse { Result.failure(it) }
                val interval = request.intervalMs?.takeIf { it > 0L }
                var shouldContinue = false
                mutex.withLock {
                    val existing = records[request.id] ?: return@withLock
                    if (existing.state == BackgroundTaskState.CANCELLED) return@withLock
                    val finishedAt = System.currentTimeMillis()
                    if (interval != null) {
                        val nextRunAt = finishedAt + interval
                        records[request.id] = running.copy(
                            state = BackgroundTaskState.ENQUEUED,
                            lastRunAtMs = finishedAt,
                            nextRunAtMs = nextRunAt,
                            lastError = result.exceptionOrNull()?.message,
                        )
                        currentDelay = interval
                        shouldContinue = true
                    } else {
                        records[request.id] = running.copy(
                            state = if (result.isSuccess) BackgroundTaskState.SUCCEEDED else BackgroundTaskState.FAILED,
                            lastRunAtMs = finishedAt,
                            lastError = result.exceptionOrNull()?.message,
                        )
                    }
                    persistLocked()
                }
                if (!shouldContinue) break
            }
            activeJobs.remove(request.id)
        }
        activeJobs[request.id] = job
    }

    private fun loadFromDisk() {
        if (!Files.isRegularFile(stateFile)) return
        runCatching {
            val raw = Files.readString(stateFile, Charsets.UTF_8)
            if (raw.isBlank()) return
            val loaded = json.decodeFromString<List<BackgroundTaskRecord>>(raw)
            loaded.forEach { records[it.id] = it }
            tasksFlow.value = records.values.sortedBy { it.createdAtMs }
        }.onFailure { error ->
            PlatformLog.w("BackgroundTaskScheduler", "Failed to load task state from $stateFile: ${error.message}")
        }
    }

    private fun persistLocked() {
        val sorted = records.values.sortedBy { it.createdAtMs }
        tasksFlow.value = sorted
        runCatching {
            stateFile.parent?.let { Files.createDirectories(it) }
            val tmp = Files.createTempFile(stateFile.parent, stateFile.fileName.toString(), ".tmp")
            try {
                Files.writeString(tmp, json.encodeToString(sorted), Charsets.UTF_8)
                try {
                    Files.move(tmp, stateFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tmp, stateFile, StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(tmp)
            }
        }.onFailure { error ->
            PlatformLog.e("BackgroundTaskScheduler", "Failed to persist task state to $stateFile", error)
        }
    }
}

actual object PlatformBackgroundTaskScheduler {
    private val schedulers = ConcurrentHashMap<String, DesktopBackgroundTaskScheduler>()

    actual fun default(context: PlatformContext): BackgroundTaskScheduler {
        val key = Paths.get(context.storageConfig.configDir).toAbsolutePath().normalize().toString()
        return schedulers.getOrPut(key) { DesktopBackgroundTaskScheduler(context) }
    }
}
