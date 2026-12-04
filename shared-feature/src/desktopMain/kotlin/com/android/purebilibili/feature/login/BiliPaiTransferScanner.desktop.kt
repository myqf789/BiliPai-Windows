package com.android.purebilibili.feature.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppOutlinedTextField
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.common.decodeImageBytesToArgbBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage

@Composable
actual fun BiliPaiTransferScanner(
    onCode: (String) -> Unit,
    modifier: Modifier,
    singleShot: Boolean,
    acceptAnyQr: Boolean,
    onError: (String) -> Unit,
    previewModifier: Modifier?,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val currentOnCode by rememberUpdatedState(onCode)
    val currentOnError by rememberUpdatedState(onError)
    var busy by remember { mutableStateOf(false) }
    var consumed by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }

    fun deliverDecoded(text: String?) {
        when {
            text.isNullOrBlank() -> currentOnError("未能识别二维码内容，请更换清晰截图或复制链接")
            acceptAnyQr || BiliPaiQrDecoder.isSupportedPayload(text) -> {
                if (singleShot) consumed = true
                currentOnCode(text)
            }
            else -> currentOnError("当前二维码不是有效的登录或 BiliPai 传输链接")
        }
    }

    val boxModifier = previewModifier ?: modifier
    Column(
        modifier = boxModifier.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppSurface(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = if (busy) "正在解析二维码…" else "桌面端支持选择二维码图片、粘贴剪贴板截图/链接",
                    color = AppContentColors.secondaryText(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppOutlinedButton(
                enabled = !busy && !(singleShot && consumed),
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val picked = PlatformFilePicker.pickFile(
                                context = context,
                                title = "选择二维码图片",
                                allowedExtensions = listOf("png", "jpg", "jpeg", "webp", "bmp"),
                            ) ?: return@launch
                            val text = withContext(Dispatchers.IO) {
                                val src = PlatformUriInputResolver.resolve(context, picked.uriString) ?: return@withContext null
                                val bytes = src.openStream().use { it.readBytes() }
                                val buffer = decodeImageBytesToArgbBuffer(bytes, maxDimension = 2048) ?: return@withContext null
                                BiliPaiQrDecoder.decodeArgbBuffer(buffer, acceptAny = true)
                            }
                            deliverDecoded(text)
                        } catch (c: CancellationException) {
                            throw c
                        } catch (_: Exception) {
                            currentOnError("读取二维码图片失败")
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                AppText("选择二维码图片")
            }
            AppOutlinedButton(
                enabled = !busy && !(singleShot && consumed),
                onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val text = withContext(Dispatchers.IO) { decodeClipboardQr(acceptAny = true) }
                            deliverDecoded(text)
                        } catch (c: CancellationException) {
                            throw c
                        } catch (_: Exception) {
                            currentOnError("读取剪贴板失败")
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                AppText("粘贴剪贴板")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppOutlinedTextField(
                value = manualInput,
                onValueChange = { manualInput = it },
                labelText = "或粘贴二维码链接",
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            AppTextButton(
                enabled = manualInput.isNotBlank() && !busy && !(singleShot && consumed),
                onClick = { deliverDecoded(manualInput.trim()) },
            ) {
                AppText("识别")
            }
        }
    }
}

private fun decodeClipboardQr(acceptAny: Boolean): String? {
    val clipboard = runCatching { Toolkit.getDefaultToolkit().systemClipboard }.getOrNull() ?: return null
    if (clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) {
        val awtImage = runCatching { clipboard.getData(DataFlavor.imageFlavor) as? Image }.getOrNull()
        if (awtImage != null) {
            val buffered = toBufferedImage(awtImage)
            if (buffered != null) {
                val pixels = buffered.getRGB(0, 0, buffered.width, buffered.height, null, 0, buffered.width)
                BiliPaiQrDecoder.decodeArgbPixels(pixels, buffered.width, buffered.height, acceptAny = acceptAny)
                    ?.let { return it }
            }
        }
    }
    if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
        val text = runCatching { clipboard.getData(DataFlavor.stringFlavor) as? String }.getOrNull()?.trim()
        if (!text.isNullOrBlank()) return text
    }
    return null
}

private fun toBufferedImage(image: Image): BufferedImage? {
    if (image is BufferedImage) return image
    val w = image.getWidth(null)
    val h = image.getHeight(null)
    if (w <= 0 || h <= 0) return null
    return BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB).also { dst ->
        val g = dst.createGraphics()
        g.drawImage(image, 0, 0, null)
        g.dispose()
    }
}
