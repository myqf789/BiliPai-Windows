package com.android.purebilibili.danmaku.engine

import java.nio.file.Path

/**
 * Desktop [DanmakuEngine] implementation backed by [AssDanmakuGenerator], [DanmakuSpatialIndex],
 * and [LiveAssDanmakuBuffer] for zero-recomposition `libmpv` / `libass` GPU compositing.
 */
class DesktopLibAssDanmakuEngine(
    initialStyleConfig: DanmakuStyleConfig = DanmakuStyleConfig(),
    cacheDir: Path = LiveAssDanmakuBuffer.defaultDanmakuCacheDir(),
    private val assFileName: String = LiveAssDanmakuBuffer.DEFAULT_ASS_FILE_NAME,
    private val flushAssToDisk: Boolean = true,
    private val onAssTrackUpdated: ((assFilePath: Path, document: AssDanmakuDocument) -> Unit)? = null,
) : DanmakuEngine {

    private val lock = Any()
    private val buffer = LiveAssDanmakuBuffer(
        cacheDir = cacheDir,
        initialConfig = initialStyleConfig,
    )
    private var styleConfig: DanmakuStyleConfig = initialStyleConfig
    private var currentSegmentIndices: List<Int> = emptyList()
    private var currentWindowItems: List<DanmakuItem>? = null
    private var currentPositionMs: Long = 0L
    private var positionProvider: PlatformLongSupplier? = null
    private var itemClickListener: ((DanmakuItem, PlatformRectF, PlatformPointF) -> Unit)? = null
    private var activeCapture: DanmakuClickCapture? = null
    private var closed = false

    private var replaceWindowCount = 0L
    private var appendBatchCount = 0L
    private var appendedItemCount = 0L
    private var trimCount = 0L

    override var playbackState: DanmakuPlaybackState = DanmakuPlaybackState.STOPPED
        private set

    override val diagnostics: DanmakuEngineDiagnostics
        get() = synchronized(lock) {
            DanmakuEngineDiagnostics(
                replaceWindowCount = replaceWindowCount,
                appendBatchCount = appendBatchCount,
                appendedItemCount = appendedItemCount,
                trimCount = trimCount,
                residentItemCount = buffer.snapshotItems().size,
            )
        }

    override var upOwnerUserHash: String? = initialStyleConfig.upOwnerUserHash
        set(value) {
            field = value
            synchronized(lock) {
                if (closed) return
                styleConfig = styleConfig.copy(upOwnerUserHash = value)
                buffer.updateConfig(styleConfig)
            }
            publishTrackUpdate()
        }

    fun updateStyleConfig(newConfig: DanmakuStyleConfig) {
        synchronized(lock) {
            if (closed) return
            styleConfig = newConfig
            upOwnerUserHash = newConfig.upOwnerUserHash
            buffer.updateConfig(styleConfig)
        }
        publishTrackUpdate()
    }

    override fun updateConfig(config: DanmakuRenderConfig) {
        synchronized(lock) {
            if (closed) return
            val updated = styleConfig.copy(
                opacity = (config.alpha.coerceIn(0, 255) / 255f),
                baseFontSizePx = config.textSizePx.coerceAtLeast(12f),
                fontScale = 1.0f,
                strokeWidth = config.strokeWidthPx.coerceAtLeast(0f),
                strokeColor = config.strokeColor and 0xFFFFFF,
                scrollDurationMs = config.scrollDurationMs.coerceAtLeast(500L),
                pinnedDurationMs = config.pinnedDurationMs.coerceAtLeast(500L),
                playSpeedPercent = config.playSpeedPercent.coerceIn(25, 400),
                lineHeightMultiplier = if (config.textSizePx > 0f) {
                    (config.lineHeightPx / config.textSizePx).coerceIn(1.0f, 2.5f)
                } else {
                    styleConfig.lineHeightMultiplier
                },
            )
            if (updated == styleConfig) return
            styleConfig = updated
            buffer.updateConfig(updated)
        }
        publishTrackUpdate()
    }

    override fun setHiddenDanmaku(ids: Set<Long>, texts: Set<String>) {
        synchronized(lock) {
            if (closed) return
            val updated = styleConfig.copy(
                hiddenIds = ids.toSet(),
                hiddenTexts = texts.toSet(),
            )
            if (updated == styleConfig) return
            styleConfig = updated
            buffer.updateConfig(updated)
        }
        publishTrackUpdate()
    }

    override fun replaceWindow(window: DanmakuWindow, currentPositionMs: Long) {
        clearClickSelection()
        synchronized(lock) {
            if (closed) return
            this.currentPositionMs = currentPositionMs.coerceAtLeast(0L)
            if (currentWindowItems === window.items && currentSegmentIndices == window.segmentIndices) {
                return
            }
            currentWindowItems = window.items
            currentSegmentIndices = window.segmentIndices
            replaceWindowCount++
            buffer.replaceAll(window.items)
        }
        publishTrackUpdate()
    }

    override fun rollWindowForward(window: DanmakuWindow): Boolean {
        synchronized(lock) {
            if (closed || currentSegmentIndices.isEmpty()) return false
            val previous = currentSegmentIndices.toSet()
            val next = window.segmentIndices.toSet()
            if (previous.intersect(next).isEmpty() || window.anchorSegment < currentSegmentIndices.first()) {
                return false
            }
            val addedSegments = next - previous
            val appended = window.items
                .filter { segmentIndexForTime(it.showAtTime) in addedSegments }
                .sortedBy(DanmakuItem::showAtTime)
            if (appended.isNotEmpty()) {
                appendBatchCount++
                appendedItemCount += appended.size
                buffer.append(appended)
            }
            val firstRetainedPositionMs = (window.segmentIndices.first() - 1L) * SEGMENT_DURATION_MS
            if (buffer.pruneBefore(firstRetainedPositionMs) > 0) {
                trimCount++
            }
            currentSegmentIndices = window.segmentIndices
            currentWindowItems = window.items
        }
        publishTrackUpdate()
        return true
    }

    override fun replaceMaskFrames(frames: List<DanmakuMaskFrame>, currentPositionMs: Long) {
        // Desktop ASS pipeline relies on libass subtitles; mask frames are preserved as no-op compatibility.
        synchronized(lock) {
            if (!closed) {
                this.currentPositionMs = currentPositionMs.coerceAtLeast(0L)
            }
        }
    }

    override fun append(items: List<DanmakuItem>) {
        if (items.isEmpty()) return
        synchronized(lock) {
            if (closed) return
            currentWindowItems = null
            appendBatchCount++
            appendedItemCount += items.size
            buffer.append(items)
        }
        publishTrackUpdate()
    }

    override fun trimBefore(positionMs: Long) {
        val removed = synchronized(lock) {
            if (closed) return
            val count = buffer.pruneBefore(positionMs)
            if (count > 0) {
                currentWindowItems = null
                trimCount++
            }
            count
        }
        if (removed > 0) {
            publishTrackUpdate()
        }
    }

    override fun addImmediate(item: DanmakuItem) {
        synchronized(lock) {
            if (closed) return
            val pos = resolvePositionMsLocked()
            buffer.appendImmediate(item, currentPositionMs = pos, overrideShowAtTime = item.showAtTime <= 0L)
        }
        publishTrackUpdate()
    }

    override fun seekTo(positionMs: Long) {
        clearClickSelection()
        synchronized(lock) {
            if (!closed) {
                currentPositionMs = positionMs.coerceAtLeast(0L)
            }
        }
    }

    override fun synchronizeTo(positionMs: Long) {
        synchronized(lock) {
            if (!closed) {
                currentPositionMs = positionMs.coerceAtLeast(0L)
            }
        }
    }

    override fun setPlaybackPositionProvider(provider: PlatformLongSupplier?) {
        synchronized(lock) {
            if (!closed) {
                positionProvider = provider
            }
        }
    }

    override fun start(positionMs: Long) {
        synchronized(lock) {
            if (closed) return
            currentPositionMs = positionMs.coerceAtLeast(0L)
            playbackState = DanmakuPlaybackState.PLAYING
        }
    }

    override fun pause() {
        synchronized(lock) {
            if (closed) return
            currentPositionMs = resolvePositionMsLocked()
            playbackState = DanmakuPlaybackState.PAUSED
        }
    }

    override fun stop() {
        clearClickSelection()
        synchronized(lock) {
            if (closed) return
            buffer.clear()
            currentSegmentIndices = emptyList()
            currentWindowItems = null
            currentPositionMs = 0L
            playbackState = DanmakuPlaybackState.STOPPED
        }
        publishTrackUpdate()
    }

    override fun clear() {
        clearClickSelection()
        synchronized(lock) {
            if (closed) return
            buffer.clear()
            currentWindowItems = null
        }
        publishTrackUpdate()
    }

    override fun invalidate() {
        if (!closed) {
            publishTrackUpdate()
        }
    }

    /** Performs O(visible_lanes) spatial hit-testing using normalized `[0, 1]` video coordinates. */
    fun hitTestNormalized(
        normalizedX: Float,
        normalizedY: Float,
        positionMs: Long = synchronized(lock) { resolvePositionMsLocked() },
    ): List<DanmakuItem> {
        if (closed) return emptyList()
        return buffer.hitTest(normalizedX, normalizedY, positionMs)
    }

    /** Captures a click in video pixel space `[0..resolutionWidth] x [0..resolutionHeight]`. */
    override fun captureClick(x: Float, y: Float): DanmakuClickCapture? {
        clearClickSelection()
        if (closed) return null
        val (posMs, resW, resH) = synchronized(lock) {
            Triple(
                resolvePositionMsLocked(),
                styleConfig.resolutionWidth.coerceAtLeast(1),
                styleConfig.resolutionHeight.coerceAtLeast(1),
            )
        }
        val normX = x / resW.toFloat()
        val normY = y / resH.toFloat()
        val hit = buffer.spatialIndex().hitTestPlacements(normX, normY, posMs).firstOrNull()
            ?: return null
        val itemX = hit.xAt(posMs)
        val rect = PlatformRectF(
            left = itemX,
            top = hit.laneY,
            right = itemX + hit.widthPx,
            bottom = hit.laneY + hit.heightPx,
        )
        val point = PlatformPointF(x = x, y = y)
        return DanmakuClickCapture(
            confirm = {
                if (!closed) {
                    itemClickListener?.invoke(hit.item, rect, point)
                }
            },
            release = {
                synchronized(lock) { activeCapture = null }
            },
        ).also { activeCapture = it }
    }

    override fun clearClickSelection() {
        activeCapture?.cancel()
        activeCapture = null
    }

    override fun setOnItemClickListener(listener: ((DanmakuItem, PlatformRectF, PlatformPointF) -> Unit)?) {
        synchronized(lock) {
            if (!closed) {
                itemClickListener = listener
            }
        }
    }

    fun currentDocument(): AssDanmakuDocument = buffer.buildDocument()

    override fun close() {
        clearClickSelection()
        synchronized(lock) {
            if (closed) return
            closed = true
            itemClickListener = null
            positionProvider = null
            currentWindowItems = null
            buffer.clear()
            playbackState = DanmakuPlaybackState.CLOSED
        }
    }

    private fun resolvePositionMsLocked(): Long =
        positionProvider?.getAsLong()?.coerceAtLeast(0L) ?: currentPositionMs

    private fun publishTrackUpdate() {
        val doc = buffer.buildDocument()
        if (flushAssToDisk) {
            val path = buffer.flushToFile(assFileName)
            onAssTrackUpdated?.invoke(path, doc)
        }
    }

    private companion object {
        const val SEGMENT_DURATION_MS = 360_000L

        fun segmentIndexForTime(positionMs: Long): Int =
            (positionMs.coerceAtLeast(0L) / SEGMENT_DURATION_MS).toInt() + 1
    }
}
