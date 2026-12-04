package com.android.purebilibili.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformFilePicker
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor

@Composable
internal actual fun rememberFeatureStoragePermissionState(
    onResult: (Boolean) -> Unit,
): FeatureStoragePermissionState = FeatureStoragePermissionState(
    isGranted = true,
    request = { onResult(true) },
)

@Composable
internal actual fun FeatureModalBackHandler(
    enabled: Boolean,
    predictive: Boolean,
    onStarted: () -> Unit,
    onProgress: (Float) -> Unit,
    onCancelled: () -> Unit,
    onCompleted: () -> Unit,
) {
    LocalNavigationBackHandler(
        enabled = enabled,
        onBackCompleted = onCompleted,
    )
}

@Composable
internal actual fun rememberFeatureImagePickerLauncher(
    includeGif: Boolean,
    onPicked: (String?) -> Unit,
): () -> Unit {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val extensions = if (includeGif) {
        listOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    } else {
        listOf("png", "jpg", "jpeg", "webp", "bmp")
    }
    return {
        scope.launch {
            val picked = PlatformFilePicker.pickFile(
                context = context,
                title = "选择图片",
                allowedExtensions = extensions,
            )
            onPicked(picked?.uriString)
        }
    }
}

@Composable
internal actual fun rememberFeatureMultiImagePickerLauncher(
    maxItems: Int,
    includeGif: Boolean,
    onPicked: (List<String>) -> Unit,
): () -> Unit {
    val single = rememberFeatureImagePickerLauncher(includeGif = includeGif) { uri ->
        onPicked(listOfNotNull(uri))
    }
    return single
}

internal actual fun readPlainTextFromClipboard(context: PlatformContext): String? = runCatching {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
        clipboard.getData(DataFlavor.stringFlavor) as? String
    } else {
        null
    }
}.getOrNull()

internal actual suspend fun readTextFromUriString(context: PlatformContext, uriString: String): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val source = PlatformUriInputResolver.resolve(context, uriString) ?: return@runCatching null
            source.openStream().bufferedReader().use { it.readText() }
        }.getOrNull()
    }
