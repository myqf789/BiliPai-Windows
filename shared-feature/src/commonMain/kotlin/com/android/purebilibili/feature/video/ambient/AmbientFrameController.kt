package com.android.purebilibili.feature.video.ambient

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.monotonicElapsedMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal data class AmbientRenderFrame(
    val raw: ImageBitmap,
    val glow: ImageBitmap,
    val atMs: Long,
    val transitionMs: Long = 120L,
    val refreshGeneration: Int = 0,
    val videoBoundsInWindow: androidx.compose.ui.geometry.Rect? = null,
    val contentBoundsInWindow: androidx.compose.ui.geometry.Rect? = videoBoundsInWindow,
)

@Stable
internal class AmbientPresentation {
    private var bindingOwner: Any? = null
    var previous by mutableStateOf<AmbientRenderFrame?>(null)
    var current by mutableStateOf<AmbientRenderFrame?>(null)
    var visible by mutableStateOf(false)
    var requiredRefresh by mutableStateOf(0)
    var epoch by mutableStateOf(0L)
    var layoutEnabled by mutableStateOf(false)
    var inlineBoundsInWindow by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var visibilityGate: () -> Boolean by mutableStateOf({ true })
    var videoBoundsInWindow: () -> androidx.compose.ui.geometry.Rect? by mutableStateOf({ null })
    var opacity by mutableStateOf(0.30f)
    var aspectRatio by mutableStateOf(16f / 9f)
    var failureFadeAt by mutableStateOf<Long?>(null)
    fun clear() { epoch++; previous = null; current = null; failureFadeAt = null }

    fun claimBinding(owner: Any) { bindingOwner = owner }

    /** 旧输出的退出回调不能清除新输出；同时解除捕获视频 View 的几何回调。 */
    fun releaseBinding(owner: Any): Boolean {
        if (bindingOwner !== owner) return false
        bindingOwner = null
        visibilityGate = { false }
        videoBoundsInWindow = { null }
        visible = false
        layoutEnabled = false
        return true
    }
}

internal data class AmbientRunPolicy(
    val active: Boolean,
    val glow: Boolean,
    val playing: Boolean,
    val saving: Boolean,
    val refreshGeneration: Int,
    val diagnosticLogging: Boolean,
)

/** A stopped sampler owns no timer; only a new observable policy can wake it. */
internal suspend fun awaitAmbientSamplePolicy(
    lastRefresh: Int,
    policy: () -> AmbientRunPolicy,
): AmbientRunPolicy = snapshotFlow { policy() }.first {
    it.active && shouldSampleAmbientFrame(it.playing, it.refreshGeneration, lastRefresh)
}

internal class AmbientFrameController(
    private val presentation: AmbientPresentation,
    private val clock: () -> Long = { monotonicElapsedMs() },
) {
    private val sessionMutex = Mutex()
    private var generation = 0L
    fun invalidate() { generation++; presentation.clear() }

    suspend fun run(
        source: AmbientFrameSource,
        width: Int,
        height: Int,
        onFrame: ((ImageBitmap?) -> Unit)? = null,
        policy: () -> AmbientRunPolicy,
    ) {
        val session = ++generation
        sessionMutex.withLock {
            val analyzer = AmbientFrameAnalyzer()
            val (w, h) = ambientSampleSize(width, height)
            val pixels = IntArray(w * h)
            var failures = 0
            var lastRefresh = -1
            var frames = 0
            var reportAt = clock()
            try {
                while (currentCoroutineContext().isActive && generation == session) {
                    if (!policy().active) {
                        source.release()
                    }
                    // snapshotFlow waits without a timer while hidden or paused on the final frame.
                    val config = awaitAmbientSamplePolicy(lastRefresh, policy)
                    val started = clock()
                    val capturedBounds = source.boundsInWindow()
                    val sample = try { source.capture(w, h) }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { null }
                    currentCoroutineContext().ensureActive()
                    if (generation != session || !policy().active || policy().refreshGeneration != config.refreshGeneration) continue
                    // Discard a copy taken while the video surface moved/resized.
                    if (capturedBounds != source.boundsInWindow()) { delay(16); continue }
                    if (sample == null) {
                        failures++
                        if (failures >= 3) {
                            presentation.failureFadeAt = started
                            if (config.diagnosticLogging) PlatformLog.d("VideoAmbient", "sampling failed; retry backoff=2000ms")
                            delay(2000)
                            lastRefresh = -1
                            presentation.clear()
                            onFrame?.invoke(null)
                        } else {
                            // Surface 暂不可用（全屏切换重建中）：短间隔重试，避免模糊条回落黑底后
                            // 还要等满一个采样周期才恢复。
                            delay(100)
                        }
                        continue
                    } else {
                        val analyzed = withContext(Dispatchers.Default) {
                            // source 的复用缓冲在本轮处理完成前不会再次采样。
                            // 像素读取、快照复制和分析在同一 worker 顺序执行。
                            sample.readPixels(pixels, w, h)
                            val raw = sample.toRawImageBitmap() ?: return@withContext null
                            val crop = analyzer.analyze(pixels, w, h, started)
                            val glow = if (config.glow) {
                                sample.createGlowImageBitmap(raw, pixels, w, h, crop, analyzer)
                            } else {
                                raw
                            }
                            Triple(raw, crop, glow)
                        } ?: continue
                        val raw = analyzed.first
                        val result = analyzed.third
                        val contentBounds = capturedBounds?.let { bounds ->
                            val crop = analyzed.second
                            androidx.compose.ui.geometry.Rect(
                                bounds.left + bounds.width * crop.left / w,
                                bounds.top + bounds.height * crop.top / h,
                                bounds.left + bounds.width * crop.right / w,
                                bounds.top + bounds.height * crop.bottom / h,
                            )
                        }
                        currentCoroutineContext().ensureActive()
                        if (generation != session || !policy().active || policy().refreshGeneration != config.refreshGeneration) continue
                        // Never recycle published images: Compose/RenderThread may still reference them.
                        val oldCurrent = presentation.current
                        val oldPrevious = presentation.previous
                        val publishAt = clock()
                        val elapsed = publishAt - (oldCurrent?.atMs ?: 0)
                        presentation.previous = if (config.glow && oldCurrent != null && oldPrevious != null && elapsed < oldCurrent.transitionMs) {
                            val blended = withContext(Dispatchers.Default) {
                                val mix = (elapsed / oldCurrent.transitionMs.toFloat()).coerceIn(0f, 1f)
                                blendAmbientGlowBitmaps(oldPrevious.glow, oldCurrent.glow, mix)
                            }
                            currentCoroutineContext().ensureActive()
                            if (generation != session || !policy().active || policy().refreshGeneration != config.refreshGeneration) continue
                            oldCurrent.copy(glow = blended)
                        } else oldCurrent
                        val rawFrame = raw
                        presentation.current = AmbientRenderFrame(rawFrame, result, clock(),
                            if (config.refreshGeneration != lastRefresh) 48L else analyzer.transitionMs,
                            config.refreshGeneration, capturedBounds,
                            contentBoundsInWindow = contentBounds)
                        onFrame?.invoke(rawFrame)
                        presentation.failureFadeAt = null
                        failures = 0; frames++
                        lastRefresh = config.refreshGeneration
                    }
                    val now = clock()
                    if (config.diagnosticLogging && now - reportAt >= 10000) {
                        PlatformLog.d("VideoAmbient", "fps=${frames * 1000f / (now - reportAt)} sample_ms=${now - started} saving=${config.saving} static=${analyzer.static}")
                        frames = 0; reportAt = now
                    }
                    val dueAt = started + ambientIntervalMs(config.glow, config.saving, analyzer.static)
                    // Seek/resume/foreground events interrupt the interval, not an in-flight
                    // PixelCopy. Its callback still owns the destination until completion.
                    val remaining = (dueAt - clock()).coerceAtLeast(0L)
                    if (remaining > 0L) {
                        withTimeoutOrNull(remaining) {
                            snapshotFlow { policy() }.first { latest ->
                                latest.active != config.active || latest.refreshGeneration != config.refreshGeneration ||
                                    latest.playing != config.playing || latest.saving != config.saving || latest.glow != config.glow
                            }
                        }
                    }
                }
            } finally { source.release() }
        }
    }
}
