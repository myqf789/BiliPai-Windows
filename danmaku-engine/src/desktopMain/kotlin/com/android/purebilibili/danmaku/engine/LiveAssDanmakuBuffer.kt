package com.android.purebilibili.danmaku.engine

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

/**
 * Thread-safe incremental ASS danmaku buffer for Desktop live streams and user-sent danmaku.
 *
 * Maintains a bounded active list of [DanmakuItem]s, rebuilds the ASS track and [DanmakuSpatialIndex]
 * via [AssDanmakuGenerator], and atomically updates temp `.ass` files inside `data/cache/danmaku/`.
 */
class LiveAssDanmakuBuffer(
    private val cacheDir: Path = defaultDanmakuCacheDir(),
    private val maxBufferedItems: Int = DEFAULT_MAX_BUFFERED_ITEMS,
    initialConfig: DanmakuStyleConfig = DanmakuStyleConfig(),
    private val measureTextWidth: ((text: String, fontSizePx: Float) -> Float)? = null,
) {
    private val lock = Any()
    private val items = ArrayList<DanmakuItem>()
    private var config: DanmakuStyleConfig = initialConfig
    private var title: String = "BiliPai Live Danmaku"
    private var cachedDocument: AssDanmakuDocument? = null
    private var generation: Long = 0L

    val currentGeneration: Long
        get() = synchronized(lock) { generation }

    fun updateConfig(newConfig: DanmakuStyleConfig) {
        synchronized(lock) {
            if (config == newConfig) return
            config = newConfig
            invalidateLocked()
        }
    }

    fun setTitle(newTitle: String) {
        synchronized(lock) {
            if (title == newTitle) return
            title = newTitle
            invalidateLocked()
        }
    }

    fun replaceAll(newItems: List<DanmakuItem>) {
        synchronized(lock) {
            items.clear()
            items.addAll(newItems)
            enforceCapacityLocked()
            invalidateLocked()
        }
    }

    fun append(batch: List<DanmakuItem>) {
        if (batch.isEmpty()) return
        synchronized(lock) {
            items.addAll(batch)
            enforceCapacityLocked()
            invalidateLocked()
        }
    }

    /**
     * Appends a single live-stream or user-sent danmaku at [currentPositionMs] (if its
     * [DanmakuItem.showAtTime] is negative or zero when [overrideShowAtTime] is true).
     */
    fun appendImmediate(
        item: DanmakuItem,
        currentPositionMs: Long,
        overrideShowAtTime: Boolean = item.showAtTime <= 0L,
    ) {
        synchronized(lock) {
            val copy = item.copy()
            if (overrideShowAtTime || copy.showAtTime < 0L) {
                copy.showAtTime = currentPositionMs.coerceAtLeast(0L)
            }
            items.add(copy)
            enforceCapacityLocked()
            invalidateLocked()
        }
    }

    /**
     * Drops items whose display window has completely expired before [positionMs].
     * Returns the number of evicted items.
     */
    fun pruneBefore(positionMs: Long): Int {
        synchronized(lock) {
            if (items.isEmpty()) return 0
            val maxItemLifetimeMs = maxOf(config.scrollDurationMs, config.pinnedDurationMs)
                .coerceAtLeast(1_000L)
            val cutoffMs = positionMs - maxItemLifetimeMs
            val before = items.size
            items.removeAll { item ->
                val itemEndMs = item.showAtTime + when (item.layerType) {
                    DANMAKU_LAYER_TOP, DANMAKU_LAYER_BOTTOM -> config.pinnedDurationMs
                    else -> config.scrollDurationMs
                }
                itemEndMs <= positionMs && item.showAtTime < cutoffMs
            }
            val removed = before - items.size
            if (removed > 0) {
                invalidateLocked()
            }
            return removed
        }
    }

    fun clear() {
        synchronized(lock) {
            if (items.isEmpty()) return
            items.clear()
            invalidateLocked()
        }
    }

    fun snapshotItems(): List<DanmakuItem> = synchronized(lock) { items.toList() }

    fun buildDocument(): AssDanmakuDocument = synchronized(lock) {
        cachedDocument ?: AssDanmakuGenerator.generate(
            items = items.toList(),
            config = config,
            title = title,
            measureTextWidth = measureTextWidth,
        ).also { cachedDocument = it }
    }

    fun spatialIndex(): DanmakuSpatialIndex = buildDocument().spatialIndex

    fun hitTest(normalizedX: Float, normalizedY: Float, positionMs: Long): List<DanmakuItem> =
        spatialIndex().hitTest(normalizedX, normalizedY, positionMs)

    /**
     * Writes the current ASS track into [cacheDir]/[fileName] atomically where supported,
     * falling back to direct write if an external reader (`libmpv`) holds a share lock on Windows.
     */
    fun flushToFile(fileName: String = DEFAULT_ASS_FILE_NAME): Path {
        val doc = buildDocument()
        Files.createDirectories(cacheDir)
        val safeName = sanitizeFileName(fileName)
        val targetPath = cacheDir.resolve(safeName).toAbsolutePath().normalize()
        val tempPath = cacheDir.resolve("$safeName.tmp").toAbsolutePath().normalize()
        val bytes = doc.assContent.toByteArray(StandardCharsets.UTF_8)

        Files.write(tempPath, bytes)
        try {
            Files.move(
                tempPath,
                targetPath,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            try {
                Files.move(tempPath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.write(targetPath, bytes)
                runCatching { Files.deleteIfExists(tempPath) }
            }
        }
        return targetPath
    }

    private fun enforceCapacityLocked() {
        val limit = maxBufferedItems.coerceAtLeast(1)
        if (items.size <= limit) return
        items.sortBy { it.showAtTime }
        val excess = items.size - limit
        items.subList(0, excess).clear()
    }

    private fun invalidateLocked() {
        cachedDocument = null
        generation++
    }

    private fun sanitizeFileName(fileName: String): String {
        val trimmed = fileName.trim().replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
        val base = trimmed.ifBlank { DEFAULT_ASS_FILE_NAME }
        return if (base.endsWith(".ass", ignoreCase = true)) base else "$base.ass"
    }

    companion object {
        const val DEFAULT_ASS_FILE_NAME = "active_danmaku.ass"
        const val DEFAULT_MAX_BUFFERED_ITEMS = 4_000

        /**
         * Resolves the portable `data/cache/danmaku` directory without touching `C:\Users\...\AppData`.
         */
        fun defaultDanmakuCacheDir(
            overrideDataDir: String? = System.getProperty("bilipai.data.dir")
                ?: System.getenv("BILIPAI_DATA_DIR"),
            jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
            workingDir: Path = Paths.get(System.getProperty("user.dir", ".")),
        ): Path {
            val dataRoot = if (!overrideDataDir.isNullOrBlank()) {
                Paths.get(overrideDataDir.trim()).toAbsolutePath().normalize()
            } else {
                val baseDir = if (!jpackageAppPath.isNullOrBlank()) {
                    Paths.get(jpackageAppPath).toAbsolutePath().normalize().parent ?: workingDir
                } else {
                    workingDir
                }.toAbsolutePath().normalize()
                baseDir.resolve("data").toAbsolutePath().normalize()
            }
            return dataRoot.resolve("cache").resolve("danmaku").toAbsolutePath().normalize()
        }
    }
}
