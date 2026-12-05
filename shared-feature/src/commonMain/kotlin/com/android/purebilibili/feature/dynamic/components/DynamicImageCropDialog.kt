package com.android.purebilibili.feature.dynamic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppPredictiveDialog as Dialog
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.screenshot.AppScreenshotCropRect
import com.android.purebilibili.feature.screenshot.AppScreenshotRegionOverlay
import com.android.purebilibili.feature.screenshot.PlatformScreenshotBitmap
import com.android.purebilibili.feature.screenshot.cropAppScreenshotBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DynamicImageCropDialog(source: String, onDismiss: () -> Unit, onCropped: (String) -> Unit) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(source) { mutableStateOf<PlatformScreenshotBitmap?>(null) }
    var selected by remember(source) { mutableStateOf<AppScreenshotCropRect?>(null) }
    var error by remember(source) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    LaunchedEffect(source) {
        try {
            bitmap = loadDynamicCropBitmap(context, source)
            if (bitmap == null) error = "图片加载失败，请重试"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "图片加载失败，请重试"
        }
    }
    if (error != null) {
        AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { AppText("裁剪图片") },
            text = { AppText(error.orEmpty()) },
            confirmButton = { AppDialogAction(onClick = onDismiss) { AppText("确定") } },
        )
    } else {
        Dialog(
            onDismissRequest = { if (!saving) onDismiss() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
                AppText("拖拽选择区域，移动边缘或裁剪框调整", color = Color.White, modifier = Modifier.padding(16.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val image = bitmap
                    if (image == null) {
                        AppText("正在加载图片…", color = Color.White)
                    } else {
                        val ratio = image.width.toFloat() / image.height.coerceAtLeast(1)
                        val width = minOf(maxWidth, maxHeight * ratio)
                        val height = width / ratio
                        Box(Modifier.width(width).height(height)) {
                            AppScreenshotRegionOverlay(
                                bitmap = image,
                                saving = saving,
                                showControls = false,
                                adjustableSelection = true,
                                onSelectionChanged = { selected = it },
                                onCancel = onDismiss,
                                onSaveRegion = {},
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppOutlinedButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.weight(1f)) {
                        AppText("取消")
                    }
                    AppButton(
                        onClick = {
                            val image = bitmap ?: return@AppButton
                            val rect = selected ?: return@AppButton
                            saving = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val cropped = cropAppScreenshotBitmap(image, rect) ?: error("无法裁剪图片")
                                        try {
                                            saveCroppedDynamicBitmapToTempUri(context, cropped)
                                        } finally {
                                            if (cropped !== image) cropped.recycle()
                                        }
                                    }
                                }
                                saving = false
                                result.fold(onSuccess = onCropped, onFailure = { error = it.message ?: "裁剪失败" })
                            }
                        },
                        enabled = selected != null && !saving,
                        modifier = Modifier.weight(1f),
                    ) {
                        AppText(if (saving) "保存中…" else "完成")
                    }
                }
            }
        }
    }
}
