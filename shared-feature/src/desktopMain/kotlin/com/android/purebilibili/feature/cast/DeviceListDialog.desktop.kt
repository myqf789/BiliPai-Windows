package com.android.purebilibili.feature.cast

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext

@Composable
internal actual fun rememberLocalNetworkPermissionRequester(
    onResult: () -> Unit,
): () -> Unit = onResult

internal actual fun openPlatformAppNetworkSettings(context: PlatformContext) = Unit
