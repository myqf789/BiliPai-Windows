package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

const val GRAVITY_HIGHLIGHT_QUANTIZE_DEGREES = 3
internal const val HighlightSectorCount = 360 / GRAVITY_HIGHLIGHT_QUANTIZE_DEGREES
internal const val UpwardHighlightSector = 270 / GRAVITY_HIGHLIGHT_QUANTIZE_DEGREES
private const val MinimumProjectedGravitySquared = 0.01f
private val HighlightSectorRadians = (2 * PI / HighlightSectorCount).toFloat()

fun quantizeGravityHighlightSector(gravityX: Float, gravityY: Float): Int {
    if (gravityX * gravityX + gravityY * gravityY <= MinimumProjectedGravitySquared) {
        return UpwardHighlightSector
    }
    val sector = (atan2(gravityY, gravityX) / HighlightSectorRadians).roundToInt()
    return ((sector % HighlightSectorCount) + HighlightSectorCount) % HighlightSectorCount
}

interface GlassGravitySensorBackend {
    fun start(onSample: (Float, Float) -> Unit): Boolean
    fun stop()
}

/** 活跃高光共享一个订阅；最后一个使用者退出后停止接收，并丢弃已排队的回调。 */
class SharedGlassGravitySensor(private val backend: GlassGravitySensorBackend) {
    private val consumers = mutableSetOf<Any>()
    private val highlightSector = mutableIntStateOf(UpwardHighlightSector)
    val state: State<Int> get() = highlightSector
    private var smoothedX = 0f
    private var smoothedY = 0f
    private var listening = false
    private var initialized = false
    private var generation = 0L

    fun acquire(token: Any) {
        if (!consumers.add(token) || consumers.size != 1) return
        initialized = false
        val session = ++generation
        listening = true
        listening = backend.start { x, y ->
            if (session == generation && listening && consumers.isNotEmpty()) {
                if (!initialized) {
                    initialized = true
                    smoothedX = x
                    smoothedY = y
                } else {
                    smoothedX += (x - smoothedX) * 0.15f
                    smoothedY += (y - smoothedY) * 0.15f
                }
                val nextSector = quantizeGravityHighlightSector(smoothedX, smoothedY)
                if (nextSector != highlightSector.intValue) {
                    highlightSector.intValue = nextSector
                }
            }
        }
    }

    fun release(token: Any) {
        if (!consumers.remove(token) || consumers.isNotEmpty()) return
        listening = false
        generation++
        backend.stop()
        initialized = false
    }
}

@Composable
expect fun rememberSharedGlassHighlightSector(active: Boolean): State<Int>
