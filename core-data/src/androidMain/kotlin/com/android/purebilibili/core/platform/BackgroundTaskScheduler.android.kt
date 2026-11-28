package com.android.purebilibili.core.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

private class AndroidBackgroundTaskScheduler : BackgroundTaskScheduler {
    private val handlers = ConcurrentHashMap<String, BackgroundTaskHandler>()
    private val tasks = ConcurrentHashMap<String, BackgroundTaskRecord>()
    private val taskFlow = MutableStateFlow<List<BackgroundTaskRecord>>(emptyList())

    override fun registerHandler(tag: String, handler: BackgroundTaskHandler) {
        handlers[tag] = handler
    }

    override suspend fun enqueue(request: BackgroundTaskRequest): BackgroundTaskRecord {
        val now = System.currentTimeMillis()
        val record = BackgroundTaskRecord(
            id = request.id,
            tag = request.tag,
            state = BackgroundTaskState.ENQUEUED,
            createdAtMs = now,
            nextRunAtMs = now + request.initialDelayMs.coerceAtLeast(0L),
            intervalMs = request.intervalMs,
            payload = request.payload,
        )
        tasks[request.id] = record
        publish()
        val handler = handlers[request.tag]
        if (handler != null) {
            val running = record.copy(state = BackgroundTaskState.RUNNING, attempts = record.attempts + 1)
            tasks[request.id] = running
            publish()
            val result = runCatching { handler.execute(request) }.getOrElse { Result.failure(it) }
            val completed = running.copy(
                state = if (result.isSuccess) BackgroundTaskState.SUCCEEDED else BackgroundTaskState.FAILED,
                lastRunAtMs = System.currentTimeMillis(),
                lastError = result.exceptionOrNull()?.message,
            )
            tasks[request.id] = completed
            publish()
            return completed
        }
        return record
    }

    override suspend fun cancel(id: String): Boolean {
        val current = tasks[id] ?: return false
        tasks[id] = current.copy(state = BackgroundTaskState.CANCELLED)
        publish()
        return true
    }

    override suspend fun cancelByTag(tag: String): Int {
        var count = 0
        tasks.keys.forEach { key ->
            val record = tasks[key]
            if (record != null && record.tag == tag && record.state != BackgroundTaskState.CANCELLED) {
                tasks[key] = record.copy(state = BackgroundTaskState.CANCELLED)
                count++
            }
        }
        if (count > 0) publish()
        return count
    }

    override suspend fun getStatus(id: String): BackgroundTaskRecord? = tasks[id]

    override fun observeTasks(): Flow<List<BackgroundTaskRecord>> = taskFlow.asStateFlow()

    private fun publish() {
        taskFlow.value = tasks.values.sortedBy { it.createdAtMs }
    }
}

actual object PlatformBackgroundTaskScheduler {
    private val instance = AndroidBackgroundTaskScheduler()

    actual fun default(context: PlatformContext): BackgroundTaskScheduler = instance
}
