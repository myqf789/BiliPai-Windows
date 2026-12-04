package com.android.purebilibili.core.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

@Composable
actual fun Modifier.platformExternalImagePathDragSource(
    filePath: String?,
    label: String,
    previewTitle: String,
    mimeType: String,
    enabled: Boolean,
): Modifier {
    val context = LocalContext.current
    val shareUri = remember(context, filePath) {
        val path = filePath?.takeIf { it.isNotBlank() } ?: return@remember null
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrNull()
    }
    return externalImageDragSource(
        uri = shareUri,
        label = label,
        previewTitle = previewTitle,
        mimeType = mimeType,
        enabled = enabled,
    )
}
