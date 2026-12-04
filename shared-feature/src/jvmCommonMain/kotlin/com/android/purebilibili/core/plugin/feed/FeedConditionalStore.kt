package com.android.purebilibili.core.plugin.feed

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Serializable
data class FeedConditionalValidators(
    val etag: String? = null,
    val lastModified: String? = null,
)

/** Per-URL HTTP validators (ETag / Last-Modified) that let feed refreshes take the 304 fast path. */
object FeedConditionalStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    suspend fun load(context: PlatformContext): Map<String, FeedConditionalValidators> = lockedIo { read(context) }

    suspend fun update(context: PlatformContext, entries: Map<String, FeedConditionalValidators>) = lockedIo {
        if (entries.isEmpty()) return@lockedIo
        write(context, read(context) + entries)
    }

    suspend fun clear(context: PlatformContext, urls: Set<String>) = lockedIo {
        if (urls.isEmpty()) return@lockedIo
        write(context, read(context) - urls)
    }

    private suspend fun <T> lockedIo(block: () -> T): T {
        mutex.lock()
        try {
            return withContext(Dispatchers.IO) { block() }
        } finally {
            mutex.unlock()
        }
    }

    private fun read(context: PlatformContext): Map<String, FeedConditionalValidators> {
        val file = file(context)
        if (!file.exists()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, FeedConditionalValidators>>(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyMap())
    }

    private fun write(context: PlatformContext, data: Map<String, FeedConditionalValidators>) {
        val target = file(context)
        writeFileAtomically(target, json.encodeToString(data))
    }

    private fun file(context: PlatformContext): File =
        File(AppPaths.filesDir(context.appScopeContext(), "plugin"), "feed_validators.json")
}

internal fun writeFileAtomically(target: File, text: String) {
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(text, Charsets.UTF_8)
    runCatching {
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }.onFailure {
        runCatching {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure {
            if (!tmp.renameTo(target)) {
                target.writeText(text, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }
}
