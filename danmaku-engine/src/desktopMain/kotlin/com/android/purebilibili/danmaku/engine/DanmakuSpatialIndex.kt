package com.android.purebilibili.danmaku.engine

/**
 * Exact screen-space and timeline interval of one ASS-rendered danmaku item.
 *
 * [laneY] is always the top Y edge (in [0, resolutionHeight]) of the bounding box
 * `[laneY, laneY + heightPx]`, regardless of ASS alignment (`\an7`, `\an8`, or `\an2`).
 */
data class AssDanmakuPlacement(
    val item: DanmakuItem,
    val startMs: Long,
    val endMs: Long,
    val laneY: Float,
    val widthPx: Float,
    val heightPx: Float,
    val xStart: Float,
    val xEnd: Float,
    val isScroll: Boolean,
    val resolutionWidth: Int = 1920,
    val resolutionHeight: Int = 1080,
) {
    /** Computes the top-left X coordinate at [positionMs] in video pixel space. */
    fun xAt(positionMs: Long): Float {
        if (!isScroll) return xStart
        val duration = (endMs - startMs).coerceAtLeast(1L)
        val progress = ((positionMs - startMs).toDouble() / duration.toDouble())
            .toFloat()
            .coerceIn(0f, 1f)
        return xStart + (xEnd - xStart) * progress
    }
}

/**
 * Lane-bucketed spatial-time index for zero-recomposition mouse hover/click hit-testing.
 *
 * Placements are partitioned by vertical lane band (`laneY`..`laneY + heightPx`) and sorted
 * by `startMs` within each lane. Queries touch only lanes overlapping `normalizedY` and walk
 * backwards from `upperBound(positionMs)` bounded by `maxDurationMs` in that lane, giving
 * `O(visible_lanes + log K_lane)` hit-testing regardless of total danmaku count.
 */
class DanmakuSpatialIndex(
    placements: List<AssDanmakuPlacement>,
    val resolutionWidth: Int = placements.firstOrNull()?.resolutionWidth ?: 1920,
    val resolutionHeight: Int = placements.firstOrNull()?.resolutionHeight ?: 1080,
) {
    private class LaneBucket(
        val laneY: Float,
        val maxBottomY: Float,
        val entries: List<AssDanmakuPlacement>,
        val maxDurationMs: Long,
    )

    private val lanes: List<LaneBucket>
    val size: Int = placements.size

    init {
        if (placements.isEmpty()) {
            lanes = emptyList()
        } else {
            val grouped = HashMap<Int, MutableList<AssDanmakuPlacement>>()
            for (placement in placements) {
                // Quantize laneY to 0.5px buckets so identical lanes share a single bucket.
                val key = (placement.laneY * 2f).toInt()
                grouped.getOrPut(key) { ArrayList() }.add(placement)
            }
            lanes = grouped.values
                .map { bucket ->
                    bucket.sortBy { it.startMs }
                    var minY = Float.MAX_VALUE
                    var maxBottom = -Float.MAX_VALUE
                    var maxDur = 0L
                    for (entry in bucket) {
                        if (entry.laneY < minY) minY = entry.laneY
                        val bottom = entry.laneY + entry.heightPx
                        if (bottom > maxBottom) maxBottom = bottom
                        val dur = (entry.endMs - entry.startMs).coerceAtLeast(0L)
                        if (dur > maxDur) maxDur = dur
                    }
                    LaneBucket(
                        laneY = minY,
                        maxBottomY = maxBottom,
                        entries = bucket,
                        maxDurationMs = maxDur,
                    )
                }
                .sortedBy { it.laneY }
        }
    }

    /** Returns matching [DanmakuItem]s under normalized video coordinates `(normalizedX, normalizedY)` at [positionMs]. */
    fun hitTest(normalizedX: Float, normalizedY: Float, positionMs: Long): List<DanmakuItem> =
        hitTestPlacements(normalizedX, normalizedY, positionMs).map { it.item }

    /** Returns matching [AssDanmakuPlacement]s under normalized video coordinates `(normalizedX, normalizedY)` at [positionMs]. */
    fun hitTestPlacements(
        normalizedX: Float,
        normalizedY: Float,
        positionMs: Long,
    ): List<AssDanmakuPlacement> {
        if (lanes.isEmpty()) return emptyList()
        if (!normalizedX.isFinite() || !normalizedY.isFinite()) return emptyList()
        if (normalizedX < 0f || normalizedX > 1f || normalizedY < 0f || normalizedY > 1f) {
            return emptyList()
        }

        val targetX = normalizedX * resolutionWidth.coerceAtLeast(1)
        val targetY = normalizedY * resolutionHeight.coerceAtLeast(1)
        val hits = ArrayList<AssDanmakuPlacement>(2)

        for (lane in lanes) {
            if (targetY < lane.laneY || targetY > lane.maxBottomY) continue
            val entries = lane.entries
            val upper = upperBoundStart(entries, positionMs)
            val minStart = if (positionMs > Long.MIN_VALUE + lane.maxDurationMs) {
                positionMs - lane.maxDurationMs
            } else {
                Long.MIN_VALUE
            }
            for (i in upper downTo 0) {
                val p = entries[i]
                if (p.startMs < minStart) break
                if (positionMs < p.startMs || positionMs >= p.endMs) continue
                if (targetY < p.laneY || targetY > p.laneY + p.heightPx) continue
                val currentX = p.xAt(positionMs)
                if (targetX >= currentX && targetX <= currentX + p.widthPx) {
                    hits.add(p)
                }
            }
        }

        if (hits.size > 1) {
            // Fixed items sit above scrolling layers in ASS/libass; newer items appear topmost.
            hits.sortWith(
                compareBy<AssDanmakuPlacement> { it.isScroll }
                    .thenByDescending { it.startMs }
            )
        }
        return hits
    }

    /** Returns all placements active at [positionMs], useful for diagnostics or viewport inspection. */
    fun activePlacements(positionMs: Long): List<AssDanmakuPlacement> {
        if (lanes.isEmpty()) return emptyList()
        val active = ArrayList<AssDanmakuPlacement>()
        for (lane in lanes) {
            val entries = lane.entries
            val upper = upperBoundStart(entries, positionMs)
            val minStart = if (positionMs > Long.MIN_VALUE + lane.maxDurationMs) {
                positionMs - lane.maxDurationMs
            } else {
                Long.MIN_VALUE
            }
            for (i in upper downTo 0) {
                val p = entries[i]
                if (p.startMs < minStart) break
                if (positionMs >= p.startMs && positionMs < p.endMs) {
                    active.add(p)
                }
            }
        }
        return active
    }

    private fun upperBoundStart(entries: List<AssDanmakuPlacement>, positionMs: Long): Int {
        var low = 0
        var high = entries.size - 1
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (entries[mid].startMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}
