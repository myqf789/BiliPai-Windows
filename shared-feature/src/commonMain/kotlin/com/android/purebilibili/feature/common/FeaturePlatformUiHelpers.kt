package com.android.purebilibili.feature.common

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext

internal class FeatureStoragePermissionState(
    val isGranted: Boolean,
    val request: () -> Unit,
)

@Composable
internal expect fun rememberFeatureStoragePermissionState(
    onResult: (Boolean) -> Unit,
): FeatureStoragePermissionState

@Composable
internal expect fun FeatureModalBackHandler(
    enabled: Boolean = true,
    predictive: Boolean,
    onStarted: () -> Unit,
    onProgress: (Float) -> Unit,
    onCancelled: () -> Unit,
    onCompleted: () -> Unit,
)

@Composable
internal expect fun rememberFeatureImagePickerLauncher(
    includeGif: Boolean = true,
    onPicked: (String?) -> Unit,
): () -> Unit

@Composable
internal expect fun rememberFeatureMultiImagePickerLauncher(
    maxItems: Int = 9,
    includeGif: Boolean = true,
    onPicked: (List<String>) -> Unit,
): () -> Unit

internal expect fun readPlainTextFromClipboard(context: PlatformContext): String?

internal expect suspend fun readTextFromUriString(context: PlatformContext, uriString: String): String?
