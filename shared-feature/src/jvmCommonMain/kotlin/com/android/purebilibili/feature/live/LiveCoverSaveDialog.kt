package com.android.purebilibili.feature.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.dynamic.components.saveImageToGallery
import kotlinx.coroutines.launch

@Composable
fun LiveCoverSaveDialog(card: LiveRoomCardUiModel, onDismiss: () -> Unit) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText("保存直播封面") },
        text = { AppText(card.title) },
        confirmButton = {
            AppTextButton(onClick = {
                scope.launch {
                    val saved = saveImageToGallery(context, card.coverUrl, publicContent = true)
                    PlatformToastBridge.show(
                        context,
                        if (saved) "封面已保存到相册" else "封面保存失败，请重试",
                    )
                    onDismiss()
                }
            }) { AppText("保存") }
        },
        dismissButton = { AppTextButton(onClick = onDismiss) { AppText("取消") } },
    )
}
