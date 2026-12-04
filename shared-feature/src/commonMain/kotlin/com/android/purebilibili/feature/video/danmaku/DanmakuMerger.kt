package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.parser.*

/**
 * 弹幕合并工具
 *
 * 用于合并短时间内出现的重复弹幕，减少屏幕遮挡
 */
object DanmakuMerger {
    private const val TAG = "DanmakuMerger"

    /**
     * 合并重复弹幕
     *
     * @param list 原始弹幕列表 (必须已按时间排序)
     * @param intervalMs 以每批首条为起点的固定时间窗口 (毫秒)，默认 15000ms
     * @param countThreshold 显示 xN 计数的最小重复数，默认 2
     * @return Pair(标准弹幕列表, 高级合并弹幕列表)
     *         标准弹幕继续在原层渲染；不再将重复弹幕转换为黄色高级弹幕。
     */
    fun merge(
        list: List<DanmakuItem>,
        intervalMs: Long = 15_000,
        countThreshold: Int = 2,
        suppressThreshold: Int = 0,
        mergeIntoSingle: Boolean = true,
    ): Pair<List<DanmakuItem>, List<AdvancedDanmakuData>> {
        if (list.isEmpty()) return Pair(list, emptyList())
        val normalizedCountThreshold = countThreshold.coerceAtLeast(2)
        val normalizedSuppressThreshold = suppressThreshold.coerceAtLeast(0)

        val standardList = mutableListOf<DanmakuItem>()
        val textDanmakus = mutableListOf<DanmakuItem>()
        textDanmakus.addAll(list)

        val groupedByContent = textDanmakus.groupBy { it.text }
        var mergedCount = 0

        groupedByContent.forEach { (_, items) ->
            if (items.size == 1) {
                standardList.add(items[0])
            } else {
                var currentBatch = mutableListOf<DanmakuItem>()
                for (item in items) {
                    if (currentBatch.isEmpty()) {
                        currentBatch.add(item)
                    } else {
                        val firstItem = currentBatch.first()
                        if (item.showAtTime - firstItem.showAtTime <= intervalMs) {
                            currentBatch.add(item)
                        } else {
                            processBatch(
                                currentBatch,
                                standardList,
                                normalizedCountThreshold,
                                normalizedSuppressThreshold,
                                mergeIntoSingle,
                            )
                            if (currentBatch.size > 1) mergedCount += (currentBatch.size - 1)
                            currentBatch = mutableListOf()
                            currentBatch.add(item)
                        }
                    }
                }
                if (currentBatch.isNotEmpty()) {
                    processBatch(
                        currentBatch,
                        standardList,
                        normalizedCountThreshold,
                        normalizedSuppressThreshold,
                        mergeIntoSingle,
                    )
                    if (currentBatch.size > 1) mergedCount += (currentBatch.size - 1)
                }
            }
        }

        standardList.sortBy { it.showAtTime }
        PlatformLog.d(TAG, "Merged result: ${standardList.size} standard. Reduced $mergedCount items.")
        return Pair(standardList, emptyList())
    }

    private fun processBatch(
        batch: List<DanmakuItem>,
        standardOut: MutableList<DanmakuItem>,
        countThreshold: Int,
        suppressThreshold: Int = 0,
        mergeIntoSingle: Boolean = true,
    ) {
        if (batch.isEmpty()) return
        if (suppressThreshold > 0 && batch.size >= suppressThreshold) return
        if (batch.size == 1) {
            standardOut.add(batch[0])
        } else if (!mergeIntoSingle) {
            standardOut.addAll(batch)
        } else {
            standardOut.add(combineBatch(batch, countThreshold))
        }
    }

    private fun combineBatch(batch: List<DanmakuItem>, countThreshold: Int): DanmakuItem {
        if (batch.size == 1) return batch[0]
        val base = batch[0]
        val count = batch.size
        val mergedText = base.copy().also { it.duplicateCount = count }
        mergedText.mergedOriginalText = base.mergedOriginalText ?: base.text
        mergedText.likeCount = batch.sumOf { it.likeCount }
        mergedText.text = if (count >= countThreshold) "${base.text} x$count" else base.text
        mergedText.showAtTime = base.showAtTime
        mergedText.textColor = base.textColor
        mergedText.textSizeScale = base.textSizeScale
        mergedText.textSize = base.textSize
        mergedText.layerType = base.layerType
        mergedText.typeface = base.typeface
        return mergedText
    }
}
