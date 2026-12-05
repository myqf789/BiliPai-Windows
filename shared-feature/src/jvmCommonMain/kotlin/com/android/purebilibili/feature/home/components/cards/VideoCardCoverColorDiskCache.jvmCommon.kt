package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal actual object VideoCardCoverColorDiskCache {
    private const val FILE_NAME = "cover_colors_v2.bin"
    private const val FLUSH_DEBOUNCE_MS = 1_200L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val entries = object : LinkedHashMap<Long, Int>(COVER_COLOR_DISK_MAX_ENTRIES + 16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Int>?): Boolean =
            size > COVER_COLOR_DISK_MAX_ENTRIES
    }
    private var loadedFilePath: String? = null
    private var dirty = false
    private var pendingFlushJob: Job? = null

    actual fun get(context: PlatformContext, cacheKey: String): Color? {
        if (cacheKey.isBlank()) return null
        val file = resolveCacheFile(context) ?: return null
        val hash = hashCoverColorKey64(cacheKey)
        synchronized(lock) {
            ensureLoaded(file)
            return entries[hash]?.let { Color(it) }
        }
    }

    actual fun put(context: PlatformContext, cacheKey: String, color: Color) {
        if (cacheKey.isBlank()) return
        val file = resolveCacheFile(context) ?: return
        val hash = hashCoverColorKey64(cacheKey)
        val argb = color.toArgb()
        synchronized(lock) {
            ensureLoaded(file)
            if (entries[hash] == argb) return
            entries[hash] = argb
            dirty = true
            scheduleFlush(file)
        }
    }

    private fun resolveCacheFile(context: PlatformContext): File? =
        runCatching { File(AppPaths.cacheDir(context.appScopeContext(), "home"), FILE_NAME) }.getOrNull()

    private fun ensureLoaded(file: File) {
        val path = file.absolutePath
        if (loadedFilePath == path) return
        loadedFilePath = path
        entries.clear()
        dirty = false
        if (!file.exists()) return
        val decoded = runCatching { decodeCoverColorDiskEntries(file.readBytes()) }.getOrNull() ?: return
        entries.putAll(decoded)
    }

    private fun scheduleFlush(file: File) {
        pendingFlushJob?.cancel()
        pendingFlushJob = scope.launch {
            delay(FLUSH_DEBOUNCE_MS)
            flushNow(file)
        }
    }

    private fun flushNow(file: File) {
        val bytes = synchronized(lock) {
            if (!dirty) return
            dirty = false
            encodeCoverColorDiskEntries(LinkedHashMap(entries))
        }
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(file)) {
                file.writeBytes(bytes)
                temp.delete()
            }
        }
    }
}
