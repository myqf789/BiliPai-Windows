package com.android.purebilibili.core.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

enum class BackgroundTaskState {
    ENQUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
}

@Serializable
data class BackgroundTaskRequest(
    val id: String,
    val tag: String,
    val intervalMs: Long? = null,
    val initialDelayMs: Long = 0L,
    val payload: Map<String, String> = emptyMap(),
)

@Serializable
data class BackgroundTaskRecord(
    val id: String,
    val tag: String,
    val state: BackgroundTaskState,
    val attempts: Int = 0,
    val createdAtMs: Long = 0L,
    val nextRunAtMs: Long = 0L,
    val lastRunAtMs: Long? = null,
    val lastError: String? = null,
    val intervalMs: Long? = null,
    val payload: Map<String, String> = emptyMap(),
)

fun interface BackgroundTaskHandler {
    suspend fun execute(request: BackgroundTaskRequest): Result<Unit>
}

interface BackgroundTaskScheduler {
    fun registerHandler(tag: String, handler: BackgroundTaskHandler)
    suspend fun enqueue(request: BackgroundTaskRequest): BackgroundTaskRecord
    suspend fun cancel(id: String): Boolean
    suspend fun cancelByTag(tag: String): Int
    suspend fun getStatus(id: String): BackgroundTaskRecord?
    fun observeTasks(): Flow<List<BackgroundTaskRecord>>
}

expect object PlatformBackgroundTaskScheduler {
    fun default(context: PlatformContext = AppRuntimeContext.require()): BackgroundTaskScheduler
}
