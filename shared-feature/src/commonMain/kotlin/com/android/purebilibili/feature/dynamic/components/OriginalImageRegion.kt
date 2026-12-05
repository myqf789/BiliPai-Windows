package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

private data class DecodedImageRegion(
    val bitmap: ImageBitmap,
    val request: ImageRegionRequest,
    val sourceSize: IntSize,
)

internal expect class PlatformRegionDecoder(filePath: String) {
    val size: IntSize
    fun decode(request: ImageRegionRequest): ImageBitmap?
    fun close()
}

internal expect suspend fun withOriginalImageRegionSource(
    context: PlatformContext,
    imageUrl: String,
    publicContent: Boolean,
    block: suspend (filePath: String) -> Unit,
)

/** 低清全图负责过渡，高清区域只覆盖当前视口。隐藏、失焦、退后台时释放解码器。 */
@Composable
internal fun OriginalImageRegion(
    imageUrl: String,
    publicContent: Boolean,
    enabled: Boolean,
    viewport: () -> IntSize,
    displayRect: (IntSize) -> Rect?,
) {
    val context = LocalPlatformContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focused = LocalWindowInfo.current.isWindowFocused
    val latestViewport by rememberUpdatedState(viewport)
    val latestDisplayRect by rememberUpdatedState(displayRect)
    var region by remember(imageUrl, publicContent) { mutableStateOf<DecodedImageRegion?>(null) }
    LaunchedEffect(imageUrl, publicContent, enabled, focused, lifecycle) {
        if (!enabled || !focused) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                withOriginalImageRegionSource(context, imageUrl, publicContent) { filePath ->
                    val decoder = PlatformRegionDecoder(filePath)
                    try {
                        withContext(Dispatchers.Main.immediate) {
                            snapshotFlow {
                                resolveImageRegionRequest(
                                    decoder.size,
                                    latestViewport(),
                                    latestDisplayRect(decoder.size),
                                )
                            }.conflate().collect { request ->
                                if (request == null) {
                                    region = null
                                } else {
                                    // 串行解码，忙碌期间只保留最新视口，不为每帧排队。
                                    val bitmap = withContext(Dispatchers.IO) { decoder.decode(request) }
                                    region = bitmap?.let { DecodedImageRegion(it, request, decoder.size) }
                                }
                            }
                        }
                    } finally {
                        decoder.close()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // 下载或格式不支持时保留普通预览，不能使整个查看器退出。
                PlatformLog.w("ImagePreview", "Original region unavailable", error)
            } finally {
                region = null
            }
        }
    }
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        val tile = region ?: return@Canvas
        val rect = latestDisplayRect(tile.sourceSize) ?: return@Canvas
        val bounds = tile.request.bounds
        val ratio = rect.width / tile.sourceSize.width
        val left = (rect.left + bounds.left * ratio).roundToInt()
        val top = (rect.top + bounds.top * ratio).roundToInt()
        val right = (rect.left + bounds.right * ratio).roundToInt()
        val bottom = (rect.top + bounds.bottom * ratio).roundToInt()
        if (right > left && bottom > top) {
            drawImage(
                image = tile.bitmap,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(right - left, bottom - top),
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}
