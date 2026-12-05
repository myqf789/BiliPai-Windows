package com.android.purebilibili.feature.home.components

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay

private const val READABILITY_INITIAL_DELAY_MILLIS = 350L
private const val READABILITY_MIN_SAMPLE_INTERVAL_MILLIS = 1500L

/** 合并等待期间的绘制通知；没有新绘制时挂起，不靠定时器唤醒静止窗口。 */
suspend fun sampleLiquidGlassReadabilityOnDraw(
    draws: ReceiveChannel<Unit>,
    nowMillis: () -> Long,
    sample: suspend () -> Unit,
) {
    var nextSampleAt = nowMillis() + READABILITY_INITIAL_DELAY_MILLIS
    for (draw in draws) {
        delay((nextSampleAt - nowMillis()).coerceAtLeast(0L))
        while (draws.tryReceive().isSuccess) {
            // 等待期间的绘制共用这次最新画面采样，不补采旧帧。
        }
        sample()
        nextSampleAt = nowMillis() + READABILITY_MIN_SAMPLE_INTERVAL_MILLIS
    }
}
