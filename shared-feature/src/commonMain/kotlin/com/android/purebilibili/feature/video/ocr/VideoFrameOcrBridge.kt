package com.android.purebilibili.feature.video.ocr

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.FrameOcrEngine
import com.android.purebilibili.core.platform.PlatformContext

/**
 * Multiplatform frame OCR helper delegating to [FrameOcrEngine] (`Windows.Media.Ocr` on Desktop,
 * ML Kit on Android when registered).
 */
object VideoFrameOcrBridge {
    fun isAvailable(context: PlatformContext = AppRuntimeContext.require()): Boolean =
        FrameOcrEngine.isAvailable(context)

    suspend fun recognizeImageBytes(
        imageBytes: ByteArray,
        context: PlatformContext = AppRuntimeContext.require(),
        languageTag: String = "zh-Hans",
    ): VideoFrameOcrResult {
        val result = FrameOcrEngine.recognizeImageBytes(
            context = context,
            imageBytes = imageBytes,
            languageTag = languageTag,
        )
        if (!result.available) {
            return VideoFrameOcrResult.Failure(resolveOcrFailureMessage(result.errorMessage))
        }
        val rawTexts = if (result.blocks.isNotEmpty()) {
            result.blocks.map { it.text }
        } else {
            result.fullText.lines()
        }
        return VideoFrameOcrResult.Success(normalizeOcrBlocks(rawTexts))
    }
}
