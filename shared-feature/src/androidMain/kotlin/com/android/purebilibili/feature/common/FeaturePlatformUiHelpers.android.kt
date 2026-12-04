package com.android.purebilibili.feature.common

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.ModalWindowBackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun rememberFeatureStoragePermissionState(
    onResult: (Boolean) -> Unit,
): FeatureStoragePermissionState {
    val context = LocalContext.current
    val needsRuntimePermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    var isGranted by remember(context, needsRuntimePermission) {
        mutableStateOf(
            !needsRuntimePermission ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        isGranted = granted
        onResult(granted)
    }
    return FeatureStoragePermissionState(
        isGranted = isGranted,
        request = {
            if (isGranted) {
                onResult(true)
            } else {
                launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        },
    )
}

@Composable
internal actual fun FeatureModalBackHandler(
    enabled: Boolean,
    predictive: Boolean,
    onStarted: () -> Unit,
    onProgress: (Float) -> Unit,
    onCancelled: () -> Unit,
    onCompleted: () -> Unit,
) {
    ModalWindowBackHandler(
        enabled = enabled,
        predictive = predictive,
        onStarted = onStarted,
        onProgress = onProgress,
        onCancelled = onCancelled,
        onCompleted = onCompleted,
    )
}

@Composable
internal actual fun rememberFeatureImagePickerLauncher(
    includeGif: Boolean,
    onPicked: (String?) -> Unit,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        onPicked(uri?.toString())
    }
    val mediaType = if (includeGif) {
        ActivityResultContracts.PickVisualMedia.ImageOnly
    } else {
        ActivityResultContracts.PickVisualMedia.SingleMimeType("image/*")
    }
    return {
        launcher.launch(PickVisualMediaRequest(mediaType))
    }
}

@Composable
internal actual fun rememberFeatureMultiImagePickerLauncher(
    maxItems: Int,
    includeGif: Boolean,
    onPicked: (List<String>) -> Unit,
): () -> Unit {
    val safeMax = maxItems.coerceAtLeast(2)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(safeMax),
    ) { uris ->
        onPicked(uris.map { it.toString() })
    }
    val mediaType = if (includeGif) {
        ActivityResultContracts.PickVisualMedia.ImageOnly
    } else {
        ActivityResultContracts.PickVisualMedia.SingleMimeType("image/*")
    }
    return {
        launcher.launch(PickVisualMediaRequest(mediaType))
    }
}

internal actual fun readPlainTextFromClipboard(context: PlatformContext): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.coerceToText(context)?.toString()
}

internal actual suspend fun readTextFromUriString(context: PlatformContext, uriString: String): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }
